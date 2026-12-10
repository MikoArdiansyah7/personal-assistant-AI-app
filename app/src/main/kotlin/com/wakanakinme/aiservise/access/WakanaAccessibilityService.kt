package com.wakanakinme.aiservise.access

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.overlay.OverlayService

/**
 * Performs AssistiveTouch-style system actions, tells the firewall which app is in front,
 * and revives the overlay if killed by battery manager. Does not read screen content.
 */
@SuppressLint("AccessibilityPolicy")
class WakanaAccessibilityService : AccessibilityService() {
    private var lastWatch = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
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
            if (!ignored(p)) ForegroundTracker.onWindowChanged(p)
            if (trackForFirewall(p, e.className)) ForegroundTracker.onWindowChangedRaw(p)
        }
        watchdog()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        FirewallVpnService.setTrackingLost(true)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        FirewallVpnService.setTrackingLost(true)
        super.onDestroy()
    }

    private fun trackForFirewall(p: String, cls: CharSequence?): Boolean {
        if (p == "com.android.systemui" || p == "android" || p.contains("inputmethod") || p.contains("permissioncontroller")) {
            return false
        }
        if (p == packageName) {
            val cn = cls?.toString() ?: ""
            return cn.endsWith("MainActivity") ||
                cn.endsWith("OverlaySettingsActivity") ||
                cn.endsWith("RecorderSettingsActivity") ||
                cn.endsWith("VpnPermissionActivity")
        }
        return true
    }

    private fun ignored(p: String): Boolean =
        p == packageName || p == "com.android.systemui" || p == "android" || p.contains("inputmethod")

    private fun watchdog() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWatch < 15000) return
        lastWatch = now
        try {
            if (Prefs.get(this).overlayEnabled() && !OverlayService.running && Perms.canDrawOverlays(this)) {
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

        const val BACK = GLOBAL_ACTION_BACK
        const val HOME = GLOBAL_ACTION_HOME
        const val RECENTS = GLOBAL_ACTION_RECENTS
        const val NOTIFICATIONS = GLOBAL_ACTION_NOTIFICATIONS
        const val QUICK_SETTINGS = GLOBAL_ACTION_QUICK_SETTINGS
        const val POWER_DIALOG = GLOBAL_ACTION_POWER_DIALOG
        const val LOCK_SCREEN = GLOBAL_ACTION_LOCK_SCREEN
        const val SCREENSHOT = GLOBAL_ACTION_TAKE_SCREENSHOT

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
    }
}
