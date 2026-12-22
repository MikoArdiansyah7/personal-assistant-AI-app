package com.wakanakinme.aiservise.pro

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.widget.Toast
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.record.RecorderService
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Runtime engine for the iPhone 17 / 18 Pro Max feature suite:
 * Action Button, Shake trigger, Focus Live Timer, Background Sound synthesizer,
 * Torch intensity + SOS strobe, Instant Camera launch, and Clipboard Privacy Guard.
 */
object ProFeaturesEngine {
    val ACTION_LABELS = listOf(
        "Senter",
        "Kamera Foto",
        "Kamera Video",
        "Rekam Layar",
        "Mode Hening",
        "Kunci Layar",
        "Tangkap Layar",
        "Firewall",
        "StandBy OLED",
        "Timer Fokus",
    )

    val AMBIENT_LABELS = listOf(
        "Mati",
        "Hujan",
        "White Noise",
        "Brown Noise",
        "Ombak",
    )

    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<Runnable>()

    @Volatile
    var torchOn: Boolean = false
        private set

    @Volatile
    var torchSosRunning: Boolean = false
        private set

    @Volatile
    var timerEndElapsedMs: Long = 0L
        private set

    @Volatile
    var timerTotalSec: Int = 0
        private set

    @Volatile
    var ambientPlayingType: Int = 0
        private set

    private var sosThread: Thread? = null
    private var ambientThread: Thread? = null
    private var sensorMgr: SensorManager? = null
    private var shakeListener: SensorEventListener? = null
    private var lastShakeAt = 0L

    private val timerTick = object : Runnable {
        override fun run() {
            val end = timerEndElapsedMs
            if (end <= 0L) return
            val rem = end - SystemClock.elapsedRealtime()
            if (rem <= 0L) {
                val finishedCtx = appCtx
                timerEndElapsedMs = 0L
                timerTotalSec = 0
                notifyListeners()
                if (finishedCtx != null) {
                    onFocusTimerCompleted(finishedCtx)
                }
                return
            }
            notifyListeners()
            main.postDelayed(this, 1000L)
        }
    }

    private val clearClipTask = Runnable {
        appCtx?.let { clearClipboard(it, silent = true) }
    }

    @Volatile
    private var appCtx: Context? = null

    fun addListener(r: Runnable) {
        listeners.addIfAbsent(r)
    }

    fun removeListener(r: Runnable) {
        listeners.remove(r)
    }

    private fun notifyListeners() {
        for (r in listeners) {
            try {
                r.run()
            } catch (_: Throwable) {
            }
        }
    }

    // ---- Focus Live Activity Timer ----
    fun isTimerRunning(): Boolean =
        timerEndElapsedMs > SystemClock.elapsedRealtime()

    fun remainingTimerSeconds(): Int {
        val end = timerEndElapsedMs
        if (end <= 0L) return 0
        return max(0, ((end - SystemClock.elapsedRealtime() + 999L) / 1000L).toInt())
    }

    fun startFocusTimer(c: Context, minutes: Int) {
        appCtx = c.applicationContext
        val clamped = minutes.coerceIn(1, 120)
        Prefs.get(c).setFocusTimerMinutes(clamped)
        timerTotalSec = clamped * 60
        timerEndElapsedMs = SystemClock.elapsedRealtime() + timerTotalSec * 1000L
        main.removeCallbacks(timerTick)
        main.post(timerTick)
        notifyListeners()
    }

    fun stopFocusTimer() {
        timerEndElapsedMs = 0L
        timerTotalSec = 0
        main.removeCallbacks(timerTick)
        notifyListeners()
    }

    fun toggleFocusTimer(c: Context) {
        if (isTimerRunning()) {
            stopFocusTimer()
            showToast(c, "Timer Fokus dihentikan")
        } else {
            val mins = Prefs.get(c).focusTimerMinutes()
            startFocusTimer(c, mins)
            showToast(c, "Timer Fokus $mins menit dimulai")
        }
    }

    private fun onFocusTimerCompleted(c: Context) {
        vibratePulse(c, longArrayOf(0, 220, 120, 260))
        try {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                val ch = NotificationChannel(
                    "wakana_pro_alerts",
                    "Pengingat Pro & Timer",
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                nm.createNotificationChannel(ch)
            }
            val open = PendingIntent.getActivity(
                c,
                31,
                Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val b = if (Build.VERSION.SDK_INT >= 26) {
                android.app.Notification.Builder(c, "wakana_pro_alerts")
            } else {
                @Suppress("DEPRECATION")
                android.app.Notification.Builder(c)
            }
            b.setSmallIcon(R.drawable.ic_stat_w)
                .setContentTitle("Timer Fokus selesai")
                .setContentText("Sesi fokus telah berakhir.")
                .setAutoCancel(true)
                .setContentIntent(open)
            nm.notify(2041, b.build())
        } catch (_: Throwable) {
        }
    }

    // ---- Action Button & Shake Trigger ----
    fun executeActionButton(c: Context) {
        val type = Prefs.get(c).actionButtonType()
        executeActionByType(c, type)
    }

    fun executeActionByType(c: Context, type: Int) {
        vibrateTick(c)
        when (type) {
            0 -> toggleTorch(c, Prefs.get(c).torchStrengthPct())
            1 -> launchCamera(c, video = false)
            2 -> launchCamera(c, video = true)
            3 -> RecorderService.toggle(c)
            4 -> toggleSilentMode(c)
            5 -> {
                if (Build.VERSION.SDK_INT >= 28) {
                    if (!WakanaAccessibilityService.perform(WakanaAccessibilityService.LOCK_SCREEN)) {
                        Perms.launch(c, Perms.accessibilitySettings())
                    }
                } else {
                    showToast(c, "Kunci layar butuh Android 9+")
                }
            }
            6 -> {
                if (Build.VERSION.SDK_INT >= 28) {
                    if (!Prefs.get(c).showOverlayOnShot()) {
                        OverlayService.hideOverlaysBriefly(1600L)
                        main.postDelayed({
                            if (!WakanaAccessibilityService.perform(WakanaAccessibilityService.SCREENSHOT)) {
                                Perms.launch(c, Perms.accessibilitySettings())
                            }
                        }, 480L)
                    } else if (!WakanaAccessibilityService.perform(WakanaAccessibilityService.SCREENSHOT)) {
                        Perms.launch(c, Perms.accessibilitySettings())
                    }
                } else {
                    showToast(c, "Tangkap layar butuh Android 9+")
                }
            }
            7 -> toggleFirewall(c)
            8 -> launchStandBy(c)
            9 -> toggleFocusTimer(c)
        }
    }

    fun launchCamera(c: Context, video: Boolean) {
        val action = if (video) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            c.startActivity(intent)
        } catch (_: Throwable) {
            try {
                c.startActivity(
                    Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Throwable) {
                showToast(c, "Aplikasi kamera tidak ditemukan")
            }
        }
    }

    fun launchStandBy(c: Context) {
        val i = Intent(c, StandByActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            c.startActivity(i)
        } catch (_: Throwable) {
        }
    }

    private fun toggleSilentMode(c: Context) {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (!Perms.dndAccess(c)) {
            Perms.launch(c, Perms.dndSettings())
            return
        }
        try {
            val next = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                AudioManager.RINGER_MODE_VIBRATE
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
            am.ringerMode = next
            showToast(
                c,
                if (next == AudioManager.RINGER_MODE_NORMAL) "Mode Dering aktif" else "Mode Getar / Hening aktif",
            )
        } catch (_: Throwable) {
            showToast(c, "Gagal mengubah mode hening")
        }
    }

    private fun toggleFirewall(c: Context) {
        if (FirewallVpnService.running) {
            FirewallVpnService.stop(c)
            showToast(c, "Firewall dimatikan")
        } else if (!Perms.accessibilityEnabled(c)) {
            Perms.launch(c, Perms.accessibilitySettings())
        } else {
            val prep = VpnService.prepare(c)
            if (prep != null) {
                Perms.launch(
                    c,
                    Intent(c, VpnPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } else {
                FirewallVpnService.start(c)
                showToast(c, "Firewall diaktifkan")
            }
        }
    }

    // ---- Torch Pro (Strength & SOS) ----
    fun toggleTorch(c: Context, strengthPct: Int = Prefs.get(c).torchStrengthPct()) {
        stopSos()
        setTorchState(c, !torchOn, strengthPct)
    }

    fun setTorchStrength(c: Context, strengthPct: Int) {
        val clamped = strengthPct.coerceIn(20, 100)
        Prefs.get(c).setTorchStrengthPct(clamped)
        if (torchOn && !torchSosRunning) {
            setTorchState(c, true, clamped)
        }
        notifyListeners()
    }

    private fun setTorchState(c: Context, on: Boolean, strengthPct: Int): Boolean {
        val cm = c.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        val id = findTorchCamera(cm) ?: return false
        return try {
            if (on) {
                if (Build.VERSION.SDK_INT >= 33) {
                    val ch = cm.getCameraCharacteristics(id)
                    val maxLvl = ch.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    if (maxLvl > 1) {
                        val targetLvl = ((maxLvl * strengthPct) / 100f).toInt().coerceIn(1, maxLvl)
                        cm.turnOnTorchWithStrengthLevel(id, targetLvl)
                    } else {
                        cm.setTorchMode(id, true)
                    }
                } else {
                    cm.setTorchMode(id, true)
                }
            } else {
                cm.setTorchMode(id, false)
            }
            torchOn = on
            notifyListeners()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun toggleSos(c: Context) {
        if (torchSosRunning) {
            stopSos()
            setTorchState(c, false, Prefs.get(c).torchStrengthPct())
            return
        }
        val cm = c.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        if (findTorchCamera(cm) == null) {
            showToast(c, "Perangkat tidak punya lampu senter")
            return
        }
        torchSosRunning = true
        notifyListeners()
        val pattern = longArrayOf(
            180L, 140L, 180L, 140L, 180L, 360L, // ...
            460L, 160L, 460L, 160L, 460L, 360L, // ---
            180L, 140L, 180L, 140L, 180L, 900L, // ...
        )
        val t = Thread {
            var idx = 0
            while (torchSosRunning && Thread.currentThread() == sosThread) {
                val isOn = idx % 2 == 0
                setTorchState(c, isOn, Prefs.get(c).torchStrengthPct())
                try {
                    Thread.sleep(pattern[idx % pattern.size])
                } catch (_: InterruptedException) {
                    break
                }
                idx++
            }
            setTorchState(c, false, Prefs.get(c).torchStrengthPct())
        }
        sosThread = t
        t.start()
    }

    fun stopSos() {
        torchSosRunning = false
        sosThread?.interrupt()
        sosThread = null
        notifyListeners()
    }

    private fun findTorchCamera(cm: CameraManager): String? {
        return try {
            var fallback: String? = null
            for (id in cm.cameraIdList) {
                val ch = cm.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
                if (ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK) return id
                if (fallback == null) fallback = id
            }
            fallback
        } catch (_: Throwable) {
            null
        }
    }

    // ---- Background Sounds (Offline Synthesized AudioTrack) ----
    fun setAmbientSound(c: Context, type: Int, volPct: Int = Prefs.get(c).ambientSoundVol()) {
        val cleanType = type.coerceIn(0, 4)
        val cleanVol = volPct.coerceIn(10, 100)
        Prefs.get(c).setAmbientSoundType(cleanType)
        Prefs.get(c).setAmbientSoundVol(cleanVol)
        if (cleanType == 0) {
            stopAmbientSound()
            return
        }
        if (ambientPlayingType == cleanType && ambientThread?.isAlive == true) {
            notifyListeners()
            return
        }
        stopAmbientSound()
        ambientPlayingType = cleanType
        notifyListeners()

        val appContext = c.applicationContext
        val t = Thread {
            val sr = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@Thread
                track.play()

                val buf = ShortArray(1024)
                var brown = 0.0
                var rainLp = 0.0
                var wavePhase = 0.0
                val rng = Random(SystemClock.uptimeMillis())

                while (ambientPlayingType == cleanType && Thread.currentThread() == ambientThread) {
                    val gain = Prefs.get(appContext).ambientSoundVol() / 100.0
                    for (i in buf.indices) {
                        val white = rng.nextDouble() * 2.0 - 1.0
                        val sample = when (cleanType) {
                            1 -> { // Rain: soft filtered pink/brown + crisp droplets
                                rainLp = rainLp * 0.86 + white * 0.14
                                val drop = if (rng.nextInt(1800) == 0) (rng.nextDouble() - 0.5) * 0.5 else 0.0
                                (rainLp * 1.45 + drop) * 0.45
                            }
                            2 -> { // White Noise
                                white * 0.18
                            }
                            3 -> { // Brown Noise: deep warm rumble
                                brown = (brown + 0.025 * white) / 1.025
                                (brown * 2.8).coerceIn(-0.9, 0.9) * 0.55
                            }
                            else -> { // Ocean Waves: slow amplitude-modulated surf
                                wavePhase += (2.0 * PI) / (sr * 6.5)
                                if (wavePhase > 2.0 * PI) wavePhase -= 2.0 * PI
                                val surf = 0.35 + 0.65 * ((sin(wavePhase) + 1.0) * 0.5)
                                brown = (brown + 0.04 * white) / 1.04
                                (brown * 2.2 * surf).coerceIn(-0.9, 0.9) * 0.55
                            }
                        }
                        val pcm = (sample * gain * 32767.0).toInt().coerceIn(-32767, 32767)
                        buf[i] = pcm.toShort()
                    }
                    track.write(buf, 0, buf.size)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
        ambientThread = t
        t.start()
    }

    fun stopAmbientSound() {
        ambientPlayingType = 0
        ambientThread?.interrupt()
        ambientThread = null
        notifyListeners()
    }

    // ---- Clipboard Privacy Guard ----
    fun clearClipboard(c: Context, silent: Boolean = false) {
        try {
            val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            if (Build.VERSION.SDK_INT >= 28) {
                cm.clearPrimaryClip()
            } else {
                cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
            if (!silent) showToast(c, "Papan klip dibersihkan")
        } catch (_: Throwable) {
        }
    }

    fun scheduleAutoClearClipboard(c: Context) {
        appCtx = c.applicationContext
        main.removeCallbacks(clearClipTask)
        if (Prefs.get(c).autoClearClipEnabled()) {
            main.postDelayed(clearClipTask, 60_000L)
        }
    }

    // ---- Shake-to-Trigger Sensor ----
    fun syncShakeDetector(c: Context) {
        val want = Prefs.get(c).shakeActionEnabled()
        if (want && shakeListener == null) {
            val sm = c.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val appC = c.applicationContext
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0] / SensorManager.GRAVITY_EARTH
                    val y = event.values[1] / SensorManager.GRAVITY_EARTH
                    val z = event.values[2] / SensorManager.GRAVITY_EARTH
                    val gForce = sqrt(x * x + y * y + z * z)
                    if (gForce > 2.35f) {
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastShakeAt > 1800L) {
                            lastShakeAt = now
                            main.post { executeActionButton(appC) }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorMgr = sm
            shakeListener = l
            sm.registerListener(l, accel, SensorManager.SENSOR_DELAY_UI)
        } else if (!want && shakeListener != null) {
            try {
                sensorMgr?.unregisterListener(shakeListener)
            } catch (_: Throwable) {
            }
            shakeListener = null
            sensorMgr = null
        }
    }

    /** Stops all active Pro suite background work (timers, SOS, torch, ambient audio, clipboard task, shake sensor). */
    fun shutdownAll(c: Context) {
        val appC = c.applicationContext
        stopFocusTimer()
        val wasTorch = torchOn || torchSosRunning
        stopSos()
        if (wasTorch) {
            setTorchState(appC, false, Prefs.get(appC).torchStrengthPct())
        }
        stopAmbientSound()
        main.removeCallbacks(clearClipTask)
        Prefs.get(appC).setAmbientSoundType(0)
        Prefs.get(appC).setAutoClearClipEnabled(false)
        Prefs.get(appC).setShakeActionEnabled(false)
        syncShakeDetector(appC)
    }

    fun vibrateTick(c: Context) {
        vibrateOneShot(c, 22L)
    }

    fun vibrateOneShot(c: Context, ms: Long) {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val vm = c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Throwable) {
        }
    }

    fun vibratePulse(c: Context, pattern: LongArray) {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val vm = c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Throwable) {
        }
    }

    private fun showToast(c: Context, msg: String) {
        main.post { Toast.makeText(c.applicationContext, msg, Toast.LENGTH_SHORT).show() }
    }
}
