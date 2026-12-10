package com.wakanakinme.aiservise.features

import android.content.Context
import android.provider.Settings
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** Auto-rotate toggle tile. */
class RotationFeature : Feature() {
    override fun id(): String = "rotation"
    override fun title(): String = "Rotasi otomatis"
    override fun description(): String =
        "Mengaktifkan atau mematikan rotasi otomatis layar. Perlu izin mengubah setelan sistem."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 30

    override fun status(c: Context): Status {
        if (!Perms.canWriteSettings(c)) {
            return Status.needIntent(c, "Perlu izin ubah setelan sistem", "Izinkan", Perms.writeSettings(c))
        }
        return Status.ok("Siap · rotasi otomatis " + if (isOn(c)) "aktif" else "mati")
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> {
        val c = host.context()
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.ROTATE, "Rotasi", 1, true) {
            if (!Perms.canWriteSettings(c)) {
                host.toast("Rotasi butuh izin ubah setelan sistem")
                host.launch(Perms.writeSettings(c))
                return@Tile
            }
            val target = !isOn(c)
            try {
                Settings.System.putInt(
                    c.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    if (target) 1 else 0
                )
            } catch (_: Throwable) {
                host.toast("Gagal mengubah rotasi")
            }
            val now = isOn(c)
            tile.setActive(now)
            if (now != target) host.toast("Sistem menolak perubahan rotasi")
        }
        tile.setActive(isOn(c))
        return listOf(tile)
    }

    companion object {
        internal fun isOn(c: Context): Boolean =
            Settings.System.getInt(c.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    }
}
