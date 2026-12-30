package com.wakanakinme.aiservise.app

import android.Manifest
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.Context
import android.view.WindowManager
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.overlay.CutoutDetector
import com.wakanakinme.aiservise.overlay.DynamicIslandController
import com.wakanakinme.aiservise.overlay.DynamicIslandView
import com.wakanakinme.aiservise.overlay.FpsBubbleView
import com.wakanakinme.aiservise.overlay.Gestures
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.components.ChoiceOption
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaChoiceDialog
import com.wakanakinme.aiservise.ui.components.WakanaGlassBackground
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSliderRow
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.WakanaValueRow
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.delay

/** Size, transparency, colour and behaviour of the Dynamic Island and floating ball. */
class OverlaySettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        applyPeakRefreshRate()
        setContent {
            WakanaTheme {
                OverlaySettingsScreen(onBack = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyPeakRefreshRate()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverlaySettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { Prefs.get(context) }
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val wm = remember { context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager }
    var currentPhoneMode by remember {
        val (dw, dh) = CutoutDetector.readDisplayBounds(context, wm)
        mutableIntStateOf(CutoutDetector.detectOrientationMode(context, wm, dw, dh))
    }
    var selectedIslandMode by remember { mutableIntStateOf(currentPhoneMode) }
    var livePreviewOnScreen by remember { mutableStateOf(false) }

    var islandEnabled by remember { mutableStateOf(prefs.islandEnabled()) }

    // Portrait (Berdiri) — independent state
    var portEnabled by remember { mutableStateOf(prefs.islandPortEnabled()) }
    var portScale by remember { mutableIntStateOf(prefs.islandScale()) }
    var portHeightDp by remember { mutableIntStateOf(prefs.islandHeightDp()) }
    var portAlign by remember { mutableIntStateOf(prefs.islandAlign()) }
    var portOffsetX by remember { mutableIntStateOf(prefs.islandOffsetX()) }
    var portOffsetY by remember { mutableIntStateOf(prefs.islandOffsetY()) }
    var portDotPos by remember { mutableIntStateOf(prefs.islandPortDotPos()) }

    // Horizontal Kiri (ROTATION_90) — independent state
    var leftEnabled by remember { mutableStateOf(prefs.islandLeftEnabled()) }
    var leftScale by remember { mutableIntStateOf(prefs.islandLeftScale()) }
    var leftHeightDp by remember { mutableIntStateOf(prefs.islandLeftHeightDp()) }
    var leftAlign by remember { mutableIntStateOf(prefs.islandLeftAlign()) }
    var leftOffsetX by remember { mutableIntStateOf(prefs.islandLeftOffsetX()) }
    var leftOffsetY by remember { mutableIntStateOf(prefs.islandLeftOffsetY()) }
    var leftLockTouch by remember { mutableStateOf(prefs.islandLeftLockTouch()) }
    var leftDotPos by remember { mutableIntStateOf(prefs.islandLeftDotPos()) }

    // Horizontal Kanan (ROTATION_270) — independent state
    var rightEnabled by remember { mutableStateOf(prefs.islandRightEnabled()) }
    var rightScale by remember { mutableIntStateOf(prefs.islandRightScale()) }
    var rightHeightDp by remember { mutableIntStateOf(prefs.islandRightHeightDp()) }
    var rightAlign by remember { mutableIntStateOf(prefs.islandRightAlign()) }
    var rightOffsetX by remember { mutableIntStateOf(prefs.islandRightOffsetX()) }
    var rightOffsetY by remember { mutableIntStateOf(prefs.islandRightOffsetY()) }
    var rightLockTouch by remember { mutableStateOf(prefs.islandRightLockTouch()) }
    var rightDotPos by remember { mutableIntStateOf(prefs.islandRightDotPos()) }

    var islandRecDotColor by remember { mutableIntStateOf(prefs.islandRecDotColor()) }
    var islandShowRecorderDot by remember { mutableStateOf(prefs.islandShowRecorderDot()) }
    var islandRecDotAlwaysOn by remember { mutableStateOf(prefs.islandRecDotAlwaysOn()) }
    var islandShowMedia by remember { mutableStateOf(prefs.islandShowMedia()) }
    var islandMediaVideoApps by remember { mutableStateOf(prefs.islandMediaVideoApps()) }
    var islandShowNotif by remember { mutableStateOf(prefs.islandShowNotif()) }
    var islandShowFps by remember { mutableStateOf(prefs.islandShowFps()) }

    var detectedCutoutAlign by remember { mutableIntStateOf(prefs.islandCutoutAlign()) }
    var detectedCutoutRatio by remember { mutableFloatStateOf(prefs.islandCutoutXRatio()) }
    var detectedLeftRatio by remember { mutableFloatStateOf(prefs.islandCutoutLeftYRatio()) }
    var detectedRightRatio by remember { mutableFloatStateOf(prefs.islandCutoutRightYRatio()) }
    var notifListenerOk by remember { mutableStateOf(Perms.notificationListenerEnabled(context)) }
    var pendingIslandEnable by remember { mutableStateOf(false) }

    var bubbleSizeDp by remember { mutableIntStateOf(prefs.bubbleSizeDp()) }
    var bubbleOpacity by remember { mutableIntStateOf(prefs.bubbleOpacity()) }
    var bubbleTheme by remember { mutableIntStateOf(prefs.bubbleTheme()) }
    var ringEnabled by remember { mutableStateOf(prefs.ringEnabled()) }
    var tempLimit by remember { mutableIntStateOf(prefs.tempLimit()) }
    var menuScaleIndex by remember {
        val sc = prefs.menuScale()
        mutableIntStateOf(if (sc <= 92) 0 else if (sc >= 110) 2 else 1)
    }
    var menuPosition by remember { mutableIntStateOf(prefs.menuPosition()) }
    var menuPortraitY by remember { mutableIntStateOf(prefs.menuPortraitY()) }
    var showOverlayOnShot by remember { mutableStateOf(prefs.showOverlayOnShot()) }
    var showOverlayOnRecord by remember { mutableStateOf(prefs.showOverlayOnRecord()) }
    var netInfoEnabled by remember { mutableStateOf(prefs.netInfoEnabled()) }
    var netTarget by remember { mutableIntStateOf(prefs.netTarget().coerceIn(0, 2)) }
    var netHost by remember { mutableStateOf(prefs.netHost()) }
    var netHostError by remember { mutableStateOf("") }
    var netUnit by remember { mutableIntStateOf(if (prefs.netUnit() == 1) 1 else 0) }
    var gestureDouble by remember { mutableIntStateOf(prefs.gestureDouble()) }
    var gestureLong by remember { mutableIntStateOf(prefs.gestureLong()) }
    var snapToEdge by remember { mutableStateOf(prefs.snapToEdge()) }
    var showFpsNumber by remember { mutableStateOf(prefs.showFpsNumber()) }
    var hideNumberWhenUnavailable by remember { mutableStateOf(prefs.hideNumberWhenUnavailable()) }
    var restoreOnBoot by remember { mutableStateOf(prefs.restoreOnBoot()) }

    // Overlay 1: Monitor Hardware (independent)
    var hud1Enabled by remember { mutableStateOf(prefs.hud1Enabled()) }
    var hud1DetailMode by remember { mutableStateOf(prefs.hud1DetailMode()) }
    var hud1Scale by remember { mutableIntStateOf(prefs.hud1Scale()) }
    var hud1Opacity by remember { mutableIntStateOf(prefs.hud1Opacity()) }

    // Overlay 2: Grafik FPS, ms, PING, UP/DOWN (independent)
    var hud2Enabled by remember { mutableStateOf(prefs.hud2Enabled()) }
    var hud2Scale by remember { mutableIntStateOf(prefs.hud2Scale()) }
    var hud2Opacity by remember { mutableIntStateOf(prefs.hud2Opacity()) }
    var hud2ShowSignal by remember { mutableStateOf(prefs.hud2ShowSignal()) }
    var wifiLowLatency by remember { mutableStateOf(prefs.wifiLowLatencyEnabled()) }

    // Overlay 3: Monitor Proses Aplikasi (RAM in MB, CPU in %, All / Bloatware & System / User)
    var hud3Enabled by remember { mutableStateOf(prefs.hud3Enabled()) }
    var hud3Filter by remember { mutableIntStateOf(prefs.hud3Filter()) }
    var hud3Scale by remember { mutableIntStateOf(prefs.hud3Scale()) }
    var hud3Opacity by remember { mutableIntStateOf(prefs.hud3Opacity()) }
    var hud3MaxRows by remember { mutableIntStateOf(prefs.hud3MaxRows()) }
    var shellAccessOk by remember { mutableStateOf(com.wakanakinme.aiservise.shizuku.ShizukuManager.hasShellAccess(context)) }

    // Auto Tap (1..20 sequential targets, ms interval, 2s human-touch auto pause)
    var autoTapEnabled by remember { mutableStateOf(prefs.autoTapEnabled()) }
    var autoTapIntervalMs by remember { mutableIntStateOf(prefs.autoTapIntervalMs()) }
    var autoTapHumanPauseOn by remember { mutableStateOf(prefs.autoTapHumanPauseEnabled()) }
    var autoTapHumanPauseMs by remember { mutableIntStateOf(prefs.autoTapHumanPauseMs()) }
    var autoTapTargetCount by remember { mutableIntStateOf(prefs.autoTapTargets().size.coerceAtLeast(1)) }

    var overlayRunning by remember { mutableStateOf(OverlayService.running) }
    var overlayHidden by remember { mutableStateOf(OverlayService.isHidden()) }

    var alertHot by remember { mutableStateOf(false) }
    var alertCharge by remember { mutableStateOf(false) }
    var alertTriggerId by remember { mutableIntStateOf(0) }
    var activeGestureDialog by remember { mutableStateOf<Boolean?>(null) } // true = double tap, false = long press

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(alertTriggerId) {
        if (alertTriggerId > 0) {
            delay(15_000)
            alertHot = false
            alertCharge = false
        }
    }

    LaunchedEffect(selectedIslandMode, livePreviewOnScreen) {
        DynamicIslandController.previewModeOverride = if (livePreviewOnScreen) selectedIslandMode else null
        OverlayService.applyNow()
    }

    DisposableEffect(view) {
        view.post {
            CutoutDetector.detectAndSave(view)
            val (dw, dh) = CutoutDetector.readDisplayBounds(context, wm)
            currentPhoneMode = CutoutDetector.detectOrientationMode(context, wm, dw, dh)
            detectedCutoutAlign = prefs.islandCutoutAlign()
            detectedCutoutRatio = prefs.islandCutoutXRatio()
            detectedLeftRatio = prefs.islandCutoutLeftYRatio()
            detectedRightRatio = prefs.islandCutoutRightYRatio()
        }
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            CutoutDetector.detectAndSave(v)
            val (dw, dh) = CutoutDetector.readDisplayBounds(context, wm)
            currentPhoneMode = CutoutDetector.detectOrientationMode(context, wm, dw, dh)
            detectedCutoutAlign = prefs.islandCutoutAlign()
            detectedCutoutRatio = prefs.islandCutoutXRatio()
            detectedLeftRatio = prefs.islandCutoutLeftYRatio()
            detectedRightRatio = prefs.islandCutoutRightYRatio()
            insets
        }
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
            DynamicIslandController.previewModeOverride = null
            OverlayService.applyNow()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayRunning = OverlayService.running
                overlayHidden = OverlayService.isHidden()
                notifListenerOk = Perms.notificationListenerEnabled(context)
                val (dw, dh) = CutoutDetector.readDisplayBounds(context, wm)
                currentPhoneMode = CutoutDetector.detectOrientationMode(context, wm, dw, dh)
                portOffsetX = prefs.islandOffsetX()
                portOffsetY = prefs.islandOffsetY()
                leftOffsetX = prefs.islandLeftOffsetX()
                leftOffsetY = prefs.islandLeftOffsetY()
                rightOffsetX = prefs.islandRightOffsetX()
                rightOffsetY = prefs.islandRightOffsetY()
                islandMediaVideoApps = prefs.islandMediaVideoApps()
                hud1Enabled = prefs.hud1Enabled()
                hud1DetailMode = prefs.hud1DetailMode()
                hud1Scale = prefs.hud1Scale()
                hud1Opacity = prefs.hud1Opacity()
                hud2Enabled = prefs.hud2Enabled()
                hud2Scale = prefs.hud2Scale()
                hud2Opacity = prefs.hud2Opacity()
                hud2ShowSignal = prefs.hud2ShowSignal()
                wifiLowLatency = prefs.wifiLowLatencyEnabled()
                hud3Enabled = prefs.hud3Enabled()
                hud3Filter = prefs.hud3Filter()
                hud3Scale = prefs.hud3Scale()
                hud3Opacity = prefs.hud3Opacity()
                hud3MaxRows = prefs.hud3MaxRows()
                shellAccessOk = com.wakanakinme.aiservise.shizuku.ShizukuManager.hasShellAccess(context)
                autoTapEnabled = prefs.autoTapEnabled()
                autoTapIntervalMs = prefs.autoTapIntervalMs()
                autoTapHumanPauseOn = prefs.autoTapHumanPauseEnabled()
                autoTapHumanPauseMs = prefs.autoTapHumanPauseMs()
                autoTapTargetCount = prefs.autoTapTargets().size.coerceAtLeast(1)
                if (pendingIslandEnable && Perms.canDrawOverlays(context)) {
                    pendingIslandEnable = false
                    islandEnabled = true
                    prefs.setIslandEnabled(true)
                    OverlayService.syncOrStop(context)
                    OverlayService.applyNow()
                } else {
                    islandEnabled = prefs.islandEnabled()
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                alertHot = false
                alertCharge = false
                if (livePreviewOnScreen) {
                    livePreviewOnScreen = false
                }
                DynamicIslandController.previewModeOverride = null
                OverlayService.applyNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    WakanaGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.overlay_settings_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("overlay_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color(0xAA0C0F14),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Dynamic Island (iPhone 18 Pro Max Style)
                val phoneModeLabel = when (currentPhoneMode) {
                    CutoutDetector.MODE_LAND_LEFT -> "Miring Kiri"
                    CutoutDetector.MODE_LAND_RIGHT -> "Miring Kanan"
                    else -> "Berdiri (Portrait)"
                }
                val selectedModeName = when (selectedIslandMode) {
                    CutoutDetector.MODE_LAND_LEFT -> "Miring Kiri"
                    CutoutDetector.MODE_LAND_RIGHT -> "Miring Kanan"
                    else -> "Berdiri"
                }

                val activeTabEnabled = when (selectedIslandMode) {
                    CutoutDetector.MODE_LAND_LEFT -> leftEnabled
                    CutoutDetector.MODE_LAND_RIGHT -> rightEnabled
                    else -> portEnabled
                }
                val activeTabScale = when (selectedIslandMode) {
                    CutoutDetector.MODE_LAND_LEFT -> leftScale
                    CutoutDetector.MODE_LAND_RIGHT -> rightScale
                    else -> portScale
                }
                val activeTabHeight = when (selectedIslandMode) {
                    CutoutDetector.MODE_LAND_LEFT -> leftHeightDp
                    CutoutDetector.MODE_LAND_RIGHT -> rightHeightDp
                    else -> portHeightDp
                }

                WakanaCard {
                    WakanaSectionTitle("Dynamic Island (iPhone 17 / 18 Pro Max)")
                    Spacer(modifier = Modifier.height(6.dp))

                    WakanaSwitchRow(
                        title = "Aktifkan Dynamic Island",
                        subtitle = "Posisi HP sekarang: $phoneModeLabel · Saat pratinjau mati, Island otomatis mengikuti posisi HP.",
                        checked = islandEnabled,
                        onCheckedChange = { checked ->
                            if (checked && !Perms.canDrawOverlays(context)) {
                                pendingIslandEnable = true
                                Toast.makeText(
                                    context,
                                    "Izinkan tampilan di atas aplikasi lain agar Dynamic Island dapat muncul.",
                                    Toast.LENGTH_LONG,
                                ).show()
                                Perms.launch(context, Perms.overlaySettings(context))
                            } else {
                                if (checked && Build.VERSION.SDK_INT >= 33 && !Perms.notificationsGranted(context)) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                CutoutDetector.detectAndSave(view)
                                detectedCutoutAlign = prefs.islandCutoutAlign()
                                detectedCutoutRatio = prefs.islandCutoutXRatio()
                                detectedLeftRatio = prefs.islandCutoutLeftYRatio()
                                detectedRightRatio = prefs.islandCutoutRightYRatio()
                                islandEnabled = checked
                                prefs.setIslandEnabled(checked)
                                OverlayService.syncOrStop(context)
                                OverlayService.applyNow()
                            }
                        },
                        switchTestTag = "island_enable_switch",
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pilih mode yang ingin diatur (terpisah total)",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Berdiri", "Miring Kiri", "Miring Kanan"),
                        selectedIndex = selectedIslandMode.coerceIn(0, 2),
                        onSelected = { idx ->
                            selectedIslandMode = idx
                        },
                        testTagPrefix = "island_mode_tab",
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Orientation-specific Live Mockup Box
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF0A0D12), Color(0xFF040508)),
                                ),
                            )
                            .border(1.dp, WakanaPalette.GlassEdgeBottom, RoundedCornerShape(22.dp)),
                    ) {
                        val previewW = maxWidth
                        val previewH = maxHeight
                        val pillAlpha = if (activeTabEnabled) 1f else 0.28f
                        val punchSize = 9.dp
                        val pillScale = (activeTabScale / 100f).coerceIn(0.65f, 1.5f)
                        val dotColor = Color(DynamicIslandView.recDotColorValue(islandRecDotColor))

                        if (selectedIslandMode == CutoutDetector.MODE_PORTRAIT) {
                            val effectiveAlign = if (portAlign == 0) detectedCutoutAlign else portAlign
                            val cameraRatio = when (effectiveAlign) {
                                1 -> if (portAlign == 0) detectedCutoutRatio.coerceIn(0.08f, 0.35f) else 0.16f
                                3 -> if (portAlign == 0) detectedCutoutRatio.coerceIn(0.65f, 0.92f) else 0.84f
                                else -> if (portAlign == 0) detectedCutoutRatio.coerceIn(0.35f, 0.65f) else 0.50f
                            }
                            val pillW = (84.dp * pillScale).coerceAtMost(previewW - 24.dp)
                            val pillH = (portHeightDp * 0.82f).coerceIn(18f, 40f).dp
                            val punchX = (previewW - punchSize) * cameraRatio
                            val basePillX = (previewW - pillW) * cameraRatio
                            val scaledOx = (portOffsetX * 0.42f).dp
                            val scaledOy = (6f + (portOffsetY - 6) * 0.28f).coerceIn(2f, 64f).dp
                            val clampedPillX = (basePillX + scaledOx).coerceIn(8.dp, (previewW - pillW - 8.dp).coerceAtLeast(8.dp))

                            Box(
                                modifier = Modifier
                                    .offset(x = punchX, y = 8.dp)
                                    .size(punchSize)
                                    .clip(CircleShape)
                                    .border(0.8.dp, Color(0x3CA0B0C8), CircleShape),
                            )

                            Box(
                                modifier = Modifier
                                    .offset(x = clampedPillX, y = scaledOy)
                                    .size(width = pillW, height = pillH)
                                    .clip(CircleShape)
                                    .background(Color(0xFF000000).copy(alpha = pillAlpha))
                                    .border(0.6.dp, Color(0x2AFFFFFF).copy(alpha = pillAlpha), CircleShape),
                            ) {
                                if (islandShowFps) {
                                    Text(
                                        text = "120",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WakanaPalette.Silver.copy(alpha = pillAlpha),
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .padding(end = 9.dp),
                                    )
                                }
                                if (islandShowRecorderDot) {
                                    val dotFrac = portDotPos.coerceIn(0, 100) / 100f
                                    val minDotX = 7.dp
                                    val maxDotX = (pillW - 11.dp).coerceAtLeast(minDotX)
                                    val dotX = minDotX + (maxDotX - minDotX) * dotFrac
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .offset(x = dotX)
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(dotColor.copy(alpha = pillAlpha)),
                                    )
                                }
                            }
                        } else {
                            val isLeft = selectedIslandMode == CutoutDetector.MODE_LAND_LEFT
                            val tabAlign = if (isLeft) leftAlign else rightAlign
                            val tabOx = if (isLeft) leftOffsetX else rightOffsetX
                            val tabOy = if (isLeft) leftOffsetY else rightOffsetY
                            val tabDotPos = if (isLeft) leftDotPos else rightDotPos
                            val camYRatio = when (tabAlign) {
                                1 -> 0.16f
                                2 -> 0.50f
                                3 -> 0.84f
                                else -> {
                                    val cached = if (isLeft) detectedLeftRatio else detectedRightRatio
                                    if (cached in 0.05f..0.95f) cached
                                    else if (isLeft) (1f - detectedCutoutRatio).coerceIn(0.12f, 0.88f)
                                    else detectedCutoutRatio.coerceIn(0.12f, 0.88f)
                                }
                            }
                            val pillW = (activeTabHeight * 0.78f).coerceIn(16f, 38f).dp
                            val pillH = (74.dp * pillScale).coerceAtMost(previewH - 22.dp)
                            val insetDp = (8f + tabOx * 0.35f).coerceIn(4f, 64f).dp
                            val pillX = if (isLeft) insetDp else (previewW - pillW - insetDp).coerceAtLeast(4.dp)
                            val punchX = if (isLeft) 10.dp else previewW - 10.dp - punchSize
                            val punchY = (previewH - punchSize) * camYRatio
                            val basePillY = (previewH - pillH) * camYRatio
                            val clampedPillY = (basePillY + (tabOy * 0.24f).dp).coerceIn(6.dp, (previewH - pillH - 6.dp).coerceAtLeast(6.dp))

                            Box(
                                modifier = Modifier
                                    .offset(x = punchX, y = punchY)
                                    .size(punchSize)
                                    .clip(CircleShape)
                                    .border(0.8.dp, Color(0x3CA0B0C8), CircleShape),
                            )

                            Box(
                                modifier = Modifier
                                    .offset(x = pillX, y = clampedPillY)
                                    .size(width = pillW, height = pillH)
                                    .clip(CircleShape)
                                    .background(Color(0xFF000000).copy(alpha = pillAlpha))
                                    .border(0.6.dp, Color(0x2AFFFFFF).copy(alpha = pillAlpha), CircleShape),
                            ) {
                                if (islandShowFps) {
                                    Text(
                                        text = "120",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WakanaPalette.Silver.copy(alpha = pillAlpha),
                                        modifier = Modifier
                                            .align(if (tabDotPos < 50) Alignment.BottomCenter else Alignment.TopCenter)
                                            .padding(vertical = 6.dp),
                                    )
                                }
                                if (islandShowRecorderDot) {
                                    val dotFrac = tabDotPos.coerceIn(0, 100) / 100f
                                    val minDotY = 7.dp
                                    val maxDotY = (pillH - 11.dp).coerceAtLeast(minDotY)
                                    val dotY = minDotY + (maxDotY - minDotY) * dotFrac
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(y = dotY)
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(dotColor.copy(alpha = pillAlpha)),
                                    )
                                }
                            }
                        }

                        val previewCaption = if (!activeTabEnabled) {
                            "Mode $selectedModeName nonaktif — Island sembunyi saat HP di posisi ini"
                        } else {
                            "Pratinjau $selectedModeName · Panjang $activeTabScale% · Tebal ${activeTabHeight}dp"
                        }
                        Text(
                            text = previewCaption,
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSwitchRow(
                        title = "Pratinjau langsung di layar",
                        subtitle = "Saat nyala: Island asli sementara mengunci mode $selectedModeName untuk dicocokkan ke kamera. Saat mati: otomatis pakai mode posisi HP sekarang.",
                        checked = livePreviewOnScreen,
                        onCheckedChange = { on ->
                            livePreviewOnScreen = on
                            DynamicIslandController.previewModeOverride = if (on) selectedIslandMode else null
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_live_preview_switch",
                    )

                    WakanaHairline()

                    when (selectedIslandMode) {
                        CutoutDetector.MODE_LAND_LEFT -> {
                            WakanaSwitchRow(
                                title = "Aktifkan di Miring Kiri",
                                subtitle = "Jika mati, Dynamic Island sembunyi otomatis saat HP diputar ke kiri.",
                                checked = leftEnabled,
                                onCheckedChange = {
                                    leftEnabled = it
                                    prefs.setIslandLeftEnabled(it)
                                    OverlayService.applyNow()
                                },
                                switchTestTag = "island_left_enable_switch",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Posisi kamera Miring Kiri",
                                style = MaterialTheme.typography.bodySmall,
                                color = WakanaPalette.Mist,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSegmented(
                                options = listOf("Auto", "Atas", "Tengah", "Bawah"),
                                selectedIndex = leftAlign.coerceIn(0, 3),
                                onSelected = { idx ->
                                    leftAlign = idx
                                    prefs.setIslandLeftAlign(idx)
                                    OverlayService.applyNow()
                                },
                                testTagPrefix = "island_left_align",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSliderRow(
                                label = "Panjang tompel (Kiri)",
                                value = leftScale,
                                min = 65,
                                max = 150,
                                unit = "%",
                                onValueChange = {
                                    leftScale = it
                                    prefs.setIslandLeftScale(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_left_scale_slider",
                            )
                            WakanaSliderRow(
                                label = "Besar / Tebal (Kiri)",
                                value = leftHeightDp,
                                min = 20,
                                max = 48,
                                unit = "dp",
                                onValueChange = {
                                    leftHeightDp = it
                                    prefs.setIslandLeftHeightDp(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_left_height_slider",
                            )
                            WakanaSliderRow(
                                label = "Jarak tepi kiri (X)",
                                value = leftOffsetX,
                                min = -30,
                                max = 140,
                                unit = "dp",
                                onValueChange = {
                                    leftOffsetX = it
                                    prefs.setIslandLeftOffsetX(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_left_offset_x_slider",
                            )
                            WakanaSliderRow(
                                label = "Geser atas/bawah (Y)",
                                value = leftOffsetY,
                                min = -180,
                                max = 180,
                                unit = "dp",
                                onValueChange = {
                                    leftOffsetY = it
                                    prefs.setIslandLeftOffsetY(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_left_offset_y_slider",
                            )
                            WakanaSliderRow(
                                label = "Posisi titik rekam (Atas ↕ Bawah)",
                                value = leftDotPos,
                                min = 0,
                                max = 100,
                                unit = "%",
                                onValueChange = {
                                    leftDotPos = it
                                    prefs.setIslandLeftDotPos(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_left_dot_pos_slider",
                            )
                            WakanaSwitchRow(
                                title = "Tembus sentuhan di Miring Kiri (Anti-Senggol)",
                                subtitle = "Sentuhan langsung tembus ke game/layar di bawah tompel saat miring kiri.",
                                checked = leftLockTouch,
                                onCheckedChange = {
                                    leftLockTouch = it
                                    prefs.setIslandLeftLockTouch(it)
                                    OverlayService.applyNow()
                                },
                                switchTestTag = "island_left_lock_switch",
                            )
                        }
                        CutoutDetector.MODE_LAND_RIGHT -> {
                            WakanaSwitchRow(
                                title = "Aktifkan di Miring Kanan",
                                subtitle = "Jika mati, Dynamic Island sembunyi otomatis saat HP diputar ke kanan.",
                                checked = rightEnabled,
                                onCheckedChange = {
                                    rightEnabled = it
                                    prefs.setIslandRightEnabled(it)
                                    OverlayService.applyNow()
                                },
                                switchTestTag = "island_right_enable_switch",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Posisi kamera Miring Kanan",
                                style = MaterialTheme.typography.bodySmall,
                                color = WakanaPalette.Mist,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSegmented(
                                options = listOf("Auto", "Atas", "Tengah", "Bawah"),
                                selectedIndex = rightAlign.coerceIn(0, 3),
                                onSelected = { idx ->
                                    rightAlign = idx
                                    prefs.setIslandRightAlign(idx)
                                    OverlayService.applyNow()
                                },
                                testTagPrefix = "island_right_align",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSliderRow(
                                label = "Panjang tompel (Kanan)",
                                value = rightScale,
                                min = 65,
                                max = 150,
                                unit = "%",
                                onValueChange = {
                                    rightScale = it
                                    prefs.setIslandRightScale(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_right_scale_slider",
                            )
                            WakanaSliderRow(
                                label = "Besar / Tebal (Kanan)",
                                value = rightHeightDp,
                                min = 20,
                                max = 48,
                                unit = "dp",
                                onValueChange = {
                                    rightHeightDp = it
                                    prefs.setIslandRightHeightDp(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_right_height_slider",
                            )
                            WakanaSliderRow(
                                label = "Jarak tepi kanan (X)",
                                value = rightOffsetX,
                                min = -30,
                                max = 140,
                                unit = "dp",
                                onValueChange = {
                                    rightOffsetX = it
                                    prefs.setIslandRightOffsetX(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_right_offset_x_slider",
                            )
                            WakanaSliderRow(
                                label = "Geser atas/bawah (Y)",
                                value = rightOffsetY,
                                min = -180,
                                max = 180,
                                unit = "dp",
                                onValueChange = {
                                    rightOffsetY = it
                                    prefs.setIslandRightOffsetY(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_right_offset_y_slider",
                            )
                            WakanaSliderRow(
                                label = "Posisi titik rekam (Atas ↕ Bawah)",
                                value = rightDotPos,
                                min = 0,
                                max = 100,
                                unit = "%",
                                onValueChange = {
                                    rightDotPos = it
                                    prefs.setIslandRightDotPos(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_right_dot_pos_slider",
                            )
                            WakanaSwitchRow(
                                title = "Tembus sentuhan di Miring Kanan (Anti-Senggol)",
                                subtitle = "Sentuhan langsung tembus ke game/layar di bawah tompel saat miring kanan.",
                                checked = rightLockTouch,
                                onCheckedChange = {
                                    rightLockTouch = it
                                    prefs.setIslandRightLockTouch(it)
                                    OverlayService.applyNow()
                                },
                                switchTestTag = "island_right_lock_switch",
                            )
                        }
                        else -> {
                            WakanaSwitchRow(
                                title = "Aktifkan di Berdiri (Vertical)",
                                subtitle = "Jika mati, Dynamic Island sembunyi otomatis saat HP berdiri.",
                                checked = portEnabled,
                                onCheckedChange = {
                                    portEnabled = it
                                    prefs.setIslandPortEnabled(it)
                                    OverlayService.applyNow()
                                },
                                switchTestTag = "island_port_enable_switch",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Posisi kamera Berdiri",
                                style = MaterialTheme.typography.bodySmall,
                                color = WakanaPalette.Mist,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSegmented(
                                options = listOf("Auto", "Kiri", "Tengah", "Kanan"),
                                selectedIndex = portAlign.coerceIn(0, 3),
                                onSelected = { idx ->
                                    portAlign = idx
                                    prefs.setIslandAlign(idx)
                                    OverlayService.applyNow()
                                },
                                testTagPrefix = "island_align",
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaSliderRow(
                                label = "Panjang tompel (Berdiri)",
                                value = portScale,
                                min = 65,
                                max = 150,
                                unit = "%",
                                onValueChange = {
                                    portScale = it
                                    prefs.setIslandScale(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_scale_slider",
                            )
                            WakanaSliderRow(
                                label = "Besar / Tebal (Berdiri)",
                                value = portHeightDp,
                                min = 20,
                                max = 48,
                                unit = "dp",
                                onValueChange = {
                                    portHeightDp = it
                                    prefs.setIslandHeightDp(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_height_slider",
                            )
                            WakanaSliderRow(
                                label = "Geser X (Berdiri)",
                                value = portOffsetX,
                                min = -150,
                                max = 150,
                                unit = "dp",
                                onValueChange = {
                                    portOffsetX = it
                                    prefs.setIslandOffsetX(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_offset_x_slider",
                            )
                            WakanaSliderRow(
                                label = "Geser Y (Berdiri)",
                                value = portOffsetY,
                                min = -12,
                                max = 140,
                                unit = "dp",
                                onValueChange = {
                                    portOffsetY = it
                                    prefs.setIslandOffsetY(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_offset_y_slider",
                            )
                            WakanaSliderRow(
                                label = "Posisi titik rekam (50% = tengah)",
                                value = portDotPos,
                                min = 0,
                                max = 100,
                                unit = "%",
                                onValueChange = {
                                    portDotPos = it
                                    prefs.setIslandPortDotPos(it)
                                    OverlayService.applyNow()
                                },
                                sliderTestTag = "island_port_dot_pos_slider",
                            )
                        }
                    }

                    WakanaHairline()
                    Text(
                        text = "Warna titik indikator rekam (gaya iPhone)",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Oranye", "Kuning", "Merah", "Hijau"),
                        selectedIndex = islandRecDotColor.coerceIn(0, 3),
                        onSelected = { idx ->
                            islandRecDotColor = idx
                            prefs.setIslandRecDotColor(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "island_dot_color",
                    )

                    WakanaHairline()
                    WakanaSwitchRow(
                        title = "Titik indikator rekam & mirroring / share layar",
                        subtitle = "Otomatis menyala saat merekam layar, mirroring (scrcpy/Miracast/HDMI/Cast), atau share screen — mirip indikator iPhone.",
                        checked = islandShowRecorderDot,
                        onCheckedChange = {
                            islandShowRecorderDot = it
                            prefs.setIslandShowRecorderDot(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_rec_dot_switch",
                    )
                    if (islandShowRecorderDot) {
                        WakanaSwitchRow(
                            title = "Titik rekam selalu aktif",
                            subtitle = "Biarkan titik indikator terus menyala di Island meski sedang tidak merekam layar atau mirroring.",
                            checked = islandRecDotAlwaysOn,
                            onCheckedChange = {
                                islandRecDotAlwaysOn = it
                                prefs.setIslandRecDotAlwaysOn(it)
                                OverlayService.applyNow()
                            },
                            switchTestTag = "island_rec_dot_always_on_switch",
                        )
                    }
                    WakanaSwitchRow(
                        title = "Kontrol musik & visualizer",
                        subtitle = "Gelombang suara & tombol Putar/Jeda/Lanjut saat pemutar musik aktif.",
                        checked = islandShowMedia,
                        onCheckedChange = {
                            islandShowMedia = it
                            prefs.setIslandShowMedia(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_media_switch",
                    )
                    if (islandShowMedia) {
                        WakanaSwitchRow(
                            title = "Sertakan aplikasi video (YouTube, TikTok)",
                            subtitle = "Bawaan mati agar game, beranda, YouTube & TikTok tidak memicu equalizer. Nyalakan bila ingin animasi tampil saat video diputar.",
                            checked = islandMediaVideoApps,
                            onCheckedChange = {
                                islandMediaVideoApps = it
                                prefs.setIslandMediaVideoApps(it)
                                OverlayService.applyNow()
                            },
                            switchTestTag = "island_media_video_switch",
                        )
                    }
                    WakanaSwitchRow(
                        title = "Logo notifikasi masuk (Mode Privasi)",
                        subtitle = "Hanya menampilkan logo aplikasi tanpa teks atau isi pesan (WhatsApp/chat aman).",
                        checked = islandShowNotif,
                        onCheckedChange = {
                            islandShowNotif = it
                            prefs.setIslandShowNotif(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_notif_switch",
                    )
                    WakanaSwitchRow(
                        title = "Angka FPS di Island",
                        subtitle = "Tampilkan FPS real-time di dalam tompel.",
                        checked = islandShowFps,
                        onCheckedChange = {
                            islandShowFps = it
                            prefs.setIslandShowFps(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_fps_switch",
                    )

                    WakanaHairline()
                    WakanaStatusRow(
                        title = "Akses Notifikasi & Media",
                        subtitle = if (notifListenerOk) {
                            "Aktif — kontrol musik & pop-up logo notifikasi tersambung."
                        } else {
                            "Opsional agar Dynamic Island dapat menampilkan lagu aktif dan logo notifikasi masuk."
                        },
                        ready = notifListenerOk,
                        fixLabel = if (notifListenerOk) null else "Izinkan",
                        onFix = if (notifListenerOk) null else {
                            { Perms.launch(context, Perms.notificationListenerSettings()) }
                        },
                        fixTestTag = "island_notif_listener_fix",
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaButton(
                        text = "Reset posisi & ukuran semua mode",
                        primary = false,
                        onClick = {
                            portEnabled = true
                            portAlign = 0
                            portScale = 100
                            portHeightDp = 28
                            portOffsetX = 0
                            portOffsetY = 6
                            portDotPos = 58
                            leftEnabled = true
                            leftAlign = 0
                            leftScale = 100
                            leftHeightDp = 28
                            leftOffsetX = 0
                            leftOffsetY = 0
                            leftLockTouch = false
                            leftDotPos = 40
                            rightEnabled = true
                            rightAlign = 0
                            rightScale = 100
                            rightHeightDp = 28
                            rightOffsetX = 0
                            rightOffsetY = 0
                            rightLockTouch = false
                            rightDotPos = 60
                            islandRecDotColor = 0

                            prefs.setIslandPortEnabled(true)
                            prefs.setIslandAlign(0)
                            prefs.setIslandScale(100)
                            prefs.setIslandHeightDp(28)
                            prefs.setIslandOffsetX(0)
                            prefs.setIslandOffsetY(6)
                            prefs.setIslandPortDotPos(58)

                            prefs.setIslandLeftEnabled(true)
                            prefs.setIslandLeftAlign(0)
                            prefs.setIslandLeftScale(100)
                            prefs.setIslandLeftHeightDp(28)
                            prefs.setIslandLeftOffsetX(0)
                            prefs.setIslandLeftOffsetY(0)
                            prefs.setIslandLeftLockTouch(false)
                            prefs.setIslandLeftDotPos(40)

                            prefs.setIslandRightEnabled(true)
                            prefs.setIslandRightAlign(0)
                            prefs.setIslandRightScale(100)
                            prefs.setIslandRightHeightDp(28)
                            prefs.setIslandRightOffsetX(0)
                            prefs.setIslandRightOffsetY(0)
                            prefs.setIslandRightLockTouch(false)
                            prefs.setIslandRightDotPos(60)

                            prefs.setIslandRecDotColor(0)
                            prefs.clearIslandCutoutCache()
                            CutoutDetector.detectAndSave(view)
                            detectedCutoutAlign = prefs.islandCutoutAlign()
                            detectedCutoutRatio = prefs.islandCutoutXRatio()
                            detectedLeftRatio = prefs.islandCutoutLeftYRatio()
                            detectedRightRatio = prefs.islandCutoutRightYRatio()
                            OverlayService.applyNow()
                        },
                        modifier = Modifier.testTag("island_reset_pos_button"),
                    )
                }

                // Overlay 1: Monitor Hardware HUD (independent)
                WakanaCard {
                    WakanaSectionTitle("Overlay 1: Monitor Hardware (CPU / GPU / Baterai)")
                    WakanaSwitchRow(
                        title = "Aktifkan Overlay Monitor Hardware",
                        subtitle = "Ketuk overlay untuk pindah antara tampilan 3 ring normal & mode detail (RAM/Swap, cluster, core, FPS desimal, daya W). Saat mati, 0% beban baterai.",
                        checked = hud1Enabled,
                        onCheckedChange = { on ->
                            if (on && !Perms.canDrawOverlays(context)) {
                                Perms.launch(context, Perms.overlaySettings(context))
                                Toast.makeText(context, "Izinkan tampil di atas aplikasi lain dulu", Toast.LENGTH_SHORT).show()
                            } else {
                                hud1Enabled = on
                                prefs.setHud1Enabled(on)
                                OverlayService.syncOrStop(context)
                            }
                        },
                        switchTestTag = "hud1_enabled_switch",
                    )
                    WakanaSwitchRow(
                        title = "Mode Detail bawaan",
                        subtitle = "Menampilkan #RAM (RAM & Swap), #CPU, frekuensi cluster, beban per core, #FPS desimal, dan #PWR.",
                        checked = hud1DetailMode,
                        onCheckedChange = { detail ->
                            hud1DetailMode = detail
                            prefs.setHud1DetailMode(detail)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "hud1_detail_switch",
                    )
                    WakanaSliderRow(
                        label = "Ukuran",
                        value = hud1Scale,
                        min = 30,
                        max = 160,
                        unit = "%",
                        onValueChange = {
                            hud1Scale = it
                            prefs.setHud1Scale(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud1_scale_slider",
                    )
                    WakanaSliderRow(
                        label = "Transparansi",
                        value = hud1Opacity,
                        min = 15,
                        max = 100,
                        unit = "%",
                        onValueChange = {
                            hud1Opacity = it
                            prefs.setHud1Opacity(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud1_opacity_slider",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaButton(
                        text = "Reset posisi Overlay 1",
                        primary = false,
                        onClick = {
                            prefs.setHud1Pos(0.06f, 0.14f)
                            OverlayService.applyNow()
                        },
                        modifier = Modifier.testTag("hud1_reset_pos_button"),
                    )
                    com.wakanakinme.aiservise.ui.components.HardwareVirtualSensorControls(
                        prefs = prefs,
                        hud1Active = hud1Enabled,
                        testTagPrefix = "hud1",
                        onFeedback = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
                    )
                }

                // Overlay 2: FPS, ms, PING, UP/DOWN & Grafik FPS (independent)
                WakanaCard {
                    WakanaSectionTitle("Overlay 2: Grafik FPS, ms & Jaringan")
                    WakanaSwitchRow(
                        title = "Aktifkan Overlay Grafik FPS & Net",
                        subtitle = "Overlay terpisah menampilkan FPS desimal, frame time ms, PING, UP/DOWN, dan grafik FPS real-time. Saat mati, 0% beban baterai.",
                        checked = hud2Enabled,
                        onCheckedChange = { on ->
                            if (on && !Perms.canDrawOverlays(context)) {
                                Perms.launch(context, Perms.overlaySettings(context))
                                Toast.makeText(context, "Izinkan tampil di atas aplikasi lain dulu", Toast.LENGTH_SHORT).show()
                            } else {
                                hud2Enabled = on
                                prefs.setHud2Enabled(on)
                                OverlayService.syncOrStop(context)
                            }
                        },
                        switchTestTag = "hud2_enabled_switch",
                    )
                    WakanaSliderRow(
                        label = "Ukuran",
                        value = hud2Scale,
                        min = 30,
                        max = 160,
                        unit = "%",
                        onValueChange = {
                            hud2Scale = it
                            prefs.setHud2Scale(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud2_scale_slider",
                    )
                    WakanaSliderRow(
                        label = "Transparansi",
                        value = hud2Opacity,
                        min = 15,
                        max = 100,
                        unit = "%",
                        onValueChange = {
                            hud2Opacity = it
                            prefs.setHud2Opacity(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud2_opacity_slider",
                    )
                    WakanaSwitchRow(
                        title = "Tampilkan sinyal (dBm) & Jitter (±ms)",
                        subtitle = "Menambah baris angka sinyal Wi-Fi (-dBm), band (5G/2.4G), dan kestabilan ping (±ms) di Overlay 2.",
                        checked = hud2ShowSignal || wifiLowLatency,
                        onCheckedChange = {
                            hud2ShowSignal = it
                            prefs.setHud2ShowSignal(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "hud2_signal_switch",
                    )
                    WakanaSwitchRow(
                        title = "Mode Wi-Fi Low-Latency (Cloud Game)",
                        subtitle = "Mengunci chip Wi-Fi agar tidak masuk mode hemat daya selama bermain, membantu menekan lonjakan ping & jitter.",
                        checked = wifiLowLatency,
                        onCheckedChange = { on ->
                            wifiLowLatency = on
                            prefs.setWifiLowLatencyEnabled(on)
                            com.wakanakinme.aiservise.pro.WifiLowLatencyEngine.sync(context)
                            OverlayService.syncOrStop(context)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "hud2_low_latency_switch",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaButton(
                        text = "Reset posisi Overlay 2",
                        primary = false,
                        onClick = {
                            prefs.setHud2Pos(0.50f, 0.08f)
                            OverlayService.applyNow()
                        },
                        modifier = Modifier.testTag("hud2_reset_pos_button"),
                    )
                }

                // Overlay 3: Monitor Proses Aplikasi (RAM MB, CPU %, filter Bloatware/Sistem/Semua/Sendiri)
                WakanaCard {
                    WakanaSectionTitle("Overlay 3: Monitor Proses Aplikasi (RAM MB & CPU %)")
                    WakanaSwitchRow(
                        title = "Aktifkan Overlay Proses Aplikasi",
                        subtitle = "Menampilkan proses aplikasi berjalan dengan RAM dalam angka MB (bukan persen) dan penggunaan CPU (%). Ketuk overlay untuk ganti filter cepat. Saat mati, berhenti total (0% RAM/CPU/GPU/baterai).",
                        checked = hud3Enabled,
                        onCheckedChange = { on ->
                            if (on && !Perms.canDrawOverlays(context)) {
                                Perms.launch(context, Perms.overlaySettings(context))
                                Toast.makeText(context, "Izinkan tampil di atas aplikasi lain dulu", Toast.LENGTH_SHORT).show()
                            } else {
                                hud3Enabled = on
                                prefs.setHud3Enabled(on)
                                OverlayService.syncOrStop(context)
                            }
                        },
                        switchTestTag = "hud3_enabled_switch",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaStatusRow(
                        title = "Akses baca proses (Shizuku / Root)",
                        subtitle = if (shellAccessOk) "Aktif" else "Belum aktif",
                        ready = shellAccessOk,
                    )
                    if (!shellAccessOk) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Android membatasi pembacaan RAM/CPU aplikasi lain tanpa Shizuku atau Root. Aktifkan Shizuku/Root agar daftar proses asli muncul.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Filter aplikasi yang ditampilkan",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSegmented(
                        options = listOf("Semua", "Bloat/Sys", "App Sendiri"),
                        selectedIndex = hud3Filter.coerceIn(0, 2),
                        onSelected = { idx ->
                            hud3Filter = idx
                            prefs.setHud3Filter(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "hud3_filter",
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (hud3Filter) {
                            1 -> "Menampilkan bloatware bawaan XOS/Transsion (label XOS) dan aplikasi sistem (label SYS)."
                            2 -> "Hanya menampilkan aplikasi yang dipasang sendiri (label APP)."
                            else -> "Menampilkan semua aplikasi berjalan: bloatware XOS, sistem, dan aplikasi sendiri."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Jumlah baris maksimum",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val rowChoices = listOf(5, 7, 10, 12)
                    val rowSelIdx = rowChoices.indexOf(hud3MaxRows).let { if (it >= 0) it else 1 }
                    WakanaSegmented(
                        options = rowChoices.map { "$it app" },
                        selectedIndex = rowSelIdx,
                        onSelected = { idx ->
                            val cnt = rowChoices[idx]
                            hud3MaxRows = cnt
                            prefs.setHud3MaxRows(cnt)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "hud3_rows",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSliderRow(
                        label = "Ukuran",
                        value = hud3Scale,
                        min = 30,
                        max = 160,
                        unit = "%",
                        onValueChange = {
                            hud3Scale = it
                            prefs.setHud3Scale(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud3_scale_slider",
                    )
                    WakanaSliderRow(
                        label = "Transparansi",
                        value = hud3Opacity,
                        min = 15,
                        max = 100,
                        unit = "%",
                        onValueChange = {
                            hud3Opacity = it
                            prefs.setHud3Opacity(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "hud3_opacity_slider",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaButton(
                        text = "Reset posisi Overlay 3",
                        primary = false,
                        onClick = {
                            prefs.setHud3Pos(0.06f, 0.34f)
                            OverlayService.applyNow()
                        },
                        modifier = Modifier.testTag("hud3_reset_pos_button"),
                    )
                }

                // Auto Tap Otomatis (1..20 Titik, ms, Auto-Stop 2 Detik)
                WakanaCard {
                    WakanaSectionTitle("Auto Tap Otomatis (1–20 Titik)")
                    WakanaSwitchRow(
                        title = "Aktifkan Auto Tap",
                        subtitle = "Mengetuk otomatis berurutan 1 → $autoTapTargetCount → 1 (maks 20 titik) dan langsung mati tanpa beban saat dimatikan.",
                        checked = autoTapEnabled,
                        onCheckedChange = { on ->
                            if (on && !Perms.canDrawOverlays(context)) {
                                Perms.launch(context, Perms.overlaySettings(context))
                                Toast.makeText(context, "Izinkan tampil di atas aplikasi lain dulu", Toast.LENGTH_SHORT).show()
                            } else {
                                autoTapEnabled = on
                                prefs.setAutoTapEnabled(on)
                                OverlayService.syncOrStop(context)
                            }
                        },
                        switchTestTag = "auto_tap_enabled_switch",
                    )
                    if (!Perms.accessibilityEnabled(context)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaButton(
                            text = "Aktifkan Izin Aksesibilitas untuk Auto Tap",
                            primary = false,
                            onClick = { Perms.launch(context, Perms.accessibilitySettings()) },
                            modifier = Modifier.testTag("auto_tap_a11y_button"),
                        )
                    }
                    WakanaSliderRow(
                        label = "Jeda antar tap",
                        value = autoTapIntervalMs.coerceIn(15, 2000),
                        min = 15,
                        max = 2000,
                        unit = " ms",
                        onValueChange = {
                            autoTapIntervalMs = it
                            prefs.setAutoTapIntervalMs(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "auto_tap_interval_slider",
                    )
                    val presetOptions = listOf(25, 50, 100, 250, 500, 1000)
                    val presetLabels = listOf("25ms", "50ms", "100ms", "250ms", "500ms", "1s")
                    val presetSelected = presetOptions.indexOf(autoTapIntervalMs)
                    if (presetSelected >= 0) {
                        WakanaSegmented(
                            options = presetLabels,
                            selectedIndex = presetSelected,
                            onSelected = { idx ->
                                val ms = presetOptions[idx]
                                autoTapIntervalMs = ms
                                prefs.setAutoTapIntervalMs(ms)
                                OverlayService.applyNow()
                            },
                            testTagPrefix = "auto_tap_preset",
                        )
                    } else {
                        WakanaSegmented(
                            options = listOf("-50ms", "-10ms", "+10ms", "+50ms"),
                            selectedIndex = -1,
                            onSelected = { idx ->
                                val delta = listOf(-50, -10, 10, 50)[idx]
                                val next = (autoTapIntervalMs + delta).coerceIn(15, 10000)
                                autoTapIntervalMs = next
                                prefs.setAutoTapIntervalMs(next)
                                OverlayService.applyNow()
                            },
                            testTagPrefix = "auto_tap_step",
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSwitchRow(
                        title = "Auto-Stop saat disentuh tangan",
                        subtitle = "Berhenti sementara saat layar disentuh jari agar Anda tidak kalah cepat saat ingin menekan Stop.",
                        checked = autoTapHumanPauseOn,
                        onCheckedChange = { on ->
                            autoTapHumanPauseOn = on
                            prefs.setAutoTapHumanPauseEnabled(on)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "auto_tap_human_pause_switch",
                    )
                    if (autoTapHumanPauseOn) {
                        val pauseOpts = listOf(1000, 2000, 3000, 5000)
                        val pauseLbls = listOf("1 dtk", "2 dtk", "3 dtk", "5 dtk")
                        val pauseIdx = pauseOpts.indexOfFirst { it == autoTapHumanPauseMs }.let { if (it >= 0) it else 1 }
                        Text(
                            text = "Durasi berhenti otomatis setelah sentuhan tangan",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaSegmented(
                            options = pauseLbls,
                            selectedIndex = pauseIdx,
                            onSelected = { idx ->
                                val ms = pauseOpts[idx]
                                autoTapHumanPauseMs = ms
                                prefs.setAutoTapHumanPauseMs(ms)
                                OverlayService.applyNow()
                            },
                            testTagPrefix = "auto_tap_pause_dur",
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WakanaButton(
                            text = "Reset titik (1)",
                            primary = false,
                            onClick = {
                                prefs.setAutoTapTargets(listOf(0.50f to 0.50f))
                                autoTapTargetCount = 1
                                OverlayService.syncOrStop(context)
                                OverlayService.applyNow()
                                Toast.makeText(context, "Titik Auto Tap direset ke 1 titik tengah", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_tap_reset_targets_btn"),
                        )
                        WakanaButton(
                            text = "Reset posisi bar",
                            primary = false,
                            onClick = {
                                prefs.setAutoTapBarPos(0.04f, 0.28f)
                                OverlayService.applyNow()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_tap_reset_bar_btn"),
                        )
                    }
                }

                // Live Bubble Preview Card
                WakanaCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val pxSize = with(density) { bubbleSizeDp.dp.roundToPx() }
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    val bubble = FpsBubbleView(ctx).apply {
                                        setState(FpsState.of(FpsState.OK, 120f, "contoh", ""))
                                        setBattery(78, 30f, false)
                                    }
                                    addView(
                                        bubble,
                                        FrameLayout.LayoutParams(pxSize, pxSize, Gravity.CENTER),
                                    )
                                }
                            },
                            update = { container ->
                                val bubble = container.getChildAt(0) as FpsBubbleView
                                bubble.setStyle(bubbleTheme, showFpsNumber, hideNumberWhenUnavailable)
                                bubble.setRing(ringEnabled, tempLimit.toFloat())
                                bubble.alpha = (bubbleOpacity / 100f).coerceIn(0.2f, 1f)
                                bubble.previewAlerts(alertHot, alertCharge)
                                val lp = bubble.layoutParams as FrameLayout.LayoutParams
                                if (lp.width != pxSize) {
                                    lp.width = pxSize
                                    lp.height = pxSize
                                    bubble.layoutParams = lp
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        text = "Pratinjau tampilan. Angka 120 dan ring 78% hanya contoh; bola asli menampilkan FPS terukur dan baterai sebenarnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Tampilan
                WakanaCard {
                    WakanaSectionTitle("Tampilan")
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSliderRow(
                        label = "Ukuran",
                        value = bubbleSizeDp,
                        min = 36,
                        max = 96,
                        unit = "dp",
                        onValueChange = {
                            bubbleSizeDp = it
                            prefs.setBubbleSizeDp(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_size_slider",
                    )
                    WakanaSliderRow(
                        label = "Transparansi",
                        value = bubbleOpacity,
                        min = 30,
                        max = 100,
                        unit = "%",
                        onValueChange = {
                            bubbleOpacity = it
                            prefs.setBubbleOpacity(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_opacity_slider",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Warna bola",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Hitam", "Putih", "Perak"),
                        selectedIndex = bubbleTheme.coerceIn(0, 2),
                        onSelected = {
                            bubbleTheme = it
                            prefs.setBubbleTheme(it)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "overlay_theme",
                    )
                }

                // Ring Baterai
                WakanaCard {
                    WakanaSectionTitle("Ring baterai")
                    WakanaSwitchRow(
                        title = "Ring baterai di pinggir bola",
                        subtitle = "Panjang ring = sisa baterai. 100-90 pink, 89-80 ungu, 79-50 hijau, 49-25 kuning, 24-0 merah.",
                        checked = ringEnabled,
                        onCheckedChange = {
                            ringEnabled = it
                            prefs.setRingEnabled(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_ring_switch",
                    )
                    WakanaSliderRow(
                        label = "Batas suhu",
                        value = tempLimit,
                        min = 35,
                        max = 50,
                        unit = "°C",
                        onValueChange = {
                            tempLimit = it
                            prefs.setTempLimit(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_temp_slider",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Suhu baterai mencapai batas: ring berkedip merah 3 kali, jeda 5 detik, diulang sampai suhu turun. Sedang mengisi daya: berkedip biru dengan pola sama. Keduanya bersamaan: biru 3 kali, jeda 5 detik, merah 3 kali, jeda 5 detik, bergantian.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WakanaButton(
                            text = "Uji suhu",
                            primary = false,
                            onClick = {
                                alertHot = true
                                alertCharge = false
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_hot"),
                        )
                        WakanaButton(
                            text = "Uji cas",
                            primary = false,
                            onClick = {
                                alertHot = false
                                alertCharge = true
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_charge"),
                        )
                        WakanaButton(
                            text = "Uji keduanya",
                            primary = false,
                            onClick = {
                                alertHot = true
                                alertCharge = true
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_both"),
                        )
                    }
                }

                // Menu Bola
                WakanaCard {
                    WakanaSectionTitle("Menu bola")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ukuran menu",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Kecil", "Sedang", "Besar"),
                        selectedIndex = menuScaleIndex,
                        onSelected = { idx ->
                            menuScaleIndex = idx
                            prefs.setMenuScale(if (idx == 0) 85 else if (idx == 1) 100 else 118)
                        },
                        testTagPrefix = "overlay_menu_scale",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Posisi menu",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Dekat bola", "Sisi layar"),
                        selectedIndex = menuPosition.coerceIn(0, 1),
                        onSelected = { idx ->
                            menuPosition = idx
                            prefs.setMenuPosition(idx)
                        },
                        testTagPrefix = "overlay_menu_pos",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sisi layar (bawaan): menu muncul di sisi yang sama dengan bola. Dekat bola: menu muncul di samping bola. Berlaku saat menu dibuka lagi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSliderRow(
                        label = "Tinggi menu",
                        value = menuPortraitY,
                        min = 20,
                        max = 80,
                        unit = "%",
                        onValueChange = {
                            menuPortraitY = it
                            prefs.setMenuPortraitY(it)
                        },
                        sliderTestTag = "overlay_menu_y_slider",
                    )
                    Text(
                        text = "Tinggi menu saat HP berdiri (50% = tengah layar). Saat HP mendatar posisi menu tidak berubah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    WakanaHairline()
                    WakanaSwitchRow(
                        title = "Perlihatkan overlay saat tangkap layar (SS)",
                        subtitle = "Nyala: bola & Dynamic Island tetap terlihat di hasil SS. Mati: sembunyi sebentar saat SS diambil.",
                        checked = showOverlayOnShot,
                        onCheckedChange = {
                            showOverlayOnShot = it
                            prefs.setShowOverlayOnShot(it)
                        },
                        switchTestTag = "overlay_show_on_shot_switch",
                    )
                    WakanaSwitchRow(
                        title = "Perlihatkan overlay saat rekam layar",
                        subtitle = "Nyala: bola & Dynamic Island tetap terlihat saat merekam. Mati: otomatis sembunyi selama perekaman agar hasil video bersih.",
                        checked = showOverlayOnRecord,
                        onCheckedChange = {
                            showOverlayOnRecord = it
                            prefs.setShowOverlayOnRecord(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_show_on_record_switch",
                    )
                }

                // Info Jaringan
                WakanaCard {
                    WakanaSectionTitle("Info jaringan")
                    WakanaSwitchRow(
                        title = "Ping dan kecepatan di halaman Info",
                        subtitle = "Tampil di menu bola, tab Info. Hanya mengukur saat halaman itu terbuka.",
                        checked = netInfoEnabled,
                        onCheckedChange = {
                            netInfoEnabled = it
                            prefs.setNetInfoEnabled(it)
                        },
                        switchTestTag = "overlay_net_info_switch",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Target ping",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Cloudflare", "Google", "Kustom"),
                        selectedIndex = netTarget,
                        onSelected = {
                            netTarget = it
                            prefs.setNetTarget(it)
                        },
                        testTagPrefix = "overlay_net_target",
                    )
                    if (netTarget == 2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = netHost,
                            onValueChange = { raw ->
                                netHost = raw
                                val trimmed = raw.trim()
                                if (trimmed.isEmpty() || NetMath.parseTarget(trimmed) != null) {
                                    netHostError = ""
                                    prefs.setNetHost(trimmed)
                                } else {
                                    netHostError = "Isi nama host atau alamat IP, boleh dengan :port (contoh server.com:7777)."
                                }
                            },
                            singleLine = true,
                            placeholder = { Text("contoh: 1.1.1.1 atau server.game.com:7777") },
                            isError = netHostError.isNotEmpty(),
                            colors = wakanaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overlay_net_host_input"),
                        )
                        if (netHostError.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = netHostError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Satuan kecepatan",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("MB/s (byte)", "Mbps (bit)"),
                        selectedIndex = netUnit,
                        onSelected = {
                            netUnit = it
                            prefs.setNetUnit(it)
                        },
                        testTagPrefix = "overlay_net_unit",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Ping dihitung dari lama sambungan TCP ke target (bukan ICMP) dan ditampilkan 0 sampai 9999 ms. Tanda strip berarti belum ada jawaban: tidak ada koneksi, atau firewall sedang menyala (aplikasi ini ikut diblokir). Kecepatan adalah total semua aplikasi di HP. 1 MB/s sama dengan 8 Mbps. Izin Internet dipakai aplikasi ini hanya untuk ping.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Gestur Bola
                WakanaCard {
                    WakanaSectionTitle("Gestur bola")
                    WakanaValueRow(
                        title = "Ketuk dua kali",
                        subtitle = null,
                        value = Gestures.nameOf(gestureDouble),
                        onClick = { activeGestureDialog = true },
                        testTag = "overlay_gesture_double_row",
                    )
                    WakanaHairline()
                    WakanaValueRow(
                        title = "Tahan",
                        subtitle = null,
                        value = Gestures.nameOf(gestureLong),
                        onClick = { activeGestureDialog = false },
                        testTag = "overlay_gesture_long_row",
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Jalankan Kembali, Beranda, dan lainnya langsung dari bola tanpa membuka menu. Ketuk satu kali tetap membuka menu; bila Ketuk dua kali dipakai, menu terbuka dengan jeda singkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Perilaku
                WakanaCard {
                    WakanaSectionTitle("Perilaku")
                    WakanaSwitchRow(
                        title = "Tempel ke tepi layar",
                        subtitle = "Bola menempel ke sisi terdekat setelah digeser",
                        checked = snapToEdge,
                        onCheckedChange = {
                            snapToEdge = it
                            prefs.setSnapToEdge(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_snap_switch",
                    )
                    WakanaSwitchRow(
                        title = "Tampilkan angka FPS",
                        subtitle = "Matikan bila hanya ingin tombol kosong",
                        checked = showFpsNumber,
                        onCheckedChange = {
                            showFpsNumber = it
                            prefs.setShowFpsNumber(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_show_fps_switch",
                    )
                    WakanaSwitchRow(
                        title = "Sembunyikan angka bila FPS tidak tersedia",
                        subtitle = "Kalau tidak, bola menampilkan tanda strip",
                        checked = hideNumberWhenUnavailable,
                        onCheckedChange = {
                            hideNumberWhenUnavailable = it
                            prefs.setHideNumberWhenUnavailable(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_hide_unavail_switch",
                    )
                    WakanaSwitchRow(
                        title = "Nyalakan lagi setelah HP restart",
                        subtitle = "Hanya bila bola sedang aktif",
                        checked = restoreOnBoot,
                        onCheckedChange = {
                            restoreOnBoot = it
                            prefs.setRestoreOnBoot(it)
                        },
                        switchTestTag = "overlay_restore_boot_switch",
                    )
                }

                WakanaButton(
                    text = "Reset posisi bola",
                    primary = false,
                    onClick = {
                        prefs.setBubblePos(1f, 0.62f)
                        OverlayService.applyNow()
                    },
                    modifier = Modifier.testTag("overlay_reset_pos_button"),
                )

                if (overlayRunning) {
                    WakanaButton(
                        text = if (overlayHidden) "Tampilkan bola lagi" else "Sembunyikan sementara",
                        primary = false,
                        onClick = {
                            OverlayService.setHiddenFromUi(!OverlayService.isHidden())
                            overlayHidden = OverlayService.isHidden()
                        },
                        modifier = Modifier.testTag("overlay_hide_button"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }

    activeGestureDialog?.let { isDouble ->
        val currentId = if (isDouble) gestureDouble else gestureLong
        val selectedIndex = Gestures.indexOf(currentId)
        WakanaChoiceDialog(
            title = if (isDouble) "Ketuk dua kali" else "Tahan",
            subtitle = null,
            options = Gestures.NAMES.map { ChoiceOption(title = it) },
            selectedIndex = selectedIndex,
            onSelect = { idx ->
                val id = Gestures.IDS[idx]
                if (isDouble) {
                    gestureDouble = id
                    prefs.setGestureDouble(id)
                } else {
                    gestureLong = id
                    prefs.setGestureLong(id)
                }
            },
            onDismiss = { activeGestureDialog = null },
        )
    }
}
