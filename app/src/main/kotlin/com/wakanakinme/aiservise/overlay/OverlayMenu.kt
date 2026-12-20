package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.features.Feature
import com.wakanakinme.aiservise.features.FeatureRegistry
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.ui.overlay.IconView
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.Kit
import com.wakanakinme.aiservise.ui.overlay.MenuKit
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Floating FPS dashboard card:
 * - Slim top header with live FPS pill + Open App / Hide Ball shortcuts.
 * - Tab 0 (Aksi): untouched 3x3 AssistiveTouch accessibility grid.
 * - Tab 1 (Layar): Brightness, Refresh Rate, 1x4 quick screen toggles, Night Shift & StandBy.
 * - Tab 2 (Alat): grouped Liquid Glass cards for HUD overlays, Low-Latency, Auto Tap, Translate & AI.
 * - Tab 3 (Suara): clean grouped cards for audio sliders, ringer mode, boost & ambient sound.
 * - Tab 4 (Info): live FPS hero banner + RAM/CPU/Power/Temp 2x2 grid + Ping/Net + RAM cleaner.
 * - Spacious 5-tab pill bottom navbar (Aksi, Layar, Alat, Suara, Info).
 */
object OverlayMenu {
    const val HEADER_DP = 38
    const val TAB_DP = 52
    private const val PAGES = 5

    class Handle(
        @JvmField val view: View,
        private val pages: Array<View>,
        private val pills: Array<View>,
        private val icons: Array<IconView>,
        private val labels: Array<TextView>,
        private val headerTitle: TextView,
        private val fpsDot: View,
        private val fpsText: TextView,
        private val tabNames: Array<String>,
    ) {
        fun show(idx: Int) {
            for (k in pages.indices) {
                val on = k == idx
                pages[k].visibility = if (on) View.VISIBLE else View.GONE
                pills[k].background = if (on) {
                    Ui.box(view.context, 0x2EFFFFFF, 12f, 0x44FFFFFF, 0.8f)
                } else {
                    null
                }
                icons[k].setColor(if (on) Ui.WHITE else Ui.MIST)
                labels[k].setTextColor(if (on) Ui.WHITE else Ui.MIST)
            }
            headerTitle.text = tabNames.getOrElse(idx) { "Wakana" }
        }

        fun setFps(state: FpsState) {
            val ok = state.ok()
            val dotColor = if (ok) 0xFF30D158.toInt() else 0xFF8E95A2.toInt()
            (fpsDot.background as? GradientDrawable)?.setColor(dotColor)
            fpsText.text = if (ok) "${state.fps.roundToInt()} FPS" else "Standby"
            fpsText.setTextColor(if (ok) Ui.WHITE else Ui.MIST)
        }
    }

    @JvmStatic
    fun build(host: MenuHost, contentPx: Int): Handle {
        val c = host.context()
        val card = Kit.vbox(c).apply {
            background = Ui.glassBox(c, 0xEE141820.toInt(), 0xEC07090D.toInt(), 26f, Ui.LINE_HI, 1.1f)
        }

        val tabIcon = intArrayOf(Icons.GRID, Icons.BRIGHT, Icons.QS, Icons.VOLUME, Icons.INFO)
        val tabName = arrayOf("Aksi", "Layar", "Alat", "Suara", "Info")

        // Top micro-header: live FPS status chip + current tab label + App / Hide quick buttons
        val header = Kit.hbox(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(c, 12f), 0, Ui.dp(c, 8f), 0)
        }

        val fpsPill = Kit.hbox(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.box(c, 0x1EFFFFFF, 12f, Ui.LINE, 0.8f)
            setPadding(Ui.dp(c, 8f), Ui.dp(c, 4f), Ui.dp(c, 8f), Ui.dp(c, 4f))
        }
        val fpsDot = View(c).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF8E95A2.toInt())
            }
        }
        fpsPill.addView(
            fpsDot,
            LinearLayout.LayoutParams(Ui.dp(c, 6f), Ui.dp(c, 6f)).apply {
                rightMargin = Ui.dp(c, 5f)
            }
        )
        val fpsText = Ui.text(c, "Standby", 10.5f, Ui.MIST, Ui.MEDIUM).apply {
            isSingleLine = true
        }
        fpsPill.addView(fpsText)
        header.addView(fpsPill)

        val headerTitle = Ui.text(c, tabName[0], 11.5f, Ui.SILVER, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setPadding(Ui.dp(c, 9f), 0, Ui.dp(c, 6f), 0)
        }
        header.addView(headerTitle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        header.addView(
            headerActionBtn(c, Icons.APP, "Buka aplikasi") {
                host.launch(Intent(c, MainActivity::class.java))
            },
            LinearLayout.LayoutParams(Ui.dp(c, 34f), Ui.dp(c, 30f)).apply {
                rightMargin = Ui.dp(c, 5f)
            }
        )
        header.addView(
            headerActionBtn(c, Icons.HIDE, "Sembunyikan sementara") {
                host.hideBubbleTemporarily()
            },
            LinearLayout.LayoutParams(Ui.dp(c, 34f), Ui.dp(c, 30f))
        )

        card.addView(
            header,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, HEADER_DP.toFloat()))
        )
        card.addView(Kit.hairline(c))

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

        // Spacious 5-tab pill bottom navigation bar
        val bar = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(c, 6f), Ui.dp(c, 4f), Ui.dp(c, 6f), Ui.dp(c, 4f))
        }
        val pills = arrayOfNulls<View>(PAGES)
        val icons = arrayOfNulls<IconView>(PAGES)
        val labels = arrayOfNulls<TextView>(PAGES)
        var handleRef: Handle? = null

        for (i in 0 until PAGES) {
            val cell = Kit.vbox(c).apply {
                gravity = Gravity.CENTER
                contentDescription = tabName[i]
                isClickable = true
                setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    handleRef?.show(i)
                }
            }
            val iconPill = FrameLayout(c)
            val icon = IconView(c, tabIcon[i], Ui.MIST)
            iconPill.addView(icon, FrameLayout.LayoutParams(Ui.dp(c, 18f), Ui.dp(c, 18f), Gravity.CENTER))
            cell.addView(
                iconPill,
                LinearLayout.LayoutParams(Ui.dp(c, 40f), Ui.dp(c, 26f))
            )
            val lbl = Ui.text(c, tabName[i], 9.5f, Ui.MIST, Ui.MEDIUM).apply {
                isSingleLine = true
                gravity = Gravity.CENTER
                setPadding(0, Ui.dp(c, 2f), 0, 0)
            }
            cell.addView(lbl, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

            pills[i] = iconPill
            icons[i] = icon
            labels[i] = lbl
            bar.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }

        card.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, TAB_DP.toFloat())))

        val h = Handle(
            card,
            pages,
            Array(PAGES) { pills[it]!! },
            Array(PAGES) { icons[it]!! },
            Array(PAGES) { labels[it]!! },
            headerTitle,
            fpsDot,
            fpsText,
            tabName,
        )
        handleRef = h
        h.setFps(FpsRepository.get())
        h.show(0)
        return h
    }

    private fun headerActionBtn(
        c: Context,
        icon: Int,
        description: String,
        l: View.OnClickListener,
    ): View = FrameLayout(c).apply {
        background = Ui.glassPress(c, 0x20FFFFFF, 0x0CFFFFFF, 0x3AFFFFFF, 10f, Ui.LINE, 0.8f)
        addView(
            IconView(c, icon, Ui.SILVER),
            FrameLayout.LayoutParams(Ui.dp(c, 16f), Ui.dp(c, 16f), Gravity.CENTER)
        )
        contentDescription = description
        setOnClickListener(l)
    }

    private fun glassCard(c: Context): LinearLayout = Kit.vbox(c).apply {
        background = Ui.glassBox(c, 0x22FFFFFF, 0x0DFFFFFF, 16f, Ui.LINE, 0.9f)
        setPadding(Ui.dp(c, 10f), Ui.dp(c, 8f), Ui.dp(c, 10f), Ui.dp(c, 8f))
    }

    private fun sectionHeader(c: Context, title: String): TextView =
        Ui.text(c, title, 9.5f, Ui.MIST, Ui.MEDIUM).apply {
            letterSpacing = 0.08f
            setPadding(Ui.dp(c, 4f), 0, 0, Ui.dp(c, 4f))
        }

    private fun gap(c: Context, col: LinearLayout, dp: Float = 8f) {
        if (col.childCount > 0) col.addView(Kit.gap(c, dp))
    }

    private fun flushTiles(
        c: Context,
        col: LinearLayout,
        pending: MutableList<MenuKit.Tile>,
        cols: Int,
        fill: Boolean,
    ) {
        if (pending.isEmpty()) return
        val grid = MenuKit.grid(c, ArrayList(pending), cols, fill)
        pending.clear()
        gap(c, col, if (fill) 10f else 8f)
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
        return when (page) {
            Feature.PAGE_ACTIONS -> buildActionsPage(c, host, sorted)
            Feature.PAGE_TOOLS -> buildToolsPage(c, host, sorted)
            Feature.PAGE_SCREEN -> buildScreenPage(c, host, sorted)
            Feature.PAGE_SOUND -> buildSoundPage(c, host, sorted)
            else -> buildInfoPage(c, host, sorted)
        }
    }

    /** Tab 0 (Aksi): Keep AssistiveTouch 3x3 layout 100% untouched. */
    private fun buildActionsPage(c: Context, host: MenuHost, sorted: List<Feature>): View {
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)
        val pending = ArrayList<MenuKit.Tile>()
        var any = false
        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != Feature.PAGE_ACTIONS) continue
            try {
                val rows = f.menuRows(host)
                if (rows != null) {
                    flushTiles(c, col, pending, cols = 3, fill = true)
                    gap(c, col, 10f)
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
        flushTiles(c, col, pending, cols = 3, fill = true)
        if (!any) {
            col.addView(Kit.body(c, "Tidak ada fitur aktif di halaman ini. Nyalakan di tab Fitur pada aplikasi."))
        }
        return col
    }

    /** Tab 1 (Layar): Brightness + Refresh Rate cards, 1x4 quick screen tiles, Night Shift & StandBy. */
    private fun buildScreenPage(c: Context, host: MenuHost, sorted: List<Feature>): View {
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)
        val pending = ArrayList<MenuKit.Tile>()
        var any = false
        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != Feature.PAGE_SCREEN) continue
            try {
                val rows = f.menuRows(host)
                if (rows != null) {
                    flushTiles(c, col, pending, cols = 4, fill = false)
                    gap(c, col, 8f)
                    if (f.id() == "standby") {
                        col.addView(rows)
                    } else {
                        val card = glassCard(c)
                        card.addView(rows)
                        col.addView(card)
                    }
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
        flushTiles(c, col, pending, cols = 4, fill = false)
        if (!any) {
            col.addView(Kit.body(c, "Tidak ada fitur layar aktif. Nyalakan di tab Fitur pada aplikasi."))
        }
        return wrapScroll(c, col)
    }

    /** Tab 2 (Alat): Dedicated grouped cards for HUD overlays and gaming/AI utilities. */
    private fun buildToolsPage(c: Context, host: MenuHost, sorted: List<Feature>): View {
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)

        val hudViews = ArrayList<View>()
        val utilViews = ArrayList<View>()

        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != Feature.PAGE_TOOLS) continue
            try {
                val rows = f.menuRows(host) ?: continue
                if (f.menuOrder() < 20) {
                    hudViews.add(rows)
                } else {
                    utilViews.add(rows)
                }
            } catch (t: Throwable) {
                Dbg.d("menu", "${f.id()} gagal dibangun: $t")
            }
        }

        if (hudViews.isNotEmpty()) {
            col.addView(sectionHeader(c, "OVERLAY HUD"))
            val hudCard = glassCard(c)
            hudViews.forEachIndexed { idx, v ->
                if (idx > 0) {
                    hudCard.addView(Kit.gap(c, 6f))
                    hudCard.addView(Kit.hairline(c))
                    hudCard.addView(Kit.gap(c, 6f))
                }
                hudCard.addView(v)
            }
            col.addView(hudCard)
        }

        if (utilViews.isNotEmpty()) {
            gap(c, col, 10f)
            col.addView(sectionHeader(c, "UTILITAS GAME & AI"))
            val utilCard = glassCard(c)
            utilViews.forEachIndexed { idx, v ->
                if (idx > 0) {
                    utilCard.addView(Kit.gap(c, 6f))
                    utilCard.addView(Kit.hairline(c))
                    utilCard.addView(Kit.gap(c, 6f))
                }
                utilCard.addView(v)
            }
            col.addView(utilCard)
        }

        if (hudViews.isEmpty() && utilViews.isEmpty()) {
            col.addView(Kit.body(c, "Tidak ada alat aktif. Nyalakan Overlay HUD, Low-Latency, atau Auto Tap di tab Fitur."))
        }
        return wrapScroll(c, col)
    }

    /** Tab 3 (Suara): Clean grouped Liquid Glass cards per audio feature. */
    private fun buildSoundPage(c: Context, host: MenuHost, sorted: List<Feature>): View {
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)
        var any = false
        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != Feature.PAGE_SOUND) continue
            try {
                val rows = f.menuRows(host) ?: continue
                gap(c, col, 8f)
                val card = glassCard(c)
                card.addView(rows)
                col.addView(card)
                any = true
            } catch (t: Throwable) {
                Dbg.d("menu", "${f.id()} gagal dibangun: $t")
            }
        }
        if (!any) {
            col.addView(Kit.body(c, "Tidak ada fitur suara aktif. Nyalakan di tab Fitur pada aplikasi."))
        }
        return wrapScroll(c, col)
    }

    /** Tab 4 (Info): Live FPS hero dashboard + system metrics + RAM cleaner. */
    private fun buildInfoPage(c: Context, host: MenuHost, sorted: List<Feature>): View {
        val col = Kit.vbox(c)
        val pad = Ui.dp(c, 10f)
        col.setPadding(pad, pad, pad, pad)
        var any = false
        for (f in sorted) {
            if (!f.enabled(c) || f.menuPage() != Feature.PAGE_INFO) continue
            try {
                val rows = f.menuRows(host) ?: continue
                gap(c, col, 8f)
                col.addView(rows)
                any = true
            } catch (t: Throwable) {
                Dbg.d("menu", "${f.id()} gagal dibangun: $t")
            }
        }
        if (!any) {
            col.addView(Kit.body(c, "Tidak ada info aktif. Nyalakan di tab Fitur pada aplikasi."))
        }
        return wrapScroll(c, col)
    }

    private fun wrapScroll(c: Context, child: View): View = StableScrollView(c).apply {
        addView(
            child,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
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
            val maxScroll = max(0, child.height - (height - paddingTop - paddingBottom))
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
                max(0, child.height - (height - paddingTop - paddingBottom))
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
