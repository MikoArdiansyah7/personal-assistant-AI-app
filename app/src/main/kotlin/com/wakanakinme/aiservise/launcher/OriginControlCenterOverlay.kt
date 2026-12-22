package com.wakanakinme.aiservise.launcher

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import com.wakanakinme.aiservise.core.MasterPowerController
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.overlay.WakanaNotificationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * LiquidOS (OriginOS 7 inspired) Control Center & Grouped Notification Panel:
 * - Dynamic translucent frosted glass with atmospheric glow orbs and slide-down spring motion
 * - Control Center: Wi-Fi/BT hero expandable pills, Brightness & Volume sliders, customizable
 *   dynamic grid with 25 real system/power/developer tiles (including Ultra Power 60 Hz whitelist,
 *   Data Saver 60 Hz light mode, Shizuku, Firewall, Screen Cast, USB/Wireless Debugging, Watchdog,
 *   Hide Mode, Private DNS, VPN, Accessibility, Dark Mode)
 * - Notification Panel: grouped by app, glass highlight rim, hairline dividers, Clear All,
 *   expandable groups, and privacy-safe Hide Mode masking.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun OriginControlCenterOverlay(
    visible: Boolean,
    initialTab: Int,
    adaptive: OriginAdaptiveColors,
    runtime: LauncherWidgetRuntimeState,
    allApps: List<LauncherAppEntry> = emptyList(),
    backdropBlurred: Boolean = true,
    onOpenLockScreen: () -> Unit,
    onOpenCustomize: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()

    var activeTab by remember(initialTab, visible) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var snap by remember { mutableStateOf(LiquidStatusSnapshot()) }
    var brightness by remember { mutableFloatStateOf(0.65f) }
    var volume by remember { mutableFloatStateOf(0.5f) }
    var ultraPowerOn by remember { mutableStateOf(prefs.liquidUltraPowerOn()) }
    var dataSaverOn by remember { mutableStateOf(prefs.liquidDataSaverOn()) }
    var hideSensitive by remember { mutableStateOf(prefs.liquidHideSensitiveMode()) }
    var ultraAllowedPkgs by remember { mutableStateOf(prefs.liquidUltraPowerAllowedPkgs()) }
    var orderedTiles by remember { mutableStateOf(LiquidOsSystemEngine.orderedTiles(prefs)) }
    var hiddenTileIds by remember { mutableStateOf(LiquidOsSystemEngine.effectiveHiddenTiles(prefs)) }
    var batteryStyle by remember { mutableIntStateOf(prefs.liquidBatteryStyle()) }
    var showNetSpeed by remember { mutableStateOf(prefs.liquidShowNetSpeed()) }
    var showDualSim by remember { mutableStateOf(prefs.liquidShowDualSim()) }
    var replaceBarOn by remember { mutableStateOf(prefs.liquidReplaceSystemBar()) }
    var globalShadeOn by remember { mutableStateOf(prefs.liquidGlobalShadeEnabled()) }

    var expandedTileId by remember { mutableStateOf<String?>(null) }
    var showTileCustomizer by remember { mutableStateOf(false) }
    var showUltraPicker by remember { mutableStateOf(false) }
    var showMasterOffDialog by remember { mutableStateOf(false) }
    var shuttingDown by remember { mutableStateOf(false) }

    var notifs by remember { mutableStateOf(WakanaNotificationService.Bridge.recentNotifs) }
    var notifConnected by remember { mutableStateOf(WakanaNotificationService.Bridge.isConnected()) }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("id-ID")) }
    val headerNow = remember(runtime.nowMs) { Date(if (runtime.nowMs > 0L) runtime.nowMs else System.currentTimeMillis()) }

    val refreshSnap: () -> Unit = {
        scope.launch {
            val s = withContext(Dispatchers.IO) { LiquidOsSystemEngine.readSnapshot(context) }
            snap = s
            brightness = s.brightnessFraction
            volume = s.volumeFraction
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            ultraPowerOn = prefs.liquidUltraPowerOn()
            dataSaverOn = prefs.liquidDataSaverOn()
            hideSensitive = prefs.liquidHideSensitiveMode()
            ultraAllowedPkgs = prefs.liquidUltraPowerAllowedPkgs()
            orderedTiles = LiquidOsSystemEngine.orderedTiles(prefs)
            hiddenTileIds = LiquidOsSystemEngine.effectiveHiddenTiles(prefs)
            batteryStyle = prefs.liquidBatteryStyle()
            showNetSpeed = prefs.liquidShowNetSpeed()
            showDualSim = prefs.liquidShowDualSim()
            replaceBarOn = prefs.liquidReplaceSystemBar()
            globalShadeOn = prefs.liquidGlobalShadeEnabled()
            refreshSnap()
            notifConnected = WakanaNotificationService.Bridge.isConnected()
            WakanaNotificationService.Bridge.refreshRecentNotifs()
            notifs = WakanaNotificationService.Bridge.recentNotifs
        }
    }

    DisposableEffect(visible) {
        if (!visible) return@DisposableEffect onDispose { }
        val listener = object : WakanaNotificationService.Bridge.Listener {
            override fun onNotifPosted(notif: WakanaNotificationService.NotifSnapshot?) {
                notifs = WakanaNotificationService.Bridge.recentNotifs
                notifConnected = WakanaNotificationService.Bridge.isConnected()
            }
        }
        WakanaNotificationService.Bridge.addListener(listener)
        onDispose { WakanaNotificationService.Bridge.removeListener(listener) }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { -it / 4 },
        ),
        exit = fadeOut(tween(180)) + slideOutVertically(
            animationSpec = spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium),
            targetOffsetY = { -it / 4 },
        ),
    ) {
        val backdropColors = if (backdropBlurred) {
            listOf(Color(0x42080C15), Color(0x2C0D121E), Color(0x58060910))
        } else {
            listOf(Color(0xD8090E17), Color(0xC60E1524), Color(0xE0060910))
        }
        val sheenAlpha = if (backdropBlurred) 0.16f else 0.12f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = backdropColors))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            // Delicate top glass sheen veil instead of neon blobs
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = sheenAlpha), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.30f,
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val swipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
                Column(
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            var dragDelta = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { dragDelta = 0f },
                                onDragCancel = { dragDelta = 0f },
                                onHorizontalDrag = { _, dragAmount -> dragDelta += dragAmount },
                                onDragEnd = {
                                    if (dragDelta < -swipeThresholdPx && activeTab == 1) {
                                        activeTab = 0 // Swipe left from Notif (left) -> Quick Settings (right)
                                    } else if (dragDelta > swipeThresholdPx && activeTab == 0) {
                                        activeTab = 1 // Swipe right from Quick Settings (right) -> Notif (left)
                                    }
                                    dragDelta = 0f
                                },
                            )
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    // Separated Spatial Header: LEFT = Notifications (1) | RIGHT = Quick Settings (0)
                    val glassIconRim = Brush.verticalGradient(listOf(Color(0x96FFFFFF), Color(0x24FFFFFF)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = timeFmt.format(headerNow),
                                style = TextStyle(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    letterSpacing = (-1.0).sp,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Column(modifier = Modifier.padding(bottom = 5.dp)) {
                                Text(
                                    text = dateFmt.format(headerNow),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xE6FFFFFF),
                                )
                                Text(
                                    text = if (activeTab == 1) {
                                        if (!hideSensitive && notifs.isNotEmpty()) {
                                            "Notifikasi · ${notifs.size}"
                                        } else {
                                            "Notifikasi"
                                        }
                                    } else {
                                        when {
                                            snap.wifiConnected -> snap.wifiLabel
                                            snap.mobileDataOn -> snap.mobileLabel
                                            else -> "Offline"
                                        }
                                    },
                                    fontSize = 10.5.sp,
                                    color = Color(0xA6FFFFFF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (activeTab == 1) {
                                IconButton(
                                    onClick = { activeTab = 0 },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x28FFFFFF))
                                        .border(0.85.dp, glassIconRim, CircleShape)
                                        .testTag("origin_shade_jump_qs"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Buka Quick Settings",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    IconButton(
                                        onClick = { activeTab = 1 },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x28FFFFFF))
                                            .border(0.85.dp, glassIconRim, CircleShape)
                                            .testTag("origin_shade_jump_notif"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Notifications,
                                            contentDescription = "Buka Notifikasi",
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    if (!hideSensitive && notifs.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 10.dp, end = 10.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xF5FFFFFF)),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showTileCustomizer = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x28FFFFFF))
                                        .border(0.85.dp, glassIconRim, CircleShape)
                                        .testTag("origin_shade_edit_tiles"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Atur tile Control Center",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenLockScreen()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x28FFFFFF))
                                        .border(0.85.dp, glassIconRim, CircleShape)
                                        .testTag("origin_shade_lock"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Layar Kunci",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x28FFFFFF))
                                    .border(0.85.dp, glassIconRim, CircleShape)
                                    .testTag("origin_shade_close"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup panel",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Minimal 2-Dot Spatial Page Indicator (Left = Notifikasi, Right = Quick Settings)
                    val leftDotWidth by animateDpAsState(
                        targetValue = if (activeTab == 1) 24.dp else 6.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                        label = "leftDotW",
                    )
                    val rightDotWidth by animateDpAsState(
                        targetValue = if (activeTab == 0) 24.dp else 6.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                        label = "rightDotW",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable { activeTab = 1 }
                                .testTag("origin_shade_dot_notif"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(leftDotWidth)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (activeTab == 1) Color(0xF0FFFFFF) else Color(0x54FFFFFF)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable { activeTab = 0 }
                                .testTag("origin_shade_dot_qs"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(rightDotWidth)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (activeTab == 0) Color(0xF0FFFFFF) else Color(0x54FFFFFF)),
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            if (targetState == 0) {
                                // Left Notifikasi (1) -> Right Quick Settings (0)
                                (slideInHorizontally(tween(260)) { it / 2 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(210)) { -it / 2 } + fadeOut(tween(150)))
                            } else {
                                // Right Quick Settings (0) -> Left Notifikasi (1)
                                (slideInHorizontally(tween(260)) { -it / 2 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(210)) { it / 2 } + fadeOut(tween(150)))
                            }
                        },
                        label = "originShadeTab",
                    ) { tab ->
                        if (tab == 0) {
                            val visibleTiles = remember(orderedTiles, hiddenTileIds) {
                                orderedTiles.filterNot { it.id in hiddenTileIds }
                            }
                            val featuredIds = remember { setOf("ultra_power", "data_saver") }
                            val featuredTiles = remember(visibleTiles) {
                                visibleTiles.filter { it.id in featuredIds }
                            }
                            val deckTiles = remember(visibleTiles) {
                                visibleTiles.filterNot { it.id in featuredIds }
                            }
                            val handleTileClick: (LiquidTileMeta) -> Unit = { tile ->
                                when (tile.id) {
                                    "mobile_data" -> {
                                        val next = !snap.mobileDataOn
                                        snap = snap.copy(mobileDataOn = next, mobileDataEnabled = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleMobileData(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(500)
                                            refreshSnap()
                                        }
                                    }
                                    "airplane" -> {
                                        val next = !snap.airplaneOn
                                        snap = snap.copy(airplaneOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleAirplane(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(550)
                                            refreshSnap()
                                        }
                                    }
                                    "flashlight" -> runtime.onToggleTorch()
                                    "firewall" -> runtime.onToggleFirewall()
                                    "record" -> runtime.onToggleRecord()
                                    "standby" -> runtime.onStandBy()
                                    "lock_screen" -> {
                                        onDismiss()
                                        onOpenLockScreen()
                                    }
                                    "auto_brightness" -> {
                                        val target = !snap.autoBrightnessOn
                                        scope.launch {
                                            val (next, msg) = LiquidOsSystemEngine.toggleAutoBrightnessSystem(context, target)
                                            snap = snap.copy(autoBrightnessOn = next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    "rotation" -> {
                                        val target = !snap.autoRotateOn
                                        scope.launch {
                                            val (next, msg) = LiquidOsSystemEngine.toggleAutoRotateSystem(context, target)
                                            snap = snap.copy(autoRotateOn = next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    "dnd" -> {
                                        val target = !snap.dndOn
                                        scope.launch {
                                            val (next, msg) = LiquidOsSystemEngine.toggleDndSystem(context, target)
                                            snap = snap.copy(dndOn = next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    "ultra_power" -> {
                                        val next = !ultraPowerOn
                                        ultraPowerOn = next
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.setUltraPowerMode(
                                                context,
                                                next,
                                                allApps.map { it.packageName },
                                            )
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    "data_saver" -> {
                                        val next = !dataSaverOn
                                        dataSaverOn = next
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.setDataSaverMode(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    "dark_mode" -> {
                                        val next = !snap.darkModeOn
                                        snap = snap.copy(darkModeOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleDarkModeSystem(context, !next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(350)
                                            refreshSnap()
                                        }
                                    }
                                    "battery_saver_sys" -> {
                                        val next = !snap.lowPowerOn
                                        snap = snap.copy(lowPowerOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleBatterySaverSystem(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(350)
                                            refreshSnap()
                                        }
                                    }
                                    "usb_debug" -> {
                                        val next = !snap.usbDebugOn
                                        snap = snap.copy(usbDebugOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleUsbDebug(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(350)
                                            refreshSnap()
                                        }
                                    }
                                    "wireless_debug" -> {
                                        val next = !snap.wirelessDebugOn
                                        snap = snap.copy(wirelessDebugOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleWirelessDebug(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(350)
                                            refreshSnap()
                                        }
                                    }
                                    "private_dns" -> {
                                        val cur = snap.privateDnsMode
                                        snap = snap.copy(privateDnsMode = if (cur != "Mati") "Mati" else "Otomatis")
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.togglePrivateDns(context, cur)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(350)
                                            refreshSnap()
                                        }
                                    }
                                    "immersive_bar" -> {
                                        val next = !snap.immersiveStatusOn
                                        snap = snap.copy(immersiveStatusOn = next)
                                        scope.launch {
                                            val msg = LiquidOsSystemEngine.toggleImmersiveStatusBar(context, next)
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            delay(300)
                                            refreshSnap()
                                        }
                                    }
                                    "shizuku" -> LiquidOsSystemEngine.openShizuku(context)
                                    "hide_mode" -> {
                                        val next = !hideSensitive
                                        hideSensitive = next
                                        prefs.setLiquidHideSensitiveMode(next)
                                        Toast.makeText(
                                            context,
                                            if (next) "Mode Sembunyikan aktif" else "Notifikasi ditampilkan kembali",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    "watchdog" -> {
                                        expandedTileId = if (expandedTileId == "watchdog") null else "watchdog"
                                    }
                                    "game_space" -> {
                                        onDismiss()
                                        GameSpaceManager.openGameSpace(context)
                                    }
                                    else -> LiquidOsSystemEngine.openTileSettings(context, tile.id)
                                }
                            }
                            val handleTileLongClick: (LiquidTileMeta) -> Unit = { tile ->
                                if (tile.expandable) {
                                    expandedTileId = if (expandedTileId == tile.id) null else tile.id
                                } else if (tile.id !in listOf("flashlight", "firewall", "record", "standby", "lock_screen", "hide_mode")) {
                                    LiquidOsSystemEngine.openTileSettings(context, tile.id)
                                } else {
                                    showTileCustomizer = true
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Signature OriginOS 7 × Android 17 Bento Top Deck (156.dp exact symmetry)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(156.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    // Left Bento: Frosted glass housing stacked Wi-Fi + Bluetooth morphing pills
                                    Column(
                                        modifier = Modifier
                                            .weight(1.24f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color(0x26FFFFFF), Color(0x11FFFFFF)),
                                                ),
                                            )
                                            .border(
                                                width = 0.85.dp,
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(Color(0x88FFFFFF), Color(0x1EFFFFFF)),
                                                ),
                                                shape = RoundedCornerShape(28.dp),
                                            )
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ConnectivityHeroPill(
                                            title = "Wi-Fi",
                                            subtitle = snap.wifiLabel,
                                            icon = Icons.Rounded.Wifi,
                                            active = snap.wifiEnabled || snap.wifiConnected,
                                            expanded = expandedTileId == "wifi",
                                            adaptive = adaptive,
                                            testTag = "origin_cc_wifi",
                                            onClick = {
                                                val next = !(snap.wifiEnabled || snap.wifiConnected)
                                                snap = snap.copy(wifiEnabled = next, wifiLabel = if (next) "Menghubungkan…" else "Mati")
                                                scope.launch {
                                                    val msg = LiquidOsSystemEngine.toggleWifi(context, next)
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    delay(550)
                                                    refreshSnap()
                                                }
                                            },
                                            onExpandClick = {
                                                expandedTileId = if (expandedTileId == "wifi") null else "wifi"
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                        )
                                        ConnectivityHeroPill(
                                            title = "Bluetooth",
                                            subtitle = snap.btDetail,
                                            icon = Icons.Rounded.Bluetooth,
                                            active = snap.btEnabled,
                                            expanded = expandedTileId == "bluetooth",
                                            adaptive = adaptive,
                                            testTag = "origin_cc_bluetooth",
                                            onClick = {
                                                val next = !snap.btEnabled
                                                snap = snap.copy(btEnabled = next, btDetail = if (next) "Aktif" else "Mati")
                                                scope.launch {
                                                    val msg = LiquidOsSystemEngine.toggleBluetooth(context, next)
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    delay(550)
                                                    refreshSnap()
                                                }
                                            },
                                            onExpandClick = {
                                                expandedTileId = if (expandedTileId == "bluetooth") null else "bluetooth"
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                        )
                                    }

                                    // Right Bento: Dual Vertical Liquid Glass Capsule Sliders (Brightness & Volume)
                                    Row(
                                        modifier = Modifier
                                            .weight(0.76f)
                                            .fillMaxHeight(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        VerticalLiquidSlider(
                                            icon = Icons.Rounded.Brightness6,
                                            label = "Kecerahan",
                                            value = brightness,
                                            valueRange = 0.08f..1f,
                                            testTag = "origin_cc_brightness_slider",
                                            onValueChange = { v ->
                                                brightness = v
                                                LiquidOsSystemEngine.applyBrightnessFraction(context, v)
                                                scope.launch {
                                                    LiquidOsSystemEngine.applyBrightnessViaShellIfNeeded(context, v)
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                        VerticalLiquidSlider(
                                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                            label = "Volume",
                                            value = volume,
                                            valueRange = 0f..1f,
                                            testTag = "origin_cc_volume_slider",
                                            onValueChange = { v ->
                                                volume = v
                                                LiquidOsSystemEngine.applyVolumeFraction(context, v)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }

                                // Expandable detail panel for Wi-Fi / BT / Ultra Power / Data Saver / Watchdog
                                AnimatedVisibility(
                                    visible = expandedTileId != null,
                                    enter = expandVertically(spring(dampingRatio = 0.85f)) + fadeIn(tween(180)),
                                    exit = shrinkVertically(spring(dampingRatio = 0.9f)) + fadeOut(tween(140)),
                                ) {
                                    ExpandedTileDetailCard(
                                        tileId = expandedTileId.orEmpty(),
                                        snap = snap,
                                        adaptive = adaptive,
                                        runtime = runtime,
                                        ultraAllowedCount = ultraAllowedPkgs.size,
                                        ultraPowerOn = ultraPowerOn,
                                        dataSaverOn = dataSaverOn,
                                        onOpenUltraPicker = { showUltraPicker = true },
                                        onOpenDialer = { LiquidOsSystemEngine.openDialer(context) },
                                        onOpenSettings = { LiquidOsSystemEngine.openTileSettings(context, it) },
                                        onClose = { expandedTileId = null },
                                    )
                                }

                                // Featured Power Mode Strip (Ultra Power + Data Saver wide Android 17 pills)
                                if (featuredTiles.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        featuredTiles.forEach { tile ->
                                            val isActive = isTileActive(
                                                tileId = tile.id,
                                                snap = snap,
                                                runtime = runtime,
                                                ultraPowerOn = ultraPowerOn,
                                                dataSaverOn = dataSaverOn,
                                                hideSensitive = hideSensitive,
                                            )
                                            val accentOverride = when (tile.id) {
                                                "ultra_power" -> LiquidOsSystemEngine.ULTRA_POWER_COLOR
                                                "data_saver" -> LiquidOsSystemEngine.DATA_SAVER_COLOR
                                                else -> null
                                            }
                                            val badgeSub = when (tile.id) {
                                                "ultra_power" -> if (ultraPowerOn) "60 Hz Aktif" else "${ultraAllowedPkgs.size} pilih"
                                                "data_saver" -> if (dataSaverOn) "60 Hz Ringan" else "Semua apk"
                                                else -> null
                                            }
                                            DynamicQuickTile(
                                                tile = tile,
                                                active = isActive,
                                                badgeText = badgeSub,
                                                adaptive = adaptive,
                                                accentOverride = accentOverride,
                                                onClick = { handleTileClick(tile) },
                                                onLongClick = { handleTileLongClick(tile) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (featuredTiles.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }

                                // Unified OriginOS 7 × Android 17 4-Column Glass Quick Settings Deck
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color(0x26FFFFFF), Color(0x10FFFFFF)),
                                            ),
                                        )
                                        .border(
                                            width = 0.85.dp,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(Color(0x88FFFFFF), Color(0x1EFFFFFF)),
                                            ),
                                            shape = RoundedCornerShape(28.dp),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    deckTiles.chunked(4).forEach { rowTiles ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            rowTiles.forEach { tile ->
                                                val isActive = isTileActive(
                                                    tileId = tile.id,
                                                    snap = snap,
                                                    runtime = runtime,
                                                    ultraPowerOn = ultraPowerOn,
                                                    dataSaverOn = dataSaverOn,
                                                    hideSensitive = hideSensitive,
                                                )
                                                val accentOverride = when (tile.id) {
                                                    "record" -> LiquidOsSystemEngine.WARNING_COLOR
                                                    "hide_mode" -> Color(0xFFB388FF)
                                                    else -> null
                                                }
                                                CompactGlassDeckTile(
                                                    tile = tile,
                                                    active = isActive,
                                                    accentOverride = accentOverride,
                                                    onClick = { handleTileClick(tile) },
                                                    onLongClick = { handleTileLongClick(tile) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            repeat(4 - rowTiles.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                                // Bottom utility row with direct ON/OFF Bar OS replacement pill + Power Off button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BottomGlassActionPill(
                                        label = if (replaceBarOn && globalShadeOn) "Bar OS: ON" else "Bar OS: OFF",
                                        icon = Icons.Rounded.SwipeDown,
                                        adaptive = adaptive,
                                        highlighted = replaceBarOn && globalShadeOn,
                                        onClick = {
                                            val next = !(replaceBarOn && globalShadeOn)
                                            if (next && !Perms.canDrawOverlays(context)) {
                                                Toast.makeText(context, "Izinkan 'Tampil di atas aplikasi lain' dahulu", Toast.LENGTH_SHORT).show()
                                                Perms.launch(context, Perms.overlaySettings(context))
                                                return@BottomGlassActionPill
                                            }
                                            val appCtx = context.applicationContext
                                            replaceBarOn = next
                                            globalShadeOn = next
                                            scope.launch {
                                                val msg = LiquidOsSystemEngine.setReplaceSystemBarMode(appCtx, next)
                                                OverlayService.syncOrStop(appCtx)
                                                OverlayService.applyNow()
                                                Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
                                                if (!next) onDismiss()
                                            }
                                        },
                                        testTag = "origin_cc_toggle_bar_os",
                                        modifier = Modifier.weight(1.1f),
                                    )
                                    BottomGlassActionPill(
                                        label = "Atur Tile",
                                        icon = Icons.Rounded.Edit,
                                        adaptive = adaptive,
                                        onClick = { showTileCustomizer = true },
                                        testTag = "origin_cc_manage_tiles",
                                        modifier = Modifier.weight(0.95f),
                                    )
                                    BottomGlassActionPill(
                                        label = "Setelan",
                                        icon = Icons.Rounded.Settings,
                                        adaptive = adaptive,
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            } catch (_: Throwable) {
                                            }
                                        },
                                        testTag = "origin_cc_settings",
                                        modifier = Modifier.weight(0.95f),
                                    )
                                    IconButton(
                                        onClick = { showMasterOffDialog = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x38FF5252))
                                            .border(0.85.dp, Color(0x88FF7A7A), CircleShape)
                                            .testTag("origin_cc_power_off_bar"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PowerSettingsNew,
                                            contentDescription = "Matikan semua layanan latar belakang & komponen melayang",
                                            tint = Color(0xFFFFA0A0),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 24.dp),
                            ) {
                                GroupedNotificationPanelContent(
                                    adaptive = adaptive,
                                    notifs = notifs,
                                    isConnected = notifConnected,
                                    hideSensitive = hideSensitive,
                                    onToggleHide = {
                                        hideSensitive = !hideSensitive
                                        prefs.setLiquidHideSensitiveMode(hideSensitive)
                                    },
                                    onOpenAccessSettings = {
                                        try {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        } catch (_: Throwable) {
                                            Toast.makeText(context, "Buka Setelan Akses Notifikasi", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onTapNotif = { item ->
                                        try {
                                            val pi = item.contentIntent
                                            if (pi != null) {
                                                pi.send()
                                            } else {
                                                context.packageManager.getLaunchIntentForPackage(item.pkg)?.let { li ->
                                                    li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    context.startActivity(li)
                                                }
                                            }
                                        } catch (_: Throwable) {
                                        }
                                        onDismiss()
                                    },
                                    onDismissNotif = { key ->
                                        WakanaNotificationService.Bridge.dismissNotifByKey(key)
                                        notifs = WakanaNotificationService.Bridge.recentNotifs
                                    },
                                    onClearGroup = { keys ->
                                        keys.forEach { WakanaNotificationService.Bridge.dismissNotifByKey(it) }
                                        notifs = WakanaNotificationService.Bridge.recentNotifs
                                    },
                                    onClearAll = {
                                        WakanaNotificationService.Bridge.dismissAllRecent()
                                        notifs = emptyList()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTileCustomizer) {
        LiquidOsTileCustomizerDialog(
            adaptive = adaptive,
            orderedTiles = orderedTiles,
            hiddenTileIds = hiddenTileIds,
            batteryStyle = batteryStyle,
            showNetSpeed = showNetSpeed,
            showDualSim = showDualSim,
            onChangeBatteryStyle = {
                batteryStyle = it
                prefs.setLiquidBatteryStyle(it)
            },
            onToggleNetSpeed = {
                showNetSpeed = it
                prefs.setLiquidShowNetSpeed(it)
            },
            onToggleDualSim = {
                showDualSim = it
                prefs.setLiquidShowDualSim(it)
            },
            onToggleTileVisible = { id, visible ->
                val next = if (visible) hiddenTileIds - id else hiddenTileIds + id
                hiddenTileIds = next
                prefs.setLiquidHiddenTiles(next)
                if (prefs.liquidTileOrder().isEmpty()) {
                    prefs.setLiquidTileOrder(orderedTiles.map { it.id })
                }
            },
            onMoveTile = { id, delta ->
                val list = orderedTiles.toMutableList()
                val idx = list.indexOfFirst { it.id == id }
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx >= 0 && idx != target) {
                    val item = list.removeAt(idx)
                    list.add(target, item)
                    orderedTiles = list
                    prefs.setLiquidTileOrder(list.map { it.id })
                }
            },
            onResetDefaults = {
                val defOrder = LiquidOsSystemEngine.DEFAULT_TILES
                val defHidden = defOrder.filterNot { it.defaultVisible }.map { it.id }.toSet()
                orderedTiles = defOrder
                hiddenTileIds = defHidden
                prefs.setLiquidTileOrder(emptyList())
                prefs.setLiquidHiddenTiles(emptySet())
            },
            onDismiss = { showTileCustomizer = false },
        )
    }

    if (showUltraPicker) {
        UltraPowerAppPickerDialog(
            adaptive = adaptive,
            allApps = allApps,
            selectedPkgs = ultraAllowedPkgs,
            onTogglePkg = { pkg, checked ->
                val next = if (checked) ultraAllowedPkgs + pkg else ultraAllowedPkgs - pkg
                ultraAllowedPkgs = next
                prefs.setLiquidUltraPowerAllowedPkgs(next)
            },
            onDismiss = { showUltraPicker = false },
        )
    }

    if (showMasterOffDialog) {
        val activeItems = remember(showMasterOffDialog) {
            MasterPowerController.activeComponentLabels(context)
        }
        MasterPowerOffDialog(
            activeItems = activeItems,
            shuttingDown = shuttingDown,
            onConfirm = {
                if (shuttingDown) return@MasterPowerOffDialog
                val appCtx = context.applicationContext
                shuttingDown = true
                replaceBarOn = false
                globalShadeOn = false
                scope.launch {
                    val report = MasterPowerController.shutdownAll(appCtx)
                    shuttingDown = false
                    showMasterOffDialog = false
                    Toast.makeText(appCtx, report.summaryMessage, Toast.LENGTH_LONG).show()
                    onDismiss()
                }
            },
            onDismiss = {
                if (!shuttingDown) showMasterOffDialog = false
            },
        )
    }
}

@Composable
private fun MasterPowerOffDialog(
    activeItems: List<String>,
    shuttingDown: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xEC0C1018),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x38FF5252))
                        .border(0.85.dp, Color(0x88FF7A7A), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = Color(0xFFFF8F8F),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = "Matikan Semua Layanan?",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (activeItems.isEmpty()) {
                        "Tidak ada layanan latar belakang atau komponen melayang lain yang terdeteksi aktif. Tetap matikan total bar Quick Settings dan reset semua overlay?"
                    } else {
                        "Semua layanan latar belakang, overlay melayang, sensor, audio DSP, dan bar Quick Settings berikut akan dihentikan bersih:"
                    },
                    fontSize = 12.5.sp,
                    color = Color(0xCCFFFFFF),
                )
                if (activeItems.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x18FFFFFF))
                            .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        activeItems.forEach { label ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF7A7A)),
                                )
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    color = Color(0xEEFFFFFF),
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Fitur tidak akan aktif otomatis lagi sampai Anda menyalakannya kembali.",
                    fontSize = 11.sp,
                    color = Color(0x99FFFFFF),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !shuttingDown,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("origin_cc_master_off_cancel"),
            ) {
                Text("Batal", color = Color(0xCCFFFFFF))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !shuttingDown,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD93B3B),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("origin_cc_master_off_confirm"),
            ) {
                if (shuttingDown) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mematikan…")
                } else {
                    Text("Matikan Semua")
                }
            }
        },
    )
}

private fun isTileActive(
    tileId: String,
    snap: LiquidStatusSnapshot,
    runtime: LauncherWidgetRuntimeState,
    ultraPowerOn: Boolean,
    dataSaverOn: Boolean,
    hideSensitive: Boolean,
): Boolean = when (tileId) {
    "mobile_data" -> snap.mobileDataOn
    "airplane" -> snap.airplaneOn
    "flashlight" -> runtime.torchOn
    "auto_brightness" -> snap.autoBrightnessOn
    "rotation" -> snap.autoRotateOn
    "dnd" -> snap.dndOn
    "ultra_power" -> ultraPowerOn
    "data_saver" -> dataSaverOn
    "firewall" -> runtime.fwRunning
    "shizuku" -> snap.shizukuReady
    "record" -> runtime.recRunning
    "dark_mode" -> snap.darkModeOn
    "battery_saver_sys" -> snap.lowPowerOn
    "immersive_bar" -> snap.immersiveStatusOn
    "private_dns" -> snap.privateDnsMode != "Mati"
    "vpn" -> snap.vpnActive
    "usb_debug" -> snap.usbDebugOn
    "wireless_debug" -> snap.wirelessDebugOn
    "hide_mode" -> hideSensitive
    else -> false
}


@Composable
private fun ConnectivityHeroPill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    expanded: Boolean,
    adaptive: OriginAdaptiveColors,
    testTag: String,
    onClick: () -> Unit,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "connHeroScale",
    )
    val corner by animateDpAsState(
        targetValue = if (active) 32.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "connHeroCorner",
    )
    val shape = RoundedCornerShape(corner)
    val fgMain = if (active) Color(0xFF0A0D12) else Color.White
    val fgSub = if (active) Color(0xBE0A0D12) else Color(0xC2FFFFFF)

    Row(
        modifier = modifier
            .heightIn(min = 60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (active) {
                    Brush.verticalGradient(colors = listOf(Color(0xF6FFFFFF), Color(0xDDEEF2F9)))
                } else {
                    Brush.verticalGradient(colors = listOf(Color(0x2EFFFFFF), Color(0x14FFFFFF)))
                },
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = if (active) listOf(Color.White, Color(0xAAFFFFFF)) else listOf(Color(0x8CFFFFFF), Color(0x22FFFFFF)),
                ),
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
            )
            .testTag(testTag)
            .padding(start = 8.dp, end = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (active) Color(0x1C000000) else Color(0x24FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = fgMain,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fgMain,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = fgSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .width(0.7.dp)
                .height(26.dp)
                .background(if (active) Color(0x24000000) else Color(0x30FFFFFF)),
        )
        IconButton(
            onClick = onExpandClick,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Detail $title",
                tint = fgSub,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * OriginOS 7 × Android 17 vertical Liquid Glass capsule slider.
 * Fills bottom-up with luminous pearl-white glass, contrast-aware icon at bottom and % at top.
 */
@Composable
private fun VerticalLiquidSlider(
    icon: ImageVector,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val animFrac by animateFloatAsState(
        targetValue = frac,
        animationSpec = tween(durationMillis = 60),
        label = "vertLiquidSlider_$label",
    )
    val fillFrac = animFrac.coerceAtLeast(0.07f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x2AFFFFFF), Color(0x12FFFFFF)),
                ),
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x96FFFFFF), Color(0x22FFFFFF)),
                ),
                shape = RoundedCornerShape(28.dp),
            )
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val target = (1f - offset.y / h).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + target * span)
                }
            }
            .pointerInput(valueRange) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val target = (1f - change.position.y / h).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + target * span)
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Bottom-up Liquid Glass pearl fill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fillFrac)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFCFFFFFF), Color(0xDCEAF0F8)),
                    ),
                ),
        )
        // Top live percentage
        Text(
            text = "${(frac * 100f).roundToInt()}%",
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (fillFrac > 0.85f) Color(0xFF0B0E14) else Color(0xEEFFFFFF),
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
        )
        // Bottom embedded icon
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (fillFrac > 0.16f) Color(0xFF0B0E14) else Color.White,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .size(21.dp),
        )
    }
}

/**
 * Neat OriginOS 7 × Android 17 4-column Quick Settings tile.
 * Morphs smoothly from frosted squircle (OFF) to full pearl-white glass circle (ON).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactGlassDeckTile(
    tile: LiquidTileMeta,
    active: Boolean,
    accentOverride: Color?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "deckTileScale_${tile.id}",
    )
    val corner by animateDpAsState(
        targetValue = if (active) 27.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "deckTileCorner_${tile.id}",
    )
    val shape = RoundedCornerShape(corner)
    val fgMain = if (active) Color(0xFF0B0E14) else Color(0xF2FFFFFF)
    val dotTint = accentOverride?.takeIf { active }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("liquid_tile_${tile.id}")
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(shape)
                .background(
                    if (active) {
                        Brush.verticalGradient(colors = listOf(Color(0xF8FFFFFF), Color(0xDDEEF2F9)))
                    } else {
                        Brush.verticalGradient(colors = listOf(Color(0x28FFFFFF), Color(0x13FFFFFF)))
                    },
                )
                .border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = if (active) listOf(Color.White, Color(0xA6FFFFFF)) else listOf(Color(0x82FFFFFF), Color(0x20FFFFFF)),
                    ),
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = tile.label,
                tint = dotTint ?: fgMain,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = tile.label,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) Color.White else Color(0xD9FFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Android 17 Expressive chunky Liquid Glass capsule slider (no thin line or thumb dot).
 * Supports smooth tap-to-jump and continuous horizontal drag with live contrast flipping.
 */
@Composable
private fun ExpressiveLiquidSlider(
    icon: ImageVector,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val animFrac by animateFloatAsState(
        targetValue = frac,
        animationSpec = tween(durationMillis = 60),
        label = "liquidSliderFill_$label",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x2CFFFFFF), Color(0x16FFFFFF)),
                ),
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x96FFFFFF), Color(0x24FFFFFF)),
                ),
                shape = RoundedCornerShape(28.dp),
            )
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val target = (offset.x / w).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + target * span)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val target = (change.position.x / w).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + target * span)
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart,
    ) {
        val fillFrac = animFrac.coerceAtLeast(0.06f)
        // Luminous Liquid Glass pill fill
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fillFrac)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xE0FFFFFF), Color(0xFAFFFFFF)),
                    ),
                ),
        )
        // Contrast-aware embedded icon + label + percentage readout
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (fillFrac > 0.12f) Color(0xFF0B0E14) else Color.White,
                    modifier = Modifier.size(21.dp),
                )
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (fillFrac > 0.30f) Color(0xFF0B0E14) else Color.White,
                )
            }
            Text(
                text = "${(frac * 100f).roundToInt()}%",
                style = TextStyle(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (fillFrac > 0.88f) Color(0xFF0B0E14) else Color(0xF0FFFFFF),
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DynamicQuickTile(
    tile: LiquidTileMeta,
    active: Boolean,
    badgeText: String?,
    adaptive: OriginAdaptiveColors,
    accentOverride: Color?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "dynTileScale_${tile.id}",
    )
    // Authentic Android 17 Expressive shape morph: squircle when OFF -> full pill when ON
    val corner by animateDpAsState(
        targetValue = if (active) 33.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
        label = "dynTileCorner_${tile.id}",
    )
    val shape = RoundedCornerShape(corner)
    val fgMain = if (active) Color(0xFF0B0E14) else Color(0xF4FFFFFF)
    val fgSub = if (active) Color(0xB80B0E14) else Color(0xB8FFFFFF)
    val dotTint = accentOverride?.takeIf { active }

    Row(
        modifier = modifier
            .height(66.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (active) {
                    Brush.verticalGradient(colors = listOf(Color(0xF6FFFFFF), Color(0xDCEEF2F9)))
                } else {
                    Brush.verticalGradient(colors = listOf(Color(0x28FFFFFF), Color(0x13FFFFFF)))
                },
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = if (active) listOf(Color.White, Color(0xA6FFFFFF)) else listOf(Color(0x80FFFFFF), Color(0x20FFFFFF)),
                ),
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("liquid_tile_${tile.id}")
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (active) Color(0x1B000000) else Color(0x22FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = tile.label,
                tint = dotTint ?: fgMain,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tile.label,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = fgMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (!badgeText.isNullOrBlank()) badgeText else if (active) "Aktif" else "Mati",
                fontSize = 10.sp,
                color = fgSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpandedTileDetailCard(
    tileId: String,
    snap: LiquidStatusSnapshot,
    adaptive: OriginAdaptiveColors,
    runtime: LauncherWidgetRuntimeState,
    ultraAllowedCount: Int,
    ultraPowerOn: Boolean,
    dataSaverOn: Boolean,
    onOpenUltraPicker: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenSettings: (String) -> Unit,
    onClose: () -> Unit,
) {
    OriginGlowCard(
        adaptive = adaptive,
        cornerRadius = 22.dp,
        contentPadding = 12.dp,
        glowStrength = 0.9f,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (tileId) {
                        "wifi" -> "Jaringan Wi-Fi"
                        "bluetooth" -> "Perangkat Bluetooth"
                        "ultra_power" -> "Ultra Power (Ekstrem 60 Hz)"
                        "data_saver" -> "Data Saver (Ringan 60 Hz)"
                        "watchdog" -> "Watchdog — Monitor Sistem"
                        else -> "Detail"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup detail", tint = Color(0xCCFFFFFF), modifier = Modifier.size(16.dp))
                }
            }
            when (tileId) {
                "wifi" -> {
                    Text(
                        text = if (snap.wifiConnected) "Terhubung ke: ${snap.wifiLabel} (Sinyal ${snap.wifiLevel}/4)" else "Wi-Fi belum terhubung.",
                        fontSize = 11.5.sp,
                        color = Color(0xDDFFFFFF),
                    )
                    TextButton(onClick = { onOpenSettings("wifi") }) {
                        Text("Buka Panel Internet →", color = adaptive.accent, fontSize = 12.sp)
                    }
                }
                "bluetooth" -> {
                    Text(
                        text = if (snap.btEnabled) "Status: ${snap.btDetail}" else "Bluetooth sedang mati.",
                        fontSize = 11.5.sp,
                        color = Color(0xDDFFFFFF),
                    )
                    TextButton(onClick = { onOpenSettings("bluetooth") }) {
                        Text("Kelola Perangkat Bluetooth →", color = adaptive.accent, fontSize = 12.sp)
                    }
                }
                "ultra_power" -> {
                    Text(
                        text = "Status: ${if (ultraPowerOn) "AKTIF (60 Hz)" else "Mati"} · $ultraAllowedCount aplikasi dipilih.\nHanya Telepon & aplikasi pilihan yang tetap berjalan (memerlukan Shizuku/Root untuk hentikan aplikasi latar belakang).",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xDDFFFFFF),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onOpenUltraPicker) {
                            Text("Pilih Aplikasi ($ultraAllowedCount)", color = LiquidOsSystemEngine.ULTRA_POWER_COLOR, fontSize = 12.sp)
                        }
                        TextButton(onClick = onOpenDialer) {
                            Icon(Icons.Rounded.Phone, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Telepon", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                "data_saver" -> {
                    Text(
                        text = "Status: ${if (dataSaverOn) "AKTIF (60 Hz Ringan)" else "Mati"}.\nSemua aplikasi tetap berjalan normal dengan layar 60 Hz & pembatasan data latar belakang ringan.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xDDFFFFFF),
                    )
                    TextButton(onClick = { onOpenSettings("data_saver") }) {
                        Text("Buka Penghemat Data OS →", color = LiquidOsSystemEngine.DATA_SAVER_COLOR, fontSize = 12.sp)
                    }
                }
                "watchdog" -> {
                    val tempStr = if (!runtime.battTemp.isNaN()) String.format("%.1f°C", runtime.battTemp) else "–"
                    val fpsStr = if (runtime.fpsState.fps > 0f) "${runtime.fpsState.fps.roundToInt()} FPS" else "– FPS"
                    Text(
                        text = "RAM: ${runtime.ramPct}% · CPU: ${runtime.cpuGpu.totalCpuPct}% · Suhu: $tempStr · $fpsStr",
                        fontSize = 11.5.sp,
                        color = Color(0xE8FFFFFF),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = runtime.onCleanRam) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = adaptive.accent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (runtime.cleaningRam) "Membersihkan..." else "Bersihkan RAM", color = adaptive.accent, fontSize = 12.sp)
                        }
                        TextButton(onClick = runtime.onOpenWakana) {
                            Text("Buka Wakana →", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomGlassActionPill(
    label: String,
    icon: ImageVector,
    adaptive: OriginAdaptiveColors,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val fg = if (highlighted) Color(0xFF0B0E14) else Color.White
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(
                if (highlighted) {
                    Brush.verticalGradient(listOf(Color(0xF6FFFFFF), Color(0xDCEEF2F9)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x2CFFFFFF), Color(0x14FFFFFF)))
                },
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = if (highlighted) listOf(Color.White, Color(0xA6FFFFFF)) else listOf(Color(0x88FFFFFF), Color(0x22FFFFFF)),
                ),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GroupedNotificationPanelContent(
    adaptive: OriginAdaptiveColors,
    notifs: List<WakanaNotificationService.NotifSnapshot>,
    isConnected: Boolean,
    hideSensitive: Boolean,
    onToggleHide: () -> Unit,
    onOpenAccessSettings: () -> Unit,
    onTapNotif: (WakanaNotificationService.NotifSnapshot) -> Unit,
    onDismissNotif: (String) -> Unit,
    onClearGroup: (List<String>) -> Unit,
    onClearAll: () -> Unit,
) {
    val grouped = remember(notifs) { notifs.groupBy { it.pkg }.entries.toList() }
    var collapsedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!isConnected) {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 24.dp,
                contentPadding = 16.dp,
                onClick = onOpenAccessSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .testTag("origin_notif_enable_access"),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = adaptive.accent,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aktifkan Akses Notifikasi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Ketuk untuk menampilkan grup notifikasi transparan bergaya OriginOS 7. Privasi pesan tetap disembunyikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCFFFFFF),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else if (hideSensitive) {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 24.dp,
                contentPadding = 16.dp,
                onClick = onToggleHide,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color(0xFFB388FF), modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Notifikasi Disembunyikan", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text("Mode Privasi aktif · Ketuk untuk menampilkan kembali.", style = MaterialTheme.typography.bodySmall, color = Color(0xB8FFFFFF))
                }
            }
        } else if (notifs.isEmpty()) {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 24.dp,
                contentPadding = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = Color(0xB8FFFFFF), modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Tidak ada notifikasi baru", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text("Semua bersih dan tenang.", style = MaterialTheme.typography.bodySmall, color = Color(0xB8FFFFFF))
                }
            }
        } else {
            // Header row + Clear All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${notifs.size} Notifikasi · ${grouped.size} Grup",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xE8FFFFFF),
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(Color(0x22FFFFFF))
                        .border(0.8.dp, adaptive.accent.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onClearAll)
                        .testTag("origin_notif_clear_all")
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear All", tint = adaptive.accent, modifier = Modifier.size(16.dp))
                        Text("Clear All", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = adaptive.accent)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(grouped, key = { it.key }) { (pkg, itemsInGroup) ->
                    val first = itemsInGroup.first()
                    val isMulti = itemsInGroup.size > 1
                    val isCollapsed = pkg in collapsedGroups

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x32FFFFFF), Color(0x1CFFFFFF), Color(0x14FFFFFF)),
                                ),
                            )
                            .border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0x98FFFFFF), Color(0x2EFFFFFF), Color(0x1AFFFFFF)),
                                ),
                                shape = RoundedCornerShape(24.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Group header row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isMulti) {
                                            collapsedGroups = if (isCollapsed) collapsedGroups - pkg else collapsedGroups + pkg
                                        } else {
                                            onTapNotif(first)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (first.icon != null) {
                                    Image(
                                        bitmap = first.icon.asImageBitmap(),
                                        contentDescription = first.appName,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(adaptive.accent.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = first.appName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isMulti) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(adaptive.accent.copy(alpha = 0.34f))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = "${itemsInGroup.size}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${formatRelativeTime(first.timeMs)} · Ketuk untuk membuka",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xCCFFFFFF),
                                        maxLines = 1,
                                    )
                                }
                                IconButton(
                                    onClick = { onClearGroup(itemsInGroup.map { it.key }) },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus grup ${first.appName}",
                                        tint = Color(0xC0FFFFFF),
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }

                            // Expandable items inside multi-notification group with hairline dividers
                            if (isMulti && !isCollapsed) {
                                itemsInGroup.forEach { entry ->
                                    HorizontalDivider(color = Color(0x28FFFFFF), thickness = 0.6.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onTapNotif(entry) }
                                            .padding(start = 44.dp, top = 2.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${entry.appName} · ${formatRelativeTime(entry.timeMs)}",
                                            fontSize = 11.sp,
                                            color = Color(0xD8FFFFFF),
                                            maxLines = 1,
                                        )
                                        IconButton(
                                            onClick = { onDismissNotif(entry.key) },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color(0x99FFFFFF), modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeTime(timeMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timeMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Baru saja"
        diffSec < 3600L -> "${diffSec / 60L} mnt lalu"
        diffSec < 86400L -> "${diffSec / 3600L} jam lalu"
        else -> "${diffSec / 86400L} hr lalu"
    }
}
