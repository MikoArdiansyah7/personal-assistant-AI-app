package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Segmented choice control. The selected segment is solid white. */
class Segmented(
    context: Context,
    labels: Array<String>,
    private var selected: Int,
    private val listener: Listener?
) : LinearLayout(context) {

    fun interface Listener {
        fun onSelected(index: Int)
    }

    private val items: Array<TextView>

    init {
        orientation = HORIZONTAL
        val pad = Ui.dp(context, 3f)
        setPadding(pad, pad, pad, pad)
        background = Ui.box(context, Ui.PANEL_HI, 12f, Ui.LINE, 1f)
        items = Array(labels.size) { i ->
            Ui.text(context, labels[i], 12.5f, Ui.SILVER, Ui.MEDIUM).apply {
                gravity = Gravity.CENTER
                setPadding(Ui.dp(context, 6f), Ui.dp(context, 9f), Ui.dp(context, 6f), Ui.dp(context, 9f))
                isSingleLine = true
                setOnClickListener { select(i, true) }
                addView(this, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            }
        }
        paint()
    }

    fun select(i: Int, notify: Boolean) {
        if (i < 0 || i >= items.size) return
        selected = i
        paint()
        if (notify) listener?.onSelected(i)
    }

    fun selected(): Int = selected

    private fun paint() {
        for (i in items.indices) {
            val on = i == selected
            items[i].setTextColor(if (on) Ui.BLACK else Ui.SILVER)
            items[i].background = if (on) Ui.box(context, Ui.WHITE, 9f, 0, 0f) else null
        }
    }
}
