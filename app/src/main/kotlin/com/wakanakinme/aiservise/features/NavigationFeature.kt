package com.wakanakinme.aiservise.features

import android.content.Context
import android.os.Build
import android.view.View
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** AssistiveTouch-style actions through the accessibility service. */
class NavigationFeature : Feature() {
    override fun id(): String = "navigation"
    override fun title(): String = "Navigasi dan sistem"
    override fun description(): String =
        "Kembali, beranda, aplikasi terbaru, notifikasi, panel cepat, kunci layar, tangkapan layar, dan menu daya lewat layanan aksesibilitas."

    override fun menuPage(): Int = PAGE_ACTIONS
    override fun menuOrder(): Int = 10

    override fun status(c: Context): Status = if (Perms.accessibilityEnabled(c)) {
        Status.ok("Layanan aksesibilitas aktif")
    } else {
        Status.needIntent(c, "Layanan aksesibilitas belum aktif", "Aktifkan", Perms.accessibilitySettings())
    }

    override fun menuRows(host: MenuHost): View? {
        val c = host.context()
        if (Perms.accessibilityEnabled(c)) return null
        return MenuKit.strip(c, "Aksesibilitas belum aktif", "Aktifkan") {
            host.launch(Perms.accessibilitySettings())
        }
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> = listOf(
        tile(host, Icons.SHOT, "Tangkapan", WakanaAccessibilityService.SCREENSHOT, 520L, 11),
        tile(host, Icons.POWER, "Daya", WakanaAccessibilityService.POWER_DIALOG, 220L, 12),
        tile(host, Icons.BELL, "Notifikasi", WakanaAccessibilityService.NOTIFICATIONS, 220L, 21),
        tile(host, Icons.QS, "Panel cepat", WakanaAccessibilityService.QUICK_SETTINGS, 220L, 22),
        tile(host, Icons.LOCK, "Kunci", WakanaAccessibilityService.LOCK_SCREEN, 220L, 23),
        tile(host, Icons.BACK, "Kembali", WakanaAccessibilityService.BACK, 160L, 31),
        tile(host, Icons.HOME, "Beranda", WakanaAccessibilityService.HOME, 160L, 32),
        tile(host, Icons.RECENTS, "Terbaru", WakanaAccessibilityService.RECENTS, 160L, 33)
    )

    companion object {
        private fun tile(
            host: MenuHost,
            icon: Int,
            label: String,
            action: Int,
            delay: Long,
            order: Int
        ): MenuKit.Tile = MenuKit.Tile(icon, label, order) {
            if ((action == WakanaAccessibilityService.SCREENSHOT || action == WakanaAccessibilityService.LOCK_SCREEN) &&
                Build.VERSION.SDK_INT < 28
            ) {
                host.toast("Fitur ini butuh Android 9 ke atas")
                return@Tile
            }
            if (action == WakanaAccessibilityService.SCREENSHOT && !Prefs.get(host.context()).showOverlayOnShot()) {
                OverlayService.hideOverlaysBriefly(1600)
            }
            host.closeThen({
                val ctx = host.context()
                if (action == WakanaAccessibilityService.RECENTS && Prefs.get(ctx).iosRecentsEnabled()) {
                    com.wakanakinme.aiservise.launcher.IosRecentsActivity.launch(ctx)
                } else if (!WakanaAccessibilityService.perform(action)) {
                    host.toast("Layanan aksesibilitas belum aktif")
                }
            }, delay)
        }
    }
}
