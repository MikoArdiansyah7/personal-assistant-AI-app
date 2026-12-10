package com.wakanakinme.aiservise.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.core.CpuMath
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MeterView
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The Info page inside the floating menu: RAM, CPU, power, battery temperature, network speed/ping, and RAM cleaner.
 */
class InfoPanelView(private val host: MenuHost) : LinearLayout(host.context()) {
    private class Card(c: Context, title: String) {
        val view: LinearLayout = Kit.vbox(c).apply {
            background = Ui.box(c, Ui.PANEL_HI, 14f, Ui.LINE, 1f)
            setPadding(Ui.dp(c, 10f), Ui.dp(c, 8f), Ui.dp(c, 10f), Ui.dp(c, 8f))
            addView(Ui.text(c, title, 10.5f, Ui.MIST, Ui.MEDIUM))
        }
        val value: TextView = Ui.text(c, "–", 19f, Ui.WHITE, Ui.LIGHT).apply {
            setPadding(0, Ui.dp(c, 3f), 0, Ui.dp(c, 4f))
        }
        val meter: MeterView = MeterView(c)
        val sub: TextView = Ui.text(c, "", 10.5f, Ui.MIST, Ui.REGULAR).apply {
            setPadding(0, Ui.dp(c, 4f), 0, 0)
            isSingleLine = true
        }

        init {
            view.addView(value)
            view.addView(meter)
            view.addView(sub)
        }
    }

    private val ctx = host.context()
    private val prefs = Prefs.get(ctx)
    private val h = Handler(Looper.getMainLooper())
    private val ram = Card(ctx, "RAM")
    private val cpu = Card(ctx, "CPU")
    private val power = Card(ctx, "Daya")
    private val temp = Card(ctx, "Suhu baterai")
    private val cleanBtn: TextView
    private val netRow: LinearLayout
    private val pingLabel = TextView(ctx)
    private val pingValue: TextView
    private val downValue: TextView
    private val upValue: TextView
    private var net: NetMonitor? = null
    private var polling = false
    private var cpuBusy = false
    private var cleaning = false
    private var lastCpu: LongArray? = null

    private val pollTask = object : Runnable {
        override fun run() {
            if (!polling) return
            refreshFast()
            requestCpu()
            h.postDelayed(this, 1000)
        }
    }

    private val netListener = NetMonitor.Listener { r ->
        val bits = prefs.netUnit() == 1
        pingValue.text = NetMath.formatPing(r.pingMs)
        pingValue.setTextColor(if (r.pingMs >= 200) Ui.WARN else Ui.WHITE)
        pingLabel.text = if (r.pingMs < 0 && r.note.isNotEmpty()) {
            "PING · ${r.note.uppercase(Locale.ROOT)}"
        } else {
            "PING"
        }
        downValue.text = NetMath.formatRate(r.rxBps, bits)
        upValue.text = NetMath.formatRate(r.txBps, bits)
    }

    init {
        orientation = VERTICAL
        addView(row(ram, cpu))
        val r2 = row(power, temp)
        (r2.layoutParams as LayoutParams).topMargin = Ui.dp(ctx, 8f)
        addView(r2)

        netRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            background = Ui.box(ctx, Ui.PANEL_HI, 14f, Ui.LINE, 1f)
        }
        pingValue = netCell("PING", pingLabel, divider = false)
        downValue = netCell("UNDUH \u2193", TextView(ctx), divider = true)
        upValue = netCell("UNGGAH \u2191", TextView(ctx), divider = true)
        addView(
            netRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = Ui.dp(ctx, 8f)
            }
        )
        netRow.visibility = if (prefs.netInfoEnabled()) VISIBLE else GONE

        cleanBtn = Kit.button(ctx, "Bersihkan RAM", true) { clean() }.apply {
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 9f), Ui.dp(ctx, 8f), Ui.dp(ctx, 9f))
        }
        addView(
            cleanBtn,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = Ui.dp(ctx, 8f)
            }
        )
        refreshFast()
    }

    private fun netCell(label: String, labelView: TextView, divider: Boolean): TextView {
        val cell = Kit.vbox(ctx).apply {
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 6f), Ui.dp(ctx, 8f), Ui.dp(ctx, 6f))
        }
        labelView.text = label
        labelView.textSize = 9.5f
        labelView.setTextColor(Ui.MIST)
        labelView.typeface = Ui.MEDIUM
        labelView.isSingleLine = true
        cell.addView(labelView)
        val v = Ui.text(ctx, "\u2013", 13f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            setPadding(0, Ui.dp(ctx, 2f), 0, 0)
            if (Build.VERSION.SDK_INT >= 26) {
                setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1, TypedValue.COMPLEX_UNIT_SP)
            }
        }
        cell.addView(v)
        if (divider) {
            val line = View(ctx).apply { setBackgroundColor(Ui.LINE) }
            netRow.addView(line, LayoutParams(Ui.dp(ctx, 1f), LayoutParams.MATCH_PARENT))
        }
        netRow.addView(cell, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        return v
    }

    private fun row(a: Card, b: Card): LinearLayout = LinearLayout(ctx).apply {
        orientation = HORIZONTAL
        addView(a.view, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(
            b.view,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = Ui.dp(ctx, 8f) }
        )
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
    }

    private fun updateVisibility() {
        if (isShown) startPolling() else stopPolling()
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        lastCpu = null
        h.post(pollTask)
        if (prefs.netInfoEnabled()) {
            netRow.visibility = VISIBLE
            if (net == null) {
                net = NetMonitor(ctx, prefs, netListener).also { it.start() }
            }
        } else {
            netRow.visibility = GONE
        }
    }

    private fun stopPolling() {
        polling = false
        lastCpu = null
        h.removeCallbacks(pollTask)
        net?.stop()
        net = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateVisibility()
    }

    override fun onDetachedFromWindow() {
        stopPolling()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateVisibility()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateVisibility()
    }

    private fun refreshFast() {
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val total = mi.totalMem
            val used = total - mi.availMem
            val pct = if (total > 0) (used * 100.0 / total).roundToInt() else 0
            ram.value.text = "$pct%"
            ram.sub.text = "${gb(used)} / ${gb(total)} GB"
            ram.meter.set(pct / 100f, if (pct >= 90) Ui.WARN else Ui.WHITE)
        } catch (_: Throwable) {
            ram.value.text = "–"
        }
        try {
            val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
            val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val tenth = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val mv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val pct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else -1
            if (tenth != Int.MIN_VALUE) {
                val tc = tenth / 10f
                temp.value.text = String.format(Locale.US, "%.1f °C", tc)
                temp.sub.text = if (pct >= 0) "baterai $pct%" else "baterai"
                temp.meter.set((tc - 20f) / 30f, if (tc >= prefs.tempLimit()) Ui.WARN else Ui.WHITE)
            }
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val raw = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (raw == Long.MIN_VALUE || mv <= 0) {
                power.value.text = "–"
                power.sub.text = "tidak tersedia"
                power.meter.set(0f, Ui.WHITE)
                return
            }
            val r = PowerMath.compute(raw, mv, status, plugged, prefs.powerConvention())
            if (r.convention != prefs.powerConvention()) prefs.setPowerConvention(r.convention)
            val sign = when {
                r.watts > 0.05 -> "+"
                r.watts < -0.05 -> "−"
                else -> ""
            }
            power.value.text = sign + String.format(Locale.US, "%.1f W", abs(r.watts))
            val state = when (status) {
                PowerMath.STATUS_CHARGING -> "mengisi"
                PowerMath.STATUS_FULL -> "penuh"
                else -> "dipakai"
            }
            power.sub.text = "$state · ${(r.amps * 1000).roundToInt()} mA · ${
                String.format(Locale.US, "%.2f", mv / 1000f)
            } V"
            power.meter.set((abs(r.watts) / 20.0).toFloat(), Ui.WHITE)
        } catch (_: Throwable) {
            power.value.text = "–"
        }
    }

    private fun requestCpu() {
        if (cpuBusy) return
        if (ShizukuManager.state(ctx) != ShizukuManager.READY) {
            cpu.value.text = "–"
            cpu.sub.text = "Butuh Shizuku"
            cpu.meter.set(0f, Ui.WHITE)
            return
        }
        cpuBusy = true
        Thread({
            val r = ShellCommandRunner.runShell("head -n 1 /proc/stat", 2000)
            val cur = CpuMath.parseStat(r.out)
            h.post {
                cpuBusy = false
                if (!polling) return@post
                if (cur == null) {
                    cpu.value.text = "–"
                    cpu.sub.text = "tidak terbaca"
                    return@post
                }
                val u = CpuMath.usage(lastCpu, cur)
                lastCpu = cur
                if (u < 0) {
                    cpu.value.text = "…"
                    cpu.sub.text = "mengukur"
                    return@post
                }
                cpu.value.text = "$u%"
                cpu.sub.text = "semua inti"
                cpu.meter.set(u / 100f, if (u >= 90) Ui.WARN else Ui.WHITE)
            }
        }, "wk-cpu").start()
    }

    private fun clean() {
        if (cleaning) return
        cleaning = true
        cleanBtn.text = "Membersihkan…"
        Thread({
            val r = RamCleaner.clean(ctx)
            h.post {
                cleaning = false
                cleanBtn.text = "Bersihkan RAM"
                val mb = r.freedBytes / 1048576
                if (r.limited) {
                    host.toast(
                        "Android 14 ke atas tidak mengizinkan aplikasi menutup aplikasi lain. Aktifkan Shizuku agar tombol ini bekerja."
                    )
                } else {
                    host.toast(
                        if (mb >= 20) "RAM dibebaskan sekitar $mb MB"
                        else "Selesai. Tidak banyak proses latar yang bisa ditutup"
                    )
                }
                refreshFast()
            }
        }, "wk-clean").start()
    }

    companion object {
        private fun gb(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1073741824.0)
    }
}
