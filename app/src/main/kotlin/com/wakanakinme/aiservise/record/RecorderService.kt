package com.wakanakinme.aiservise.record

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
import android.graphics.drawable.Icon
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
            if (recorder == null && !starting) stopSelf()
            return START_NOT_STICKY
        }
        starting = true
        stopRequested = false
        val cfg = RecorderConfig.fromPrefs(Prefs.get(this))
        val audio = cfg.audioOn &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val types = if (Build.VERSION.SDK_INT >= 29) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                (if (audio) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        } else 0
        createChannels()
        instance = this
        running = true
        startedAt = System.currentTimeMillis()
        fileCount = 0
        notifFiles = 0
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ApiCompat.startForeground(this, NOTIF_ID, buildNotification(lastLine), types)
            } else {
                startForeground(NOTIF_ID, buildNotification(lastLine))
            }
        } catch (t: Throwable) {
            Dbg.d("rec", "startForeground gagal: $t")
            try {
                Prefs.get(applicationContext).setRecLastReport("Layanan latar depan perekam ditolak Android: $t")
            } catch (_: Throwable) {
            }
            starting = false
            toast(friendlyStartError(t))
            finishService()
            return START_NOT_STICKY
        }
        fire()
        val code = intent.getIntExtra("code", 0)
        val data = IntentCompat.getParcelableExtra(intent, "data", Intent::class.java)
        val app = applicationContext
        if (data == null) {
            starting = false
            toast("Izin perekaman layar tidak lengkap")
            finishService()
            return START_NOT_STICKY
        }
        Thread({
            var r: ScreenRecorder? = null
            try {
                val mpm = app.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                r = ScreenRecorder(app, cfg, mpm, code, data, this@RecorderService)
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
                starting = false
                recorder = null
                try {
                    Prefs.get(app).setRecLastReport(
                        if (r != null && r.failureReport().isNotEmpty()) r.failureReport()
                        else "Gagal memulai perekaman: $t"
                    )
                } catch (_: Throwable) {
                }
                val msg = friendlyStartError(t)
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
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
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

        private fun friendlyStartError(t: Throwable): String {
            val m = t.message ?: t.toString()
            if (m.contains("Invalid media projection")) {
                return "Android membatalkan izin rekam layar sebelum dipakai, walau sudah dicoba ulang. Biasanya ada perekam atau penyiar layar lain yang sedang aktif (perekam bawaan HP, mode game), atau penghemat baterai membatasi aplikasi ini. Tutup yang lain, izinkan aplikasi berjalan di latar belakang, lalu coba lagi. Detailnya ada di Laporan rekaman terakhir."
            }
            if (m.contains("foreground service")) {
                return "Android menolak layanan latar depan untuk perekam. Izinkan aplikasi berjalan di latar belakang (pengaturan baterai) lalu coba lagi."
            }
            return "Gagal memulai perekaman: $m"
        }
    }
}
