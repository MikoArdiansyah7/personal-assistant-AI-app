package com.wakanakinme.aiservise.features

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.Segmented
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.TreeSet
import kotlin.math.abs
import kotlin.math.roundToInt

/** Shows the real screen refresh rate and asks the system for Auto/60/90/120 Hz if supported. */
class RefreshRateFeature : Feature() {
    override fun id(): String = "refresh_rate"
    override fun title(): String = "Refresh rate layar"
    override fun description(): String =
        "Menampilkan refresh rate layar dan meminta Auto, 60, 90, atau 120 Hz bila perangkat mendukung. Ini permintaan ke sistem, bukan paksaan, dan terpisah dari FPS game."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 40

    override fun status(c: Context): Status {
        val r = rates(c)
        val now = "layar ${currentHz(c).roundToInt()} Hz"
        if (r.size < 2) return Status.ok("Perangkat hanya mendukung satu refresh rate · $now")
        if (!Perms.canWriteSettings(c)) {
            return Status.needIntent(
                c,
                "Perlu izin ubah setelan sistem untuk memilih Hz · $now",
                "Izinkan",
                Perms.writeSettings(c)
            )
        }
        return Status.ok("Siap · $now")
    }

    override fun menuRows(host: MenuHost): View {
        val c = host.context()
        val rates = rates(c)
        val p = Prefs.get(c)
        val box = Kit.vbox(c)
        val head = MenuKit.label(c, "Refresh rate", "Layar ${currentHz(c).roundToInt()} Hz")
        head.view.setPadding(0, 0, 0, Ui.dp(c, 6f))
        box.addView(head.view)
        if (rates.size < 2) {
            box.addView(Kit.caption(c, "Perangkat ini hanya mendukung satu refresh rate."))
            return box
        }
        if (!Perms.canWriteSettings(c)) {
            box.addView(MenuKit.notice(c, "Memilih Hz butuh izin ubah setelan sistem.", "Izinkan") {
                host.launch(Perms.writeSettings(c))
            })
            return box
        }
        val maxRate = rates.last()
        var sel = 0
        val labels = Array(rates.size + 1) { idx ->
            if (idx == 0) "Auto"
            else {
                val v = rates[idx - 1]
                if (v == p.hzChoice()) sel = idx
                v.toString()
            }
        }
        val main = Handler(Looper.getMainLooper())
        val seg = Segmented(c, labels, sel) { index ->
            val hz = if (index == 0) 0 else rates[index - 1]
            p.setHzChoice(hz)
            if (!apply(c, hz, maxRate)) {
                host.toast("Gagal menulis pengaturan refresh rate")
                return@Segmented
            }
            main.postDelayed({
                val cur = currentHz(c)
                head.right.text = "Layar ${cur.roundToInt()} Hz"
                if (hz != 0 && abs(cur - hz) > 1.5f) {
                    host.toast("Layar tetap ${cur.roundToInt()} Hz. Sistem atau aplikasi yang aktif menimpa permintaan.")
                }
            }, 1500)
        }
        box.addView(seg)
        return box
    }

    companion object {
        @Suppress("DEPRECATION")
        @JvmStatic
        fun rates(c: Context): IntArray = try {
            val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val modes = wm.defaultDisplay.supportedModes
            val set = TreeSet<Int>()
            for (m in modes) set.add(m.refreshRate.roundToInt())
            set.toIntArray()
        } catch (_: Throwable) {
            IntArray(0)
        }

        @Suppress("DEPRECATION")
        @JvmStatic
        fun currentHz(c: Context): Float = try {
            val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.defaultDisplay.refreshRate
        } catch (_: Throwable) {
            0f
        }

        internal fun apply(c: Context, hz: Int, maxRate: Int): Boolean {
            if (Perms.canWriteSettings(c)) {
                return try {
                    if (hz == 0) {
                        Settings.System.putFloat(c.contentResolver, "min_refresh_rate", 0f)
                        Settings.System.putFloat(c.contentResolver, "peak_refresh_rate", maxRate.toFloat())
                    } else {
                        Settings.System.putFloat(c.contentResolver, "min_refresh_rate", hz.toFloat())
                        Settings.System.putFloat(c.contentResolver, "peak_refresh_rate", hz.toFloat())
                    }
                    true
                } catch (t: Throwable) {
                    Dbg.d("hz", "gagal menulis: $t")
                    false
                }
            }
            if (com.wakanakinme.aiservise.shizuku.ShizukuManager.hasShellAccess(c)) {
                val minVal = if (hz == 0) "0" else hz.toString()
                val peakVal = if (hz == 0) maxRate.toString() else hz.toString()
                Thread({
                    com.wakanakinme.aiservise.shizuku.ShellCommandRunner.runShell(
                        "settings put system min_refresh_rate $minVal && settings put system peak_refresh_rate $peakVal",
                        2000
                    )
                }, "wk-hz-shell").start()
                return true
            }
            return false
        }
    }
}
