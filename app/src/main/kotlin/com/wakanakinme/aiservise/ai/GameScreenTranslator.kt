package com.wakanakinme.aiservise.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.OverlayService
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class GameTranslatePhase {
    IDLE,
    CAPTURING,
    TRANSLATING,
    READY,
    ERROR,
}

data class GameTranslateUiState(
    val phase: GameTranslatePhase = GameTranslatePhase.IDLE,
    val sourceLang: String = "",
    val originalText: String = "",
    val translationId: String = "",
    val errorText: String = "",
    val showOriginal: Boolean = false,
    val panelVisible: Boolean = false,
    val updatedAtMs: Long = 0L,
)

/**
 * Gemini Vision Game Screen Translator (JP / EN / CN / KR -> Bahasa Indonesia).
 * Captures the live game screen cleanly via [WakanaAccessibilityService.captureScreenForTranslation]
 * and translates dialogue, choices, RPG menus, and item/skill stats using Firebase AI Logic.
 */
object GameScreenTranslator {
    private const val TAG = "GameScreenTranslator"
    private const val PRIMARY_TIMEOUT_MS = 15_000L
    private const val FALLBACK_TIMEOUT_MS = 25_000L
    private const val MAX_IMAGE_DIMENSION_PX = 1280

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(GameTranslateUiState())
    val state: StateFlow<GameTranslateUiState> = _state.asStateFlow()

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
            "source_lang" to Schema.string(
                description = "Kode bahasa sumber utama di layar: JP, EN, CN, KR, atau ID/LAIN.",
            ),
            "original_text" to Schema.string(
                description = "Transkrip ringkas teks game penting yang terbaca di layar (dialog, nama karakter, pilihan, menu/stat), urut atas ke bawah.",
            ),
            "translation_id" to Schema.string(
                description = "Terjemahan Bahasa Indonesia yang natural, rapi, dan mudah dibaca untuk pemain game (pertahankan format 'Nama: dialog' atau poin pilihan/stat).",
            ),
        ),
        optionalProperties = listOf("original_text"),
    )

    private val translatorInstruction = content {
        text(
            "Kamu adalah penerjemah layar game mobile (khusus game Jepang, Inggris, Mandarin, Korea ke Bahasa Indonesia). " +
                "Baca teks pada screenshot game secara akurat: dialog cerita/visual novel ('NamaKarakter: teks'), tombol pilihan (1., 2., ...), menu RPG, deskripsi skill, quest, dan stat item. " +
                "Abaikan teks tidak penting seperti jam status bar HP, indikator baterai, watermark kecil, atau angka FPS. " +
                "Terjemahkan ke Bahasa Indonesia yang natural, luwes seperti terjemahan game resmi (bukan terjemahan kaku per kata), dan pertahankan nama karakter/istilah penting. " +
                "Jika hampir tidak ada teks bahasa asing yang perlu diterjemahkan, tulis singkat di 'translation_id': 'Tidak ada dialog atau teks game asing yang perlu diterjemahkan di layar ini.'",
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = GameScreenTranslator.responseSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = translatorInstruction,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = translatorInstruction,
        )
    }

    fun current(): GameTranslateUiState = _state.value

    fun syncPrefs(ctx: Context) {
        val showOrig = Prefs.get(ctx).gameTranslateShowOriginal()
        _state.update { it.copy(showOriginal = showOrig) }
    }

    fun toggleShowOriginal(ctx: Context): Boolean {
        val next = !Prefs.get(ctx).gameTranslateShowOriginal()
        Prefs.get(ctx).setGameTranslateShowOriginal(next)
        _state.update { it.copy(showOriginal = next) }
        return next
    }

    fun setShowOriginal(ctx: Context, show: Boolean) {
        Prefs.get(ctx).setGameTranslateShowOriginal(show)
        _state.update { it.copy(showOriginal = show) }
    }

    fun hidePanel() {
        _state.update { it.copy(panelVisible = false) }
    }

    fun showPanelIfHasContent() {
        _state.update { s ->
            if (s.translationId.isNotBlank() || s.errorText.isNotBlank()) {
                s.copy(panelVisible = true)
            } else {
                s
            }
        }
    }

    @JvmStatic
    fun translateScreenNow(
        ctx: Context,
        fromWakanaVoice: Boolean = false,
        onComplete: ((sourceLang: String, originalText: String, translationId: String, error: String?) -> Unit)? = null,
    ) {
        val appCtx = ctx.applicationContext
        val prefs = Prefs.get(appCtx)
        val cur = _state.value
        if (cur.phase == GameTranslatePhase.CAPTURING || cur.phase == GameTranslatePhase.TRANSLATING) {
            return
        }

        val showOrig = prefs.gameTranslateShowOriginal()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val err = "Terjemah layar game membutuhkan Android 11 atau lebih baru."
            _state.value = cur.copy(
                phase = GameTranslatePhase.ERROR,
                errorText = err,
                showOriginal = showOrig,
                panelVisible = true,
                updatedAtMs = System.currentTimeMillis(),
            )
            if (Perms.canDrawOverlays(appCtx)) OverlayService.ensureGameTranslateShown(appCtx)
            onComplete?.invoke("", "", "", err)
            return
        }

        if (!Perms.accessibilityEnabled(appCtx)) {
            val err = "Aktifkan Aksesibilitas Wakana dulu agar bisa mengambil teks layar game."
            _state.value = cur.copy(
                phase = GameTranslatePhase.ERROR,
                errorText = err,
                showOriginal = showOrig,
                panelVisible = true,
                updatedAtMs = System.currentTimeMillis(),
            )
            if (Perms.canDrawOverlays(appCtx)) OverlayService.ensureGameTranslateShown(appCtx)
            onComplete?.invoke("", "", "", err)
            return
        }

        _state.update {
            it.copy(
                phase = GameTranslatePhase.CAPTURING,
                errorText = "",
                showOriginal = showOrig,
                panelVisible = true,
                updatedAtMs = System.currentTimeMillis(),
            )
        }
        if (Perms.canDrawOverlays(appCtx)) {
            OverlayService.ensureGameTranslateShown(appCtx)
        }

        WakanaAccessibilityService.captureScreenForTranslation { capturedBmp, captureErr ->
            if (capturedBmp == null) {
                val msg = captureErr ?: "Gagal membaca layar game."
                _state.update {
                    it.copy(
                        phase = GameTranslatePhase.ERROR,
                        errorText = msg,
                        panelVisible = true,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
                onComplete?.invoke("", "", "", msg)
                return@captureScreenForTranslation
            }

            _state.update {
                it.copy(
                    phase = GameTranslatePhase.TRANSLATING,
                    errorText = "",
                    panelVisible = true,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }

            scope.launch {
                try {
                    val result = runTranslationInference(appCtx, capturedBmp, fromWakanaVoice)
                    _state.update {
                        it.copy(
                            phase = GameTranslatePhase.READY,
                            sourceLang = result.first,
                            originalText = result.second,
                            translationId = result.third,
                            errorText = "",
                            panelVisible = true,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    }
                    onComplete?.invoke(result.first, result.second, result.third, null)
                } catch (e: TimeoutCancellationException) {
                    val msg = "Waktu terjemahan habis. Coba ketuk Ulang sebentar lagi."
                    Log.w(TAG, "Game translation timeout", e)
                    _state.update {
                        it.copy(
                            phase = GameTranslatePhase.ERROR,
                            errorText = msg,
                            panelVisible = true,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    }
                    onComplete?.invoke("", "", "", msg)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ServerException) {
                    val msg = e.localizedMessage ?: "Gagal menghubungi Gemini AI / App Check."
                    Log.e(TAG, "Game translation ServerException", e)
                    _state.update {
                        it.copy(
                            phase = GameTranslatePhase.ERROR,
                            errorText = msg,
                            panelVisible = true,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    }
                    onComplete?.invoke("", "", "", msg)
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Terjadi kendala saat menerjemahkan layar game."
                    Log.e(TAG, "Game translation error", e)
                    _state.update {
                        it.copy(
                            phase = GameTranslatePhase.ERROR,
                            errorText = msg,
                            panelVisible = true,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    }
                    onComplete?.invoke("", "", "", msg)
                } finally {
                    if (!capturedBmp.isRecycled) {
                        capturedBmp.recycle()
                    }
                }
            }
        }
    }

    private suspend fun runTranslationInference(
        appCtx: Context,
        rawBitmap: Bitmap,
        fromWakanaVoice: Boolean,
    ): Triple<String, String, String> {
        ensureAppCheckConfigured(appCtx)

        val scaledBitmap = withContext(Dispatchers.Default) {
            scaleBitmapIfNeeded(rawBitmap, MAX_IMAGE_DIMENSION_PX)
        }

        try {
            val promptText = if (fromWakanaVoice) {
                "Anata meminta terjemahan layar game/aplikasi saat ini. Baca seluruh teks penting (JP/EN/CN/KR) lalu terjemahkan ke Bahasa Indonesia yang jelas."
            } else {
                "Terjemahkan teks game di layar ini ke Bahasa Indonesia yang natural dan mudah dibaca."
            }
            val visionPrompt = content {
                image(scaledBitmap)
                text(promptText)
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(visionPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                throw IllegalStateException("Model tidak mengembalikan hasil terjemahan.")
            }
            val obj = JSONObject(rawJson)
            val src = obj.optString("source_lang", "JP").trim().ifEmpty { "AUTO" }.uppercase()
            val orig = obj.optString("original_text", "").trim()
            val trId = obj.optString("translation_id", "").trim()
            if (trId.isBlank()) {
                throw IllegalStateException("Hasil terjemahan Bahasa Indonesia kosong.")
            }
            return Triple(src, orig, trId)
        } finally {
            if (scaledBitmap !== rawBitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = max(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val dstW = (w * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, dstW, dstH, true)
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
            Log.w(TAG, "Primary vision model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary vision model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
