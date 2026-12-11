package com.wakanakinme.aiservise.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Owns the Dynamic Island overlay window, camera-cutout alignment, drag-repositioning,
 * spring morph animations, and live system/notification/media event bindings.
 */
class DynamicIslandController(private val ctx: Context) :
    DynamicIslandView.ActionListener,
    FpsRepository.Listener,
    WakanaNotificationService.Bridge.Listener {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val prefs = Prefs.get(ctx)
    private val main = Handler(Looper.getMainLooper())
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    private var island: DynamicIslandView? = null
    private var islandLp: WindowManager.LayoutParams? = null
    private var dismissScrim: View? = null
    private var shown = false

    private var screenW = 1080
    private var screenH = 2400
    private var morphAnim: ValueAnimator? = null

    private var battPct = -1
    private var battTemp = Float.NaN
    private var battCharging = false
    private var battWatts = 0.0
    private var lastWasCharging = false
    private var chargeLimitAlerted = false

    private var cfgReceiver: BroadcastReceiver? = null
    private var batReceiver: BroadcastReceiver? = null

    private var tDownX = 0f
    private var tDownY = 0f
    private var tStartOffsetX = 0
    private var tStartOffsetY = 0
    private var tMoved = false

    private var hiddenForShot = false

    private val clearNotifTask = Runnable {
        island?.setTransientNotif(null)
    }
    private val restoreShotTask = Runnable {
        hiddenForShot = false
        syncIslandVisibility()
    }
    private val clearChargeTask = Runnable {
        val iv = island ?: return@Runnable
        if (iv.mode == DynamicIslandView.MODE_CHARGE) {
            iv.recomputeMode()
        }
    }
    private val recListener = Runnable {
        island?.setRecording(RecorderService.running, RecorderService.startedAt)
        syncIslandVisibility()
    }
    private val fwListener = Runnable {
        pushSystemStats()
    }
    private val proListener = Runnable {
        main.post { island?.syncProState() }
    }
    private val statsTick = object : Runnable {
        override fun run() {
            if (!shown) return
            pushSystemStats()
            val activeAudio = try {
                audio?.isMusicActive == true
            } catch (_: Throwable) {
                false
            }
            island?.setMusicActive(activeAudio, WakanaNotificationService.Bridge.media)
            main.postDelayed(this, 900L)
        }
    }

    fun show() {
        if (shown) return
        shown = true
        readMetrics()
        addIslandWindow()
        FpsRepository.addListener(this)
        RecorderService.addListener(recListener)
        FirewallVpnService.addListener(fwListener)
        WakanaNotificationService.Bridge.addListener(this)
        com.wakanakinme.aiservise.pro.ProFeaturesEngine.addListener(proListener)
        registerConfigReceiver()
        registerBatteryReceiver()
        island?.setRecording(RecorderService.running, RecorderService.startedAt)
        island?.setMusicActive(audio?.isMusicActive == true, WakanaNotificationService.Bridge.media)
        island?.syncProState()
        syncIslandVisibility()
        main.post(statsTick)
    }

    fun destroy() {
        shown = false
        morphAnim?.cancel()
        main.removeCallbacks(statsTick)
        main.removeCallbacks(clearNotifTask)
        main.removeCallbacks(clearChargeTask)
        main.removeCallbacks(restoreShotTask)
        FpsRepository.removeListener(this)
        RecorderService.removeListener(recListener)
        FirewallVpnService.removeListener(fwListener)
        WakanaNotificationService.Bridge.removeListener(this)
        com.wakanakinme.aiservise.pro.ProFeaturesEngine.removeListener(proListener)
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
        removeScrim()
        val iv = island
        island = null
        if (iv != null) {
            try {
                wm.removeView(iv)
            } catch (_: Throwable) {
            }
        }
    }

    fun applyPrefs() {
        readMetrics()
        island?.applyPrefs()
        syncIslandVisibility()
        updateLayoutAnimated(animate = true)
    }

    fun hideBriefly(ms: Long) {
        hiddenForShot = true
        main.removeCallbacks(restoreShotTask)
        syncIslandVisibility()
        main.postDelayed(restoreShotTask, ms)
    }

    private fun syncIslandVisibility() {
        val iv = island ?: return
        val shouldHide = hiddenForShot || (RecorderService.running && !prefs.showOverlayOnRecord())
        if (shouldHide) {
            if (iv.mode == DynamicIslandView.MODE_EXPANDED) onCollapse()
            if (iv.visibility != View.GONE) iv.visibility = View.GONE
        } else {
            if (iv.visibility != View.VISIBLE) iv.visibility = View.VISIBLE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addIslandWindow() {
        val v = DynamicIslandView(ctx, this)
        val (w, h) = v.computeTargetSizePx(screenW)
        val (x, y) = computeTargetPos(w, h)
        val lp = WindowManager.LayoutParams(
            w,
            h,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.RGBA_8888
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }
        v.setOnTouchListener(touchListener)
        island = v
        islandLp = lp
        try {
            wm.addView(v, lp)
            v.setFps(FpsRepository.get())
        } catch (t: Throwable) {
            Dbg.d("island", "gagal menambah Dynamic Island: $t")
            island = null
        }
    }

    private fun addScrim() {
        if (dismissScrim != null || island == null) return
        val scrim = View(ctx).apply {
            setBackgroundColor(0x28000000)
            setOnClickListener { onCollapse() }
        }
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.RGBA_8888
        ).apply {
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
        }
        try {
            wm.addView(scrim, lp)
            dismissScrim = scrim
            // Re-add island above scrim so clicks on the expanded hub stay on top
            val iv = island
            val ilp = islandLp
            if (iv != null && ilp != null) {
                wm.removeView(iv)
                wm.addView(iv, ilp)
            }
        } catch (_: Throwable) {
            dismissScrim = null
        }
    }

    private fun removeScrim() {
        val s = dismissScrim ?: return
        dismissScrim = null
        try {
            wm.removeView(s)
        } catch (_: Throwable) {
        }
    }

    override fun onToggleExpand() {
        val iv = island ?: return
        if (iv.mode == DynamicIslandView.MODE_EXPANDED) {
            onCollapse()
        } else {
            iv.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            addScrim()
            iv.setMode(DynamicIslandView.MODE_EXPANDED)
        }
    }

    override fun onCollapse() {
        val iv = island ?: return
        if (iv.mode != DynamicIslandView.MODE_EXPANDED) return
        removeScrim()
        iv.setMode(DynamicIslandView.MODE_IDLE)
        iv.recomputeMode()
    }

    override fun onSizeNeedChanged() {
        updateLayoutAnimated(animate = true)
    }

    override fun onLaunchIntent(intent: Intent) {
        Perms.launch(ctx, intent)
    }

    override fun onFpsState(state: FpsState) {
        island?.setFps(state)
        val m = island?.mode
        if (m == DynamicIslandView.MODE_IDLE || m == DynamicIslandView.MODE_RECORDING) {
            updateLayoutAnimated(animate = false)
        }
    }

    override fun onNotifPosted(notif: WakanaNotificationService.NotifSnapshot?) {
        main.post {
            val iv = island ?: return@post
            iv.setTransientNotif(notif)
            main.removeCallbacks(clearNotifTask)
            if (notif != null) {
                main.postDelayed(clearNotifTask, 4200L)
            }
        }
    }

    override fun onMediaChanged(media: WakanaNotificationService.MediaSnapshot) {
        main.post {
            val activeAudio = try {
                audio?.isMusicActive == true
            } catch (_: Throwable) {
                false
            }
            island?.setMusicActive(activeAudio, media)
        }
    }

    private fun computeTargetPos(w: Int, h: Int): Pair<Int, Int> {
        val sidePad = Ui.dp(ctx, 10f)
        val userAlign = prefs.islandAlign()
        val effectiveAlign = if (userAlign == 0) prefs.islandCutoutAlign() else userAlign
        val baseX = when (userAlign) {
            0 -> {
                val ratio = prefs.islandCutoutXRatio()
                (screenW * ratio - w / 2f).roundToInt()
            }
            else -> when (effectiveAlign) {
                1 -> sidePad + Ui.dp(ctx, 6f)
                3 -> screenW - w - sidePad - Ui.dp(ctx, 6f)
                else -> (screenW - w) / 2
            }
        }
        val offsetXPx = Ui.dp(ctx, prefs.islandOffsetX().toFloat())
        val baseTopDp = if (userAlign == 0) prefs.islandCutoutTopDp() else 6
        val targetY = Ui.dp(ctx, (baseTopDp + prefs.islandOffsetY()).toFloat())
            .coerceIn(0, max(0, screenH - h - sidePad))
        val targetX = (baseX + offsetXPx).coerceIn(sidePad, max(sidePad, screenW - w - sidePad))
        return targetX to targetY
    }

    private fun updateLayoutAnimated(animate: Boolean) {
        val iv = island ?: return
        val lp = islandLp ?: return
        val (tw, th) = iv.computeTargetSizePx(screenW)
        val (tx, ty) = computeTargetPos(tw, th)
        if (!animate || !iv.isAttachedToWindow) {
            lp.width = tw
            lp.height = th
            lp.x = tx
            lp.y = ty
            safeUpdate(iv, lp)
            return
        }
        val sw = lp.width
        val sh = lp.height
        val sx = lp.x
        val sy = lp.y
        if (sw == tw && sh == th && sx == tx && sy == ty) return

        morphAnim?.cancel()
        val expanding = tw > sw || th > sh
        morphAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (expanding) 300L else 230L
            interpolator = if (expanding) OvershootInterpolator(1.05f) else DecelerateInterpolator(1.5f)
            addUpdateListener { a ->
                val f = a.animatedValue as Float
                val curView = island ?: return@addUpdateListener
                val curLp = islandLp ?: return@addUpdateListener
                curLp.width = (sw + (tw - sw) * f).roundToInt().coerceAtLeast(1)
                curLp.height = (sh + (th - sh) * f).roundToInt().coerceAtLeast(1)
                curLp.x = (sx + (tx - sx) * f).roundToInt()
                curLp.y = (sy + (ty - sy) * f).roundToInt()
                safeUpdate(curView, curLp)
            }
            start()
        }
    }

    private fun safeUpdate(v: View, lp: WindowManager.LayoutParams) {
        try {
            if (v.isAttachedToWindow) wm.updateViewLayout(v, lp)
        } catch (_: Throwable) {
        }
    }

    private fun pushSystemStats() {
        var ram = 0
        try {
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            if (mi.totalMem > 0) {
                ram = (((mi.totalMem - mi.availMem) * 100.0) / mi.totalMem).roundToInt().coerceIn(0, 100)
            }
        } catch (_: Throwable) {
        }
        island?.setSystemStats(ram, battPct, battTemp, battCharging, battWatts, FirewallVpnService.running)
    }

    @SuppressLint("ClickableViewAccessibility")
    private val touchListener = View.OnTouchListener { _, e ->
        val iv = island ?: return@OnTouchListener false
        if (iv.mode == DynamicIslandView.MODE_EXPANDED) return@OnTouchListener false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                morphAnim?.cancel()
                tDownX = e.rawX
                tDownY = e.rawY
                tStartOffsetX = prefs.islandOffsetX()
                tStartOffsetY = prefs.islandOffsetY()
                tMoved = false
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - tDownX
                val dy = e.rawY - tDownY
                if (!tMoved && hypot(dx.toDouble(), dy.toDouble()) > slop) {
                    tMoved = true
                }
                if (tMoved) {
                    val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
                    val newOx = (tStartOffsetX + dx / density).roundToInt().coerceIn(-150, 150)
                    val newOy = (tStartOffsetY + dy / density).roundToInt().coerceIn(-12, 140)
                    prefs.setIslandOffsetX(newOx)
                    prefs.setIslandOffsetY(newOy)
                    updateLayoutAnimated(animate = false)
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                if (!tMoved) {
                    onToggleExpand()
                }
                true
            }
            else -> false
        }
    }

    @Suppress("DEPRECATION")
    private fun readMetrics() {
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        screenW = max(320, dm.widthPixels)
        screenH = max(480, dm.heightPixels)
    }

    private fun registerConfigReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                main.post {
                    readMetrics()
                    updateLayoutAnimated(animate = false)
                }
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
        val mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (level >= 0 && scale > 0) battPct = (level * 100f / scale).roundToInt()
        if (temp != Int.MIN_VALUE) battTemp = temp / 10f
        battCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || plugged
        try {
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val raw = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
            if (raw != Long.MIN_VALUE && mv > 0) {
                val res = PowerMath.compute(raw, mv, status, plugged, prefs.powerConvention())
                battWatts = res.watts
            }
        } catch (_: Throwable) {
        }
        pushSystemStats()
        if (battCharging && !lastWasCharging) {
            lastWasCharging = true
            chargeLimitAlerted = false
            val iv = island
            if (iv != null && iv.mode != DynamicIslandView.MODE_EXPANDED) {
                iv.setMode(DynamicIslandView.MODE_CHARGE)
                main.removeCallbacks(clearChargeTask)
                main.postDelayed(clearChargeTask, 3000L)
            }
        } else if (!battCharging) {
            lastWasCharging = false
            chargeLimitAlerted = false
        }

        if (battCharging && prefs.chargeLimitEnabled() && battPct >= prefs.chargeLimitPct() && !chargeLimitAlerted) {
            chargeLimitAlerted = true
            notifyChargeLimitReached(prefs.chargeLimitPct())
        }
    }

    private fun notifyChargeLimitReached(limitPct: Int) {
        com.wakanakinme.aiservise.pro.ProFeaturesEngine.vibratePulse(ctx, longArrayOf(0, 180, 100, 220))
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    android.app.NotificationChannel(
                        "wakana_pro_alerts",
                        "Pengingat Pro & Timer",
                        android.app.NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
            val b = if (Build.VERSION.SDK_INT >= 26) {
                android.app.Notification.Builder(ctx, "wakana_pro_alerts")
            } else {
                @Suppress("DEPRECATION")
                android.app.Notification.Builder(ctx)
            }
            b.setSmallIcon(com.wakanakinme.aiservise.R.drawable.ic_stat_w)
                .setContentTitle("Batas pengisian $limitPct% tercapai")
                .setContentText("Cabut pengisi daya untuk menjaga kesehatan baterai.")
                .setAutoCancel(true)
            nm.notify(2042, b.build())
        } catch (_: Throwable) {
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        private fun overlayType(): Int =
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
    }
}
