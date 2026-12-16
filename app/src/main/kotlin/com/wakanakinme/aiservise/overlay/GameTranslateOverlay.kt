package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.wakanakinme.aiservise.ai.GameScreenTranslator
import com.wakanakinme.aiservise.ai.GameTranslatePhase
import com.wakanakinme.aiservise.ai.GameTranslateUiState
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Floating Liquid Glass overlay for Game Screen Translation (JP / EN / CN / KR -> Bahasa Indonesia).
 * - Collapsed: compact draggable `文A` edge bubble (48dp touch target) when enabled.
 * - Expanded (`panelVisible`): draggable translucent subtitle bar showing Bahasa Indonesia
 *   translation, optional original JP/EN text toggle, and 1-tap `↻ Ulang` re-translation.
 */
class GameTranslateOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var collectJob: Job? = null
    private var root: FrameLayout? = null
    private var rootLp: WindowManager.LayoutParams? = null

    private var bubbleView: TextView? = null
    private var panelCard: LinearLayout? = null
    private lateinit var langBadge: TextView
    private lateinit var origChip: TextView
    private lateinit var retryChip: TextView
    private lateinit var closeChip: TextView
    private lateinit var textScroll: ScrollView
    private lateinit var origTextView: TextView
    private lateinit var transTextView: TextView

    private var added = false
    private var showingPanel = false
    private var hiddenForCapture = false

    private var bubbleX = -1
    private var bubbleY = -1
    private var panelX = -1
    private var panelY = -1

    private var downRawX = 0f
    private var downRawY = 0f
    private var startLpX = 0
    private var startLpY = 0
    private var moved = false
    private var pointerDown = false
    private var longTriggered = false
    private var longPressRunnable: Runnable? = null

    fun show() {
        if (!Perms.canDrawOverlays(ctx) || wm == null) return
        GameScreenTranslator.syncPrefs(ctx)
        ensureAttached()
        if (collectJob == null) {
            collectJob = scope.launch {
                GameScreenTranslator.state.collect { state ->
                    renderState(state)
                }
            }
        } else {
            renderState(GameScreenTranslator.current())
        }
    }

    fun setCaptureHidden(hidden: Boolean) {
        hiddenForCapture = hidden
        updateRootVisibility(GameScreenTranslator.current())
    }

    fun syncPrefs() {
        GameScreenTranslator.syncPrefs(ctx)
        renderState(GameScreenTranslator.current())
    }

    private fun updateRootVisibility(state: GameTranslateUiState) {
        val r = root ?: return
        val wantBubble = Prefs.get(ctx).gameTranslateOverlayEnabled()
        val shouldBeVisible = !hiddenForCapture && (wantBubble || state.panelVisible)
        r.visibility = if (shouldBeVisible) View.VISIBLE else View.GONE
    }

    private fun renderState(state: GameTranslateUiState) {
        if (!Perms.canDrawOverlays(ctx) || wm == null) {
            destroy()
            return
        }
        val wantBubble = Prefs.get(ctx).gameTranslateOverlayEnabled()
        if (!wantBubble && !state.panelVisible) {
            root?.visibility = View.GONE
            return
        }
        ensureAttached()
        updateRootVisibility(state)

        val wantPanel = state.panelVisible
        if (wantPanel != showingPanel) {
            showingPanel = wantPanel
            applyWindowLayout(wantPanel)
        }

        if (!wantPanel) {
            bubbleView?.visibility = View.VISIBLE
            panelCard?.visibility = View.GONE
            updateBubbleVisual(state)
            return
        }

        bubbleView?.visibility = View.GONE
        panelCard?.visibility = View.VISIBLE
        updatePanelContent(state)
    }

    private fun updateBubbleVisual(state: GameTranslateUiState) {
        val b = bubbleView ?: return
        val busy = state.phase == GameTranslatePhase.CAPTURING || state.phase == GameTranslatePhase.TRANSLATING
        val stroke = when {
            busy -> 0xEE5CE09A.toInt()
            state.phase == GameTranslatePhase.ERROR -> 0xEEFF8080.toInt()
            else -> 0xD87FD0FF.toInt()
        }
        val bg = when {
            busy -> 0xCC11322A.toInt()
            else -> 0xB8101624.toInt()
        }
        b.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bg)
            setStroke(Ui.dp(ctx, 1.8f), stroke)
        }
        b.text = if (busy) "…" else "文A"
        b.setTextColor(stroke)
    }

    private fun updatePanelContent(state: GameTranslateUiState) {
        val busy = state.phase == GameTranslatePhase.CAPTURING || state.phase == GameTranslatePhase.TRANSLATING
        val (badgeTxt, badgeClr) = when (state.phase) {
            GameTranslatePhase.CAPTURING -> "MEMBACA LAYAR…" to 0xFF5CE09A.toInt()
            GameTranslatePhase.TRANSLATING -> "MENERJEMAHKAN…" to 0xFF7FD0FF.toInt()
            GameTranslatePhase.ERROR -> "PERLU CEK" to 0xFFFF8F8F.toInt()
            GameTranslatePhase.READY -> {
                val src = state.sourceLang.ifBlank { "GAME" }
                "$src → ID" to 0xFF7FD0FF.toInt()
            }
            GameTranslatePhase.IDLE -> "TERJEMAH GAME" to 0xFFB8C4D4.toInt()
        }
        langBadge.text = badgeTxt
        langBadge.setTextColor(badgeClr)

        val showOrig = state.showOriginal
        origChip.text = if (showOrig) "Asli ✓" else "Asli"
        val origTxtClr = if (showOrig) 0xFFFFC8F0.toInt() else 0xFFB5C0D0.toInt()
        val origBgClr = if (showOrig) 0x4DFF9CE3 else 0x26FFFFFF
        origChip.setTextColor(origTxtClr)
        origChip.background = GradientDrawable().apply {
            setColor(origBgClr)
            cornerRadius = Ui.dp(ctx, 14f).toFloat()
            setStroke(Ui.dp(ctx, 1f), origTxtClr and 0x88FFFFFF.toInt())
        }

        retryChip.isEnabled = !busy
        retryChip.alpha = if (busy) 0.5f else 1f

        if (showOrig && state.originalText.isNotBlank() && state.phase == GameTranslatePhase.READY) {
            origTextView.visibility = View.VISIBLE
            origTextView.text = state.originalText
        } else {
            origTextView.visibility = View.GONE
        }

        val bodyText = when (state.phase) {
            GameTranslatePhase.CAPTURING -> "Mengambil teks layar game tanpa overlay…"
            GameTranslatePhase.TRANSLATING -> "Sedang menerjemahkan teks game ke Bahasa Indonesia…"
            GameTranslatePhase.ERROR -> state.errorText.ifBlank { "Gagal menerjemahkan layar." }
            GameTranslatePhase.READY -> state.translationId
            GameTranslatePhase.IDLE -> "Ketuk ↻ Ulang untuk membaca & menerjemahkan layar game ini."
        }
        transTextView.text = bodyText
        val isError = state.phase == GameTranslatePhase.ERROR
        transTextView.setTextColor(if (isError) 0xFFFFB2B2.toInt() else Ui.WHITE)
        val needA11yFix = isError && bodyText.contains("Aksesibilitas", ignoreCase = true) && !Perms.accessibilityEnabled(ctx)
        if (needA11yFix) {
            transTextView.text = "$bodyText (Ketuk untuk aktifkan)"
            transTextView.setOnClickListener {
                GameScreenTranslator.hidePanel()
                Perms.launch(ctx, Perms.accessibilitySettings())
            }
        } else {
            transTextView.setOnClickListener(null)
            transTextView.isClickable = false
        }

        textScroll.post { textScroll.scrollTo(0, 0) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureAttached() {
        if (added || wm == null) return

        val container = FrameLayout(ctx)
        val bubblePx = Ui.dp(ctx, 48f)

        // 1. Mini draggable 文A bubble (48dp touch target)
        val bubble = TextView(ctx).apply {
            text = "文A"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            contentDescription = "Terjemahkan layar game"
            setOnTouchListener { v, e ->
                val lp = rootLp ?: return@setOnTouchListener false
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = e.rawX
                        downRawY = e.rawY
                        startLpX = lp.x
                        startLpY = lp.y
                        moved = false
                        pointerDown = true
                        longTriggered = false
                        longPressRunnable?.let { v.removeCallbacks(it) }
                        val lpCheck = Runnable {
                            if (pointerDown && !moved && GameScreenTranslator.current().translationId.isNotBlank()) {
                                longTriggered = true
                                GameScreenTranslator.showPanelIfHasContent()
                            }
                        }
                        longPressRunnable = lpCheck
                        v.postDelayed(lpCheck, 460L)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downRawX
                        val dy = e.rawY - downRawY
                        if (!moved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                            moved = true
                            longPressRunnable?.let { v.removeCallbacks(it) }
                        }
                        if (moved) {
                            val (sw, sh) = readDisplaySize()
                            lp.x = (startLpX + dx.roundToInt()).coerceIn(0, (sw - bubblePx).coerceAtLeast(0))
                            lp.y = (startLpY + dy.roundToInt()).coerceIn(0, (sh - bubblePx).coerceAtLeast(0))
                            bubbleX = lp.x
                            bubbleY = lp.y
                            safeUpdateRoot(lp)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        pointerDown = false
                        longPressRunnable?.let { v.removeCallbacks(it) }
                        longPressRunnable = null
                        if (e.actionMasked == MotionEvent.ACTION_UP) {
                            if (moved) {
                                val (sw, sh) = readDisplaySize()
                                val maxX = (sw - bubblePx).coerceAtLeast(1)
                                val maxY = (sh - bubblePx).coerceAtLeast(1)
                                // Snap lightly to nearest horizontal edge so it stays out of game center
                                val snapX = if (lp.x + bubblePx / 2 < sw / 2) Ui.dp(ctx, 8f) else (sw - bubblePx - Ui.dp(ctx, 8f)).coerceAtLeast(0)
                                lp.x = snapX
                                bubbleX = snapX
                                bubbleY = lp.y
                                safeUpdateRoot(lp)
                                Prefs.get(ctx).setGameTranslateBubblePos(
                                    snapX.toFloat() / maxX.toFloat(),
                                    lp.y.toFloat() / maxY.toFloat(),
                                )
                            } else if (!longTriggered) {
                                GameScreenTranslator.translateScreenNow(ctx)
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        container.addView(bubble, FrameLayout.LayoutParams(bubblePx, bubblePx))
        bubbleView = bubble

        // 2. Draggable Liquid Glass subtitle card
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xC8101420.toInt(), 0xD807090F.toInt()),
            ).apply {
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setStroke(Ui.dp(ctx, 1.2f), 0x907FD0FF.toInt())
            }
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 8f), Ui.dp(ctx, 12f), Ui.dp(ctx, 10f))
            visibility = View.GONE
        }

        // Draggable header bar
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, Ui.dp(ctx, 6f))
            setOnTouchListener { _, e ->
                val lp = rootLp ?: return@setOnTouchListener false
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = e.rawX
                        downRawY = e.rawY
                        startLpX = lp.x
                        startLpY = lp.y
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downRawX
                        val dy = e.rawY - downRawY
                        if (!moved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                            moved = true
                        }
                        if (moved) {
                            val (sw, sh) = readDisplaySize()
                            val cardW = lp.width.coerceAtLeast(Ui.dp(ctx, 240f))
                            val approxH = (panelCard?.height ?: Ui.dp(ctx, 140f)).coerceAtLeast(Ui.dp(ctx, 90f))
                            lp.x = (startLpX + dx.roundToInt()).coerceIn(0, (sw - cardW).coerceAtLeast(0))
                            lp.y = (startLpY + dy.roundToInt()).coerceIn(0, (sh - approxH).coerceAtLeast(0))
                            panelX = lp.x
                            panelY = lp.y
                            safeUpdateRoot(lp)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val dragGrip = TextView(ctx).apply {
            text = "⋮⋮"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(0x99B5C4D8.toInt())
            setPadding(0, 0, Ui.dp(ctx, 6f), 0)
        }
        header.addView(dragGrip)

        langBadge = TextView(ctx).apply {
            text = "JP → ID"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        header.addView(langBadge, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        origChip = actionChip("Asli", 0x26FFFFFF, 0xFFB5C0D0.toInt(), "Tampilkan teks asli") {
            GameScreenTranslator.toggleShowOriginal(ctx)
        }
        retryChip = actionChip("↻ Ulang", 0x457FD0FF, 0xFF9EE0FF.toInt(), "Terjemahkan ulang layar") {
            GameScreenTranslator.translateScreenNow(ctx)
        }
        closeChip = actionChip("×", 0x40FF7A7A, 0xFFFFA8A8.toInt(), "Tutup panel terjemahan") {
            GameScreenTranslator.hidePanel()
            if (!Prefs.get(ctx).gameTranslateOverlayEnabled()) {
                OverlayService.syncOrStop(ctx)
            }
        }

        header.addView(
            origChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 5f)
            },
        )
        header.addView(
            retryChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 5f)
            },
        )
        header.addView(closeChip)
        card.addView(header)

        // Hairline divider
        card.addView(
            View(ctx).apply { setBackgroundColor(0x33FFFFFF) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 1f)),
        )

        // Scrollable translation content
        val contentCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, Ui.dp(ctx, 7f), 0, Ui.dp(ctx, 2f))
        }
        origTextView = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(null, Typeface.ITALIC)
            setTextColor(0xE0FFD3F3.toInt())
            setLineSpacing(Ui.dp(ctx, 1.5f).toFloat(), 1f)
            setPadding(0, 0, 0, Ui.dp(ctx, 5f))
            visibility = View.GONE
        }
        transTextView = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(Ui.WHITE)
            setLineSpacing(Ui.dp(ctx, 2.2f).toFloat(), 1f)
        }
        contentCol.addView(origTextView)
        contentCol.addView(transTextView)

        val (_, sh) = readDisplaySize()
        val maxBodyH = (sh * 0.24f).roundToInt().coerceIn(Ui.dp(ctx, 96f), Ui.dp(ctx, 190f))
        textScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(
                contentCol,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        card.addView(
            textScroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxBodyH),
        )

        container.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panelCard = card

        val (sw, displayH) = readDisplaySize()
        val prefs = Prefs.get(ctx)
        val maxX = (sw - bubblePx).coerceAtLeast(1)
        val maxY = (displayH - bubblePx).coerceAtLeast(1)
        bubbleX = (prefs.gameTranslateBubbleXf() * maxX).roundToInt().coerceIn(0, maxX)
        bubbleY = (prefs.gameTranslateBubbleYf() * maxY).roundToInt().coerceIn(0, maxY)

        val lp = WindowManager.LayoutParams(
            bubblePx,
            bubblePx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bubbleX
            y = bubbleY
        }

        try {
            wm.addView(container, lp)
            root = container
            rootLp = lp
            added = true
            showingPanel = false
        } catch (_: Throwable) {
            root = null
            rootLp = null
            added = false
        }
    }

    private fun applyWindowLayout(showPanel: Boolean) {
        val lp = rootLp ?: return
        val (sw, sh) = readDisplaySize()
        if (showPanel) {
            val cardW = min(sw - Ui.dp(ctx, 24f), Ui.dp(ctx, 460f)).coerceAtLeast(Ui.dp(ctx, 250f))
            if (panelX < 0 || panelY < 0) {
                panelX = ((sw - cardW) / 2).coerceAtLeast(0)
                panelY = (sh * 0.64f).roundToInt().coerceIn(Ui.dp(ctx, 24f), (sh - Ui.dp(ctx, 180f)).coerceAtLeast(Ui.dp(ctx, 24f)))
            } else {
                panelX = panelX.coerceIn(0, (sw - cardW).coerceAtLeast(0))
                panelY = panelY.coerceIn(0, (sh - Ui.dp(ctx, 120f)).coerceAtLeast(0))
            }
            lp.width = cardW
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = panelX
            lp.y = panelY
        } else {
            val bubblePx = Ui.dp(ctx, 48f)
            if (bubbleX < 0 || bubbleY < 0) {
                val prefs = Prefs.get(ctx)
                val maxX = (sw - bubblePx).coerceAtLeast(1)
                val maxY = (sh - bubblePx).coerceAtLeast(1)
                bubbleX = (prefs.gameTranslateBubbleXf() * maxX).roundToInt().coerceIn(0, maxX)
                bubbleY = (prefs.gameTranslateBubbleYf() * maxY).roundToInt().coerceIn(0, maxY)
            } else {
                bubbleX = bubbleX.coerceIn(0, (sw - bubblePx).coerceAtLeast(0))
                bubbleY = bubbleY.coerceIn(0, (sh - bubblePx).coerceAtLeast(0))
            }
            lp.width = bubblePx
            lp.height = bubblePx
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = bubbleX
            lp.y = bubbleY
        }
        safeUpdateRoot(lp)
    }

    private fun actionChip(
        label: String,
        bgArgb: Int,
        textArgb: Int,
        desc: String,
        onClick: () -> Unit,
    ): TextView = TextView(ctx).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(textArgb)
        gravity = Gravity.CENTER
        minHeight = Ui.dp(ctx, 32f)
        minWidth = Ui.dp(ctx, 34f)
        setPadding(Ui.dp(ctx, 9f), Ui.dp(ctx, 4f), Ui.dp(ctx, 9f), Ui.dp(ctx, 4f))
        background = GradientDrawable().apply {
            setColor(bgArgb)
            cornerRadius = Ui.dp(ctx, 14f).toFloat()
            setStroke(Ui.dp(ctx, 1f), Color.argb(115, Color.red(textArgb), Color.green(textArgb), Color.blue(textArgb)))
        }
        contentDescription = desc
        setOnClickListener { onClick() }
    }

    @Suppress("DEPRECATION")
    private fun readDisplaySize(): Pair<Int, Int> {
        val dm = DisplayMetrics()
        wm?.defaultDisplay?.getRealMetrics(dm)
        val w = if (dm.widthPixels > 0) dm.widthPixels else ctx.resources.displayMetrics.widthPixels
        val h = if (dm.heightPixels > 0) dm.heightPixels else ctx.resources.displayMetrics.heightPixels
        return w.coerceAtLeast(320) to h.coerceAtLeast(480)
    }

    private fun safeUpdateRoot(lp: WindowManager.LayoutParams) {
        val r = root ?: return
        if (!added) return
        try {
            wm?.updateViewLayout(r, lp)
        } catch (_: Throwable) {
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    fun destroy() {
        collectJob?.cancel()
        collectJob = null
        scope.cancel()
        val r = root
        if (added && r != null && wm != null) {
            try {
                wm.removeViewImmediate(r)
            } catch (_: Throwable) {
            }
        }
        root = null
        rootLp = null
        bubbleView = null
        panelCard = null
        added = false
        showingPanel = false
    }
}
