package com.wakanakinme.aiservise.ai

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.ai.type.ServerException
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.IosWidgetUpdater
import com.wakanakinme.aiservise.record.RecorderService
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sleepable Foreground Service ("Mode Panggil Istri Tercinta") powering Wakana Kinme AI assistant.
 * When OFF, nothing runs (0% CPU/RAM/mic/network).
 * When ON:
 * - Replies strictly in pure text inside a translucent pop-up chat overlay (no robotic TTS).
 * - Captures Anata's voice directly via hardware [AudioRecord] -> WAV -> Gemini multimodal
 *   so microphone commands always work without relying on Google App SpeechRecognizer.
 * - Optionally keeps silent wake-word detection when SpeechRecognizer is present.
 */
class WakanaVoiceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)

    private var subtitleOverlay: WakanaSubtitleOverlay? = null
    private var recognizer: SpeechRecognizer? = null
    private var recognizerAvailable = false
    private var listeningPassive = false
    private var destroyed = false
    private var restartBackoffMs = 600L

    private var audioCaptureJob: Job? = null
    private val captureStopRequested = AtomicBoolean(false)

    private val restartRunnable = Runnable { startPassiveWakeCycle() }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            restartBackoffMs = 600L
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            listeningPassive = false
        }

        override fun onError(error: Int) {
            listeningPassive = false
            if (destroyed) return
            val phase = WakanaAssistantState.current().phase
            if (phase == WakanaPhase.LISTENING_COMMAND || phase == WakanaPhase.THINKING) return

            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                WakanaAssistantState.update {
                    it.copy(
                        phase = WakanaPhase.ERROR,
                        errorText = "Izin mikrofon belum diberikan untuk Wakana.",
                    )
                }
                syncOverlayNow()
                return
            }

            // Keep passive wake completely silent on timeout/unavailable without scary errors
            restartBackoffMs = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                else -> (restartBackoffMs * 2).coerceAtMost(5000L)
            }
            schedulePassiveRestart(restartBackoffMs)
        }

        override fun onResults(results: Bundle?) {
            listeningPassive = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull()?.trim().orEmpty()
            if (text.isBlank()) {
                schedulePassiveRestart(500L)
                return
            }
            val extracted = extractAfterWakeWord(text)
            when {
                extracted == null -> schedulePassiveRestart(450L)
                extracted.isBlank() -> {
                    openChatPopupInternal(startMic = true)
                }
                else -> {
                    WakanaAssistantState.update { it.copy(popupExpanded = true) }
                    processUserQuery(extracted)
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty() && WakanaAssistantState.current().phase == WakanaPhase.PASSIVE_WAKE) {
                val normalized = normalizeWake(text)
                if (normalized == "wakana" || normalized == "wakana kinme") {
                    stopPassiveListening()
                    openChatPopupInternal(startMic = true)
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!hasMicPermission(this)) {
            Prefs.get(this).setWakanaAiAssistantEnabled(false)
            WakanaAssistantState.update {
                it.copy(
                    enabled = false,
                    phase = WakanaPhase.ERROR,
                    errorText = "Izin mikrofon diperlukan untuk mengaktifkan Wakana.",
                )
            }
            stopSelf()
            return
        }

        running = true
        instance = this
        ensureAppCheckConfigured(this)
        createChannel()

        if (Build.VERSION.SDK_INT >= 34) {
            ApiCompat.startForeground(
                this,
                NOTIF_ID,
                buildNotification("Siaga (Mode Teks) · Ketuk bola atau bicara"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIF_ID, buildNotification("Siaga (Mode Teks) · Ketuk bola atau bicara"))
        }

        subtitleOverlay = WakanaSubtitleOverlay(this)
        recognizerAvailable = try {
            SpeechRecognizer.isRecognitionAvailable(this)
        } catch (_: Throwable) {
            false
        }

        val greeting = "Iya Anata~ Wakana siap menemani. Ketuk gelembung untuk buka chat transparan atau bicara langsung!"
        val jpGreet = "いつでも呼んでね、あなた♡"
        if (WakanaAssistantState.current().chatHistory.isEmpty()) {
            WakanaAssistantState.appendTurn(isUser = false, textId = greeting, jpLine = jpGreet)
        }
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = WakanaPhase.PASSIVE_WAKE,
                jpLine = jpGreet,
                subtitleId = greeting,
                errorText = "",
                micLevel = 0f,
            )
        }
        syncOverlayNow()
        IosWidgetUpdater.refreshAll(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running || !hasMicPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_STOP -> {
                Prefs.get(this).setWakanaAiAssistantEnabled(false)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_LISTEN_NOW -> {
                openChatPopupInternal(startMic = true)
            }

            ACTION_OPEN_POPUP -> {
                openChatPopupInternal(startMic = false)
            }

            ACTION_CLOSE_POPUP -> {
                stopAudioCapture(send = false)
                WakanaAssistantState.update { it.copy(popupExpanded = false, micLevel = 0f) }
                syncOverlayNow()
                schedulePassiveRestart(400L)
            }

            ACTION_STOP_CAPTURE -> {
                captureStopRequested.set(true)
            }

            ACTION_SUBMIT_TEXT -> {
                val prompt = intent.getStringExtra(EXTRA_USER_TEXT)?.trim().orEmpty()
                if (prompt.isNotEmpty()) {
                    WakanaAssistantState.update { it.copy(popupExpanded = true) }
                    processUserQuery(prompt)
                }
            }

            else -> {
                if (intent?.getBooleanExtra(EXTRA_LISTEN_NOW, false) == true) {
                    openChatPopupInternal(startMic = true)
                } else if (recognizerAvailable) {
                    schedulePassiveRestart(450L)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        running = false
        instance = null
        main.removeCallbacks(restartRunnable)
        stopAudioCapture(send = false)
        stopPassiveListening()
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        subtitleOverlay?.destroy()
        subtitleOverlay = null
        WakanaAiClient.clearHistory()
        WakanaAssistantState.resetSleeping()
        serviceScope.cancel()
        updateWidgetsSafe()
        super.onDestroy()
    }

    private fun openChatPopupInternal(startMic: Boolean) {
        WakanaAssistantState.update { it.copy(popupExpanded = true) }
        syncOverlayNow()
        if (startMic) {
            startDirectMicCapture()
        }
    }

    private fun startDirectMicCapture() {
        if (destroyed) return
        if (!hasMicPermission(this)) {
            WakanaAssistantState.update {
                it.copy(
                    phase = WakanaPhase.ERROR,
                    errorText = "Izin mikrofon belum diberikan, Anata.",
                    popupExpanded = true,
                )
            }
            syncOverlayNow()
            return
        }

        // Toggle: if already capturing, tapping Bicara/Kirim stops & sends immediately
        if (audioCaptureJob?.isActive == true) {
            captureStopRequested.set(true)
            return
        }

        stopPassiveListening()
        captureStopRequested.set(false)

        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                popupExpanded = true,
                phase = WakanaPhase.LISTENING_COMMAND,
                errorText = "",
                micLevel = 0.08f,
                jpLine = "聞いてるよ、あなた♡",
                subtitleId = "Wakana mendengarkan… bicara sekarang ya, Anata.",
            )
        }
        syncOverlayNow()
        updateNotificationText("Mendengarkan suara Anata…")

        audioCaptureJob = serviceScope.launch {
            val wavResult = withContext(Dispatchers.IO) {
                recordAudioToWav()
            }
            if (destroyed) return@launch

            val err = wavResult.errorMessage
            val wav = wavResult.wavBytes
            if (err != null) {
                WakanaAssistantState.update {
                    it.copy(
                        phase = WakanaPhase.ERROR,
                        errorText = err,
                        micLevel = 0f,
                    )
                }
                syncOverlayNow()
                updateNotificationText("Siaga (Mode Teks)")
                schedulePassiveRestart(1200L)
                return@launch
            }

            if (wav == null || wav.size <= 44 + 3200) {
                WakanaAssistantState.update {
                    it.copy(
                        phase = WakanaPhase.PASSIVE_WAKE,
                        micLevel = 0f,
                        subtitleId = "Suara belum terdengar jelas, Anata. Ketuk Bicara atau ketik pesan ya!",
                    )
                }
                syncOverlayNow()
                updateNotificationText("Siaga (Mode Teks)")
                schedulePassiveRestart(600L)
                return@launch
            }

            processAudioQuery(wav)
        }
    }

    private data class CaptureResult(
        val wavBytes: ByteArray? = null,
        val errorMessage: String? = null,
    )

    @SuppressLint("MissingPermission")
    private fun recordAudioToWav(): CaptureResult {
        val sampleRate = 16_000
        val channelCfg = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelCfg, encoding)
            .coerceAtLeast(3200)
        val bufSize = (minBuf * 2).coerceAtLeast(6400)

        var recorder: AudioRecord? = null
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (src in sources) {
            try {
                val candidate = AudioRecord(src, sampleRate, channelCfg, encoding, bufSize)
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    recorder = candidate
                    break
                } else {
                    candidate.release()
                }
            } catch (_: Throwable) {
            }
        }

        if (recorder == null) {
            val msg = if (RecorderService.running) {
                "Mikrofon sedang dipakai Perekam Layar; gunakan kotak ketik di chat ya, Anata."
            } else {
                "Mikrofon gagal dibuka sementara; coba lagi atau ketik pesan ya, Anata."
            }
            return CaptureResult(errorMessage = msg)
        }

        val pcmOut = ByteArrayOutputStream(sampleRate * 2 * 4)
        val shortBuf = ShortArray(1024)
        val startMs = SystemClock.elapsedRealtime()
        var lastVoiceMs = startMs
        var hasVoice = false
        var lastUiPushMs = 0L

        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return CaptureResult(
                    errorMessage = "Rekaman mikrofon belum aktif; silakan ketik pesan atau ulangi, Anata.",
                )
            }

            while (!destroyed && !captureStopRequested.get()) {
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read < 0) break
                if (read == 0) continue

                var sumSq = 0.0
                for (i in 0 until read) {
                    val s = shortBuf[i].toInt()
                    pcmOut.write(s and 0xFF)
                    pcmOut.write((s shr 8) and 0xFF)
                    sumSq += (s * s).toDouble()
                }

                val rms = sqrt(sumSq / read).toFloat()
                val now = SystemClock.elapsedRealtime()
                if (rms > 420f) {
                    hasVoice = true
                    lastVoiceMs = now
                }

                if (now - lastUiPushMs >= 90L) {
                    lastUiPushMs = now
                    val norm = (rms / 4500f).coerceIn(0.06f, 1f)
                    main.post {
                        if (!destroyed && WakanaAssistantState.current().phase == WakanaPhase.LISTENING_COMMAND) {
                            WakanaAssistantState.update { it.copy(micLevel = norm) }
                            subtitleOverlay?.sync(WakanaAssistantState.current())
                        }
                    }
                }

                val elapsed = now - startMs
                if (elapsed >= 9000L) break
                if (hasVoice && elapsed >= 900L && (now - lastVoiceMs) >= 1650L) break
                if (!hasVoice && elapsed >= 5200L) break
            }
        } catch (t: Throwable) {
            Log.e(TAG, "AudioRecord capture error", t)
            return CaptureResult(errorMessage = "Gangguan saat menangkap suara; ketik pesan tetap aktif, Anata.")
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                recorder.release()
            } catch (_: Throwable) {
            }
        }

        val pcmBytes = pcmOut.toByteArray()
        if (pcmBytes.size < 3200) {
            return CaptureResult(wavBytes = null)
        }
        return CaptureResult(wavBytes = buildWavBytes(pcmBytes, sampleRate, channels = 1, bitsPerSample = 16))
    }

    private fun stopAudioCapture(send: Boolean) {
        if (send) {
            captureStopRequested.set(true)
        } else {
            captureStopRequested.set(true)
            audioCaptureJob?.cancel()
            audioCaptureJob = null
        }
    }

    private fun processAudioQuery(wavBytes: ByteArray) {
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                popupExpanded = true,
                phase = WakanaPhase.THINKING,
                micLevel = 0f,
                lastActionNote = "",
                errorText = "",
                subtitleId = "Sebentar ya Anata, Wakana dengarkan & siapkan jawabannya…",
            )
        }
        syncOverlayNow()
        updateNotificationText("Memproses suara Anata…")

        serviceScope.launch {
            try {
                val appHint = withContext(Dispatchers.Default) {
                    WakanaCommandExecutor.listAppNamesHint(this@WakanaVoiceService)
                }
                val (transcript, aiReply) = WakanaAiClient.askAudio(
                    context = this@WakanaVoiceService,
                    wavBytes = wavBytes,
                    installedAppsHint = appHint,
                )
                val actionNote = withContext(Dispatchers.Main.immediate) {
                    WakanaCommandExecutor.execute(this@WakanaVoiceService, aiReply)
                }
                if (destroyed) return@launch
                WakanaAssistantState.appendTurn(isUser = true, textId = transcript)
                publishTextReply(
                    userText = transcript,
                    jpLine = aiReply.subtitleJp,
                    replyId = aiReply.replyId,
                    actionNote = actionNote,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Wakana audio Gemini request timed out", e)
                showAiError("Koneksi AI habis waktu. Coba lagi sebentar ya, Anata.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ServerException) {
                Log.e(TAG, "Wakana Gemini ServerException", e)
                showAiError(e.localizedMessage ?: "Gagal menghubungi server Gemini / App Check.")
            } catch (e: Exception) {
                Log.e(TAG, "Wakana Gemini audio error", e)
                showAiError(e.localizedMessage ?: "Terjadi kesalahan saat memproses suara.")
            }
        }
    }

    private fun processUserQuery(userText: String) {
        stopAudioCapture(send = false)
        stopPassiveListening()
        WakanaAssistantState.appendTurn(isUser = true, textId = userText)
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = WakanaPhase.THINKING,
                micLevel = 0f,
                lastUserText = userText,
                lastActionNote = "",
                errorText = "",
                subtitleId = "Iya Anata, sebentar Wakana cek dulu…",
            )
        }
        syncOverlayNow()
        updateNotificationText("Memproses: ${userText.take(40)}")

        serviceScope.launch {
            try {
                val appHint = withContext(Dispatchers.Default) {
                    WakanaCommandExecutor.listAppNamesHint(this@WakanaVoiceService)
                }
                val aiReply = WakanaAiClient.ask(
                    context = this@WakanaVoiceService,
                    userUtterance = userText,
                    installedAppsHint = appHint,
                )
                val actionNote = withContext(Dispatchers.Main.immediate) {
                    WakanaCommandExecutor.execute(this@WakanaVoiceService, aiReply)
                }
                if (destroyed) return@launch
                publishTextReply(
                    userText = userText,
                    jpLine = aiReply.subtitleJp,
                    replyId = aiReply.replyId,
                    actionNote = actionNote,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Wakana Gemini request timed out", e)
                showAiError("Koneksi AI habis waktu. Coba lagi sebentar ya, Anata.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ServerException) {
                Log.e(TAG, "Wakana Gemini ServerException", e)
                showAiError(e.localizedMessage ?: "Gagal menghubungi server Gemini / App Check.")
            } catch (e: Exception) {
                Log.e(TAG, "Wakana Gemini error", e)
                showAiError(e.localizedMessage ?: "Terjadi kesalahan saat memproses permintaan.")
            }
        }
    }

    private fun publishTextReply(
        userText: String,
        jpLine: String,
        replyId: String,
        actionNote: String,
    ) {
        if (destroyed) return
        WakanaAssistantState.appendTurn(
            isUser = false,
            textId = replyId,
            jpLine = jpLine,
            actionNote = actionNote,
        )
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = WakanaPhase.PASSIVE_WAKE,
                lastUserText = userText,
                jpLine = jpLine,
                subtitleId = replyId,
                lastActionNote = actionNote,
                errorText = "",
                micLevel = 0f,
            )
        }
        updateNotificationText("Siaga (Mode Teks) · Chat aktif")
        syncOverlayNow()
        schedulePassiveRestart(650L)
    }

    private fun showAiError(message: String) {
        if (destroyed) return
        updateNotificationText("Siaga · Error koneksi AI")
        WakanaAssistantState.appendTurn(isUser = false, textId = "Maaf Anata… $message")
        WakanaAssistantState.update {
            it.copy(
                phase = WakanaPhase.ERROR,
                errorText = message,
                subtitleId = "",
                micLevel = 0f,
            )
        }
        syncOverlayNow()
        schedulePassiveRestart(1600L)
    }

    private fun schedulePassiveRestart(delayMs: Long) {
        if (destroyed || !recognizerAvailable) return
        main.removeCallbacks(restartRunnable)
        main.postDelayed(restartRunnable, delayMs)
    }

    private fun startPassiveWakeCycle() {
        if (destroyed || !recognizerAvailable || !hasMicPermission(this)) return
        val phase = WakanaAssistantState.current().phase
        if (phase == WakanaPhase.THINKING || phase == WakanaPhase.LISTENING_COMMAND) return
        if (audioCaptureJob?.isActive == true || RecorderService.running) {
            schedulePassiveRestart(2400L)
            return
        }
        stopPassiveListening()
        try {
            val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
                it.setRecognitionListener(recognitionListener)
                recognizer = it
            }
            val recIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            listeningPassive = true
            sr.startListening(recIntent)
        } catch (_: Throwable) {
            // Silently disable optional wake word if device SpeechRecognizer cannot bind; AudioRecord mic still works 100%
            listeningPassive = false
            recognizerAvailable = false
        }
    }

    private fun stopPassiveListening() {
        main.removeCallbacks(restartRunnable)
        if (listeningPassive) {
            listeningPassive = false
            try {
                recognizer?.cancel()
            } catch (_: Throwable) {
            }
        }
    }

    private fun syncOverlayNow() {
        subtitleOverlay?.sync(WakanaAssistantState.current())
    }

    private fun updateWidgetsSafe() {
        try {
            IosWidgetUpdater.refreshAll(this)
        } catch (_: Throwable) {
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Wakana Kinme AI Assistant",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            description = "Menjaga mode panggil istri tercinta Wakana Kinme tetap aktif"
        }
        nm.createNotificationChannel(ch)
    }

    private fun updateNotificationText(statusText: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.notify(NOTIF_ID, buildNotification(statusText))
        } catch (_: Throwable) {
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val popupIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakanaVoiceService::class.java).setAction(ACTION_OPEN_POPUP),
            flags,
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, WakanaVoiceService::class.java).setAction(ACTION_STOP),
            flags,
        )
        val b = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Wakana Kinme · Istri AI")
            .setContentText(statusText)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_stat_w),
                    "Buka Chat",
                    popupIntent,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_stat_w),
                    "Tidurkan",
                    stopIntent,
                ).build(),
            )
            .build()
    }

    companion object {
        private const val TAG = "WakanaVoiceService"
        private const val CHANNEL_ID = "wakana_ai_voice"
        private const val NOTIF_ID = 1042

        const val ACTION_STOP = "com.wakanakinme.aiservise.ai.STOP"
        const val ACTION_LISTEN_NOW = "com.wakanakinme.aiservise.ai.LISTEN_NOW"
        const val ACTION_OPEN_POPUP = "com.wakanakinme.aiservise.ai.OPEN_POPUP"
        const val ACTION_CLOSE_POPUP = "com.wakanakinme.aiservise.ai.CLOSE_POPUP"
        const val ACTION_STOP_CAPTURE = "com.wakanakinme.aiservise.ai.STOP_CAPTURE"
        const val ACTION_SUBMIT_TEXT = "com.wakanakinme.aiservise.ai.SUBMIT_TEXT"
        const val EXTRA_LISTEN_NOW = "listen_now"
        const val EXTRA_USER_TEXT = "user_text"

        @JvmField
        @Volatile
        var running: Boolean = false

        @Volatile
        private var instance: WakanaVoiceService? = null

        private val WAKE_ALIASES = listOf(
            "wakana kinme",
            "wakana",
            "wakhana",
            "wakanna",
            "wahana",
            "bakana",
        )

        fun normalizeWake(raw: String): String =
            raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

        fun extractAfterWakeWord(raw: String): String? {
            val lower = raw.lowercase(Locale.ROOT)
            for (alias in WAKE_ALIASES) {
                val idx = lower.indexOf(alias)
                if (idx >= 0) {
                    return raw.substring(idx + alias.length)
                        .trimStart(',', '.', '!', '?', ':', ' ')
                }
            }
            return null
        }

        fun hasMicPermission(ctx: Context): Boolean =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

        @JvmStatic
        fun setEnabled(ctx: Context, enabled: Boolean, listenNow: Boolean = false) {
            val appCtx = ctx.applicationContext
            if (!enabled) {
                Prefs.get(appCtx).setWakanaAiAssistantEnabled(false)
                try {
                    appCtx.stopService(Intent(appCtx, WakanaVoiceService::class.java))
                } catch (_: Throwable) {
                }
                WakanaAssistantState.resetSleeping()
                IosWidgetUpdater.refreshAll(appCtx)
                return
            }

            if (!hasMicPermission(appCtx)) {
                val permIntent = Intent(appCtx, WakanaVoicePermissionActivity::class.java).apply {
                    putExtra(WakanaVoicePermissionActivity.EXTRA_LISTEN_NOW, listenNow)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    appCtx.startActivity(permIntent)
                } catch (_: Throwable) {
                }
                return
            }

            Prefs.get(appCtx).setWakanaAiAssistantEnabled(true)
            startInternal(appCtx, listenNow = listenNow)
        }

        internal fun startInternal(ctx: Context, listenNow: Boolean) {
            val i = Intent(ctx, WakanaVoiceService::class.java).apply {
                putExtra(EXTRA_LISTEN_NOW, listenNow)
            }
            try {
                if (Build.VERSION.SDK_INT >= 26) {
                    ctx.startForegroundService(i)
                } else {
                    ctx.startService(i)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Gagal menyalakan WakanaVoiceService", t)
            }
        }

        @JvmStatic
        fun openChatPopup(ctx: Context) {
            val appCtx = ctx.applicationContext
            if (!running) {
                setEnabled(appCtx, true, listenNow = false)
                WakanaAssistantState.update { it.copy(popupExpanded = true) }
                Handler(Looper.getMainLooper()).postDelayed({
                    instance?.openChatPopupInternal(startMic = false)
                }, 260L)
                return
            }
            instance?.openChatPopupInternal(startMic = false) ?: run {
                val i = Intent(appCtx, WakanaVoiceService::class.java).setAction(ACTION_OPEN_POPUP)
                try {
                    if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(i) else appCtx.startService(i)
                } catch (_: Throwable) {
                }
            }
        }

        @JvmStatic
        fun closeChatPopup(ctx: Context) {
            val appCtx = ctx.applicationContext
            instance?.let {
                it.stopAudioCapture(send = false)
                WakanaAssistantState.update { s -> s.copy(popupExpanded = false, micLevel = 0f) }
                it.syncOverlayNow()
                it.schedulePassiveRestart(400L)
            } ?: run {
                WakanaAssistantState.update { s -> s.copy(popupExpanded = false, micLevel = 0f) }
                if (running) {
                    val i = Intent(appCtx, WakanaVoiceService::class.java).setAction(ACTION_CLOSE_POPUP)
                    try {
                        appCtx.startService(i)
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        @JvmStatic
        fun stopVoiceCaptureNow(ctx: Context) {
            val inst = instance
            if (inst != null) {
                inst.captureStopRequested.set(true)
            } else if (running) {
                try {
                    ctx.applicationContext.startService(
                        Intent(ctx, WakanaVoiceService::class.java).setAction(ACTION_STOP_CAPTURE),
                    )
                } catch (_: Throwable) {
                }
            }
        }

        @JvmStatic
        fun triggerCommandListen(ctx: Context) {
            val appCtx = ctx.applicationContext
            if (!running) {
                setEnabled(appCtx, true, listenNow = true)
                return
            }
            instance?.openChatPopupInternal(startMic = true) ?: run {
                val i = Intent(appCtx, WakanaVoiceService::class.java).setAction(ACTION_LISTEN_NOW)
                try {
                    if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(i) else appCtx.startService(i)
                } catch (_: Throwable) {
                }
            }
        }

        @JvmStatic
        fun setCaptureHidden(hidden: Boolean) {
            val inst = instance ?: return
            inst.main.post {
                inst.subtitleOverlay?.setCaptureHidden(hidden)
            }
        }

        @JvmStatic
        fun submitUserText(ctx: Context, text: String) {
            val appCtx = ctx.applicationContext
            val clean = text.trim()
            if (clean.isEmpty()) return
            val inst = instance
            if (inst != null && running) {
                inst.processUserQuery(clean)
                return
            }
            if (hasMicPermission(appCtx) && Prefs.get(appCtx).wakanaAiAssistantEnabled()) {
                val i = Intent(appCtx, WakanaVoiceService::class.java).apply {
                    action = ACTION_SUBMIT_TEXT
                    putExtra(EXTRA_USER_TEXT, clean)
                }
                try {
                    if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(i) else appCtx.startService(i)
                } catch (_: Throwable) {
                }
            } else {
                runOneShotTextQuery(appCtx, clean)
            }
        }

        private fun runOneShotTextQuery(appCtx: Context, userText: String) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                WakanaAssistantState.appendTurn(isUser = true, textId = userText)
                WakanaAssistantState.update {
                    it.copy(
                        lastUserText = userText,
                        phase = WakanaPhase.THINKING,
                        errorText = "",
                        subtitleId = "Sebentar ya Anata, Wakana proses dulu…",
                    )
                }
                try {
                    val hint = withContext(Dispatchers.Default) {
                        WakanaCommandExecutor.listAppNamesHint(appCtx)
                    }
                    val reply = WakanaAiClient.ask(appCtx, userText, hint)
                    val note = WakanaCommandExecutor.execute(appCtx, reply)
                    WakanaAssistantState.appendTurn(
                        isUser = false,
                        textId = reply.replyId,
                        jpLine = reply.subtitleJp,
                        actionNote = note,
                    )
                    WakanaAssistantState.update {
                        it.copy(
                            phase = if (Prefs.get(appCtx).wakanaAiAssistantEnabled()) WakanaPhase.PASSIVE_WAKE else WakanaPhase.SLEEPING,
                            jpLine = reply.subtitleJp,
                            subtitleId = reply.replyId,
                            lastActionNote = note,
                            errorText = "",
                        )
                    }
                } catch (e: TimeoutCancellationException) {
                    WakanaAssistantState.appendTurn(isUser = false, textId = "Koneksi AI habis waktu. Coba lagi ya, Anata.")
                    WakanaAssistantState.update {
                        it.copy(phase = WakanaPhase.ERROR, errorText = "Koneksi AI habis waktu. Coba lagi ya, Anata.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Gagal memproses AI."
                    WakanaAssistantState.appendTurn(isUser = false, textId = msg)
                    WakanaAssistantState.update {
                        it.copy(phase = WakanaPhase.ERROR, errorText = msg)
                    }
                }
            }
        }

        private fun buildWavBytes(
            pcmData: ByteArray,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int,
        ): ByteArray {
            val totalAudioLen = pcmData.size
            val totalDataLen = totalAudioLen + 36
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val header = ByteArray(44)

            header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
            header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
            header[4] = (totalDataLen and 0xff).toByte()
            header[5] = ((totalDataLen shr 8) and 0xff).toByte()
            header[6] = ((totalDataLen shr 16) and 0xff).toByte()
            header[7] = ((totalDataLen shr 24) and 0xff).toByte()
            header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
            header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
            header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
            header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
            header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
            header[20] = 1; header[21] = 0 // PCM
            header[22] = channels.toByte(); header[23] = 0
            header[24] = (sampleRate and 0xff).toByte()
            header[25] = ((sampleRate shr 8) and 0xff).toByte()
            header[26] = ((sampleRate shr 16) and 0xff).toByte()
            header[27] = ((sampleRate shr 24) and 0xff).toByte()
            header[28] = (byteRate and 0xff).toByte()
            header[29] = ((byteRate shr 8) and 0xff).toByte()
            header[30] = ((byteRate shr 16) and 0xff).toByte()
            header[31] = ((byteRate shr 24) and 0xff).toByte()
            header[32] = blockAlign.toByte(); header[33] = 0
            header[34] = bitsPerSample.toByte(); header[35] = 0
            header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
            header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
            header[40] = (totalAudioLen and 0xff).toByte()
            header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
            header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
            header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

            val out = ByteArray(44 + totalAudioLen)
            System.arraycopy(header, 0, out, 0, 44)
            System.arraycopy(pcmData, 0, out, 44, totalAudioLen)
            return out
        }
    }
}
