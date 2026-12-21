package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RefreshRateFeature
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.fps.FrameMonitor
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Dedicated mandatory-landscape Game Space Slot console styled in Full Liquid Glass.
 * Displays ONLY games explicitly added by the user and automatically ensures the
 * floating overlay is active whenever Game Space or a slotted game opens.
 */
class GameSpaceActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        applyPeakRefreshRate()
        applyImmersiveLandscapeBars()
        if (Prefs.get(this).gameSpaceAutoOverlay()) {
            GameSpaceManager.ensureGameOverlayVisible(this)
        }
        setContent {
            WakanaTheme {
                GameSpaceScreen(onClose = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        applyPeakRefreshRate()
        applyImmersiveLandscapeBars()
        if (Prefs.get(this).gameSpaceAutoOverlay()) {
            GameSpaceManager.ensureGameOverlayVisible(this)
        }
    }

    private fun applyImmersiveLandscapeBars() {
        try {
            val ctrl = WindowCompat.getInsetsController(window, window.decorView)
            ctrl.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.navigationBars())
        } catch (_: Throwable) {
        }
    }
}

@Composable
private fun GameSpaceScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var slotPkgs by remember { mutableStateOf(prefs.gameSpaceSlotPackages()) }
    var lastPlayedPkg by remember { mutableStateOf(prefs.gameSpaceLastPlayedPkg()) }
    var hasOverlayPerm by remember { mutableStateOf(Perms.canDrawOverlays(context)) }
    var hasA11yPerm by remember { mutableStateOf(Perms.accessibilityEnabled(context)) }
    var overlayOn by remember { mutableStateOf(prefs.overlayEnabled()) }
    var hud1On by remember { mutableStateOf(prefs.hud1Enabled()) }
    var lowLatencyOn by remember { mutableStateOf(prefs.wifiLowLatencyEnabled()) }
    var autoOverlay by remember { mutableStateOf(prefs.gameSpaceAutoOverlay()) }
    var autoHud1 by remember { mutableStateOf(prefs.gameSpaceAutoHud1()) }
    var autoLowLat by remember { mutableStateOf(prefs.gameSpaceAutoLowLatency()) }
    var clearRamOnLaunch by remember { mutableStateOf(prefs.gameSpaceClearRamOnLaunch()) }

    var showPicker by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmRemoveEntry by remember { mutableStateOf<LauncherAppEntry?>(null) }

    var fpsState by remember { mutableStateOf(FpsRepository.get()) }
    var displayHz by remember { mutableFloatStateOf(RefreshRateFeature.currentHz(context)) }
    var batteryPct by remember { mutableIntStateOf(-1) }
    var batteryTempC by remember { mutableFloatStateOf(0f) }
    var ramUsedPct by remember { mutableIntStateOf(0) }
    var ramFreeGb by remember { mutableFloatStateOf(0f) }

    fun refreshState() {
        slotPkgs = prefs.gameSpaceSlotPackages()
        lastPlayedPkg = prefs.gameSpaceLastPlayedPkg()
        hasOverlayPerm = Perms.canDrawOverlays(context)
        hasA11yPerm = Perms.accessibilityEnabled(context)
        overlayOn = prefs.overlayEnabled()
        hud1On = prefs.hud1Enabled()
        lowLatencyOn = prefs.wifiLowLatencyEnabled()
        autoOverlay = prefs.gameSpaceAutoOverlay()
        autoHud1 = prefs.gameSpaceAutoHud1()
        autoLowLat = prefs.gameSpaceAutoLowLatency()
        clearRamOnLaunch = prefs.gameSpaceClearRamOnLaunch()
        displayHz = RefreshRateFeature.currentHz(context)
    }

    fun readRamNow() {
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            if (info.totalMem > 0L) {
                val used = info.totalMem - info.availMem
                ramUsedPct = ((used.toDouble() / info.totalMem.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                ramFreeGb = info.availMem / (1024f * 1024f * 1024f)
            }
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(Unit) {
        allApps = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, IosIconRenderer.STYLE_ORIGIN_OS, 0)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            displayHz = RefreshRateFeature.currentHz(context)
            readRamNow()
            delay(2500L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        FrameMonitor.acquire(context.applicationContext)
        val fpsListener = FpsRepository.Listener { s -> fpsState = s }
        FpsRepository.addListener(fpsListener)
        val batRx = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) batteryPct = ((level * 100f) / scale).roundToInt()
                val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                if (rawTemp > 0) batteryTempC = rawTemp / 10f
            }
        }
        try {
            val sticky = if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(batRx, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(batRx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }
            if (sticky != null) batRx.onReceive(context, sticky)
        } catch (_: Throwable) {
        }
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshState()
                readRamNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            FpsRepository.removeListener(fpsListener)
            FrameMonitor.release()
            try {
                context.unregisterReceiver(batRx)
            } catch (_: Throwable) {
            }
        }
    }

    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }
    val slotApps = remember(slotPkgs, appByPkg) {
        slotPkgs.mapNotNull { pkg -> appByPkg[pkg] }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF07090F),
                        Color(0xFF0E131D),
                        Color(0xFF080B11),
                    ),
                ),
            ),
    ) {
        // Subtle optical silver/pearl glass caustic glow behind the horizontal console
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x28E6EEFF), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.42f,
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1FD8E6FF), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                    radius = size.maxDimension * 0.38f,
                ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1) Slim Top Glass Header
            GameSpaceTopBar(
                gameCount = slotApps.size,
                fpsState = fpsState,
                displayHz = displayHz,
                batteryPct = batteryPct,
                batteryTempC = batteryTempC,
                ramUsedPct = ramUsedPct,
                onOpenControlCenter = { LiquidShadeActivity.launch(context, initialTab = 0) },
                onAddGame = { showPicker = true },
                onOpenSettings = { showSettings = true },
                onClose = onClose,
            )

            // Optional Overlay Permission Notice Banner
            if (!hasOverlayPerm) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x2AFFFFFF))
                        .border(
                            width = 0.85.dp,
                            brush = Brush.verticalGradient(listOf(Color(0x96FFFFFF), Color(0x24FFFFFF))),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { Perms.launch(context, Perms.overlaySettings(context)) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("game_space_grant_overlay_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Izinkan 'Tampil di atas aplikasi lain' agar overlay otomatis muncul saat membuka game.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xF0FFFFFF))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Izinkan",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0B0E14),
                        )
                    }
                }
            }

            // 2) Horizontal Showcase: ONLY user-added games
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (slotApps.isEmpty()) {
                    GameSpaceEmptyState(
                        loading = allApps.isEmpty() && slotPkgs.isNotEmpty(),
                        onAddGame = { showPicker = true },
                    )
                } else {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .testTag("game_space_slot_row"),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(slotApps, key = { it.packageName }) { app ->
                            GameSlotCard(
                                app = app,
                                isLastPlayed = app.packageName == lastPlayedPkg,
                                onPlay = {
                                    lastPlayedPkg = app.packageName
                                    GameSpaceManager.launchSlotGame(context, app.packageName)
                                },
                                onRemove = { confirmRemoveEntry = app },
                            )
                        }
                        item(key = "add_more_slot_card") {
                            AddMoreGameCard(onClick = { showPicker = true })
                        }
                    }
                }
            }

            // 3) Bottom Slim Liquid Glass Quick Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameQuickDockPill(
                    icon = Icons.Rounded.Layers,
                    label = if (overlayOn && hasOverlayPerm) "Overlay Aktif" else "Overlay Mati",
                    active = overlayOn && hasOverlayPerm,
                    testTag = "game_space_toggle_overlay",
                    onClick = {
                        if (!Perms.canDrawOverlays(context)) {
                            Toast.makeText(context, "Izinkan overlay terlebih dahulu", Toast.LENGTH_SHORT).show()
                            Perms.launch(context, Perms.overlaySettings(context))
                            return@GameQuickDockPill
                        }
                        val next = !overlayOn
                        overlayOn = next
                        prefs.setOverlayEnabled(next)
                        OverlayService.syncOrStop(context)
                        if (next) OverlayService.setHiddenFromUi(false)
                        OverlayService.applyNow()
                    },
                )
                GameQuickDockPill(
                    icon = Icons.Rounded.Speed,
                    label = "HUD Monitor",
                    active = hud1On && hasOverlayPerm,
                    testTag = "game_space_toggle_hud1",
                    onClick = {
                        if (!Perms.canDrawOverlays(context)) {
                            Perms.launch(context, Perms.overlaySettings(context))
                            return@GameQuickDockPill
                        }
                        val next = !hud1On
                        hud1On = next
                        prefs.setHud1Enabled(next)
                        OverlayService.syncOrStop(context)
                        OverlayService.applyNow()
                    },
                )
                GameQuickDockPill(
                    icon = Icons.Rounded.Wifi,
                    label = "Low-Latency",
                    active = lowLatencyOn,
                    testTag = "game_space_toggle_lowlat",
                    onClick = {
                        val next = !lowLatencyOn
                        lowLatencyOn = next
                        prefs.setWifiLowLatencyEnabled(next)
                        OverlayService.syncOrStop(context)
                        OverlayService.applyNow()
                    },
                )
                GameQuickDockPill(
                    icon = Icons.Rounded.CleaningServices,
                    label = if (ramFreeGb > 0f) "RAM ${String.format("%.1f", ramFreeGb)} GB" else "Bersih RAM",
                    active = false,
                    testTag = "game_space_boost_ram",
                    onClick = {
                        GameSpaceManager.trimBackgroundApps(context)
                        readRamNow()
                        Toast.makeText(context, "Aplikasi latar dibersihkan", Toast.LENGTH_SHORT).show()
                    },
                )
                GameQuickDockPill(
                    icon = Icons.Rounded.Tune,
                    label = "Control Center",
                    active = false,
                    testTag = "game_space_open_cc",
                    onClick = { LiquidShadeActivity.launch(context, initialTab = 0) },
                )
                GameQuickDockPill(
                    icon = Icons.Rounded.Add,
                    label = "Tambah Game",
                    active = false,
                    testTag = "game_space_add_bottom",
                    onClick = { showPicker = true },
                )
            }
        }
    }

    if (showPicker) {
        GameSpacePickerDialog(
            allApps = allApps,
            selectedPkgs = slotPkgs.toSet(),
            onTogglePkg = { pkg, checked ->
                if (checked) {
                    GameSpaceManager.addGameToSlot(context, pkg)
                } else {
                    GameSpaceManager.removeGameFromSlot(context, pkg)
                }
                slotPkgs = prefs.gameSpaceSlotPackages()
            },
            onDismiss = { showPicker = false },
        )
    }

    if (showSettings) {
        GameSpaceSettingsDialog(
            autoOverlay = autoOverlay,
            autoHud1 = autoHud1,
            autoLowLatency = autoLowLat,
            clearRamOnLaunch = clearRamOnLaunch,
            hasOverlayPerm = hasOverlayPerm,
            hasA11yPerm = hasA11yPerm,
            onToggleAutoOverlay = { on ->
                autoOverlay = on
                prefs.setGameSpaceAutoOverlay(on)
                if (on) GameSpaceManager.ensureGameOverlayVisible(context)
                refreshState()
            },
            onToggleAutoHud1 = { on ->
                autoHud1 = on
                prefs.setGameSpaceAutoHud1(on)
            },
            onToggleAutoLowLatency = { on ->
                autoLowLat = on
                prefs.setGameSpaceAutoLowLatency(on)
            },
            onToggleClearRam = { on ->
                clearRamOnLaunch = on
                prefs.setGameSpaceClearRamOnLaunch(on)
            },
            onOpenOverlayPerm = { Perms.launch(context, Perms.overlaySettings(context)) },
            onOpenA11yPerm = { Perms.launch(context, Perms.accessibilitySettings()) },
            onDismiss = { showSettings = false },
        )
    }

    confirmRemoveEntry?.let { target ->
        GameSpaceRemoveConfirmDialog(
            appLabel = target.label,
            onConfirm = {
                GameSpaceManager.removeGameFromSlot(context, target.packageName)
                slotPkgs = prefs.gameSpaceSlotPackages()
                confirmRemoveEntry = null
                Toast.makeText(context, "${target.label} dihapus dari slot", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { confirmRemoveEntry = null },
        )
    }
}

@Composable
private fun GameSpaceTopBar(
    gameCount: Int,
    fpsState: FpsState,
    displayHz: Float,
    batteryPct: Int,
    batteryTempC: Float,
    ramUsedPct: Int,
    onOpenControlCenter: () -> Unit,
    onAddGame: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x2EFFFFFF), Color(0x14FFFFFF)),
                ),
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x96FFFFFF), Color(0x24FFFFFF)),
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Title & Count
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xF0FFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = "Game Space",
                    tint = Color(0xFF0B0E14),
                    modifier = Modifier.size(19.dp),
                )
            }
            Column {
                Text(
                    text = "Game Space",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = "$gameCount game di slot",
                    fontSize = 10.5.sp,
                    color = Color(0xBFFFFFFF),
                    maxLines = 1,
                )
            }
        }

        // Center: Live Telemetry Chips
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fpsText = if (fpsState.ok()) "${fpsState.fps.roundToInt()} FPS" else "-- FPS"
            TelemetryGlassChip(icon = Icons.Rounded.Speed, text = fpsText)
            Spacer(modifier = Modifier.width(6.dp))
            TelemetryGlassChip(text = "${displayHz.roundToInt()} Hz")
            Spacer(modifier = Modifier.width(6.dp))
            if (ramUsedPct > 0) {
                TelemetryGlassChip(icon = Icons.Rounded.Memory, text = "RAM $ramUsedPct%")
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (batteryPct >= 0) {
                val batText = if (batteryTempC > 0f) {
                    "$batteryPct% · ${batteryTempC.roundToInt()}°C"
                } else {
                    "$batteryPct%"
                }
                TelemetryGlassChip(icon = Icons.Rounded.BatteryChargingFull, text = batText)
            }
        }

        // Right: Action buttons (all 48.dp touch target)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenControlCenter,
                modifier = Modifier.testTag("game_space_top_cc_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Control Center",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onAddGame,
                modifier = Modifier.testTag("game_space_top_add_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah Game",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("game_space_top_settings_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan Game Space",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("game_space_close_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup Game Space",
                    tint = Color(0xD9FFFFFF),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TelemetryGlassChip(
    text: String,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0x1EFFFFFF))
            .border(
                width = 0.7.dp,
                color = Color(0x52FFFFFF),
                shape = CircleShape,
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xE0FFFFFF),
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun GameSpaceEmptyState(
    loading: Boolean,
    onAddGame: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(420.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x2EFFFFFF), Color(0x14FFFFFF)),
                ),
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x9EFFFFFF), Color(0x24FFFFFF)),
                ),
                shape = RoundedCornerShape(28.dp),
            )
            .padding(horizontal = 28.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x28FFFFFF))
                .border(0.8.dp, Color(0x70FFFFFF), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = if (loading) "Memuat game slot…" else "Slot Game Space masih kosong",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Hanya game yang kamu tambahkan sendiri yang muncul di sini. Overlay otomatis tampil saat game dibuka.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xC2FFFFFF),
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xF0FFFFFF))
                .clickable(onClick = onAddGame)
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("game_space_empty_add_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color(0xFF0B0E14),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Tambah Game ke Slot",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0B0E14),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameSlotCard(
    app: LauncherAppEntry,
    isLastPlayed: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(168.dp)
            .heightIn(min = 196.dp, max = 250.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x30FFFFFF), Color(0x14FFFFFF)),
                ),
            )
            .border(
                width = 0.88.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (isLastPlayed) Color(0xD8FFFFFF) else Color(0x8EFFFFFF),
                        Color(0x22FFFFFF),
                    ),
                ),
                shape = RoundedCornerShape(26.dp),
            )
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onRemove,
            )
            .testTag("game_space_card_${app.packageName}"),
    ) {
        // Top-right remove button (48.dp touch target wrapping compact visual chip)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clickable(onClick = onRemove)
                .testTag("game_space_remove_${app.packageName}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0x36000000))
                    .border(0.6.dp, Color(0x66FFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus ${app.label}",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x22FFFFFF))
                    .border(
                        width = 0.8.dp,
                        brush = Brush.verticalGradient(listOf(Color(0xA6FFFFFF), Color(0x28FFFFFF))),
                        shape = RoundedCornerShape(20.dp),
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp)),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (isLastPlayed) {
                    Text(
                        text = "TERAKHIR",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xCCFFFFFF),
                        letterSpacing = 0.6.sp,
                    )
                }
            }

            // Pearl-white 1-Tap Launch button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF0FFFFFF))
                    .clickable(onClick = onPlay)
                    .testTag("game_space_play_${app.packageName}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF0B0E14),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "MAIN",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0B0E14),
                    letterSpacing = 0.5.sp,
                )
            }
        }
    }
}

@Composable
private fun AddMoreGameCard(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .heightIn(min = 196.dp, max = 250.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0x16FFFFFF))
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(listOf(Color(0x6EFFFFFF), Color(0x1EFFFFFF))),
                shape = RoundedCornerShape(26.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("game_space_add_more_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0x24FFFFFF))
                .border(0.7.dp, Color(0x66FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Tambah Game",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Tambah\nGame",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xE0FFFFFF),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GameQuickDockPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (active) Color(0xF0FFFFFF) else Color(0x24FFFFFF),
        animationSpec = tween(180),
        label = "game_dock_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) Color(0xFF0B0E14) else Color.White,
        animationSpec = tween(180),
        label = "game_dock_fg",
    )
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    colors = if (active) {
                        listOf(Color(0xFFFFFFFF), Color(0xCCFFFFFF))
                    } else {
                        listOf(Color(0x88FFFFFF), Color(0x22FFFFFF))
                    },
                ),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
