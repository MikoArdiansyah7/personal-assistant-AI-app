package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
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
 * Floating Pink-Blue Translucent Liquid Glass overlay for Game Screen Translation
 * (JP / EN / CN / KR -> Bahasa Indonesia).
 * - Collapsed: compact draggable `文A` bubble (48dp touch target) when enabled.
 * - Expanded (`panelVisible`): translucent Pink + Blue Liquid Glass subtitle bar with
 *   `Auto / Manual` (smart 2.7s screen-diff mode), `Asli`, `↻`, and `×` controls.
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
    private lateinit var autoChip: TextView
    private lateinit var origChip: TextView
    private lateinit var retryChip: TextView
    private lateinit var closeChip: TextView
    private lateinit var textScroll: ScrollView
    private lateinit var origTextView: TextView
    private lateinit var transTextView: TextView

    private var added = false
    private var showingPanel = false
    private var hiddenForCapture = false
    private var lastRenderedTranslation = ""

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
        val borderColors = when {
            busy -> intArrayOf(0xEE75F0B8.toInt(), 0xEE7FD0FF.toInt())
            state.phase == GameTranslatePhase.ERROR -> intArrayOf(0xEEFF809E.toInt(), 0xEEFF9CE3.toInt())
            else -> intArrayOf(0xE0FF9CE3.toInt(), 0xE07FD0FF.toInt())
        }
        val fillColors = when {
            busy -> intArrayOf(0xAA173D38.toInt(), 0xAA143354.toInt())
            else -> intArrayOf(0xA6581D50.toInt(), 0xA6143A64.toInt())
        }
        b.background = PinkBlueGlassCircleDrawable(
            fillColors = fillColors,
            borderColors = borderColors,
            strokePx = Ui.dp(ctx, 1.8f).toFloat(),
        )
        b.text = if (busy) "…" else "文A"
        b.setTextColor(if (busy) 0xFF9DF8D4.toInt() else 0xFFFFE6FA.toInt())
    }

    private fun updatePanelContent(state: GameTranslateUiState) {
        val busy = state.phase == GameTranslatePhase.CAPTURING || state.phase == GameTranslatePhase.TRANSLATING
        val (badgeTxt, badgeClr) = when {
            state.phase == GameTranslatePhase.CAPTURING -> "MEMBACA…" to 0xFF8CFFCE.toInt()
            state.phase == GameTranslatePhase.TRANSLATING -> "TERJEMAH…" to 0xFF9AE0FF.toInt()
            state.phase == GameTranslatePhase.ERROR -> "PERLU CEK" to 0xFFFF9DB4.toInt()
            state.phase == GameTranslatePhase.READY -> {
                val src = state.sourceLang.ifBlank { "GAME" }
                val autoTag = if (state.autoMode) {
                    if (state.autoChecking) " · Cek…" else " · Auto"
                } else {
                    ""
                }
                "$src → ID$autoTag" to if (state.autoChecking) 0xFFFFB5E8.toInt() else 0xFFBBE6FF.toInt()
            }
            else -> {
                val hint = if (state.autoMode) "TERJEMAH · AUTO" else "TERJEMAH GAME"
                hint to 0xFFE6CEEE.toInt()
            }
        }
        langBadge.text = badgeTxt
        langBadge.setTextColor(badgeClr)

        val autoOn = state.autoMode
        autoChip.text = if (autoOn) "Auto ●" else "Manual"
        val autoTxtClr = if (autoOn) 0xFFFFE6FA.toInt() else 0xFFC7D5E8.toInt()
        autoChip.setTextColor(autoTxtClr)
        autoChip.background = if (autoOn) {
            GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0x66FF8CD8, 0x6665C8FF),
            ).apply {
                cornerRadius = Ui.dp(ctx, 14f).toFloat()
                setStroke(Ui.dp(ctx, 1f), 0xB8FFAEE8.toInt())
            }
        } else {
            GradientDrawable().apply {
                setColor(0x22FFFFFF)
                cornerRadius = Ui.dp(ctx, 14f).toFloat()
                setStroke(Ui.dp(ctx, 1f), 0x48FFFFFF)
            }
        }

        val showOrig = state.showOriginal
        origChip.text = if (showOrig) "Asli ✓" else "Asli"
        val origTxtClr = if (showOrig) 0xFFFFCEF3.toInt() else 0xFFC7D5E8.toInt()
        origChip.setTextColor(origTxtClr)
        origChip.background = GradientDrawable().apply {
            setColor(if (showOrig) 0x52FF8AD4 else 0x22FFFFFF)
            cornerRadius = Ui.dp(ctx, 14f).toFloat()
            setStroke(Ui.dp(ctx, 1f), if (showOrig) 0xAAFF9CE3.toInt() else 0x48FFFFFF)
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
            GameTranslatePhase.IDLE -> {
                if (state.autoMode) {
                    "Mode Auto aktif — layar diperiksa tiap ~2,7 detik saat tampilan berubah."
                } else {
                    "Ketuk ↻ untuk menerjemahkan, atau nyalakan Auto (per 2–3 detik)."
                }
            }
        }
        transTextView.text = bodyText
        val isError = state.phase == GameTranslatePhase.ERROR
        transTextView.setTextColor(if (isError) 0xFFFFB8CB.toInt() else Ui.WHITE)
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

        if (bodyText != lastRenderedTranslation) {
            lastRenderedTranslation = bodyText
            textScroll.post { textScroll.scrollTo(0, 0) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureAttached() {
        if (added || wm == null) return

        val container = FrameLayout(ctx)
        val bubblePx = Ui.dp(ctx, 48f)

        // 1. Mini draggable 文A Pink-Blue Liquid Glass bubble (48dp touch target)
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
                            if (pointerDown && !moved) {
                                longTriggered = true
                                GameScreenTranslator.showPanelIfHasContent(ctx)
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

        // 2. Draggable Pink-Blue Translucent Liquid Glass subtitle card
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = PinkBlueLiquidGlassDrawable(
                cornerPx = Ui.dp(ctx, 20f).toFloat(),
                strokePx = Ui.dp(ctx, 1.3f).toFloat(),
                density = ctx.resources.displayMetrics.density.coerceAtLeast(1f),
            )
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
            setTextColor(0xAADFC8EC.toInt())
            setPadding(0, 0, Ui.dp(ctx, 5f), 0)
        }
        header.addView(dragGrip)

        langBadge = TextView(ctx).apply {
            text = "JP → ID"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        header.addView(langBadge, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        autoChip = actionChip("Manual", 0x22FFFFFF, 0xFFC7D5E8.toInt(), "Ganti mode Auto atau Manual") {
            GameScreenTranslator.toggleAutoMode(ctx)
        }
        origChip = actionChip("Asli", 0x22FFFFFF, 0xFFC7D5E8.toInt(), "Tampilkan teks asli") {
            GameScreenTranslator.toggleShowOriginal(ctx)
        }
        retryChip = actionChip("↻", 0x4265C8FF, 0xFFACE6FF.toInt(), "Terjemahkan ulang layar") {
            GameScreenTranslator.translateScreenNow(ctx)
        }
        closeChip = actionChip("×", 0x42FF82B8, 0xFFFFBCE0.toInt(), "Tutup panel terjemahan") {
            GameScreenTranslator.hidePanel()
            if (!Prefs.get(ctx).gameTranslateOverlayEnabled()) {
                OverlayService.syncOrStop(ctx)
            }
        }

        header.addView(
            autoChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 4f)
            },
        )
        header.addView(
            origChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 4f)
            },
        )
        header.addView(
            retryChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 4f)
            },
        )
        header.addView(closeChip)
        card.addView(header)

        // Soft Pink-Blue hairline divider
        card.addView(
            View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0x66FF9CE3, 0x44FFFFFF, 0x667FD0FF),
                )
            },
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
            setTextColor(0xEBFFD6F4.toInt())
            setLineSpacing(Ui.dp(ctx, 1.5f).toFloat(), 1f)
            setPadding(0, 0, 0, Ui.dp(ctx, 5f))
            visibility = View.GONE
        }
        transTextView = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(Ui.WHITE)
            setShadowLayer(Ui.dp(ctx, 1.5f).toFloat(), 0f, Ui.dp(ctx, 0.8f).toFloat(), 0x80000000.toInt())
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
            val cardW = min(sw - Ui.dp(ctx, 24f), Ui.dp(ctx, 460f)).coerceAtLeast(Ui.dp(ctx, 260f))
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
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(textArgb)
        gravity = Gravity.CENTER
        minHeight = Ui.dp(ctx, 32f)
        minWidth = Ui.dp(ctx, 32f)
        setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
        background = GradientDrawable().apply {
            setColor(bgArgb)
            cornerRadius = Ui.dp(ctx, 14f).toFloat()
            setStroke(Ui.dp(ctx, 1f), Color.argb(120, Color.red(textArgb), Color.green(textArgb), Color.blue(textArgb)))
        }
        contentDescription = desc
        setOnClickListener { onClick() }
    }

    private fun readDisplaySize(): Pair<Int, Int> = CutoutDetector.readDisplayBounds(ctx, wm)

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

    private class PinkBlueLiquidGlassDrawable(
        private val cornerPx: Float,
        private val strokePx: Float,
        private val density: Float,
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        private val innerGlossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, 0.8f * density)
            color = 0x26FFFFFF
        }
        private val bodyRect = RectF()
        private val rimRect = RectF()
        private val sheenRect = RectF()
        private var lastW = -1f
        private var lastH = -1f

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            if (w != lastW || h != lastH) {
                lastW = w
                lastH = h
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    w,
                    h,
                    intArrayOf(0x9C5A1E52.toInt(), 0x8E2A204C.toInt(), 0x9C123B63.toInt()),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
                sheenPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h * 0.45f,
                    intArrayOf(0x36FFE6FA, 0x0C7FD0FF, 0x00000000),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
                rimPaint.shader = LinearGradient(
                    0f,
                    0f,
                    w,
                    h,
                    intArrayOf(0xD8FF9CE3.toInt(), 0x98FFFFFF.toInt(), 0xD87FD0FF.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            val half = strokePx / 2f
            bodyRect.set(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
            rimRect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom - half)
            sheenRect.set(bounds.left + strokePx, bounds.top + strokePx, bounds.right - strokePx, bounds.top + h * 0.45f)
        }

        override fun draw(canvas: Canvas) {
            if (lastW <= 0f || lastH <= 0f) return
            canvas.drawRoundRect(bodyRect, cornerPx, cornerPx, fillPaint)
            canvas.drawRoundRect(sheenRect, cornerPx, cornerPx, sheenPaint)
            val innerInset = strokePx + 0.8f * density
            rimRect.inset(innerInset - strokePx / 2f, innerInset - strokePx / 2f)
            canvas.drawRoundRect(rimRect, (cornerPx - innerInset).coerceAtLeast(4f), (cornerPx - innerInset).coerceAtLeast(4f), innerGlossPaint)
            val half = strokePx / 2f
            rimRect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom - half)
            canvas.drawRoundRect(rimRect, cornerPx, cornerPx, rimPaint)
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            rimPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            rimPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class PinkBlueGlassCircleDrawable(
        private val fillColors: IntArray,
        private val borderColors: IntArray,
        private val strokePx: Float,
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, strokePx * 0.55f)
            color = 0x44FFFFFF
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            fillPaint.shader = LinearGradient(0f, 0f, w, h, fillColors, null, Shader.TileMode.CLAMP)
            borderPaint.shader = LinearGradient(0f, 0f, w, h, borderColors, null, Shader.TileMode.CLAMP)
        }

        override fun draw(canvas: Canvas) {
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            val r = minOf(bounds.width(), bounds.height()) / 2f
            if (r <= 1f) return
            canvas.drawCircle(cx, cy, r - strokePx * 0.3f, fillPaint)
            canvas.drawCircle(cx, cy, (r - strokePx * 1.4f).coerceAtLeast(1f), highlightPaint)
            canvas.drawCircle(cx, cy, (r - strokePx / 2f).coerceAtLeast(1f), borderPaint)
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            borderPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            borderPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
