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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sleepable Foreground Service ("Mode Panggil Istri Tercinta") powering Wakana Kinme AI assistant.
 * When OFF, nothing runs (0% CPU/RAM/mic/network).
 * When ON:
 * - Replies strictly in pure text inside a translucent pop-up chat overlay (no robotic TTS).
 * - Supports hands-free continuous conversation: after Wakana replies in voice chat, she
 *   automatically listens for Anata's next reply without needing to tap "Bicara" each turn.
 * - Supports always-on wake-word ("Wakana <perintah>") via SpeechRecognizer (never cutting off
 *   mid-sentence on partial results) with automatic Hardware AudioRecord VAD fallback if
 *   SpeechRecognizer is unavailable on the device.
 */
class WakanaVoiceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)

    private var subtitleOverlay: WakanaSubtitleOverlay? = null
    private var recognizer: SpeechRecognizer? = null
    private var recognizerAvailable = false
    private var usingOnDeviceRecognizer = false
    private var onDeviceFailed = false
    private var listeningPassive = false
    private var wakeHeardInCycle = false
    private var consecutiveHardErrors = 0
    private var useVadStandby = false
    private var destroyed = false
    private var restartBackoffMs = 550L

    private var audioCaptureJob: Job? = null
    private var vadStandbyJob: Job? = null
    private val captureStopRequested = AtomicBoolean(false)

    private val restartRunnable = Runnable { startPassiveWakeCycle() }
    private val speechReadyWatchdog = Runnable {
        if (!destroyed && listeningPassive) {
            // Device SpeechRecognizer stalled silently without calling onReadyForSpeech
            listeningPassive = false
            destroyRecognizerInstance()
            enableVadStandbyFallback()
        }
    }
    private val followUpListenRunnable = Runnable {
        if (!destroyed && Prefs.get(this).wakanaAutoVoiceContinue() && !RecorderService.running) {
            val phase = WakanaAssistantState.current().phase
            if (phase == WakanaPhase.PASSIVE_WAKE && audioCaptureJob?.isActive != true) {
                startDirectMicCapture(isFollowUp = true)
            }
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            main.removeCallbacks(speechReadyWatchdog)
            restartBackoffMs = 450L
            wakeHeardInCycle = false
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            listeningPassive = false
        }

        override fun onError(error: Int) {
            main.removeCallbacks(speechReadyWatchdog)
            listeningPassive = false
            val heardWake = wakeHeardInCycle
            wakeHeardInCycle = false
            if (WakanaAssistantState.current().wakeHearing) {
                WakanaAssistantState.update { it.copy(wakeHearing = false, micLevel = 0f) }
                syncOverlayNow()
            }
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

            if (heardWake) {
                // Anata clearly said "Wakana" before SpeechRecognizer stopped: open direct mic so she isn't ignored!
                openChatPopupInternal(startMic = true)
                return
            }

            val isSilenceOrNoMatch = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            if (isSilenceOrNoMatch) {
                consecutiveHardErrors = 0
                restartBackoffMs = 350L
                schedulePassiveRestart(restartBackoffMs)
                return
            }

            // Hard error handling: fall back from on-device to cloud recognizer, then to Hardware VAD standby
            if (usingOnDeviceRecognizer &&
                (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT ||
                    error == SpeechRecognizer.ERROR_CLIENT)
            ) {
                onDeviceFailed = true
                destroyRecognizerInstance()
                schedulePassiveRestart(350L)
                return
            }

            consecutiveHardErrors++
            if (error == SpeechRecognizer.ERROR_CLIENT ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
            ) {
                destroyRecognizerInstance()
            }

            if (consecutiveHardErrors >= 3) {
                enableVadStandbyFallback()
                return
            }

            restartBackoffMs = (restartBackoffMs * 2).coerceAtMost(3500L)
            schedulePassiveRestart(restartBackoffMs)
        }

        override fun onResults(results: Bundle?) {
            listeningPassive = false
            consecutiveHardErrors = 0
            val hadWakePartial = wakeHeardInCycle
            wakeHeardInCycle = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            if (WakanaAssistantState.current().wakeHearing) {
                WakanaAssistantState.update { it.copy(wakeHearing = false, micLevel = 0f) }
            }
            if (matches.isEmpty()) {
                if (hadWakePartial) {
                    openChatPopupInternal(startMic = true)
                } else {
                    schedulePassiveRestart(350L)
                }
                return
            }

            var extractedMatch: String? = null
            for (candidate in matches) {
                val res = extractAfterWakeWord(candidate)
                if (res != null) {
                    extractedMatch = res
                    break
                }
            }

            when {
                extractedMatch != null && extractedMatch.isBlank() -> {
                    openChatPopupInternal(startMic = true)
                }
                extractedMatch != null -> {
                    WakanaAssistantState.update { it.copy(popupExpanded = true) }
                    processUserQuery(extractedMatch, fromVoice = true)
                }
                hadWakePartial -> {
                    val best = matches.firstOrNull()?.trim().orEmpty()
                    if (best.length >= 4) {
                        WakanaAssistantState.update { it.copy(popupExpanded = true) }
                        processUserQuery(best, fromVoice = true)
                    } else {
                        openChatPopupInternal(startMic = true)
                    }
                }
                else -> {
                    schedulePassiveRestart(300L)
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            if (matches.isEmpty()) return
            if (WakanaAssistantState.current().phase != WakanaPhase.PASSIVE_WAKE) return

            // Highlight visually when "Wakana" is heard, WITHOUT cancelling SpeechRecognizer mid-sentence!
            if (!wakeHeardInCycle && matches.any { containsWakeAlias(it) }) {
                wakeHeardInCycle = true
                WakanaAssistantState.update {
                    it.copy(
                        wakeHearing = true,
                        micLevel = 0.55f,
                        subtitleId = "Mendengar 'Wakana'… teruskan perintahnya, Anata ♡",
                    )
                }
                syncOverlayNow()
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
                buildNotification("Siaga (Panggil \"Wakana\") · Ngobrol Otomatis"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIF_ID, buildNotification("Siaga (Panggil \"Wakana\") · Ngobrol Otomatis"))
        }

        subtitleOverlay = WakanaSubtitleOverlay(this)
        recognizerAvailable = try {
            SpeechRecognizer.isRecognitionAvailable(this)
        } catch (_: Throwable) {
            false
        }
        useVadStandby = !recognizerAvailable
        val autoContinue = Prefs.get(this).wakanaAutoVoiceContinue()

        val greeting = "Iya Anata~ Panggil \"Wakana…\" kapan saja, atau ketuk Bicara sekali lalu ngobrol terus tanpa klik lagi!"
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
                autoVoiceContinue = autoContinue,
                wakeHearing = false,
                passiveVadMode = useVadStandby,
            )
        }
        syncOverlayNow()
        IosWidgetUpdater.refreshAll(this)
        schedulePassiveRestart(450L)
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
                cancelFollowUp()
                stopAudioCapture(send = false)
                WakanaAssistantState.update { it.copy(popupExpanded = false, micLevel = 0f, wakeHearing = false) }
                syncOverlayNow()
                schedulePassiveRestart(400L)
            }

            ACTION_STOP_CAPTURE -> {
                captureStopRequested.set(true)
            }

            ACTION_TOGGLE_AUTO_VOICE -> {
                toggleAutoVoiceContinueInternal()
            }

            ACTION_PAUSE_FOLLOWUP -> {
                cancelFollowUp()
            }

            ACTION_SUBMIT_TEXT -> {
                val prompt = intent.getStringExtra(EXTRA_USER_TEXT)?.trim().orEmpty()
                if (prompt.isNotEmpty()) {
                    WakanaAssistantState.update { it.copy(popupExpanded = true) }
                    processUserQuery(prompt, fromVoice = false)
                }
            }

            else -> {
                if (intent?.getBooleanExtra(EXTRA_LISTEN_NOW, false) == true) {
                    openChatPopupInternal(startMic = true)
                } else {
                    schedulePassiveRestart(400L)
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
        cancelFollowUp()
        stopAudioCapture(send = false)
        stopVadStandby()
        stopPassiveListening()
        destroyRecognizerInstance()
        subtitleOverlay?.destroy()
        subtitleOverlay = null
        WakanaAiClient.clearHistory()
        WakanaAssistantState.resetSleeping()
        serviceScope.cancel()
        updateWidgetsSafe()
        super.onDestroy()
    }

    private fun toggleAutoVoiceContinueInternal() {
        val next = !Prefs.get(this).wakanaAutoVoiceContinue()
        Prefs.get(this).setWakanaAutoVoiceContinue(next)
        WakanaAssistantState.update { it.copy(autoVoiceContinue = next) }
        if (!next) {
            cancelFollowUp()
            stopPassiveListening()
            stopVadStandby()
            updateNotificationText("Mode Manual · Ketuk Bicara atau ketik")
        } else {
            updateNotificationText("Siaga (Panggil \"Wakana\") · Ngobrol Otomatis")
            schedulePassiveRestart(350L)
        }
        syncOverlayNow()
    }

    private fun cancelFollowUp() {
        main.removeCallbacks(followUpListenRunnable)
    }

    private fun openChatPopupInternal(startMic: Boolean) {
        WakanaAssistantState.update { it.copy(popupExpanded = true) }
        syncOverlayNow()
        if (startMic) {
            startDirectMicCapture(isFollowUp = false)
        } else {
            schedulePassiveRestart(450L)
        }
    }

    private fun startDirectMicCapture(isFollowUp: Boolean) {
        if (destroyed) return
        cancelFollowUp()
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

        val hadPassiveMic = listeningPassive || (vadStandbyJob?.isActive == true)
        stopPassiveListening()
        stopVadStandby()
        captureStopRequested.set(false)

        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                popupExpanded = if (isFollowUp) it.popupExpanded else true,
                phase = WakanaPhase.LISTENING_COMMAND,
                wakeHearing = false,
                errorText = "",
                micLevel = 0.08f,
                jpLine = "聞いてるよ、あなた♡",
                subtitleId = if (isFollowUp) {
                    "Wakana masih mendengarkan… lanjut bicara saja, Anata ♡"
                } else {
                    "Wakana mendengarkan… bicara sekarang ya, Anata."
                },
            )
        }
        syncOverlayNow()
        updateNotificationText(if (isFollowUp) "Menunggu balasan Anata…" else "Mendengarkan suara Anata…")

        audioCaptureJob = serviceScope.launch {
            if (hadPassiveMic) {
                // Give OS audio stack a brief beat to release SpeechRecognizer / standby AudioRecord
                delay(140L)
            }
            val wavResult = withContext(Dispatchers.IO) {
                recordAudioToWav(
                    maxSilenceBeforeSpeechMs = if (isFollowUp) 3800L else 5000L,
                )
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
                val quietMsg = if (isFollowUp) {
                    "Siaga · Panggil \"Wakana…\" kapan saja untuk lanjut mengobrol ♡"
                } else {
                    "Suara belum terdengar jelas, Anata. Panggil \"Wakana\", ketuk Bicara, atau ketik pesan ya!"
                }
                WakanaAssistantState.update {
                    it.copy(
                        phase = WakanaPhase.PASSIVE_WAKE,
                        micLevel = 0f,
                        subtitleId = quietMsg,
                    )
                }
                syncOverlayNow()
                updateNotificationText("Siaga (Panggil \"Wakana\")")
                schedulePassiveRestart(350L)
                return@launch
            }

            processAudioQuery(wav, wakeRequired = false)
        }
    }

    private data class CaptureResult(
        val wavBytes: ByteArray? = null,
        val errorMessage: String? = null,
    )

    @SuppressLint("MissingPermission")
    private fun openMicAudioRecord(sampleRate: Int, bufSize: Int): AudioRecord? {
        val channelCfg = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val sources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
        )
        for (src in sources) {
            try {
                val candidate = AudioRecord(src, sampleRate, channelCfg, encoding, bufSize)
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return candidate
                } else {
                    candidate.release()
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun recordAudioToWav(maxSilenceBeforeSpeechMs: Long): CaptureResult {
        val sampleRate = 16_000
        val channelCfg = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelCfg, encoding)
            .coerceAtLeast(3200)
        val bufSize = (minBuf * 2).coerceAtLeast(6400)

        val recorder = openMicAudioRecord(sampleRate, bufSize)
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
        var noiseFloor = 130f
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
                val elapsed = now - startMs
                val speechThreshold = (noiseFloor * 2.1f).coerceIn(180f, 520f)
                if (elapsed < 180L && !hasVoice) {
                    noiseFloor = noiseFloor * 0.7f + rms * 0.3f
                } else if (rms > speechThreshold) {
                    hasVoice = true
                    lastVoiceMs = now
                } else if (!hasVoice) {
                    noiseFloor = noiseFloor * 0.90f + rms * 0.10f
                }

                if (now - lastUiPushMs >= 90L) {
                    lastUiPushMs = now
                    val norm = (rms / 3200f).coerceIn(0.06f, 1f)
                    main.post {
                        if (!destroyed && WakanaAssistantState.current().phase == WakanaPhase.LISTENING_COMMAND) {
                            WakanaAssistantState.update { it.copy(micLevel = norm) }
                            subtitleOverlay?.sync(WakanaAssistantState.current())
                        }
                    }
                }

                if (elapsed >= 8500L) break
                if (hasVoice && elapsed >= 650L && (now - lastVoiceMs) >= 950L) break
                if (!hasVoice && elapsed >= maxSilenceBeforeSpeechMs) break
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

        if (!hasVoice) {
            return CaptureResult(wavBytes = null)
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

    private fun processAudioQuery(wavBytes: ByteArray, wakeRequired: Boolean) {
        if (!wakeRequired) {
            WakanaAssistantState.update {
                it.copy(
                    enabled = true,
                    popupExpanded = true,
                    phase = WakanaPhase.THINKING,
                    wakeHearing = false,
                    micLevel = 0f,
                    lastActionNote = "",
                    errorText = "",
                    subtitleId = "Sebentar ya Anata, Wakana dengarkan & siapkan jawabannya…",
                )
            }
            syncOverlayNow()
            updateNotificationText("Memproses suara Anata…")
        }

        serviceScope.launch {
            try {
                val appHint = withContext(Dispatchers.Default) {
                    WakanaCommandExecutor.listAppNamesHint(this@WakanaVoiceService)
                }
                val (transcript, aiReply) = WakanaAiClient.askAudio(
                    context = this@WakanaVoiceService,
                    wavBytes = wavBytes,
                    installedAppsHint = appHint,
                    wakeRequired = wakeRequired,
                )
                if (destroyed) return@launch

                if (aiReply.actionType.equals("ignore", ignoreCase = true)) {
                    // Background chatter did not call Wakana — quietly return to VAD standby
                    WakanaAssistantState.update { it.copy(phase = WakanaPhase.PASSIVE_WAKE, micLevel = 0f, wakeHearing = false) }
                    schedulePassiveRestart(200L)
                    return@launch
                }

                val actLower = aiReply.actionType.lowercase(Locale.ROOT)
                val willOpenExternal = actLower == "play_youtube" || actLower == "send_message" || actLower == "open_app" || actLower == "search_web" || actLower == "translate_screen"
                if (willOpenExternal) {
                    // Shrink popup to corner orb BEFORE launching YouTube/WhatsApp so overlay never blocks taps or Accessibility window inspection
                    WakanaAssistantState.update { it.copy(popupExpanded = false) }
                    syncOverlayNow()
                }

                val actionNote = withContext(Dispatchers.Main.immediate) {
                    WakanaCommandExecutor.execute(this@WakanaVoiceService, aiReply)
                }
                if (destroyed) return@launch
                if (wakeRequired && !willOpenExternal) {
                    WakanaAssistantState.update { it.copy(popupExpanded = true) }
                }
                WakanaAssistantState.appendTurn(isUser = true, textId = transcript)
                publishTextReply(
                    userText = transcript,
                    jpLine = aiReply.subtitleJp,
                    replyId = aiReply.replyId,
                    actionNote = actionNote,
                    actionType = aiReply.actionType,
                    fromVoice = true,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Wakana audio Gemini request timed out", e)
                if (wakeRequired) {
                    schedulePassiveRestart(1000L)
                } else {
                    showAiError("Koneksi AI habis waktu. Coba lagi sebentar ya, Anata.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ServerException) {
                Log.e(TAG, "Wakana Gemini ServerException", e)
                if (wakeRequired) {
                    schedulePassiveRestart(1500L)
                } else {
                    showAiError(e.localizedMessage ?: "Gagal menghubungi server Gemini / App Check.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Wakana Gemini audio error", e)
                if (wakeRequired) {
                    schedulePassiveRestart(1200L)
                } else {
                    showAiError(e.localizedMessage ?: "Terjadi kesalahan saat memproses suara.")
                }
            }
        }
    }

    private fun processUserQuery(userText: String, fromVoice: Boolean) {
        cancelFollowUp()
        stopAudioCapture(send = false)
        stopVadStandby()
        stopPassiveListening()
        WakanaAssistantState.appendTurn(isUser = true, textId = userText)
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = WakanaPhase.THINKING,
                wakeHearing = false,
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
                val actLower = aiReply.actionType.lowercase(Locale.ROOT)
                val willOpenExternal = actLower == "play_youtube" || actLower == "send_message" || actLower == "open_app" || actLower == "search_web" || actLower == "translate_screen"
                if (willOpenExternal) {
                    WakanaAssistantState.update { it.copy(popupExpanded = false) }
                    syncOverlayNow()
                }
                val actionNote = withContext(Dispatchers.Main.immediate) {
                    WakanaCommandExecutor.execute(this@WakanaVoiceService, aiReply)
                }
                if (destroyed) return@launch
                publishTextReply(
                    userText = userText,
                    jpLine = aiReply.subtitleJp,
                    replyId = aiReply.replyId,
                    actionNote = actionNote,
                    actionType = aiReply.actionType,
                    fromVoice = fromVoice,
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
        actionType: String,
        fromVoice: Boolean,
    ) {
        if (destroyed) return
        val autoContinue = Prefs.get(this).wakanaAutoVoiceContinue()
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
                wakeHearing = false,
                micLevel = 0f,
                autoVoiceContinue = autoContinue,
            )
        }
        syncOverlayNow()

        val actLower = actionType.lowercase(Locale.ROOT)
        val launchedExternalAppOrMedia = actLower == "play_youtube" || actLower == "open_app" || actLower == "send_message" || actLower == "translate_screen"

        if (autoContinue && fromVoice && !launchedExternalAppOrMedia && !RecorderService.running) {
            // Stay in continuous voice conversation without forcing Anata to tap "Bicara" again!
            updateNotificationText("Mengobrol aktif · Lanjut bicara saja")
            cancelFollowUp()
            main.postDelayed(followUpListenRunnable, 420L)
        } else {
            // Return to always-on "Wakana..." wake word detection (especially after opening YouTube/WhatsApp/apps)
            updateNotificationText(
                if (autoContinue) "Siaga · Panggil \"Wakana…\"" else "Mode Manual · Ketuk Bicara",
            )
            schedulePassiveRestart(350L)
        }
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
                wakeHearing = false,
                micLevel = 0f,
            )
        }
        syncOverlayNow()
        schedulePassiveRestart(1600L)
    }

    private fun schedulePassiveRestart(delayMs: Long) {
        if (destroyed || !Prefs.get(this).wakanaAutoVoiceContinue()) return
        main.removeCallbacks(restartRunnable)
        main.postDelayed(restartRunnable, delayMs)
    }

    private fun enableVadStandbyFallback() {
        useVadStandby = true
        stopPassiveListening()
        destroyRecognizerInstance()
        WakanaAssistantState.update { it.copy(passiveVadMode = true) }
        syncOverlayNow()
        schedulePassiveRestart(500L)
    }

    private fun startPassiveWakeCycle() {
        if (destroyed || !hasMicPermission(this)) return
        if (!Prefs.get(this).wakanaAutoVoiceContinue()) return
        val phase = WakanaAssistantState.current().phase
        if (phase == WakanaPhase.THINKING || phase == WakanaPhase.LISTENING_COMMAND) return
        if (audioCaptureJob?.isActive == true || RecorderService.running) {
            schedulePassiveRestart(2400L)
            return
        }

        if (useVadStandby || !recognizerAvailable) {
            startVadStandbyLoop()
            return
        }

        stopVadStandby()
        stopPassiveListening()
        try {
            val sr = recognizer ?: createPreferredRecognizer().also {
                it.setRecognitionListener(recognitionListener)
                recognizer = it
            }
            val recIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            }
            wakeHeardInCycle = false
            listeningPassive = true
            sr.startListening(recIntent)
            main.removeCallbacks(speechReadyWatchdog)
            main.postDelayed(speechReadyWatchdog, 2800L)
        } catch (_: Throwable) {
            main.removeCallbacks(speechReadyWatchdog)
            listeningPassive = false
            destroyRecognizerInstance()
            consecutiveHardErrors++
            if (consecutiveHardErrors >= 2) {
                enableVadStandbyFallback()
            } else {
                schedulePassiveRestart(1000L)
            }
        }
    }

    private fun createPreferredRecognizer(): SpeechRecognizer {
        if (!onDeviceFailed && Build.VERSION.SDK_INT >= 33) {
            try {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                    usingOnDeviceRecognizer = true
                    return SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                }
            } catch (_: Throwable) {
            }
        }
        usingOnDeviceRecognizer = false
        return SpeechRecognizer.createSpeechRecognizer(this)
    }

    private fun destroyRecognizerInstance() {
        main.removeCallbacks(speechReadyWatchdog)
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        usingOnDeviceRecognizer = false
    }

    private fun stopPassiveListening() {
        main.removeCallbacks(restartRunnable)
        main.removeCallbacks(speechReadyWatchdog)
        wakeHeardInCycle = false
        if (listeningPassive) {
            listeningPassive = false
            try {
                recognizer?.cancel()
            } catch (_: Throwable) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startVadStandbyLoop() {
        if (vadStandbyJob?.isActive == true || destroyed || RecorderService.running) return
        WakanaAssistantState.update { it.copy(passiveVadMode = true) }

        vadStandbyJob = serviceScope.launch {
            val wavBytes = withContext(Dispatchers.IO) {
                captureNextVadUtterance()
            }
            if (destroyed || !isActive) return@launch
            if (wavBytes == null) {
                // Mic temporarily busy or stopped; retry gently if still in passive wake
                val ph = WakanaAssistantState.current().phase
                if (ph == WakanaPhase.PASSIVE_WAKE && Prefs.get(this@WakanaVoiceService).wakanaAutoVoiceContinue()) {
                    schedulePassiveRestart(1000L)
                }
                return@launch
            }
            processAudioQuery(wavBytes, wakeRequired = true)
        }
    }

    private fun stopVadStandby() {
        vadStandbyJob?.cancel()
        vadStandbyJob = null
    }

    @SuppressLint("MissingPermission")
    private fun captureNextVadUtterance(): ByteArray? {
        val sampleRate = 16_000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(3200)
        val bufSize = (minBuf * 2).coerceAtLeast(6400)
        val recorder = openMicAudioRecord(sampleRate, bufSize) ?: return null

        val frameSamples = 1024 // ~64ms at 16kHz
        val shortBuf = ShortArray(frameSamples)
        // Rolling ~0.6s pre-roll so the beginning of "Wakana..." is never clipped
        val preRollChunks = ArrayDeque<ByteArray>(10)
        val speechOut = ByteArrayOutputStream(sampleRate * 2 * 3)
        var capturing = false
        var consecutiveSpeechFrames = 0
        var noiseFloor = 140f
        var captureStartMs = 0L
        var lastVoiceMs = 0L

        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return null
            }
            while (!destroyed &&
                !RecorderService.running &&
                Prefs.get(this).wakanaAutoVoiceContinue() &&
                WakanaAssistantState.current().phase == WakanaPhase.PASSIVE_WAKE
            ) {
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read < 0) break
                if (read == 0) continue

                var sumSq = 0.0
                val bytes = ByteArray(read * 2)
                for (i in 0 until read) {
                    val s = shortBuf[i].toInt()
                    bytes[i * 2] = (s and 0xFF).toByte()
                    bytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                    sumSq += (s * s).toDouble()
                }
                val rms = sqrt(sumSq / read).toFloat()
                val now = SystemClock.elapsedRealtime()
                val triggerThresh = (noiseFloor * 2.25f).coerceIn(220f, 650f)
                val keepThresh = (noiseFloor * 1.75f).coerceIn(170f, 480f)

                if (!capturing) {
                    if (preRollChunks.size >= 9) preRollChunks.removeFirst()
                    preRollChunks.addLast(bytes)

                    if (rms > triggerThresh) {
                        consecutiveSpeechFrames++
                        if (consecutiveSpeechFrames >= 3) {
                            capturing = true
                            captureStartMs = now
                            lastVoiceMs = now
                            for (pre in preRollChunks) {
                                speechOut.write(pre)
                            }
                            preRollChunks.clear()
                        }
                    } else {
                        consecutiveSpeechFrames = 0
                        noiseFloor = noiseFloor * 0.92f + rms * 0.08f
                    }
                } else {
                    speechOut.write(bytes)
                    if (rms > keepThresh) {
                        lastVoiceMs = now
                    }
                    val elapsed = now - captureStartMs
                    if (elapsed >= 6000L) break
                    if (elapsed >= 600L && (now - lastVoiceMs) >= 850L) break
                }
            }
        } catch (_: Throwable) {
            return null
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

        if (!capturing) return null
        val pcm = speechOut.toByteArray()
        if (pcm.size < 9_600) return null // < 0.3s is too short to be "Wakana..."
        return buildWavBytes(pcm, sampleRate, channels = 1, bitsPerSample = 16)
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
        const val ACTION_TOGGLE_AUTO_VOICE = "com.wakanakinme.aiservise.ai.TOGGLE_AUTO_VOICE"
        const val ACTION_PAUSE_FOLLOWUP = "com.wakanakinme.aiservise.ai.PAUSE_FOLLOWUP"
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
            "ok wakana",
            "hai wakana",
            "hey wakana",
            "halo wakana",
            "wakana",
            "wa kana",
            "waka na",
            "wakhana",
            "wakanna",
            "wakna",
            "wahana",
            "wah ana",
            "bakana",
            "makana",
            "pakana",
            "sakana",
        )

        fun normalizeWake(raw: String): String =
            raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

        fun containsWakeAlias(raw: String): Boolean {
            val norm = normalizeWake(raw)
            if (norm.isEmpty()) return false
            return WAKE_ALIASES.any { alias -> norm.contains(alias) }
        }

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
                it.cancelFollowUp()
                it.stopAudioCapture(send = false)
                WakanaAssistantState.update { s -> s.copy(popupExpanded = false, micLevel = 0f, wakeHearing = false) }
                it.syncOverlayNow()
                it.schedulePassiveRestart(400L)
            } ?: run {
                WakanaAssistantState.update { s -> s.copy(popupExpanded = false, micLevel = 0f, wakeHearing = false) }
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
        fun toggleAutoVoiceContinue(ctx: Context) {
            val appCtx = ctx.applicationContext
            instance?.toggleAutoVoiceContinueInternal() ?: run {
                if (running) {
                    val i = Intent(appCtx, WakanaVoiceService::class.java).setAction(ACTION_TOGGLE_AUTO_VOICE)
                    try {
                        appCtx.startService(i)
                    } catch (_: Throwable) {
                    }
                } else {
                    val next = !Prefs.get(appCtx).wakanaAutoVoiceContinue()
                    Prefs.get(appCtx).setWakanaAutoVoiceContinue(next)
                    WakanaAssistantState.update { it.copy(autoVoiceContinue = next) }
                }
            }
        }

        @JvmStatic
        fun pauseFollowUpForTyping(ctx: Context) {
            instance?.cancelFollowUp() ?: run {
                if (running) {
                    try {
                        ctx.applicationContext.startService(
                            Intent(ctx, WakanaVoiceService::class.java).setAction(ACTION_PAUSE_FOLLOWUP),
                        )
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
                inst.processUserQuery(clean, fromVoice = false)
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
