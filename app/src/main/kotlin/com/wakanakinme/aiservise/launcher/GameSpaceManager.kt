package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.OverlayService

/**
 * Coordinates the dedicated horizontal Game Space Slot console:
 * - Stores only games explicitly added by the user.
 * - Automatically displays the floating overlay (and optional HUD / Wi-Fi Low-Latency)
 *   whenever Game Space or any slotted game is opened.
 */
object GameSpaceManager {

    fun openGameSpace(ctx: Context) {
        try {
            val intent = Intent(ctx, GameSpaceActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            ctx.startActivity(intent)
        } catch (_: Throwable) {
            Toast.makeText(ctx, "Gagal membuka Game Space", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Ensures the floating FPS / AssistiveTouch overlay and/or Hardware HUD Monitor are enabled
     * and visible immediately whenever Game Space or a slotted game opens (inside or outside Game Space).
     * Returns true if overlay permission is granted, false otherwise.
     */
    fun ensureGameOverlayVisible(
        ctx: Context,
        forceBubble: Boolean = Prefs.get(ctx).gameSpaceAutoOverlay(),
        forceHud: Boolean = Prefs.get(ctx).gameSpaceAutoHud1(),
    ): Boolean {
        val prefs = Prefs.get(ctx)
        if (!Perms.canDrawOverlays(ctx)) return false
        var changed = false
        if (forceBubble && !prefs.overlayEnabled()) {
            prefs.setOverlayEnabled(true)
            changed = true
        }
        if (forceHud && !prefs.hud1Enabled()) {
            prefs.setHud1Enabled(true)
            changed = true
        }
        if (prefs.gameSpaceAutoLowLatency() && !prefs.wifiLowLatencyEnabled()) {
            prefs.setWifiLowLatencyEnabled(true)
            changed = true
        }
        OverlayService.syncOrStop(ctx)
        OverlayService.setHiddenFromUi(false)
        if (changed) {
            OverlayService.applyNow()
        }
        return true
    }

    /** Called when any app starts from launcher or enters foreground; activates HUD/overlay if it is slotted. */
    fun onAppOpened(ctx: Context, pkg: String) {
        if (pkg.isBlank()) return
        val prefs = Prefs.get(ctx)
        if (pkg !in prefs.gameSpaceSlotPackages()) return
        if (!prefs.gameSpaceAutoOverlay() && !prefs.gameSpaceAutoHud1()) return
        prefs.setGameSpaceLastPlayedPkg(pkg)
        ensureGameOverlayVisible(
            ctx = ctx,
            forceBubble = prefs.gameSpaceAutoOverlay(),
            forceHud = prefs.gameSpaceAutoHud1(),
        )
    }

    fun isSlottedGame(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return pkg in Prefs.get(ctx).gameSpaceSlotPackages()
    }

    fun addGameToSlot(ctx: Context, pkg: String) {
        if (pkg.isBlank()) return
        val prefs = Prefs.get(ctx)
        val current = prefs.gameSpaceSlotPackages().toMutableList()
        if (pkg !in current) {
            current.add(pkg)
            prefs.setGameSpaceSlotPackages(current)
        }
    }

    fun removeGameFromSlot(ctx: Context, pkg: String) {
        val prefs = Prefs.get(ctx)
        val updated = prefs.gameSpaceSlotPackages().filterNot { it == pkg }
        prefs.setGameSpaceSlotPackages(updated)
    }

    fun launchSlotGame(ctx: Context, pkg: String): Boolean {
        val prefs = Prefs.get(ctx)
        if (prefs.gameSpaceAutoOverlay()) {
            val ok = ensureGameOverlayVisible(ctx)
            if (!ok) {
                Toast.makeText(
                    ctx,
                    "Izinkan 'Tampil di atas aplikasi lain' agar overlay tampil otomatis",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        if (prefs.gameSpaceClearRamOnLaunch()) {
            trimBackgroundApps(ctx, keepPkg = pkg)
        }
        val launchIntent = try {
            ctx.packageManager.getLaunchIntentForPackage(pkg)
        } catch (_: Throwable) {
            null
        } ?: run {
            Toast.makeText(ctx, "Aplikasi tidak ditemukan atau sudah dihapus", Toast.LENGTH_SHORT).show()
            return false
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            prefs.setGameSpaceLastPlayedPkg(pkg)
            ctx.startActivity(launchIntent)
            true
        } catch (_: Throwable) {
            Toast.makeText(ctx, "Gagal menjalankan game", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun trimBackgroundApps(ctx: Context, keepPkg: String = "") {
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val selfPkg = ctx.packageName
            val running = am.runningAppProcesses ?: return
            for (proc in running) {
                val pList = proc.pkgList ?: continue
                for (p in pList) {
                    if (p != selfPkg && p != keepPkg) {
                        try {
                            am.killBackgroundProcesses(p)
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }
}
