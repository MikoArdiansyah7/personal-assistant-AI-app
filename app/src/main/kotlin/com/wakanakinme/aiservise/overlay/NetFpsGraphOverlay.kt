package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Overlay 2 (completely independent of Overlay 1):
 * Live FPS (1-decimal), frame time (ms), PING, UP/DOWN throughput, and smooth real-time FPS graph.
 * Zero CPU / network / sensor load when disabled.
 */
class NetFpsGraphOverlay(private val ctx: Context) : FpsRepository.Listener {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val prefs = Prefs.get(ctx)
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var hudView: NetFpsGraphView? = null
    private var hudLp: WindowManager.LayoutParams? = null
    private var netMonitor: NetMonitor? = null

    private var shown = false
    private var hiddenForCapture = false

    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false

    fun show() {
        if (shown || !Perms.canDrawOverlays(ctx) || wm == null) return
        shown = true
        val view = NetFpsGraphView(ctx).apply {
            setScalePercent(prefs.hud2Scale())
            setOpacityPercent(prefs.hud2Opacity())
            setBitsUnit(prefs.netUnit() == 1)
            setShowSignal(prefs.wifiLowLatencyEnabled() || prefs.hud2ShowSignal())
            seedHistory(FpsRepository.history())
            setFpsState(FpsRepository.get())
            setOnTouchListener(touchListener)
            visibility = if (hiddenForCapture) View.GONE else View.VISIBLE
        }
        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wm)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(sw, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(sh, View.MeasureSpec.AT_MOST),
        )
        val w = view.measuredWidth.coerceAtLeast(1)
        val h = view.measuredHeight.coerceAtLeast(1)
        val x = (prefs.hud2Xf() * max(0, sw - w)).roundToInt().coerceIn(0, max(0, sw - w))
        val y = (prefs.hud2Yf() * max(0, sh - h)).roundToInt().coerceIn(0, max(0, sh - h))

        val lp = WindowManager.LayoutParams(
            w,
            h,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }

        try {
            wm.addView(view, lp)
            hudView = view
            hudLp = lp
        } catch (t: Throwable) {
            Dbg.d("hud2", "gagal menampilkan overlay fps+net: $t")
            shown = false
            hudView = null
            hudLp = null
            return
        }

        FpsRepository.addListener(this)
        netMonitor = NetMonitor(ctx, prefs) { r ->
            hudView?.setNetReading(r)
        }.also { it.start() }
    }

    fun applyPrefs() {
        val v = hudView ?: return
        v.setScalePercent(prefs.hud2Scale())
        v.setOpacityPercent(prefs.hud2Opacity())
        v.setBitsUnit(prefs.netUnit() == 1)
        v.setShowSignal(prefs.wifiLowLatencyEnabled() || prefs.hud2ShowSignal())
        updateWindowSizeAndClamp(reapplySavedPos = true)
    }

    fun setCaptureHidden(hidden: Boolean) {
        hiddenForCapture = hidden
        hudView?.visibility = if (hidden) View.GONE else View.VISIBLE
    }

    override fun onFpsState(state: FpsState) {
        hudView?.setFpsState(state)
    }

    fun destroy() {
        if (!shown) return
        shown = false
        netMonitor?.stop()
        netMonitor = null
        FpsRepository.removeListener(this)
        val v = hudView
        hudView = null
        hudLp = null
        if (v != null && wm != null) {
            try {
                wm.removeViewImmediate(v)
            } catch (_: Throwable) {
            }
        }
    }

    private fun updateWindowSizeAndClamp(reapplySavedPos: Boolean = false) {
        val v = hudView ?: return
        val lp = hudLp ?: return
        val wMgr = wm ?: return
        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
        v.measure(
            View.MeasureSpec.makeMeasureSpec(sw, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(sh, View.MeasureSpec.AT_MOST),
        )
        val newW = v.measuredWidth.coerceAtLeast(1)
        val newH = v.measuredHeight.coerceAtLeast(1)
        val nextX = if (reapplySavedPos) {
            (prefs.hud2Xf() * max(0, sw - newW)).roundToInt().coerceIn(0, max(0, sw - newW))
        } else {
            lp.x.coerceIn(0, max(0, sw - newW))
        }
        val nextY = if (reapplySavedPos) {
            (prefs.hud2Yf() * max(0, sh - newH)).roundToInt().coerceIn(0, max(0, sh - newH))
        } else {
            lp.y.coerceIn(0, max(0, sh - newH))
        }
        if (lp.width != newW || lp.height != newH || lp.x != nextX || lp.y != nextY) {
            lp.width = newW
            lp.height = newH
            lp.x = nextX
            lp.y = nextY
            try {
                wMgr.updateViewLayout(v, lp)
            } catch (_: Throwable) {
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private val touchListener = View.OnTouchListener { v, e ->
        val lp = hudLp ?: return@OnTouchListener false
        val wMgr = wm ?: return@OnTouchListener false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                startX = lp.x
                startY = lp.y
                moved = false
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!moved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                    moved = true
                }
                if (moved) {
                    val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                    lp.x = (startX + dx.roundToInt()).coerceIn(0, max(0, sw - lp.width))
                    lp.y = (startY + dy.roundToInt()).coerceIn(0, max(0, sh - lp.height))
                    try {
                        wMgr.updateViewLayout(v, lp)
                    } catch (_: Throwable) {
                    }
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                if (moved) {
                    val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                    val xf = lp.x / max(1, sw - lp.width).toFloat()
                    val yf = lp.y / max(1, sh - lp.height).toFloat()
                    prefs.setHud2Pos(xf, yf)
                }
                true
            }
            else -> false
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private class NetFpsGraphView(context: Context) : View(context) {
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val fpsBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            textAlign = Paint.Align.LEFT
        }
        private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        private val statPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            textAlign = Paint.Align.LEFT
        }
        private val statRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            textAlign = Paint.Align.RIGHT
        }
        private val tinyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        private val rect = RectF()
        private val textBounds = Rect()
        private val linePath = Path()
        private val fillPath = Path()

        private val fpsRing = FloatArray(MAX_POINTS)
        private var fpsCount = 0

        private var scaleFactor = 1f
        private var opacityPct = 78
        private var bitsUnit = false
        private var showSignal = false
        private var fpsState = FpsState.of(FpsState.IDLE, 0f, "", "")
        private var netReading = NetMonitor.Reading(-1L, -1L, -1, "")

        private var lastChartTop = -1f
        private var lastChartBottom = -1f

        init {
            contentDescription = "Overlay Grafik FPS dan Jaringan. Geser untuk memindah posisi."
        }

        fun setScalePercent(pct: Int) {
            val next = pct.coerceIn(30, 160) / 100f
            if (scaleFactor == next) return
            scaleFactor = next
            lastChartTop = -1f
            requestLayout()
            invalidate()
        }

        fun setOpacityPercent(pct: Int) {
            val next = pct.coerceIn(15, 100)
            if (opacityPct == next) return
            opacityPct = next
            invalidate()
        }

        fun setBitsUnit(bits: Boolean) {
            if (bitsUnit == bits) return
            bitsUnit = bits
            invalidate()
        }

        fun setShowSignal(show: Boolean) {
            if (showSignal == show) return
            showSignal = show
            lastChartTop = -1f
            requestLayout()
            invalidate()
        }

        fun seedHistory(hist: FloatArray) {
            fpsCount = 0
            val start = max(0, hist.size - MAX_POINTS)
            for (i in start until hist.size) {
                if (hist[i] > 0f) {
                    fpsRing[fpsCount++] = hist[i]
                }
            }
            invalidate()
        }

        fun setFpsState(s: FpsState) {
            fpsState = s
            if (s.ok() && s.fps > 0f) {
                if (fpsCount == MAX_POINTS) {
                    System.arraycopy(fpsRing, 1, fpsRing, 0, MAX_POINTS - 1)
                    fpsCount--
                }
                fpsRing[fpsCount++] = s.fps
            }
            invalidate()
        }

        fun setNetReading(r: NetMonitor.Reading) {
            netReading = r
            invalidate()
        }

        private fun px(dp: Float): Float = dp * resources.displayMetrics.density * scaleFactor

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val desiredW = px(180f).roundToInt()
            val desiredH = px(if (showSignal) 78f else 64f).roundToInt()
            setMeasuredDimension(
                resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec),
            )
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val padH = px(9.5f)
            val padV = px(7f)
            val corner = px(11f)

            // Clean translucent dark card
            val bgAlpha = (opacityPct * 2.40f).roundToInt().coerceIn(24, 245)
            cardPaint.color = Color.argb(bgAlpha, 22, 25, 32)
            rect.set(0f, 0f, w, h)
            canvas.drawRoundRect(rect, corner, corner, cardPaint)

            val borderAlpha = ((opacityPct / 100f) * 44f).roundToInt().coerceIn(10, 54)
            borderPaint.color = Color.argb(borderAlpha, 255, 255, 255)
            borderPaint.strokeWidth = max(1f, px(0.7f))
            val halfB = borderPaint.strokeWidth / 2f
            rect.set(halfB, halfB, w - halfB, h - halfB)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)

            // ---- Row 1: FPS + ms (left)  |  PING (right) ----
            val hasFps = fpsState.ok() && fpsState.fps > 0f
            val fpsText = if (hasFps) String.format(Locale.US, "%.1f", fpsState.fps) else "-1.0"
            val msText = if (hasFps) {
                String.format(Locale.US, "%.1fms", 1000f / fpsState.fps)
            } else {
                "–ms"
            }
            val fpsColor = when {
                !hasFps -> 0xFFC8D2E0.toInt()
                fpsState.fps >= 52f -> 0xFF00E699.toInt()
                fpsState.fps >= 35f -> 0xFF4CD6FF.toInt()
                fpsState.fps >= 24f -> 0xFFFFCA3A.toInt()
                else -> 0xFFFF5A76.toInt()
            }

            val row1Baseline = padV + px(13.5f)
            fpsBigPaint.textSize = px(14.5f)
            fpsBigPaint.color = fpsColor
            canvas.drawText(fpsText, padH, row1Baseline, fpsBigPaint)
            val fpsW = fpsBigPaint.measureText(fpsText)

            tagPaint.textSize = px(8.2f)
            tagPaint.color = 0xFF9AA8BA.toInt()
            val fpsTagX = padH + fpsW + px(3f)
            canvas.drawText("FPS", fpsTagX, row1Baseline - px(3.5f), tagPaint)

            statPaint.textSize = px(9.4f)
            statPaint.color = 0xFFE3ECF6.toInt()
            val msX = fpsTagX + tagPaint.measureText("FPS") + px(5.5f)
            canvas.drawText(msText, msX, row1Baseline - px(0.2f), statPaint)

            val pingVal = netReading.pingMs
            val pingStr = if (pingVal >= 0) "${pingVal}ms" else "–"
            val pingDotColor = when {
                pingVal < 0 -> 0xFF8A94A3.toInt()
                pingVal <= 60 -> 0xFF00E699.toInt()
                pingVal <= 120 -> 0xFFFFCA3A.toInt()
                else -> 0xFFFF5A76.toInt()
            }
            statRightPaint.textSize = px(9.4f)
            statRightPaint.color = 0xFFF2F6FA.toInt()
            val pingFull = "PING $pingStr"
            canvas.drawText(pingFull, w - padH, row1Baseline - px(0.2f), statRightPaint)
            val pingW = statRightPaint.measureText(pingFull)
            dotPaint.color = pingDotColor
            canvas.drawCircle(w - padH - pingW - px(5f), row1Baseline - px(3.5f), px(2.3f), dotPaint)

            // ---- Row 2 Left: Compact ↑ UP / ↓ DOWN ----
            val upStr = NetMath.formatRate(netReading.txBps, bitsUnit)
            val downStr = NetMath.formatRate(netReading.rxBps, bitsUnit)
            val upY = row1Baseline + px(15.5f)
            val downY = upY + px(13f)

            tagPaint.textSize = px(9.2f)
            statPaint.textSize = px(9.4f)
            statPaint.color = 0xFFF3F6FA.toInt()

            tagPaint.color = 0xFFFF8EC7.toInt()
            canvas.drawText("↑", padH, upY, tagPaint)
            canvas.drawText(upStr, padH + px(9.5f), upY, statPaint)

            tagPaint.color = 0xFF56D8FF.toInt()
            canvas.drawText("↓", padH, downY, tagPaint)
            canvas.drawText(downStr, padH + px(9.5f), downY, statPaint)

            // ---- Optional Row 3: Signal (dBm / Band) + Jitter (±ms) + LOW-LAT ----
            if (showSignal) {
                val sigY = downY + px(13.5f)
                val sigColor = when {
                    netReading.rssiDbm == -127 -> 0xFFAAB8C8.toInt()
                    netReading.rssiDbm >= -60 -> 0xFF00E699.toInt()
                    netReading.rssiDbm >= -74 -> 0xFFFFCA3A.toInt()
                    else -> 0xFFFF5A76.toInt()
                }
                val sigLeftText = when {
                    netReading.rssiDbm != -127 -> {
                        val b = if (netReading.band.isNotEmpty()) "${netReading.band} " else ""
                        "SIG $b${netReading.rssiDbm}dBm"
                    }
                    netReading.band.isNotEmpty() -> "SIG ${netReading.band}"
                    else -> "SIG –"
                }
                statPaint.textSize = px(8.6f)
                statPaint.color = sigColor
                canvas.drawText(sigLeftText, padH, sigY, statPaint)

                val jitterPart = if (netReading.jitterMs >= 0) "±${netReading.jitterMs}ms" else "±–"
                val rightText = if (netReading.lowLatencyHeld) "$jitterPart · LOW-LAT" else jitterPart
                statRightPaint.textSize = px(8.6f)
                statRightPaint.color = if (netReading.lowLatencyHeld) 0xFF4CD6FF.toInt() else 0xFFD0DCE8.toInt()
                canvas.drawText(rightText, w - padH, sigY, statRightPaint)
            }

            // ---- Row 2 Right: Clean Minimalist FPS Sparkline ----
            val gx0 = w * 0.50f
            val gx1 = w - padH
            val gyTop = row1Baseline + px(7f)
            val gyBottom = downY + px(1.5f)
            val gh = max(4f, gyBottom - gyTop)

            // Subtle baseline only (no extra box or dashed gridlines)
            gridPaint.pathEffect = null
            gridPaint.color = 0x22FFFFFF
            gridPaint.strokeWidth = max(1f, px(0.6f))
            canvas.drawLine(gx0, gyBottom, gx1, gyBottom, gridPaint)

            if (fpsCount == 0) {
                tinyPaint.textAlign = Paint.Align.CENTER
                tinyPaint.textSize = px(8.4f)
                tinyPaint.color = 0x88B8C7D9.toInt()
                val waitLabel = if (fpsState.kind == FpsState.NO_SHIZUKU) "Shizuku" else "FPS…"
                tinyPaint.getTextBounds(waitLabel, 0, waitLabel.length, textBounds)
                canvas.drawText(
                    waitLabel,
                    (gx0 + gx1) / 2f,
                    (gyTop + gyBottom) / 2f - textBounds.exactCenterY(),
                    tinyPaint,
                )
                return
            }

            var maxObserved = 60f
            for (i in 0 until fpsCount) {
                if (fpsRing[i] > maxObserved) maxObserved = fpsRing[i]
            }
            val ceilFps = when {
                maxObserved > 125f -> 144f
                maxObserved > 95f -> 120f
                maxObserved > 64f -> 90f
                else -> 60f
            }

            val count = fpsCount
            val gw = max(1f, gx1 - gx0)
            val xs = FloatArray(count)
            val ys = FloatArray(count)
            val stepX = if (count > 1) gw / (MAX_POINTS - 1).coerceAtLeast(count - 1) else 0f
            val xOffset = gx1 - stepX * (count - 1)

            for (i in 0 until count) {
                xs[i] = if (count == 1) gx1 else xOffset + i * stepX
                val ratio = (fpsRing[i] / ceilFps).coerceIn(0f, 1.05f)
                ys[i] = gyBottom - ratio * gh
            }

            linePath.reset()
            fillPath.reset()

            if (count == 1) {
                linePath.moveTo(gx0, ys[0])
                linePath.lineTo(xs[0], ys[0])
                fillPath.moveTo(gx0, gyBottom)
                fillPath.lineTo(gx0, ys[0])
                fillPath.lineTo(xs[0], ys[0])
                fillPath.lineTo(xs[0], gyBottom)
                fillPath.close()
            } else {
                linePath.moveTo(xs[0], ys[0])
                fillPath.moveTo(xs[0], gyBottom)
                fillPath.lineTo(xs[0], ys[0])
                for (i in 1 until count) {
                    val prevX = xs[i - 1]
                    val prevY = ys[i - 1]
                    val curX = xs[i]
                    val curY = ys[i]
                    val cx = (prevX + curX) * 0.5f
                    linePath.cubicTo(cx, prevY, cx, curY, curX, curY)
                    fillPath.cubicTo(cx, prevY, cx, curY, curX, curY)
                }
                fillPath.lineTo(xs[count - 1], gyBottom)
                fillPath.close()
            }

            if (lastChartTop != gyTop || lastChartBottom != gyBottom) {
                lastChartTop = gyTop
                lastChartBottom = gyBottom
                fillPaint.shader = LinearGradient(
                    0f,
                    gyTop,
                    0f,
                    gyBottom,
                    intArrayOf(0x4D00E699, 0x0500D4FF),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(fillPath, fillPaint)

            linePaint.strokeWidth = max(1f, px(1.6f))
            linePaint.color = 0xFF00E699.toInt()
            canvas.drawPath(linePath, linePaint)

            dotPaint.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(xs[count - 1], ys[count - 1], px(1.9f), dotPaint)
        }

        companion object {
            private const val MAX_POINTS = 32
        }
    }
}
