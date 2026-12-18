package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Floating Auto Tap (Auto Clicker) overlay:
 * - Up to 20 ordered numbered targets (1 -> 2 -> ... -> N -> 1 looping continuously)
 * - Configurable tap interval in ms (15..10000 ms) from floating bar or Settings
 * - Smart 2-second human-touch auto-stop (via FLAG_WATCH_OUTSIDE_TOUCH + gesture onCancelled)
 *   so users never lose a race trying to stop fast tapping
 * - Zero overhead when disabled (entirely destroyed when OFF)
 */
class AutoTapOverlay(private val ctx: Context) {
    private enum class State {
        IDLE,
        RUNNING,
        HUMAN_PAUSED,
    }

    private data class TargetItem(
        var xf: Float,
        var yf: Float,
        val view: TargetDotView,
        val lp: WindowManager.LayoutParams,
    )

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val prefs = Prefs.get(ctx)
    private val mainH = Handler(Looper.getMainLooper())
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var shown = false
    private var hiddenForCapture = false
    private var state = State.IDLE
    private var runGen = 0L

    private var barRoot: LinearLayout? = null
    private var barLp: WindowManager.LayoutParams? = null
    private var statusBadge: TextView? = null
    private var playBtn: TextView? = null
    private var speedChip: TextView? = null
    private var addBtn: TextView? = null
    private var removeBtn: TextView? = null

    private var speedPanel: LinearLayout? = null
    private var speedPanelLp: WindowManager.LayoutParams? = null
    private var speedValueText: TextView? = null
    private var humanPauseChip: TextView? = null
    private var speedPanelOpen = false

    private var touchSensorView: View? = null
    private var touchSensorLp: WindowManager.LayoutParams? = null

    private val targets = ArrayList<TargetItem>(MAX_TARGETS)
    private var nextTargetIndex = 0
    private var activePulseIndex = -1

    // Human-touch detection & self-echo calibration
    private var pendingEcho = false
    private var expectedEchoUntilMs = 0L
    private var emitsOutsideForSynthetic: Boolean? = null
    private var completedSyntheticCount = 0
    private var syntheticTapSeq = 0L
    private var humanPauseUntilMs = 0L

    private var cfgReceiver: BroadcastReceiver? = null

    private val tapRunnable = Runnable { performScheduledTap() }
    private val countdownRunnable = object : Runnable {
        override fun run() {
            if (!shown || state != State.HUMAN_PAUSED) return
            val rem = humanPauseUntilMs - SystemClock.uptimeMillis()
            if (rem <= 0L) {
                resumeFromHumanPause()
            } else {
                updateBarUi()
                mainH.postDelayed(this, 100L)
            }
        }
    }
    private val clearPulseRunnable = Runnable {
        activePulseIndex = -1
        refreshTargetVisuals()
    }

    fun show() {
        if (shown || !Perms.canDrawOverlays(ctx) || wm == null) return
        shown = true
        registerConfigReceiver()
        createControlBar()
        loadTargetsFromPrefs()
        updateBarUi()
        refreshTargetVisuals()
    }

    fun applyPrefs() {
        if (!shown) return
        if (prefs.autoTapTargets().isEmpty() && targets.isEmpty()) {
            loadTargetsFromPrefs()
        }
        repositionAllViews()
        updateBarUi()
        updateSpeedPanelUi()
    }

    fun setCaptureHidden(hidden: Boolean) {
        hiddenForCapture = hidden
        val vis = if (hidden) View.GONE else View.VISIBLE
        barRoot?.visibility = vis
        speedPanel?.visibility = if (hidden || !speedPanelOpen) View.GONE else View.VISIBLE
        for (t in targets) {
            t.view.visibility = vis
        }
    }

    fun isRunning(): Boolean = state == State.RUNNING

    fun destroy() {
        if (!shown) return
        stopEngineToIdle(silent = true)
        shown = false
        mainH.removeCallbacksAndMessages(null)
        unregisterConfigReceiver()
        detachTouchSensor()
        closeSpeedPanel()
        for (t in targets) {
            safeRemoveView(t.view)
        }
        targets.clear()
        barRoot?.let { safeRemoveView(it) }
        barRoot = null
        barLp = null
        statusBadge = null
        playBtn = null
        speedChip = null
        addBtn = null
        removeBtn = null
    }

    private fun createControlBar() {
        val wMgr = wm ?: return
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xD821152B.toInt(), 0xD8121B2E.toInt()),
            ).apply {
                cornerRadius = Ui.dp(ctx, 24f).toFloat()
                setStroke(Ui.dp(ctx, 1.2f), 0x88FF9CE3.toInt())
            }
            setPadding(Ui.dp(ctx, 7f), Ui.dp(ctx, 5f), Ui.dp(ctx, 7f), Ui.dp(ctx, 5f))
            visibility = if (hiddenForCapture) View.GONE else View.VISIBLE
        }

        val grip = TextView(ctx).apply {
            text = "⋮⋮"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(0xB8C5D4E8.toInt())
            setPadding(Ui.dp(ctx, 4f), Ui.dp(ctx, 6f), Ui.dp(ctx, 4f), Ui.dp(ctx, 6f))
            contentDescription = "Geser bilah Auto Tap"
        }
        attachBarDragListener(grip)
        card.addView(grip)

        statusBadge = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setPadding(Ui.dp(ctx, 3f), 0, Ui.dp(ctx, 5f), 0)
        }
        attachBarDragListener(statusBadge!!)
        card.addView(statusBadge)

        playBtn = makeBarButton("▶", 0xFF00E699.toInt(), 0x3800E699, "Mulai atau jeda Auto Tap") {
            when (state) {
                State.IDLE -> startTapping()
                State.RUNNING, State.HUMAN_PAUSED -> {
                    stopEngineToIdle(silent = false)
                    toast("Auto Tap berhenti")
                }
            }
        }
        card.addView(playBtn, barBtnLp())

        addBtn = makeBarButton("+", 0xFF9AE0FF.toInt(), 0x26FFFFFF, "Tambah titik tap") {
            if (state != State.IDLE) stopEngineToIdle(silent = true)
            addTarget()
        }
        card.addView(addBtn, barBtnLp())

        removeBtn = makeBarButton("−", 0xFFFFB5E8.toInt(), 0x26FFFFFF, "Hapus titik terakhir") {
            if (state != State.IDLE) stopEngineToIdle(silent = true)
            removeLastTarget()
        }
        card.addView(removeBtn, barBtnLp())

        speedChip = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setTextColor(0xFFEAEFF7.toInt())
            gravity = Gravity.CENTER
            minHeight = Ui.dp(ctx, 34f)
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 4f), Ui.dp(ctx, 8f), Ui.dp(ctx, 4f))
            background = GradientDrawable().apply {
                setColor(0x28FFFFFF)
                cornerRadius = Ui.dp(ctx, 17f).toFloat()
                setStroke(Ui.dp(ctx, 0.9f), 0x48FFFFFF)
            }
            contentDescription = "Atur kecepatan jeda milidetik"
            setOnClickListener {
                if (state == State.RUNNING) {
                    stopEngineToIdle(silent = true)
                }
                toggleSpeedPanel()
            }
        }
        card.addView(speedChip, barBtnLp())

        val closeBtn = makeBarButton("×", 0xFFFF8DB8.toInt(), 0x33FF5A8A, "Tutup Auto Tap") {
            closeAndDisableFeature()
        }
        card.addView(
            closeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
        card.measure(
            View.MeasureSpec.makeMeasureSpec(sw, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(sh, View.MeasureSpec.AT_MOST),
        )
        val bw = card.measuredWidth.coerceAtLeast(Ui.dp(ctx, 200f))
        val bh = card.measuredHeight.coerceAtLeast(Ui.dp(ctx, 44f))
        val bx = (prefs.autoTapBarXf() * max(0, sw - bw)).roundToInt().coerceIn(0, max(0, sw - bw))
        val by = (prefs.autoTapBarYf() * max(0, sh - bh)).roundToInt().coerceIn(0, max(0, sh - bh))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bx
            y = by
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }

        try {
            wMgr.addView(card, lp)
            barRoot = card
            barLp = lp
        } catch (t: Throwable) {
            Dbg.d("autotap", "gagal menambah bilah auto tap: $t")
        }
    }

    private fun barBtnLp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginEnd = Ui.dp(ctx, 4f)
        }

    private fun makeBarButton(
        label: String,
        fgArgb: Int,
        bgArgb: Int,
        desc: String,
        onClick: () -> Unit,
    ): TextView = TextView(ctx).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(fgArgb)
        gravity = Gravity.CENTER
        minWidth = Ui.dp(ctx, 34f)
        minHeight = Ui.dp(ctx, 34f)
        setPadding(Ui.dp(ctx, 6f), Ui.dp(ctx, 3f), Ui.dp(ctx, 6f), Ui.dp(ctx, 3f))
        background = GradientDrawable().apply {
            setColor(bgArgb)
            cornerRadius = Ui.dp(ctx, 17f).toFloat()
            setStroke(Ui.dp(ctx, 0.9f), Color.argb(115, Color.red(fgArgb), Color.green(fgArgb), Color.blue(fgArgb)))
        }
        contentDescription = desc
        setOnClickListener { onClick() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBarDragListener(target: View) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        target.setOnTouchListener { _, e ->
            val lp = barLp ?: return@setOnTouchListener false
            val bar = barRoot ?: return@setOnTouchListener false
            val wMgr = wm ?: return@setOnTouchListener false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (state != State.IDLE) {
                        stopEngineToIdle(silent = true)
                    }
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
                        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                        val bw = bar.width.coerceAtLeast(Ui.dp(ctx, 200f))
                        val bh = bar.height.coerceAtLeast(Ui.dp(ctx, 44f))
                        lp.x = (startX + dx.roundToInt()).coerceIn(0, max(0, sw - bw))
                        lp.y = (startY + dy.roundToInt()).coerceIn(0, max(0, sh - bh))
                        safeUpdateView(bar, lp)
                        repositionSpeedPanel()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                        val bw = bar.width.coerceAtLeast(Ui.dp(ctx, 200f))
                        val bh = bar.height.coerceAtLeast(Ui.dp(ctx, 44f))
                        val xf = lp.x / max(1, sw - bw).toFloat()
                        val yf = lp.y / max(1, sh - bh).toFloat()
                        prefs.setAutoTapBarPos(xf, yf)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleSpeedPanel() {
        if (speedPanelOpen) closeSpeedPanel() else openSpeedPanel()
    }

    private fun openSpeedPanel() {
        if (speedPanelOpen || wm == null || hiddenForCapture) return
        val wMgr = wm
        speedPanelOpen = true

        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xE81C1327.toInt(), 0xE8111B2E.toInt()),
            ).apply {
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setStroke(Ui.dp(ctx, 1.1f), 0x807FD0FF.toInt())
            }
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 10f), Ui.dp(ctx, 12f), Ui.dp(ctx, 10f))
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = Ui.text(ctx, "Jeda Tap (ms)", 11.5f, Ui.WHITE, Typeface.DEFAULT_BOLD)
        headerRow.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        speedValueText = Ui.text(ctx, "${prefs.autoTapIntervalMs()} ms", 12f, 0xFF7FD0FF.toInt(), Typeface.DEFAULT_BOLD).apply {
            fontFeatureSettings = "tnum"
        }
        headerRow.addView(speedValueText)
        box.addView(headerRow)

        // Fine stepper row: -50, -10, +10, +50
        val stepRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, Ui.dp(ctx, 8f), 0, Ui.dp(ctx, 6f))
        }
        val deltas = listOf(-50, -10, 10, 50)
        for ((i, d) in deltas.withIndex()) {
            val lbl = if (d > 0) "+$d" else "$d"
            val chip = smallChip(lbl) { adjustInterval(prefs.autoTapIntervalMs() + d) }
            stepRow.addView(
                chip,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < deltas.lastIndex) marginEnd = Ui.dp(ctx, 5f)
                },
            )
        }
        box.addView(stepRow)

        // Preset row: 25, 50, 100, 200, 500, 1000 ms
        val presetRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, Ui.dp(ctx, 8f))
        }
        val presets = listOf(25, 50, 100, 200, 500, 1000)
        for ((i, pMs) in presets.withIndex()) {
            val txt = if (pMs >= 1000) "1s" else "${pMs}"
            val chip = smallChip(txt) { adjustInterval(pMs) }
            presetRow.addView(
                chip,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < presets.lastIndex) marginEnd = Ui.dp(ctx, 4f)
                },
            )
        }
        box.addView(presetRow)

        humanPauseChip = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = Ui.dp(ctx, 32f)
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 5f), Ui.dp(ctx, 8f), Ui.dp(ctx, 5f))
            setOnClickListener {
                val next = !prefs.autoTapHumanPauseEnabled()
                prefs.setAutoTapHumanPauseEnabled(next)
                updateSpeedPanelUi()
            }
        }
        box.addView(
            humanPauseChip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )

        val seqNote = Ui.text(
            ctx,
            "Urut otomatis: 1 → ${targets.size.coerceAtLeast(1)} → 1 (maks 20 titik). Tahan titik untuk hapus.",
            9.5f,
            Ui.MIST,
            Ui.REGULAR,
        ).apply {
            setPadding(0, Ui.dp(ctx, 6f), 0, 0)
        }
        box.addView(seqNote)

        val lp = WindowManager.LayoutParams(
            Ui.dp(ctx, 250f),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }

        speedPanel = box
        speedPanelLp = lp
        updateSpeedPanelUi()
        computeSpeedPanelPosition(box, lp)
        try {
            wMgr.addView(box, lp)
        } catch (_: Throwable) {
            speedPanelOpen = false
            speedPanel = null
            speedPanelLp = null
        }
    }

    private fun closeSpeedPanel() {
        speedPanelOpen = false
        speedPanel?.let { safeRemoveView(it) }
        speedPanel = null
        speedPanelLp = null
        speedValueText = null
        humanPauseChip = null
    }

    private fun smallChip(label: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        fontFeatureSettings = "tnum"
        setTextColor(0xFFEAF2FC.toInt())
        gravity = Gravity.CENTER
        minHeight = Ui.dp(ctx, 30f)
        setPadding(Ui.dp(ctx, 4f), Ui.dp(ctx, 4f), Ui.dp(ctx, 4f), Ui.dp(ctx, 4f))
        background = GradientDrawable().apply {
            setColor(0x28FFFFFF)
            cornerRadius = Ui.dp(ctx, 10f).toFloat()
            setStroke(Ui.dp(ctx, 0.8f), 0x44FFFFFF)
        }
        setOnClickListener { onClick() }
    }

    private fun adjustInterval(newMs: Int) {
        val clamped = newMs.coerceIn(15, 10000)
        prefs.setAutoTapIntervalMs(clamped)
        updateBarUi()
        updateSpeedPanelUi()
    }

    private fun updateSpeedPanelUi() {
        speedValueText?.text = "${prefs.autoTapIntervalMs()} ms"
        val chip = humanPauseChip ?: return
        val on = prefs.autoTapHumanPauseEnabled()
        val secStr = String.format(Locale.US, "%.1f", prefs.autoTapHumanPauseMs() / 1000f)
        chip.text = if (on) {
            "Auto-Stop saat disentuh: ON (${secStr}d)"
        } else {
            "Auto-Stop saat disentuh: OFF"
        }
        chip.setTextColor(if (on) 0xFFFFE6FA.toInt() else 0xFFB8C4D4.toInt())
        chip.background = GradientDrawable().apply {
            setColor(if (on) 0x44FF8CD8 else 0x22FFFFFF)
            cornerRadius = Ui.dp(ctx, 11f).toFloat()
            setStroke(Ui.dp(ctx, 1f), if (on) 0xAAFF9CE3.toInt() else 0x44FFFFFF)
        }
    }

    private fun computeSpeedPanelPosition(box: View, lp: WindowManager.LayoutParams) {
        val wMgr = wm ?: return
        val bLp = barLp ?: return
        val bar = barRoot
        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
        box.measure(
            View.MeasureSpec.makeMeasureSpec(Ui.dp(ctx, 250f), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(sh, View.MeasureSpec.AT_MOST),
        )
        val pw = Ui.dp(ctx, 250f)
        val ph = box.measuredHeight.coerceAtLeast(Ui.dp(ctx, 140f))
        val bh = (bar?.height ?: Ui.dp(ctx, 46f)).coerceAtLeast(Ui.dp(ctx, 42f))
        val gap = Ui.dp(ctx, 6f)
        lp.x = bLp.x.coerceIn(Ui.dp(ctx, 6f), max(Ui.dp(ctx, 6f), sw - pw - Ui.dp(ctx, 6f)))
        lp.y = if (bLp.y + bh + gap + ph <= sh - Ui.dp(ctx, 12f)) {
            bLp.y + bh + gap
        } else {
            (bLp.y - ph - gap).coerceAtLeast(Ui.dp(ctx, 12f))
        }
    }

    private fun repositionSpeedPanel() {
        val box = speedPanel ?: return
        val lp = speedPanelLp ?: return
        computeSpeedPanelPosition(box, lp)
        safeUpdateView(box, lp)
    }

    // ---- Target Dots (1..20 sequential) ----

    private fun loadTargetsFromPrefs() {
        for (t in targets) safeRemoveView(t.view)
        targets.clear()
        val saved = prefs.autoTapTargets()
        if (saved.isEmpty()) {
            spawnTargetView(0.50f, 0.50f)
            saveTargetsToPrefs()
        } else {
            for ((xf, yf) in saved.take(MAX_TARGETS)) {
                spawnTargetView(xf, yf)
            }
        }
        renumberTargets()
    }

    private fun addTarget() {
        if (targets.size >= MAX_TARGETS) {
            toast("Maksimal $MAX_TARGETS titik tap")
            return
        }
        val idx = targets.size
        // Clean spiral placement around center so targets don't pile directly over each other
        val angle = idx * (2.0 * PI / 7.0)
        val radius = 0.08f + (idx / 7) * 0.075f
        val xf = (0.50f + (cos(angle) * radius).toFloat()).coerceIn(0.08f, 0.92f)
        val yf = (0.50f + (sin(angle) * radius).toFloat()).coerceIn(0.10f, 0.88f)
        spawnTargetView(xf, yf)
        renumberTargets()
        saveTargetsToPrefs()
        updateBarUi()
        refreshTargetVisuals()
    }

    private fun removeLastTarget() {
        if (targets.size <= 1) {
            toast("Minimal 1 titik, tekan × untuk menutup")
            return
        }
        val removed = targets.removeAt(targets.lastIndex)
        safeRemoveView(removed.view)
        if (nextTargetIndex >= targets.size) nextTargetIndex = 0
        renumberTargets()
        saveTargetsToPrefs()
        updateBarUi()
        refreshTargetVisuals()
    }

    private fun removeTargetAt(index: Int) {
        if (index !in targets.indices) return
        if (targets.size <= 1) {
            toast("Minimal 1 titik, tekan × untuk menutup")
            return
        }
        val removed = targets.removeAt(index)
        safeRemoveView(removed.view)
        if (nextTargetIndex >= targets.size) nextTargetIndex = 0
        renumberTargets()
        saveTargetsToPrefs()
        updateBarUi()
        refreshTargetVisuals()
        toast("Titik dihapus (sisa ${targets.size})")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun spawnTargetView(xf: Float, yf: Float) {
        val wMgr = wm ?: return
        val sizePx = Ui.dp(ctx, TARGET_SIZE_DP)
        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
        val cx = (xf * sw).roundToInt()
        val cy = (yf * sh).roundToInt()
        val x = (cx - sizePx / 2).coerceIn(0, max(0, sw - sizePx))
        val y = (cy - sizePx / 2).coerceIn(0, max(0, sh - sizePx))

        val view = TargetDotView(ctx).apply {
            visibility = if (hiddenForCapture) View.GONE else View.VISIBLE
        }
        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }

        val item = TargetItem(xf, yf, view, lp)
        attachTargetTouchListener(item)

        try {
            wMgr.addView(view, lp)
            targets.add(item)
        } catch (t: Throwable) {
            Dbg.d("autotap", "gagal menambah titik tap: $t")
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTargetTouchListener(item: TargetItem) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longFired = false
        val longRunnable = Runnable {
            if (!moved && state == State.IDLE) {
                longFired = true
                item.view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val idx = targets.indexOf(item)
                if (idx >= 0) removeTargetAt(idx)
            }
        }

        item.view.setOnTouchListener { _, e ->
            if (state != State.IDLE) return@setOnTouchListener false
            val wMgr = wm ?: return@setOnTouchListener false
            val sizePx = item.lp.width
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = item.lp.x
                    startY = item.lp.y
                    moved = false
                    longFired = false
                    mainH.postDelayed(longRunnable, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                        moved = true
                        mainH.removeCallbacks(longRunnable)
                    }
                    if (moved) {
                        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                        item.lp.x = (startX + dx.roundToInt()).coerceIn(0, max(0, sw - sizePx))
                        item.lp.y = (startY + dy.roundToInt()).coerceIn(0, max(0, sh - sizePx))
                        safeUpdateView(item.view, item.lp)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainH.removeCallbacks(longRunnable)
                    if (longFired) return@setOnTouchListener true
                    if (moved) {
                        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
                        item.xf = ((item.lp.x + sizePx / 2f) / max(1, sw).toFloat()).coerceIn(0.03f, 0.97f)
                        item.yf = ((item.lp.y + sizePx / 2f) / max(1, sh).toFloat()).coerceIn(0.04f, 0.96f)
                        saveTargetsToPrefs()
                    } else {
                        val num = targets.indexOf(item) + 1
                        if (num > 0) {
                            toast("Titik #$num · Geser untuk atur posisi, tahan untuk hapus")
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainH.removeCallbacks(longRunnable)
                    true
                }
                else -> false
            }
        }
    }

    private fun renumberTargets() {
        for (i in targets.indices) {
            targets[i].view.number = i + 1
            targets[i].view.contentDescription = "Titik tap ${i + 1}"
            targets[i].view.invalidate()
        }
    }

    private fun saveTargetsToPrefs() {
        prefs.setAutoTapTargets(targets.map { it.xf to it.yf })
    }

    private fun setTargetsPassThrough(passThrough: Boolean) {
        for (t in targets) {
            val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            val nextFlags = if (passThrough) {
                baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            } else {
                baseFlags
            }
            if (t.lp.flags != nextFlags) {
                t.lp.flags = nextFlags
                safeUpdateView(t.view, t.lp)
            }
        }
    }

    private fun refreshTargetVisuals() {
        for (i in targets.indices) {
            val v = targets[i].view
            v.visualState = when {
                state == State.HUMAN_PAUSED -> TargetDotView.VISUAL_PAUSED
                state == State.RUNNING && i == activePulseIndex -> TargetDotView.VISUAL_FIRING
                state == State.RUNNING -> TargetDotView.VISUAL_RUNNING
                else -> TargetDotView.VISUAL_IDLE
            }
            v.invalidate()
        }
    }

    // ---- Tapping State Machine & 2s Human Touch Protection ----

    private fun startTapping() {
        if (!Perms.accessibilityEnabled(ctx) || WakanaAccessibilityService.instance == null) {
            toast("Aktifkan Aksesibilitas Wakana dulu untuk Auto Tap")
            Perms.launch(ctx, Perms.accessibilitySettings())
            return
        }
        if (targets.isEmpty()) {
            addTarget()
        }
        closeSpeedPanel()
        runGen++
        state = State.RUNNING
        nextTargetIndex = 0
        activePulseIndex = -1
        pendingEcho = false
        completedSyntheticCount = 0
        setTargetsPassThrough(true)
        attachTouchSensorIfNeeded()
        updateBarUi()
        refreshTargetVisuals()
        // Short grace period so user's finger lifts cleanly off Play before tap #1
        mainH.removeCallbacks(tapRunnable)
        mainH.postDelayed(tapRunnable, START_GRACE_MS)
    }

    private fun stopEngineToIdle(silent: Boolean) {
        runGen++
        state = State.IDLE
        activePulseIndex = -1
        pendingEcho = false
        mainH.removeCallbacks(tapRunnable)
        mainH.removeCallbacks(countdownRunnable)
        mainH.removeCallbacks(clearPulseRunnable)
        detachTouchSensor()
        setTargetsPassThrough(false)
        updateBarUi()
        refreshTargetVisuals()
        if (!silent) {
            barRoot?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    private fun triggerHumanPause() {
        if (state == State.IDLE || !prefs.autoTapHumanPauseEnabled()) return
        val now = SystemClock.uptimeMillis()
        humanPauseUntilMs = now + prefs.autoTapHumanPauseMs()
        if (state == State.HUMAN_PAUSED) return

        runGen++
        state = State.HUMAN_PAUSED
        activePulseIndex = -1
        pendingEcho = false
        mainH.removeCallbacks(tapRunnable)
        mainH.removeCallbacks(clearPulseRunnable)
        updateBarUi()
        refreshTargetVisuals()
        mainH.removeCallbacks(countdownRunnable)
        mainH.postDelayed(countdownRunnable, 100L)
    }

    private fun resumeFromHumanPause() {
        if (!shown || state != State.HUMAN_PAUSED) return
        if (WakanaAccessibilityService.instance == null) {
            stopEngineToIdle(silent = true)
            toast("Aksesibilitas terputus, Auto Tap berhenti")
            return
        }
        state = State.RUNNING
        activePulseIndex = -1
        pendingEcho = false
        updateBarUi()
        refreshTargetVisuals()
        mainH.removeCallbacks(tapRunnable)
        mainH.post(tapRunnable)
    }

    private fun performScheduledTap() {
        if (!shown || state != State.RUNNING) return
        val wMgr = wm ?: return
        if (targets.isEmpty()) {
            stopEngineToIdle(silent = true)
            return
        }
        if (WakanaAccessibilityService.instance == null) {
            stopEngineToIdle(silent = true)
            toast("Aktifkan Aksesibilitas Wakana untuk Auto Tap")
            return
        }

        val idx = nextTargetIndex.coerceIn(0, targets.lastIndex)
        nextTargetIndex = (idx + 1) % targets.size
        val item = targets[idx]

        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)
        val loc = IntArray(2)
        item.view.getLocationOnScreen(loc)
        val rawX = if (item.view.isAttachedToWindow && item.view.width > 0) {
            loc[0] + item.view.width / 2f
        } else {
            item.xf * sw
        }
        val rawY = if (item.view.isAttachedToWindow && item.view.height > 0) {
            loc[1] + item.view.height / 2f
        } else {
            item.yf * sh
        }
        val tapX = rawX.coerceIn(1f, max(2f, sw - 2f))
        val tapY = rawY.coerceIn(1f, max(2f, sh - 2f))

        val intervalMs = prefs.autoTapIntervalMs()
        val holdMs = if (intervalMs < 35) 12L else 18L
        val myGen = runGen
        val mySeq = ++syntheticTapSeq
        val now = SystemClock.uptimeMillis()

        pendingEcho = true
        expectedEchoUntilMs = now + holdMs + 45L

        activePulseIndex = idx
        refreshTargetVisuals()
        updateBarUi()
        mainH.removeCallbacks(clearPulseRunnable)
        mainH.postDelayed(clearPulseRunnable, minOf(120L, maxOf(45L, intervalMs.toLong() / 2L)))

        val dispatched = WakanaAccessibilityService.dispatchTapAt(
            x = tapX,
            y = tapY,
            holdMs = holdMs,
            onCompleted = {
                if (myGen != runGen || state != State.RUNNING) return@dispatchTapAt
                val doneSeq = mySeq
                completedSyntheticCount++
                mainH.postDelayed(
                    {
                        if (syntheticTapSeq == doneSeq && pendingEcho && completedSyntheticCount >= 2 && emitsOutsideForSynthetic == null) {
                            emitsOutsideForSynthetic = false
                            pendingEcho = false
                        }
                    },
                    18L,
                )
                mainH.removeCallbacks(tapRunnable)
                mainH.postDelayed(tapRunnable, prefs.autoTapIntervalMs().toLong())
            },
            onCancelled = {
                if (myGen != runGen || state != State.RUNNING) return@dispatchTapAt
                if (prefs.autoTapHumanPauseEnabled()) {
                    triggerHumanPause()
                } else {
                    mainH.removeCallbacks(tapRunnable)
                    mainH.postDelayed(tapRunnable, prefs.autoTapIntervalMs().toLong())
                }
            },
        )

        if (!dispatched) {
            pendingEcho = false
            mainH.removeCallbacks(tapRunnable)
            mainH.postDelayed(tapRunnable, maxOf(intervalMs.toLong(), 80L))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchSensorIfNeeded() {
        if (touchSensorView != null || wm == null) return
        val sensor = View(ctx).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE && prefs.autoTapHumanPauseEnabled()) {
                    val now = SystemClock.uptimeMillis()
                    if (state == State.HUMAN_PAUSED) {
                        // Keep resetting the 2s cooldown as long as human keeps interacting
                        humanPauseUntilMs = now + prefs.autoTapHumanPauseMs()
                    } else if (state == State.RUNNING) {
                        val isExpectedSelfEcho = pendingEcho &&
                            now <= expectedEchoUntilMs &&
                            (emitsOutsideForSynthetic != false)
                        if (isExpectedSelfEcho) {
                            pendingEcho = false
                            emitsOutsideForSynthetic = true
                        } else {
                            triggerHumanPause()
                        }
                    }
                }
                false
            }
        }
        val lp = WindowManager.LayoutParams(
            1,
            1,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }
        try {
            wm.addView(sensor, lp)
            touchSensorView = sensor
            touchSensorLp = lp
        } catch (t: Throwable) {
            Dbg.d("autotap", "gagal menambah sensor sentuhan: $t")
        }
    }

    private fun detachTouchSensor() {
        touchSensorView?.let { safeRemoveView(it) }
        touchSensorView = null
        touchSensorLp = null
    }

    private fun updateBarUi() {
        val total = targets.size
        val badge = statusBadge
        val pBtn = playBtn
        val sChip = speedChip
        val aBtn = addBtn
        val rBtn = removeBtn

        when (state) {
            State.IDLE -> {
                badge?.text = "$total/$MAX_TARGETS"
                badge?.setTextColor(0xFFC8D6EA.toInt())
                pBtn?.text = "▶"
                pBtn?.setTextColor(0xFF00E699.toInt())
                pBtn?.background = GradientDrawable().apply {
                    setColor(0x3800E699)
                    cornerRadius = Ui.dp(ctx, 17f).toFloat()
                    setStroke(Ui.dp(ctx, 0.9f), 0x7800E699)
                }
            }
            State.RUNNING -> {
                val cur = if (activePulseIndex >= 0) activePulseIndex + 1 else (nextTargetIndex + 1).coerceAtMost(max(1, total))
                badge?.text = "$cur/$total"
                badge?.setTextColor(0xFF7FD0FF.toInt())
                pBtn?.text = "❚❚"
                pBtn?.setTextColor(0xFFFF82B8.toInt())
                pBtn?.background = GradientDrawable().apply {
                    setColor(0x44FF5A8A)
                    cornerRadius = Ui.dp(ctx, 17f).toFloat()
                    setStroke(Ui.dp(ctx, 0.9f), 0x99FF82B8.toInt())
                }
            }
            State.HUMAN_PAUSED -> {
                val remSec = ((humanPauseUntilMs - SystemClock.uptimeMillis()).coerceAtLeast(0L) / 100f).roundToInt() / 10f
                badge?.text = String.format(Locale.US, "%.1fd", remSec)
                badge?.setTextColor(0xFFFFCA3A.toInt())
                pBtn?.text = "■"
                pBtn?.setTextColor(0xFFFFCA3A.toInt())
                pBtn?.background = GradientDrawable().apply {
                    setColor(0x44FFCA3A)
                    cornerRadius = Ui.dp(ctx, 17f).toFloat()
                    setStroke(Ui.dp(ctx, 1f), 0xAAFFCA3A.toInt())
                }
            }
        }

        sChip?.text = "${prefs.autoTapIntervalMs()}ms"
        aBtn?.alpha = if (total >= MAX_TARGETS) 0.4f else 1f
        rBtn?.alpha = if (total <= 1) 0.4f else 1f
    }

    private fun closeAndDisableFeature() {
        stopEngineToIdle(silent = true)
        prefs.setAutoTapEnabled(false)
        OverlayService.syncOrStop(ctx)
        toast("Auto Tap dimatikan")
    }

    private fun repositionAllViews() {
        val wMgr = wm ?: return
        val (sw, sh) = CutoutDetector.readDisplayBounds(ctx, wMgr)

        val bar = barRoot
        val bLp = barLp
        if (bar != null && bLp != null) {
            val bw = bar.width.coerceAtLeast(Ui.dp(ctx, 200f))
            val bh = bar.height.coerceAtLeast(Ui.dp(ctx, 44f))
            bLp.x = (prefs.autoTapBarXf() * max(0, sw - bw)).roundToInt().coerceIn(0, max(0, sw - bw))
            bLp.y = (prefs.autoTapBarYf() * max(0, sh - bh)).roundToInt().coerceIn(0, max(0, sh - bh))
            safeUpdateView(bar, bLp)
        }
        repositionSpeedPanel()

        for (t in targets) {
            val sizePx = t.lp.width
            val cx = (t.xf * sw).roundToInt()
            val cy = (t.yf * sh).roundToInt()
            t.lp.x = (cx - sizePx / 2).coerceIn(0, max(0, sw - sizePx))
            t.lp.y = (cy - sizePx / 2).coerceIn(0, max(0, sh - sizePx))
            safeUpdateView(t.view, t.lp)
        }
    }

    private fun registerConfigReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                mainH.post {
                    if (shown) repositionAllViews()
                }
            }
        }
        cfgReceiver = r
        try {
            ContextCompat.registerReceiver(
                ctx,
                r,
                IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        } catch (_: Throwable) {
            cfgReceiver = null
        }
    }

    private fun unregisterConfigReceiver() {
        cfgReceiver?.let {
            try {
                ctx.unregisterReceiver(it)
            } catch (_: Throwable) {
            }
        }
        cfgReceiver = null
    }

    private fun safeUpdateView(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm?.updateViewLayout(v, lp)
        } catch (_: Throwable) {
        }
    }

    private fun safeRemoveView(v: View) {
        try {
            wm?.removeViewImmediate(v)
        } catch (_: Throwable) {
        }
    }

    private fun toast(msg: String) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private class TargetDotView(context: Context) : View(context) {
        var number: Int = 1
        var visualState: Int = VISUAL_IDLE

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            textAlign = Paint.Align.CENTER
        }

        private var lastSize = -1f
        private var lastVisual = -1

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w / 2f
            val cy = h / 2f
            val radius = minOf(dp(18.5f), (minOf(w, h) / 2f) - dp(2f))
            if (radius <= 2f) return

            if (lastSize != w || lastVisual != visualState) {
                lastSize = w
                lastVisual = visualState
                val (c1, c2) = when (visualState) {
                    VISUAL_FIRING -> intArrayOf(0xE8FF72C6.toInt(), 0xE842D4FF.toInt())
                    VISUAL_RUNNING -> intArrayOf(0xB4193556.toInt(), 0xB4421A4A.toInt())
                    VISUAL_PAUSED -> intArrayOf(0xC8543B0F.toInt(), 0xC83A280A.toInt())
                    else -> intArrayOf(0xC84D1B49.toInt(), 0xC814345A.toInt())
                }
                fillPaint.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
            }

            canvas.drawCircle(cx, cy, radius, fillPaint)

            ringPaint.strokeWidth = dp(if (visualState == VISUAL_FIRING) 2.6f else 1.8f)
            ringPaint.color = when (visualState) {
                VISUAL_FIRING -> 0xFFFFFFFF.toInt()
                VISUAL_RUNNING -> 0xCC7FD0FF.toInt()
                VISUAL_PAUSED -> 0xEEFFCA3A.toInt()
                else -> 0xE0FF9CE3.toInt()
            }
            canvas.drawCircle(cx, cy, radius - ringPaint.strokeWidth / 2f, ringPaint)

            // Center precision dot
            crossPaint.color = if (visualState == VISUAL_FIRING) 0xFFFFFFFF.toInt() else 0xAAFFE6FA.toInt()
            canvas.drawCircle(cx, cy + radius * 0.56f, dp(1.5f), crossPaint)

            textPaint.textSize = dp(13f)
            textPaint.color = 0xFFFFFFFF.toInt()
            val fm = textPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f - dp(1f)
            canvas.drawText(number.toString(), cx, baseline, textPaint)
        }

        private fun dp(v: Float): Float = v * resources.displayMetrics.density

        companion object {
            const val VISUAL_IDLE = 0
            const val VISUAL_RUNNING = 1
            const val VISUAL_FIRING = 2
            const val VISUAL_PAUSED = 3
        }
    }

    companion object {
        const val MAX_TARGETS = 20
        private const val TARGET_SIZE_DP = 48f
        private const val START_GRACE_MS = 180L
    }
}
