package com.wakanakinme.aiservise.pro

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.overlay.IconView
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * StandBy OLED dock strip on the Layar page so the Aksi accessibility grid stays strictly 3x3.
 */
class StandByFeature : FeatureAdapter() {
    override fun id(): String = "standby"
    override fun title(): String = "Mode StandBy OLED"
    override fun description(): String =
        "Jam meja layar penuh hitam pekat bergaya iPhone Pro Max dengan info daya baterai, suhu, dan mode merah malam."
    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 45

    override fun status(c: Context) = Status.ok("Siap dibuka")

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        return MenuKit.strip(c, "Mode StandBy OLED", "Buka") {
            host.close()
            ProFeaturesEngine.launchStandBy(c)
        }
    }
}

/**
 * Night Shift & Keep Awake quick toggles inside the floating Layar page.
 */
class NightShiftFeature : FeatureAdapter() {
    override fun id(): String = "night_shift"
    override fun title(): String = "Night Shift & Redup Ekstra"
    override fun description(): String =
        "Filter cahaya hangat pelindung mata dan redup ekstra tanpa root, serta opsi layar tetap menyala."
    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 40

    override fun status(c: Context): Status {
        val p = Prefs.get(c)
        return when {
            p.nightShiftEnabled() && p.extraDimLevel() > 0 -> Status.ok("Night Shift + Redup ${p.extraDimLevel()}%")
            p.nightShiftEnabled() -> Status.ok("Night Shift aktif (${p.nightShiftWarmth()}%)")
            p.extraDimLevel() > 0 -> Status.ok("Redup ekstra ${p.extraDimLevel()}%")
            else -> Status.ok("Mati")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val col = Kit.vbox(c)
        col.addView(
            toggleRow(c, Icons.MOON, "Night Shift", p.nightShiftEnabled()) { v ->
                p.setNightShiftEnabled(v)
                OverlayService.applyNow()
            },
        )
        col.addView(Kit.gap(c, 8f))
        col.addView(
            toggleRow(c, Icons.BRIGHT, "Tetap menyala", p.keepAwakeEnabled()) { v ->
                p.setKeepAwakeEnabled(v)
                OverlayService.applyNow()
            },
        )
        return col
    }
}

/**
 * Background focus sound quick toggle inside the floating Suara page.
 */
class AmbientSoundFeature : FeatureAdapter() {
    override fun id(): String = "ambient_sound"
    override fun title(): String = "Suara Latar Fokus"
    override fun description(): String =
        "Pemutar suara hujan, white noise, brown noise, dan ombak bawaan tanpa internet."
    override fun menuPage(): Int = PAGE_SOUND
    override fun menuOrder(): Int = 35

    override fun status(c: Context): Status {
        val cur = ProFeaturesEngine.ambientPlayingType
        return if (cur == 0) {
            Status.ok("Mati")
        } else {
            Status.ok("Memutar: ${ProFeaturesEngine.AMBIENT_LABELS.getOrElse(cur) { "Aktif" }}")
        }
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val p = Prefs.get(c)
        val wrap = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        wrap.addView(
            toggleRow(c, Icons.WAVE, "Suara Latar (Hujan)", ProFeaturesEngine.ambientPlayingType != 0) { on ->
                if (on) {
                    val saved = p.ambientSoundType().let { if (it == 0) 1 else it }
                    ProFeaturesEngine.setAmbientSound(c, saved)
                } else {
                    ProFeaturesEngine.stopAmbientSound()
                }
            },
        )
        return wrap
    }
}

private fun toggleRow(
    c: Context,
    iconId: Int,
    label: String,
    initial: Boolean,
    onChange: (Boolean) -> Unit,
): View {
    val row = Kit.hbox(c)
    val icon = IconView(c, iconId, Ui.SILVER)
    row.addView(icon, LinearLayout.LayoutParams(Ui.dp(c, 16f), Ui.dp(c, 16f)))
    val title = Ui.text(c, label, 11.5f, Ui.SILVER, Ui.MEDIUM).apply {
        setPadding(Ui.dp(c, 8f), 0, Ui.dp(c, 8f), 0)
    }
    row.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val sw = PillSwitch(c, initial, PillSwitch.Listener { onChange(it) })
    row.addView(sw)
    return row
}

abstract class FeatureAdapter : com.wakanakinme.aiservise.features.Feature()
