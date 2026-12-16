package com.wakanakinme.aiservise.ai

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Overlay controller for Wakana Kinme AI:
 * - Minimized (`!popupExpanded`): compact draggable translucent orb that never blocks app controls.
 * - Expanded (`popupExpanded`): translucent frosted-glass ("tembus") floating chat pop-up showing
 *   Anata & Wakana conversation history, inline text input, and direct AudioRecord voice toggle.
 */
class WakanaSubtitleOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var root: FrameLayout? = null
    private var rootLp: WindowManager.LayoutParams? = null

    private var orbView: TextView? = null
    private var popupCard: LinearLayout? = null

    private lateinit var phaseBadge: TextView
    private lateinit var autoChip: TextView
    private lateinit var historyScroll: ScrollView
    private lateinit var historyList: LinearLayout
    private lateinit var micBar: View
    private lateinit var inputField: EditText
    private lateinit var micBtn: TextView

    private var added = false
    private var showingPopup = false
    private var inputFocusActive = false
    private var hiddenForCapture = false
    private var lastSnapshot = WakanaUiSnapshot()
    private var lastRenderedHistoryCount = -1
    private var lastRenderedPhase = WakanaPhase.SLEEPING
    private var lastRenderedWakeHearing = false

    private var orbX = -1
    private var orbY = -1
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false

    fun setCaptureHidden(hidden: Boolean) {
        hiddenForCapture = hidden
        val r = root ?: return
        r.visibility = if (hidden || !lastSnapshot.enabled) View.GONE else View.VISIBLE
    }

    fun sync(snap: WakanaUiSnapshot) {
        lastSnapshot = snap
        if (!snap.enabled || !Perms.canDrawOverlays(ctx) || wm == null) {
            destroy()
            return
        }
        ensureAttached()
        val r = root ?: return
        r.visibility = if (hiddenForCapture) View.GONE else View.VISIBLE

        val wantPopup = snap.popupExpanded
        if (wantPopup != showingPopup) {
            showingPopup = wantPopup
            if (!wantPopup) {
                setInputFocusable(false)
            }
            applyWindowModeLayout(wantPopup)
        }

        if (!wantPopup) {
            orbView?.visibility = View.VISIBLE
            popupCard?.visibility = View.GONE
            updateOrbVisual(snap)
            return
        }

        orbView?.visibility = View.GONE
        popupCard?.visibility = View.VISIBLE
        updatePopupContent(snap)
    }

    private fun updateOrbVisual(snap: WakanaUiSnapshot) {
        val orb = orbView ?: return
        val hearingNow = snap.phase == WakanaPhase.LISTENING_COMMAND || snap.wakeHearing
        val strokeColor = when {
            hearingNow -> 0xEE5CE09A.toInt()
            snap.phase == WakanaPhase.THINKING -> 0xEE7FD0FF.toInt()
            snap.phase == WakanaPhase.ERROR -> 0xEEFF7A7A.toInt()
            else -> 0xCCFF9CE3.toInt()
        }
        val bgColor = when {
            hearingNow -> 0xB8183A2A.toInt()
            snap.phase == WakanaPhase.THINKING -> 0xB8132B3E.toInt()
            else -> 0xA8261229.toInt()
        }
        orb.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(Ui.dp(ctx, 1.8f), strokeColor)
        }
        orb.text = when {
            hearingNow -> "◉"
            snap.phase == WakanaPhase.THINKING -> "…"
            else -> "♡"
        }
        orb.setTextColor(strokeColor)
    }

    private fun updatePopupContent(snap: WakanaUiSnapshot) {
        val (phaseLabel, phaseColor) = when {
            snap.phase == WakanaPhase.SLEEPING -> "TIDUR" to 0xFF9EA7B3.toInt()
            snap.phase == WakanaPhase.LISTENING_COMMAND -> "MENDENGAR ANATA…" to 0xFF5CE09A.toInt()
            snap.wakeHearing -> "WAKANA DENGAR…" to 0xFF5CE09A.toInt()
            snap.phase == WakanaPhase.THINKING -> "MENGETIK…" to 0xFF7FD0FF.toInt()
            snap.phase == WakanaPhase.SPEAKING -> "AKTIF ♡" to 0xFFFFB8EB.toInt()
            snap.phase == WakanaPhase.ERROR -> "PERLU CEK" to 0xFFFF8F8F.toInt()
            !snap.autoVoiceContinue -> "MANUAL · TEKS" to 0xFFB5BECC.toInt()
            snap.passiveVadMode -> "SIAGA · VAD" to 0xFFFFB8EB.toInt()
            else -> "PANGGIL WAKANA" to 0xFFFFB8EB.toInt()
        }
        phaseBadge.text = phaseLabel
        phaseBadge.setTextColor(phaseColor)

        val autoOn = snap.autoVoiceContinue
        autoChip.text = if (autoOn) "Auto" else "Manual"
        val autoTxt = if (autoOn) 0xFF8CFFBE.toInt() else 0xFFB8C0CC.toInt()
        val autoBg = if (autoOn) 0x455CE09A else 0x33FFFFFF
        autoChip.setTextColor(autoTxt)
        autoChip.background = GradientDrawable().apply {
            setColor(autoBg)
            cornerRadius = Ui.dp(ctx, 16f).toFloat()
            setStroke(Ui.dp(ctx, 1f), autoTxt and 0x88FFFFFF.toInt())
        }

        val listening = snap.phase == WakanaPhase.LISTENING_COMMAND
        micBtn.text = if (listening) "Kirim Suara" else "Bicara"
        val micBg = if (listening) 0x7A5CE09A else 0x4DFF9CE3
        val micTxt = if (listening) 0xFF8CFFBE.toInt() else 0xFFFFC8F0.toInt()
        micBtn.setTextColor(micTxt)
        micBtn.background = GradientDrawable().apply {
            setColor(micBg)
            cornerRadius = Ui.dp(ctx, 16f).toFloat()
            setStroke(Ui.dp(ctx, 1f), micTxt and 0x99FFFFFF.toInt())
        }

        if (listening || snap.wakeHearing) {
            micBar.visibility = View.VISIBLE
            val frac = snap.micLevel.coerceIn(0.10f, 1f)
            micBar.scaleX = frac
        } else {
            micBar.visibility = View.GONE
        }

        val histSize = snap.chatHistory.size
        if (histSize != lastRenderedHistoryCount ||
            snap.phase != lastRenderedPhase ||
            snap.wakeHearing != lastRenderedWakeHearing
        ) {
            lastRenderedHistoryCount = histSize
            lastRenderedPhase = snap.phase
            lastRenderedWakeHearing = snap.wakeHearing
            rebuildHistoryViews(snap)
        }
    }

    private fun rebuildHistoryViews(snap: WakanaUiSnapshot) {
        historyList.removeAllViews()
        val turns = snap.chatHistory
        if (turns.isEmpty()) {
            val emptyHint = TextView(ctx).apply {
                text = "Halo Anata~ Ketik atau tekan Bicara untuk mengobrol maupun memberi perintah HP."
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(0xE6FFFFFF.toInt())
                setPadding(Ui.dp(ctx, 6f), Ui.dp(ctx, 6f), Ui.dp(ctx, 6f), Ui.dp(ctx, 6f))
            }
            historyList.addView(emptyHint)
        } else {
            for (t in turns) {
                historyList.addView(buildTurnBubble(t))
            }
        }

        if (snap.phase == WakanaPhase.LISTENING_COMMAND) {
            val statusBubble = TextView(ctx).apply {
                text = "Wakana sedang mendengarkan suara Anata… (bicara saja atau ketuk Kirim Suara)"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(0xFF8CFFBE.toInt())
                setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
            }
            historyList.addView(statusBubble)
        } else if (snap.wakeHearing) {
            val wakeBubble = TextView(ctx).apply {
                text = "Mendengar panggilan \"Wakana\"… teruskan ucapannya ya, Anata ♡"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(0xFF8CFFBE.toInt())
                setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
            }
            historyList.addView(wakeBubble)
        } else if (snap.phase == WakanaPhase.THINKING) {
            val thinkingBubble = TextView(ctx).apply {
                text = "Wakana sedang mengetik balasan untuk Anata…"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(0xFF9EE0FF.toInt())
                setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
            }
            historyList.addView(thinkingBubble)
        }

        historyScroll.post {
            historyScroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun buildTurnBubble(turn: WakanaChatTurn): View {
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (turn.isUser) Gravity.END else Gravity.START
            setPadding(0, Ui.dp(ctx, 3f), 0, Ui.dp(ctx, 3f))
        }

        val bubble = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val fill = if (turn.isUser) 0x731C4A66 else 0x75471C42
            val stroke = if (turn.isUser) 0x807FD0FF.toInt() else 0x80FF9CE3.toInt()
            background = GradientDrawable().apply {
                setColor(fill)
                cornerRadius = Ui.dp(ctx, 14f).toFloat()
                setStroke(Ui.dp(ctx, 1f), stroke)
            }
            setPadding(Ui.dp(ctx, 10f), Ui.dp(ctx, 6f), Ui.dp(ctx, 10f), Ui.dp(ctx, 6f))
        }

        val sender = TextView(ctx).apply {
            text = if (turn.isUser) "Anata" else "♡ Wakana"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (turn.isUser) 0xFF8CD9FF.toInt() else 0xFFFFB8EB.toInt())
        }
        bubble.addView(sender)

        if (!turn.isUser && turn.jpLine.isNotBlank()) {
            val jp = TextView(ctx).apply {
                text = turn.jpLine
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setTypeface(null, Typeface.ITALIC)
                setTextColor(0xFFFFD3F3.toInt())
                setPadding(0, Ui.dp(ctx, 1f), 0, Ui.dp(ctx, 2f))
            }
            bubble.addView(jp)
        }

        val body = TextView(ctx).apply {
            text = turn.textId
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(Ui.WHITE)
            setLineSpacing(Ui.dp(ctx, 1.5f).toFloat(), 1f)
        }
        bubble.addView(body)

        if (!turn.isUser && turn.actionNote.isNotBlank()) {
            val needA11yHint = turn.actionNote.contains("Aksesibilitas", ignoreCase = true) && !Perms.accessibilityEnabled(ctx)
            val act = TextView(ctx).apply {
                text = if (needA11yHint) "Aksi: ${turn.actionNote} (Ketuk untuk aktifkan)" else "Aksi: ${turn.actionNote}"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(if (needA11yHint) 0xFFFFB86B.toInt() else 0xFF7FD0FF.toInt())
                setPadding(0, Ui.dp(ctx, 3f), 0, 0)
                if (needA11yHint) {
                    setOnClickListener {
                        WakanaVoiceService.closeChatPopup(ctx)
                        Perms.launch(ctx, Perms.accessibilitySettings())
                    }
                }
            }
            bubble.addView(act)
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            if (turn.isUser) {
                leftMargin = Ui.dp(ctx, 36f)
            } else {
                rightMargin = Ui.dp(ctx, 28f)
            }
        }
        wrapper.addView(bubble, lp)
        return wrapper
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureAttached() {
        if (added || wm == null) return

        val container = FrameLayout(ctx)

        // 1. Compact draggable orb (default unobtrusive standby state)
        val orb = TextView(ctx).apply {
            text = "♡"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            contentDescription = "Buka chat Wakana Kinme"
            setOnTouchListener { _, e ->
                val lp = rootLp ?: return@setOnTouchListener false
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = lp.x
                        startY = lp.y
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        if (!moved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                            moved = true
                        }
                        if (moved) {
                            val (sw, sh) = readDisplaySize()
                            val orbPx = Ui.dp(ctx, 44f)
                            lp.x = (startX + dx.roundToInt()).coerceIn(0, (sw - orbPx).coerceAtLeast(0))
                            lp.y = (startY + dy.roundToInt()).coerceIn(0, (sh - orbPx).coerceAtLeast(0))
                            orbX = lp.x
                            orbY = lp.y
                            safeUpdateRoot(lp)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            WakanaVoiceService.openChatPopup(ctx)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        val orbPx = Ui.dp(ctx, 44f)
        container.addView(orb, FrameLayout.LayoutParams(orbPx, orbPx))
        orbView = orb

        // 2. Translucent ("tembus") frosted glass chat pop-up card
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x9E1E1026.toInt(), 0xA80B0914.toInt()),
            ).apply {
                cornerRadius = Ui.dp(ctx, 22f).toFloat()
                setStroke(Ui.dp(ctx, 1.2f), 0x8CFF9CE3.toInt())
            }
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 10f), Ui.dp(ctx, 12f), Ui.dp(ctx, 10f))
            visibility = View.GONE
        }

        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, Ui.dp(ctx, 6f))
        }
        val title = TextView(ctx).apply {
            text = "♡ Wakana Kinme"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFB8EB.toInt())
        }
        header.addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        phaseBadge = TextView(ctx).apply {
            text = "SIAGA"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(Ui.dp(ctx, 7f), 0, Ui.dp(ctx, 6f), 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        header.addView(phaseBadge, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        autoChip = smallChip("Auto", 0x455CE09A, 0xFF8CFFBE.toInt()) {
            WakanaVoiceService.toggleAutoVoiceContinue(ctx)
        }
        val sleepBtn = smallChip("OFF", 0x45FF7A7A, 0xFFFF9C9C.toInt()) {
            setInputFocusable(false)
            WakanaVoiceService.setEnabled(ctx, false)
        }
        val minBtn = smallChip("Perkecil", 0x33FFFFFF, Ui.WHITE) {
            setInputFocusable(false)
            WakanaVoiceService.closeChatPopup(ctx)
        }
        header.addView(
            autoChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 5f)
            },
        )
        header.addView(
            sleepBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 5f)
            },
        )
        header.addView(minBtn)
        card.addView(header)

        // Divider hairline
        card.addView(
            View(ctx).apply { setBackgroundColor(0x36FFFFFF) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 1f)),
        )

        // Scrollable conversation history
        historyList = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, Ui.dp(ctx, 6f), 0, Ui.dp(ctx, 4f))
        }
        historyScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(
                historyList,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        val (_, sh) = readDisplaySize()
        val scrollMaxH = (sh * 0.28f).roundToInt().coerceIn(Ui.dp(ctx, 150f), Ui.dp(ctx, 270f))
        card.addView(
            historyScroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, scrollMaxH),
        )

        // Live audio level meter bar when recording
        micBar = View(ctx).apply {
            background = GradientDrawable().apply {
                setColor(0xFF5CE09A.toInt())
                cornerRadius = Ui.dp(ctx, 3f).toFloat()
            }
            visibility = View.GONE
        }
        card.addView(
            micBar,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 3f)).apply {
                topMargin = Ui.dp(ctx, 4f)
            },
        )

        // Bottom compose + mic row
        val composeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, Ui.dp(ctx, 7f), 0, 0)
        }

        inputField = EditText(ctx).apply {
            hint = "Tulis ke Wakana…"
            setHintTextColor(0x99E0E6F0.toInt())
            setTextColor(Ui.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = GradientDrawable().apply {
                setColor(0x45090D16)
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setStroke(Ui.dp(ctx, 1f), 0x55FFFFFF)
            }
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 8f), Ui.dp(ctx, 12f), Ui.dp(ctx, 8f))
            minHeight = Ui.dp(ctx, 38f)
            setOnClickListener {
                enableKeyboardFocus()
            }
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) enableKeyboardFocus()
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendTypedText()
                    true
                } else {
                    false
                }
            }
        }
        composeRow.addView(
            inputField,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = Ui.dp(ctx, 6f)
            },
        )

        val sendBtn = smallChip("Kirim", 0x557FD0FF, 0xFF9EE0FF.toInt()) {
            sendTypedText()
        }
        composeRow.addView(
            sendBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = Ui.dp(ctx, 6f)
            },
        )

        micBtn = smallChip("Bicara", 0x4DFF9CE3, 0xFFFFC8F0.toInt()) {
            setInputFocusable(false)
            WakanaVoiceService.triggerCommandListen(ctx)
        }
        composeRow.addView(micBtn)
        card.addView(composeRow)

        container.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        popupCard = card

        val (sw, displayH) = readDisplaySize()
        if (orbX < 0 || orbY < 0) {
            orbX = (sw - orbPx - Ui.dp(ctx, 14f)).coerceAtLeast(0)
            orbY = (displayH * 0.72f).roundToInt().coerceIn(0, (displayH - orbPx).coerceAtLeast(0))
        }

        val lp = WindowManager.LayoutParams(
            orbPx,
            orbPx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = orbX
            y = orbY
        }

        try {
            wm.addView(container, lp)
            root = container
            rootLp = lp
            added = true
            showingPopup = false
        } catch (_: Throwable) {
            root = null
            rootLp = null
            added = false
        }
    }

    private fun applyWindowModeLayout(expand: Boolean) {
        val lp = rootLp ?: return
        val (sw, sh) = readDisplaySize()
        if (expand) {
            val cardW = min(sw - Ui.dp(ctx, 28f), Ui.dp(ctx, 390f)).coerceAtLeast(Ui.dp(ctx, 260f))
            lp.width = cardW
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            lp.gravity = Gravity.CENTER
            lp.x = 0
            lp.y = -Ui.dp(ctx, 20f)
            lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        } else {
            val orbPx = Ui.dp(ctx, 44f)
            if (orbX < 0 || orbY < 0) {
                orbX = (sw - orbPx - Ui.dp(ctx, 14f)).coerceAtLeast(0)
                orbY = (sh * 0.72f).roundToInt().coerceIn(0, (sh - orbPx).coerceAtLeast(0))
            }
            lp.width = orbPx
            lp.height = orbPx
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = orbX
            lp.y = orbY
        }
        safeUpdateRoot(lp)
    }

    private fun enableKeyboardFocus() {
        WakanaVoiceService.pauseFollowUpForTyping(ctx)
        setInputFocusable(true)
        inputField.requestFocus()
        inputField.post {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(inputField, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun setInputFocusable(focusable: Boolean) {
        if (inputFocusActive == focusable) return
        inputFocusActive = focusable
        val lp = rootLp ?: return
        if (focusable) {
            lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            try {
                val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(inputField.windowToken, 0)
                inputField.clearFocus()
            } catch (_: Throwable) {
            }
        }
        safeUpdateRoot(lp)
    }

    private fun sendTypedText() {
        val clean = inputField.text?.toString()?.trim().orEmpty()
        setInputFocusable(false)
        if (clean.isEmpty()) return
        inputField.setText("")
        WakanaVoiceService.submitUserText(ctx, clean)
    }

    private fun smallChip(label: String, bgArgb: Int, textArgb: Int, onClick: () -> Unit): TextView {
        return TextView(ctx).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textArgb)
            gravity = Gravity.CENTER
            minHeight = Ui.dp(ctx, 34f)
            setPadding(Ui.dp(ctx, 10f), Ui.dp(ctx, 5f), Ui.dp(ctx, 10f), Ui.dp(ctx, 5f))
            background = GradientDrawable().apply {
                setColor(bgArgb)
                cornerRadius = Ui.dp(ctx, 16f).toFloat()
                setStroke(Ui.dp(ctx, 1f), Color.argb(120, Color.red(textArgb), Color.green(textArgb), Color.blue(textArgb)))
            }
            contentDescription = label
            setOnClickListener { onClick() }
        }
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
        setInputFocusable(false)
        val r = root
        if (added && r != null && wm != null) {
            try {
                wm.removeViewImmediate(r)
            } catch (_: Throwable) {
            }
        }
        root = null
        rootLp = null
        orbView = null
        popupCard = null
        added = false
        showingPopup = false
        lastRenderedHistoryCount = -1
    }
}
