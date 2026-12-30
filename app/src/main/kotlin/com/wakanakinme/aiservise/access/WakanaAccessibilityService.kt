package com.wakanakinme.aiservise.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import com.wakanakinme.aiservise.ai.WakanaVoiceService
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.launcher.GameSpaceManager
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.record.RecorderService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Performs AssistiveTouch-style system actions, tells the firewall which app is in front,
 * captures on-demand screen bitmaps for Game Translate (API 30+), and revives the overlay if killed.
 */
@SuppressLint("AccessibilityPolicy")
class WakanaAccessibilityService : AccessibilityService() {
    private var lastWatch = 0L
    private val mainH = Handler(Looper.getMainLooper())
    private val shotExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var homePackagesCache: Set<String> = emptySet()
    private var homePackagesLoadedMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        currentLiveAppPkg = ""
        refreshHomePackages(force = true)
        Dbg.d("a11y", "layanan aksesibilitas terhubung")
        lastWatch = 0L
        FirewallVpnService.setTrackingLost(false)
        watchdog()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val cs = e.packageName
        if (cs != null) {
            val p = cs.toString()
            val cls = e.className?.toString() ?: ""
            if (isNonAppWindow(p, cls)) {
                currentLiveAppPkg = ""
            } else {
                val pkgChanged = currentLiveAppPkg != p
                currentLiveAppPkg = p
                ForegroundTracker.onWindowChanged(p)
                if (pkgChanged) {
                    GameSpaceManager.onAppOpened(this, p)
                }
            }
            if (isLeavingToSystem(p, cls)) {
                ForegroundTracker.clearRaw()
            } else if (trackForFirewall(p, cls)) {
                ForegroundTracker.onWindowChangedRaw(p)
            }
        }
        watchdog()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        WakanaUiAutomation.cancelPending()
        currentLiveAppPkg = ""
        RecorderService.unbindKeepAliveFrom(this)
        instance = null
        FirewallVpnService.setTrackingLost(true)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        WakanaUiAutomation.cancelPending()
        currentLiveAppPkg = ""
        shotExecutor.shutdown()
        RecorderService.unbindKeepAliveFrom(this)
        instance = null
        FirewallVpnService.setTrackingLost(true)
        super.onDestroy()
    }

    private fun refreshHomePackages(force: Boolean = false): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (!force && homePackagesCache.isNotEmpty() && now - homePackagesLoadedMs < 60_000L) {
            return homePackagesCache
        }
        val set = HashSet<String>()
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = packageManager.queryIntentActivities(homeIntent, 0)
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) set.add(pkg)
            }
        } catch (_: Throwable) {
        }
        homePackagesCache = set
        homePackagesLoadedMs = now
        return set
    }

    internal fun isHomePackage(p: String): Boolean {
        if (p.isBlank()) return true
        if (p in refreshHomePackages()) return true
        val low = p.lowercase()
        return low.contains("launcher3") ||
            low.contains("nexuslauncher") ||
            low.contains("xoslauncher") ||
            low.contains("hilauncher") ||
            low == "com.miui.home" ||
            low == "com.sec.android.app.launcher" ||
            low == "com.oppo.launcher" ||
            low == "com.coloros.launcher" ||
            low == "com.realme.launcher" ||
            low == "com.bbk.launcher2" ||
            low == "com.vivo.launcher" ||
            low.contains("transsion.") && low.contains("launcher")
    }

    private fun isNonAppWindow(p: String, cls: String): Boolean {
        if (p.isBlank()) return true
        if (p == packageName) return true
        if (p == "com.android.systemui" || p == "android") return true
        if (p.contains("inputmethod") || p.contains("permissioncontroller")) return true
        if (isHomePackage(p)) return true
        if (cls.contains("RecentsActivity", ignoreCase = true) || cls.contains("Launcher", ignoreCase = true)) {
            return true
        }
        return false
    }

    private fun isLeavingToSystem(p: String, cls: String): Boolean {
        if (p == "com.android.systemui") {
            return cls.contains("Recents", ignoreCase = true) ||
                cls.contains("Overview", ignoreCase = true) ||
                cls.contains("Keyguard", ignoreCase = true) ||
                cls.contains("Lockscreen", ignoreCase = true) ||
                cls.contains("Bouncer", ignoreCase = true) ||
                cls.contains("Launcher", ignoreCase = true)
        }
        return false
    }

    private fun trackForFirewall(p: String, cls: String): Boolean {
        if (p == "com.android.systemui" || p == "android" || p.contains("inputmethod") || p.contains("permissioncontroller")) {
            return false
        }
        if (p == packageName) {
            return cls.contains("Activity")
        }
        return true
    }

    private fun watchdog() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWatch < 15000) return
        lastWatch = now
        try {
            val p = Prefs.get(this)
            if ((p.overlayEnabled() || p.islandEnabled() || p.gameTranslateOverlayEnabled() || p.hud1Enabled() || p.hud2Enabled() || p.hud3Enabled() || p.autoTapEnabled()) &&
                !OverlayService.running &&
                Perms.canDrawOverlays(this)
            ) {
                Dbg.d("a11y", "overlay mati, dihidupkan lagi")
                OverlayService.start(this)
            }
        } catch (t: Throwable) {
            Dbg.d("a11y", "watchdog gagal: $t")
        }
    }

    companion object {
        @JvmField
        @Volatile
        var instance: WakanaAccessibilityService? = null

        @Volatile
        private var currentLiveAppPkg: String = ""

        const val BACK = GLOBAL_ACTION_BACK
        const val HOME = GLOBAL_ACTION_HOME
        const val RECENTS = GLOBAL_ACTION_RECENTS
        const val NOTIFICATIONS = GLOBAL_ACTION_NOTIFICATIONS
        const val QUICK_SETTINGS = GLOBAL_ACTION_QUICK_SETTINGS
        const val POWER_DIALOG = GLOBAL_ACTION_POWER_DIALOG
        const val LOCK_SCREEN = GLOBAL_ACTION_LOCK_SCREEN
        const val SCREENSHOT = GLOBAL_ACTION_TAKE_SCREENSHOT
        const val SPLIT_SCREEN = GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN

        @JvmStatic
        fun currentCaptureTargetPkg(): String {
            val s = instance ?: return ""
            val live = currentLiveAppPkg
            if (live.isBlank() || s.isNonAppWindow(live, "")) return ""
            val activeWin = try {
                s.rootInActiveWindow?.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
            if (activeWin != null && activeWin != live) return ""
            return live
        }

        /**
         * Captures an on-demand clean software ARGB_8888 Bitmap of the current screen (API 30+),
         * briefly hiding Wakana overlays for 2 Choreographer frames so game text is unobstructed.
         */
        @JvmStatic
        fun captureScreenForTranslation(onResult: (Bitmap?, String?) -> Unit) {
            val s = instance
            if (s == null) {
                onResult(null, "Aktifkan Aksesibilitas Wakana dulu agar bisa membaca layar game.")
                return
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                onResult(null, "Terjemah layar membutuhkan Android 11 atau lebih baru.")
                return
            }
            captureRawApi30(s, onResult)
        }

        @RequiresApi(30)
        private fun captureRawApi30(
            service: WakanaAccessibilityService,
            onResult: (Bitmap?, String?) -> Unit,
        ) {
            val restored = AtomicBoolean(false)
            val completed = AtomicBoolean(false)
            val restoreOverlays = {
                if (restored.compareAndSet(false, true)) {
                    service.mainH.post {
                        OverlayService.setGameTranslateCaptureHidden(false)
                        WakanaVoiceService.setCaptureHidden(false)
                    }
                }
            }
            val deliver = { bmp: Bitmap?, err: String? ->
                if (completed.compareAndSet(false, true)) {
                    service.mainH.post { onResult(bmp, err) }
                } else {
                    bmp?.recycle()
                }
            }
            val safetyRestore = Runnable {
                restoreOverlays()
                deliver(null, "Waktu tunggu tangkapan layar habis. Coba lagi sebentar.")
            }

            service.mainH.post {
                OverlayService.setGameTranslateCaptureHidden(true)
                WakanaVoiceService.setCaptureHidden(true)
                service.mainH.postDelayed(safetyRestore, 1400L)

                Choreographer.getInstance().postFrameCallback {
                    Choreographer.getInstance().postFrameCallback {
                        try {
                            service.takeScreenshot(
                                Display.DEFAULT_DISPLAY,
                                service.shotExecutor,
                                object : TakeScreenshotCallback {
                                    override fun onSuccess(screenshot: ScreenshotResult) {
                                        service.mainH.removeCallbacks(safetyRestore)
                                        restoreOverlays()
                                        val hb = screenshot.hardwareBuffer
                                        var soft: Bitmap? = null
                                        var err: String? = null
                                        try {
                                            val wrapped = Bitmap.wrapHardwareBuffer(hb, screenshot.colorSpace)
                                            if (wrapped != null) {
                                                soft = wrapped.copy(Bitmap.Config.ARGB_8888, false)
                                                wrapped.recycle()
                                            }
                                            if (soft == null) {
                                                err = "Gagal menyalin gambar layar."
                                            }
                                        } catch (t: Throwable) {
                                            soft?.recycle()
                                            soft = null
                                            err = t.localizedMessage ?: "Gagal memproses tangkapan layar."
                                        } finally {
                                            try {
                                                hb.close()
                                            } catch (_: Throwable) {
                                            }
                                        }
                                        deliver(soft, err)
                                    }

                                    override fun onFailure(errorCode: Int) {
                                        service.mainH.removeCallbacks(safetyRestore)
                                        restoreOverlays()
                                        val msg = if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                            "Terlalu cepat, tunggu 1 detik lalu coba lagi."
                                        } else {
                                            "Gagal menangkap layar (kode $errorCode)."
                                        }
                                        deliver(null, msg)
                                    }
                                },
                            )
                        } catch (t: Throwable) {
                            service.mainH.removeCallbacks(safetyRestore)
                            restoreOverlays()
                            deliver(null, t.localizedMessage ?: "Gagal memanggil screenshot sistem.")
                        }
                    }
                }
            }
        }

        @JvmStatic
        fun perform(action: Int): Boolean {
            val s = instance ?: return false
            return try {
                s.performGlobalAction(action)
            } catch (t: Throwable) {
                Dbg.d("a11y", "aksi gagal: $t")
                false
            }
        }

        @JvmStatic
        fun dispatchTapAt(
            x: Float,
            y: Float,
            holdMs: Long = 18L,
            onCompleted: () -> Unit = {},
            onCancelled: () -> Unit = {},
        ): Boolean {
            val s = instance ?: return false
            if (x < 0f || y < 0f || !x.isFinite() || !y.isFinite()) return false
            return try {
                val path = Path().apply { moveTo(x, y) }
                val stroke = GestureDescription.StrokeDescription(path, 0L, holdMs.coerceIn(10L, 80L))
                val gd = GestureDescription.Builder().addStroke(stroke).build()
                val cb = object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onCompleted()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onCancelled()
                    }
                }
                s.dispatchGesture(gd, cb, s.mainH)
            } catch (t: Throwable) {
                Dbg.d("a11y", "dispatchTapAt gagal: $t")
                false
            }
        }
    }
}
