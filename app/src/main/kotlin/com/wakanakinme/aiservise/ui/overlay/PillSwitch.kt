package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Flat pill switch: white when on, outlined graphite when off. */
class PillSwitch @JvmOverloads constructor(
    context: Context,
    private var checked: Boolean = false,
    private var listener: Listener? = null
) : View(context) {

    fun interface Listener {
        fun onChanged(checked: Boolean)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        isClickable = true
    }

    fun isChecked(): Boolean = checked

    fun setChecked(v: Boolean) {
        if (checked != v) {
            checked = v
            invalidate()
        }
    }

    fun setListener(l: Listener?) {
        listener = l
    }

    override fun performClick(): Boolean {
        checked = !checked
        invalidate()
        listener?.onChanged(checked)
        return super.performClick()
    }

    override fun setEnabled(e: Boolean) {
        super.setEnabled(e)
        alpha = if (e) 1f else 0.4f
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(Ui.dp(context, 46f), Ui.dp(context, 26f))
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val line = Ui.dp(context, 1f).toFloat()
        rect.set(line / 2f, line / 2f, w - line / 2f, h - line / 2f)
        paint.style = Paint.Style.FILL
        paint.color = if (checked) Ui.WHITE else 0xFF1F2024.toInt()
        c.drawRoundRect(rect, h / 2f, h / 2f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line
        paint.color = if (checked) Ui.WHITE else Ui.LINE_HI
        c.drawRoundRect(rect, h / 2f, h / 2f, paint)
        val r = h / 2f - Ui.dp(context, 5f)
        val cx = if (checked) w - h / 2f else h / 2f
        paint.style = Paint.Style.FILL
        paint.color = if (checked) Ui.BLACK else Ui.MIST
        c.drawCircle(cx, h / 2f, r, paint)
    }
}
