package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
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
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.overlay.Ui
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * iPhone 18 Pro Max-inspired Dynamic Island ("tompel") view compatible with Android 8+.
 * Supports compact pill with camera-lens silhouette, static right-side yellow recording dot ("titik kuning"),
 * live audio equalizer, notification banner, charging pop-in, and expanded Liquid Glass hub.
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
    }

    var mode: Int = MODE_IDLE
        private set

    private var scale = 1f
    private var showFps = true
    private var showRecDot = true
    private var showMedia = true
    private var showNotif = true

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
            if (!animRunning) return
            updateDynamicTexts()
            invalidate()
            postDelayed(this, 60)
        }
    }

    // Compact container
    private val compactRow: LinearLayout
    private val compactLeftDotSpacer: View
    private val compactArt: ImageView
    private val compactTitle: TextView
    private val compactRightBadge: TextView
    private val compactEqSpacer: View

    // Notification banner container
    private val notifRow: LinearLayout
    private val notifIcon: ImageView
    private val notifTitle: TextView
    private val notifBody: TextView

    // Expanded Liquid Glass container
    private val expandedCol: LinearLayout
    private val expStatusLabel: TextView
    private val expRecRow: LinearLayout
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
        compactLeftDotSpacer = View(context)
        compactArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = GONE
        }
        compactTitle = Ui.text(context, "", 11.5f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        compactRightBadge = Ui.text(context, "", 10.5f, Ui.SILVER, Ui.MEDIUM).apply {
            isSingleLine = true
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        compactEqSpacer = View(context)

        compactRow.addView(compactLeftDotSpacer, LinearLayout.LayoutParams(0, 1))
        compactRow.addView(compactArt, LinearLayout.LayoutParams(dp(18f), dp(18f)))
        compactRow.addView(compactTitle, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        compactRow.addView(compactRightBadge, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        compactRow.addView(compactEqSpacer, LinearLayout.LayoutParams(0, 1))
        addView(compactRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // --- Notification Banner Row ---
        notifRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = GONE
            setOnClickListener { openLatestNotif() }
        }
        notifIcon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val notifTextCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        notifTitle = Ui.text(context, "", 12f, Ui.WHITE, Ui.MEDIUM).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        notifBody = Ui.text(context, "", 11f, Ui.SILVER, Ui.REGULAR).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        notifTextCol.addView(notifTitle)
        notifTextCol.addView(notifBody)
        val notifDismiss = pillAction(context, "Tutup") {
            WakanaNotificationService.Bridge.dismissNotif()
            recomputeMode()
        }
        notifRow.addView(notifIcon, LinearLayout.LayoutParams(dp(30f), dp(30f)))
        notifRow.addView(
            notifTextCol,
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(10f)
                rightMargin = dp(8f)
            }
        )
        notifRow.addView(notifDismiss)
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
        val recDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFFFCC00.toInt())
            }
        }
        expRecRow.addView(recDot, LinearLayout.LayoutParams(dp(10f), dp(10f)).apply { rightMargin = dp(8f) })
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

        // Notification strip inside expanded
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

        // Quick action bar 2 (iPhone 17/18 Pro Max Pro Tools)
        val proRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val actBtn = quickActionBtn(context, "Action") {
            actions.onCollapse()
            com.wakanakinme.aiservise.pro.ProFeaturesEngine.executeActionButton(context)
        }
        val standByBtn = quickActionBtn(context, "StandBy") {
            actions.onCollapse()
            com.wakanakinme.aiservise.pro.ProFeaturesEngine.launchStandBy(context)
        }
        expBtnTimer = quickActionBtn(context, "Timer") {
            com.wakanakinme.aiservise.pro.ProFeaturesEngine.toggleFocusTimer(context)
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
        scale = (prefs.islandScale() / 100f).coerceIn(0.65f, 1.50f)
        showFps = prefs.islandShowFps()
        showRecDot = prefs.islandShowRecorderDot()
        showMedia = prefs.islandShowMedia()
        showNotif = prefs.islandShowNotif()
        recomputeMode()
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
        torchOn = com.wakanakinme.aiservise.pro.ProFeaturesEngine.torchOn
        recomputeMode()
        invalidate()
    }

    fun recomputeMode() {
        if (mode == MODE_EXPANDED) {
            updateDynamicTexts()
            applyVisibilityForMode()
            return
        }
        val timerActive = com.wakanakinme.aiservise.pro.ProFeaturesEngine.isTimerRunning()
        val target = when {
            notif != null && showNotif -> MODE_NOTIF
            recording -> MODE_RECORDING
            timerActive -> MODE_TIMER
            isMediaVisible() -> MODE_MEDIA
            else -> MODE_IDLE
        }
        setMode(target)
    }

    fun computeTargetSizePx(screenW: Int): Pair<Int, Int> {
        val s = scale
        val maxW = max(dp(180f), screenW - dp(20f))
        return when (mode) {
            MODE_EXPANDED -> {
                val w = min(maxW, (dp(312f) * max(0.88f, min(1.16f, s))).roundToInt())
                expandedCol.measure(
                    MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                )
                w to max(dp(170f), expandedCol.measuredHeight)
            }
            MODE_NOTIF -> {
                val w = min(maxW, (dp(294f) * max(0.85f, min(1.22f, s))).roundToInt())
                val h = dp(52f)
                w to h
            }
            MODE_CHARGE -> {
                val w = min(maxW, (dp(198f) * s).roundToInt())
                val h = dp(30f)
                w to h
            }
            MODE_TIMER -> {
                val w = min(maxW, (dp(152f) * s).roundToInt())
                val h = dp(28f)
                w to h
            }
            MODE_MEDIA -> {
                val w = min(maxW, (dp(186f) * s).roundToInt())
                val h = dp(28f)
                w to h
            }
            else -> {
                // Short, sleek iPhone 18/17 Pro Max idle pill; expands only when notif/media/charge/timer arrives.
                val baseW = if (showFps && fpsState.ok()) 98f else 74f
                val w = min(maxW, (dp(baseW) * s).roundToInt())
                val h = dp(26f)
                w to h
            }
        }
    }

    private fun isMediaVisible(): Boolean =
        showMedia && (media.isPlaying || musicActive)

    private fun applyVisibilityForMode() {
        compactRow.visibility = if (mode == MODE_IDLE || mode == MODE_RECORDING || mode == MODE_MEDIA || mode == MODE_CHARGE || mode == MODE_TIMER) VISIBLE else GONE
        notifRow.visibility = if (mode == MODE_NOTIF) VISIBLE else GONE
        expandedCol.visibility = if (mode == MODE_EXPANDED) VISIBLE else GONE

        val padH = dp(10f)
        when (mode) {
            MODE_EXPANDED -> {
                val p = dp(14f)
                setPadding(p, dp(12f), p, dp(14f))
            }
            MODE_NOTIF -> {
                setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            }
            else -> {
                setPadding(padH, 0, padH, 0)
            }
        }
    }

    private fun updateDynamicTexts() {
        val fpsText = if (fpsState.ok()) "${min(999, fpsState.fps.roundToInt())}" else "–"
        when (mode) {
            MODE_MEDIA -> {
                compactLeftDotSpacer.layoutParams = (compactLeftDotSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                }
                compactEqSpacer.layoutParams = (compactEqSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = if (recording && showRecDot) dp(34f) else dp(22f)
                }
                if (media.art != null) {
                    compactArt.setImageBitmap(media.art)
                    compactArt.visibility = VISIBLE
                    (compactArt.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(6f)
                } else {
                    compactArt.visibility = GONE
                }
                compactTitle.text = media.title.ifEmpty { "Audio aktif" }
                compactTitle.setTextColor(Ui.WHITE)
                compactRightBadge.text = ""
            }
            MODE_CHARGE -> {
                compactLeftDotSpacer.layoutParams = (compactLeftDotSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                }
                compactEqSpacer.layoutParams = (compactEqSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = if (recording && showRecDot) dp(18f) else 0
                }
                compactArt.visibility = GONE
                compactTitle.text = if (battPct >= 0) "⚡ Mengisi $battPct%" else "⚡ Mengisi daya"
                compactTitle.setTextColor(0xFF9DF0B8.toInt())
                compactRightBadge.text = if (abs(battWatts) > 0.2) {
                    String.format(Locale.US, "+%.1fW", abs(battWatts))
                } else ""
            }
            MODE_TIMER -> {
                val rem = com.wakanakinme.aiservise.pro.ProFeaturesEngine.remainingTimerSeconds()
                compactLeftDotSpacer.layoutParams = (compactLeftDotSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                }
                compactEqSpacer.layoutParams = (compactEqSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = if (recording && showRecDot) dp(18f) else 0
                }
                compactArt.visibility = GONE
                compactTitle.text = String.format(Locale.US, "⏳ %02d:%02d", rem / 60, rem % 60)
                compactTitle.setTextColor(0xFFFFD666.toInt())
                compactRightBadge.text = if (showFps && fpsState.ok()) fpsText else ""
            }
            MODE_NOTIF -> {
                val n = notif
                if (n != null) {
                    if (n.icon != null) notifIcon.setImageBitmap(n.icon)
                    notifTitle.text = n.title
                    notifBody.text = n.text.ifEmpty { n.appName }
                }
            }
            MODE_EXPANDED -> {
                expStatusLabel.text = if (fpsState.ok()) "$fpsText fps" else "Standby"
                if (recording) {
                    val elapsed = max(0L, (System.currentTimeMillis() - recStartedAt) / 1000L)
                    expRecTimer.text = String.format(Locale.US, "Merekam layar · %02d:%02d", elapsed / 60L, elapsed % 60L)
                    expRecRow.visibility = VISIBLE
                } else {
                    expRecRow.visibility = GONE
                }
                val showMed = showMedia && (media.hasSession || musicActive)
                expMediaRow.visibility = if (showMed) VISIBLE else GONE
                if (showMed) {
                    if (media.art != null) {
                        expMediaArt.setImageBitmap(media.art)
                        expMediaArt.visibility = VISIBLE
                    } else {
                        expMediaArt.visibility = GONE
                    }
                    expMediaTitle.text = media.title.ifEmpty { "Audio perangkat aktif" }
                    expMediaArtist.text = media.artist.ifEmpty {
                        if (media.hasSession) "Ketuk untuk buka pemutar" else "Buka izin notifikasi untuk kontrol lagu"
                    }
                    expMediaPlayBtn.text = if (media.isPlaying) "❚❚" else "▶"
                }
                val n = notif
                if (n != null && showNotif) {
                    expNotifRow.visibility = VISIBLE
                    expNotifTitle.text = "${n.appName} · ${n.title}"
                    expNotifBody.text = n.text.ifEmpty { "Ketuk untuk membuka" }
                } else {
                    expNotifRow.visibility = GONE
                }
                expChipFps.text = if (fpsState.ok()) "FPS\n$fpsText" else "FPS\n–"
                expChipRam.text = "RAM\n$ramPct%"
                val tempStr = if (!battTemp.isNaN()) String.format(Locale.US, "%.0f°", battTemp) else ""
                val pctStr = if (battPct >= 0) "$battPct%" else "–"
                expChipBatt.text = "BAT\n$pctStr $tempStr".trim()
                expChipFw.text = if (firewallOn) "VPN\nAKTIF" else "VPN\nOFF"

                styleQuickAction(expBtnRec, recording, "Rekam")
                styleQuickAction(expBtnFw, firewallOn, "Firewall")
                styleQuickAction(expBtnTorch, com.wakanakinme.aiservise.pro.ProFeaturesEngine.torchOn, "Senter")
                styleQuickAction(expBtnTimer, com.wakanakinme.aiservise.pro.ProFeaturesEngine.isTimerRunning(), "Timer")
                styleQuickAction(expBtnNight, Prefs.get(context).nightShiftEnabled(), "Night")
            }
            else -> {
                compactLeftDotSpacer.layoutParams = (compactLeftDotSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                }
                compactEqSpacer.layoutParams = (compactEqSpacer.layoutParams as LinearLayout.LayoutParams).apply {
                    width = if (recording && showRecDot) dp(18f) else 0
                }
                compactArt.visibility = GONE
                compactTitle.text = ""
                compactRightBadge.text = if (showFps && fpsState.ok()) fpsText else ""
            }
        }
    }

    private fun syncAnimLoop() {
        val needAnim = mode == MODE_MEDIA && isMediaVisible()
        if (needAnim && !animRunning && isAttachedToWindow) {
            animRunning = true
            removeCallbacks(animTick)
            post(animTick)
        } else if (!needAnim && animRunning) {
            animRunning = false
            removeCallbacks(animTick)
        }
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
            val d = resources.displayMetrics.density
            val isExpandedOrNotif = mode == MODE_EXPANDED || mode == MODE_NOTIF
            val rad = if (mode == MODE_EXPANDED) dp(26f).toFloat() else min(w, h) / 2f
            val inset = 0.5f * d
            bgRect.set(inset, inset, w - inset, h - inset)
            // Seamless smooth pitch-black OLED capsule when compact; obsidian glass when expanded
            bgPaint.color = if (mode == MODE_EXPANDED) 0xF5020305.toInt() else 0xFF000000.toInt()
            c.drawRoundRect(bgRect, rad, rad, bgPaint)

            // Ultra-subtle hairline rim so compact pill stays smooth black without harsh edges
            if (borderGrad == null || abs(lastGradH - h) > 2f || lastBorderExpanded != isExpandedOrNotif) {
                borderGrad = LinearGradient(
                    0f, 0f, 0f, h,
                    if (isExpandedOrNotif) {
                        intArrayOf(0x52FFFFFF, 0x16FFFFFF, 0x2EFFFFFF)
                    } else {
                        intArrayOf(0x18FFFFFF, 0x06FFFFFF, 0x10FFFFFF)
                    },
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                lastGradH = h
                lastBorderExpanded = isExpandedOrNotif
            }
            borderRect.set(inset, inset, w - inset, h - inset)
            borderPaint.strokeWidth = max(1f, (if (isExpandedOrNotif) 0.95f else 0.5f) * d)
            borderPaint.shader = borderGrad
            c.drawRoundRect(borderRect, rad, rad, borderPaint)

            // Subtle upper sheen only on expanded/notification glass surfaces so idle pill stays smooth pure black
            if (isExpandedOrNotif) {
                sheenPaint.strokeWidth = max(1f, 0.7f * d)
                sheenPaint.color = 0x24FFFFFF
                val sheenMargin = max(dp(12f).toFloat(), rad * 0.85f)
                if (w > sheenMargin * 2f + 8f) {
                    c.drawLine(sheenMargin, inset + 1.2f * d, w - sheenMargin, inset + 1.2f * d, sheenPaint)
                }
            }
        }
        super.dispatchDraw(c)

        // Draw tiny static right-side yellow privacy dot ("titik kuning") ONLY when recording, plus media equalizer
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        if (mode != MODE_EXPANDED && mode != MODE_NOTIF && recording && showRecDot) {
            val noRightBadge = mode == MODE_RECORDING && !(showFps && fpsState.ok())
            val dotX = if (noRightBadge) {
                (w * 0.64f).coerceAtLeast(w - dp(25f).toFloat())
            } else {
                w - dp(16.5f).toFloat()
            }
            val dotY = h / 2f
            val r = dp(2.0f).toFloat()
            dotPaint.color = 0xFFFFCC00.toInt()
            c.drawCircle(dotX, dotY, r, dotPaint)
        }
        if (mode == MODE_MEDIA && isMediaVisible()) {
            val bars = 4
            val barW = max(1.6f * d, dp(2f).toFloat())
            val gap = dp(2f).toFloat()
            val rightAnchor = w - (if (recording && showRecDot) dp(24f) else dp(10f)).toFloat()
            val totalW = bars * barW + (bars - 1) * gap
            if (rightAnchor > totalW + dp(40f)) {
                val t = SystemClock.uptimeMillis() / 160.0
                val maxBarH = h * 0.46f
                eqPaint.color = 0xFFE5E9F0.toInt()
                for (i in 0 until bars) {
                    val phase = abs(sin(t + i * 1.15)).toFloat()
                    val bh = max(dp(3f).toFloat(), maxBarH * (0.28f + 0.72f * phase))
                    val bx = rightAnchor - totalW + i * (barW + gap)
                    val top = (h - bh) / 2f
                    c.drawRoundRect(bx, top, bx + barW, top + bh, barW / 2f, barW / 2f, eqPaint)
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
        com.wakanakinme.aiservise.pro.ProFeaturesEngine.toggleTorch(context)
        torchOn = com.wakanakinme.aiservise.pro.ProFeaturesEngine.torchOn
        updateDynamicTexts()
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).roundToInt()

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
        btn.text = if (active) "● $baseLabel" else baseLabel
        btn.setTextColor(if (active) 0xFF050608.toInt() else Ui.WHITE)
        btn.background = if (active) {
            Ui.press(context, 0xFFEAECEF.toInt(), 0xFFD0D4DA.toInt(), 14f, 0, 0f)
        } else {
            Ui.press(context, 0x1EFFFFFF, 0x38FFFFFF, 14f, 0x36FFFFFF, 0.9f)
        }
    }
}
