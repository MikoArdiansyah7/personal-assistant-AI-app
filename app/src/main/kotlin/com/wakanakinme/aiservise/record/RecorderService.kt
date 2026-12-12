package com.wakanakinme.aiservise.record

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.widget.Toast
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.OverlayService
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Foreground service that owns one recording. Start it only after the system screen-capture question was answered. */
class RecorderService : Service(), ScreenRecorder.Listener {
    @Volatile
    private var recorder: ScreenRecorder? = null
    @Volatile
    private var stopRequested = false
    @Volatile
    private var starting = false
    private var lastLine = "Menyiapkan perekaman…"
    private var notifFiles = 0
    @Volatile
    private var activeFgsTypes = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private val localBinder = Binder()

    override fun onBind(intent: Intent?): IBinder = localBinder

    override fun onUnbind(intent: Intent?): Boolean {
        if (running) applyForeground(lastLine)
        return false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (ACTION_STOP == action) {
            if (recorder != null) requestStop("Perekaman dihentikan") else stopSelf()
            return START_NOT_STICKY
        }
        if (ACTION_START != action || recorder != null || starting || !supported()) {
            notifyStartupHandshake()
            if (recorder == null && !starting) stopSelf()
            return START_NOT_STICKY
        }
        starting = true
        stopRequested = false
        val cfg = RecorderConfig.fromPrefs(Prefs.get(this))
        val micPerm = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        var allowMic = cfg.audioOn && cfg.usesMic() && micPerm
        val projOnlyType = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        val types = if (Build.VERSION.SDK_INT >= 29) {
            projOnlyType or (if (allowMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        } else 0
        activeFgsTypes = types
        createChannels()
        instance = this
        running = true
        startedAt = System.currentTimeMillis()
        fileCount = 0
        notifFiles = 0
        val app = applicationContext
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    ApiCompat.startForeground(this, NOTIF_ID, buildNotification(lastLine), types)
                } catch (micErr: Throwable) {
                    if (allowMic) {
                        Dbg.d("rec", "startForeground dengan mikrofon ditolak, coba tanpa mikrofon: $micErr")
                        allowMic = false
                        activeFgsTypes = projOnlyType
                        ApiCompat.startForeground(this, NOTIF_ID, buildNotification(lastLine), projOnlyType)
                    } else {
                        throw micErr
                    }
                }
            } else {
                startForeground(NOTIF_ID, buildNotification(lastLine))
            }
        } catch (t: Throwable) {
            Dbg.d("rec", "startForeground gagal: $t")
            try {
                Prefs.get(app).setRecLastReport(buildFailureDetail(app, "Layanan latar depan perekam ditolak Android", t))
            } catch (_: Throwable) {
            }
            starting = false
            notifyStartupHandshake()
            toast(friendlyStartError(app, t))
            finishService()
            return START_NOT_STICKY
        }
        acquireWakeLock()
        syncKeepAliveBindings()
        fire()
        val code = intent.getIntExtra("code", 0)
        val data = IntentCompat.getParcelableExtra(intent, "data", Intent::class.java)
        if (data == null) {
            starting = false
            notifyStartupHandshake()
            toast("Izin perekaman layar tidak lengkap")
            finishService()
            return START_NOT_STICKY
        }
        val mpm = app.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        var preErr: Throwable? = null
        val preProjection: MediaProjection? = try {
            mpm.getMediaProjection(code, data)
        } catch (t: Throwable) {
            preErr = t
            Dbg.d("rec", "getMediaProjection awal gagal: $t")
            if (Build.VERSION.SDK_INT >= 34) {
                starting = false
                notifyStartupHandshake()
                try {
                    Prefs.get(app).setRecLastReport(buildFailureDetail(app, "Izin MediaProjection ditolak saat mulai", t))
                } catch (_: Throwable) {
                }
                toast(friendlyStartError(app, t))
                finishService()
                return START_NOT_STICKY
            }
            null
        }
        if (Build.VERSION.SDK_INT >= 34 && preProjection == null) {
            starting = false
            notifyStartupHandshake()
            toast("Izin perekaman layar tidak berlaku (hasil izin kosong)")
            finishService()
            return START_NOT_STICKY
        }
        Thread({
            var r: ScreenRecorder? = null
            try {
                r = ScreenRecorder(
                    context = app,
                    cfg = cfg,
                    mpm = mpm,
                    resultCode = code,
                    resultData = data,
                    listener = this@RecorderService,
                    preProjection = preProjection,
                    allowMic = allowMic,
                    onCaptureReady = { notifyStartupHandshake() },
                )
                r.start()
                recorder = r
                starting = false
                notifyStartupHandshake()
                if (stopRequested) {
                    r.stop("Perekaman dihentikan", false)
                    return@Thread
                }
                lastLine = r.summary()
                MAIN.post { refreshNotification() }
            } catch (t: Throwable) {
                Dbg.d("rec", "gagal mulai: $t (awal=$preErr)")
                notifyStartupHandshake()
                try {
                    preProjection?.stop()
                } catch (_: Throwable) {
                }
                starting = false
                recorder = null
                try {
                    val base = if (r != null && r.failureReport().isNotEmpty()) r.failureReport()
                    else buildFailureDetail(app, "Gagal memulai perekaman", t)
                    val extra = preErr?.let { "\ngetMediaProjection awal: ${it.javaClass.simpleName}: ${it.message}" } ?: ""
                    Prefs.get(app).setRecLastReport(base + extra)
                } catch (_: Throwable) {
                }
                val msg = friendlyStartError(app, t)
                MAIN.post {
                    toast(msg)
                    finishService()
                }
            }
        }, "wk-rec-start").start()
        return START_NOT_STICKY
    }

    private fun requestStop(reason: String) {
        stopRequested = true
        val r = recorder
        if (r != null) r.stop(reason, false) else if (!starting) stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wakana:recorder").apply {
                setReferenceCounted(false)
                acquire(4L * 60L * 60L * 1000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        val wl = wakeLock
        wakeLock = null
        if (wl != null) {
            try {
                if (wl.isHeld) wl.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun finishService() {
        running = false
        if (instance === this) instance = null
        recorder = null
        releaseWakeLock()
        unbindKeepAlive()
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        stopSelf()
        fire()
    }

    override fun onDestroy() {
        recorder?.stop("Layanan perekaman dihentikan oleh sistem Android", false)
        running = false
        if (instance === this) instance = null
        releaseWakeLock()
        unbindKeepAlive()
        super.onDestroy()
        fire()
    }

    override fun onSegment(index: Int, name: String) {
        fileCount = index + 1
        MAIN.post {
            notifFiles = index + 1
            val sum = recorder?.summary() ?: ""
            lastLine = sum + if (notifFiles > 1) "\nFile ke-$notifFiles" + (if (name.isEmpty()) "" else ": $name") else ""
            refreshNotification()
            fire()
        }
    }

    override fun onWarning(msg: String) {
        Dbg.d("rec", "peringatan: $msg")
        MAIN.post { toast(msg) }
    }

    override fun onStopped(reason: String?, error: Boolean, report: String) {
        val files = fileCount
        try {
            Prefs.get(applicationContext).setRecLastReport(report)
        } catch (_: Throwable) {
        }
        MAIN.post {
            val base = if (reason.isNullOrEmpty()) "Perekaman selesai" else reason
            val text = base + when {
                files > 0 -> "\n$files file tersimpan"
                error -> ""
                else -> "\nTidak ada file yang tersimpan"
            }
            showDone(if (error) "Perekaman berhenti" else "Perekaman selesai", text)
            toast(
                when {
                    files > 0 -> "Rekaman tersimpan ($files file)"
                    reason != null -> reason
                    else -> "Perekaman berhenti"
                }
            )
            finishService()
        }
    }

    override fun ensureForeground() {
        if (!running) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyForeground(lastLine)
            return
        }
        val latch = CountDownLatch(1)
        MAIN.post {
            try {
                if (running) applyForeground(lastLine)
            } finally {
                latch.countDown()
            }
        }
        try {
            latch.await(450L, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
        }
    }

    @Suppress("DEPRECATION")
    override fun isForegroundInAm(): Boolean = try {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val target = RecorderService::class.java.name
        am.getRunningServices(100)?.any {
            it.service?.className == target && it.foreground
        } == true
    } catch (_: Throwable) {
        false
    }

    private fun hasActiveNotif(): Boolean = try {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        nm.activeNotifications?.any { it.id == NOTIF_ID } == true
    } catch (_: Throwable) {
        false
    }

    override fun foregroundSnapshot(): String {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val pwrSave = try {
            pm?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }
        return "fgs=${isForegroundInAm()}, notif=${hasActiveNotif()}, types=$activeFgsTypes, " +
            "abaikanBaterai=${Perms.ignoringBattery(this)}, bgRestricted=${isBgRestricted(this)}, " +
            "hematDaya=$pwrSave, duraSpeed=${Perms.duraSpeedEnabled(this)}, " +
            "overlay=${OverlayService.running}, a11y=${WakanaAccessibilityService.instance != null}"
    }

    private fun toast(s: String) {
        Toast.makeText(applicationContext, s, Toast.LENGTH_LONG).show()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val a = NotificationChannel(CHANNEL, "Perekam layar", NotificationManager.IMPORTANCE_DEFAULT).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
        }
        nm.createNotificationChannel(a)
        val b = NotificationChannel(CHANNEL_DONE, "Hasil perekaman", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(b)
    }

    private fun buildNotification(text: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 10, Intent(this, MainActivity::class.java), flags)
        val stopIntent = Intent(this, RecorderService::class.java).setAction(ACTION_STOP)
        val stopPi = if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(this, 11, stopIntent, flags)
        } else {
            PendingIntent.getService(this, 11, stopIntent, flags)
        }
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_w)
        val nl = text.indexOf('\n')
        b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Merekam layar")
            .setContentText(if (nl > 0) text.substring(0, nl) else text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setUsesChronometer(true)
            .setWhen(if (startedAt > 0) startedAt else System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(icon, "Berhenti", stopPi).build())
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return b.build()
    }

    private fun applyForeground(text: String) {
        try {
            val n = buildNotification(text)
            if (Build.VERSION.SDK_INT >= 29) {
                val projOnly = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                val t = if (activeFgsTypes != 0) activeFgsTypes else projOnly
                try {
                    ApiCompat.startForeground(this, NOTIF_ID, n, t)
                } catch (_: Throwable) {
                    activeFgsTypes = projOnly
                    ApiCompat.startForeground(this, NOTIF_ID, n, projOnly)
                }
                if (t != projOnly && !isForegroundInAm()) {
                    ApiCompat.startForeground(this, NOTIF_ID, n, projOnly)
                    if (isForegroundInAm()) activeFgsTypes = projOnly
                }
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (t: Throwable) {
            Dbg.d("rec", "applyForeground gagal: $t")
        }
    }

    private fun refreshNotification() {
        if (!running) return
        applyForeground(lastLine)
    }

    private fun showDone(title: String, text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val b = if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(this, CHANNEL_DONE)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = PendingIntent.getActivity(this, 12, Intent(this, MainActivity::class.java), flags)
            val nl = text.indexOf('\n')
            b.setSmallIcon(R.drawable.ic_stat_w)
                .setContentTitle(title)
                .setContentText(if (nl > 0) text.substring(0, nl) else text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(open)
            nm.notify(NOTIF_DONE, b.build())
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_START = "com.wakanakinme.aiservise.REC_START"
        const val ACTION_STOP = "com.wakanakinme.aiservise.REC_STOP"
        private const val CHANNEL = "recorder_active"
        private const val CHANNEL_DONE = "recorder_done"
        private const val NOTIF_ID = 1003
        private const val NOTIF_DONE = 1004
        private val MAIN = Handler(Looper.getMainLooper())
        private val LISTENERS = CopyOnWriteArrayList<Runnable>()

        @JvmField
        @Volatile
        var running = false

        @JvmField
        @Volatile
        var startedAt = 0L

        @JvmField
        @Volatile
        var fileCount = 0

        @Volatile
        private var instance: RecorderService? = null

        @Volatile
        private var boundOverlay: OverlayService? = null
        @Volatile
        private var boundA11y: WakanaAccessibilityService? = null

        private val overlayConn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
            override fun onServiceDisconnected(name: ComponentName?) {
                boundOverlay = null
            }
        }

        private val a11yConn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
            override fun onServiceDisconnected(name: ComponentName?) {
                boundA11y = null
            }
        }

        private fun syncKeepAliveBindings() {
            if (!running) return
            val bindFlags = Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT
            val ov = OverlayService.current()
            if (ov != null && boundOverlay == null) {
                try {
                    if (ov.bindService(Intent(ov, RecorderService::class.java), overlayConn, bindFlags)) {
                        boundOverlay = ov
                    }
                } catch (_: Throwable) {
                }
            }
            val a11y = WakanaAccessibilityService.instance
            if (a11y != null && boundA11y == null) {
                try {
                    if (a11y.bindService(Intent(a11y, RecorderService::class.java), a11yConn, bindFlags)) {
                        boundA11y = a11y
                    }
                } catch (_: Throwable) {
                }
            }
        }

        private fun unbindKeepAlive() {
            boundOverlay?.let { svc ->
                boundOverlay = null
                try {
                    svc.unbindService(overlayConn)
                } catch (_: Throwable) {
                }
            }
            boundA11y?.let { svc ->
                boundA11y = null
                try {
                    svc.unbindService(a11yConn)
                } catch (_: Throwable) {
                }
            }
        }

        @JvmStatic
        fun unbindKeepAliveFrom(svc: Service) {
            if (svc === boundOverlay) {
                boundOverlay = null
                try {
                    svc.unbindService(overlayConn)
                } catch (_: Throwable) {
                }
            } else if (svc === boundA11y) {
                boundA11y = null
                try {
                    svc.unbindService(a11yConn)
                } catch (_: Throwable) {
                }
            }
        }

        @Volatile
        private var startupCallback: Runnable? = null

        @JvmStatic
        fun setStartupCallback(r: Runnable) {
            startupCallback = r
        }

        @JvmStatic
        fun clearStartupCallback(r: Runnable) {
            if (startupCallback === r) startupCallback = null
        }

        private fun notifyStartupHandshake() {
            val cb = startupCallback
            startupCallback = null
            if (cb != null) MAIN.post(cb)
        }

        @JvmStatic
        fun addListener(r: Runnable) {
            if (!LISTENERS.contains(r)) LISTENERS.add(r)
        }

        @JvmStatic
        fun removeListener(r: Runnable) {
            LISTENERS.remove(r)
        }

        private fun fire() {
            MAIN.post {
                for (r in LISTENERS) {
                    try {
                        r.run()
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        @JvmStatic
        fun supported(): Boolean = Build.VERSION.SDK_INT >= 26

        @JvmStatic
        fun internalAudioSupported(): Boolean = Build.VERSION.SDK_INT >= 29

        @JvmStatic
        fun start(c: Context, resultCode: Int, data: Intent) {
            val i = Intent(c, RecorderService::class.java)
                .setAction(ACTION_START)
                .putExtra("code", resultCode)
                .putExtra("data", data)
            try {
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (t: Throwable) {
                Dbg.d("rec", "startForegroundService gagal: $t")
                notifyStartupHandshake()
                val app = c.applicationContext
                try {
                    Prefs.get(app).setRecLastReport(buildFailureDetail(app, "Gagal memanggil startForegroundService", t))
                } catch (_: Throwable) {
                }
                val msg = friendlyStartError(app, t)
                MAIN.post { Toast.makeText(app, msg, Toast.LENGTH_LONG).show() }
            }
        }

        @JvmStatic
        fun toggle(c: Context) {
            if (running) {
                stop(c)
                return
            }
            val i = Intent(c, RecordPermissionActivity::class.java)
            if (c !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(i)
        }

        @JvmStatic
        fun stop(c: Context) {
            val s = instance
            if (s != null) {
                s.requestStop("Perekaman dihentikan")
                return
            }
            try {
                c.startService(Intent(c, RecorderService::class.java).setAction(ACTION_STOP))
            } catch (_: Throwable) {
            }
        }

        private fun isBgRestricted(c: Context): Boolean {
            if (Build.VERSION.SDK_INT < 28) return false
            return try {
                (c.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isBackgroundRestricted == true
            } catch (_: Throwable) {
                false
            }
        }

        private fun buildFailureDetail(c: Context, title: String, t: Throwable): String {
            val cause = t.cause?.let { "\npenyebab=${it.javaClass.simpleName}: ${it.message}" } ?: ""
            val snap = instance?.foregroundSnapshot()
                ?: "abaikanBaterai=${Perms.ignoringBattery(c)}, bgRestricted=${isBgRestricted(c)}, duraSpeed=${Perms.duraSpeedEnabled(c)}"
            return "$title: ${t.javaClass.simpleName}: ${t.message ?: t}$cause\n" +
                "$snap, API=${Build.VERSION.SDK_INT}, perangkat=${Build.MANUFACTURER} ${Build.MODEL}"
        }

        private fun friendlyStartError(c: Context, t: Throwable): String {
            val msg = (t.message ?: t.toString()).trim()
            val ml = msg.lowercase()
            val cls = t.javaClass.simpleName

            if (ml.contains("invalid media projection") ||
                ml.contains("media projection") ||
                ml.contains("mediaprojection") ||
                ml.contains("foreground_service_type_media_projection") ||
                ml.contains("require a foreground service")
            ) {
                return "Izin proyeksi layar ditolak sistem ($cls: $msg). Tutup perekam layar lain atau mode game jika aktif, lalu coba lagi."
            }
            if (cls.contains("ForegroundServiceStartNotAllowed") ||
                ml.contains("startforegroundservice") ||
                ml.contains("not allowed to start service") ||
                ml.contains("eligib")
            ) {
                return "Sistem membatasi layanan latar depan ($cls: $msg). Periksa izin latar belakang aplikasi di setelan HP, lalu coba lagi."
            }
            if (ml.contains("foreground service") ||
                ml.contains("startforeground") ||
                cls.contains("ForegroundService")
            ) {
                return "Layanan perekam ditolak sistem ($cls: $msg). Cek Laporan rekaman terakhir."
            }
            return "Gagal memulai perekaman ($cls): $msg"
        }
    }
}
