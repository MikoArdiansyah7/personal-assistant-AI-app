package com.wakanakinme.aiservise.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.FeatureRegistry
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Owns the two overlay windows: the small ball and (only while open) the compact menu.
 */
class OverlayController(private val ctx: Context) : MenuHost, FpsRepository.Listener {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = Prefs.get(ctx)
    private val main = Handler(Looper.getMainLooper())
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var bubble: FpsBubbleView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var menuRoot: FrameLayout? = null
    private var menuHandle: OverlayMenu.Handle? = null
    private var screenW = 0
    private var screenH = 0
    private var shown = false
    private var hidden = false
    @Volatile
    private var hiddenForCapture = false
    private var cfgReceiver: BroadcastReceiver? = null
    private var batReceiver: BroadcastReceiver? = null
    private var battPct = -1
    private var battTemp = Float.NaN
    private var battCharging = false
    private var snapAnim: ValueAnimator? = null

    private var tDownX = 0f
    private var tDownY = 0f
    private var tStartX = 0
    private var tStartY = 0
    private var tMoved = false
    private var tLongFired = false
    private var tSecondTap = false
    private var singleScheduled = false

    private var wasRecording = false
    @Volatile
    private var hiddenForRec = false
    private val recListener = Runnable { applyRecording() }

    private val longPressTask = Runnable {
        if (!tMoved) {
            tLongFired = true
            doGesture(prefs.gestureLong())
        }
    }

    private val singleTapTask = Runnable {
        singleScheduled = false
        toggleMenu()
    }

    private fun applyRecording() {
        val rec = RecorderService.running
        if (rec && !wasRecording && hidden && prefs.showOverlayOnRecord()) {
            OverlayService.setHiddenFromUi(false)
        }
        wasRecording = rec
        syncBubbleForRec(rec)
        bubble?.setRecording(rec)
    }

    private fun syncBubbleForRec(rec: Boolean) {
        val hideRec = rec && !prefs.showOverlayOnRecord()
        if (hideRec) {
            hiddenForRec = true
            closeMenu(false)
            removeBubble()
        } else if (hiddenForRec) {
            hiddenForRec = false
            if (shown && !hidden) addBubble()
        }
    }

    fun show() {
        if (shown) return
        shown = true
        RecorderService.addListener(recListener)
        readMetrics()
        registerConfigReceiver()
        registerBatteryReceiver()
        FpsRepository.addListener(this)
        hiddenForRec = RecorderService.running && !prefs.showOverlayOnRecord()
        if (!hidden && !hiddenForRec) addBubble()
    }

    fun setHidden(h: Boolean) {
        if (hidden == h) return
        hidden = h
        if (!shown) return
        if (h) {
            cancelGestureTasks()
            closeMenu(false)
            removeBubble()
        } else {
            addBubble()
        }
    }

    fun setCaptureHidden(h: Boolean) {
        if (hiddenForCapture == h) return
        hiddenForCapture = h
        if (!shown) return
        val vis = if (h) View.GONE else View.VISIBLE
        if (bubble != null && !hidden && !hiddenForRec) {
            bubble?.visibility = vis
        }
        menuRoot?.visibility = vis
    }

    fun isHidden(): Boolean = hidden

    fun destroy() {
        cancelGestureTasks()
        closeMenu(false)
        removeBubble()
        FpsRepository.removeListener(this)
        RecorderService.removeListener(recListener)
        cfgReceiver?.let {
            try {
                ctx.unregisterReceiver(it)
            } catch (_: Throwable) {
            }
            cfgReceiver = null
        }
        batReceiver?.let {
            try {
                ctx.unregisterReceiver(it)
            } catch (_: Throwable) {
            }
            batReceiver = null
        }
        shown = false
    }

    fun applyPrefs() {
        syncBubbleForRec(RecorderService.running)
        val b = bubble ?: return
        val lp = bubbleLp ?: return
        styleBubble()
        b.setRing(prefs.ringEnabled(), prefs.tempLimit().toFloat())
        val prevW = lp.width
        val prevH = lp.height
        val prevX = lp.x
        val prevY = lp.y
        val size = sizePx()
        lp.width = size
        lp.height = size
        readMetrics()
        placeFromPrefs()
        if (lp.width != prevW || lp.height != prevH || lp.x != prevX || lp.y != prevY) {
            safeUpdate(b, lp)
        }
    }

    private fun cancelGestureTasks() {
        main.removeCallbacks(longPressTask)
        main.removeCallbacks(singleTapTask)
        singleScheduled = false
    }

    private fun sizePx(): Int = Ui.dp(ctx, prefs.bubbleSizeDp().coerceIn(32, 110).toFloat())

    private fun readMetrics() {
        val (w, h) = CutoutDetector.readDisplayBounds(ctx, wm)
        screenW = w
        screenH = h
    }

    private fun statusBarPx(): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else Ui.dp(ctx, 24f)
    }

    private fun styleBubble() {
        val b = bubble ?: return
        b.setStyle(prefs.bubbleTheme(), prefs.showFpsNumber(), prefs.hideNumberWhenUnavailable())
        b.alpha = (prefs.bubbleOpacity() / 100f).coerceIn(0.2f, 1f)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        if (bubble != null || hidden || hiddenForRec) return
        readMetrics()
        val v = FpsBubbleView(ctx)
        val size = sizePx()
        val lp = WindowManager.LayoutParams(
            size,
            size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.RGBA_8888
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }
        bubble = v
        bubbleLp = lp
        styleBubble()
        v.setRecording(RecorderService.running)
        v.setRing(prefs.ringEnabled(), prefs.tempLimit().toFloat())
        if (battPct >= 0) v.setBattery(battPct, battTemp, battCharging)
        placeFromPrefs()
        v.setOnTouchListener(touch)
        v.visibility = if (hiddenForCapture) View.GONE else View.VISIBLE
        try {
            wm.addView(v, lp)
            v.setState(FpsRepository.get())
        } catch (t: Throwable) {
            Dbg.d("overlay", "gagal menambah bola: $t")
            bubble = null
        }
    }

    private fun removeBubble() {
        snapAnim?.cancel()
        val v = bubble
        bubble = null
        if (v != null) {
            try {
                wm.removeView(v)
            } catch (_: Throwable) {
            }
        }
    }

    private fun placeFromPrefs() {
        val lp = bubbleLp ?: return
        val size = lp.width
        lp.x = clampX((prefs.bubbleXf() * max(0, screenW - size)).roundToInt())
        lp.y = clampY((prefs.bubbleYf() * max(0, screenH - size)).roundToInt())
    }

    private fun clampX(x: Int): Int {
        val w = bubbleLp?.width ?: 0
        return x.coerceIn(0, max(0, screenW - w))
    }

    private fun clampY(y: Int): Int {
        val h = bubbleLp?.height ?: 0
        return y.coerceIn(0, max(0, screenH - h))
    }

    private fun safeUpdate(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (_: Throwable) {
        }
    }

    private fun savePos() {
        val lp = bubbleLp ?: return
        val size = lp.width
        val xf = lp.x / max(1, screenW - size).toFloat()
        val yf = lp.y / max(1, screenH - size).toFloat()
        prefs.setBubblePos(xf.coerceIn(0f, 1f), yf.coerceIn(0f, 1f))
    }

    private fun finishDrag() {
        val lp = bubbleLp
        if (!prefs.snapToEdge() || bubble == null || lp == null) {
            savePos()
            return
        }
        val size = lp.width
        val target = if (lp.x + size / 2 < screenW / 2) 0 else max(0, screenW - size)
        snapAnim?.cancel()
        snapAnim = ValueAnimator.ofInt(lp.x, target).apply {
            duration = 180
            addUpdateListener { a ->
                val b = bubble ?: return@addUpdateListener
                val blp = bubbleLp ?: return@addUpdateListener
                blp.x = a.animatedValue as Int
                safeUpdate(b, blp)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    savePos()
                }
            })
            start()
        }
    }

    private fun doGesture(action: Int) {
        if (action == 0) {
            toggleMenu()
            return
        }
        bubble?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        var delay = 60L
        if (action == WakanaAccessibilityService.SCREENSHOT) {
            if (!prefs.showOverlayOnShot()) OverlayService.hideOverlaysBriefly(1600)
            delay = 500L
        }
        if ((action == WakanaAccessibilityService.SCREENSHOT || action == WakanaAccessibilityService.LOCK_SCREEN) &&
            Build.VERSION.SDK_INT < 28
        ) {
            toast("Fitur ini butuh Android 9 ke atas")
            return
        }
        main.postDelayed({
            if (action == WakanaAccessibilityService.RECENTS && prefs.iosRecentsEnabled()) {
                com.wakanakinme.aiservise.launcher.IosRecentsActivity.launch(ctx)
            } else if (!WakanaAccessibilityService.perform(action)) {
                toast("Layanan aksesibilitas belum aktif")
            }
        }, delay)
    }

    @SuppressLint("ClickableViewAccessibility")
    private val touch = View.OnTouchListener { _, e ->
        val lp = bubbleLp ?: return@OnTouchListener false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                snapAnim?.cancel()
                tDownX = e.rawX
                tDownY = e.rawY
                tStartX = lp.x
                tStartY = lp.y
                tMoved = false
                tLongFired = false
                tSecondTap = false
                if (singleScheduled) {
                    main.removeCallbacks(singleTapTask)
                    singleScheduled = false
                    tSecondTap = true
                }
                if (!tSecondTap && prefs.gestureLong() != 0) {
                    main.postDelayed(longPressTask, LONG_PRESS_MS)
                }
                true
            }
            MotionEvent.ACTION_MOVE -> {
                if (tLongFired) return@OnTouchListener true
                val dx = e.rawX - tDownX
                val dy = e.rawY - tDownY
                if (!tMoved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                    tMoved = true
                    main.removeCallbacks(longPressTask)
                }
                if (tMoved) {
                    lp.x = clampX(tStartX + dx.roundToInt())
                    lp.y = clampY(tStartY + dy.roundToInt())
                    bubble?.let { safeUpdate(it, lp) }
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                main.removeCallbacks(longPressTask)
                if (tLongFired) return@OnTouchListener true
                if (tMoved) {
                    finishDrag()
                    return@OnTouchListener true
                }
                if (tSecondTap) {
                    tSecondTap = false
                    doGesture(prefs.gestureDouble())
                    return@OnTouchListener true
                }
                if (prefs.gestureDouble() != 0) {
                    singleScheduled = true
                    main.postDelayed(singleTapTask, DOUBLE_TAP_MS)
                } else {
                    toggleMenu()
                }
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                main.removeCallbacks(longPressTask)
                if (tMoved && !tLongFired) finishDrag()
                true
            }
            else -> false
        }
    }

    private fun toggleMenu() {
        if (menuRoot != null) closeMenu(true) else openMenu()
    }

    private fun openMenu() {
        val lpBubble = bubbleLp
        if (menuRoot != null || bubble == null || lpBubble == null) return
        try {
            readMetrics()
            val s = (prefs.menuScale() / 100f).coerceIn(0.7f, 1.4f)
            val baseW = Ui.dp(ctx, 276f)
            val headPx = Ui.dp(ctx, OverlayMenu.HEADER_DP.toFloat())
            val tabPx = Ui.dp(ctx, OverlayMenu.TAB_DP.toFloat())
            val hair = max(1, Ui.dp(ctx, 1f))
            val mX = Ui.dp(ctx, 8f)
            val gap = Ui.dp(ctx, 10f)
            val botM = Ui.dp(ctx, 24f)
            val topM = statusBarPx() + Ui.dp(ctx, 8f)
            val availH = screenH - topM - botM
            val contentPx = min(
                Ui.dp(ctx, 260f).toFloat(),
                max(Ui.dp(ctx, 120f).toFloat(), availH / s - headPx - tabPx - hair * 2)
            ).roundToInt()
            val baseH = headPx + hair + contentPx + hair + tabPx
            val vw = baseW * s
            val vh = baseH * s
            val pos = MenuPlacement.compute(
                screenW, screenH,
                lpBubble.x.toFloat(), lpBubble.y.toFloat(), lpBubble.width.toFloat(),
                vw, vh, topM.toFloat(), botM.toFloat(), mX.toFloat(), gap.toFloat(),
                prefs.menuPosition(), prefs.menuPortraitY()
            )
            val x = pos[0]
            val y = pos[1]

            val h = OverlayMenu.build(this, contentPx)
            val root = FrameLayout(ctx).apply {
                setBackgroundColor(0x22000000)
                setOnClickListener { closeMenu(true) }
            }
            val clp = FrameLayout.LayoutParams(baseW, baseH, Gravity.TOP or Gravity.START).apply {
                leftMargin = (x - baseW * (1f - s) / 2f).roundToInt()
                topMargin = (y - baseH * (1f - s) / 2f).roundToInt()
            }
            h.view.apply {
                isClickable = true
                pivotX = baseW / 2f
                pivotY = baseH / 2f
                alpha = 0f
                scaleX = s * 0.92f
                scaleY = s * 0.92f
            }
            root.addView(h.view, clp)
            val lp = WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.RGBA_8888
            ).apply {
                if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
            }
            wm.addView(root, lp)
            menuRoot = root
            menuHandle = h
            h.view.animate().alpha(1f).scaleX(s).scaleY(s).setDuration(140).start()
        } catch (t: Throwable) {
            Dbg.d("overlay", "gagal membuka menu: $t")
            menuRoot = null
            menuHandle = null
            notifyMenuClosed()
        }
    }

    private fun notifyMenuClosed() {
        for (f in FeatureRegistry.all()) {
            try {
                f.onMenuClosed()
            } catch (_: Throwable) {
            }
        }
    }

    private fun closeMenu(animate: Boolean) {
        val root = menuRoot ?: return
        menuRoot = null
        menuHandle = null
        notifyMenuClosed()
        if (animate) {
            root.animate().alpha(0f).setDuration(100).withEndAction { safeRemove(root) }.start()
        } else {
            root.animate().cancel()
            safeRemove(root)
        }
    }

    private fun safeRemove(v: View) {
        try {
            wm.removeView(v)
        } catch (_: Throwable) {
        }
    }

    private fun onConfigChanged() {
        val prevW = screenW
        val prevH = screenH
        readMetrics()
        if (screenW == prevW && screenH == prevH) return
        closeMenu(false)
        val b = bubble
        val lp = bubbleLp
        if (b != null && lp != null) {
            placeFromPrefs()
            safeUpdate(b, lp)
        }
    }

    private fun registerConfigReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                main.post { onConfigChanged() }
            }
        }
        cfgReceiver = r
        try {
            ContextCompat.registerReceiver(
                ctx,
                r,
                IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (_: Throwable) {
            cfgReceiver = null
        }
    }

    private fun registerBatteryReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                handleBattery(intent)
            }
        }
        batReceiver = r
        try {
            val sticky = ContextCompat.registerReceiver(
                ctx,
                r,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            if (sticky != null) handleBattery(sticky)
        } catch (_: Throwable) {
            batReceiver = null
        }
    }

    private fun handleBattery(i: Intent?) {
        if (i == null) return
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (level >= 0 && scale > 0) battPct = (level * 100f / scale).roundToInt()
        if (temp != Int.MIN_VALUE) battTemp = temp / 10f
        battCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
        if (battPct >= 0) bubble?.setBattery(battPct, battTemp, battCharging)
    }

    override fun onFpsState(state: FpsState) {
        bubble?.setState(state)
        menuHandle?.setFps(state)
    }

    override fun context(): Context = ctx
    override fun close() = closeMenu(true)

    override fun closeThen(r: Runnable, delayMs: Long) {
        closeMenu(false)
        main.postDelayed(r, delayMs)
    }

    override fun launch(i: Intent) {
        closeMenu(false)
        Perms.launch(ctx, i)
    }

    override fun hideBubbleTemporarily() {
        closeMenu(false)
        OverlayService.setHiddenFromUi(true)
    }

    override fun hideBubbleBriefly(ms: Long) {
        val b = bubble ?: return
        b.visibility = View.INVISIBLE
        main.postDelayed({ if (bubble === b) b.visibility = View.VISIBLE }, ms)
    }

    override fun toast(msg: String) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
        }
    }

    override fun refresh() {
        closeMenu(false)
        openMenu()
    }

    companion object {
        private const val DOUBLE_TAP_MS = 260L
        private const val LONG_PRESS_MS = 500L

        @Suppress("DEPRECATION")
        private fun overlayType(): Int =
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
    }
}
