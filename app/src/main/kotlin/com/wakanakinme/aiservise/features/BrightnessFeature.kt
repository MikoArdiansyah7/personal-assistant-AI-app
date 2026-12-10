package com.wakanakinme.aiservise.features

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.PillSwitch
import com.wakanakinme.aiservise.ui.overlay.SliderView
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.roundToInt

/** System brightness through the "modify system settings" permission. */
class BrightnessFeature : Feature() {
    override fun id(): String = "brightness"
    override fun title(): String = "Kecerahan"
    override fun description(): String =
        "Slider kecerahan layar sistem dan saklar kecerahan otomatis. Perlu izin mengubah setelan sistem."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 20

    override fun status(c: Context): Status {
        if (!Perms.canWriteSettings(c)) {
            return Status.needIntent(c, "Perlu izin ubah setelan sistem", "Izinkan", Perms.writeSettings(c))
        }
        val pct = (current(c) * 100f / MAX).roundToInt()
        return Status.ok("Siap · $pct%" + if (auto(c)) " (otomatis)" else "")
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        if (!Perms.canWriteSettings(c)) {
            return MenuKit.notice(c, "Kecerahan butuh izin ubah setelan sistem.", "Izinkan") {
                host.launch(Perms.writeSettings(c))
            }
        }
        val box = Kit.vbox(c)
        var last = 0L
        lateinit var row: MenuKit.SliderRow
        row = MenuKit.slider(c, "Kecerahan", MAX, current(c), object : SliderView.Listener {
            override fun onChanged(value: Int, fromUser: Boolean) {
                row.value.text = "${(value * 100f / MAX).roundToInt()}%"
                val now = SystemClock.uptimeMillis()
                if (fromUser && now - last > 70) {
                    last = now
                    write(c, value)
                }
            }

            override fun onStop(value: Int) {
                write(c, value)
            }
        })
        row.value.text = "${(current(c) * 100f / MAX).roundToInt()}%"
        row.slider.isEnabled = !auto(c)
        box.addView(row.view)

        val autoRow = Kit.hbox(c).apply { setPadding(0, Ui.dp(c, 6f), 0, 0) }
        val lbl = Ui.text(c, "Kecerahan otomatis", 11.5f, Ui.SILVER, Ui.MEDIUM)
        autoRow.addView(lbl, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        autoRow.addView(PillSwitch(c, auto(c)) { checked ->
            try {
                Settings.System.putInt(
                    c.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    if (checked) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
            } catch (_: Throwable) {
                host.toast("Gagal mengubah mode kecerahan")
            }
            row.slider.isEnabled = !auto(c)
        })
        box.addView(autoRow)
        return box
    }

    companion object {
        private const val MAX = 255

        internal fun current(c: Context): Int =
            Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)

        internal fun auto(c: Context): Boolean =
            Settings.System.getInt(
                c.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

        private fun write(c: Context, value: Int) {
            try {
                Settings.System.putInt(
                    c.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    value.coerceIn(1, MAX)
                )
            } catch (_: Throwable) {
            }
        }
    }
}
