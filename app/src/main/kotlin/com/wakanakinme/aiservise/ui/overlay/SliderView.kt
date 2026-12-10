package com.wakanakinme.aiservise.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.roundToInt

/** Thin-track slider with a round thumb. Safe inside scroll views (claims horizontal drags). */
class SliderView @JvmOverloads constructor(
    context: Context,
    max: Int = 100,
    value: Int = 0,
    private var listener: Listener? = null
) : View(context) {

    interface Listener {
        fun onChanged(value: Int, fromUser: Boolean)
        fun onStop(value: Int)
    }

    private var maxVal: Int = max(1, max)
    private var currentValue: Int = value.coerceIn(0, this.maxVal)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun setListener(l: Listener?) {
        listener = l
    }

    fun getValue(): Int = currentValue
    fun getMax(): Int = maxVal

    fun setMax(m: Int) {
        maxVal = max(1, m)
        if (currentValue > maxVal) currentValue = maxVal
        invalidate()
    }

    fun setValue(v: Int) {
        val nv = v.coerceIn(0, maxVal)
        if (nv != currentValue) {
            currentValue = nv
            invalidate()
        }
    }

    override fun setEnabled(e: Boolean) {
        super.setEnabled(e)
        alpha = if (e) 1f else 0.4f
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(resolveSize(Ui.dp(context, 160f), w), Ui.dp(context, 34f))
    }

    private fun pad(): Float = Ui.dp(context, 12f).toFloat()

    override fun onDraw(c: Canvas) {
        val pad = pad()
        val cy = height / 2f
        val th = Ui.dp(context, 3f).toFloat()
        val frac = currentValue / maxVal.toFloat()
        val x = pad + (width - 2 * pad) * frac
        paint.style = Paint.Style.FILL
        paint.color = 0xFF2A2B30.toInt()
        rect.set(pad, cy - th / 2f, width - pad, cy + th / 2f)
        c.drawRoundRect(rect, th / 2f, th / 2f, paint)
        paint.color = Ui.WHITE
        rect.set(pad, cy - th / 2f, x, cy + th / 2f)
        c.drawRoundRect(rect, th / 2f, th / 2f, paint)
        c.drawCircle(x, cy, Ui.dp(context, 8f).toFloat(), paint)
    }

    private fun setFromX(x: Float, user: Boolean) {
        val pad = pad()
        val frac = (x - pad) / max(1f, width - 2f * pad)
        val nv = (frac * maxVal).roundToInt().coerceIn(0, maxVal)
        if (nv != currentValue) {
            currentValue = nv
            invalidate()
            listener?.onChanged(currentValue, user)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                setFromX(e.x, true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                setFromX(e.x, true)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                listener?.onStop(currentValue)
                return true
            }
            else -> return true
        }
    }
}
