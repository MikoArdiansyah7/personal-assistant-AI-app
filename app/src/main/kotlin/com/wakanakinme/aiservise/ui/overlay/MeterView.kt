package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.max

/** Thin horizontal bar for the Info page. */
class MeterView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var frac = 0f
    private var color = Ui.WHITE

    fun set(fraction: Float, color: Int) {
        this.frac = fraction.coerceIn(0f, 1f)
        this.color = color
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(resolveSize(Ui.dp(context, 60f), w), Ui.dp(context, 3f))
    }

    override fun onDraw(c: Canvas) {
        val h = height.toFloat()
        paint.color = 0xFF2A2B30.toInt()
        rect.set(0f, 0f, width.toFloat(), h)
        c.drawRoundRect(rect, h / 2f, h / 2f, paint)
        if (frac > 0f) {
            paint.color = color
            rect.set(0f, 0f, max(h, width * frac), h)
            c.drawRoundRect(rect, h / 2f, h / 2f, paint)
        }
    }
}
