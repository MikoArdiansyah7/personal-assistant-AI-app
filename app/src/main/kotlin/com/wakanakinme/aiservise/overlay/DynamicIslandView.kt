package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.app.OverlaySettingsActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * iPhone 17 / 18 Pro Max-inspired Dynamic Island ("tompel") view supporting:
 * - Portrait horizontal pill & Landscape vertical side-edge pill (Left / Right)
 * - Adjustable length (scale) & thickness (heightDp) to cover larger punch-hole cameras
 * - Icon-only privacy notifications (no message text/snippets)
 * - Configurable iPhone recording dot color (Amber-Orange default, top in Left-landscape, bottom in Right-landscape)
 */
class DynamicIslandView(
    context: Context,
    private val actions: ActionListener,
) : FrameLayout(context) {

    interface ActionListener {
        fun onToggleExpand()
        fun onCollapse()
        fun onSizeNeedChanged()
        fun onLaunchIntent(intent: Intent)
    }

    companion object {
        const val MODE_IDLE = 0
        const val MODE_RECORDING = 1
        const val MODE_MEDIA = 2
        const val MODE_CHARGE = 3
        const val MODE_NOTIF = 4
        const val MODE_EXPANDED = 5
        const val MODE_TIMER = 6

        fun recDotColorValue(idx: Int): Int = when (idx) {
            1 -> 0xFFFFCC00.toInt() // Kuning
            2 -> 0xFFFF3B30.toInt() // Merah
            3 -> 0xFF30D158.toInt() // Hijau
            else -> 0xFFFF9F0A.toInt() // Oranye iPhone
        }
    }

    var mode: Int = MODE_IDLE
        private set

    private val density = resources.displayMetrics.density.coerceAtLeast(1f)

    private var scale = 1f
    private var heightDp = 28
    private var recDotColor = 0xFFFF9F0A.toInt()
    private var orientationMode = CutoutDetector.MODE_PORTRAIT
    private var edgeSide = CutoutDetector.EDGE_TOP
    private var showFps = true
    private var showRecDot = true
    private var showMedia = true
    private var showNotif = true

    private val isVertical: Boolean
        get() = mode != MODE_EXPANDED && edgeSide != CutoutDetector.EDGE_TOP

    private var fpsState = FpsState.of(FpsState.IDLE, 0f, "", "")
    private var recording = false
    private var recStartedAt = 0L
    private var ramPct = 0
    private var battPct = -1
    private var battTemp = Float.NaN
    private var battCharging = false
    private var battWatts = 0.0
    private var musicActive = false
    private var media = WakanaNotificationService.MediaSnapshot.EMPTY
    private var notif: WakanaNotificationService.NotifSnapshot? = null
    private var firewallOn = false
    private var torchOn = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgRect = RectF()
    private val borderRect = RectF()

    private var borderGrad: LinearGradient? = null
    private var lastGradH = -1f
    private var lastBorderExpanded = false

    private var animRunning = false
    private val animTick = object : Runnable {
        override fun run() {
            if (!animRunning || visibility != VISIBLE) {
                animRunning = false
                return
            }
            updateDynamicTexts()
            invalidate()
            postDelayed(this, 90L)
        }
    }

    // Compact container (morphs Horizontal <-> Vertical)
    private val compactRow: LinearLayout
    private val compactLeadSpacer: View
    private val compactArt: ImageView
    private val compactTitle: TextView
    private val compactBadge: TextView
    private val compactTrailSpacer: View

    // Icon-only notification container (zero text for privacy)
    private val notifRow: LinearLayout
    private val notifIcon: ImageView

    // Expanded Liquid Glass container
    private val expandedCol: LinearLayout
    private val expStatusLabel: TextView
    private val expRecRow: LinearLayout
    private val expRecDot: View
    private val expRecTimer: TextView
    private val expMediaRow: LinearLayout
    private val expMediaArt: ImageView
    private val expMediaTitle: TextView
    private val expMediaArtist: TextView
    private val expMediaPlayBtn: TextView
    private val expNotifRow: LinearLayout
    private val expNotifTitle: TextView
    private val expNotifBody: TextView
    private val expChipFps: TextView
    private val expChipRam: TextView
    private val expChipBatt: TextView
    private val expChipFw: TextView
    private val expBtnRec: TextView
    private val expBtnFw: TextView
    private val expBtnTorch: TextView
    private val expBtnTimer: TextView
    private val expBtnNight: TextView

    init {
        setWillNotDraw(false)
        clipToPadding = false
        clipChildren = false
        contentDescription = "Dynamic Island Wakana Kinme"

        // --- Compact Row ---
        compactRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        compactLeadSpacer = View(context)
        compactArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = GONE
        }
        compactTitle = Ui.text(context, "", 11.5f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        compactBadge = Ui.text(context, "", 10.5f, Ui.SILVER, Ui.MEDIUM).apply {
            isSingleLine = true
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        compactTrailSpacer = View(context)

        compactRow.addView(compactLeadSpacer, LinearLayout.LayoutParams(0, 0))
        compactRow.addView(compactArt, LinearLayout.LayoutParams(dp(18f), dp(18f)))
        compactRow.addView(compactTitle, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        compactRow.addView(compactBadge, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        compactRow.addView(compactTrailSpacer, LinearLayout.LayoutParams(0, 0))
        addView(compactRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // --- Privacy Icon-Only Notification Banner ---
        notifRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            visibility = GONE
            setOnClickListener { openLatestNotif() }
        }
        notifIcon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        notifRow.addView(notifIcon, LinearLayout.LayoutParams(dp(24f), dp(24f)))
        addView(notifRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // --- Expanded Hub ---
        expandedCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = GONE
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFFFFFFF.toInt())
            }
        }
        header.addView(brandDot, LinearLayout.LayoutParams(dp(7f), dp(7f)).apply { rightMargin = dp(8f) })
        val hdrTitle = Ui.text(context, "Dynamic Island", 13f, Ui.WHITE, Ui.MEDIUM)
        header.addView(hdrTitle)
        expStatusLabel = Ui.text(context, "", 11f, Ui.MIST, Ui.REGULAR).apply {
            gravity = Gravity.END
            isSingleLine = true
        }
        header.addView(
            expStatusLabel,
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(8f)
                rightMargin = dp(8f)
            }
        )
        val settingsPill = pillAction(context, "Atur") {
            actions.onCollapse()
            actions.onLaunchIntent(
                Intent(context, OverlaySettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        val closePill = pillAction(context, "×") {
            actions.onCollapse()
        }
        header.addView(settingsPill, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6f) })
        header.addView(closePill)
        expandedCol.addView(header)

        // Recording strip inside expanded
        expRecRow = glassSection(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = GONE
        }
        expRecDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(recDotColor)
            }
        }
        expRecRow.addView(expRecDot, LinearLayout.LayoutParams(dp(10f), dp(10f)).apply { rightMargin = dp(8f) })
        expRecTimer = Ui.text(context, "Merekam layar · 00:00", 12f, 0xFFFFD84D.toInt(), Ui.MEDIUM).apply {
            isSingleLine = true
        }
        expRecRow.addView(expRecTimer, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        expRecRow.addView(pillAction(context, "Stop") {
            RecorderService.stop(context)
        })
        expandedCol.addView(expRecRow, sectionLp())

        // Media strip inside expanded
        expMediaRow = glassSection(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = GONE
            setOnClickListener {
                actions.onCollapse()
                WakanaNotificationService.Bridge.openMediaApp(context)
            }
        }
        expMediaArt = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val mediaMeta = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        expMediaTitle = Ui.text(context, "Musik diputar", 12f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        expMediaArtist = Ui.text(context, "", 10.5f, Ui.MIST, Ui.REGULAR).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        mediaMeta.addView(expMediaTitle)
        mediaMeta.addView(expMediaArtist)
        val prevBtn = pillAction(context, "‹") { WakanaNotificationService.Bridge.prev() }
        expMediaPlayBtn = pillAction(context, "▶") { WakanaNotificationService.Bridge.playPause() }
        val nextBtn = pillAction(context, "›") { WakanaNotificationService.Bridge.next() }
        expMediaRow.addView(expMediaArt, LinearLayout.LayoutParams(dp(34f), dp(34f)))
        expMediaRow.addView(mediaMeta, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = dp(10f)
            rightMargin = dp(6f)
        })
        expMediaRow.addView(prevBtn, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4f) })
        expMediaRow.addView(expMediaPlayBtn, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4f) })
        expMediaRow.addView(nextBtn)
        expandedCol.addView(expMediaRow, sectionLp())

        // Notification strip inside expanded (app name only, private content hidden)
        expNotifRow = glassSection(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = GONE
            setOnClickListener { openLatestNotif() }
        }
        val expNotifMeta = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        expNotifTitle = Ui.text(context, "", 12f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        expNotifBody = Ui.text(context, "", 10.5f, Ui.SILVER, Ui.REGULAR).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        expNotifMeta.addView(expNotifTitle)
        expNotifMeta.addView(expNotifBody)
        expNotifRow.addView(expNotifMeta, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8f) })
        expNotifRow.addView(pillAction(context, "Buka") { openLatestNotif() })
        expandedCol.addView(expNotifRow, sectionLp())

        // Telemetry grid row
        val chipRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        expChipFps = chipView(context)
        expChipRam = chipView(context)
        expChipBatt = chipView(context)
        expChipFw = chipView(context)
        chipRow.addView(expChipFps, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        chipRow.addView(expChipRam, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        chipRow.addView(expChipBatt, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        chipRow.addView(expChipFw, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        expandedCol.addView(chipRow, sectionLp())

        // Quick action bar 1
        val actionRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        expBtnRec = quickActionBtn(context, "Rekam") {
            actions.onCollapse()
            RecorderService.toggle(context)
        }
        expBtnFw = quickActionBtn(context, "Firewall") {
            toggleFirewallFromIsland()
        }
        expBtnTorch = quickActionBtn(context, "Senter") {
            toggleTorch()
        }
        val appBtn = quickActionBtn(context, "Aplikasi") {
            actions.onCollapse()
            actions.onLaunchIntent(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        actionRow.addView(expBtnRec, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        actionRow.addView(expBtnFw, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        actionRow.addView(expBtnTorch, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        actionRow.addView(appBtn, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        expandedCol.addView(actionRow, sectionLp())

        // Quick action bar 2 (Pro Tools)
        val proRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val actBtn = quickActionBtn(context, "Action") {
            actions.onCollapse()
            ProFeaturesEngine.executeActionButton(context)
        }
        val standByBtn = quickActionBtn(context, "StandBy") {
            actions.onCollapse()
            ProFeaturesEngine.launchStandBy(context)
        }
        expBtnTimer = quickActionBtn(context, "Timer") {
            ProFeaturesEngine.toggleFocusTimer(context)
            syncProState()
        }
        expBtnNight = quickActionBtn(context, "Night") {
            val p = Prefs.get(context)
            p.setNightShiftEnabled(!p.nightShiftEnabled())
            OverlayService.syncOrStop(context)
            OverlayService.applyNow()
            updateDynamicTexts()
        }
        styleQuickAction(actBtn, false, "Action")
        styleQuickAction(standByBtn, false, "StandBy")
        proRow.addView(actBtn, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        proRow.addView(standByBtn, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        proRow.addView(expBtnTimer, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6f) })
        proRow.addView(expBtnNight, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        expandedCol.addView(proRow, sectionLp())

        addView(expandedCol, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        applyPrefs()
    }

    fun applyPrefs() {
        val prefs = Prefs.get(context)
        when (orientationMode) {
            CutoutDetector.MODE_LAND_LEFT -> {
                scale = (prefs.islandLeftScale() / 100f).coerceIn(0.65f, 1.50f)
                heightDp = prefs.islandLeftHeightDp()
            }
            CutoutDetector.MODE_LAND_RIGHT -> {
                scale = (prefs.islandRightScale() / 100f).coerceIn(0.65f, 1.50f)
                heightDp = prefs.islandRightHeightDp()
            }
            else -> {
                scale = (prefs.islandScale() / 100f).coerceIn(0.65f, 1.50f)
                heightDp = prefs.islandHeightDp()
            }
        }
        recDotColor = recDotColorValue(prefs.islandRecDotColor())
        showFps = prefs.islandShowFps()
        showRecDot = prefs.islandShowRecorderDot()
        showMedia = prefs.islandShowMedia()
        showNotif = prefs.islandShowNotif()
        (expRecDot.background as? GradientDrawable)?.setColor(recDotColor)
        expRecTimer.setTextColor(recDotColor)
        applyVisibilityForMode()
        recomputeMode()
        invalidate()
    }

    fun setOrientationContext(oriMode: Int, side: Int) {
        val changed = orientationMode != oriMode || edgeSide != side
        orientationMode = oriMode
        edgeSide = side
        if (changed) {
            applyPrefs()
            updateDynamicTexts()
            invalidate()
        }
    }

    fun setFps(s: FpsState) {
        fpsState = s
        updateDynamicTexts()
        invalidate()
    }

    fun setSystemStats(ram: Int, pct: Int, tempC: Float, charging: Boolean, watts: Double, fw: Boolean) {
        ramPct = ram
        battPct = pct
        battTemp = tempC
        battCharging = charging
        battWatts = watts
        firewallOn = fw
        updateDynamicTexts()
        if (mode == MODE_CHARGE || mode == MODE_EXPANDED) invalidate()
    }

    fun setRecording(on: Boolean, startedAt: Long) {
        val changed = recording != on
        recording = on
        recStartedAt = startedAt
        if (changed) recomputeMode() else updateDynamicTexts()
        syncAnimLoop()
        invalidate()
    }

    fun setMusicActive(active: Boolean, snap: WakanaNotificationService.MediaSnapshot) {
        val prevPlaying = isMediaVisible()
        musicActive = active
        media = snap
        if (prevPlaying != isMediaVisible() || mode == MODE_MEDIA || mode == MODE_EXPANDED) {
            recomputeMode()
        } else {
            updateDynamicTexts()
        }
        syncAnimLoop()
        invalidate()
    }

    fun setTransientNotif(n: WakanaNotificationService.NotifSnapshot?) {
        notif = n
        recomputeMode()
    }

    fun setMode(newMode: Int) {
        if (mode == newMode) {
            updateDynamicTexts()
            return
        }
        mode = newMode
        applyVisibilityForMode()
        updateDynamicTexts()
        syncAnimLoop()
        actions.onSizeNeedChanged()
        invalidate()
    }

    fun syncProState() {
        torchOn = ProFeaturesEngine.torchOn
        recomputeMode()
        invalidate()
    }

    fun recomputeMode() {
        if (mode == MODE_EXPANDED) {
            updateDynamicTexts()
            applyVisibilityForMode()
            return
        }
        val timerActive = ProFeaturesEngine.isTimerRunning()
        val hasRenderableNotif = notif?.icon != null && showNotif
        val target = when {
            hasRenderableNotif -> MODE_NOTIF
            recording -> MODE_RECORDING
            timerActive -> MODE_TIMER
            isMediaVisible() -> MODE_MEDIA
            else -> MODE_IDLE
        }
        setMode(target)
    }

    fun computeTargetSizePx(screenW: Int, screenH: Int): Pair<Int, Int> {
        val s = scale
        if (mode == MODE_EXPANDED) {
            val maxW = max(dp(200f), screenW - dp(24f))
            val w = min(maxW, (dp(312f) * max(0.88f, min(1.16f, s))).roundToInt())
            expandedCol.measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            val maxH = max(dp(160f), screenH - dp(24f))
            return w to min(maxH, max(dp(170f), expandedCol.measuredHeight))
        }

        val thickPx = dp(heightDp.toFloat())
        if (edgeSide != CutoutDetector.EDGE_TOP) {
            // Landscape vertical capsule along Left or Right edge
            val maxH = max(dp(120f), screenH - dp(20f))
            return when (mode) {
                MODE_NOTIF -> {
                    val w = max(thickPx, dp(36f))
                    val h = min(maxH, (dp(88f) * max(0.82f, min(1.25f, s))).roundToInt())
                    w to h
                }
                MODE_CHARGE -> thickPx to min(maxH, (dp(122f) * s).roundToInt())
                MODE_TIMER -> thickPx to min(maxH, (dp(112f) * s).roundToInt())
                MODE_MEDIA -> {
                    val baseLen = if (media.art != null) 126f else 104f
                    thickPx to min(maxH, (dp(baseLen) * s).roundToInt())
                }
                MODE_RECORDING -> {
                    val baseLen = if (showFps && fpsState.ok()) 96f else 76f
                    thickPx to min(maxH, (dp(baseLen) * s).roundToInt())
                }
                else -> {
                    val baseLen = if (showFps && fpsState.ok()) 92f else 72f
                    thickPx to min(maxH, (dp(baseLen) * s).roundToInt())
                }
            }
        }

        // Portrait horizontal capsule along Top edge
        val maxW = max(dp(160f), screenW - dp(20f))
        return when (mode) {
            MODE_NOTIF -> {
                // Privacy icon-only capsule (compact pill showing app icon without text)
                val w = min(maxW, (dp(104f) * max(0.82f, min(1.25f, s))).roundToInt())
                val h = max(thickPx, dp(36f))
                w to h
            }
            MODE_CHARGE -> {
                val w = min(maxW, (dp(198f) * s).roundToInt())
                w to max(thickPx, dp(30f))
            }
            MODE_TIMER -> {
                val w = min(maxW, (dp(152f) * s).roundToInt())
                w to max(thickPx, dp(28f))
            }
            MODE_MEDIA -> {
                val hasMeta = media.art != null || media.title.isNotEmpty()
                val baseW = if (hasMeta) 186f else 120f
                val w = min(maxW, (dp(baseW) * s).roundToInt())
                w to max(thickPx, dp(28f))
            }
            else -> {
                val baseW = if (showFps && fpsState.ok()) 98f else 74f
                min(maxW, (dp(baseW) * s).roundToInt()) to thickPx
            }
        }
    }

    private fun isMediaVisible(): Boolean =
        showMedia && (media.isPlaying || musicActive)

    private fun applyVisibilityForMode() {
        val compactVisible = mode == MODE_IDLE || mode == MODE_RECORDING || mode == MODE_MEDIA || mode == MODE_CHARGE || mode == MODE_TIMER
        compactRow.visibility = if (compactVisible) VISIBLE else GONE
        notifRow.visibility = if (mode == MODE_NOTIF) VISIBLE else GONE
        expandedCol.visibility = if (mode == MODE_EXPANDED) VISIBLE else GONE

        val vert = isVertical
        val wantOri = if (vert) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        if (compactRow.orientation != wantOri) {
            compactRow.orientation = wantOri
        }
        compactRow.gravity = if (vert) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
        if (vert) {
            compactTitle.textSize = 9.5f
            compactTitle.gravity = Gravity.CENTER
            compactTitle.layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            compactBadge.textSize = 9.5f
            compactBadge.gravity = Gravity.CENTER
        } else {
            compactTitle.textSize = 11.5f
            compactTitle.gravity = Gravity.CENTER_VERTICAL
            compactTitle.layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            compactBadge.textSize = 10.5f
            compactBadge.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }

        // Adjust notification icon alignment so it never collides with camera hole or recording dot
        when {
            edgeSide == CutoutDetector.EDGE_LEFT -> {
                // Recording dot is at TOP -> app logo sits cleanly at BOTTOM
                notifRow.orientation = LinearLayout.VERTICAL
                notifRow.gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
            }
            edgeSide == CutoutDetector.EDGE_RIGHT -> {
                // Recording dot is at BOTTOM -> app logo sits cleanly at TOP
                notifRow.orientation = LinearLayout.VERTICAL
                notifRow.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            }
            else -> {
                notifRow.orientation = LinearLayout.HORIZONTAL
                notifRow.gravity = if (CutoutDetector.effectiveAlign(context) == 1) {
                    Gravity.END or Gravity.CENTER_VERTICAL
                } else {
                    Gravity.START or Gravity.CENTER_VERTICAL
                }
            }
        }

        val iconSize = if (vert) {
            min(dp(24f), max(dp(18f), dp(heightDp - 6f)))
        } else {
            min(dp(26f), max(dp(18f), dp(heightDp - 6f)))
        }
        val nlp = notifIcon.layoutParams as LinearLayout.LayoutParams
        if (nlp.width != iconSize || nlp.height != iconSize) {
            nlp.width = iconSize
            nlp.height = iconSize
            notifIcon.layoutParams = nlp
        }

        when (mode) {
            MODE_EXPANDED -> {
                val p = dp(14f)
                setPadding(p, dp(12f), p, dp(14f))
            }
            MODE_NOTIF -> {
                if (vert) setPadding(0, dp(9f), 0, dp(9f))
                else setPadding(dp(10f), 0, dp(10f), 0)
            }
            else -> {
                if (vert) setPadding(dp(2f), dp(7f), dp(2f), dp(7f))
                else setPadding(dp(10f), 0, dp(10f), 0)
            }
        }
    }

    private fun updateSpacers(leadPx: Int, trailPx: Int) {
        val vert = isVertical
        val lw = if (vert) 1 else leadPx
        val lh = if (vert) leadPx else 1
        val llp = compactLeadSpacer.layoutParams as LinearLayout.LayoutParams
        if (llp.width != lw || llp.height != lh) {
            llp.width = lw
            llp.height = lh
            compactLeadSpacer.layoutParams = llp
        }

        val tw = if (vert) 1 else trailPx
        val th = if (vert) trailPx else 1
        val tlp = compactTrailSpacer.layoutParams as LinearLayout.LayoutParams
        if (tlp.width != tw || tlp.height != th) {
            tlp.width = tw
            tlp.height = th
            compactTrailSpacer.layoutParams = tlp
        }
    }

    private fun updateDynamicTexts() {
        val fpsText = if (fpsState.ok()) "${min(999, fpsState.fps.roundToInt())}" else "–"
        val vert = isVertical
        val recDotActive = recording && showRecDot

        when (mode) {
            MODE_MEDIA -> {
                if (vert) {
                    val topSpace = if (edgeSide == CutoutDetector.EDGE_LEFT && recDotActive) dp(16f) else 0
                    val botSpace = if (edgeSide == CutoutDetector.EDGE_RIGHT && recDotActive) dp(16f) else 0
                    updateSpacers(
                        if (edgeSide == CutoutDetector.EDGE_RIGHT) dp(18f) else topSpace,
                        if (edgeSide == CutoutDetector.EDGE_LEFT) dp(18f) else botSpace
                    )
                } else {
                    updateSpacers(0, if (recDotActive) dp(34f) else dp(22f))
                }
                if (media.art != null) {
                    compactArt.setImageBitmap(media.art)
                    compactArt.visibility = VISIBLE
                    (compactArt.layoutParams as LinearLayout.LayoutParams).apply {
                        rightMargin = if (vert) 0 else dp(6f)
                        bottomMargin = if (vert) dp(3f) else 0
                    }
                } else {
                    compactArt.visibility = GONE
                }
                setTextIfChanged(compactTitle, if (vert) "" else media.title)
                compactTitle.setTextColor(Ui.WHITE)
                setTextIfChanged(compactBadge, if (vert && showFps && fpsState.ok()) fpsText else "")
            }
            MODE_CHARGE -> {
                if (vert) {
                    updateSpacers(
                        if (edgeSide == CutoutDetector.EDGE_LEFT && recDotActive) dp(16f) else 0,
                        if (edgeSide == CutoutDetector.EDGE_RIGHT && recDotActive) dp(16f) else 0
                    )
                } else {
                    updateSpacers(0, if (recDotActive) dp(18f) else 0)
                }
                compactArt.visibility = GONE
                val txt = if (vert) {
                    if (battPct >= 0) "⚡$battPct%" else "⚡"
                } else {
                    if (battPct >= 0) "⚡ Mengisi $battPct%" else "⚡ Mengisi daya"
                }
                setTextIfChanged(compactTitle, txt)
                compactTitle.setTextColor(0xFF9DF0B8.toInt())
                val badge = if (!vert && abs(battWatts) > 0.2) String.format(Locale.US, "+%.1fW", abs(battWatts)) else ""
                setTextIfChanged(compactBadge, badge)
            }
            MODE_TIMER -> {
                val rem = ProFeaturesEngine.remainingTimerSeconds()
                if (vert) {
                    updateSpacers(
                        if (edgeSide == CutoutDetector.EDGE_LEFT && recDotActive) dp(16f) else 0,
                        if (edgeSide == CutoutDetector.EDGE_RIGHT && recDotActive) dp(16f) else 0
                    )
                } else {
                    updateSpacers(0, if (recDotActive) dp(18f) else 0)
                }
                compactArt.visibility = GONE
                val timeStr = String.format(Locale.US, "%02d:%02d", rem / 60, rem % 60)
                setTextIfChanged(compactTitle, if (vert) timeStr else "⏳ $timeStr")
                compactTitle.setTextColor(0xFFFFD666.toInt())
                setTextIfChanged(compactBadge, if (!vert && showFps && fpsState.ok()) fpsText else "")
            }
            MODE_NOTIF -> {
                val n = notif
                if (n?.icon != null) {
                    notifIcon.setImageBitmap(n.icon)
                    notifIcon.visibility = VISIBLE
                } else {
                    notifIcon.setImageDrawable(null)
                    notifIcon.visibility = GONE
                }
            }
            MODE_EXPANDED -> {
                setTextIfChanged(expStatusLabel, if (fpsState.ok()) "$fpsText fps" else "Standby")
                if (recording) {
                    val elapsed = max(0L, (System.currentTimeMillis() - recStartedAt) / 1000L)
                    setTextIfChanged(expRecTimer, String.format(Locale.US, "Merekam layar · %02d:%02d", elapsed / 60L, elapsed % 60L))
                    if (expRecRow.visibility != VISIBLE) expRecRow.visibility = VISIBLE
                } else if (expRecRow.visibility != GONE) {
                    expRecRow.visibility = GONE
                }
                val showMed = showMedia && (media.hasSession || musicActive)
                if (expMediaRow.visibility != (if (showMed) VISIBLE else GONE)) {
                    expMediaRow.visibility = if (showMed) VISIBLE else GONE
                }
                if (showMed) {
                    if (media.art != null) {
                        expMediaArt.setImageBitmap(media.art)
                        if (expMediaArt.visibility != VISIBLE) expMediaArt.visibility = VISIBLE
                    } else if (expMediaArt.visibility != GONE) {
                        expMediaArt.visibility = GONE
                    }
                    setTextIfChanged(expMediaTitle, media.title.ifEmpty { "Musik / Video aktif" })
                    setTextIfChanged(
                        expMediaArtist,
                        media.artist.ifEmpty {
                            if (media.hasSession) "Ketuk untuk buka pemutar" else "Pemutaran audio / video terdeteksi"
                        }
                    )
                    setTextIfChanged(expMediaPlayBtn, if (media.isPlaying) "❚❚" else "▶")
                }
                val n = notif
                if (n != null && showNotif) {
                    if (expNotifRow.visibility != VISIBLE) expNotifRow.visibility = VISIBLE
                    // Privacy: never expose chat/message body text
                    setTextIfChanged(expNotifTitle, n.appName)
                    setTextIfChanged(expNotifBody, "Notifikasi baru · Ketuk untuk buka")
                } else if (expNotifRow.visibility != GONE) {
                    expNotifRow.visibility = GONE
                }
                setTextIfChanged(expChipFps, if (fpsState.ok()) "FPS\n$fpsText" else "FPS\n–")
                setTextIfChanged(expChipRam, "RAM\n$ramPct%")
                val tempStr = if (!battTemp.isNaN()) String.format(Locale.US, "%.0f°", battTemp) else ""
                val pctStr = if (battPct >= 0) "$battPct%" else "–"
                setTextIfChanged(expChipBatt, "BAT\n$pctStr $tempStr".trim())
                setTextIfChanged(expChipFw, if (firewallOn) "VPN\nAKTIF" else "VPN\nOFF")

                styleQuickAction(expBtnRec, recording, "Rekam")
                styleQuickAction(expBtnFw, firewallOn, "Firewall")
                styleQuickAction(expBtnTorch, ProFeaturesEngine.torchOn, "Senter")
                styleQuickAction(expBtnTimer, ProFeaturesEngine.isTimerRunning(), "Timer")
                styleQuickAction(expBtnNight, Prefs.get(context).nightShiftEnabled(), "Night")
            }
            else -> {
                if (vert) {
                    updateSpacers(
                        if (edgeSide == CutoutDetector.EDGE_LEFT && recDotActive) dp(16f) else 0,
                        if (edgeSide == CutoutDetector.EDGE_RIGHT && recDotActive) dp(16f) else 0
                    )
                } else {
                    updateSpacers(0, if (recDotActive) dp(18f) else 0)
                }
                compactArt.visibility = GONE
                setTextIfChanged(compactTitle, "")
                setTextIfChanged(compactBadge, if (showFps && fpsState.ok()) fpsText else "")
            }
        }
    }

    private fun setTextIfChanged(tv: TextView, newText: CharSequence) {
        if (tv.text.toString() != newText.toString()) {
            tv.text = newText
        }
    }

    private fun syncAnimLoop() {
        val needAnim = mode == MODE_MEDIA && isMediaVisible() && visibility == VISIBLE
        if (needAnim && !animRunning && isAttachedToWindow) {
            animRunning = true
            removeCallbacks(animTick)
            post(animTick)
        } else if (!needAnim && animRunning) {
            animRunning = false
            removeCallbacks(animTick)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimLoop()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimLoop()
    }

    override fun onDetachedFromWindow() {
        animRunning = false
        removeCallbacks(animTick)
        super.onDetachedFromWindow()
    }

    override fun dispatchDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w > 2f && h > 2f) {
            val d = density
            val isExpanded = mode == MODE_EXPANDED
            val isGlassSurface = isExpanded || mode == MODE_NOTIF
            val rad = if (isExpanded) dp(26f).toFloat() else min(w, h) / 2f
            val inset = 0.5f * d
            bgRect.set(inset, inset, w - inset, h - inset)
            bgPaint.color = if (isExpanded) 0xF5020305.toInt() else 0xFF000000.toInt()
            c.drawRoundRect(bgRect, rad, rad, bgPaint)

            if (borderGrad == null || abs(lastGradH - h) > 2f || lastBorderExpanded != isGlassSurface) {
                borderGrad = LinearGradient(
                    0f, 0f, 0f, h,
                    if (isGlassSurface) {
                        intArrayOf(0x46FFFFFF, 0x14FFFFFF, 0x26FFFFFF)
                    } else {
                        intArrayOf(0x18FFFFFF, 0x06FFFFFF, 0x10FFFFFF)
                    },
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                lastGradH = h
                lastBorderExpanded = isGlassSurface
            }
            borderRect.set(inset, inset, w - inset, h - inset)
            borderPaint.strokeWidth = max(1f, (if (isGlassSurface) 0.9f else 0.5f) * d)
            borderPaint.shader = borderGrad
            c.drawRoundRect(borderRect, rad, rad, borderPaint)

            if (isExpanded) {
                sheenPaint.strokeWidth = max(1f, 0.7f * d)
                sheenPaint.color = 0x24FFFFFF
                val sheenMargin = max(dp(12f).toFloat(), rad * 0.85f)
                if (w > sheenMargin * 2f + 8f) {
                    c.drawLine(sheenMargin, inset + 1.2f * d, w - sheenMargin, inset + 1.2f * d, sheenPaint)
                }
            }
        }
        super.dispatchDraw(c)

        if (w <= 0f || h <= 0f) return
        val d = density
        val vert = isVertical

        // Draw static recording indicator dot ONLY when recording
        if (mode != MODE_EXPANDED && recording && showRecDot) {
            val dotR = dp(2.0f).toFloat()
            val dotX: Float
            val dotY: Float
            if (edgeSide == CutoutDetector.EDGE_LEFT) {
                // Landscape Left (ROTATION_90): dot sits at TOP following rotated camera orientation
                dotX = w / 2f
                val bare = (mode == MODE_IDLE || mode == MODE_RECORDING) && !(showFps && fpsState.ok())
                dotY = if (bare) (h * 0.28f).coerceAtMost(dp(20f).toFloat()) else dp(11f).toFloat()
            } else if (edgeSide == CutoutDetector.EDGE_RIGHT) {
                // Landscape Right (ROTATION_270): dot sits at BOTTOM
                dotX = w / 2f
                val bare = (mode == MODE_IDLE || mode == MODE_RECORDING) && !(showFps && fpsState.ok())
                dotY = if (bare) (h * 0.72f).coerceAtLeast(h - dp(20f).toFloat()) else h - dp(11f).toFloat()
            } else {
                // Portrait Top: dot sits slightly inward on the right (or left if icon-only notif has camera on left)
                val dotOnLeft = mode == MODE_NOTIF && CutoutDetector.effectiveAlign(context) == 1
                dotX = if (dotOnLeft) {
                    dp(14f).toFloat()
                } else {
                    val noRightBadge = mode == MODE_RECORDING && !(showFps && fpsState.ok())
                    if (noRightBadge) (w * 0.64f).coerceAtLeast(w - dp(25f).toFloat()) else w - dp(16.5f).toFloat()
                }
                dotY = h / 2f
            }
            dotPaint.color = recDotColor
            c.drawCircle(dotX, dotY, dotR, dotPaint)
        }

        // Media equalizer bars
        if (mode == MODE_MEDIA && isMediaVisible()) {
            val bars = 4
            val barT = max(1.6f * d, dp(2f).toFloat())
            val gap = dp(2f).toFloat()
            val t = SystemClock.uptimeMillis() / 170.0
            eqPaint.color = 0xFFE5E9F0.toInt()

            if (!vert) {
                val rightAnchor = w - (if (recording && showRecDot) dp(24f) else dp(10f)).toFloat()
                val totalW = bars * barT + (bars - 1) * gap
                if (rightAnchor > totalW + dp(40f)) {
                    val maxBarH = h * 0.46f
                    for (i in 0 until bars) {
                        val phase = abs(sin(t + i * 1.15)).toFloat()
                        val bh = max(dp(3f).toFloat(), maxBarH * (0.28f + 0.72f * phase))
                        val bx = rightAnchor - totalW + i * (barT + gap)
                        val top = (h - bh) / 2f
                        c.drawRoundRect(bx, top, bx + barT, top + bh, barT / 2f, barT / 2f, eqPaint)
                    }
                }
            } else {
                val totalH = bars * barT + (bars - 1) * gap
                val startY = if (edgeSide == CutoutDetector.EDGE_LEFT) {
                    // Dot at TOP -> bars near BOTTOM
                    h - dp(12f) - totalH
                } else {
                    // Dot at BOTTOM -> bars near TOP
                    dp(12f).toFloat()
                }
                val maxBarW = w * 0.46f
                for (i in 0 until bars) {
                    val phase = abs(sin(t + i * 1.15)).toFloat()
                    val bw = max(dp(3f).toFloat(), maxBarW * (0.28f + 0.72f * phase))
                    val by = startY + i * (barT + gap)
                    val left = (w - bw) / 2f
                    c.drawRoundRect(left, by, left + bw, by + barT, barT / 2f, barT / 2f, eqPaint)
                }
            }
        }
    }

    private fun openLatestNotif() {
        val n = notif ?: return
        actions.onCollapse()
        try {
            n.contentIntent?.send()
        } catch (_: Throwable) {
            val i = context.packageManager.getLaunchIntentForPackage(n.pkg)
            if (i != null) actions.onLaunchIntent(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun toggleFirewallFromIsland() {
        if (FirewallVpnService.running) {
            FirewallVpnService.stop(context)
        } else if (!Perms.accessibilityEnabled(context)) {
            actions.onCollapse()
            actions.onLaunchIntent(Perms.accessibilitySettings())
        } else {
            val prep = android.net.VpnService.prepare(context)
            if (prep != null) {
                actions.onCollapse()
                actions.onLaunchIntent(
                    Intent(context, VpnPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } else {
                FirewallVpnService.start(context)
            }
        }
        postDelayed({
            firewallOn = FirewallVpnService.running
            updateDynamicTexts()
        }, 250)
    }

    private fun toggleTorch() {
        ProFeaturesEngine.toggleTorch(context)
        torchOn = ProFeaturesEngine.torchOn
        updateDynamicTexts()
    }

    private fun dp(v: Float): Int = (v * density).roundToInt()

    private fun sectionLp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8f)
        }

    private fun glassSection(c: Context): LinearLayout = LinearLayout(c).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x1EFFFFFF, 0x0EFFFFFF)
        ).apply {
            cornerRadius = dp(16f).toFloat()
            setStroke(max(1, dp(0.9f)), 0x33FFFFFF)
        }
        val p = dp(10f)
        setPadding(p, dp(8f), p, dp(8f))
    }

    private fun chipView(c: Context): TextView = Ui.text(c, "", 10.5f, Ui.WHITE, Ui.MEDIUM).apply {
        gravity = Gravity.CENTER
        setPadding(dp(4f), dp(6f), dp(4f), dp(6f))
        background = GradientDrawable().apply {
            setColor(0x18FFFFFF)
            cornerRadius = dp(12f).toFloat()
            setStroke(max(1, dp(0.8f)), 0x29FFFFFF)
        }
    }

    private fun pillAction(c: Context, label: String, onClick: () -> Unit): TextView =
        Ui.text(c, label, 11f, Ui.WHITE, Ui.MEDIUM).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
            background = Ui.press(c, 0x24FFFFFF, 0x44FFFFFF, 14f, 0x44FFFFFF, 0.9f)
            setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }

    private fun quickActionBtn(c: Context, label: String, onClick: () -> Unit): TextView =
        Ui.text(c, label, 11f, Ui.WHITE, Ui.MEDIUM).apply {
            gravity = Gravity.CENTER
            isSingleLine = true
            setPadding(dp(6f), dp(9f), dp(6f), dp(9f))
            setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }

    private fun styleQuickAction(btn: TextView, active: Boolean, baseLabel: String) {
        val targetText = if (active) "● $baseLabel" else baseLabel
        setTextIfChanged(btn, targetText)
        btn.setTextColor(if (active) 0xFF050608.toInt() else Ui.WHITE)
        val wantBgTag = active
        if (btn.tag != wantBgTag) {
            btn.tag = wantBgTag
            btn.background = if (active) {
                Ui.press(context, 0xFFEAECEF.toInt(), 0xFFD0D4DA.toInt(), 14f, 0, 0f)
            } else {
                Ui.press(context, 0x1EFFFFFF, 0x38FFFFFF, 14f, 0x36FFFFFF, 0.9f)
            }
        }
    }
}
