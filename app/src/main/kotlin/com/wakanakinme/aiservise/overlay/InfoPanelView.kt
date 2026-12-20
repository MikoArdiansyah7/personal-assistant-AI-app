package com.wakanakinme.aiservise.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.core.CpuMath
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.features.RefreshRateFeature
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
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
            background = Ui.glassBox(c, 0x26FFFFFF, 0x10FFFFFF, 16f, Ui.LINE, 1f)
            setPadding(Ui.dp(c, 9f), Ui.dp(c, 6f), Ui.dp(c, 9f), Ui.dp(c, 6f))
            addView(
                Ui.text(c, title, 10f, Ui.MIST, Ui.MEDIUM).apply {
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                },
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            )
        }
        val value: TextView = Ui.text(c, "–", 17.5f, Ui.WHITE, Ui.LIGHT).apply {
            setPadding(0, Ui.dp(c, 2f), 0, Ui.dp(c, 3f))
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        val meter: MeterView = MeterView(c)
        val sub: TextView = Ui.text(c, "", 10f, Ui.MIST, Ui.REGULAR).apply {
            setPadding(0, Ui.dp(c, 3f), 0, 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }

        init {
            view.addView(value, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            view.addView(meter, LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 3f)))
            view.addView(sub, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private val ctx = host.context()
    private val prefs = Prefs.get(ctx)
    private val h = Handler(Looper.getMainLooper())
    private val fpsHeroDot = View(ctx)
    private val fpsHeroValue: TextView
    private val fpsHeroSub: TextView
    private val fpsHeroHz: TextView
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

    private val fpsListener = FpsRepository.Listener { st ->
        h.post { applyFpsHero(st) }
    }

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
        setTextIfChanged(pingValue, NetMath.formatPing(r.pingMs))
        pingValue.setTextColor(if (r.pingMs >= 200) Ui.WARN else Ui.WHITE)
        val nextLabel = if (r.pingMs < 0 && r.note.isNotEmpty()) {
            "PING · ${r.note.uppercase(Locale.ROOT)}"
        } else {
            "PING"
        }
        setTextIfChanged(pingLabel, nextLabel)
        setTextIfChanged(downValue, NetMath.formatRate(r.rxBps, bits))
        setTextIfChanged(upValue, NetMath.formatRate(r.txBps, bits))
    }

    init {
        orientation = VERTICAL

        // Compact live FPS hero banner
        val fpsCard = Kit.hbox(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.glassBox(ctx, 0x30FFFFFF, 0x12FFFFFF, 16f, Ui.LINE_HI, 1f)
            setPadding(Ui.dp(ctx, 11f), Ui.dp(ctx, 8f), Ui.dp(ctx, 11f), Ui.dp(ctx, 8f))
        }
        fpsHeroDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF8E95A2.toInt())
        }
        fpsCard.addView(
            fpsHeroDot,
            LayoutParams(Ui.dp(ctx, 8f), Ui.dp(ctx, 8f)).apply { rightMargin = Ui.dp(ctx, 8f) }
        )
        val fpsCol = Kit.vbox(ctx)
        fpsHeroValue = Ui.text(ctx, "– FPS", 18.5f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
        }
        fpsHeroSub = Ui.text(ctx, "Memantau frame rate…", 9.5f, Ui.MIST, Ui.REGULAR).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        fpsCol.addView(fpsHeroValue)
        fpsCol.addView(fpsHeroSub)
        fpsCard.addView(fpsCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        fpsHeroHz = Ui.text(ctx, "– Hz", 10.5f, Ui.SILVER, Ui.MEDIUM).apply {
            background = Ui.box(ctx, 0x20FFFFFF, 10f, Ui.LINE, 0.8f)
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
            isSingleLine = true
        }
        fpsCard.addView(fpsHeroHz)
        addView(
            fpsCard,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = Ui.dp(ctx, 6f)
            }
        )

        addView(row(ram, cpu))
        val r2 = row(power, temp)
        (r2.layoutParams as LayoutParams).topMargin = Ui.dp(ctx, 6f)
        addView(r2)

        netRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            background = Ui.glassBox(ctx, 0x24FFFFFF, 0x0EFFFFFF, 14f, Ui.LINE, 1f)
        }
        pingValue = netCell("PING", pingLabel, divider = false)
        downValue = netCell("UNDUH \u2193", TextView(ctx), divider = true)
        upValue = netCell("UNGGAH \u2191", TextView(ctx), divider = true)
        addView(
            netRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = Ui.dp(ctx, 6f)
            }
        )
        netRow.visibility = if (prefs.netInfoEnabled()) VISIBLE else GONE

        cleanBtn = Kit.button(ctx, "Bersihkan RAM", true) { clean() }.apply {
            textSize = 12.5f
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 7f), Ui.dp(ctx, 8f), Ui.dp(ctx, 7f))
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        addView(
            cleanBtn,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = Ui.dp(ctx, 6f)
            }
        )
        applyFpsHero(FpsRepository.get())
        refreshFast()
    }

    private fun applyFpsHero(st: FpsState) {
        val ok = st.ok()
        (fpsHeroDot.background as? GradientDrawable)?.setColor(
            if (ok) 0xFF30D158.toInt() else 0xFF8E95A2.toInt()
        )
        setTextIfChanged(fpsHeroValue, if (ok) "${st.fps.roundToInt()} FPS" else "– FPS")
        val sub = when {
            ok && st.source.isNotEmpty() -> st.source
            ok -> "Frame rate real-time"
            st.detail.isNotEmpty() -> st.detail
            else -> "Standby (butuh Shizuku / Root)"
        }
        setTextIfChanged(fpsHeroSub, sub)
        val hz = RefreshRateFeature.currentHz(ctx).roundToInt()
        setTextIfChanged(fpsHeroHz, if (hz > 0) "$hz Hz" else "– Hz")
    }

    private fun netCell(label: String, labelView: TextView, divider: Boolean): TextView {
        val cell = Kit.vbox(ctx).apply {
            setPadding(Ui.dp(ctx, 7f), Ui.dp(ctx, 5f), Ui.dp(ctx, 7f), Ui.dp(ctx, 5f))
        }
        labelView.text = label
        labelView.textSize = 9f
        labelView.setTextColor(Ui.MIST)
        labelView.typeface = Ui.MEDIUM
        labelView.includeFontPadding = false
        labelView.isSingleLine = true
        labelView.ellipsize = TextUtils.TruncateAt.END
        cell.addView(labelView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val v = Ui.text(ctx, "\u2013", 12f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, Ui.dp(ctx, 2f), 0, 0)
        }
        cell.addView(v, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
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
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = Ui.dp(ctx, 6f) }
        )
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
    }

    private fun setTextIfChanged(tv: TextView, next: CharSequence) {
        if (!TextUtils.equals(tv.text, next)) {
            tv.text = next
        }
    }

    private fun updateVisibility() {
        if (isShown) startPolling() else stopPolling()
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        lastCpu = null
        FpsRepository.addListener(fpsListener)
        applyFpsHero(FpsRepository.get())
        h.post(pollTask)
        val wantNet = prefs.netInfoEnabled()
        val nextVis = if (wantNet) VISIBLE else GONE
        if (netRow.visibility != nextVis) {
            netRow.visibility = nextVis
        }
        if (wantNet) {
            if (net == null) {
                net = NetMonitor(ctx, prefs, netListener).also { it.start() }
            }
        }
    }

    private fun stopPolling() {
        polling = false
        lastCpu = null
        FpsRepository.removeListener(fpsListener)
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
            setTextIfChanged(ram.value, "$pct%")
            setTextIfChanged(ram.sub, "${gb(used)} / ${gb(total)} GB")
            ram.meter.set(pct / 100f, if (pct >= 90) Ui.WARN else Ui.WHITE)
        } catch (_: Throwable) {
            setTextIfChanged(ram.value, "–")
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
                setTextIfChanged(temp.value, String.format(Locale.US, "%.1f °C", tc))
                setTextIfChanged(temp.sub, if (pct >= 0) "baterai $pct%" else "baterai")
                temp.meter.set((tc - 20f) / 30f, if (tc >= prefs.tempLimit()) Ui.WARN else Ui.WHITE)
            }
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val raw = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (raw == Long.MIN_VALUE || mv <= 0) {
                setTextIfChanged(power.value, "–")
                setTextIfChanged(power.sub, "tidak tersedia")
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
            setTextIfChanged(power.value, sign + String.format(Locale.US, "%.1f W", abs(r.watts)))
            val state = when (status) {
                PowerMath.STATUS_CHARGING -> "mengisi"
                PowerMath.STATUS_FULL -> "penuh"
                else -> "dipakai"
            }
            setTextIfChanged(
                power.sub,
                "$state · ${(r.amps * 1000).roundToInt()} mA · ${
                    String.format(Locale.US, "%.2f", mv / 1000f)
                } V"
            )
            power.meter.set((abs(r.watts) / 20.0).toFloat(), Ui.WHITE)
        } catch (_: Throwable) {
            setTextIfChanged(power.value, "–")
        }
    }

    private fun requestCpu() {
        if (cpuBusy) return
        if (!ShizukuManager.hasShellAccess(ctx)) {
            setTextIfChanged(cpu.value, "–")
            setTextIfChanged(cpu.sub, "Butuh Shizuku / Root")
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
                    setTextIfChanged(cpu.value, "–")
                    setTextIfChanged(cpu.sub, "tidak terbaca")
                    return@post
                }
                val u = CpuMath.usage(lastCpu, cur)
                lastCpu = cur
                if (u < 0) {
                    setTextIfChanged(cpu.value, "…")
                    setTextIfChanged(cpu.sub, "mengukur")
                    return@post
                }
                setTextIfChanged(cpu.value, "$u%")
                setTextIfChanged(cpu.sub, "semua inti")
                cpu.meter.set(u / 100f, if (u >= 90) Ui.WARN else Ui.WHITE)
            }
        }, "wk-cpu").start()
    }

    private fun clean() {
        if (cleaning) return
        cleaning = true
        val startMs = android.os.SystemClock.uptimeMillis()
        cleanBtn.text = "Menyapu RAM…"
        cleanBtn.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .alpha(0.76f)
            .setDuration(160L)
            .start()
        Thread({
            val r = RamCleaner.clean(ctx)
            val elapsed = android.os.SystemClock.uptimeMillis() - startMs
            if (elapsed < 460L) {
                try {
                    Thread.sleep(460L - elapsed)
                } catch (_: InterruptedException) {
                }
            }
            h.post {
                cleaning = false
                cleanBtn.text = "Bersihkan RAM"
                cleanBtn.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(220L)
                    .start()
                val mb = r.freedBytes / 1048576
                if (r.limited) {
                    host.toast(
                        "Android 14 ke atas membatasi penutupan aplikasi latar. Aktifkan Shizuku atau Root agar tombol ini bekerja."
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
