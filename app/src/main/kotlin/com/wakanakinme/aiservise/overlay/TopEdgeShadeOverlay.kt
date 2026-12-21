package com.wakanakinme.aiservise.overlay

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.LiquidOsSystemEngine
import com.wakanakinme.aiservise.launcher.LiquidShadeActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * System-wide top-edge pull-down trigger & optional live LiquidOS Status Bar replacement.
 * - When `liquidReplaceSystemBar()` is ON, renders a sleek frosted Liquid Glass top status strip
 *   anchored at y=0 (live clock, notification dot count, Wi-Fi/SIM state, battery capsule) and
 *   opens LiquidOS Notifikasi (left) / Control Center (right) on swipe-down OR direct tap.
 * - When OFF, acts as an unobtrusive top-edge swipe-down trigger over ANY app.
 */
class TopEdgeShadeOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = Prefs.get(ctx)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val bgScope = CoroutineScope(Dispatchers.IO)

    private var rootView: FrameLayout? = null
    private var barRow: LinearLayout? = null
    private var clockText: TextView? = null
    private var notifDotText: TextView? = null
    private var netText: TextView? = null
    private var batteryText: TextView? = null
    private var pillView: View? = null
    private var lp: WindowManager.LayoutParams? = null
    private var captureHidden = false
    private var downX = 0f
    private var downY = 0f
    private var triggered = false
    private var batteryPct = -1
    private var charging = false
    private var batReceiverRegistered = false

    private val ticker = object : Runnable {
        override fun run() {
            updateBarContents()
            mainHandler.postDelayed(this, 15_000L)
        }
    }

    private val batReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (level >= 0) batteryPct = ((level * 100f) / scale).toInt()
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            updateBarContents()
        }
    }

    private val notifListener = object : WakanaNotificationService.Bridge.Listener {
        override fun onNotifPosted(notif: WakanaNotificationService.NotifSnapshot?) {
            mainHandler.post { updateBarContents() }
        }
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun statusBarHeightPx(): Int {
        val resId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) ctx.resources.getDimensionPixelSize(resId).coerceAtLeast(dp(26)) else dp(28)
    }

    private fun makeGlassText(sizeSp: Float, bold: Boolean = false): TextView = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(Color.argb(245, 255, 255, 255))
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        maxLines = 1
        includeFontPadding = false
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (rootView != null) {
            applyPrefs()
            return
        }
        val container = object : FrameLayout(ctx) {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration?) {
                super.onConfigurationChanged(newConfig)
                applyPrefs()
            }
        }

        // Live LiquidOS Glass Status Bar Row (visible when Replace OS Status Bar is ON)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(2))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(182, 10, 14, 22),
                    Color.argb(150, 14, 19, 30),
                ),
            ).apply {
                setStroke(1, Color.argb(65, 255, 255, 255))
            }
        }

        val leftGroup = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val clk = makeGlassText(12.5f, bold = true)
        val nDot = makeGlassText(10f, bold = true).apply {
            setTextColor(Color.argb(245, 11, 14, 20))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(Color.argb(240, 255, 255, 255))
            }
            setPadding(dp(6), dp(1), dp(6), dp(1))
            visibility = View.GONE
        }
        leftGroup.addView(clk)
        leftGroup.addView(View(ctx), LinearLayout.LayoutParams(dp(6), 1))
        leftGroup.addView(nDot)

        val spacer = View(ctx)

        val rightGroup = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val net = makeGlassText(10.5f, bold = false).apply {
            setTextColor(Color.argb(220, 255, 255, 255))
        }
        val bat = makeGlassText(10.5f, bold = true).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(Color.argb(48, 255, 255, 255))
                setStroke(1, Color.argb(110, 255, 255, 255))
            }
            setPadding(dp(7), dp(2), dp(7), dp(2))
        }
        rightGroup.addView(net)
        rightGroup.addView(View(ctx), LinearLayout.LayoutParams(dp(7), 1))
        rightGroup.addView(bat)

        row.addView(leftGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        row.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(rightGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        container.addView(row, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val pill = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(Color.argb(150, 255, 255, 255))
            }
        }
        container.addView(pill, FrameLayout.LayoutParams(dp(50), dp(3)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(3)
        })

        val swipeThresholdPx = dp(20).toFloat()
        val tapSlopPx = dp(10).toFloat()
        container.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    triggered = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!triggered) {
                        val dy = ev.rawY - downY
                        val dx = abs(ev.rawX - downX)
                        if (dy >= swipeThresholdPx && dy > dx * 1.1f) {
                            triggered = true
                            fireShade(v, downX)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!triggered && prefs.liquidReplaceSystemBar()) {
                        val dy = abs(ev.rawY - downY)
                        val dx = abs(ev.rawX - downX)
                        if (dy <= tapSlopPx && dx <= tapSlopPx) {
                            triggered = true
                            fireShade(v, downX)
                        }
                    }
                    triggered = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    triggered = false
                    true
                }
                else -> false
            }
        }

        val params = buildParams()
        try {
            wm.addView(container, params)
            rootView = container
            barRow = row
            clockText = clk
            notifDotText = nDot
            netText = net
            batteryText = bat
            pillView = pill
            lp = params
            registerMonitors()
            applyPrefs()
            updateBarContents()
        } catch (_: Throwable) {
        }
    }

    private fun fireShade(v: View, x: Float) {
        try {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } catch (_: Throwable) {
        }
        val zoneMode = prefs.liquidShadeZoneMode()
        val screenW = ctx.resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val targetTab = when (zoneMode) {
            0 -> if (x < screenW * 0.5f) 1 else 0 // Left = Notifikasi, Right = Quick Settings
            else -> 0
        }
        bgScope.launch { LiquidOsSystemEngine.collapseSystemShadeIfAllowed(ctx) }
        LiquidShadeActivity.launch(ctx, initialTab = targetTab, openLockScreen = false)
    }

    private fun registerMonitors() {
        if (!batReceiverRegistered) {
            try {
                val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                val sticky = if (Build.VERSION.SDK_INT >= 33) {
                    ctx.registerReceiver(batReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    ctx.registerReceiver(batReceiver, filter)
                }
                if (sticky != null) batReceiver.onReceive(ctx, sticky)
                batReceiverRegistered = true
            } catch (_: Throwable) {
            }
        }
        WakanaNotificationService.Bridge.addListener(notifListener)
        mainHandler.removeCallbacks(ticker)
        mainHandler.post(ticker)
    }

    private fun updateBarContents() {
        if (barRow?.visibility != View.VISIBLE) return
        clockText?.text = timeFmt.format(Date())
        val nCount = WakanaNotificationService.Bridge.recentNotifs.size
        val hideSens = prefs.liquidHideSensitiveMode()
        if (nCount > 0 && !hideSens) {
            notifDotText?.text = "$nCount"
            notifDotText?.visibility = View.VISIBLE
        } else {
            notifDotText?.visibility = View.GONE
        }
        netText?.text = readCompactNetLabel()
        batteryText?.text = if (batteryPct >= 0) {
            if (charging) "⚡$batteryPct%" else "$batteryPct%"
        } else {
            "--%"
        }
    }

    private fun readCompactNetLabel(): String {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return ""
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G/4G"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "LAN"
                else -> "Net"
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun buildParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val replace = prefs.liquidReplaceSystemBar()
        val zoneMode = prefs.liquidShadeZoneMode()
        val heightPx = if (replace) {
            maxOf(dp(prefs.liquidShadeHeightDp()), statusBarHeightPx())
        } else {
            dp(prefs.liquidShadeHeightDp())
        }
        val widthPx = if (!replace && zoneMode == 2) dp(148) else WindowManager.LayoutParams.MATCH_PARENT
        val grav = if (!replace && zoneMode == 2) {
            Gravity.TOP or Gravity.END
        } else {
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = grav
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    fun applyPrefs() {
        val rv = rootView ?: return
        val params = lp ?: return
        val replace = prefs.liquidReplaceSystemBar()
        val zoneMode = prefs.liquidShadeZoneMode()
        params.height = if (replace) {
            maxOf(dp(prefs.liquidShadeHeightDp()), statusBarHeightPx())
        } else {
            dp(prefs.liquidShadeHeightDp())
        }
        params.width = if (!replace && zoneMode == 2) dp(148) else WindowManager.LayoutParams.MATCH_PARENT
        params.gravity = if (!replace && zoneMode == 2) {
            Gravity.TOP or Gravity.END
        } else {
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        barRow?.visibility = if (replace && !captureHidden) View.VISIBLE else View.GONE
        val showPill = prefs.liquidShadeShowPill() && !captureHidden
        pillView?.visibility = if (showPill) View.VISIBLE else View.GONE
        rv.visibility = if (captureHidden) View.GONE else View.VISIBLE
        try {
            wm.updateViewLayout(rv, params)
        } catch (_: Throwable) {
        }
        updateBarContents()
    }

    fun setCaptureHidden(hidden: Boolean) {
        captureHidden = hidden
        applyPrefs()
    }

    fun destroy() {
        mainHandler.removeCallbacks(ticker)
        WakanaNotificationService.Bridge.removeListener(notifListener)
        if (batReceiverRegistered) {
            try {
                ctx.unregisterReceiver(batReceiver)
            } catch (_: Throwable) {
            }
            batReceiverRegistered = false
        }
        val rv = rootView ?: return
        try {
            wm.removeView(rv)
        } catch (_: Throwable) {
        }
        rootView = null
        barRow = null
        clockText = null
        notifDotText = null
        netText = null
        batteryText = null
        pillView = null
        lp = null
    }
}
