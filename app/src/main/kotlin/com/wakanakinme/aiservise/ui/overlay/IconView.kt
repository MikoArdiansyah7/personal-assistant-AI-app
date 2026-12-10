package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.min

class IconView(context: Context, private var icon: Int, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
    }

    fun setIcon(icon: Int) {
        this.icon = icon
        invalidate()
    }

    fun setColor(color: Int) {
        paint.color = color
        invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        val d = Ui.dp(context, 24f)
        setMeasuredDimension(resolveSize(d, w), resolveSize(d, h))
    }

    override fun onDraw(c: Canvas) {
        Icons.draw(c, icon, width / 2f, height / 2f, min(width, height) * 0.82f, paint)
    }
}
