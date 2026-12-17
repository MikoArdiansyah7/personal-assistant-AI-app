package com.wakanakinme.aiservise.features

import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.ai.GameScreenTranslator
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Floating Game Screen Translator (JP / EN / CN / KR -> Bahasa Indonesia)
 * accessible from the floating menu (Layar tab), MainActivity Features tab, and Wakana AI.
 */
class GameTranslateFeature : Feature() {
    override fun id(): String = "game_translate"
    override fun title(): String = "Terjemah Layar Game (JP / EN)"
    override fun description(): String =
        "Terjemahkan dialog game Jepang, Inggris, Mandarin, atau Korea ke Bahasa Indonesia lewat Liquid Glass Pink-Biru (mode Manual 1 ketukan atau Auto hemat kuota tiap ~2,7 detik)."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 26

    override fun status(c: Context): Status {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return Status.ok("Membutuhkan Android 11+")
        }
        if (!Perms.canDrawOverlays(c)) {
            return Status.needIntent(
                c,
                "Izin tampil di atas aplikasi lain diperlukan",
                "Izinkan",
                Perms.overlaySettings(c),
            )
        }
        if (!Perms.accessibilityEnabled(c)) {
            return Status.needIntent(
                c,
                "Aktifkan Aksesibilitas untuk membaca layar game",
                "Aktifkan",
                Perms.accessibilitySettings(),
            )
        }
        val on = Prefs.get(c).gameTranslateOverlayEnabled()
        return if (on) {
            Status.ok("Gelembung 文A aktif · siap 1 ketukan saat main")
        } else {
            Status.ok("Siap dipakai · matikan untuk 0% beban baterai")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val isOn = Prefs.get(c).gameTranslateOverlayEnabled()
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 8f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Terjemah Game", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val nowBtn = Kit.button(c, "Terjemah", false) {
            if (!Perms.accessibilityEnabled(c)) {
                host.toast("Aktifkan Aksesibilitas Wakana dulu")
                host.launch(Perms.accessibilitySettings())
            } else {
                host.closeThen({ GameScreenTranslator.translateScreenNow(c) }, 260L)
            }
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 4f), Ui.dp(c, 10f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            nowBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        row.addView(
            PillSwitch(c, isOn) { checked ->
                if (checked && !Perms.canDrawOverlays(c)) {
                    host.toast("Izinkan tampil di atas aplikasi lain dulu")
                    host.launch(Perms.overlaySettings(c))
                    return@PillSwitch
                }
                Prefs.get(c).setGameTranslateOverlayEnabled(checked)
                OverlayService.syncOrStop(c)
                host.toast(
                    if (checked) "Gelembung 文A aktif di layar" else "Gelembung 文A dimatikan",
                )
            },
        )
        return row
    }
}
