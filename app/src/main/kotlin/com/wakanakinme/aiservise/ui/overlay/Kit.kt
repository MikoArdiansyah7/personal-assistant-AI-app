package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max

/** Composite builders for the floating overlay menu. */
object Kit {
    @JvmStatic
    fun vbox(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
    }

    @JvmStatic
    fun hbox(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    @JvmStatic
    fun card(c: Context): LinearLayout = vbox(c).apply {
        background = Ui.glassBox(c, 0xED171A20.toInt(), 0xE60B0C0F.toInt(), 22f, Ui.LINE_HI, 1f)
        val p = Ui.dp(c, 16f)
        setPadding(p, p, p, p)
    }

    @JvmStatic
    fun title(c: Context, s: CharSequence?): TextView = Ui.text(c, s, 15.5f, Ui.WHITE, Ui.MEDIUM)

    @JvmStatic
    fun body(c: Context, s: CharSequence?): TextView = Ui.text(c, s, 13f, Ui.MIST, Ui.REGULAR).apply {
        setLineSpacing(Ui.dp(c, 2f).toFloat(), 1f)
    }

    @JvmStatic
    fun caption(c: Context, s: CharSequence?): TextView = Ui.text(c, s, 12f, Ui.MIST, Ui.REGULAR)

    @JvmStatic
    fun hairline(c: Context): View = View(c).apply {
        setBackgroundColor(Ui.LINE)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            max(1, Ui.dp(c, 1f))
        )
    }

    @JvmStatic
    fun gap(c: Context, dp: Float): View = View(c).apply {
        layoutParams = LinearLayout.LayoutParams(1, Ui.dp(c, dp))
    }

    @JvmStatic
    fun button(c: Context, label: String, primary: Boolean, l: View.OnClickListener): TextView =
        Ui.text(c, label, 13f, if (primary) Ui.BLACK else Ui.WHITE, Ui.MEDIUM).apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(c, 16f), Ui.dp(c, 11f), Ui.dp(c, 16f), Ui.dp(c, 11f))
            background = if (primary) {
                Ui.press(c, 0xFFF3F5F8.toInt(), 0xFFD9DCE0.toInt(), 22f, 0, 0f)
            } else {
                Ui.glassPress(c, 0x26FFFFFF, 0x10FFFFFF, 0x3AFFFFFF, 22f, Ui.LINE_HI, 1f)
            }
            setOnClickListener(l)
        }
}
