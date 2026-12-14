package com.wakanakinme.aiservise.ai

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.ai.type.ServerException
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.IosWidgetUpdater
import com.wakanakinme.aiservise.record.RecorderService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Sleepable Foreground Service ("Mode Panggil Istri Tercinta") powering Wakana Kinme AI assistant.
 * When OFF, nothing runs (0% CPU/RAM/mic/network). When ON and RECORD_AUDIO is granted, listens
 * for "Wakana" wake phrase, answers in Bahasa Indonesia via TTS + bottom subtitle overlay, and
 * delegates reasoning & Android action execution to [WakanaAiClient] + [WakanaCommandExecutor].
 */
class WakanaVoiceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)

    private var subtitleOverlay: WakanaSubtitleOverlay? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizerAvailable = false
    private var listeningNow = false
    private var destroyed = false
    private var restartBackoffMs = 450L

    private var pendingAfterSpeak: (() -> Unit)? = null
    private val restartRunnable = Runnable { startSpeechListeningCycle() }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            restartBackoffMs = 450L
        }

        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            listeningNow = false
        }

        override fun onError(error: Int) {
            listeningNow = false
            if (destroyed) return
            val phase = WakanaAssistantState.current().phase
            if (phase == WakanaPhase.THINKING || phase == WakanaPhase.SPEAKING) return

            val delayMs = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (phase == WakanaPhase.LISTENING_COMMAND) {
                        WakanaAssistantState.update {
                            it.copy(
                                phase = WakanaPhase.PASSIVE_WAKE,
                                subtitleId = "Wakana menunggu dipanggil lagi ya, Anata.",
                            )
                        }
                        syncOverlayNow()
                    }
                    350L
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    WakanaAssistantState.update {
                        it.copy(
                            phase = WakanaPhase.ERROR,
                            errorText = "Izin mikrofon belum diberikan untuk Wakana.",
                        )
                    }
                    syncOverlayNow()
                    return
                }

                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    restartBackoffMs = (restartBackoffMs * 2).coerceAtMost(4000L)
                    restartBackoffMs
                }

                else -> {
                    restartBackoffMs = (restartBackoffMs * 2).coerceAtMost(3500L)
                    restartBackoffMs
                }
            }
            scheduleListenRestart(delayMs)
        }

        override fun onResults(results: Bundle?) {
            listeningNow = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull()?.trim().orEmpty()
            handleSpokenText(text, isFinal = true)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty() && WakanaAssistantState.current().phase == WakanaPhase.PASSIVE_WAKE) {
                // Fast wake feedback when only "Wakana" is spoken clearly
                val normalized = normalizeWake(text)
                if (normalized == "wakana" || normalized == "wakana kinme") {
                    stopSpeechListening()
                    greetAndListenForCommand()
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
                buildNotification("Siaga menunggu panggilan \"Wakana\""),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIF_ID, buildNotification("Siaga menunggu panggilan \"Wakana\""))
        }

        subtitleOverlay = WakanaSubtitleOverlay(this)
        initTts()
        recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(this)
        if (!recognizerAvailable) {
            WakanaAssistantState.update {
                it.copy(
                    enabled = true,
                    phase = WakanaPhase.PASSIVE_WAKE,
                    jpLine = "待ってるよ、あなた♡",
                    subtitleId = "Pengenalan suara Google belum tersedia di HP ini; Anata bisa pakai tombol Ketik ya!",
                    errorText = "",
                )
            }
        } else {
            WakanaAssistantState.update {
                it.copy(
                    enabled = true,
                    phase = WakanaPhase.PASSIVE_WAKE,
                    jpLine = "いつでも呼んでね、あなた♡",
                    subtitleId = "Iya Anata, Wakana aktif dan siap menunggu panggilanmu!",
                    errorText = "",
                )
            }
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
                triggerActiveCommandMode()
            }

            ACTION_SUBMIT_TEXT -> {
                val prompt = intent.getStringExtra(EXTRA_USER_TEXT)?.trim().orEmpty()
                if (prompt.isNotEmpty()) {
                    processUserQuery(prompt)
                }
            }

            else -> {
                if (intent?.getBooleanExtra(EXTRA_LISTEN_NOW, false) == true) {
                    triggerActiveCommandMode()
                } else if (recognizerAvailable) {
                    scheduleListenRestart(350L)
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
        stopSpeechListening()
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
        subtitleOverlay?.destroy()
        subtitleOverlay = null
        WakanaAiClient.clearHistory()
        WakanaAssistantState.resetSleeping()
        serviceScope.cancel()
        updateWidgetsSafe()
        super.onDestroy()
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (destroyed) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale.forLanguageTag("id-ID")
                val res = tts?.setLanguage(idLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
                tts?.setSpeechRate(1.03f)
                tts?.setPitch(1.12f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        main.post { onTtsFinished() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        main.post { onTtsFinished() }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        main.post { onTtsFinished() }
                    }
                })
                ttsReady = true
            }
        }
    }

    private fun onTtsFinished() {
        if (destroyed) return
        val after = pendingAfterSpeak
        pendingAfterSpeak = null
        if (after != null) {
            after.invoke()
            return
        }
        WakanaAssistantState.update {
            if (!it.enabled) it
            else it.copy(phase = WakanaPhase.PASSIVE_WAKE)
        }
        syncOverlayNow()
        if (recognizerAvailable) {
            scheduleListenRestart(450L)
        }
    }

    private fun triggerActiveCommandMode() {
        if (!recognizerAvailable) {
            speakReply(
                jpLine = "ごめんね、あなた…",
                subtitleId = "Pengenalan suara belum tersedia di perangkat ini, silakan ketuk Ketik ya Anata.",
            )
            return
        }
        stopSpeechListening()
        greetAndListenForCommand()
    }

    private fun greetAndListenForCommand() {
        speakReply(
            jpLine = "はい、あなた！なにか用？",
            subtitleId = "Iya Anata! Wakana dengar, mau dibantu apa suamiku?",
            nextPhase = WakanaPhase.SPEAKING,
            afterDone = {
                WakanaAssistantState.update {
                    it.copy(
                        phase = WakanaPhase.LISTENING_COMMAND,
                        subtitleId = "Katakan perintahmu sekarang, Anata…",
                    )
                }
                syncOverlayNow()
                scheduleListenRestart(150L)
            },
        )
    }

    private fun handleSpokenText(rawText: String, isFinal: Boolean) {
        if (rawText.isBlank()) {
            if (isFinal && recognizerAvailable) scheduleListenRestart(400L)
            return
        }
        val phase = WakanaAssistantState.current().phase
        if (phase == WakanaPhase.LISTENING_COMMAND) {
            processUserQuery(rawText)
            return
        }
        if (phase == WakanaPhase.PASSIVE_WAKE) {
            val extracted = extractAfterWakeWord(rawText)
            when {
                extracted == null -> {
                    // Wake word not called; keep listening unobtrusively
                    scheduleListenRestart(350L)
                }
                extracted.isBlank() -> {
                    greetAndListenForCommand()
                }
                else -> {
                    processUserQuery(extracted)
                }
            }
        }
    }

    private fun processUserQuery(userText: String) {
        stopSpeechListening()
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = WakanaPhase.THINKING,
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
                updateNotificationText("Siaga · Panggil \"Wakana\"")
                speakReply(
                    jpLine = aiReply.subtitleJp,
                    subtitleId = aiReply.replyId,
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

    private fun showAiError(message: String) {
        if (destroyed) return
        updateNotificationText("Siaga · Error koneksi AI")
        WakanaAssistantState.update {
            it.copy(
                phase = WakanaPhase.ERROR,
                errorText = message,
                subtitleId = "",
            )
        }
        syncOverlayNow()
        if (recognizerAvailable) {
            scheduleListenRestart(1500L)
        }
    }

    private fun speakReply(
        jpLine: String,
        subtitleId: String,
        actionNote: String = "",
        nextPhase: WakanaPhase = WakanaPhase.SPEAKING,
        afterDone: (() -> Unit)? = null,
    ) {
        if (destroyed) return
        stopSpeechListening()
        pendingAfterSpeak = afterDone
        WakanaAssistantState.update {
            it.copy(
                enabled = true,
                phase = nextPhase,
                jpLine = jpLine,
                subtitleId = subtitleId,
                lastActionNote = actionNote,
                errorText = "",
            )
        }
        syncOverlayNow()

        val engine = tts
        if (ttsReady && engine != null) {
            val uid = "wakana_${System.currentTimeMillis()}"
            val rc = engine.speak(subtitleId, TextToSpeech.QUEUE_FLUSH, null, uid)
            if (rc != TextToSpeech.SUCCESS) {
                main.postDelayed({ onTtsFinished() }, 1200L)
            }
        } else {
            // Still display the Indonesian subtitle at the bottom cleanly even if TTS voice isn't installed
            main.postDelayed({ onTtsFinished() }, 2200L)
        }
    }

    private fun scheduleListenRestart(delayMs: Long) {
        if (destroyed || !recognizerAvailable) return
        main.removeCallbacks(restartRunnable)
        main.postDelayed(restartRunnable, delayMs)
    }

    private fun startSpeechListeningCycle() {
        if (destroyed || !recognizerAvailable || !hasMicPermission(this)) return
        val phase = WakanaAssistantState.current().phase
        if (phase == WakanaPhase.THINKING || phase == WakanaPhase.SPEAKING) return
        if (RecorderService.running) {
            // Avoid microphone conflict while screen recorder captures voice; retry gently
            scheduleListenRestart(2500L)
            return
        }
        stopSpeechListening()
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
            listeningNow = true
            sr.startListening(recIntent)
        } catch (t: Throwable) {
            listeningNow = false
            Log.e(TAG, "Failed to start SpeechRecognizer", t)
            recognizerAvailable = false
            WakanaAssistantState.update {
                it.copy(
                    phase = WakanaPhase.PASSIVE_WAKE,
                    subtitleId = "Mikrofon pengenalan suara tidak aktif; pakai tombol Ketik ya, Anata.",
                )
            }
            syncOverlayNow()
        }
    }

    private fun stopSpeechListening() {
        main.removeCallbacks(restartRunnable)
        if (listeningNow) {
            listeningNow = false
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
        val listenIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WakanaVoiceService::class.java).setAction(ACTION_LISTEN_NOW),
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
                    "Bicara",
                    listenIntent,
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

        /**
         * Returns `null` if wake word wasn't spoken; `""` if user only called Wakana;
         * or the trailing command string after `"wakana"`.
         */
        fun extractAfterWakeWord(raw: String): String? {
            val lower = raw.lowercase(Locale.ROOT)
            for (alias in WAKE_ALIASES) {
                val idx = lower.indexOf(alias)
                if (idx >= 0) {
                    val after = raw.substring(idx + alias.length)
                        .trimStart(',', '.', '!', '?', ':', ' ')
                    return after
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
        fun triggerCommandListen(ctx: Context) {
            val appCtx = ctx.applicationContext
            if (!running) {
                setEnabled(appCtx, true, listenNow = true)
                return
            }
            instance?.triggerActiveCommandMode() ?: run {
                val i = Intent(appCtx, WakanaVoiceService::class.java).setAction(ACTION_LISTEN_NOW)
                try {
                    if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(i) else appCtx.startService(i)
                } catch (_: Throwable) {
                }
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
            // If assistant is currently OFF and user asks via text, handle it without demanding mic loop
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
                // Run single-shot Firebase AI Logic query directly so [Ketik] still works cleanly!
                runOneShotTextQuery(appCtx, clean)
            }
        }

        private fun runOneShotTextQuery(appCtx: Context, userText: String) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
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
                    WakanaAssistantState.update {
                        it.copy(phase = WakanaPhase.ERROR, errorText = "Koneksi AI habis waktu. Coba lagi ya, Anata.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    WakanaAssistantState.update {
                        it.copy(phase = WakanaPhase.ERROR, errorText = e.localizedMessage ?: "Gagal memproses AI.")
                    }
                }
            }
        }
    }
}
