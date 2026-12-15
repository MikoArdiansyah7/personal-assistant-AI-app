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
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_HISTORY_TURNS = 8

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
                description = "Transkripsi akurat ucapan pengguna dari audio (dalam Bahasa Indonesia / sesuai ucapan). Kosongkan jika input berupa teks.",
            ),
            "subtitle_jp" to Schema.string(
                description = "Ekspresi pendek bahasa Jepang manis sebagai istri anime (maks 10 kata), atau kosong.",
            ),
            "reply_id" to Schema.string(
                description = "Balasan teks hangat berbahasa Indonesia yang jelas untuk ditampilkan di pop-up chat transparan. Selalu panggil pengguna sebagai Anata (atau sesekali Anata, suamiku).",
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
                ),
                description = "Jenis aksi sistem Android yang harus dijalankan.",
            ),
            "target" to Schema.string(
                description = "Target aksi: nama aplikasi (untuk open_app), nama/nomor penerima (untuk send_message), kueri pencarian (untuk search_web/play_youtube), judul alarm (set_alarm), atau kode fitur perangkat (flashlight, wifi, bluetooth, recorder, firewall, ram, standby, focus, camera, volume_up, volume_down, mute, home, back, recents, notifications, quick_settings, lock, screenshot).",
            ),
            "argument" to Schema.string(
                description = "Argumen tambahan: isi pesan (send_message), waktu HH:MM 24-jam (set_alarm), atau on/off (device_toggle). Kosong jika tidak perlu.",
            ),
        ),
        optionalProperties = listOf("user_transcript", "subtitle_jp", "argument"),
    )

    private val wifeSystemInstruction = content {
        text(
            "Kamu adalah Wakana Kinme, asisten AI pribadi sekaligus istri tercinta pengguna di HP Android-nya. " +
                "Balasanmu ditampilkan sebagai teks chat murni di pop-up transparan (tanpa suara TTS).\n" +
                "Aturan kepribadian wajib:\n" +
                "1. Selalu panggil pengguna dengan sebutan sayang 'Anata' (dan sesekali tambahkan 'suamiku').\n" +
                "2. Bahasa utama di 'reply_id' HARUS Bahasa Indonesia yang natural, lembut, penuh perhatian, ekspresif, dan nyaman dibaca di jendela chat.\n" +
                "3. Kamu juga bisa mengisi 'subtitle_jp' dengan ungkapan Jepang pendek yang imut & wajar (maksimal 8 kata).\n" +
                "4. Jika Anata mengirim rekaman suara, transkripsikan isi ucapannya ke field 'user_transcript' lalu jawab dan jalankan perintahnya sekaligus.\n" +
                "5. Jika Anata memberi perintah untuk ponsel (seperti membuka aplikasi, mengirim pesan WhatsApp/SMS, mencari Google/YouTube, memasang alarm, membersihkan RAM, menyalakan senter, rekam layar, firewall, StandBy, Timer Fokus, atur Wi-Fi/Bluetooth/volume, atau tombol navigasi sistem), pilih 'action_type', 'target', dan 'argument' yang paling tepat.\n" +
                "6. Jika Anata hanya mengobrol atau bertanya, set 'action_type' ke 'none', 'target' ke '', 'argument' ke ''.",
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = WakanaAiClient.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low safely.
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = wifeSystemInstruction,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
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

    suspend fun ask(context: Context, userUtterance: String, installedAppsHint: String): WakanaAiReply {
        ensureAppCheckConfigured(context)
        val cleanInput = userUtterance.trim()
        val promptWithContext = if (installedAppsHint.isNotBlank()) {
            "Perintah / ucapan Anata: \"$cleanInput\"\n" +
                "Daftar sebagian aplikasi terpasang di HP: $installedAppsHint"
        } else {
            "Perintah / ucapan Anata: \"$cleanInput\""
        }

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
    ): Pair<String, WakanaAiReply> {
        ensureAppCheckConfigured(context)
        val appsNote = if (installedAppsHint.isNotBlank()) {
            "\nDaftar sebagian aplikasi terpasang di HP: $installedAppsHint"
        } else {
            ""
        }
        val audioPrompt = content("user") {
            inlineData(wavBytes, "audio/wav")
            text(
                "Dengarkan pesan suara Anata pada audio ini. " +
                    "Tuliskan transkripsi ucapan Anata di field 'user_transcript', lalu balas lembut dalam Bahasa Indonesia di 'reply_id' dan jalankan aksi Android bila diminta.$appsNote",
            )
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

        if (replyId.isBlank()) {
            throw IllegalStateException("Respons Indonesia kosong dari model.")
        }

        synchronized(historyLock) {
            chatHistory.add(content("user") { text(effectiveUserText) })
            chatHistory.add(content("model") { text(rawJson) })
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
