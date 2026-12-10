package com.wakanakinme.aiservise.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FrameMonitor
import com.wakanakinme.aiservise.shizuku.ShizukuManager

/** Foreground service that keeps the floating ball alive. */
class OverlayService : Service() {
    private var controller: OverlayController? = null
    private var fpsHeld = false
    private var hidden = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        running = true
        ShizukuManager.init()
        createChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            ApiCompat.startForeground(
                this,
                NOTIF_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (ACTION_STOP == action) {
            Prefs.get(this).setOverlayEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Perms.canDrawOverlays(this)) {
            Dbg.d("overlay", "izin tampil di atas aplikasi lain belum ada")
            stopSelf()
            return START_NOT_STICKY
        }
        if (controller == null) {
            controller = OverlayController(this).also { it.show() }
            FrameMonitor.acquire(this)
            fpsHeld = true
        }
        if (ACTION_TOGGLE_HIDE == action) setHidden(!hidden)
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        instance = null
        controller?.destroy()
        controller = null
        if (fpsHeld) FrameMonitor.release()
        fpsHeld = false
        super.onDestroy()
    }

    private fun setHidden(h: Boolean) {
        hidden = h
        controller?.setHidden(h)
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIF_ID, buildNotification())
        } catch (_: Throwable) {
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL,
            "Overlay Wakana Kinme",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            description = "Menjaga bola melayang tetap aktif"
        }
        nm.createNotificationChannel(ch)
    }

    private fun servicePending(action: String, code: Int): PendingIntent {
        val i = Intent(this, OverlayService::class.java).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(this, code, i, flags)
        } else {
            PendingIntent.getService(this, code, i, flags)
        }
    }

    private fun buildNotification(): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_w)
        b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Wakana Kinme Ai Servise")
            .setContentText(if (hidden) "Bola disembunyikan sementara" else "Bola melayang aktif")
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    icon,
                    if (hidden) "Tampilkan" else "Sembunyikan",
                    servicePending(ACTION_TOGGLE_HIDE, 1)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(icon, "Hentikan", servicePending(ACTION_STOP, 2)).build()
            )
        return b.build()
    }

    companion object {
        const val ACTION_STOP = "com.wakanakinme.aiservise.action.STOP"
        const val ACTION_TOGGLE_HIDE = "com.wakanakinme.aiservise.action.TOGGLE_HIDE"
        private const val CHANNEL = "overlay"
        private const val NOTIF_ID = 1001

        @JvmField
        @Volatile
        var running = false

        @Volatile
        private var instance: OverlayService? = null

        @JvmStatic
        fun start(c: Context) {
            try {
                val i = Intent(c, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (t: Throwable) {
                Dbg.d("overlay", "gagal menjalankan layanan: $t")
            }
        }

        @JvmStatic
        fun stop(c: Context) {
            try {
                c.stopService(Intent(c, OverlayService::class.java))
            } catch (_: Throwable) {
            }
        }

        @JvmStatic
        fun applyNow() {
            instance?.controller?.applyPrefs()
        }

        @JvmStatic
        fun setHiddenFromUi(h: Boolean) {
            instance?.setHidden(h)
        }

        @JvmStatic
        fun isHidden(): Boolean = instance?.hidden == true
    }
}
