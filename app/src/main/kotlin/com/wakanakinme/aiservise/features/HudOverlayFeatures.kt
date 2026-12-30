package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.app.OverlaySettingsActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Overlay 1 (Monitor Hardware: CPU, GPU, Baterai, RAM/Swap, Core, FPS, PWR)
 * Placed inside PAGE_SCREEN (tab Kecerahan / Layar) right under Kecerahan.
 */
class HardwareHudFeature : Feature() {
    override fun id(): String = "hud_hw"
    override fun title(): String = "Overlay 1: Monitor Hardware"
    override fun description(): String =
        "Overlay mengambang CPU, GPU, baterai & suhu. Ketuk overlay untuk ganti antara tampilan ringkas dan detail (RAM & Swap, suhu CPU & GPU, frekuensi cluster, beban core, FPS desimal, daya W). Mendukung Sensor Virtual otomatis bertanda ~ saat sensor asli tidak terbaca."

    override fun menuPage(): Int = PAGE_TOOLS
    override fun menuOrder(): Int = 10

    override fun status(c: Context): Status {
        if (!Perms.canDrawOverlays(c)) {
            return Status.needIntent(
                c,
                "Izin tampil di atas aplikasi lain diperlukan",
                "Izinkan",
                Perms.overlaySettings(c),
            )
        }
        val p = Prefs.get(c)
        return if (p.hud1Enabled()) {
            val mode = if (p.hud1DetailMode()) "Detail" else "Normal"
            Status.ok("Aktif ($mode) · Ukuran ${p.hud1Scale()}% · Opasitas ${p.hud1Opacity()}%")
        } else {
            Status.ok("Mati · 0% beban CPU & baterai")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 2f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Monitor Hardware", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        lateinit var modeBtn: TextView
        modeBtn = Kit.button(c, if (p.hud1DetailMode()) "Detail" else "Ring", false) {
            val next = !p.hud1DetailMode()
            p.setHud1DetailMode(next)
            modeBtn.text = if (next) "Detail" else "Ring"
            OverlayService.applyNow()
            host.toast(if (next) "Mode Detail aktif" else "Mode Normal aktif")
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 4f), Ui.dp(c, 10f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            modeBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        lateinit var sw: PillSwitch
        sw = PillSwitch(c, p.hud1Enabled()) { checked ->
            if (checked && !Perms.canDrawOverlays(c)) {
                sw.setChecked(false)
                host.toast("Izinkan tampil di atas aplikasi lain dulu")
                host.launch(Perms.overlaySettings(c))
                return@PillSwitch
            }
            p.setHud1Enabled(checked)
            OverlayService.syncOrStop(c)
            host.toast(if (checked) "Overlay Monitor Hardware aktif" else "Overlay Monitor Hardware dimatikan")
        }
        row.addView(sw)
        return row
    }
}

/**
 * Overlay 2 (completely independent): FPS desimal, ms, PING, UP/DOWN & Grafik FPS.
 * Placed inside PAGE_SCREEN (tab Kecerahan / Layar) right under Monitor Hardware.
 */
class NetFpsGraphFeature : Feature() {
    override fun id(): String = "hud_net_fps"
    override fun title(): String = "Overlay 2: Grafik FPS & Jaringan"
    override fun description(): String =
        "Overlay terpisah berisi FPS desimal, frame time ms, PING, kecepatan UP/DOWN, dan grafik FPS real-time. Bebas digeser, diatur ukuran & transparansinya."

    override fun menuPage(): Int = PAGE_TOOLS
    override fun menuOrder(): Int = 11

    override fun status(c: Context): Status {
        if (!Perms.canDrawOverlays(c)) {
            return Status.needIntent(
                c,
                "Izin tampil di atas aplikasi lain diperlukan",
                "Izinkan",
                Perms.overlaySettings(c),
            )
        }
        val p = Prefs.get(c)
        return if (p.hud2Enabled()) {
            Status.ok("Aktif · Ukuran ${p.hud2Scale()}% · Opasitas ${p.hud2Opacity()}%")
        } else {
            Status.ok("Mati · 0% beban CPU, jaringan & baterai")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 2f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Grafik FPS & Net", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val setBtn = Kit.button(c, "Atur", false) {
            host.launch(Intent(c, OverlaySettingsActivity::class.java))
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 4f), Ui.dp(c, 10f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            setBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        lateinit var sw: PillSwitch
        sw = PillSwitch(c, p.hud2Enabled()) { checked ->
            if (checked && !Perms.canDrawOverlays(c)) {
                sw.setChecked(false)
                host.toast("Izinkan tampil di atas aplikasi lain dulu")
                host.launch(Perms.overlaySettings(c))
                return@PillSwitch
            }
            p.setHud2Enabled(checked)
            OverlayService.syncOrStop(c)
            host.toast(if (checked) "Overlay Grafik FPS & Net aktif" else "Overlay Grafik FPS & Net dimatikan")
        }
        row.addView(sw)
        return row
    }
}

/**
 * Overlay 3 (completely independent): Monitor Proses Aplikasi (RAM in MB, CPU %, filter Semua / Bloat+Sys / App Sendiri).
 * Placed inside PAGE_TOOLS (tab Alat di menu bola melayang) right under Grafik FPS & Jaringan.
 */
class ProcessHudFeature : Feature() {
    override fun id(): String = "hud_process"
    override fun title(): String = "Overlay 3: Monitor Proses Aplikasi"
    override fun description(): String =
        "Overlay terpisah menampilkan proses aplikasi berjalan dengan RAM dalam angka MB (bukan persen) dan penggunaan CPU (%) via Shizuku/Root. Bisa filter Semua, Bloatware/Sistem (XOS/SYS), atau Aplikasi Sendiri. Berhenti total saat dimatikan."

    override fun menuPage(): Int = PAGE_TOOLS
    override fun menuOrder(): Int = 12

    override fun status(c: Context): Status {
        if (!Perms.canDrawOverlays(c)) {
            return Status.needIntent(
                c,
                "Izin tampil di atas aplikasi lain diperlukan",
                "Izinkan",
                Perms.overlaySettings(c),
            )
        }
        val p = Prefs.get(c)
        return if (p.hud3Enabled()) {
            val filterLabel = when (p.hud3Filter()) {
                1 -> "Bloat/Sys"
                2 -> "App Sendiri"
                else -> "Semua"
            }
            Status.ok("Aktif ($filterLabel) · Ukuran ${p.hud3Scale()}% · Opasitas ${p.hud3Opacity()}%")
        } else {
            Status.ok("Mati · berhenti total (0% RAM, CPU, GPU & baterai)")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 2f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Monitor Proses", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        fun shortFilter(mode: Int): String = when (mode) {
            1 -> "Bloat"
            2 -> "App"
            else -> "Semua"
        }

        lateinit var filterBtn: TextView
        filterBtn = Kit.button(c, shortFilter(p.hud3Filter()), false) {
            val next = (p.hud3Filter() + 1) % 3
            p.setHud3Filter(next)
            filterBtn.text = shortFilter(next)
            OverlayService.applyNow()
            val toastLabel = when (next) {
                1 -> "Filter: Bloatware & Sistem"
                2 -> "Filter: App Sendiri"
                else -> "Filter: Semua Aplikasi"
            }
            host.toast(toastLabel)
        }.apply {
            textSize = 10.5f
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 4f), Ui.dp(c, 10f), Ui.dp(c, 4f))
            isSingleLine = true
        }
        row.addView(
            filterBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(c, 8f)
            },
        )

        lateinit var sw: PillSwitch
        sw = PillSwitch(c, p.hud3Enabled()) { checked ->
            if (checked && !Perms.canDrawOverlays(c)) {
                sw.setChecked(false)
                host.toast("Izinkan tampil di atas aplikasi lain dulu")
                host.launch(Perms.overlaySettings(c))
                return@PillSwitch
            }
            p.setHud3Enabled(checked)
            OverlayService.syncOrStop(c)
            host.toast(if (checked) "Overlay Monitor Proses aktif" else "Overlay Monitor Proses dimatikan")
        }
        row.addView(sw)
        return row
    }
}

