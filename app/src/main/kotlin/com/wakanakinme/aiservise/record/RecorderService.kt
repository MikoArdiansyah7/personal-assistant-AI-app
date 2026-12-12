package com.wakanakinme.aiservise.record

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import java.util.concurrent.CopyOnWriteArrayList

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

    override fun onBind(intent: Intent?): IBinder? = null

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
        val preProjection: MediaProjection? = try {
            mpm.getMediaProjection(code, data)
        } catch (t: Throwable) {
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
        notifyStartupHandshake()
        Thread({
            var r: ScreenRecorder? = null
            try {
                r = ScreenRecorder(app, cfg, mpm, code, data, this@RecorderService, preProjection, allowMic)
                r.start()
                recorder = r
                starting = false
                if (stopRequested) {
                    r.stop("Perekaman dihentikan", false)
                    return@Thread
                }
                lastLine = r.summary()
                MAIN.post { refreshNotification() }
            } catch (t: Throwable) {
                Dbg.d("rec", "gagal mulai: $t")
                try {
                    preProjection?.stop()
                } catch (_: Throwable) {
                }
                starting = false
                recorder = null
                try {
                    Prefs.get(app).setRecLastReport(
                        if (r != null && r.failureReport().isNotEmpty()) r.failureReport()
                        else buildFailureDetail(app, "Gagal memulai perekaman", t)
                    )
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

    private fun finishService() {
        running = false
        if (instance === this) instance = null
        recorder = null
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

    private fun toast(s: String) {
        Toast.makeText(applicationContext, s, Toast.LENGTH_LONG).show()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val a = NotificationChannel(CHANNEL, "Perekam layar", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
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
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val stopPi = PendingIntent.getService(
            this,
            4,
            Intent(this, RecorderService::class.java).setAction(ACTION_STOP),
            flags
        )
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_w)
        val nl = text.indexOf('\n')
        b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Merekam layar")
            .setContentText(if (nl > 0) text.substring(0, nl) else text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setUsesChronometer(true)
            .setWhen(if (startedAt > 0) startedAt else System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(icon, "Berhenti", stopPi).build())
        return b.build()
    }

    private fun refreshNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && running) nm.notify(NOTIF_ID, buildNotification(lastLine))
        } catch (_: Throwable) {
        }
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
            val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), flags)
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
        private const val CHANNEL = "recorder"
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
            c.startActivity(
                Intent(c, RecordPermissionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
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

        private fun buildFailureDetail(c: Context, title: String, t: Throwable): String =
            "$title: ${t.javaClass.simpleName}: ${t.message ?: t}\n" +
                "abaikanBaterai=${Perms.ignoringBattery(c)}, bgRestricted=${isBgRestricted(c)}, " +
                "API=${Build.VERSION.SDK_INT}"

        private fun friendlyStartError(c: Context, t: Throwable): String {
            val m = t.message ?: t.toString()
            val ml = m.lowercase()
            val battBypass = Perms.ignoringBattery(c)
            val bgRestricted = isBgRestricted(c)
            val fgsError = ml.contains("foreground service") ||
                ml.contains("startforeground") ||
                ml.contains("fgs") ||
                ml.contains("eligib") ||
                t.javaClass.simpleName.contains("ForegroundService")

            if (ml.contains("invalid media projection")) {
                return if (!battBypass || bgRestricted) {
                    "Android membatalkan izin rekam layar sebelum dipakai. Pastikan optimasi baterai tidak membatasi aplikasi dan tutup perekam/mode game lain, lalu coba lagi."
                } else {
                    "Android membatalkan izin rekam layar (kemungkinan ada perekam bawaan/mode game lain yang sedang memakai proyeksi layar, atau sistem membatasi layar). Detailnya ada di Laporan rekaman terakhir."
                }
            }
            if (fgsError) {
                return if (!battBypass || bgRestricted) {
                    "Android menolak layanan perekam. Matikan pembatasan baterai (Tidak dibatasi) untuk aplikasi ini lalu coba lagi."
                } else {
                    "Layanan perekam gagal dimulai oleh sistem (${t.javaClass.simpleName}). Coba ketuk Rekam lagi atau cek Laporan rekaman terakhir."
                }
            }
            return "Gagal memulai perekaman: $m"
        }
    }
}
