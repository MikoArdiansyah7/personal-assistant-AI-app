package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The floating ball: a circle with the FPS number centred and a battery ring rim.
 */
class FpsBubbleView(context: Context) : View(context) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val rgb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepM = Matrix()
    private val starPath = Path()
    private var sweep: SweepGradient? = null
    private var sweepCx = -1f
    private var sweepCy = -1f
    private var recording = false

    private val rgbTick = object : Runnable {
        override fun run() {
            if (!recording || visibility != VISIBLE) return
            invalidate()
            postDelayed(this, 60L)
        }
    }

    private val bounds = Rect()
    private val oval = RectF()
    private var label = ""
    private var measured = false
    private var showNumber = true
    private var hideWhenUnavailable = false
    private var lightBg = false
    private var textColor = Ui.WHITE
    private var state = FpsState.of(FpsState.IDLE, 0f, "", "")

    // battery ring
    private var ringOn = true
    private var limitC = 40f
    private var battPct = -1
    private var battTemp = Float.NaN
    private var charging = false
    private var forceHot = false
    private var forceCharge = false
    private var hot = false
    private var chg = false
    private var alerts = IntArray(0)
    private var alertStart = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (visibility != VISIBLE) return
            invalidate()
            scheduleTick()
        }
    }

    init {
        contentDescription = "Tombol melayang Wakana Kinme"
    }

    /** theme: 0 black, 1 white, 2 silver */
    fun setStyle(theme: Int, showNumber: Boolean, hideWhenUnavailable: Boolean) {
        this.showNumber = showNumber
        this.hideWhenUnavailable = hideWhenUnavailable
        lightBg = theme != 0
        when (theme) {
            1 -> {
                bg.color = 0xFFFFFFFF.toInt()
                textColor = 0xFF000000.toInt()
            }
            2 -> {
                bg.color = 0xFFC8CCD2.toInt()
                textColor = 0xFF000000.toInt()
            }
            else -> {
                bg.color = 0xFF000000.toInt()
                textColor = 0xFFFFFFFF.toInt()
            }
        }
        updateLabel()
        invalidate()
    }

    fun setRecording(on: Boolean) {
        if (recording == on) return
        recording = on
        removeCallbacks(rgbTick)
        if (on && isAttachedToWindow && visibility == VISIBLE) post(rgbTick)
        invalidate()
    }

    fun setState(s: FpsState) {
        state = s
        val before = label
        updateLabel()
        if (label != before || !measured) invalidate()
    }

    fun setRing(enabled: Boolean, limitC: Float) {
        this.ringOn = enabled
        this.limitC = limitC
        refreshAlerts()
    }

    fun setBattery(pct: Int, tempC: Float, charging: Boolean) {
        this.battPct = pct
        this.battTemp = tempC
        this.charging = charging
        refreshAlerts()
    }

    fun previewAlerts(hot: Boolean, charging: Boolean) {
        forceHot = hot
        forceCharge = charging
        refreshAlerts()
    }

    private fun refreshAlerts() {
        val newHot = ringOn && (forceHot || (!battTemp.isNaN() && BatteryRing.hotNow(hot, battTemp, limitC)))
        val newChg = ringOn && (forceCharge || charging)
        if (newHot != hot || newChg != chg) {
            val newlyHot = newHot && !hot
            val newlyChg = newChg && !chg
            alerts = when {
                newHot && newChg -> if (newlyHot && !newlyChg) {
                    intArrayOf(BatteryRing.RED, BatteryRing.BLUE)
                } else {
                    intArrayOf(BatteryRing.BLUE, BatteryRing.RED)
                }
                newHot -> intArrayOf(BatteryRing.RED)
                newChg -> intArrayOf(BatteryRing.BLUE)
                else -> IntArray(0)
            }
            hot = newHot
            chg = newChg
            alertStart = SystemClock.uptimeMillis()
            removeCallbacks(tick)
            if (alerts.isNotEmpty() && isAttachedToWindow && visibility == VISIBLE) scheduleTick()
        }
        invalidate()
    }

    private fun scheduleTick() {
        if (alerts.isEmpty() || visibility != VISIBLE) return
        val since = SystemClock.uptimeMillis() - alertStart
        postDelayed(tick, BatteryRing.delayToNext(since, alerts.size) + 5)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        removeCallbacks(tick)
        removeCallbacks(rgbTick)
        if (visibility == VISIBLE && isAttachedToWindow) {
            if (alerts.isNotEmpty()) scheduleTick()
            if (recording) post(rgbTick)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(tick)
        if (alerts.isNotEmpty() && visibility == VISIBLE) scheduleTick()
        removeCallbacks(rgbTick)
        if (recording && visibility == VISIBLE) post(rgbTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        removeCallbacks(rgbTick)
        super.onDetachedFromWindow()
    }

    private fun updateLabel() {
        label = when {
            !showNumber || (hideWhenUnavailable && !state.ok()) -> ""
            state.ok() -> min(999, state.fps.roundToInt()).toString()
            else -> "–"
        }
    }

    override fun onDraw(c: Canvas) {
        measured = true
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val d = resources.displayMetrics.density
        val radius = min(w, h) / 2f - 0.5f * d
        c.drawCircle(cx, cy, radius, bg)
        val hasRing = ringOn && battPct >= 0
        val innerD: Float
        if (hasRing) {
            val rw = max(2.2f * d, radius * 0.13f)
            val rr = radius - rw / 2f - 0.6f * d
            oval.set(cx - rr, cy - rr, cx + rr, cy + rr)
            ring.style = Paint.Style.STROKE
            ring.strokeCap = Paint.Cap.BUTT
            ring.strokeWidth = rw
            ring.color = if (lightBg) 0x22000000 else 0x2AFFFFFF
            c.drawCircle(cx, cy, rr, ring)
            val base = BatteryRing.colorFor(battPct)
            val col = if (alerts.isEmpty()) base else BatteryRing.colorAt(
                SystemClock.uptimeMillis() - alertStart, alerts, base
            )
            ring.color = if (lightBg) darken(col) else col
            c.drawArc(oval, -90f, max(6f, 360f * battPct / 100f), false, ring)
            innerD = 2f * (radius - rw - 1.2f * d)
        } else {
            ring.style = Paint.Style.STROKE
            ring.strokeWidth = max(1f, d)
            ring.color = if (lightBg) 0x40000000 else 0x66FFFFFF
            c.drawCircle(cx, cy, radius - max(1f, d) / 2f, ring)
            innerD = min(w, h)
        }
        // Subtle Liquid Glass specular upper-arc highlight
        ring.style = Paint.Style.STROKE
        ring.strokeCap = Paint.Cap.ROUND
        ring.strokeWidth = max(1f, 1.1f * d)
        ring.color = if (lightBg) 0x55FFFFFF else 0x38FFFFFF
        val sheenR = radius - 1.5f * d
        oval.set(cx - sheenR, cy - sheenR, cx + sheenR, cy + sheenR)
        c.drawArc(oval, -135f, 90f, false, ring)

        if (recording) drawRecordingStar(c, cx, cy, if (hasRing) innerD / 2f else radius - d, d)
        if (label.isEmpty()) return
        val base = if (hasRing) innerD * 0.52f else min(w, h) * 0.44f
        text.textSize = base
        val tw = text.measureText(label)
        val maxW = if (hasRing) innerD * 0.80f else min(w, h) * 0.74f
        if (tw > maxW) text.textSize = base * maxW / tw
        text.color = if (state.ok()) textColor else (textColor and 0x00FFFFFF) or 0x99000000.toInt()
        text.getTextBounds(label, 0, label.length, bounds)
        c.drawText(label, cx, cy - bounds.exactCenterY(), text)
    }

    private fun drawRecordingStar(c: Canvas, cx: Float, cy: Float, innerR: Float, d: Float) {
        val rs = innerR * 0.94f
        if (rs < 4f * d) return
        if (sweep == null || sweepCx != cx || sweepCy != cy) {
            sweep = SweepGradient(cx, cy, RGB_COLORS, null)
            rgb.shader = sweep
            sweepCx = cx
            sweepCy = cy
        }
        val now = SystemClock.uptimeMillis()
        // Smooth slow star rotation (1 full turn every 9 seconds)
        val spinRad = (now % 9000L) / 9000.0 * (2.0 * Math.PI)
        starPath.rewind()
        val ri = rs * 0.382f
        for (i in 0 until 10) {
            val a = -Math.PI / 2 + i * Math.PI / 5 + spinRad
            val r = if (i % 2 == 0) rs else ri
            val x = cx + cos(a).toFloat() * r
            val y = cy + sin(a).toFloat() * r
            if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
        }
        starPath.close()
        sweepM.setRotate((now % 3200L) / 3200f * 360f, cx, cy)
        sweep?.setLocalMatrix(sweepM)
        rgb.style = Paint.Style.STROKE
        rgb.strokeJoin = Paint.Join.ROUND
        rgb.strokeCap = Paint.Cap.ROUND
        val sw = max(1.3f * d, rs * 0.08f)
        rgb.strokeWidth = sw * 2.6f
        rgb.alpha = 0x44
        c.drawPath(starPath, rgb)
        rgb.strokeWidth = sw
        rgb.alpha = 0xFF
        c.drawPath(starPath, rgb)
    }

    companion object {
        private val RGB_COLORS = intArrayOf(
            0xFFE53935.toInt(), 0xFFFB8C00.toInt(), 0xFFFDD835.toInt(),
            0xFF43A047.toInt(), 0xFF00ACC1.toInt(), 0xFF1E88E5.toInt(),
            0xFF8E24AA.toInt(), 0xFFD81B60.toInt(), 0xFFE53935.toInt()
        )

        private fun darken(c: Int): Int {
            val r = (((c shr 16) and 0xFF) * 0.8f).toInt()
            val g = (((c shr 8) and 0xFF) * 0.8f).toInt()
            val b = ((c and 0xFF) * 0.8f).toInt()
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
