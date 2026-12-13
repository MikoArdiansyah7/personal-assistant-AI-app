package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.overlay.NetMonitor
import com.wakanakinme.aiservise.overlay.WakanaNotificationService
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Liquid Glass iPhone 17 / 18 Pro Max wallpaper canvas supporting built-in GPU gradients,
 * the bundled illustration, and a user-selected custom gallery image (presetIndex = 6).
 */
@Composable
fun IosLiquidWallpaper(
    presetIndex: Int,
    customWallpaperVersion: Int = 0,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    var customBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(presetIndex, customWallpaperVersion) {
        customBmp = if (presetIndex == 6) {
            withContext(Dispatchers.IO) { CustomImageStore.loadWallpaperBitmap(context) }
        } else {
            null
        }
    }

    val palette = when (presetIndex) {
        1 -> Triple(Color(0xFF061124), Color(0xFF154278), Color(0xFF0A2444)) // Pacific Blue
        2 -> Triple(Color(0xFF160D06), Color(0xFF6E3B18), Color(0xFF2B170A)) // Desert Titanium
        3 -> Triple(Color(0xFF041410), Color(0xFF125A44), Color(0xFF08261D)) // Emerald Aurora
        4 -> Triple(Color(0xFF000000), Color(0xFF040507), Color(0xFF000000)) // Pure OLED
        7 -> Triple(Color(0xFF080E1C), Color(0xFF1A5B85), Color(0xFF2E2258)) // Android 17/18 Expressive
        8 -> Triple(Color(0xFF110918), Color(0xFF832D68), Color(0xFF1B456A)) // Waifu Sakura Night
        else -> Triple(Color(0xFF07090E), Color(0xFF283142), Color(0xFF121620)) // Obsidian Titanium
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.first),
    ) {
        if (presetIndex == 6 && customBmp != null) {
            Image(
                bitmap = customBmp!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x8806080D), Color(0x5206080D), Color(0x9C05070B)),
                        ),
                    ),
            )
        } else if (presetIndex == 5 || (presetIndex == 6 && customBmp == null)) {
            Image(
                painter = painterResource(R.drawable.app_bg_custom),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x8806080D), Color(0x5206080D), Color(0x9C05070B)),
                        ),
                    ),
            )
        } else if (presetIndex != 4) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.third, palette.first, Color(0xFF030407)),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.second.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.24f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.22f, size.height * 0.24f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.second.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.72f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.85f, size.height * 0.72f),
                )
            }
        }
        content()
    }
}

@Composable
fun IosGlassWidgetCard(
    modifier: Modifier = Modifier,
    themeMode: Int = 0,
    contentPadding: Dp = 10.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val corner = when (themeMode) {
        1 -> 22.dp
        2 -> 21.dp
        else -> 19.dp
    }
    val shape = RoundedCornerShape(corner)
    val fillColors = when (themeMode) {
        1 -> listOf(Color(0x3E23344D), Color(0x280E1624)) // Android 17/18 Expressive
        2 -> listOf(Color(0x3D3A213A), Color(0x28130D1B)) // Waifu Sakura Glass
        else -> listOf(Color(0x40FFFFFF), Color(0x220C1017)) // iPhone 18 Liquid Glass
    }
    val rimColors = when (themeMode) {
        1 -> listOf(Color(0x707FD0FF), Color(0x2080A8FF))
        2 -> listOf(Color(0x75FF9CE3), Color(0x208CEBFF))
        else -> listOf(Color(0x6EFFFFFF), Color(0x1EFFFFFF))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(colors = fillColors))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(colors = rimColors),
                shape = shape,
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Optional themed system icon/status bar inside the launcher (iPhone 18 Pro Max, Android 17/18 Expressive,
 * or Waifu Pill). Reads battery passively only while Launcher is visible.
 */
@Composable
fun LauncherSystemIconBar(
    barStyle: Int,
    onClickSettings: () -> Unit,
) {
    if (barStyle == 3) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battPct by remember { mutableIntStateOf(-1) }
    var battCharging by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) isResumed = true
            if (event == Lifecycle.Event.ON_PAUSE) isResumed = false
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(isResumed) {
        while (isResumed) {
            nowMs = System.currentTimeMillis()
            delay(5000L)
        }
    }

    DisposableEffect(isResumed) {
        if (!isResumed) return@DisposableEffect onDispose { }
        val recv = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val lv = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lv >= 0 && sc > 0) battPct = (lv * 100f / sc).roundToInt()
                battCharging = st == BatteryManager.BATTERY_STATUS_CHARGING || plugged
            }
        }
        val sticky = try {
            ContextCompat.registerReceiver(
                context,
                recv,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        } catch (_: Throwable) {
            null
        }
        if (sticky != null) recv.onReceive(context, sticky)
        onDispose {
            try {
                context.unregisterReceiver(recv)
            } catch (_: Throwable) {
            }
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeText = timeFmt.format(Date(nowMs))
    val battText = if (battPct >= 0) "$battPct%" else "–"

    val pillColor = when (barStyle) {
        1 -> Color(0x3620354F)
        2 -> Color(0x38422244)
        else -> Color(0x2AFFFFFF)
    }
    val rimColor = when (barStyle) {
        1 -> Color(0x557FD0FF)
        2 -> Color(0x66FF9CE3)
        else -> Color(0x40FFFFFF)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .clip(CircleShape)
            .background(pillColor)
            .border(1.dp, rimColor, CircleShape)
            .clickable(onClick = onClickSettings)
            .testTag("launcher_system_icon_bar")
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (barStyle == 2) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFFF9CE3),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            } else if (barStyle == 1) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF7FD0FF),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = when (barStyle) {
                    1 -> "$timeText · Android 18"
                    2 -> "$timeText · Wakana ♡"
                    else -> "$timeText · iPhone 18"
                },
                style = MaterialTheme.typography.labelMedium,
                color = WakanaPalette.White,
            )
        }

        if (barStyle == 0) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF000000))
                    .border(0.8.dp, Color(0x44FFFFFF), CircleShape),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SignalCellularAlt,
                contentDescription = "Sinyal",
                tint = WakanaPalette.White,
                modifier = Modifier.size(13.dp),
            )
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                tint = if (barStyle == 1) Color(0xFF7FD0FF) else WakanaPalette.White,
                modifier = Modifier.size(13.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (battCharging) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Mengisi daya",
                        tint = Color(0xFF5CE09A),
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = battText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (battCharging) Color(0xFF5CE09A) else WakanaPalette.White,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IosLauncherWidgetsSection(
    themeMode: Int,
    specLayout: Int,
    refreshIntervalMs: Int,
    showClock: Boolean,
    showTelemetry: Boolean,
    showAtAGlance: Boolean,
    showWaifu: Boolean,
    showNetwork: Boolean,
    showCores: Boolean,
    showControls: Boolean,
    showMedia: Boolean,
    showPhoto: Boolean,
    photoAspect: Int,
    photoVersion: Int,
    onOpenWakana: () -> Unit,
    onPickWidgetPhoto: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs.get(context) }
    val telemetryReader = remember { SystemTelemetryReader() }
    val maxDisplayHz = remember(context) { detectMaxDisplayHz(context) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battPct by remember { mutableIntStateOf(-1) }
    var battTemp by remember { mutableFloatStateOf(Float.NaN) }
    var battVoltMv by remember { mutableIntStateOf(0) }
    var battWatts by remember { mutableDoubleStateOf(0.0) }
    var battCharging by remember { mutableStateOf(false) }

    var ramPct by remember { mutableIntStateOf(0) }
    var ramUsedGb by remember { mutableStateOf("–") }
    var ramTotalGb by remember { mutableStateOf("–") }
    var cleaningRam by remember { mutableStateOf(false) }

    var fpsState by remember { mutableStateOf(FpsRepository.get()) }
    var cpuGpu by remember {
        mutableStateOf(
            CpuGpuSnapshot(false, -1, emptyList(), GpuReading(-1, -1, "–")),
        )
    }

    var netPingMs by remember { mutableIntStateOf(-1) }
    var netNote by remember { mutableStateOf("") }
    var netDownBps by remember { mutableLongStateOf(-1L) }
    var netUpBps by remember { mutableLongStateOf(-1L) }

    var fwRunning by remember { mutableStateOf(FirewallVpnService.running) }
    var recRunning by remember { mutableStateOf(RecorderService.running) }
    var torchOn by remember { mutableStateOf(ProFeaturesEngine.torchOn) }
    var mediaSnap by remember { mutableStateOf(WakanaNotificationService.Bridge.media) }
    var quoteOffset by remember { mutableIntStateOf(prefs.waifuQuoteOffset()) }

    val refreshRamNow: () -> Unit = remember(context) {
        {
            try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                if (mi.totalMem > 0) {
                    val used = mi.totalMem - mi.availMem
                    ramPct = ((used * 100.0) / mi.totalMem).roundToInt().coerceIn(0, 100)
                    ramUsedGb = String.format(Locale.US, "%.1f", used / 1073741824.0)
                    ramTotalGb = String.format(Locale.US, "%.1f", mi.totalMem / 1073741824.0)
                }
            } catch (_: Throwable) {
            }
        }
    }

    val runCleanRam: () -> Unit = {
        if (!cleaningRam) {
            cleaningRam = true
            scope.launch {
                val r = withContext(Dispatchers.IO) { RamCleaner.clean(context) }
                cleaningRam = false
                refreshRamNow()
                val mb = r.freedBytes / 1048576L
                onToast(
                    when {
                        r.limited -> "Android 14+ butuh Shizuku / Root untuk bersihkan RAM penuh"
                        mb >= 20L -> "RAM dibebaskan sekitar $mb MB"
                        else -> "Pembersihan RAM selesai"
                    },
                )
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(
        isResumed,
        refreshIntervalMs,
        showClock,
        showTelemetry,
        showAtAGlance,
        showWaifu,
        showCores,
    ) {
        val stepMs = refreshIntervalMs.toLong().coerceIn(2000L, 5000L)
        while (isResumed) {
            nowMs = System.currentTimeMillis()
            if (showTelemetry || showAtAGlance || showWaifu || showCores) {
                refreshRamNow()
            }
            if (showTelemetry || showCores) {
                val snap = withContext(Dispatchers.IO) { telemetryReader.sample(context) }
                cpuGpu = snap
            }
            delay(stepMs)
        }
    }

    DisposableEffect(isResumed, showNetwork) {
        val netMonitor = if (isResumed && showNetwork) {
            NetMonitor(context, prefs) { r ->
                netPingMs = r.pingMs
                netNote = r.note
                netDownBps = r.rxBps
                netUpBps = r.txBps
            }.also { it.start() }
        } else {
            null
        }
        onDispose { netMonitor?.stop() }
    }

    DisposableEffect(isResumed) {
        if (!isResumed) return@DisposableEffect onDispose { }
        val fpsL = FpsRepository.Listener { fpsState = it }
        val fwL = Runnable { fwRunning = FirewallVpnService.running }
        val recL = Runnable { recRunning = RecorderService.running }
        val proL = Runnable { torchOn = ProFeaturesEngine.torchOn }
        val mediaL = object : WakanaNotificationService.Bridge.Listener {
            override fun onMediaChanged(media: WakanaNotificationService.MediaSnapshot) {
                mediaSnap = media
            }
        }
        val batRecv = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val lv = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val tp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                val mv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                val st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lv >= 0 && sc > 0) battPct = (lv * 100f / sc).roundToInt()
                if (tp != Int.MIN_VALUE) battTemp = tp / 10f
                if (mv > 0) battVoltMv = mv
                battCharging = st == BatteryManager.BATTERY_STATUS_CHARGING || plugged
                try {
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val raw = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
                    if (raw != Long.MIN_VALUE && mv > 0) {
                        battWatts = PowerMath.compute(raw, mv, st, plugged, prefs.powerConvention()).watts
                    }
                } catch (_: Throwable) {
                }
            }
        }
        FpsRepository.addListener(fpsL)
        FirewallVpnService.addListener(fwL)
        RecorderService.addListener(recL)
        ProFeaturesEngine.addListener(proL)
        WakanaNotificationService.Bridge.addListener(mediaL)
        val sticky = try {
            ContextCompat.registerReceiver(
                context,
                batRecv,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        } catch (_: Throwable) {
            null
        }
        if (sticky != null) batRecv.onReceive(context, sticky)
        onDispose {
            FpsRepository.removeListener(fpsL)
            FirewallVpnService.removeListener(fwL)
            RecorderService.removeListener(recL)
            ProFeaturesEngine.removeListener(proL)
            WakanaNotificationService.Bridge.removeListener(mediaL)
            try {
                context.unregisterReceiver(batRecv)
            } catch (_: Throwable) {
            }
        }
    }

    val toggleFirewall: () -> Unit = {
        if (FirewallVpnService.running) {
            FirewallVpnService.stop(context)
        } else if (!Perms.accessibilityEnabled(context)) {
            onToast("Aktifkan Aksesibilitas untuk Firewall")
            Perms.launch(context, Perms.accessibilitySettings())
        } else {
            val prep = android.net.VpnService.prepare(context)
            if (prep != null) {
                context.startActivity(
                    Intent(context, VpnPermissionActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } else {
                FirewallVpnService.start(context)
            }
        }
    }

    val dailyQuote = WaifuDailyQuotes.getQuote(
        offset = quoteOffset,
        battPct = battPct,
        battCharging = battCharging,
        battTemp = battTemp,
        battWatts = battWatts,
        ramPct = ramPct,
        fps = if (fpsState.ok()) fpsState.fps.roundToInt() else -1,
        maxHz = maxDisplayHz,
    )
    val cycleQuote: () -> Unit = {
        val next = quoteOffset + 1
        quoteOffset = next
        prefs.setWaifuQuoteOffset(next)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showPhoto) {
            PhotoGlassWidget(
                aspectMode = photoAspect,
                photoVersion = photoVersion,
                battPct = battPct,
                dailyQuote = dailyQuote,
                onCycleQuote = cycleQuote,
                onClick = onPickWidgetPhoto,
            )
        }

        if (showWaifu) {
            WaifuCompanionGlassWidget(
                photoVersion = photoVersion,
                battPct = battPct,
                ramPct = ramPct,
                dailyQuote = dailyQuote,
                cleaningRam = cleaningRam,
                onCleanRam = runCleanRam,
                onCycleQuote = cycleQuote,
                onPickPhoto = onPickWidgetPhoto,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showAtAGlance) {
            Android18GlanceGlassWidget(
                nowMs = nowMs,
                battPct = battPct,
                battTemp = battTemp,
                battCharging = battCharging,
                ramPct = ramPct,
                fpsState = fpsState,
                torchOn = torchOn,
                fwRunning = fwRunning,
                cleaningRam = cleaningRam,
                onCleanRam = runCleanRam,
                onTorch = {
                    ProFeaturesEngine.toggleTorch(context)
                    torchOn = ProFeaturesEngine.torchOn
                },
                onFirewall = toggleFirewall,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showClock || showTelemetry) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showClock) {
                    ClockGlassWidget(
                        nowMs = nowMs,
                        themeMode = themeMode,
                        modifier = Modifier
                            .weight(1f)
                            .height(96.dp)
                            .testTag("launcher_widget_clock"),
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } catch (_: Throwable) {
                                ProFeaturesEngine.launchStandBy(context)
                            }
                        },
                    )
                }
                if (showTelemetry) {
                    BatteryDetailsGlassWidget(
                        battPct = battPct,
                        battTemp = battTemp,
                        battVoltMv = battVoltMv,
                        battWatts = battWatts,
                        battCharging = battCharging,
                        fpsState = fpsState,
                        themeMode = themeMode,
                        modifier = Modifier
                            .weight(1f)
                            .height(96.dp)
                            .testTag("launcher_widget_telemetry"),
                        onClick = onOpenWakana,
                    )
                }
            }
        }

        if (showTelemetry && (specLayout == 1 || specLayout == 2)) {
            Specs4x4GlassWidget(
                themeMode = themeMode,
                maxDisplayHz = maxDisplayHz,
                battPct = battPct,
                battTemp = battTemp,
                battVoltMv = battVoltMv,
                battWatts = battWatts,
                battCharging = battCharging,
                ramPct = ramPct,
                ramSub = "$ramUsedGb/$ramTotalGb GB",
                cpuPct = cpuGpu.totalCpuPct,
                gpuPct = cpuGpu.gpu.loadPct,
                gpuSub = if (cpuGpu.gpu.freqMhz > 0) "${cpuGpu.gpu.freqMhz} MHz" else if (cpuGpu.shellAvailable) "Aktif" else "Shizuku",
                fpsState = fpsState,
                pingMs = netPingMs,
                downBps = netDownBps,
                upBps = netUpBps,
                bitsUnit = prefs.netUnit() == 1,
                cleaningRam = cleaningRam,
                onCleanRam = runCleanRam,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showTelemetry && (specLayout == 0 || specLayout == 2)) {
            RingsSystemGlassWidget(
                themeMode = themeMode,
                battPct = battPct,
                battCharging = battCharging,
                ramPct = ramPct,
                ramSub = "$ramUsedGb/$ramTotalGb GB",
                cpuPct = cpuGpu.totalCpuPct,
                gpuPct = cpuGpu.gpu.loadPct,
                gpuSub = if (cpuGpu.gpu.freqMhz > 0) "${cpuGpu.gpu.freqMhz} MHz" else if (cpuGpu.shellAvailable) "Aktif" else "Shizuku",
                cleaningRam = cleaningRam,
                onCleanRam = runCleanRam,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showNetwork) {
            NetworkAndRamGlassWidget(
                themeMode = themeMode,
                pingMs = netPingMs,
                pingNote = netNote,
                downBps = netDownBps,
                upBps = netUpBps,
                bitsUnit = prefs.netUnit() == 1,
                ramPct = ramPct,
                cleaningRam = cleaningRam,
                onCleanRam = runCleanRam,
            )
        }

        if (showCores) {
            CpuGpuCoresGlassWidget(
                themeMode = themeMode,
                snapshot = cpuGpu,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showControls) {
            QuickControlsGlassWidget(
                themeMode = themeMode,
                fwRunning = fwRunning,
                recRunning = recRunning,
                torchOn = torchOn,
                cleaningRam = cleaningRam,
                onFirewall = toggleFirewall,
                onRecord = { RecorderService.toggle(context) },
                onTorch = {
                    ProFeaturesEngine.toggleTorch(context)
                    torchOn = ProFeaturesEngine.torchOn
                },
                onCleanRam = runCleanRam,
                onStandBy = { ProFeaturesEngine.launchStandBy(context) },
            )
        }

        if (showMedia) {
            MediaGlassWidget(themeMode = themeMode, media = mediaSnap)
        }
    }
}

@Composable
private fun Specs4x4GlassWidget(
    themeMode: Int,
    maxDisplayHz: Int,
    battPct: Int,
    battTemp: Float,
    battVoltMv: Int,
    battWatts: Double,
    battCharging: Boolean,
    ramPct: Int,
    ramSub: String,
    cpuPct: Int,
    gpuPct: Int,
    gpuSub: String,
    fpsState: FpsState,
    pingMs: Int,
    downBps: Long,
    upBps: Long,
    bitsUnit: Boolean,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val abi = remember { Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64" }
    val accent = when (themeMode) {
        1 -> Color(0xFF7FD0FF)
        2 -> Color(0xFFFF9CE3)
        else -> Color(0xFFFF9F4A)
    }

    IosGlassWidgetCard(
        themeMode = themeMode,
        contentPadding = 7.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_specs_4x4"),
        onClick = onOpenWakana,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WakanaPalette.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "· A${Build.VERSION.RELEASE} · ${cpuCores}C · $abi",
                        fontSize = 9.sp,
                        color = WakanaPalette.Mist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = "$maxDisplayHz Hz",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidRingGauge(
                    title = "Baterai",
                    valueText = if (battPct >= 0) "$battPct%" else "–",
                    subText = if (battCharging) "Cas" else "Daya",
                    progress = if (battPct >= 0) battPct / 100f else 0f,
                    ringColor = if (battCharging) Color(0xFF5CE09A) else Color(0xFFFF9F4A),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 31.dp,
                    compact = true,
                )
                LiquidRingGauge(
                    title = "RAM",
                    valueText = "$ramPct%",
                    subText = ramSub,
                    progress = ramPct / 100f,
                    ringColor = Color(0xFF64B5FF),
                    onClick = onCleanRam,
                    modifier = Modifier.weight(1f),
                    ringSize = 31.dp,
                    compact = true,
                )
                LiquidRingGauge(
                    title = "CPU",
                    valueText = if (cpuPct >= 0) "$cpuPct%" else "–",
                    subText = if (cpuPct >= 0) "${cpuCores}C" else "Shizuku",
                    progress = if (cpuPct >= 0) cpuPct / 100f else 0f,
                    ringColor = Color(0xFFC59BFF),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 31.dp,
                    compact = true,
                )
                LiquidRingGauge(
                    title = "GPU",
                    valueText = if (gpuPct >= 0) "$gpuPct%" else "–",
                    subText = gpuSub,
                    progress = if (gpuPct >= 0) gpuPct / 100f else 0f,
                    ringColor = Color(0xFFFF6B8B),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 31.dp,
                    compact = true,
                )
            }

            val wattStr = if (abs(battWatts) > 0.2) String.format(Locale.US, "%+.1fW", battWatts) else "Siaga"
            val tempStr = if (!battTemp.isNaN()) String.format(Locale.US, "%.1f°C", battTemp) else "–°C"
            val voltStr = if (battVoltMv > 0) String.format(Locale.US, "%.2fV", battVoltMv / 1000f) else "–V"
            val fpsStr = if (fpsState.ok()) "${fpsState.fps.roundToInt()} FPS" else "FPS –"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x1EFFFFFF))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Daya $wattStr · $tempStr · $voltStr · $fpsStr",
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    color = WakanaPalette.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Ping ${NetMath.formatPing(pingMs)} · ↓ ${NetMath.formatRate(downBps, bitsUnit)} · ↑ ${NetMath.formatRate(upBps, bitsUnit)}",
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    color = WakanaPalette.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = onCleanRam,
                    shape = CircleShape,
                    color = Color(0x2E5CE09A),
                    border = BorderStroke(1.dp, Color(0x705CE09A)),
                    modifier = Modifier.weight(1f).heightIn(min = 32.dp).testTag("launcher_specs44_ram_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = if (cleaningRam) "Membersihkan…" else "Bersih RAM",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF5CE09A),
                        )
                    }
                }
                Surface(
                    onClick = onOpenWakana,
                    shape = CircleShape,
                    color = Color(0x28FFFFFF),
                    border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                    modifier = Modifier.weight(1f).heightIn(min = 32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "Detail Wakana",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = WakanaPalette.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoGlassWidget(
    aspectMode: Int,
    photoVersion: Int,
    battPct: Int,
    dailyQuote: WaifuDailyQuotes.WaifuQuote,
    onCycleQuote: () -> Unit,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var customBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoVersion) {
        customBmp = withContext(Dispatchers.IO) {
            CustomImageStore.loadWidgetPhotoBitmap(context, maxDim = 960)
        }
    }

    val boxHeight = when (aspectMode) {
        1 -> 136.dp // 6x4 lebar ramping
        2 -> 196.dp // 4x6 tinggi padat
        else -> 164.dp // 4x4 penuh layar tanpa kegedean
    }
    val sizeLabel = IosLauncherManager.PHOTO_ASPECT_LABELS.getOrElse(aspectMode) { "4×4" }
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(boxHeight)
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x88FFFFFF), Color(0x22FFFFFF)),
                ),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .testTag("launcher_widget_photo"),
    ) {
        if (customBmp != null) {
            Image(
                bitmap = customBmp!!.asImageBitmap(),
                contentDescription = "Widget Foto $sizeLabel",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(R.drawable.app_bg_custom),
                contentDescription = "Widget Foto Waifu Wakana $sizeLabel",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color(0xA60B0F17))
                .border(1.dp, Color(0x55FFFFFF), CircleShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = WakanaPalette.White,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Foto $sizeLabel${if (battPct >= 0) " · $battPct%" else ""}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = WakanaPalette.White,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x00090B12), Color(0xCC090B12)),
                    ),
                )
                .clickable(onClick = onCycleQuote)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = "${dailyQuote.badge} · Ketuk kata",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFB8EB),
                maxLines = 1,
            )
            Text(
                text = dailyQuote.text,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = WakanaPalette.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WaifuCompanionGlassWidget(
    photoVersion: Int,
    battPct: Int,
    ramPct: Int,
    dailyQuote: WaifuDailyQuotes.WaifuQuote,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
    onCycleQuote: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    val context = LocalContext.current
    var avatarBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoVersion) {
        avatarBmp = withContext(Dispatchers.IO) {
            CustomImageStore.loadWidgetPhotoBitmap(context, maxDim = 320)
        }
    }

    IosGlassWidgetCard(
        themeMode = 2,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_waifu"),
        onClick = onCycleQuote,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(Color(0xFFFF9CE3), Color(0xFF7FD0FF))),
                        shape = RoundedCornerShape(18.dp),
                    )
                    .clickable(onClick = onPickPhoto),
            ) {
                if (avatarBmp != null) {
                    Image(
                        bitmap = avatarBmp!!.asImageBitmap(),
                        contentDescription = "Avatar Waifu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.app_bg_custom),
                        contentDescription = "Avatar Waifu Wakana",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onCycleQuote),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFFF9CE3),
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Wakana · ${dailyQuote.badge}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFB8EB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dailyQuote.text,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = WakanaPalette.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "BAT ${if (battPct >= 0) "$battPct%" else "–"} · RAM $ramPct% · Ketuk foto ganti / ketuk kata ganti",
                    fontSize = 9.5.sp,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = onCleanRam,
                shape = CircleShape,
                color = Color(0x36FF9CE3),
                border = BorderStroke(1.dp, Color(0x70FF9CE3)),
                modifier = Modifier.heightIn(min = 44.dp).testTag("launcher_waifu_ram_btn"),
            ) {
                Column(
                    modifier = Modifier
                        .clickable(onClick = onCleanRam)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "Bersihkan RAM",
                        tint = Color(0xFFFFB8EB),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (cleaningRam) "…" else "RAM",
                        fontSize = 9.5.sp,
                        color = WakanaPalette.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun Android18GlanceGlassWidget(
    nowMs: Long,
    battPct: Int,
    battTemp: Float,
    battCharging: Boolean,
    ramPct: Int,
    fpsState: FpsState,
    torchOn: Boolean,
    fwRunning: Boolean,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
    onTorch: () -> Unit,
    onFirewall: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    val locale = remember { Locale.forLanguageTag("id-ID") }
    val dateFmt = remember(locale) { SimpleDateFormat("EEEE, d MMMM", locale) }
    val dateStr = dateFmt.format(Date(nowMs)).replaceFirstChar { it.uppercase() }
    val tempStr = if (!battTemp.isNaN()) String.format(Locale.US, "%.1f°C", battTemp) else "–"
    val fpsStr = if (fpsState.ok()) "${fpsState.fps.roundToInt()} FPS" else "Hemat"

    IosGlassWidgetCard(
        themeMode = 1,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_android18"),
        onClick = onOpenWakana,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "At a Glance · Android 17/18",
                        fontSize = 10.sp,
                        color = Color(0xFF7FD0FF),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.titleSmall,
                        color = WakanaPalette.White,
                        maxLines = 1,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0x337FD0FF),
                    border = BorderStroke(1.dp, Color(0x667FD0FF)),
                ) {
                    Text(
                        text = "$fpsStr · $tempStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFBBE7FF),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpressivePillChip(
                    label = if (cleaningRam) "Bersih…" else "RAM $ramPct%",
                    active = cleaningRam,
                    accent = Color(0xFF5CE09A),
                    onClick = onCleanRam,
                    modifier = Modifier.weight(1f),
                )
                ExpressivePillChip(
                    label = if (fwRunning) "Firewall ON" else "Firewall",
                    active = fwRunning,
                    accent = Color(0xFF7FD0FF),
                    onClick = onFirewall,
                    modifier = Modifier.weight(1f),
                )
                ExpressivePillChip(
                    label = if (torchOn) "Senter ON" else "Senter",
                    active = torchOn,
                    accent = Color(0xFFFFCC00),
                    onClick = onTorch,
                    modifier = Modifier.weight(1f),
                )
                ExpressivePillChip(
                    label = if (battCharging) "Cas $battPct%" else "Bat ${if (battPct >= 0) "$battPct%" else "–"}",
                    active = battCharging,
                    accent = Color(0xFFFF9F4A),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ExpressivePillChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.28f) else Color(0x22FFFFFF),
        border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.8f) else Color(0x33FFFFFF)),
        modifier = modifier.heightIn(min = 40.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) accent else WakanaPalette.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ClockGlassWidget(
    nowMs: Long,
    themeMode: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val locale = remember { Locale.forLanguageTag("id-ID") }
    val timeFmt = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val dayFmt = remember(locale) { SimpleDateFormat("EEEE", locale) }
    val dateFmt = remember(locale) { SimpleDateFormat("d MMMM", locale) }
    val dateObj = Date(nowMs)
    val dayColor = when (themeMode) {
        1 -> Color(0xFF7FD0FF)
        2 -> Color(0xFFFF9CE3)
        else -> Color(0xFFFF9F4A)
    }

    IosGlassWidgetCard(modifier = modifier, themeMode = themeMode, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dayFmt.format(dateObj).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = dayColor,
            )
            Text(
                text = timeFmt.format(dateObj),
                fontSize = 29.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1).sp,
                color = WakanaPalette.White,
            )
            Text(
                text = dateFmt.format(dateObj),
                fontSize = 11.sp,
                color = WakanaPalette.Silver,
            )
        }
    }
}

@Composable
private fun BatteryDetailsGlassWidget(
    battPct: Int,
    battTemp: Float,
    battVoltMv: Int,
    battWatts: Double,
    battCharging: Boolean,
    fpsState: FpsState,
    themeMode: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    IosGlassWidgetCard(modifier = modifier, themeMode = themeMode, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = if (battCharging) Color(0xFF5CE09A) else WakanaPalette.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (battPct >= 0) "$battPct%" else "–",
                        style = MaterialTheme.typography.titleMedium,
                        color = WakanaPalette.White,
                    )
                }
                Text(
                    text = if (fpsState.ok()) "${fpsState.fps.roundToInt()} FPS" else "FPS –",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF64B5FF),
                )
            }
            val wattStr = if (abs(battWatts) > 0.2) {
                String.format(Locale.US, "%+.1f W", battWatts)
            } else {
                "Siaga"
            }
            val tempStr = if (!battTemp.isNaN()) String.format(Locale.US, "%.1f°C", battTemp) else "–"
            Text(
                text = "$wattStr · $tempStr",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.White,
                maxLines = 1,
            )
            val voltStr = if (battVoltMv > 0) String.format(Locale.US, "%.2f V", battVoltMv / 1000f) else "– V"
            val stateStr = if (battCharging) "Mengisi daya" else "Pakai baterai"
            Text(
                text = "$stateStr · $voltStr",
                style = MaterialTheme.typography.labelMedium,
                color = WakanaPalette.Mist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RingsSystemGlassWidget(
    themeMode: Int,
    battPct: Int,
    battCharging: Boolean,
    ramPct: Int,
    ramSub: String,
    cpuPct: Int,
    gpuPct: Int,
    gpuSub: String,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier.fillMaxWidth().testTag("launcher_widget_rings"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (themeMode) {
                        1 -> "Ring Sistem Material 18"
                        2 -> "Ring Sistem Sakura Glass"
                        else -> "Ring Sistem Liquid Glass"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = WakanaPalette.White,
                )
                Surface(
                    onClick = onCleanRam,
                    shape = CircleShape,
                    color = if (cleaningRam) Color(0x3364B5FF) else Color(0x28FFFFFF),
                    border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                    modifier = Modifier.testTag("launcher_ring_clean_ram_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = "Bersihkan RAM",
                            tint = Color(0xFF5CE09A),
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (cleaningRam) "Membersihkan…" else "Bersih RAM",
                            fontSize = 11.sp,
                            color = WakanaPalette.White,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidRingGauge(
                    title = "Baterai",
                    valueText = if (battPct >= 0) "$battPct%" else "–",
                    subText = if (battCharging) "Charging" else "Daya",
                    progress = if (battPct >= 0) battPct / 100f else 0f,
                    ringColor = if (battCharging) Color(0xFF5CE09A) else Color(0xFFFF9F4A),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 44.dp,
                )
                LiquidRingGauge(
                    title = "RAM",
                    valueText = "$ramPct%",
                    subText = ramSub,
                    progress = ramPct / 100f,
                    ringColor = Color(0xFF64B5FF),
                    onClick = onCleanRam,
                    modifier = Modifier.weight(1f),
                    ringSize = 44.dp,
                )
                LiquidRingGauge(
                    title = "CPU",
                    valueText = if (cpuPct >= 0) "$cpuPct%" else "–",
                    subText = if (cpuPct >= 0) "Semua core" else "Shizuku",
                    progress = if (cpuPct >= 0) cpuPct / 100f else 0f,
                    ringColor = Color(0xFFC59BFF),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 44.dp,
                )
                LiquidRingGauge(
                    title = "GPU",
                    valueText = if (gpuPct >= 0) "$gpuPct%" else "–",
                    subText = gpuSub,
                    progress = if (gpuPct >= 0) gpuPct / 100f else 0f,
                    ringColor = Color(0xFFFF6B8B),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                    ringSize = 44.dp,
                )
            }
        }
    }
}

@Composable
private fun LiquidRingGauge(
    title: String,
    valueText: String,
    subText: String,
    progress: Float,
    ringColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 56.dp,
    compact: Boolean = false,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ring_$title",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = if (compact) 1.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = (if (compact) 3.4.dp else 5.dp).toPx()
                val inset = strokeW / 2f + 1.5.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val tl = Offset(inset, inset)
                drawArc(
                    color = Color(0x28FFFFFF),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
                if (animatedProgress > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = valueText,
                fontSize = if (compact) 9.5.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
            )
        }
        Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))
        Text(
            text = title,
            fontSize = if (compact) 9.5.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            color = WakanaPalette.White,
            maxLines = 1,
        )
        Text(
            text = subText,
            fontSize = if (compact) 8.5.sp else 10.sp,
            color = WakanaPalette.Mist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NetworkAndRamGlassWidget(
    themeMode: Int,
    pingMs: Int,
    pingNote: String,
    downBps: Long,
    upBps: Long,
    bitsUnit: Boolean,
    ramPct: Int,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier.fillMaxWidth().testTag("launcher_widget_network"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pingMs < 0 && pingNote.isNotEmpty()) "PING (${pingNote.uppercase(Locale.ROOT)})" else "PING",
                    fontSize = 10.sp,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = NetMath.formatPing(pingMs),
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        pingMs < 0 -> WakanaPalette.Mist
                        pingMs >= 180 -> Color(0xFFFF9F4A)
                        else -> Color(0xFF5CE09A)
                    },
                    maxLines = 1,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "UNDUH ↓",
                    fontSize = 10.sp,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = NetMath.formatRate(downBps, bitsUnit),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF64B5FF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "UNGGAH ↑",
                    fontSize = 10.sp,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = NetMath.formatRate(upBps, bitsUnit),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFC59BFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = onCleanRam,
                shape = RoundedCornerShape(14.dp),
                color = Color(0x28FFFFFF),
                border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("launcher_net_clean_ram_button"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = "Bersihkan RAM",
                        tint = WakanaPalette.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (cleaningRam) "…" else "RAM $ramPct%",
                        fontSize = 10.sp,
                        color = WakanaPalette.White,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CpuGpuCoresGlassWidget(
    themeMode: Int,
    snapshot: CpuGpuSnapshot,
    onOpenWakana: () -> Unit,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_cores"),
        onClick = if (!snapshot.shellAvailable) onOpenWakana else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CPU & GPU Tiap Core",
                    style = MaterialTheme.typography.labelLarge,
                    color = WakanaPalette.White,
                )
                Text(
                    text = if (snapshot.shellAvailable) {
                        "GPU: ${snapshot.gpu.label}"
                    } else {
                        "Shizuku / ADB / Root Mati"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (snapshot.shellAvailable) Color(0xFFFF6B8B) else Color(0xFFFF9F4A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!snapshot.shellAvailable && snapshot.cores.all { it.freqMhz <= 0 }) {
                Text(
                    text = "Aktifkan Shizuku, ADB Root, atau Root di Wakana untuk memantau beban (%) & clock (MHz) tiap core CPU serta GPU secara live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Silver,
                )
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 4,
                ) {
                    snapshot.cores.forEach { core ->
                        CoreRingChip(
                            label = "C${core.index}",
                            loadPct = core.loadPct,
                            freqMhz = core.freqMhz,
                            accent = if (core.loadPct >= 75) Color(0xFFFF9F4A) else Color(0xFF64B5FF),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CoreRingChip(
                        label = "GPU",
                        loadPct = snapshot.gpu.loadPct,
                        freqMhz = snapshot.gpu.freqMhz,
                        accent = Color(0xFFFF6B8B),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoreRingChip(
    label: String,
    loadPct: Int,
    freqMhz: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val animatedCore by animateFloatAsState(
        targetValue = if (loadPct >= 0) (loadPct / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "core_$label",
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x22FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 2.4.dp.toPx()
                val inset = strokeW / 2f + 1.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val tl = Offset(inset, inset)
                drawArc(
                    color = Color(0x28FFFFFF),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
                if (animatedCore > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedCore,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = if (loadPct >= 0) "$loadPct" else "–",
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                color = WakanaPalette.White,
                maxLines = 1,
            )
            Text(
                text = if (freqMhz > 0) "${freqMhz}M" else if (loadPct >= 0) "$loadPct%" else "–",
                fontSize = 8.5.sp,
                color = WakanaPalette.Mist,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun QuickControlsGlassWidget(
    themeMode: Int,
    fwRunning: Boolean,
    recRunning: Boolean,
    torchOn: Boolean,
    cleaningRam: Boolean,
    onFirewall: () -> Unit,
    onRecord: () -> Unit,
    onTorch: () -> Unit,
    onCleanRam: () -> Unit,
    onStandBy: () -> Unit,
) {
    IosGlassWidgetCard(themeMode = themeMode, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            WidgetControlTile(
                icon = Icons.Rounded.Security,
                label = "Firewall",
                active = fwRunning,
                activeColor = Color(0xFF5CE09A),
                onClick = onFirewall,
                testTag = "launcher_w_fw",
                modifier = Modifier.weight(1f),
            )
            WidgetControlTile(
                icon = Icons.Rounded.FiberManualRecord,
                label = if (recRunning) "Stop" else "Rekam",
                active = recRunning,
                activeColor = Color(0xFFFF5A4F),
                onClick = onRecord,
                testTag = "launcher_w_rec",
                modifier = Modifier.weight(1f),
            )
            WidgetControlTile(
                icon = Icons.Rounded.FlashlightOn,
                label = "Senter",
                active = torchOn,
                activeColor = Color(0xFFFFCC00),
                onClick = onTorch,
                testTag = "launcher_w_torch",
                modifier = Modifier.weight(1f),
            )
            WidgetControlTile(
                icon = Icons.Rounded.CleaningServices,
                label = if (cleaningRam) "…" else "RAM",
                active = cleaningRam,
                activeColor = Color(0xFF64B5FF),
                onClick = onCleanRam,
                testTag = "launcher_w_ram",
                modifier = Modifier.weight(1f),
            )
            WidgetControlTile(
                icon = Icons.Rounded.Bedtime,
                label = "StandBy",
                active = false,
                activeColor = WakanaPalette.White,
                onClick = onStandBy,
                testTag = "launcher_w_standby",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WidgetControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) activeColor.copy(alpha = 0.24f) else Color(0x1EFFFFFF),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) activeColor.copy(alpha = 0.7f) else Color(0x28FFFFFF),
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else WakanaPalette.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = if (active) activeColor else WakanaPalette.Silver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediaGlassWidget(
    themeMode: Int,
    media: WakanaNotificationService.MediaSnapshot,
) {
    val context = LocalContext.current
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_media"),
        onClick = { WakanaNotificationService.Bridge.openMediaApp(context) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val artBmp = media.art?.asImageBitmap()
            if (artBmp != null) {
                Image(
                    bitmap = artBmp,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x26FFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = WakanaPalette.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title.ifEmpty { "Tidak ada musik aktif" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = WakanaPalette.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = media.artist.ifEmpty {
                        if (media.hasSession) "Ketuk untuk buka pemutar" else "Putar lagu untuk kontrol cepat"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Sebelumnya",
                tint = WakanaPalette.Silver,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { WakanaNotificationService.Bridge.prev() }
                    .padding(12.dp),
            )
            Icon(
                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Putar atau jeda",
                tint = WakanaPalette.White,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { WakanaNotificationService.Bridge.playPause() }
                    .padding(11.dp),
            )
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Berikutnya",
                tint = WakanaPalette.Silver,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { WakanaNotificationService.Bridge.next() }
                    .padding(12.dp),
            )
        }
    }
}
