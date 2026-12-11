package com.wakanakinme.aiservise.core

import android.content.Context
import android.os.Build
import android.view.WindowManager
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.SafeVolume
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlin.math.roundToInt

/** Plain-text diagnostics report the user can copy and share. */
object Diag {
    @JvmStatic
    fun versionName(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?"
    } catch (_: Throwable) {
        "?"
    }

    @JvmStatic
    @Suppress("DEPRECATION")
    fun versionCode(c: Context): Int = try {
        val pi = c.packageManager.getPackageInfo(c.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
    } catch (_: Throwable) {
        0
    }

    private fun yn(b: Boolean): String = if (b) "ya" else "tidak"

    @JvmStatic
    @Suppress("DEPRECATION")
    fun report(c: Context): String = buildString {
        append("Wakana Kinme Ai Servise v").append(versionName(c))
            .append(" (").append(versionCode(c)).append(")\n")
        append("Perangkat: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(" · Android ").append(Build.VERSION.RELEASE)
            .append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n")
        try {
            val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val d = wm.defaultDisplay
            append("Layar: ").append(d.refreshRate.roundToInt()).append(" Hz sekarang, mode:")
            for (m in d.supportedModes) {
                append(' ').append(m.physicalWidth).append('x').append(m.physicalHeight)
                    .append('@').append(m.refreshRate.roundToInt())
            }
            append('\n')
        } catch (_: Throwable) {
            append("Layar: tidak terbaca\n")
        }
        append("Izin: overlay=").append(yn(Perms.canDrawOverlays(c)))
            .append(", aksesibilitas=").append(yn(Perms.accessibilityEnabled(c)))
            .append(", ubah setelan=").append(yn(Perms.canWriteSettings(c)))
            .append(", jangan ganggu=").append(yn(Perms.dndAccess(c)))
            .append(", abaikan baterai=").append(yn(Perms.ignoringBattery(c))).append('\n')
        val st = ShizukuManager.state(c)
        append("Shizuku/Root: ").append(ShizukuManager.describe(c, st))
            .append(" · root_su=").append(yn(ShizukuManager.isSuRootAvailable())).append('\n')
        val p = Prefs.get(c)
        append("Overlay: diaktifkan=").append(yn(p.overlayEnabled()))
            .append(", berjalan=").append(yn(OverlayService.running))
            .append(", ukuran=").append(p.bubbleSizeDp()).append("dp, tema=").append(p.bubbleTheme())
            .append(", interval=").append(p.intervalMs()).append("ms, autoFPS=").append(yn(p.autoFps())).append('\n')
        append("Headset kabel: ").append(yn(SafeVolume.headsetConnected(c)))
            .append(", volume penuh headset tanpa tanya=").append(yn(p.fullHeadsetVolume())).append('\n')
        val fg = ForegroundTracker.pkg()
        append("Aplikasi di depan: ").append(if (fg.isEmpty()) "(belum diketahui)" else fg).append('\n')
        val s = FpsRepository.get()
        append("FPS: ").append(s.headline())
        if (s.ok()) append(' ').append(s.fps.roundToInt()).append(" · ").append(s.source)
        if (s.detail.isNotEmpty()) append(" · ").append(s.detail)
        append("\n\nLog:\n").append(Dbg.dump())
    }
}
