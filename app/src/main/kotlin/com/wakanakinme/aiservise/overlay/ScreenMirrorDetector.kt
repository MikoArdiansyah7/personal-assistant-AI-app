package com.wakanakinme.aiservise.overlay

import android.app.Notification
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.service.notification.StatusBarNotification
import android.view.Display
import java.util.Locale

/**
 * Detects active screen mirroring, wireless casting, HDMI presentation, external screen sharing,
 * or third-party screen recording so Dynamic Island can display its privacy indicator dot just
 * like iPhone — with zero polling overhead and zero notification text exposure.
 */
object ScreenMirrorDetector {
    private val SYSTEM_OR_CAST_PKGS = setOf(
        "android",
        "com.android.systemui",
        "com.google.android.gms",
        "com.samsung.android.smartmirroring",
        "com.samsung.android.mdx.quickboard",
        "com.xiaomi.mirror",
        "com.coloros.screenrecorder",
        "com.oplus.screenrecorder",
        "com.heytap.cast",
        "com.transsion.screenrecord",
        "com.vivo.screenrecord",
    )

    private val SYSTEM_KEYWORDS = arrayOf(
        "mirror",
        "cast",
        "screen record",
        "record screen",
        "screen shar",
        "sharing screen",
        "share screen",
        "wireless display",
        "smart view",
        "scrcpy",
        "merekam layar",
        "rekaman layar",
        "berbagi layar",
        "bagikan layar",
        "pencerminan layar",
        "tampilan nirkabel",
        "proyeksi layar",
        "menayangkan layar",
        "transmisi layar",
    )

    private val GENERAL_ONGOING_PHRASES = arrayOf(
        "screen sharing",
        "sharing your screen",
        "sharing screen",
        "share screen",
        "screen mirroring",
        "mirroring screen",
        "screen recording",
        "recording screen",
        "recording your screen",
        "wireless display",
        "smart view",
        "cast screen",
        "casting screen",
        "berbagi layar",
        "membagikan layar",
        "bagikan layar",
        "pencerminan layar",
        "merekam layar",
        "rekaman layar",
        "menayangkan layar",
        "tampilan nirkabel",
        "proyeksi layar",
        "transmisi layar",
    )

    /**
     * Checks whether any active non-default display (Miracast, Wi-Fi Display, HDMI/USB-C mirror,
     * Chromecast/Presentation display, or public virtual display) is currently attached.
     * Excludes our own internal screen recorder virtual display.
     */
    fun hasActiveMirrorDisplay(dm: DisplayManager?): Boolean {
        if (dm == null) return false
        return try {
            val displays = dm.displays ?: return false
            displays.any { d ->
                if (d == null || d.displayId == Display.DEFAULT_DISPLAY) return@any false
                if (d.state == Display.STATE_OFF) return@any false
                val name = d.name.orEmpty().lowercase(Locale.ROOT)
                !name.contains("wakana")
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Strictly inspects ONLY ongoing notification metadata to detect active screen mirroring,
     * casting, or screen sharing without storing or exposing any notification message text.
     */
    fun isScreenMirrorNotification(ownPkg: String, sbn: StatusBarNotification?): Boolean {
        if (sbn == null) return false
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isEmpty() || pkg == ownPkg) return false
        val n = sbn.notification ?: return false
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) == 0) return false

        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val channel = if (Build.VERSION.SDK_INT >= 26) n.channelId.orEmpty() else ""
        if (title.isEmpty() && text.isEmpty() && channel.isEmpty()) return false

        val combined = buildString(title.length + text.length + channel.length + 4) {
            append(title)
            append(' ')
            append(text)
            append(' ')
            append(channel)
        }.lowercase(Locale.ROOT)

        if (pkg in SYSTEM_OR_CAST_PKGS) {
            if (SYSTEM_KEYWORDS.any { combined.contains(it) }) return true
        }
        return GENERAL_ONGOING_PHRASES.any { combined.contains(it) }
    }
}
