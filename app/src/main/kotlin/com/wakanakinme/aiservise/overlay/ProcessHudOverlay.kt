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
import android.text.TextPaint
import android.text.TextUtils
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
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Overlay 3: App Process Monitor HUD.
 * Displays running apps with RAM strictly in MB (never %) and CPU usage strictly in %.
 * Supports instant filtering between Semua / Bloatware & Sistem (XOS/SYS) / Aplikasi Sendiri.
 * Stops completely (zero background threads, zero CPU/RAM/GPU/battery drain) when turned off.
 */
class ProcessHudOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val prefs = Prefs.get(ctx)
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var hudView: ProcessHudView? = null
    private var hudLp: WindowManager.LayoutParams? = null
    private var sampler: ProcessHudSampler? = null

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
        val view = ProcessHudView(ctx).apply {
            setFilterMode(prefs.hud3Filter())
            setMaxRows(prefs.hud3MaxRows())
            setScalePercent(prefs.hud3Scale())
            setOpacityPercent(prefs.hud3Opacity())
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
        val x = (prefs.hud3Xf() * max(0, sw - w)).roundToInt().coerceIn(0, max(0, sw - w))
        val y = (prefs.hud3Yf() * max(0, sh - h)).roundToInt().coerceIn(0, max(0, sh - h))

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
            Dbg.d("hud3", "gagal menampilkan overlay proses: $t")
            shown = false
            hudView = null
            hudLp = null
            return
        }

        sampler = ProcessHudSampler(ctx) { snap ->
            val v = hudView ?: return@ProcessHudSampler
            val sizeChanged = v.setSnapshot(snap)
            if (sizeChanged) updateWindowSizeAndClamp()
        }.also { it.start() }
    }

    fun applyPrefs() {
        val v = hudView ?: return
        v.setFilterMode(prefs.hud3Filter())
        v.setMaxRows(prefs.hud3MaxRows())
        v.setScalePercent(prefs.hud3Scale())
        v.setOpacityPercent(prefs.hud3Opacity())
        updateWindowSizeAndClamp(reapplySavedPos = true)
    }

    fun setCaptureHidden(hidden: Boolean) {
        hiddenForCapture = hidden
        hudView?.visibility = if (hidden) View.GONE else View.VISIBLE
    }

    fun destroy() {
        if (!shown) return
        shown = false
        sampler?.stop()
        sampler = null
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
            (prefs.hud3Xf() * max(0, sw - newW)).roundToInt().coerceIn(0, max(0, sw - newW))
        } else {
            lp.x.coerceIn(0, max(0, sw - newW))
        }
        val nextY = if (reapplySavedPos) {
            (prefs.hud3Yf() * max(0, sh - newH)).roundToInt().coerceIn(0, max(0, sh - newH))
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
                    prefs.setHud3Pos(xf, yf)
                } else {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    val nextFilter = (prefs.hud3Filter() + 1) % 3
                    prefs.setHud3Filter(nextFilter)
                    hudView?.setFilterMode(nextFilter)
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

    private class ProcessHudView(context: Context) : View(context) {
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x22FFFFFF
            style = Paint.Style.STROKE
        }
        private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        private val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8DCE6F2.toInt()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        private val filterTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF2FFFFFF.toInt()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        private val ramPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        private val cpuPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCE6ECF5.toInt()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        private val rect = RectF()
        private val pillRect = RectF()
        private val textBounds = Rect()

        private var scaleFactor = 1.0f
        private var opacityAlpha = 210
        private var filterMode = ProcessHudSampler.FILTER_ALL
        private var maxRows = 7
        private var rawSnapshot = ProcessHudSnapshot()
        private var visibleEntries: List<ProcessHudEntry> = emptyList()
        private var totalFilteredCount = 0
        private var totalFilteredRamMb = 0
        private var lastRenderedRowCount = -1

        private fun px(dp: Float): Float = dp * resources.displayMetrics.density * scaleFactor

        fun setScalePercent(percent: Int) {
            val next = (percent.coerceIn(30, 160)) / 100f
            if (next != scaleFactor) {
                scaleFactor = next
                requestLayout()
                invalidate()
            }
        }

        fun setOpacityPercent(percent: Int) {
            val next = ((percent.coerceIn(15, 100) / 100f) * 255f).roundToInt().coerceIn(38, 255)
            if (next != opacityAlpha) {
                opacityAlpha = next
                invalidate()
            }
        }

        fun setFilterMode(mode: Int) {
            val clamped = mode.coerceIn(0, 2)
            if (clamped != filterMode) {
                filterMode = clamped
                rebuildFilteredList()
                requestLayout()
                invalidate()
            }
        }

        fun setMaxRows(rows: Int) {
            val clamped = rows.coerceIn(4, 15)
            if (clamped != maxRows) {
                maxRows = clamped
                rebuildFilteredList()
                requestLayout()
                invalidate()
            }
        }

        private fun showOsFooter(): Boolean =
            rawSnapshot.accessOk && filterMode != ProcessHudSampler.FILTER_USER && rawSnapshot.osRamMb > 0

        /** Returns true if the measured row count changed and WindowManager layout should resize. */
        fun setSnapshot(snap: ProcessHudSnapshot): Boolean {
            rawSnapshot = snap
            val prevCount = lastRenderedRowCount
            rebuildFilteredList()
            val curCount = effectiveRowCount()
            lastRenderedRowCount = curCount
            if (curCount != prevCount) {
                requestLayout()
            }
            invalidate()
            return curCount != prevCount
        }

        private fun rebuildFilteredList() {
            if (!rawSnapshot.accessOk) {
                visibleEntries = emptyList()
                totalFilteredCount = 0
                totalFilteredRamMb = 0
                return
            }
            val filtered = when (filterMode) {
                ProcessHudSampler.FILTER_BLOAT_SYS -> rawSnapshot.entries.filter {
                    it.category == AppProcCategory.BLOAT || it.category == AppProcCategory.SYSTEM
                }
                ProcessHudSampler.FILTER_USER -> rawSnapshot.entries.filter {
                    it.category == AppProcCategory.USER
                }
                else -> rawSnapshot.entries
            }
            totalFilteredCount = filtered.size
            var sumMb = 0
            for (e in filtered) sumMb += e.ramMb
            totalFilteredRamMb = sumMb
            visibleEntries = if (filtered.size > maxRows) filtered.subList(0, maxRows) else filtered
        }

        private fun effectiveRowCount(): Int {
            if (!rawSnapshot.accessOk || visibleEntries.isEmpty()) return if (showOsFooter()) 2 else 1
            return visibleEntries.size + if (showOsFooter()) 1 else 0
        }

        private fun filterLabel(): String = when (filterMode) {
            ProcessHudSampler.FILTER_BLOAT_SYS -> "Bloat/Sys"
            ProcessHudSampler.FILTER_USER -> "App Sendiri"
            else -> "Semua"
        }

        private fun filterAccent(): Int = when (filterMode) {
            ProcessHudSampler.FILTER_BLOAT_SYS -> 0xFFFFB347.toInt()
            ProcessHudSampler.FILTER_USER -> 0xFF00E699.toInt()
            else -> 0xFF7CD1FF.toInt()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = px(236f).roundToInt().coerceAtLeast(1)
            val padV = px(8f)
            val headerH = px(26f)
            val colH = px(14f)
            val rowH = px(19f)
            val hasFooter = showOsFooter()
            val footerExtra = if (hasFooter) px(4f) + rowH else 0f
            val contentH = if (!rawSnapshot.accessOk || visibleEntries.isEmpty()) {
                headerH + px(28f) + if (hasFooter) px(4f) + rowH else 0f
            } else {
                headerH + colH + visibleEntries.size * rowH + footerExtra + px(2f)
            }
            val h = (padV * 2f + contentH).roundToInt().coerceAtLeast(1)
            setMeasuredDimension(w, h)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val corner = px(12f)
            val padH = px(9f)
            val padV = px(8f)

            rect.set(0f, 0f, w, h)
            cardPaint.color = Color.argb(opacityAlpha, 11, 14, 20)
            canvas.drawRoundRect(rect, corner, corner, cardPaint)

            borderPaint.strokeWidth = max(1f, px(0.9f))
            borderPaint.color = Color.argb((opacityAlpha * 0.24f).roundToInt().coerceIn(24, 96), 255, 255, 255)
            rect.inset(borderPaint.strokeWidth / 2f, borderPaint.strokeWidth / 2f)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)

            // Header row: "PROSES" + count/total MB on left, filter chip on right
            val headerTop = padV
            val headerH = px(22f)
            titlePaint.textSize = px(10.2f)
            val titleY = headerTop + px(9.5f)
            canvas.drawText("PROSES", padH, titleY, titlePaint)

            val summary = if (rawSnapshot.accessOk) {
                if (filterMode == ProcessHudSampler.FILTER_ALL && rawSnapshot.systemUsedMb > 0) {
                    "HP ${rawSnapshot.systemUsedMb} MB · $totalFilteredCount app"
                } else {
                    "$totalFilteredCount app · $totalFilteredRamMb MB ${rawSnapshot.ramMetric}"
                }
            } else {
                "Ketuk ubah filter"
            }
            metaPaint.textSize = px(7.8f)
            canvas.drawText(summary, padH, headerTop + px(19.5f), metaPaint)

            val accent = filterAccent()
            val pillLabel = filterLabel()
            filterTextPaint.textSize = px(8.4f)
            val pillW = filterTextPaint.measureText(pillLabel) + px(12f)
            val pillH = px(18f)
            val pillRight = w - padH
            val pillTop = headerTop + (headerH - pillH) / 2f
            pillRect.set(pillRight - pillW, pillTop, pillRight, pillTop + pillH)
            pillBgPaint.color = Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBgPaint)
            pillBorderPaint.strokeWidth = max(1f, px(0.8f))
            pillBorderPaint.color = Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBorderPaint)
            filterTextPaint.color = accent
            filterTextPaint.getTextBounds(pillLabel, 0, pillLabel.length, textBounds)
            canvas.drawText(pillLabel, pillRect.centerX(), pillRect.centerY() - textBounds.exactCenterY(), filterTextPaint)

            val divY = headerTop + headerH + px(2.5f)
            dividerPaint.strokeWidth = max(1f, px(0.6f))
            canvas.drawLine(padH, divY, w - padH, divY, dividerPaint)

            if (!rawSnapshot.accessOk) {
                emptyPaint.textSize = px(9.2f)
                val msg = rawSnapshot.statusMessage.ifEmpty { "Aktifkan Shizuku / Root" }
                emptyPaint.getTextBounds(msg, 0, msg.length, textBounds)
                canvas.drawText(msg, w / 2f, divY + px(16f) - textBounds.exactCenterY(), emptyPaint)
                return
            }

            if (visibleEntries.isEmpty()) {
                emptyPaint.textSize = px(9.2f)
                val msg = "Belum ada app di filter ini"
                emptyPaint.getTextBounds(msg, 0, msg.length, textBounds)
                canvas.drawText(msg, w / 2f, divY + px(16f) - textBounds.exactCenterY(), emptyPaint)
                return
            }

            // Column positions
            val ramRight = w - padH - px(38f)
            val cpuRight = w - padH
            val badgeLeft = padH
            val badgeW = px(25f)
            val nameLeft = badgeLeft + badgeW + px(5f)
            val maxNameW = (ramRight - px(49f) - nameLeft).coerceAtLeast(px(30f))

            // Column headers
            val colTop = divY + px(1.5f)
            val colH = px(13f)
            colHeaderPaint.textSize = px(7.6f)
            val colBase = colTop + colH * 0.78f
            colHeaderPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("APP", nameLeft, colBase, colHeaderPaint)
            colHeaderPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("${rawSnapshot.ramMetric} (MB)", ramRight, colBase, colHeaderPaint)
            canvas.drawText("CPU", cpuRight, colBase, colHeaderPaint)

            val rowH = px(19f)
            val badgeH = px(12.5f)
            badgeTextPaint.textSize = px(7.0f)
            namePaint.textSize = px(9.4f)
            ramPaint.textSize = px(9.2f)
            cpuPaint.textSize = px(9.0f)

            var yTop = colTop + colH
            for (entry in visibleEntries) {
                val cy = yTop + rowH / 2f

                val catColor = when (entry.category) {
                    AppProcCategory.BLOAT -> 0xFFFFB347.toInt()
                    AppProcCategory.SYSTEM -> 0xFF8CC8FF.toInt()
                    AppProcCategory.USER -> 0xFF00E699.toInt()
                }
                pillRect.set(badgeLeft, cy - badgeH / 2f, badgeLeft + badgeW, cy + badgeH / 2f)
                pillBgPaint.color = Color.argb(44, Color.red(catColor), Color.green(catColor), Color.blue(catColor))
                canvas.drawRoundRect(pillRect, px(3.5f), px(3.5f), pillBgPaint)
                badgeTextPaint.color = catColor
                val badge = entry.category.badge
                badgeTextPaint.getTextBounds(badge, 0, badge.length, textBounds)
                canvas.drawText(badge, pillRect.centerX(), cy - textBounds.exactCenterY(), badgeTextPaint)

                val ellipsized = TextUtils.ellipsize(
                    entry.label,
                    namePaint,
                    maxNameW,
                    TextUtils.TruncateAt.END,
                ).toString()
                namePaint.getTextBounds("Ag", 0, 2, textBounds)
                val base = cy - textBounds.exactCenterY()
                canvas.drawText(ellipsized, nameLeft, base, namePaint)

                // Strictly MB for RAM (never percentage)
                val ramText = "${entry.ramMb} MB"
                ramPaint.color = when {
                    entry.ramMb >= 350 -> 0xFFFF7A7A.toInt()
                    entry.ramMb >= 150 -> 0xFFFFCE6B.toInt()
                    else -> 0xFFEAF3FF.toInt()
                }
                canvas.drawText(ramText, ramRight, base, ramPaint)

                // Strictly % for CPU
                val cpuText = if (entry.cpuPct >= 0f) {
                    String.format(Locale.US, "%.1f%%", entry.cpuPct)
                } else {
                    "…"
                }
                cpuPaint.color = when {
                    entry.cpuPct >= 20f -> 0xFFFF7A7A.toInt()
                    entry.cpuPct >= 5f -> 0xFFFFCE6B.toInt()
                    else -> 0xFFC8D6E8.toInt()
                }
                canvas.drawText(cpuText, cpuRight, base, cpuPaint)

                yTop += rowH
            }

            if (showOsFooter()) {
                val footDivY = yTop + px(1.5f)
                dividerPaint.strokeWidth = max(1f, px(0.6f))
                canvas.drawLine(padH, footDivY, w - padH, footDivY, dividerPaint)

                val cy = footDivY + px(2.5f) + rowH / 2f
                val osColor = 0xFFB39DFF.toInt()
                pillRect.set(badgeLeft, cy - badgeH / 2f, badgeLeft + badgeW, cy + badgeH / 2f)
                pillBgPaint.color = Color.argb(48, Color.red(osColor), Color.green(osColor), Color.blue(osColor))
                canvas.drawRoundRect(pillRect, px(3.5f), px(3.5f), pillBgPaint)
                badgeTextPaint.color = osColor
                val osBadge = "OS"
                badgeTextPaint.getTextBounds(osBadge, 0, osBadge.length, textBounds)
                canvas.drawText(osBadge, pillRect.centerX(), cy - textBounds.exactCenterY(), badgeTextPaint)

                val osLabel = when {
                    rawSnapshot.osNativeMb > 0 && rawSnapshot.osKernelMb > 0 -> "Sistem & Kernel"
                    rawSnapshot.osKernelMb > 0 -> "Kernel & Buffer"
                    else -> "Layanan Sistem"
                }
                val ellipsizedOs = TextUtils.ellipsize(
                    osLabel,
                    namePaint,
                    maxNameW,
                    TextUtils.TruncateAt.END,
                ).toString()
                namePaint.getTextBounds("Ag", 0, 2, textBounds)
                val base = cy - textBounds.exactCenterY()
                canvas.drawText(ellipsizedOs, nameLeft, base, namePaint)

                ramPaint.color = 0xFFD9CCFF.toInt()
                canvas.drawText("${rawSnapshot.osRamMb} MB", ramRight, base, ramPaint)

                val osCpuText = if (rawSnapshot.osCpuPct >= 0f) {
                    String.format(Locale.US, "%.1f%%", rawSnapshot.osCpuPct)
                } else {
                    "…"
                }
                cpuPaint.color = when {
                    rawSnapshot.osCpuPct >= 20f -> 0xFFFF7A7A.toInt()
                    rawSnapshot.osCpuPct >= 5f -> 0xFFFFCE6B.toInt()
                    else -> 0xFFC8D6E8.toInt()
                }
                canvas.drawText(osCpuText, cpuRight, base, cpuPaint)
            }
        }
    }
}
