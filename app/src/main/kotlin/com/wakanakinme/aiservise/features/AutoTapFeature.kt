package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.app.OverlaySettingsActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.Locale

/**
 * Floating Auto Tap (1..20 sequential targets, ms interval, 2s human-touch auto pause)
 * placed in PAGE_SCREEN (Brightness tab of the FPS ball menu).
 */
class AutoTapFeature : Feature() {
    override fun id(): String = "auto_tap"
    override fun title(): String = "Auto Tap Otomatis (1–20 Titik)"
    override fun description(): String =
        "Ketuk otomatis berurutan hingga 20 titik (1 → 20 → 1 terus menerus) dengan jeda ms yang bisa diatur, dan otomatis berhenti 2 detik saat layar tersentuh tangan manusia agar mudah dihentikan."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 24

    override fun status(c: Context): Status {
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
                "Aktifkan Aksesibilitas Wakana untuk menjalankan Auto Tap",
                "Aktifkan",
                Perms.accessibilitySettings(),
            )
        }
        val p = Prefs.get(c)
        val count = p.autoTapTargets().size.coerceAtLeast(1)
        val secStr = String.format(Locale.US, "%.1f", p.autoTapHumanPauseMs() / 1000f)
        return if (p.autoTapEnabled()) {
            Status.ok("Aktif · $count titik · ${p.autoTapIntervalMs()} ms · Jeda sentuh ${secStr}d")
        } else {
            Status.ok("Mati (0% beban) · $count titik · ${p.autoTapIntervalMs()} ms")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 8f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Auto Tap (1–20)", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val msBtn = Kit.button(c, "${p.autoTapIntervalMs()}ms", false) {
            host.launch(Intent(c, OverlaySettingsActivity::class.java))
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 9f), Ui.dp(c, 4f), Ui.dp(c, 9f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            msBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        lateinit var sw: PillSwitch
        sw = PillSwitch(c, p.autoTapEnabled()) { checked ->
            if (checked && !Perms.canDrawOverlays(c)) {
                sw.setChecked(false)
                host.toast("Izinkan tampil di atas aplikasi lain dulu")
                host.launch(Perms.overlaySettings(c))
                return@PillSwitch
            }
            p.setAutoTapEnabled(checked)
            OverlayService.syncOrStop(c)
            if (checked) {
                host.close()
                if (!Perms.accessibilityEnabled(c)) {
                    host.toast("Bilah Auto Tap muncul · aktifkan Aksesibilitas sebelum Play")
                } else {
                    host.toast("Auto Tap aktif · atur titik 1–20 lalu tekan ▶")
                }
            } else {
                host.toast("Auto Tap dimatikan")
            }
        }
        row.addView(sw)
        return row
    }
}
