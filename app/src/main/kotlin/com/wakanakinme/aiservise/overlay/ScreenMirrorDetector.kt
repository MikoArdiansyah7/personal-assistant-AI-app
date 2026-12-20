package com.wakanakinme.aiservise.overlay

import android.app.Notification
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.service.notification.StatusBarNotification
import android.view.Display
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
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

    private val MIRROR_DISPLAY_KEYWORDS = arrayOf(
        "scrcpy",
        "vysor",
        "airplay",
        "apower",
        "letsview",
        "deskreen",
        "qtscrcpy",
        "mirror",
        "cast",
        "wireless",
        "smart view",
        "hdmi",
        "presentation",
    )

    /**
     * Checks whether any active non-default display (Miracast, Wi-Fi Display, HDMI/USB-C mirror,
     * Chromecast/Presentation display, or public virtual display) is currently attached.
     * Excludes our own internal screen recorder virtual display.
     */
    fun hasActiveMirrorDisplay(dm: DisplayManager?): Boolean {
        if (dm == null) return false
        return try {
            val checkList = ArrayList<Display>()
            dm.displays?.let { checkList.addAll(it) }
            try {
                dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.let { checkList.addAll(it) }
            } catch (_: Throwable) {
            }
            checkList.any { d ->
                if (d.displayId == Display.DEFAULT_DISPLAY) return@any false
                if (d.state == Display.STATE_OFF) return@any false
                val name = d.name.orEmpty().lowercase(Locale.ROOT)
                if (name.contains("wakana")) return@any false
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Detects active scrcpy / ADB mirroring scripts and hidden private virtual displays
     * (which Android 12–15 hide from DisplayManager.getDisplays() and which post no ongoing
     * notification). Runs ONLY when Shizuku/Root shell access is available, using a fast
     * read-only query with a short timeout.
     */
    fun hasActiveScrcpyOrMirrorViaShell(ctx: Context, ownPkg: String): Boolean {
        if (!ShizukuManager.hasShellAccess(ctx)) return false
        return try {
            val res = ShellCommandRunner.runShell(
                """
                (ps -A -o ARGS 2>/dev/null || ps -o ARGS 2>/dev/null || ps 2>/dev/null) | grep -iE 'com\.genymobile\.scrcpy|scrcpy-server|qtscrcpy|sndcpy|app_process.*scrcpy' | grep -v grep | head -n 1
                dumpsys display 2>/dev/null | grep -iE 'DisplayDeviceInfo\{"[^"]*(scrcpy|vysor|mirror|cast|letsview|apower|deskreen)|mUniqueId="virtual:[^"]*(scrcpy|vysor|mirror|letsview|apower)|mDisplayName="[^"]*scrcpy' | grep -iv wakana | head -n 1
                dumpsys media_projection 2>/dev/null | grep -iE 'mProjection=|Active|Record|Virtual' | grep -iv 'null' | grep -iv "$ownPkg" | head -n 1
                """.trimIndent(),
                1200L,
            )
            if (!res.ok()) return false
            val lines = res.out.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
            if (lines.isEmpty()) return false
            lines.any { line ->
                val l = line.lowercase(Locale.ROOT)
                when {
                    l.contains("wakana") || l.contains(ownPkg.lowercase(Locale.ROOT)) -> false
                    l.contains("scrcpy") || l.contains("sndcpy") || l.contains("vysor") -> true
                    l.contains("displaydeviceinfo") || l.contains("muniqueid=\"virtual:") || l.contains("mdisplayname=") ->
                        MIRROR_DISPLAY_KEYWORDS.any { l.contains(it) }
                    l.contains("mprojection=") -> !l.contains("mprojection=null")
                    else -> false
                }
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
