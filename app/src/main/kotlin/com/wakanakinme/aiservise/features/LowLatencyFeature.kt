package com.wakanakinme.aiservise.features

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.pro.WifiLowLatencyEngine
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Wi-Fi Low-Latency Lock (WIFI_MODE_FULL_LOW_LATENCY) + live Signal/Jitter telemetry
 * for cloud gaming, placed in PAGE_SCREEN (Brightness tab) right under Overlay 2.
 */
class LowLatencyFeature : Feature() {
    override fun id(): String = "wifi_low_latency"
    override fun title(): String = "Wi-Fi Low-Latency (Cloud Game)"
    override fun description(): String =
        "Mengunci chip Wi-Fi pada mode latensi rendah (WIFI_MODE_FULL_LOW_LATENCY) agar sinyal stabil tanpa mode hemat daya yang memicu lonjakan ping, lengkap dengan angka sinyal (dBm) dan Jitter (±ms)."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 23

    override fun status(c: Context): Status {
        val p = Prefs.get(c)
        val sig = WifiLowLatencyEngine.readSignalInfo(c)
        val sigStr = when {
            sig.rssiDbm != -127 -> "${sig.band} ${sig.rssiDbm}dBm (${sig.signalPct}%)"
            sig.band.isNotEmpty() -> sig.band
            else -> "Offline"
        }
        return if (p.wifiLowLatencyEnabled()) {
            val stateLbl = if (WifiLowLatencyEngine.isHeld) "Low-Latency terkunci" else "Menyiapkan kunci Wi-Fi"
            Status.ok("$stateLbl · $sigStr")
        } else {
            Status.ok("Mati (0% beban) · $sigStr")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val sig = WifiLowLatencyEngine.readSignalInfo(c)
        val row = Kit.hbox(c).apply {
            setPadding(0, Ui.dp(c, 8f), 0, Ui.dp(c, 2f))
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = Ui.text(c, "Wi-Fi Low-Latency", 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val sigBadgeText = when {
            sig.rssiDbm != -127 -> "${sig.rssiDbm}dBm"
            sig.band.isNotEmpty() -> sig.band
            else -> "–"
        }
        val sigBadge = Ui.text(c, sigBadgeText, 10.5f, Ui.MIST, Ui.MEDIUM).apply {
            setPadding(0, 0, Ui.dp(c, 8f), 0)
        }
        row.addView(sigBadge)

        row.addView(
            PillSwitch(c, p.wifiLowLatencyEnabled()) { checked ->
                p.setWifiLowLatencyEnabled(checked)
                WifiLowLatencyEngine.sync(c)
                OverlayService.syncOrStop(c)
                OverlayService.applyNow()
                host.toast(
                    if (checked) {
                        "Wi-Fi Low-Latency aktif (sinyal & jitter tampil)"
                    } else {
                        "Wi-Fi Low-Latency dimatikan"
                    },
                )
            },
        )
        return row
    }
}
