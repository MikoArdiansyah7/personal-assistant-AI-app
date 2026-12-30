package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Overlay 1: Hardware Monitor HUD matching the compact 3-ring card (Normal) and
 * tap-to-expand Detailed telemetry card (#RAM, #CPU, #clusters, CPU0..n, #FPS, #PWR).
 * Runs completely zero-load when disabled.
 */
class HardwareHudOverlay(private val ctx: Context) : FpsRepository.Listener {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val prefs = Prefs.get(ctx)
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var hudView: HardwareHudView? = null
    private var hudLp: WindowManager.LayoutParams? = null
    private var sampler: HardwareHudSampler? = null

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
        val view = HardwareHudView(ctx).apply {
            setDetailMode(prefs.hud1DetailMode())
            setScalePercent(prefs.hud1Scale())
            setOpacityPercent(prefs.hud1Opacity())
            setFpsState(FpsRepository.get())
            setTempLimit(prefs.tempLimit().toFloat())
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
        val x = (prefs.hud1Xf() * max(0, sw - w)).roundToInt().coerceIn(0, max(0, sw - w))
        val y = (prefs.hud1Yf() * max(0, sh - h)).roundToInt().coerceIn(0, max(0, sh - h))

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
            Dbg.d("hud1", "gagal menampilkan overlay hardware: $t")
            shown = false
            hudView = null
            hudLp = null
            return
        }

        FpsRepository.addListener(this)
        sampler = HardwareHudSampler(ctx) { snap ->
            val v = hudView ?: return@HardwareHudSampler
            val sizeChanged = v.setSnapshot(snap)
            if (sizeChanged) updateWindowSizeAndClamp()
        }.also { it.start() }
    }

    fun applyPrefs() {
        val v = hudView ?: return
        v.setDetailMode(prefs.hud1DetailMode())
        v.setScalePercent(prefs.hud1Scale())
        v.setOpacityPercent(prefs.hud1Opacity())
        v.setTempLimit(prefs.tempLimit().toFloat())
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
        sampler?.stop()
        sampler = null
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
            (prefs.hud1Xf() * max(0, sw - newW)).roundToInt().coerceIn(0, max(0, sw - newW))
        } else {
            lp.x.coerceIn(0, max(0, sw - newW))
        }
        val nextY = if (reapplySavedPos) {
            (prefs.hud1Yf() * max(0, sh - newH)).roundToInt().coerceIn(0, max(0, sh - newH))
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
                    prefs.setHud1Pos(xf, yf)
                } else {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    val nextDetail = !prefs.hud1DetailMode()
                    prefs.setHud1DetailMode(nextDetail)
                    hudView?.setDetailMode(nextDetail)
                    updateWindowSizeAndClamp(reapplySavedPos = false)
                }
                true
            }
            else -> false
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private class HardwareHudView(context: Context) : View(context) {
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x42E0E0E0
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val ringCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val ringSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val keyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        private val valBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            fontFeatureSettings = "tnum"
        }
        private val keySoftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDCDCDC.toInt()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        private val valSoftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEAEAEA.toInt()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
            fontFeatureSettings = "tnum"
        }

        private val rect = RectF()
        private val arcOval = RectF()
        private val textBounds = Rect()

        private var detailMode = false
        private var scaleFactor = 1f
        private var opacityPct = 78
        private var tempLimitC = 40f
        private var snapshot = HardwareHudSnapshot()
        private var fpsState = FpsState.of(FpsState.IDLE, 0f, "", "")

        init {
            contentDescription = "Overlay Monitor Hardware. Ketuk untuk lihat detail."
        }

        fun setDetailMode(detail: Boolean) {
            if (detailMode == detail) return
            detailMode = detail
            requestLayout()
            invalidate()
        }

        fun setScalePercent(pct: Int) {
            val next = (pct.coerceIn(30, 160)) / 100f
            if (scaleFactor == next) return
            scaleFactor = next
            requestLayout()
            invalidate()
        }

        fun setOpacityPercent(pct: Int) {
            val next = pct.coerceIn(15, 100)
            if (opacityPct == next) return
            opacityPct = next
            invalidate()
        }

        fun setTempLimit(limit: Float) {
            tempLimitC = limit
            invalidate()
        }

        fun setFpsState(s: FpsState) {
            fpsState = s
            invalidate()
        }

        /** Returns true if row count changed in detail mode so window height can update. */
        fun setSnapshot(s: HardwareHudSnapshot): Boolean {
            val prevRows = countDetailRows(snapshot)
            snapshot = s
            val nextRows = countDetailRows(s)
            val changed = detailMode && prevRows != nextRows
            if (changed) requestLayout()
            invalidate()
            return changed
        }

        private fun px(dp: Float): Float = dp * resources.displayMetrics.density * scaleFactor

        private fun countDetailRows(s: HardwareHudSnapshot): Int {
            // #RAM, #CPU, #GPU, each cluster header + core rows, #FPS, #PWR
            var rows = 5
            if (s.clusters.isEmpty()) {
                rows += 1 // fallback CPU cores row
            } else {
                for (c in s.clusters) {
                    rows += 1 + c.cores.size
                }
            }
            return rows
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val padH = px(14f)
            val padV = px(12f)
            val ringD = px(54f)
            val subGap = px(5f)
            val subH = px(12f)

            val desiredW: Int
            val desiredH: Int
            if (!detailMode) {
                val colGap = px(13f)
                desiredW = (padH * 2f + ringD * 3f + colGap * 2f).roundToInt()
                desiredH = (padV * 2f + ringD + subGap + subH).roundToInt()
            } else {
                val colGap = px(16f)
                val rightW = px(142f)
                val leftUnitH = ringD + subGap + subH
                val leftRowGap = px(10f)
                val leftTotalH = leftUnitH * 3f + leftRowGap * 2f

                val rowH = px(15.5f)
                val rightTotalH = countDetailRows(snapshot) * rowH

                desiredW = (padH * 2f + ringD + colGap + rightW).roundToInt()
                desiredH = (padV * 2f + max(leftTotalH, rightTotalH)).roundToInt()
            }
            setMeasuredDimension(
                resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec),
            )
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val bgAlpha = (opacityPct * 2.55f).roundToInt().coerceIn(24, 255)
            cardPaint.color = Color.argb(bgAlpha, 66, 67, 69)
            val corner = px(14f)
            rect.set(0f, 0f, w, h)
            canvas.drawRoundRect(rect, corner, corner, cardPaint)

            val redAlert = 0xFFFF3B30.toInt()
            val amberWarn = 0xFFFF9F0A.toInt()

            val cpuCritical = snapshot.cpuTotalPct >= 85 || snapshot.cpuTempC >= 75f
            val cpuWarm = snapshot.cpuTotalPct >= 70 || snapshot.cpuTempC >= 65f
            val gpuCritical = snapshot.gpuLoadPct >= 85 || snapshot.gpuTempC >= 72f
            val gpuWarm = snapshot.gpuLoadPct >= 70 || snapshot.gpuTempC >= 62f
            val ramCritical = snapshot.ramPct >= 88
            val ramWarm = snapshot.ramPct >= 78
            val battHot = snapshot.battTempC >= tempLimitC
            val battLow = snapshot.battPct in 1..15 && !snapshot.battCharging
            val battWarm = snapshot.battTempC >= (tempLimitC - 2f)
            val anyCritical = cpuCritical || gpuCritical || ramCritical || battHot || battLow

            val borderAlpha = ((opacityPct / 100f) * if (anyCritical) 140f else 44f).roundToInt().coerceIn(10, 180)
            borderPaint.color = if (anyCritical) {
                Color.argb(borderAlpha, 255, 59, 48)
            } else {
                Color.argb(borderAlpha, 255, 255, 255)
            }
            borderPaint.strokeWidth = max(1f, px(if (anyCritical) 1.3f else 0.8f))
            val halfB = borderPaint.strokeWidth / 2f
            rect.set(halfB, halfB, w - halfB, h - halfB)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)

            val padH = px(14f)
            val padV = px(12f)
            val ringD = px(54f)
            val subGap = px(5f)
            val subH = px(12f)

            val cpuPct = snapshot.cpuTotalPct.coerceIn(0, 100)
            val cpuSweep = if (snapshot.cpuTotalPct >= 0) (cpuPct / 100f) * 360f else 0f
            val cpuRingColor = when {
                cpuCritical -> redAlert
                cpuWarm -> amberWarn
                else -> 0xFF00E699.toInt()
            }
            val cpuLabel = if (snapshot.cpuPeakMhz > 0) "${snapshot.cpuPeakMhz}MHz" else "–MHz"

            val gpuPct = snapshot.gpuLoadPct.coerceIn(0, 100)
            val gpuSweep = if (snapshot.gpuLoadPct >= 0) (gpuPct / 100f) * 360f else 0f
            val gpuRingColor = when {
                gpuCritical -> redAlert
                gpuWarm -> amberWarn
                else -> 0xFF00D4FF.toInt()
            }
            val gpuCenter = if (snapshot.gpuLoadPct >= 0 && snapshot.gpuLoadVirtual) "~GPU" else "GPU"
            val gpuFreqText = if (snapshot.gpuMhz >= 1000) {
                val ghz = snapshot.gpuMhz / 1000f
                if (snapshot.gpuMhz % 100 == 0) {
                    String.format(Locale.US, "%.1fGHz", ghz)
                } else {
                    String.format(Locale.US, "%.2fGHz", ghz)
                }
            } else if (snapshot.gpuMhz > 0) {
                "${snapshot.gpuMhz}MHz"
            } else {
                ""
            }
            val gpuLabel = when {
                gpuFreqText.isNotEmpty() && snapshot.gpuFreqVirtual -> "~$gpuFreqText"
                gpuFreqText.isNotEmpty() -> gpuFreqText
                else -> "–MHz"
            }
            val gpuSubColor = when {
                gpuCritical -> 0xFFFFB3AE.toInt()
                snapshot.gpuMhz > 0 && snapshot.gpuFreqVirtual -> 0xFF9EEBFF.toInt()
                else -> Color.WHITE
            }

            val batPct = snapshot.battPct.coerceIn(0, 100)
            val batSweep = (batPct / 100f) * 360f
            val batCenter = if (snapshot.battCharging) "$batPct%+" else "$batPct%"
            val batColor = when {
                battHot || battLow -> redAlert
                battWarm -> amberWarn
                else -> 0xFF8BE600.toInt()
            }
            val batLabel = String.format(Locale.US, "%.1f°C", snapshot.battTempC)
            val batSubColor = if (battHot) 0xFFFFB3AE.toInt() else Color.WHITE

            if (!detailMode) {
                val colGap = px(13f)
                val cy = padV + ringD / 2f
                val c1x = padH + ringD / 2f
                val c2x = c1x + ringD + colGap
                val c3x = c2x + ringD + colGap

                drawRingGauge(canvas, c1x, cy, ringD, cpuSweep, cpuRingColor, "CPU", cpuLabel, subGap)
                drawRingGauge(canvas, c2x, cy, ringD, gpuSweep, gpuRingColor, gpuCenter, gpuLabel, subGap, gpuSubColor)
                drawRingGauge(canvas, c3x, cy, ringD, batSweep, batColor, batCenter, batLabel, subGap, batSubColor)
                return
            }

            // Detail Mode: 3 stacked rings on the left + crisp tabular specs on the right
            val leftUnitH = ringD + subGap + subH
            val leftRowGap = px(10f)
            val leftTotalH = leftUnitH * 3f + leftRowGap * 2f
            val leftTop = padV + max(0f, (h - padV * 2f - leftTotalH) / 2f)
            val cx = padH + ringD / 2f

            drawRingGauge(canvas, cx, leftTop + ringD / 2f, ringD, cpuSweep, cpuRingColor, "CPU", cpuLabel, subGap)
            drawRingGauge(
                canvas,
                cx,
                leftTop + leftUnitH + leftRowGap + ringD / 2f,
                ringD,
                gpuSweep,
                gpuRingColor,
                gpuCenter,
                gpuLabel,
                subGap,
                gpuSubColor,
            )
            drawRingGauge(
                canvas,
                cx,
                leftTop + (leftUnitH + leftRowGap) * 2f + ringD / 2f,
                ringD,
                batSweep,
                batColor,
                batCenter,
                batLabel,
                subGap,
                batSubColor,
            )

            // Right Column
            val rxKey = padH + ringD + px(16f)
            val rxVal = rxKey + px(60f)
            val rightCoreEnd = w - padH - px(16f)
            val rowCount = countDetailRows(snapshot)
            val rowH = (h - padV * 2f) / max(1, rowCount)

            val mainSp = px(11.8f)
            val subSp = px(10.8f)
            keyBoldPaint.textSize = mainSp
            valBoldPaint.textSize = mainSp
            keySoftPaint.textSize = subSp
            valSoftPaint.textSize = subSp

            var curRow = 0
            fun drawMainRow(key: String, value: String, valueColor: Int = Color.WHITE) {
                val cyRow = padV + curRow * rowH + rowH / 2f
                keyBoldPaint.getTextBounds(key, 0, key.length, textBounds)
                val baseline = cyRow - textBounds.exactCenterY()
                canvas.drawText(key, rxKey, baseline, keyBoldPaint)
                valBoldPaint.color = valueColor
                canvas.drawText(value, rxVal, baseline, valBoldPaint)
                curRow++
            }

            fun drawCoreRow(key: String, pct: Int) {
                val cyRow = padV + curRow * rowH + rowH / 2f
                keySoftPaint.getTextBounds(key, 0, key.length, textBounds)
                val baseline = cyRow - textBounds.exactCenterY()
                canvas.drawText(key, rxKey, baseline, keySoftPaint)
                val pctStr = if (pct >= 0) "$pct%" else "–%"
                canvas.drawText(pctStr, rightCoreEnd, baseline, valSoftPaint)
                curRow++
            }

            // #RAM  41% 41% (RAM & Swap)
            val ramColor = when {
                ramCritical -> redAlert
                ramWarm -> amberWarn
                else -> Color.WHITE
            }
            drawMainRow("#RAM", "${snapshot.ramPct}% ${snapshot.swapPct}%", ramColor)

            // #CPU  38.5°C (or ~38.5°C when virtual, –.-°C when unavailable)
            val cpuTempText = when {
                snapshot.cpuTempC >= 0f && snapshot.cpuTempVirtual -> String.format(Locale.US, "~%.1f°C", snapshot.cpuTempC)
                snapshot.cpuTempC >= 0f -> String.format(Locale.US, "%.1f°C", snapshot.cpuTempC)
                else -> "–.-°C"
            }
            val cpuTempColor = when {
                snapshot.cpuTempC >= 75f -> redAlert
                snapshot.cpuTempC >= 65f -> amberWarn
                snapshot.cpuTempC >= 0f && snapshot.cpuTempVirtual -> 0xFFFFD699.toInt()
                else -> Color.WHITE
            }
            drawMainRow("#CPU", cpuTempText, cpuTempColor)

            // #GPU  37.2°C (or ~37.2°C when virtual, –.-°C when unavailable)
            val gpuTempText = when {
                snapshot.gpuTempC >= 0f && snapshot.gpuTempVirtual -> String.format(Locale.US, "~%.1f°C", snapshot.gpuTempC)
                snapshot.gpuTempC >= 0f -> String.format(Locale.US, "%.1f°C", snapshot.gpuTempC)
                else -> "–.-°C"
            }
            val gpuTempColor = when {
                snapshot.gpuTempC >= 72f -> redAlert
                snapshot.gpuTempC >= 62f -> amberWarn
                snapshot.gpuTempC >= 0f && snapshot.gpuTempVirtual -> 0xFF9EEBFF.toInt()
                else -> Color.WHITE
            }
            drawMainRow("#GPU", gpuTempText, gpuTempColor)

            // Clusters & Cores (#0~5 500MHz, CPU0 18%, ...)
            if (snapshot.clusters.isEmpty()) {
                drawMainRow("#CPU", "${snapshot.cpuPeakMhz}MHz")
            } else {
                for (cluster in snapshot.clusters) {
                    drawMainRow(cluster.label, "${cluster.freqMhz}MHz")
                    for (core in cluster.cores) {
                        drawCoreRow("CPU${core.index}", core.loadPct)
                    }
                }
            }

            // #FPS  60.5 (or -1.0)
            val fpsText = if (fpsState.ok()) {
                String.format(Locale.US, "%.1f", fpsState.fps)
            } else {
                "-1.0"
            }
            drawMainRow("#FPS", fpsText)

            // #PWR  5.13W (green when net charging +, white when discharging/decreasing -)
            val pwrText = if (snapshot.powerWatts >= 0f) {
                String.format(Locale.US, "%.2fW", snapshot.powerWatts)
            } else {
                "-1.00W"
            }
            val pwrColor = if (snapshot.powerWatts >= 0f && snapshot.powerChargingPositive) {
                0xFF00E699.toInt()
            } else {
                Color.WHITE
            }
            drawMainRow("#PWR", pwrText, pwrColor)
        }

        private fun drawRingGauge(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            ringD: Float,
            sweepDeg: Float,
            arcColor: Int,
            centerText: String,
            bottomLabel: String,
            subGap: Float,
            subColor: Int = Color.WHITE,
        ) {
            val strokeW = px(6.5f)
            val r = ringD / 2f - strokeW / 2f
            trackPaint.strokeWidth = strokeW
            canvas.drawCircle(cx, cy, r, trackPaint)

            if (sweepDeg > 0.5f) {
                arcOval.set(cx - r, cy - r, cx + r, cy + r)
                arcPaint.strokeWidth = strokeW
                arcPaint.color = arcColor
                canvas.drawArc(arcOval, -90f, sweepDeg.coerceIn(4f, 360f), false, arcPaint)
            }

            ringCenterPaint.textSize = px(13.2f)
            val maxInside = ringD - strokeW * 2.5f
            val tw = ringCenterPaint.measureText(centerText)
            if (tw > maxInside && tw > 0f) {
                ringCenterPaint.textSize = ringCenterPaint.textSize * (maxInside / tw)
            }
            ringCenterPaint.getTextBounds(centerText, 0, centerText.length, textBounds)
            canvas.drawText(centerText, cx, cy - textBounds.exactCenterY(), ringCenterPaint)

            ringSubPaint.color = subColor
            ringSubPaint.textSize = px(10.8f)
            ringSubPaint.getTextBounds(bottomLabel, 0, bottomLabel.length, textBounds)
            val subY = cy + ringD / 2f + subGap - textBounds.top
            canvas.drawText(bottomLabel, cx, subY, ringSubPaint)
        }
    }
}
