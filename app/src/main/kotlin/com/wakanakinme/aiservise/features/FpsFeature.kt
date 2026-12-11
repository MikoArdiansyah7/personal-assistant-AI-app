package com.wakanakinme.aiservise.features

import android.content.Context
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** Measured FPS shown in the ball via Shizuku SurfaceFlinger dumps. */
class FpsFeature : Feature() {
    override fun id(): String = "fps"
    override fun title(): String = "FPS dan Auto FPS"
    override fun description(): String =
        "Angka FPS terukur di bola melayang, dari data frame SurfaceFlinger lewat Shizuku. Ini bukan refresh rate layar. Bila data tidak ada, bola menampilkan tanda strip."

    override fun status(c: Context): Status {
        val st = ShizukuManager.state(c)
        if (ShizukuManager.hasShellAccess(c)) {
            val via = if (st == ShizukuManager.READY) "Shizuku" else "Root (su)"
            return Status.ok(
                if (Prefs.get(c).autoFps()) "$via terhubung, mengukur otomatis"
                else "$via terhubung, Auto FPS dimatikan"
            )
        }
        if (st == ShizukuManager.NO_PERMISSION) {
            return Status.need("Izin Shizuku belum diberikan", "Minta izin") {
                ShizukuManager.requestPermission()
            }
        }
        return Status.need(ShizukuManager.describe(c, st), "Buka Shizuku") {
            ShizukuManager.openManager(c)
        }
    }

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 31

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> {
        val p = Prefs.get(host.context())
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.FPS, "Auto FPS", 2, true) {
            p.setAutoFps(!p.autoFps())
            tile.setActive(p.autoFps())
        }
        tile.setActive(p.autoFps())
        return listOf(tile)
    }
}
