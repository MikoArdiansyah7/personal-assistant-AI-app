package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** Privacy firewall tile on the Layar page: only the foreground app and exceptions stay online. */
class FirewallFeature : Feature() {
    private var sync: Runnable? = null

    override fun id(): String = "firewall"
    override fun title(): String = "Firewall privasi"
    override fun description(): String =
        "Memutus internet semua aplikasi (termasuk Google) lewat VPN lokal tanpa root. Hanya aplikasi yang sedang kamu buka yang online, jadi aplikasi lain tidak bisa menampilkan status online. Butuh layanan aksesibilitas untuk tahu aplikasi di depan."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 32

    override fun status(c: Context): Status {
        if (FirewallVpnService.running) {
            return Status.ok("Aktif · hanya aplikasi yang sedang dibuka yang online")
        }
        if (!Perms.accessibilityEnabled(c)) {
            return Status.needIntent(c, "Butuh layanan aksesibilitas aktif", "Aktifkan", Perms.accessibilitySettings())
        }
        return Status.ok("Siap · nyalakan lewat tombol Firewall di menu bola (halaman Layar)")
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> {
        val c = host.context()
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.SHIELD, "Firewall", 3, true) {
            if (FirewallVpnService.running) {
                FirewallVpnService.stop(c)
                host.toast("Firewall dimatikan")
                return@Tile
            }
            if (!Perms.accessibilityEnabled(c)) {
                host.toast("Firewall butuh layanan aksesibilitas Wakana Kinme aktif")
                host.launch(Perms.accessibilitySettings())
                return@Tile
            }
            val prep = VpnService.prepare(c)
            if (prep != null) {
                host.toast("Izinkan koneksi VPN untuk Wakana Kinme (cukup sekali)")
                val i = Intent(c, VpnPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                host.launch(i)
                return@Tile
            }
            FirewallVpnService.start(c)
            host.toast("Firewall aktif: hanya aplikasi yang dibuka yang online")
        }
        tile.setActive(FirewallVpnService.running)
        val listener = Runnable { tile.setActive(FirewallVpnService.running) }
        sync = listener
        FirewallVpnService.addListener(listener)
        return listOf(tile)
    }

    override fun onMenuClosed() {
        sync?.let { FirewallVpnService.removeListener(it) }
        sync = null
    }
}
