package com.wakanakinme.aiservise.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.overlay.Ui
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Owns the Dynamic Island overlay window with completely independent configurations for
 * Portrait (Berdiri), Landscape Left (ROTATION_90), and Landscape Right (ROTATION_270),
 * per-orientation visibility toggles, optional settings live preview override, and
 * DisplayListener support for 180-degree landscape flips.
 */
class DynamicIslandController(private val ctx: Context) :
    DynamicIslandView.ActionListener,
    FpsRepository.Listener,
    WakanaNotificationService.Bridge.Listener {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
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
    private var lastRotation = Surface.ROTATION_0
    private var anchor = CutoutDetector.IslandAnchor(
        CutoutDetector.MODE_PORTRAIT,
        CutoutDetector.EDGE_TOP,
        0.5f,
        6,
    )
    private var morphAnim: ValueAnimator? = null
    private var animTargetW = 0
    private var animTargetH = 0
    private var animTargetX = 0
    private var animTargetY = 0
    private var animTargetFlags = 0
    private var suppressSizeCallbacks = false

    private var battPct = -1
    private var battTemp = Float.NaN
    private var battCharging = false
    private var battWatts = 0.0
    private var lastWasCharging = false
    private var chargeLimitAlerted = false
    private var cachedRamPct = 0

    private var cfgReceiver: BroadcastReceiver? = null
    private var batReceiver: BroadcastReceiver? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var screenRecCallback: Any? = null
    private var displayMirroring = false
    private var notifMirroring = false
    private var osRecordingActive = false
    @Volatile private var shellMirroring = false
    @Volatile private var shellMirrorChecking = false
    private var lastShellMirrorCheckMs = 0L

    private var tDownX = 0f
    private var tDownY = 0f
    private var tStartOffsetX = 0
    private var tStartOffsetY = 0
    private var tDragMode = CutoutDetector.MODE_PORTRAIT
    private var tMoved = false

    private var hiddenForShot = false
    @Volatile
    private var hiddenForCapture = false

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
        pushSystemStats(measureRam = false)
    }
    private val proListener = Runnable {
        main.post { island?.syncProState() }
    }
    private var lastMusicActive = false
    private var lastNonHomePkg = ""
    private var sessionPlayStartedMs = 0L
    private var lastMediaAudioSeenMs = 0L
    private var lastSessionPkg = ""
    private var lastSessionPlaying = false
    private var lastPushedSnap = WakanaNotificationService.MediaSnapshot.EMPTY
    private var playbackCallback: AudioManager.AudioPlaybackCallback? = null
    private val fgListener = ForegroundTracker.Listener { pkg ->
        main.post {
            if (!shown) return@post
            if (pkg.isNotEmpty() && !MediaFilter.isLauncherOrSystem(ctx, pkg)) {
                lastNonHomePkg = pkg
            }
            evaluateMediaState()
        }
    }
    private val statsTick = object : Runnable {
        override fun run() {
            if (!shown) return
            if (previewModeOverride == null && prefs.launcherDexModeEnabled()) {
                syncIslandVisibility()
                main.postDelayed(this, 2400L)
                return
            }
            val iv = island
            val isExp = iv?.mode == DynamicIslandView.MODE_EXPANDED
            pushSystemStats(measureRam = isExp)
            evaluateMediaState()
            maybeCheckShellMirroring()
            main.postDelayed(this, if (isExp) 900L else 1600L)
        }
    }

    fun show() {
        if (shown) return
        shown = true
        readMetrics()
        refreshAnchor()
        addIslandWindow()
        FpsRepository.addListener(this)
        RecorderService.addListener(recListener)
        FirewallVpnService.addListener(fwListener)
        WakanaNotificationService.Bridge.addListener(this)
        ProFeaturesEngine.addListener(proListener)
        ForegroundTracker.addListener(fgListener)
        val curFg = ForegroundTracker.raw().ifEmpty { ForegroundTracker.pkg() }
        if (curFg.isNotEmpty() && !MediaFilter.isLauncherOrSystem(ctx, curFg)) {
            lastNonHomePkg = curFg
        }
        registerPlaybackCallback()
        registerConfigReceiver()
        registerDisplayListener()
        registerOsScreenRecordingCallback()
        registerBatteryReceiver()
        notifMirroring = WakanaNotificationService.Bridge.screenShareActive
        WakanaNotificationService.Bridge.refreshScreenShare()
        refreshMirrorIndicator()
        island?.setRecording(RecorderService.running, RecorderService.startedAt)
        evaluateMediaState()
        island?.syncProState()
        syncIslandVisibility()
        main.post(statsTick)
    }

    fun destroy() {
        shown = false
        morphAnim?.cancel()
        main.removeCallbacksAndMessages(null)
        FpsRepository.removeListener(this)
        RecorderService.removeListener(recListener)
        FirewallVpnService.removeListener(fwListener)
        WakanaNotificationService.Bridge.removeListener(this)
        ProFeaturesEngine.removeListener(proListener)
        ForegroundTracker.removeListener(fgListener)
        playbackCallback?.let {
            try {
                audio?.unregisterAudioPlaybackCallback(it)
            } catch (_: Throwable) {
            }
            playbackCallback = null
        }
        cfgReceiver?.let {
            try {
                ctx.unregisterReceiver(it)
            } catch (_: Throwable) {
            }
            cfgReceiver = null
        }
        displayListener?.let {
            try {
                dm?.unregisterDisplayListener(it)
            } catch (_: Throwable) {
            }
            displayListener = null
        }
        unregisterOsScreenRecordingCallback()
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

    fun applyPrefs(animate: Boolean = false) {
        readMetrics()
        refreshAnchor()
        suppressSizeCallbacks = true
        try {
            island?.setOrientationContext(anchor.orientationMode, anchor.edge, anchor.ratioAlongEdge)
            island?.applyPrefs()
            WakanaNotificationService.Bridge.refreshSessions()
            WakanaNotificationService.Bridge.refreshScreenShare()
            refreshMirrorIndicator()
            evaluateMediaState()
            syncIslandVisibility()
        } finally {
            suppressSizeCallbacks = false
        }
        updateLayoutAnimated(animate = animate)
    }

    fun hideBriefly(ms: Long) {
        hiddenForShot = true
        main.removeCallbacks(restoreShotTask)
        syncIslandVisibility()
        main.postDelayed(restoreShotTask, ms)
    }

    fun setCaptureHidden(h: Boolean) {
        if (hiddenForCapture == h) return
        hiddenForCapture = h
        syncIslandVisibility()
    }

    private fun isModeEnabled(oriMode: Int): Boolean = when (oriMode) {
        CutoutDetector.MODE_LAND_LEFT -> prefs.islandLeftEnabled()
        CutoutDetector.MODE_LAND_RIGHT -> prefs.islandRightEnabled()
        else -> prefs.islandPortEnabled()
    }

    private fun syncIslandVisibility() {
        val iv = island ?: return
        val hiddenForDex = (previewModeOverride == null) && prefs.launcherDexModeEnabled()
        val modeEnabled = (previewModeOverride != null) || isModeEnabled(anchor.orientationMode)
        val shouldHide = hiddenForDex || !modeEnabled || hiddenForShot || hiddenForCapture || (RecorderService.running && !prefs.showOverlayOnRecord())
        if (shouldHide) {
            if (iv.mode == DynamicIslandView.MODE_EXPANDED && !hiddenForCapture) onCollapse()
            if (iv.visibility != View.GONE) iv.visibility = View.GONE
            dismissScrim?.let { if (it.visibility != View.GONE) it.visibility = View.GONE }
        } else {
            if (iv.visibility != View.VISIBLE) iv.visibility = View.VISIBLE
            dismissScrim?.let { if (it.visibility != View.VISIBLE) it.visibility = View.VISIBLE }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addIslandWindow() {
        val v = DynamicIslandView(ctx, this)
        suppressSizeCallbacks = true
        try {
            v.setOrientationContext(anchor.orientationMode, anchor.edge, anchor.ratioAlongEdge)
            v.setFps(FpsRepository.get())
            v.setRecording(RecorderService.running, RecorderService.startedAt)
            v.syncProState()
        } finally {
            suppressSizeCallbacks = false
        }
        val (w, h) = v.computeTargetSizePx(screenW, screenH)
        val (x, y) = computeTargetPos(w, h, v.mode)
        val flags = computeFlags(v.mode)
        val lp = WindowManager.LayoutParams(
            w,
            h,
            overlayType(),
            flags,
            PixelFormat.RGBA_8888
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
            if (Build.VERSION.SDK_INT >= 30) ApiCompat.clearFitInsets(this)
        }
        v.setOnTouchListener(touchListener)
        island = v
        islandLp = lp
        animTargetW = w
        animTargetH = h
        animTargetX = x
        animTargetY = y
        animTargetFlags = flags
        try {
            wm.addView(v, lp)
            v.post {
                if (shown) syncOrientationIfChanged()
            }
        } catch (t: Throwable) {
            Dbg.d("island", "gagal menambah Dynamic Island: $t")
            island = null
        }
    }

    private fun computeFlags(mode: Int): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        val touchThrough = (previewModeOverride == null) &&
            mode != DynamicIslandView.MODE_EXPANDED &&
            mode != DynamicIslandView.MODE_NOTIF &&
            when (anchor.orientationMode) {
                CutoutDetector.MODE_LAND_LEFT -> prefs.islandLeftLockTouch()
                CutoutDetector.MODE_LAND_RIGHT -> prefs.islandRightLockTouch()
                else -> false
            }
        if (touchThrough) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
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
            pushSystemStats(measureRam = true)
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
        if (suppressSizeCallbacks) return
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
                main.postDelayed(clearNotifTask, 4000L)
            }
        }
    }

    override fun onMediaChanged(media: WakanaNotificationService.MediaSnapshot) {
        main.post {
            if (shown) evaluateMediaState()
        }
    }

    override fun onScreenShareChanged(active: Boolean) {
        main.post {
            notifMirroring = active
            syncMirrorStateToView()
        }
    }

    private fun refreshMirrorIndicator() {
        displayMirroring = ScreenMirrorDetector.hasActiveMirrorDisplay(dm)
        notifMirroring = WakanaNotificationService.Bridge.screenShareActive
        maybeCheckShellMirroring(force = true)
        syncMirrorStateToView()
    }

    private fun maybeCheckShellMirroring(force: Boolean = false) {
        if (!shown || !prefs.islandShowRecorderDot() || prefs.launcherDexModeEnabled()) {
            if (shellMirroring) {
                shellMirroring = false
                syncMirrorStateToView()
            }
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastShellMirrorCheckMs < 4000L) return
        if (shellMirrorChecking) return
        lastShellMirrorCheckMs = now
        shellMirrorChecking = true
        val appCtx = ctx.applicationContext
        val ownPkg = appCtx.packageName
        Thread({
            val active = try {
                ScreenMirrorDetector.hasActiveScrcpyOrMirrorViaShell(appCtx, ownPkg)
            } catch (_: Throwable) {
                false
            } finally {
                shellMirrorChecking = false
            }
            main.post {
                if (!shown) return@post
                if (shellMirroring != active) {
                    shellMirroring = active
                    syncMirrorStateToView()
                }
            }
        }, "wk-mirror-check").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun syncMirrorStateToView() {
        island?.setScreenMirroring(displayMirroring || notifMirroring || osRecordingActive || shellMirroring)
    }

    private fun registerOsScreenRecordingCallback() {
        if (Build.VERSION.SDK_INT < 35) return
        try {
            val cb = java.util.function.Consumer<Int> { state ->
                val active = state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
                osRecordingActive = active
                syncMirrorStateToView()
            }
            val initial = wm.addScreenRecordingCallback(ContextCompat.getMainExecutor(ctx), cb)
            osRecordingActive = initial == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
            screenRecCallback = cb
        } catch (t: Throwable) {
            Dbg.d("island", "screenRecordingCallback skip: $t")
            screenRecCallback = null
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun unregisterOsScreenRecordingCallback() {
        if (Build.VERSION.SDK_INT < 35) return
        val cb = screenRecCallback as? java.util.function.Consumer<Int> ?: return
        screenRecCallback = null
        try {
            wm.removeScreenRecordingCallback(cb)
        } catch (_: Throwable) {
        }
    }

    private fun registerPlaybackCallback() {
        val mgr = audio ?: return
        val cb = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                if (shown) evaluateMediaState(configs)
            }
        }
        playbackCallback = cb
        try {
            mgr.registerAudioPlaybackCallback(cb, main)
        } catch (_: Throwable) {
            playbackCallback = null
        }
    }

    private fun evaluateMediaState(configs: List<AudioPlaybackConfiguration>? = null) {
        val iv = island ?: return
        val isHorizontal = screenW > screenH || anchor.orientationMode != CutoutDetector.MODE_PORTRAIT
        if (!prefs.islandShowMedia() || isHorizontal) {
            lastMusicActive = false
            lastSessionPlaying = false
            lastPushedSnap = WakanaNotificationService.MediaSnapshot.EMPTY
            iv.setMusicActive(false, WakanaNotificationService.MediaSnapshot.EMPTY)
            return
        }

        val includeVideo = prefs.islandMediaVideoApps()
        val rawSnap = WakanaNotificationService.Bridge.media
        val sessionAllowed = rawSnap.hasSession &&
            MediaFilter.isSessionAllowed(ctx, rawSnap.pkg, includeVideo)
        val snap = if (sessionAllowed) rawSnap else WakanaNotificationService.MediaSnapshot.EMPTY

        val activeConfigs = configs ?: try {
            audio?.activePlaybackConfigurations
        } catch (_: Throwable) {
            null
        }.orEmpty()

        var hasGameAudio = false
        var hasExplicitMusic = false
        var hasExplicitMovie = false
        var hasUnknownMedia = false
        for (cfg in activeConfigs) {
            val attrs = cfg.audioAttributes ?: continue
            if (attrs.usage == AudioAttributes.USAGE_GAME) {
                hasGameAudio = true
                continue
            }
            if (attrs.usage != AudioAttributes.USAGE_MEDIA) continue
            when (attrs.contentType) {
                AudioAttributes.CONTENT_TYPE_MUSIC -> hasExplicitMusic = true
                AudioAttributes.CONTENT_TYPE_MOVIE -> hasExplicitMovie = true
                AudioAttributes.CONTENT_TYPE_SONIFICATION -> {}
                else -> hasUnknownMedia = true
            }
        }
        val hasAnyMediaAudio = hasExplicitMusic || hasExplicitMovie || hasUnknownMedia
        val legacyMusicActive = try {
            audio?.isMusicActive == true
        } catch (_: Throwable) {
            false
        }
        val audioConfirmed = hasAnyMediaAudio || (!hasGameAudio && legacyMusicActive)

        val now = SystemClock.elapsedRealtime()
        if (snap.hasSession && snap.isPlaying) {
            if (!lastSessionPlaying || snap.pkg != lastSessionPkg) {
                sessionPlayStartedMs = now
            }
            if (audioConfirmed) {
                lastMediaAudioSeenMs = now
            }
            lastSessionPlaying = true
            lastSessionPkg = snap.pkg
        } else {
            lastSessionPlaying = false
            lastSessionPkg = snap.pkg
        }

        val effectiveSnap = if (snap.hasSession && snap.isPlaying) {
            val silentLong = !audioConfirmed &&
                (now - max(sessionPlayStartedMs, lastMediaAudioSeenMs)) > 1500L
            if (silentLong) snap.copy(isPlaying = false) else snap
        } else {
            snap
        }

        val a11yRunning = WakanaAccessibilityService.instance != null
        val rawFg = ForegroundTracker.raw()
        val fg = rawFg.ifEmpty { if (a11yRunning) "" else ForegroundTracker.pkg() }
        if (fg.isNotEmpty() && !MediaFilter.isLauncherOrSystem(ctx, fg)) {
            lastNonHomePkg = fg
        }

        val onHomeOrSystem = a11yRunning && (rawFg.isEmpty() || MediaFilter.isLauncherOrSystem(ctx, rawFg))
        val inGame = (fg.isNotEmpty() && MediaFilter.isGamePackage(ctx, fg)) ||
            (hasGameAudio && !hasExplicitMusic)
        val inExcludedVideo = !includeVideo && fg.isNotEmpty() && MediaFilter.isVideoOrSocialPackage(ctx, fg)
        val inOwnApp = fg == ctx.packageName
        val lastWasBlockedApp = lastNonHomePkg.isNotEmpty() && (
            MediaFilter.isGamePackage(ctx, lastNonHomePkg) ||
                (!includeVideo && MediaFilter.isVideoOrSocialPackage(ctx, lastNonHomePkg))
            )

        val fallbackAllowed = !effectiveSnap.hasSession && !inGame && !inExcludedVideo && !inOwnApp && when {
            onHomeOrSystem -> hasExplicitMusic && !lastWasBlockedApp
            hasExplicitMusic -> true
            includeVideo && hasExplicitMovie -> true
            hasUnknownMedia -> fg.isNotEmpty() && (
                MediaFilter.isAudioAppPackage(ctx, fg) ||
                    (includeVideo && MediaFilter.isVideoOrSocialPackage(ctx, fg))
                )
            else -> false
        }

        if (fallbackAllowed != lastMusicActive || effectiveSnap != lastPushedSnap) {
            lastMusicActive = fallbackAllowed
            lastPushedSnap = effectiveSnap
            iv.setMusicActive(fallbackAllowed, effectiveSnap)
        }
    }

    private fun refreshAnchor() {
        val targetMode = previewModeOverride ?: CutoutDetector.detectOrientationMode(ctx, wm, screenW, screenH)
        anchor = CutoutDetector.resolveAnchorForMode(ctx, wm, screenW, screenH, targetMode)
    }

    private fun computeTargetPos(w: Int, h: Int, mode: Int): Pair<Int, Int> {
        val sidePad = Ui.dp(ctx, 8f)
        val isLandscape = screenW > screenH

        if (mode == DynamicIslandView.MODE_EXPANDED) {
            if (isLandscape || anchor.orientationMode != CutoutDetector.MODE_PORTRAIT) {
                val tx = ((screenW - w) / 2).coerceIn(sidePad, max(sidePad, screenW - w - sidePad))
                val ty = ((screenH - h) / 2).coerceIn(sidePad, max(sidePad, screenH - h - sidePad))
                return tx to ty
            }
            val baseX = (screenW * anchor.ratioAlongEdge - w / 2f).roundToInt()
            val offsetXPx = Ui.dp(ctx, prefs.islandOffsetX().toFloat())
            val baseTopDp = if (prefs.islandAlign() == 0) anchor.baseInsetDp else 6
            val targetX = (baseX + offsetXPx).coerceIn(sidePad, max(sidePad, screenW - w - sidePad))
            val targetY = Ui.dp(ctx, (baseTopDp + prefs.islandOffsetY()).toFloat())
                .coerceIn(sidePad, max(sidePad, screenH - h - sidePad))
            return targetX to targetY
        }

        return when (anchor.orientationMode) {
            CutoutDetector.MODE_LAND_LEFT -> {
                val baseInset = if (prefs.islandLeftAlign() == 0) anchor.baseInsetDp else 6
                val targetX = Ui.dp(ctx, (baseInset + prefs.islandLeftOffsetX()).toFloat())
                    .coerceIn(0, max(0, screenW - w - sidePad))
                val baseY = (screenH * anchor.ratioAlongEdge - h / 2f).roundToInt()
                val targetY = (baseY + Ui.dp(ctx, prefs.islandLeftOffsetY().toFloat()))
                    .coerceIn(sidePad, max(sidePad, screenH - h - sidePad))
                targetX to targetY
            }
            CutoutDetector.MODE_LAND_RIGHT -> {
                val baseInset = if (prefs.islandRightAlign() == 0) anchor.baseInsetDp else 6
                val insetPx = Ui.dp(ctx, (baseInset + prefs.islandRightOffsetX()).toFloat())
                val targetX = (screenW - w - insetPx)
                    .coerceIn(sidePad, max(sidePad, screenW - w))
                val baseY = (screenH * anchor.ratioAlongEdge - h / 2f).roundToInt()
                val targetY = (baseY + Ui.dp(ctx, prefs.islandRightOffsetY().toFloat()))
                    .coerceIn(sidePad, max(sidePad, screenH - h - sidePad))
                targetX to targetY
            }
            else -> {
                val baseX = (screenW * anchor.ratioAlongEdge - w / 2f).roundToInt()
                val offsetXPx = Ui.dp(ctx, prefs.islandOffsetX().toFloat())
                val baseTopDp = if (prefs.islandAlign() == 0) anchor.baseInsetDp else 6
                val targetY = Ui.dp(ctx, (baseTopDp + prefs.islandOffsetY()).toFloat())
                    .coerceIn(0, max(0, screenH - h - sidePad))
                val targetX = (baseX + offsetXPx).coerceIn(sidePad, max(sidePad, screenW - w - sidePad))
                targetX to targetY
            }
        }
    }

    private fun updateLayoutAnimated(animate: Boolean) {
        val iv = island ?: return
        val lp = islandLp ?: return
        iv.setOrientationContext(anchor.orientationMode, anchor.edge, anchor.ratioAlongEdge)
        val wantFlags = computeFlags(iv.mode)
        val flagsChanged = lp.flags != wantFlags
        val (tw, th) = iv.computeTargetSizePx(screenW, screenH)
        val (tx, ty) = computeTargetPos(tw, th, iv.mode)

        if (!animate || !iv.isAttachedToWindow) {
            morphAnim?.cancel()
            morphAnim = null
            animTargetW = tw
            animTargetH = th
            animTargetX = tx
            animTargetY = ty
            animTargetFlags = wantFlags
            if (lp.width == tw && lp.height == th && lp.x == tx && lp.y == ty && !flagsChanged) {
                return
            }
            lp.flags = wantFlags
            lp.width = tw
            lp.height = th
            lp.x = tx
            lp.y = ty
            safeUpdate(iv, lp)
            return
        }

        if (morphAnim?.isRunning == true) {
            if (animTargetW == tw && animTargetH == th &&
                animTargetX == tx && animTargetY == ty &&
                animTargetFlags == wantFlags
            ) {
                return
            }
            morphAnim?.cancel()
            morphAnim = null
        } else if (lp.width == tw && lp.height == th && lp.x == tx && lp.y == ty && !flagsChanged) {
            return
        }

        lp.flags = wantFlags
        val sw = lp.width
        val sh = lp.height
        val sx = lp.x
        val sy = lp.y
        animTargetW = tw
        animTargetH = th
        animTargetX = tx
        animTargetY = ty
        animTargetFlags = wantFlags

        val expanding = tw > sw || th > sh
        morphAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (expanding) 280L else 210L
            interpolator = if (expanding) OvershootInterpolator(1.04f) else DecelerateInterpolator(1.5f)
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
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (morphAnim === animation) morphAnim = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (morphAnim === animation) morphAnim = null
                }
            })
            start()
        }
    }

    private fun safeUpdate(v: View, lp: WindowManager.LayoutParams) {
        try {
            if (v.isAttachedToWindow) wm.updateViewLayout(v, lp)
        } catch (_: Throwable) {
        }
    }

    private fun pushSystemStats(measureRam: Boolean) {
        if (measureRam) {
            try {
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                if (mi.totalMem > 0) {
                    cachedRamPct = (((mi.totalMem - mi.availMem) * 100.0) / mi.totalMem)
                        .roundToInt().coerceIn(0, 100)
                }
            } catch (_: Throwable) {
            }
        }
        island?.setSystemStats(cachedRamPct, battPct, battTemp, battCharging, battWatts, FirewallVpnService.running)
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
                tDragMode = anchor.orientationMode
                when (tDragMode) {
                    CutoutDetector.MODE_LAND_LEFT -> {
                        tStartOffsetX = prefs.islandLeftOffsetX()
                        tStartOffsetY = prefs.islandLeftOffsetY()
                    }
                    CutoutDetector.MODE_LAND_RIGHT -> {
                        tStartOffsetX = prefs.islandRightOffsetX()
                        tStartOffsetY = prefs.islandRightOffsetY()
                    }
                    else -> {
                        tStartOffsetX = prefs.islandOffsetX()
                        tStartOffsetY = prefs.islandOffsetY()
                    }
                }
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
                    when (tDragMode) {
                        CutoutDetector.MODE_LAND_LEFT -> {
                            val newOx = (tStartOffsetX + dx / density).roundToInt().coerceIn(-30, 140)
                            val newOy = (tStartOffsetY + dy / density).roundToInt().coerceIn(-180, 180)
                            prefs.setIslandLeftOffsetX(newOx)
                            prefs.setIslandLeftOffsetY(newOy)
                        }
                        CutoutDetector.MODE_LAND_RIGHT -> {
                            val newOx = (tStartOffsetX - dx / density).roundToInt().coerceIn(-30, 140)
                            val newOy = (tStartOffsetY + dy / density).roundToInt().coerceIn(-180, 180)
                            prefs.setIslandRightOffsetX(newOx)
                            prefs.setIslandRightOffsetY(newOy)
                        }
                        else -> {
                            val newOx = (tStartOffsetX + dx / density).roundToInt().coerceIn(-150, 150)
                            val newOy = (tStartOffsetY + dy / density).roundToInt().coerceIn(-12, 140)
                            prefs.setIslandOffsetX(newOx)
                            prefs.setIslandOffsetY(newOy)
                        }
                    }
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

    private fun queryMetrics(): Triple<Int, Int, Int> {
        val (w, h) = CutoutDetector.readDisplayBounds(ctx, wm)
        val rot = CutoutDetector.readRotation(ctx, wm)
        return Triple(w, h, rot)
    }

    private fun readMetrics() {
        val (w, h, rot) = queryMetrics()
        screenW = w
        screenH = h
        lastRotation = rot
    }

    private fun refreshOrientationAndLayout() {
        suppressSizeCallbacks = true
        try {
            readMetrics()
            refreshAnchor()
            island?.setOrientationContext(anchor.orientationMode, anchor.edge, anchor.ratioAlongEdge)
            evaluateMediaState()
            syncIslandVisibility()
        } finally {
            suppressSizeCallbacks = false
        }
        updateLayoutAnimated(animate = false)
    }

    private fun syncOrientationIfChanged() {
        if (!shown) return
        val (w, h, rot) = queryMetrics()
        val wantMode = previewModeOverride ?: CutoutDetector.detectOrientationMode(ctx, wm, w, h)
        if (w != screenW || h != screenH || rot != lastRotation || wantMode != anchor.orientationMode) {
            refreshOrientationAndLayout()
        }
    }

    private val orientationSyncTask = Runnable { syncOrientationIfChanged() }

    private fun scheduleOrientationSync() {
        main.removeCallbacks(orientationSyncTask)
        main.post(orientationSyncTask)
        main.postDelayed(orientationSyncTask, 180L)
    }

    private fun registerConfigReceiver() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                scheduleOrientationSync()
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

    private fun registerDisplayListener() {
        val mgr = dm ?: return
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                if (!shown) return
                refreshMirrorIndicator()
            }
            override fun onDisplayRemoved(displayId: Int) {
                if (!shown) return
                refreshMirrorIndicator()
            }
            override fun onDisplayChanged(displayId: Int) {
                if (!shown) return
                if (displayId == Display.DEFAULT_DISPLAY) {
                    scheduleOrientationSync()
                } else {
                    refreshMirrorIndicator()
                }
            }
        }
        displayListener = listener
        try {
            mgr.registerDisplayListener(listener, main)
        } catch (_: Throwable) {
            displayListener = null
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
        pushSystemStats(measureRam = island?.mode == DynamicIslandView.MODE_EXPANDED)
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
        ProFeaturesEngine.vibratePulse(ctx, longArrayOf(0, 180, 100, 220))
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
        @Volatile
        var previewModeOverride: Int? = null

        @Suppress("DEPRECATION")
        private fun overlayType(): Int =
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
    }
}
