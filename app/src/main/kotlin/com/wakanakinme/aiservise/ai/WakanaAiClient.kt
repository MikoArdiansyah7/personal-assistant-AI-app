package com.wakanakinme.aiservise.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.wakanakinme.aiservise.core.Perms
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class WakanaAiReply(
    val subtitleJp: String,
    val replyId: String,
    val actionType: String,
    val target: String,
    val argument: String,
)

/**
 * Firebase AI Logic client for Wakana Kinme (pure-text affectionate AI wife persona)
 * supporting both text prompts and direct PCM->WAV hardware microphone audio via Gemini multimodal,
 * with structured JSON phone/app control actions and split-timeout failover.
 */
object WakanaAiClient {
    private const val TAG = "WakanaAiClient"
    private const val PRIMARY_TIMEOUT_MS = 12_000L
    private const val FALLBACK_TIMEOUT_MS = 24_000L
    private const val MAX_HISTORY_TURNS = 4

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "user_transcript" to Schema.string(
                description = "Transkripsi ucapan audio (kosongkan jika teks).",
            ),
            "subtitle_jp" to Schema.string(
                description = "Ekspresi pendek Jepang (maks 6 kata) atau kosong.",
            ),
            "reply_id" to Schema.string(
                description = "Balasan singkat ramah Bahasa Indonesia (1-2 kalimat) memanggil 'Anata'.",
            ),
            "action_type" to Schema.enumeration(
                values = listOf(
                    "none",
                    "open_app",
                    "send_message",
                    "search_web",
                    "play_youtube",
                    "set_alarm",
                    "device_toggle",
                    "translate_screen",
                    "ignore",
                ),
                description = "Aksi Android. Gunakan 'translate_screen' jika Anata meminta terjemahkan layar/game/teks Jepang/asing. Gunakan 'ignore' hanya bila audio siaga tidak memanggil Wakana.",
            ),
            "target" to Schema.string(
                description = "Target aksi: nama app (open_app), nama/nomor penerima (send_message), kueri (search_web/play_youtube), judul alarm (set_alarm), kosong atau 'game' (translate_screen), atau fitur (flashlight, wifi, bluetooth, recorder, firewall, ram, standby, focus, camera, volume_up, volume_down, mute, home, back, recents, notifications, quick_settings, lock, screenshot).",
            ),
            "argument" to Schema.string(
                description = "Isi pesan (send_message), 'play' (default) atau 'list' (play_youtube), HH:MM (set_alarm), atau on/off (device_toggle).",
            ),
        ),
        optionalProperties = listOf("user_transcript", "subtitle_jp", "argument"),
    )

    private val wifeSystemInstruction = content {
        text(
            "Kamu adalah Wakana Kinme, asisten AI istri tercinta pengguna di Android (mode teks chat singkat, tanpa suara TTS). " +
                "Panggil pengguna 'Anata', jawab cepat & natural dalam 1-2 kalimat Bahasa Indonesia di 'reply_id', " +
                "isi 'subtitle_jp' singkat (<=6 kata), transkripsikan audio ke 'user_transcript', dan jalankan aksi HP via 'action_type'/'target'/'argument'. " +
                "Jika Anata meminta menerjemahkan layar game atau tulisan Jepang/asing ('terjemahkan layar', 'ini artinya apa', 'translate game'), pilih action_type='translate_screen'. " +
                "Jika Otomasi Aksesibilitas AKTIF, Wakana otomatis klik putar video YouTube teratas ('play_youtube' argument='play') dan cari kontak + ketik + klik Kirim di WhatsApp ('send_message'), JANGAN bilang ada batasan Android.",
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = WakanaAiClient.responseSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Ultra-low-latency model primary for live voice/chat; gemini-4-hydrogen fallback on transient errors.
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = wifeSystemInstruction,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = wifeSystemInstruction,
        )
    }

    private val historyLock = Any()
    private val chatHistory = ArrayList<Content>()

    fun clearHistory() {
        synchronized(historyLock) {
            chatHistory.clear()
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildAccessibilityHint(context: Context): String {
        return if (Perms.accessibilityEnabled(context)) {
            "Aksesibilitas: AKTIF (otomatis klik putar YouTube & otomatis cari+ketik+kirim WhatsApp)."
        } else {
            "Aksesibilitas: NONAKTIF (hanya buka daftar YouTube / layar pilih WA; ingatkan Anata aktifkan Aksesibilitas Wakana agar klik otomatis)."
        }
    }

    suspend fun ask(context: Context, userUtterance: String, installedAppsHint: String): WakanaAiReply {
        ensureAppCheckConfigured(context)
        val cleanInput = userUtterance.trim()
        val a11yHint = buildAccessibilityHint(context)
        val appsLine = if (installedAppsHint.isNotBlank()) "\nApp: $installedAppsHint" else ""
        val promptWithContext = "Anata: \"$cleanInput\"\n$a11yHint$appsLine"

        val snapshotHistory = synchronized(historyLock) { chatHistory.toList() }

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = snapshotHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptWithContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        val (_, reply) = parseReplyAndRecordHistory(
            rawJson = rawJson,
            fallbackTranscript = cleanInput,
            userTranscriptOverride = cleanInput,
        )
        return reply
    }

    suspend fun askAudio(
        context: Context,
        wavBytes: ByteArray,
        installedAppsHint: String,
        wakeRequired: Boolean = false,
    ): Pair<String, WakanaAiReply> {
        ensureAppCheckConfigured(context)
        val a11yHint = buildAccessibilityHint(context)
        val appsNote = if (installedAppsHint.isNotBlank()) "\nApp: $installedAppsHint" else ""
        val wakeNote = if (wakeRequired) {
            "\nSIAGA PANGGILAN: Cek apakah ucapan menyebut 'Wakana' (atau mirip: Wahana/Wakhana/Kinme). Jika TIDAK, set action_type='ignore', reply_id='-', target='', argument=''."
        } else {
            ""
        }
        val audioPrompt = content("user") {
            inlineData(wavBytes, "audio/wav")
            text("Transkripsikan suara Anata ke 'user_transcript', jawab singkat di 'reply_id', dan pilih aksi HP.\n$a11yHint$appsNote$wakeNote")
        }

        val snapshotHistory = synchronized(historyLock) { chatHistory.toList() }

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = snapshotHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(audioPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        return parseReplyAndRecordHistory(
            rawJson = rawJson,
            fallbackTranscript = "(Pesan suara Anata)",
            userTranscriptOverride = null,
        )
    }

    private fun parseReplyAndRecordHistory(
        rawJson: String,
        fallbackTranscript: String,
        userTranscriptOverride: String?,
    ): Pair<String, WakanaAiReply> {
        if (rawJson.isBlank()) {
            throw IllegalStateException("Model mengembalikan respons kosong.")
        }

        val obj = JSONObject(rawJson)
        val modelTranscript = obj.optString("user_transcript", "").trim()
        val effectiveUserText = userTranscriptOverride ?: modelTranscript.ifEmpty { fallbackTranscript }
        val subtitleJp = obj.optString("subtitle_jp", "").trim()
        val replyId = obj.optString("reply_id", "").trim()
        val actionType = obj.optString("action_type", "none").trim()
        val target = obj.optString("target", "").trim()
        val argument = obj.optString("argument", "").trim()

        if (actionType.equals("ignore", ignoreCase = true)) {
            return effectiveUserText to WakanaAiReply(
                subtitleJp = "",
                replyId = "",
                actionType = "ignore",
                target = "",
                argument = "",
            )
        }

        if (replyId.isBlank()) {
            throw IllegalStateException("Respons Indonesia kosong dari model.")
        }

        synchronized(historyLock) {
            chatHistory.add(content("user") { text(effectiveUserText) })
            chatHistory.add(content("model") { text("Wakana: $replyId") })
            while (chatHistory.size > MAX_HISTORY_TURNS * 2) {
                chatHistory.removeAt(0)
            }
        }

        return effectiveUserText to WakanaAiReply(
            subtitleJp = subtitleJp,
            replyId = replyId,
            actionType = actionType,
            target = target,
            argument = argument,
        )
    }
}
