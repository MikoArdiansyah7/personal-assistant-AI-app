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
import com.wakanakinme.aiservise.ai.GameScreenTranslator
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.AudioBoostEngine
import com.wakanakinme.aiservise.fps.FrameMonitor
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.pro.WifiLowLatencyEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.shizuku.ShizukuManager

/** Foreground service that keeps the floating ball, Dynamic Island, and Game Translator alive. */
class OverlayService : Service() {
    private var controller: OverlayController? = null
    private var islandController: DynamicIslandController? = null
    private var gameTranslateOverlay: GameTranslateOverlay? = null
    private var hud1Overlay: HardwareHudOverlay? = null
    private var hud2Overlay: NetFpsGraphOverlay? = null
    private var autoTapOverlay: AutoTapOverlay? = null
    private var tintOverlay: ScreenTintOverlay? = null
    private var topShadeOverlay: TopEdgeShadeOverlay? = null
    private var fpsHeld = false
    private var hidden = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        running = true
        ShizukuManager.init()
        ShizukuManager.probeRootAsync(this)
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
        val prefs = Prefs.get(this)
        if (ACTION_STOP == action) {
            prefs.setOverlayEnabled(false)
            prefs.setIslandEnabled(false)
            prefs.setGameTranslateOverlayEnabled(false)
            prefs.setHud1Enabled(false)
            prefs.setHud2Enabled(false)
            prefs.setAutoTapEnabled(false)
            prefs.setWifiLowLatencyEnabled(false)
            WifiLowLatencyEngine.release()
            GameScreenTranslator.hidePanel()
            stopSelf()
            return START_NOT_STICKY
        }
        val hasProEarly = prefs.nightShiftEnabled() || prefs.extraDimLevel() > 0 ||
            prefs.keepAwakeEnabled() || prefs.shakeActionEnabled() || prefs.wifiLowLatencyEnabled()
        if (!Perms.canDrawOverlays(this) && !hasProEarly) {
            Dbg.d("overlay", "izin tampil di atas aplikasi lain belum ada")
            stopSelf()
            return START_NOT_STICKY
        }
        syncModules()
        val hasProSvc = prefs.nightShiftEnabled() || prefs.extraDimLevel() > 0 ||
            prefs.keepAwakeEnabled() || prefs.shakeActionEnabled() || prefs.wifiLowLatencyEnabled()
        if (controller == null &&
            islandController == null &&
            gameTranslateOverlay == null &&
            hud1Overlay == null &&
            hud2Overlay == null &&
            autoTapOverlay == null &&
            topShadeOverlay == null &&
            !hasProSvc
        ) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (ACTION_TOGGLE_HIDE == action && controller != null) {
            setHidden(!hidden)
        }
        updateNotification()
        return START_STICKY
    }

    private fun syncModules() {
        val prefs = Prefs.get(this)
        val wantBubble = prefs.overlayEnabled()
        val wantIsland = prefs.islandEnabled()
        val wantGameTranslate = prefs.gameTranslateOverlayEnabled() || GameScreenTranslator.current().panelVisible

        if (wantBubble && controller == null) {
            controller = OverlayController(this).also {
                if (hidden) it.setHidden(true)
                it.show()
            }
        } else if (!wantBubble && controller != null) {
            controller?.destroy()
            controller = null
            hidden = false
        }

        if (wantIsland && islandController == null) {
            islandController = DynamicIslandController(this).also { it.show() }
        } else if (!wantIsland && islandController != null) {
            islandController?.destroy()
            islandController = null
        }

        if (wantGameTranslate) {
            val gto = gameTranslateOverlay ?: GameTranslateOverlay(this).also { gameTranslateOverlay = it }
            gto.show()
            gto.syncPrefs()
        } else if (gameTranslateOverlay != null) {
            gameTranslateOverlay?.destroy()
            gameTranslateOverlay = null
        }

        val wantHud1 = prefs.hud1Enabled()
        if (wantHud1 && hud1Overlay == null) {
            hud1Overlay = HardwareHudOverlay(this).also { it.show() }
        } else if (!wantHud1 && hud1Overlay != null) {
            hud1Overlay?.destroy()
            hud1Overlay = null
        }

        val wantHud2 = prefs.hud2Enabled()
        if (wantHud2 && hud2Overlay == null) {
            hud2Overlay = NetFpsGraphOverlay(this).also { it.show() }
        } else if (!wantHud2 && hud2Overlay != null) {
            hud2Overlay?.destroy()
            hud2Overlay = null
        }

        val wantAutoTap = prefs.autoTapEnabled()
        if (wantAutoTap && autoTapOverlay == null) {
            autoTapOverlay = AutoTapOverlay(this).also { it.show() }
        } else if (!wantAutoTap && autoTapOverlay != null) {
            autoTapOverlay?.destroy()
            autoTapOverlay = null
        }

        val wantTint = prefs.nightShiftEnabled() || prefs.extraDimLevel() > 0 || prefs.keepAwakeEnabled()
        if (wantTint) {
            val t = tintOverlay ?: ScreenTintOverlay(this).also { tintOverlay = it }
            t.sync()
        } else {
            tintOverlay?.destroy()
            tintOverlay = null
        }

        val wantTopShade = prefs.liquidGlobalShadeEnabled() && Perms.canDrawOverlays(this)
        if (wantTopShade) {
            val ts = topShadeOverlay ?: TopEdgeShadeOverlay(this).also { topShadeOverlay = it }
            ts.show()
            ts.applyPrefs()
        } else if (topShadeOverlay != null) {
            topShadeOverlay?.destroy()
            topShadeOverlay = null
        }

        ProFeaturesEngine.syncShakeDetector(this)
        AudioBoostEngine.sync(this)
        WifiLowLatencyEngine.sync(this)

        val needFps = controller != null || islandController != null || hud1Overlay != null || hud2Overlay != null
        if (needFps && !fpsHeld) {
            FrameMonitor.acquire(this)
            fpsHeld = true
        } else if (!needFps && fpsHeld) {
            FrameMonitor.release()
            fpsHeld = false
        }
    }

    override fun onDestroy() {
        RecorderService.unbindKeepAliveFrom(this)
        running = false
        instance = null
        controller?.destroy()
        controller = null
        islandController?.destroy()
        islandController = null
        gameTranslateOverlay?.destroy()
        gameTranslateOverlay = null
        hud1Overlay?.destroy()
        hud1Overlay = null
        hud2Overlay?.destroy()
        hud2Overlay = null
        autoTapOverlay?.destroy()
        autoTapOverlay = null
        tintOverlay?.destroy()
        tintOverlay = null
        topShadeOverlay?.destroy()
        topShadeOverlay = null
        Prefs.get(this).let {
            if (!it.shakeActionEnabled()) ProFeaturesEngine.syncShakeDetector(this)
        }
        if (fpsHeld) FrameMonitor.release()
        fpsHeld = false
        AudioBoostEngine.release()
        WifiLowLatencyEngine.release()
        super.onDestroy()
    }

    private fun setHidden(h: Boolean) {
        hidden = h
        controller?.setHidden(h)
        updateNotification()
    }

    private fun updateNotification() {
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
            "Overlay & Dynamic Island",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            description = "Menjaga bola melayang dan Dynamic Island tetap aktif"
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
        val prefs = Prefs.get(this)
        val hasBubble = prefs.overlayEnabled()
        val hasIsland = prefs.islandEnabled()
        val hasGameTrans = prefs.gameTranslateOverlayEnabled()
        val hasHud1 = prefs.hud1Enabled()
        val hasHud2 = prefs.hud2Enabled()
        val hasAutoTap = prefs.autoTapEnabled()
        val hasLowLat = prefs.wifiLowLatencyEnabled()
        val hasTopShade = prefs.liquidGlobalShadeEnabled()
        val statusMsg = when {
            hasAutoTap -> "Auto Tap (1–20 titik) aktif"
            hasBubble && hasIsland -> if (hidden) "Dynamic Island aktif (bola tersembunyi)" else "Bola melayang & Dynamic Island aktif"
            hasTopShade && hasIsland -> "Dynamic Island & LiquidOS Tarik Atas aktif"
            hasTopShade && !hasBubble -> "LiquidOS Tarik dari Atas aktif"
            hasIsland -> "Dynamic Island aktif"
            hasHud1 && hasHud2 -> "Overlay Monitor Hardware & Grafik FPS aktif"
            hasHud1 -> "Overlay Monitor Hardware aktif"
            hasHud2 -> if (hasLowLat) "Overlay Grafik FPS + Wi-Fi Low-Latency aktif" else "Overlay Grafik FPS & Jaringan aktif"
            hasLowLat -> "Wi-Fi Low-Latency Cloud Game aktif"
            hasGameTrans && !hasBubble -> "Gelembung Terjemah Game 文A aktif"
            hidden -> "Bola disembunyikan sementara"
            else -> "Bola melayang aktif"
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_w)
        b.setSmallIcon(R.drawable.ic_stat_w)
            .setContentTitle("Wakana Kinme Ai Servise")
            .setContentText(statusMsg)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(open)
        if (hasBubble) {
            b.addAction(
                Notification.Action.Builder(
                    icon,
                    if (hidden) "Tampilkan" else "Sembunyikan",
                    servicePending(ACTION_TOGGLE_HIDE, 1)
                ).build()
            )
        }
        b.addAction(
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
        fun syncOrStop(c: Context) {
            val prefs = Prefs.get(c)
            val needPro = prefs.nightShiftEnabled() || prefs.extraDimLevel() > 0 ||
                prefs.keepAwakeEnabled() || prefs.shakeActionEnabled() || prefs.wifiLowLatencyEnabled()
            val needGameTrans = prefs.gameTranslateOverlayEnabled() || GameScreenTranslator.current().panelVisible
            val needHud = prefs.hud1Enabled() || prefs.hud2Enabled() || prefs.autoTapEnabled()
            val needTopShade = prefs.liquidGlobalShadeEnabled()
            if (prefs.overlayEnabled() || prefs.islandEnabled() || needGameTrans || needHud || needPro || needTopShade) {
                if (Perms.canDrawOverlays(c) || needPro) {
                    val inst = instance
                    if (inst != null) {
                        inst.syncModules()
                        inst.updateNotification()
                    } else {
                        start(c)
                    }
                }
            } else {
                stop(c)
            }
        }

        @JvmStatic
        fun ensureGameTranslateShown(c: Context) {
            if (!Perms.canDrawOverlays(c)) return
            val inst = instance
            if (inst != null) {
                inst.syncModules()
                inst.updateNotification()
            } else {
                start(c)
            }
        }

        @JvmStatic
        fun applyNow() {
            val inst = instance ?: return
            inst.syncModules()
            inst.controller?.applyPrefs()
            inst.islandController?.applyPrefs(animate = false)
            inst.gameTranslateOverlay?.syncPrefs()
            inst.hud1Overlay?.applyPrefs()
            inst.hud2Overlay?.applyPrefs()
            inst.autoTapOverlay?.applyPrefs()
            inst.topShadeOverlay?.applyPrefs()
            inst.updateNotification()
        }

        @JvmStatic
        fun setHiddenFromUi(h: Boolean) {
            instance?.setHidden(h)
        }

        @JvmStatic
        fun hideOverlaysBriefly(ms: Long) {
            val inst = instance ?: return
            inst.controller?.hideBubbleBriefly(ms)
            inst.islandController?.hideBriefly(ms)
        }

        @JvmStatic
        fun setCaptureHidden(hidden: Boolean) {
            val inst = instance ?: return
            inst.controller?.setCaptureHidden(hidden)
            inst.islandController?.setCaptureHidden(hidden)
            inst.gameTranslateOverlay?.setCaptureHidden(hidden)
            inst.hud1Overlay?.setCaptureHidden(hidden)
            inst.hud2Overlay?.setCaptureHidden(hidden)
            inst.autoTapOverlay?.setCaptureHidden(hidden)
            inst.topShadeOverlay?.setCaptureHidden(hidden)
        }

        @JvmStatic
        fun setGameTranslateCaptureHidden(hidden: Boolean) {
            instance?.gameTranslateOverlay?.setCaptureHidden(hidden)
        }

        @JvmStatic
        fun isHidden(): Boolean = instance?.hidden == true

        @JvmStatic
        internal fun current(): OverlayService? = instance
    }
}
