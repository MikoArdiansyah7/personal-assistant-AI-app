package com.wakanakinme.aiservise.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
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
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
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
    val autoMode: Boolean = false,
    val autoChecking: Boolean = false,
    val panelVisible: Boolean = false,
    val updatedAtMs: Long = 0L,
)

/**
 * Gemini Vision Game Screen Translator (JP / EN / CN / KR -> Bahasa Indonesia).
 * Supports both 1-tap Manual mode and smart Auto mode (2.7s interval with perceptual
 * screen-change detection to skip duplicate frames and avoid wasting AI quota).
 */
object GameScreenTranslator {
    private const val TAG = "GameScreenTranslator"
    private const val PRIMARY_TIMEOUT_MS = 15_000L
    private const val FALLBACK_TIMEOUT_MS = 25_000L
    private const val MAX_IMAGE_DIMENSION_PX = 1280
    private const val AUTO_CHECK_INTERVAL_MS = 2700L
    private const val FINGERPRINT_COLS = 24
    private const val FINGERPRINT_ROWS = 14

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoLoopJob: Job? = null
    private var lastFrameFingerprint: IntArray? = null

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
        val prefs = Prefs.get(ctx)
        val showOrig = prefs.gameTranslateShowOriginal()
        val autoOn = prefs.gameTranslateAutoMode()
        _state.update { it.copy(showOriginal = showOrig, autoMode = autoOn) }
        syncAutoLoop(ctx)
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

    fun toggleAutoMode(ctx: Context): Boolean {
        val next = !Prefs.get(ctx).gameTranslateAutoMode()
        setAutoMode(ctx, next)
        return next
    }

    fun setAutoMode(ctx: Context, enabled: Boolean) {
        val appCtx = ctx.applicationContext
        Prefs.get(appCtx).setGameTranslateAutoMode(enabled)
        _state.update {
            it.copy(
                autoMode = enabled,
                autoChecking = if (enabled) it.autoChecking else false,
            )
        }
        syncAutoLoop(appCtx)
        if (enabled && _state.value.panelVisible &&
            _state.value.phase != GameTranslatePhase.CAPTURING &&
            _state.value.phase != GameTranslatePhase.TRANSLATING &&
            _state.value.translationId.isBlank()
        ) {
            translateScreenNow(appCtx)
        }
    }

    fun hidePanel() {
        stopAutoLoop()
        _state.update { it.copy(panelVisible = false, autoChecking = false) }
    }

    fun showPanelIfHasContent(ctx: Context? = null) {
        _state.update { s ->
            if (s.translationId.isNotBlank() || s.errorText.isNotBlank() || s.autoMode) {
                s.copy(panelVisible = true)
            } else {
                s
            }
        }
        if (ctx != null) syncAutoLoop(ctx)
    }

    private fun stopAutoLoop() {
        autoLoopJob?.cancel()
        autoLoopJob = null
    }

    private fun syncAutoLoop(ctx: Context) {
        val appCtx = ctx.applicationContext
        val s = _state.value
        val shouldRun = s.autoMode && s.panelVisible
        if (!shouldRun) {
            stopAutoLoop()
            return
        }
        if (autoLoopJob?.isActive == true) return
        autoLoopJob = scope.launch {
            while (isActive) {
                delay(AUTO_CHECK_INTERVAL_MS)
                val cur = _state.value
                if (!cur.autoMode || !cur.panelVisible) break
                if (cur.phase == GameTranslatePhase.CAPTURING || cur.phase == GameTranslatePhase.TRANSLATING) {
                    continue
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !Perms.accessibilityEnabled(appCtx)) {
                    continue
                }
                performAutoTick(appCtx)
            }
        }
    }

    private suspend fun performAutoTick(appCtx: Context) {
        val hadContent = _state.value.phase == GameTranslatePhase.READY && _state.value.translationId.isNotBlank()
        _state.update { it.copy(autoChecking = true) }

        val (bmp, captureErr) = suspendCancellableCoroutine<Pair<Bitmap?, String?>> { cont ->
            WakanaAccessibilityService.captureScreenForTranslation { b, e ->
                if (cont.isActive) {
                    cont.resume(b to e)
                } else {
                    b?.recycle()
                }
            }
        }

        if (bmp == null) {
            _state.update {
                if (hadContent) {
                    it.copy(autoChecking = false)
                } else {
                    it.copy(
                        phase = GameTranslatePhase.ERROR,
                        errorText = captureErr ?: "Gagal membaca layar game.",
                        autoChecking = false,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
            }
            return
        }

        var consumedByInference = false
        try {
            val fp = withContext(Dispatchers.Default) { computeFingerprint(bmp) }
            val prev = lastFrameFingerprint
            if (hadContent && prev != null && !hasSignificantChange(prev, fp)) {
                // Screen hasn't changed meaningfully; skip Gemini API call to preserve quota.
                _state.update { it.copy(autoChecking = false) }
                return
            }

            if (!hadContent) {
                _state.update {
                    it.copy(
                        phase = GameTranslatePhase.TRANSLATING,
                        errorText = "",
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
            }

            consumedByInference = true
            val result = runTranslationInference(appCtx, bmp, fromWakanaVoice = false)
            lastFrameFingerprint = fp
            _state.update {
                it.copy(
                    phase = GameTranslatePhase.READY,
                    sourceLang = result.first,
                    originalText = result.second,
                    translationId = result.third,
                    errorText = "",
                    autoChecking = false,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(autoChecking = false) }
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auto screen translate skipped/failed", e)
            _state.update {
                if (hadContent) {
                    // Keep last readable translation intact in Auto mode on transient network blips.
                    it.copy(autoChecking = false)
                } else {
                    it.copy(
                        phase = GameTranslatePhase.ERROR,
                        errorText = e.localizedMessage ?: "Gagal menerjemahkan layar otomatis.",
                        autoChecking = false,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
            }
        } finally {
            if (consumedByInference || !bmp.isRecycled) {
                if (!bmp.isRecycled) bmp.recycle()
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
        val autoOn = prefs.gameTranslateAutoMode()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val err = "Terjemah layar game membutuhkan Android 11 atau lebih baru."
            _state.value = cur.copy(
                phase = GameTranslatePhase.ERROR,
                errorText = err,
                showOriginal = showOrig,
                autoMode = autoOn,
                autoChecking = false,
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
                autoMode = autoOn,
                autoChecking = false,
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
                autoMode = autoOn,
                autoChecking = false,
                panelVisible = true,
                updatedAtMs = System.currentTimeMillis(),
            )
        }
        if (Perms.canDrawOverlays(appCtx)) {
            OverlayService.ensureGameTranslateShown(appCtx)
        }
        syncAutoLoop(appCtx)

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
                    val fp = withContext(Dispatchers.Default) { computeFingerprint(capturedBmp) }
                    val result = runTranslationInference(appCtx, capturedBmp, fromWakanaVoice)
                    lastFrameFingerprint = fp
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
                    syncAutoLoop(appCtx)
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

    private fun computeFingerprint(bmp: Bitmap): IntArray {
        val out = IntArray(FINGERPRINT_COLS * FINGERPRINT_ROWS)
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return out
        var idx = 0
        for (row in 0 until FINGERPRINT_ROWS) {
            // Skip top/bottom 6% (status bar clock/battery & nav gesture pill)
            val yFrac = 0.06f + 0.88f * ((row + 0.5f) / FINGERPRINT_ROWS.toFloat())
            val py = (h * yFrac).roundToInt().coerceIn(0, h - 1)
            for (col in 0 until FINGERPRINT_COLS) {
                val xFrac = 0.04f + 0.92f * ((col + 0.5f) / FINGERPRINT_COLS.toFloat())
                val px = (w * xFrac).roundToInt().coerceIn(0, w - 1)
                val c = bmp.getPixel(px, py)
                val lum = (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10
                out[idx++] = lum
            }
        }
        return out
    }

    private fun hasSignificantChange(prev: IntArray, cur: IntArray): Boolean {
        if (prev.size != cur.size || prev.isEmpty()) return true
        var diffSum = 0
        var changedCells = 0
        for (i in prev.indices) {
            val d = abs(prev[i] - cur[i])
            diffSum += d
            if (d > 11) changedCells++
        }
        val meanDiff = diffSum.toFloat() / prev.size.toFloat()
        val changedFrac = changedCells.toFloat() / prev.size.toFloat()
        return changedFrac >= 0.025f || meanDiff >= 3.8f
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
