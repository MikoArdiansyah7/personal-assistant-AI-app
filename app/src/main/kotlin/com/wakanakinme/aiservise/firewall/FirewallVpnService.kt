package com.wakanakinme.aiservise.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Privacy firewall without root: local VPN routing blocked apps into a dead end.
 */
class FirewallVpnService : VpnService(), ForegroundTracker.Listener {
    private var tun: ParcelFileDescriptor? = null
    private val homePackages = HashSet<String>()
    private var lastKey = ""
    private var lastText = ""
    private val applyTask = Runnable { applyNow() }

    override fun onCreate() {
        super.onCreate()
        try {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            for (ri in packageManager.queryIntentActivities(home, 0)) {
                homePackages.add(ri.activityInfo.packageName)
            }
        } catch (_: Throwable) {
        }
        createChannel()
        startForeground(NOTIF_ID, buildNotification("Menyiapkan firewall…"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        instance = this
        running = true
        startForeground(
            NOTIF_ID,
            buildNotification(if (lastText.isEmpty()) "Menyiapkan firewall…" else lastText)
        )
        ForegroundTracker.setListener(this)
        resolveInitialForeground()
        schedule(0)
        fire()
        return START_STICKY
    }

    override fun onRevoke() {
        Dbg.d("firewall", "VPN dicabut sistem atau VPN lain")
        shutdown()
    }

    override fun onDestroy() {
        val was = running
        running = false
        if (instance == this) instance = null
        MAIN.removeCallbacks(applyTask)
        ForegroundTracker.setListener(null)
        closeTun()
        if (was) fire()
        super.onDestroy()
    }

    override fun onForeground(pkg: String) {
        schedule(250)
    }

    private fun schedule(delay: Long) {
        MAIN.removeCallbacks(applyTask)
        MAIN.postDelayed(applyTask, delay)
    }

    private fun resolveInitialForeground() {
        if (ForegroundTracker.raw().isNotEmpty()) return
        Thread({
            if (ShizukuManager.state(this) != ShizukuManager.READY) return@Thread
            val r = ForegroundTracker.resolveViaShell()
            if (r != null) ForegroundTracker.onWindowChangedRaw(r)
        }, "wk-fw-fg").start()
    }

    private fun applyNow() {
        if (!running) return
        val allow = LinkedHashSet(Prefs.get(this).fwExceptions())
        val fg = if (trackingLost) "" else ForegroundTracker.raw()
        var active = ""
        if (fg.isNotEmpty() && fg != packageName && !homePackages.contains(fg)) {
            allow.add(fg)
            active = fg
        }
        val key = allow.toString()
        if (tun != null && key == lastKey) return
        if (!rebuild(allow)) return
        lastKey = key
        val extra = Prefs.get(this).fwExceptions().size
        var text = when {
            trackingLost -> "Aksesibilitas mati: semua aplikasi diblokir"
            active.isEmpty() -> "Semua aplikasi diblokir"
            else -> "Online: ${label(active)}"
        }
        if (extra > 0) text += " + $extra pengecualian"
        updateNotification(text)
    }

    private fun rebuild(allow: Set<String>): Boolean {
        val b = Builder()
            .setSession("Wakana Firewall")
            .setMtu(1500)
            .addAddress("10.119.0.1", 32)
            .addAddress("fd00:119:0:1::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
        for (p in allow) {
            try {
                b.addDisallowedApplication(p)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }
        return try {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            b.setConfigureIntent(
                PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
            )
            val next = b.establish()
            if (next == null) {
                Dbg.d("firewall", "izin VPN belum ada, firewall berhenti")
                shutdown()
                false
            } else {
                val old = tun
                tun = next
                if (old != null) {
                    try {
                        old.close()
                    } catch (_: IOException) {
                    }
                }
                Dbg.d("firewall", "diizinkan: $allow")
                true
            }
        } catch (t: Throwable) {
            Dbg.d("firewall", "gagal membangun VPN: $t")
            shutdown()
            false
        }
    }

    private fun closeTun() {
        val t = tun
        if (t != null) {
            try {
                t.close()
            } catch (_: IOException) {
            }
            tun = null
        }
    }

    @Suppress("DEPRECATION")
    private fun shutdown() {
        val was = running
        running = false
        if (instance == this) instance = null
        MAIN.removeCallbacks(applyTask)
        ForegroundTracker.setListener(null)
        closeTun()
        lastKey = ""
        lastText = ""
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        } catch (_: Throwable) {
        }
        stopSelf()
        if (was) fire()
    }

    private fun label(pkg: String): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Throwable) {
        pkg
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(CHANNEL, "Firewall privasi", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(text: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
        } else {
            Notification.Builder(this)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val off = Intent(this, FirewallStopReceiver::class.java).setAction(FirewallStopReceiver.ACTION)
        val stop = PendingIntent.getBroadcast(this, 3, off, flags)
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_w)
        b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Firewall privasi aktif")
            .setContentText(text)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(icon, "Matikan", stop).build())
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW)
        return b.build()
    }

    private fun updateNotification(text: String) {
        if (text == lastText) return
        lastText = text
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val CHANNEL = "firewall"
        private const val NOTIF_ID = 1002
        private val MAIN = Handler(Looper.getMainLooper())
        private val LISTENERS = CopyOnWriteArrayList<Runnable>()

        @JvmField
        @Volatile
        var running = false

        @Volatile
        private var trackingLost = false
        private var instance: FirewallVpnService? = null

        @JvmStatic
        fun start(c: Context) {
            try {
                val i = Intent(c, FirewallVpnService::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (t: Throwable) {
                Dbg.d("firewall", "gagal start: $t")
            }
        }

        @JvmStatic
        fun stop(c: Context) {
            val s = instance
            if (s != null) {
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    s.shutdown()
                } else {
                    MAIN.post { s.shutdown() }
                }
                return
            }
            try {
                c.stopService(Intent(c, FirewallVpnService::class.java))
            } catch (_: Throwable) {
            }
        }

        @JvmStatic
        fun addListener(r: Runnable) {
            LISTENERS.addIfAbsent(r)
        }

        @JvmStatic
        fun removeListener(r: Runnable) {
            LISTENERS.remove(r)
        }

        private fun fire() {
            for (r in LISTENERS) MAIN.post(r)
        }

        @JvmStatic
        fun setTrackingLost(lost: Boolean) {
            trackingLost = lost
            instance?.schedule(0)
        }
    }
}
