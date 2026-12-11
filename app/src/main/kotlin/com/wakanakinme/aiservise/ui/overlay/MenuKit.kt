package com.wakanakinme.aiservise.ui.overlay

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.util.TreeMap

/** Building blocks for the compact floating menu: big tiles, one-line sliders, notices. */
object MenuKit {
    class Tile @JvmOverloads constructor(
        @JvmField val icon: Int,
        @JvmField val label: String,
        @JvmField val order: Int,
        @JvmField val toggle: Boolean = false,
        @JvmField val action: Runnable?
    ) {
        private var active = false
        internal var view: View? = null
        internal var iconView: IconView? = null
        internal var labelView: TextView? = null

        fun isActive(): Boolean = active

        fun setActive(a: Boolean) {
            active = a
            style()
        }

        internal fun style() {
            val v = view ?: return
            val c = v.context
            val on = toggle && active
            v.background = if (on) {
                Ui.press(c, 0xFFF3F5F8.toInt(), 0xFFD9DCE0.toInt(), 18f, 0, 0f)
            } else {
                Ui.glassPress(c, 0x26FFFFFF, 0x10FFFFFF, 0x3DFFFFFF, 18f, Ui.LINE, 1f)
            }
            iconView?.setColor(if (on) Ui.BLACK else Ui.WHITE)
            labelView?.setTextColor(if (on) Ui.BLACK else Ui.SILVER)
        }
    }

    class SliderRow(
        @JvmField val view: View,
        @JvmField val slider: SliderView,
        @JvmField val value: TextView
    )

    class Label(
        @JvmField val view: View,
        @JvmField val right: TextView
    )

    @JvmStatic
    fun tileView(c: Context, t: Tile): View {
        val v = Kit.vbox(c).apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(c, 2f), Ui.dp(c, 4f), Ui.dp(c, 2f), Ui.dp(c, 4f))
        }
        val icon = IconView(c, t.icon, Ui.WHITE)
        v.addView(icon, LinearLayout.LayoutParams(Ui.dp(c, 25f), Ui.dp(c, 25f)))
        val l = Ui.text(c, t.label, 10.5f, Ui.SILVER, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(c, 4f), 0, 0)
        }
        v.addView(
            l,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        t.view = v
        t.iconView = icon
        t.labelView = l
        t.style()
        v.contentDescription = t.label
        v.setOnClickListener { x ->
            x.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            t.action?.run()
        }
        return v
    }

    @JvmStatic
    fun grid(c: Context, tiles: List<Tile>, cols: Int, fill: Boolean): View {
        val rows = TreeMap<Int, MutableList<Tile>>()
        for (t in tiles) {
            rows.getOrPut(t.order / 10) { ArrayList() }.add(t)
        }
        val grid = Kit.vbox(c)
        val gap = Ui.dp(c, 8f)
        var first = true
        for (row in rows.values) {
            row.sortBy { it.order }
            var i = 0
            while (i < row.size) {
                val line = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                for (k in 0 until cols) {
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    if (k > 0) lp.leftMargin = gap
                    if (i + k < row.size) {
                        line.addView(tileView(c, row[i + k]), lp)
                    } else {
                        line.addView(View(c), lp)
                    }
                }
                val rlp = if (fill) {
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
                } else {
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 60f))
                }
                if (!first) rlp.topMargin = gap
                first = false
                grid.addView(line, rlp)
                i += cols
            }
        }
        return grid
    }

    @JvmStatic
    fun slider(c: Context, label: String, max: Int, value: Int, l: SliderView.Listener): SliderRow {
        val row = Kit.hbox(c)
        val name = Ui.text(c, label, 11f, Ui.SILVER, Ui.MEDIUM).apply {
            isSingleLine = true
        }
        row.addView(name, LinearLayout.LayoutParams(Ui.dp(c, 62f), LinearLayout.LayoutParams.WRAP_CONTENT))
        val s = SliderView(c, max, value, l)
        row.addView(s, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val v = Ui.text(c, "", 11f, Ui.MIST, Ui.REGULAR).apply {
            gravity = Gravity.END
        }
        row.addView(v, LinearLayout.LayoutParams(Ui.dp(c, 30f), LinearLayout.LayoutParams.WRAP_CONTENT))
        return SliderRow(row, s, v)
    }

    @JvmStatic
    fun label(c: Context, left: String, right: String?): Label {
        val row = Kit.hbox(c)
        val l = Ui.text(c, left, 11.5f, Ui.SILVER, Ui.MEDIUM)
        row.addView(l, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val r = Ui.text(c, right ?: "", 11f, Ui.MIST, Ui.REGULAR)
        row.addView(r)
        return Label(row, r)
    }

    @JvmStatic
    fun strip(c: Context, text: String, actionLabel: String, action: View.OnClickListener): View {
        val row = Kit.hbox(c).apply {
            background = Ui.box(c, 0x14FFFFFF, 12f, Ui.LINE, 1f)
            setPadding(Ui.dp(c, 12f), Ui.dp(c, 6f), Ui.dp(c, 6f), Ui.dp(c, 6f))
        }
        val t = Ui.text(c, text, 11.5f, Ui.SILVER, Ui.REGULAR)
        row.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val b = Kit.button(c, actionLabel, false, action).apply {
            setPadding(Ui.dp(c, 12f), Ui.dp(c, 6f), Ui.dp(c, 12f), Ui.dp(c, 6f))
            textSize = 12f
        }
        row.addView(b)
        return row
    }

    @JvmStatic
    fun notice(c: Context, text: String, actionLabel: String?, action: View.OnClickListener?): View {
        val box = Kit.vbox(c).apply {
            background = Ui.box(c, 0x14FFFFFF, 12f, Ui.LINE, 1f)
            setPadding(Ui.dp(c, 12f), Ui.dp(c, 9f), Ui.dp(c, 12f), Ui.dp(c, 9f))
        }
        val t = Ui.text(c, text, 12f, Ui.SILVER, Ui.REGULAR).apply {
            setLineSpacing(Ui.dp(c, 2f).toFloat(), 1f)
        }
        box.addView(t)
        if (actionLabel != null && action != null) {
            val b = Kit.button(c, actionLabel, false, action).apply {
                setPadding(Ui.dp(c, 12f), Ui.dp(c, 6f), Ui.dp(c, 12f), Ui.dp(c, 6f))
                textSize = 12f
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = Ui.dp(c, 7f)
            }
            box.addView(b, lp)
        }
        return box
    }
}
