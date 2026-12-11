package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.widget.NestedScrollView
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.features.Feature
import com.wakanakinme.aiservise.features.FeatureRegistry
import com.wakanakinme.aiservise.ui.overlay.IconView
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * The compact floating menu: a small card with four pages chosen by tabs at the bottom (Aksi, Layar, Suara, Info)
 * plus two shortcut buttons (open the app, hide the ball).
 */
object OverlayMenu {
    const val TAB_DP = 48
    private const val PAGES = 4

    class Handle(
        @JvmField val view: View,
        private val pages: Array<View>,
        private val icons: Array<IconView>,
        private val bars: Array<View>
    ) {
        fun show(idx: Int) {
            for (k in pages.indices) {
                val on = k == idx
                pages[k].visibility = if (on) View.VISIBLE else View.GONE
                icons[k].setColor(if (on) Ui.WHITE else Ui.MIST)
                bars[k].visibility = if (on) View.VISIBLE else View.INVISIBLE
            }
        }
    }

    @JvmStatic
    fun build(host: MenuHost, contentPx: Int): Handle {
        val c = host.context()
        val card = Kit.vbox(c).apply {
            background = Ui.glassBox(c, 0xEC161920.toInt(), 0xEA080A0E.toInt(), 26f, Ui.LINE_HI, 1.1f)
        }

        val sorted = FeatureRegistry.all().sortedBy { it.menuOrder() }
        val content = FrameLayout(c)
        val pages = Array(PAGES) { p ->
            buildPage(host, p, sorted).also { pageView ->
                content.addView(
                    pageView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
        card.addView(
            content,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, contentPx)
        )
        card.addView(Kit.hairline(c))

        val bar = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val tabIcon = intArrayOf(Icons.GRID, Icons.BRIGHT, Icons.VOLUME, Icons.INFO)
        val tabName = arrayOf("Aksi", "Layar", "Suara", "Info")
        val icons = arrayOfNulls<IconView>(PAGES)
        val bars = arrayOfNulls<View>(PAGES)
        var handleRef: Handle? = null

        for (i in 0 until PAGES) {
            val cell = FrameLayout(c)
            val icon = IconView(c, tabIcon[i], Ui.MIST)
            cell.addView(icon, FrameLayout.LayoutParams(Ui.dp(c, 22f), Ui.dp(c, 22f), Gravity.CENTER))
            val ind = View(c).apply { setBackgroundColor(Ui.WHITE) }
            cell.addView(
                ind,
                FrameLayout.LayoutParams(
                    Ui.dp(c, 20f),
                    Ui.dp(c, 2f),
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL
                )
            )
            cell.contentDescription = tabName[i]
            cell.setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                handleRef?.show(i)
            }
            icons[i] = icon
            bars[i] = ind
            bar.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f))
        }

        val div = View(c).apply { setBackgroundColor(Ui.LINE) }
        val dlp = LinearLayout.LayoutParams(
            kotlin.math.max(1, Ui.dp(c, 1f)),
            Ui.dp(c, 24f)
        ).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(div, dlp)
        bar.addView(
            actionCell(c, Icons.APP, "Buka aplikasi") { host.launch(Intent(c, MainActivity::class.java)) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f)
        )
        bar.addView(
            actionCell(c, Icons.HIDE, "Sembunyikan sementara") { host.hideBubbleTemporarily() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f)
        )
        card.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, TAB_DP.toFloat())))

        val h = Handle(
            card,
            pages,
            Array(PAGES) { icons[it]!! },
            Array(PAGES) { bars[it]!! }
        )
        handleRef = h
        h.show(0)
        return h
    }

    private fun actionCell(
        c: Context,
        icon: Int,
        description: String,
        l: View.OnClickListener
    ): View = FrameLayout(c).apply {
        addView(
            IconView(c, icon, Ui.SILVER),
            FrameLayout.LayoutParams(Ui.dp(c, 20f), Ui.dp(c, 20f), Gravity.CENTER)
        )
        contentDescription = description
        setOnClickListener(l)
    }

    private fun gap(c: Context, col: LinearLayout) {
        if (col.childCount > 0) col.addView(Kit.gap(c, 10f))
    }

    private fun flush(
        c: Context,
        col: LinearLayout,
        pending: MutableList<MenuKit.Tile>,
        fill: Boolean
    ) {
        if (pending.isEmpty()) return
        val grid = MenuKit.grid(c, ArrayList(pending), 3, fill)
        pending.clear()
        gap(c, col)
        col.addView(
            grid,
            if (fill) {
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            } else {
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        )
    }

    private fun buildPage(host: MenuHost, page: Int, sorted: List<Feature>): View {
        val c = host.context()
        val actions = page == Feature.PAGE_ACTIONS
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)
        val pending = ArrayList<MenuKit.Tile>()
        var any = false
        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != page) continue
            try {
                val rows = f.menuRows(host)
                if (rows != null) {
                    flush(c, col, pending, actions)
                    gap(c, col)
                    col.addView(rows)
                    any = true
                }
                val t = f.menuTiles(host)
                if (t != null && t.isNotEmpty()) {
                    pending.addAll(t)
                    any = true
                }
            } catch (t: Throwable) {
                Dbg.d("menu", "${f.id()} gagal dibangun: $t")
            }
        }
        flush(c, col, pending, actions)
        if (!any) {
            col.addView(Kit.body(c, "Tidak ada fitur aktif di halaman ini. Nyalakan di tab Fitur pada aplikasi."))
        }
        if (actions) return col
        return StableScrollView(c).apply {
            addView(
                col,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private class StableScrollView(c: Context) : NestedScrollView(c) {
        init {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isNestedScrollingEnabled = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            isFocusable = false
            isFocusableInTouchMode = false
        }

        override fun requestChildFocus(child: View?, focused: View?) {
            // Prevent live text updates or clicks inside InfoPanelView from jumping scrollY.
        }

        override fun onRequestFocusInDescendants(
            direction: Int,
            previouslyFocusedRect: android.graphics.Rect?
        ): Boolean = false

        override fun computeScrollDeltaToGetChildRectOnScreen(rect: android.graphics.Rect?): Int = 0

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val savedY = scrollY
            super.onLayout(changed, l, t, r, b)
            val child = getChildAt(0) ?: return
            val maxScroll = kotlin.math.max(0, child.height - (height - paddingTop - paddingBottom))
            val targetY = savedY.coerceIn(0, maxScroll)
            if (scrollY != targetY) {
                scrollTo(0, targetY)
            }
        }

        override fun overScrollBy(
            deltaX: Int,
            deltaY: Int,
            scrollX: Int,
            scrollY: Int,
            scrollRangeX: Int,
            scrollRangeY: Int,
            maxOverScrollX: Int,
            maxOverScrollY: Int,
            isTouchEvent: Boolean
        ): Boolean = super.overScrollBy(
            deltaX,
            deltaY,
            scrollX,
            scrollY,
            scrollRangeX,
            scrollRangeY,
            0,
            0,
            isTouchEvent
        )

        override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
            val child = getChildAt(0)
            val maxScroll = if (child != null) {
                kotlin.math.max(0, child.height - (height - paddingTop - paddingBottom))
            } else {
                0
            }
            super.scrollTo(0, scrollY.coerceIn(0, maxScroll))
        }

        override fun onInterceptTouchEvent(ev: android.view.MotionEvent): Boolean {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                ev.actionMasked == android.view.MotionEvent.ACTION_MOVE
            ) {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            return super.onInterceptTouchEvent(ev)
        }

        override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                ev.actionMasked == android.view.MotionEvent.ACTION_MOVE
            ) {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            return super.onTouchEvent(ev)
        }
    }
}
