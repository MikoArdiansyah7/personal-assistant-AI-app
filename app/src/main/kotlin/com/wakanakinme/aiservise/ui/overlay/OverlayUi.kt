package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.roundToInt

/** Design tokens for floating system overlay views: true black page, graphite panels, hairline white lines, silver accents. */
object Ui {
    const val BLACK = 0xFF000000.toInt()
    const val PANEL = 0xFF111214.toInt()
    const val PANEL_HI = 0xFF1B1C20.toInt()
    const val LINE = 0x33FFFFFF
    const val LINE_HI = 0x66FFFFFF
    const val WHITE = 0xFFFFFFFF.toInt()
    const val SILVER = 0xFFC8CCD2.toInt()
    const val MIST = 0xFF8D929B.toInt()
    const val DIM = 0xFF4A4D54.toInt()
    const val WARN = 0xFFE6B8B8.toInt()

    @JvmField
    val THIN: Typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)

    @JvmField
    val LIGHT: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)

    @JvmField
    val REGULAR: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

    @JvmField
    val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    @JvmStatic
    fun dp(c: Context, v: Float): Int = (v * c.resources.displayMetrics.density).roundToInt()

    @JvmStatic
    fun box(c: Context, fill: Int, radiusDp: Float, stroke: Int, strokeDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(c, radiusDp).toFloat()
            if (strokeDp > 0f) setStroke(max(1, dp(c, strokeDp)), stroke)
        }

    @JvmStatic
    fun press(
        c: Context,
        fill: Int,
        pressed: Int,
        radiusDp: Float,
        stroke: Int,
        strokeDp: Float
    ): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), box(c, pressed, radiusDp, stroke, strokeDp))
        addState(intArrayOf(), box(c, fill, radiusDp, stroke, strokeDp))
    }

    @JvmStatic
    fun text(c: Context, s: CharSequence?, sp: Float, color: Int, tf: Typeface?): TextView =
        TextView(c).apply {
            text = s
            textSize = sp
            setTextColor(color)
            typeface = tf
            includeFontPadding = false
        }

    @JvmStatic
    fun lp(w: Int, h: Int): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h)

    @JvmStatic
    fun lp(w: Int, h: Int, weight: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(w, h, weight)
}
