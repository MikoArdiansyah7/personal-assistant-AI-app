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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosGlassWidgetCard(
    modifier: Modifier = Modifier,
    themeMode: Int = 0,
    contentPadding: Dp = 10.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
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
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = onClick ?: {},
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier
                },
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

fun widgetDisplayTitle(id: String): String = when (id) {
    "photo" -> "Foto Liquid Glass"
    "weather" -> "Cuaca Indonesia & Atami"
    "music_online" -> "Musik Internet (Open-Source)"
    "waifu" -> "Waifu Companion"
    "specs44" -> "Info Spesifikasi 4×4"
    "rings" -> "Ring Sistem HP"
    "glance" -> "Android 17/18 At-a-Glance"
    "clock_row" -> "Jam & Detail Baterai"
    "network" -> "Jaringan & RAM"
    "cores" -> "CPU & GPU Tiap Core"
    "controls" -> "Kontrol Cepat Pro"
    "media" -> "Pemutar Media Sistem"
    else -> "Widget"
}

class LauncherWidgetRuntimeState(
    val maxDisplayHz: Int,
    val nowMs: Long,
    val battPct: Int,
    val battTemp: Float,
    val battVoltMv: Int,
    val battWatts: Double,
    val battCharging: Boolean,
    val ramPct: Int,
    val ramUsedGb: String,
    val ramTotalGb: String,
    val cleaningRam: Boolean,
    val fpsState: FpsState,
    val cpuGpu: CpuGpuSnapshot,
    val netPingMs: Int,
    val netNote: String,
    val netDownBps: Long,
    val netUpBps: Long,
    val bitsUnit: Boolean,
    val fwRunning: Boolean,
    val recRunning: Boolean,
    val torchOn: Boolean,
    val mediaSnap: WakanaNotificationService.MediaSnapshot,
    val dailyQuote: WaifuDailyQuotes.WaifuQuote,
    val weatherCityIdx: Int,
    val weatherSnap: WeatherRepository.DualWeatherSnapshot?,
    val weatherLoading: Boolean,
    val onCleanRam: () -> Unit,
    val onCycleQuote: () -> Unit,
    val onToggleFirewall: () -> Unit,
    val onToggleTorch: () -> Unit,
    val onToggleRecord: () -> Unit,
    val onStandBy: () -> Unit,
    val onCycleIndonesiaCity: () -> Unit,
    val onOpenWeatherCityPicker: () -> Unit,
    val onRefreshWeather: () -> Unit,
    val onOpenWakana: () -> Unit,
    val onPickWidgetPhoto: () -> Unit,
)

@Composable
fun rememberLauncherWidgetRuntimeState(
    refreshIntervalMs: Int,
    needClock: Boolean,
    needTelemetry: Boolean,
    needAtAGlance: Boolean,
    needWaifu: Boolean,
    needNetwork: Boolean,
    needCores: Boolean,
    needWeather: Boolean,
    onOpenWakana: () -> Unit,
    onPickWidgetPhoto: () -> Unit,
    onToast: (String) -> Unit,
): LauncherWidgetRuntimeState {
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
    var weatherCityIdx by remember { mutableIntStateOf(prefs.launcherWeatherCityIdx()) }
    var weatherSnap by remember {
        mutableStateOf<WeatherRepository.DualWeatherSnapshot?>(
            WeatherRepository.loadCachedSnapshot(context, weatherCityIdx),
        )
    }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherRefreshTick by remember { mutableIntStateOf(0) }
    var cityPickerOpen by remember { mutableStateOf(false) }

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
        needClock,
        needTelemetry,
        needAtAGlance,
        needWaifu,
        needCores,
    ) {
        val stepMs = refreshIntervalMs.toLong().coerceIn(2000L, 5000L)
        while (isResumed) {
            nowMs = System.currentTimeMillis()
            if (needTelemetry || needAtAGlance || needWaifu || needCores) {
                refreshRamNow()
            }
            if (needTelemetry || needCores) {
                val snap = withContext(Dispatchers.IO) { telemetryReader.sample(context) }
                cpuGpu = snap
            }
            delay(stepMs)
        }
    }

    LaunchedEffect(isResumed, needWeather, weatherCityIdx, weatherRefreshTick) {
        if (!isResumed || !needWeather) return@LaunchedEffect
        weatherLoading = true
        val snap = withContext(Dispatchers.IO) {
            WeatherRepository.loadDualWeather(
                ctx = context,
                cityIdx = weatherCityIdx,
                forceRefresh = weatherRefreshTick > 0,
            )
        }
        if (snap != null) {
            weatherSnap = snap
        }
        weatherLoading = false
    }

    DisposableEffect(isResumed, needNetwork) {
        val netMonitor = if (isResumed && needNetwork) {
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

    if (cityPickerOpen) {
        AlertDialog(
            onDismissRequest = { cityPickerOpen = false },
            containerColor = Color(0xF210141C),
            title = {
                Text(
                    text = "Pilih Wilayah Indonesia",
                    color = WakanaPalette.White,
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(WeatherRepository.INDONESIA_CITIES) { idx, city ->
                        val selected = idx == weatherCityIdx
                        Surface(
                            onClick = {
                                weatherCityIdx = idx
                                prefs.setLauncherWeatherCityIdx(idx)
                                weatherRefreshTick++
                                cityPickerOpen = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) Color(0x3864D2FF) else Color(0x1EFFFFFF),
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color(0xAA64D2FF) else Color(0x33FFFFFF),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("weather_city_option_$idx"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = if (selected) Color(0xFF64D2FF) else WakanaPalette.Silver,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WakanaPalette.White,
                                        )
                                        Text(
                                            text = city.region,
                                            fontSize = 11.sp,
                                            color = WakanaPalette.Silver,
                                        )
                                    }
                                }
                                if (selected) {
                                    Text(
                                        text = "Aktif",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF64D2FF),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { cityPickerOpen = false }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    return LauncherWidgetRuntimeState(
        maxDisplayHz = maxDisplayHz,
        nowMs = nowMs,
        battPct = battPct,
        battTemp = battTemp,
        battVoltMv = battVoltMv,
        battWatts = battWatts,
        battCharging = battCharging,
        ramPct = ramPct,
        ramUsedGb = ramUsedGb,
        ramTotalGb = ramTotalGb,
        cleaningRam = cleaningRam,
        fpsState = fpsState,
        cpuGpu = cpuGpu,
        netPingMs = netPingMs,
        netNote = netNote,
        netDownBps = netDownBps,
        netUpBps = netUpBps,
        bitsUnit = prefs.netUnit() == 1,
        fwRunning = fwRunning,
        recRunning = recRunning,
        torchOn = torchOn,
        mediaSnap = mediaSnap,
        dailyQuote = dailyQuote,
        weatherCityIdx = weatherCityIdx,
        weatherSnap = weatherSnap,
        weatherLoading = weatherLoading,
        onCleanRam = runCleanRam,
        onCycleQuote = cycleQuote,
        onToggleFirewall = toggleFirewall,
        onToggleTorch = {
            ProFeaturesEngine.toggleTorch(context)
            torchOn = ProFeaturesEngine.torchOn
        },
        onToggleRecord = { RecorderService.toggle(context) },
        onStandBy = { ProFeaturesEngine.launchStandBy(context) },
        onCycleIndonesiaCity = {
            val next = (weatherCityIdx + 1) % WeatherRepository.INDONESIA_CITIES.size
            weatherCityIdx = next
            prefs.setLauncherWeatherCityIdx(next)
            weatherRefreshTick++
        },
        onOpenWeatherCityPicker = { cityPickerOpen = true },
        onRefreshWeather = { weatherRefreshTick++ },
        onOpenWakana = onOpenWakana,
        onPickWidgetPhoto = onPickWidgetPhoto,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SingleLauncherWidgetItem(
    widgetId: String,
    themeMode: Int,
    showClockInRow: Boolean,
    showTelemetryInRow: Boolean,
    specLayout: Int,
    photoAspect: Int,
    photoVersion: Int,
    runtime: LauncherWidgetRuntimeState,
    editingWidgets: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    currentPage: Int,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveLeftPage: () -> Unit,
    onMoveRightPage: () -> Unit,
    onHideWidget: () -> Unit,
    onLongPressWidget: (String) -> Unit,
) {
    val density = LocalDensity.current
    val verticalSwapPx = with(density) { 96.dp.toPx() }
    val horizontalPagePx = with(density) { 125.dp.toPx() }
    var dragX by remember(widgetId, currentPage) { mutableFloatStateOf(0f) }
    var dragY by remember(widgetId, currentPage) { mutableFloatStateOf(0f) }
    var dragging by remember(widgetId, currentPage) { mutableStateOf(false) }

    val longClickHandler: () -> Unit = { onLongPressWidget(widgetId) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 5f else 0f)
            .graphicsLayer {
                translationX = dragX
                translationY = dragY
                val sc = if (dragging) 0.985f else 1f
                scaleX = sc
                scaleY = sc
            }
            .then(
                if (editingWidgets) {
                    Modifier.pointerInput(widgetId, currentPage, canMoveUp, canMoveDown) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                dragX = 0f
                                dragY = 0f
                            },
                            onDragCancel = {
                                dragging = false
                                dragX = 0f
                                dragY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragX += dragAmount.x
                                dragY += dragAmount.y
                                if (dragY < -verticalSwapPx && canMoveUp) {
                                    dragY = 0f
                                    onMoveUp()
                                } else if (dragY > verticalSwapPx && canMoveDown) {
                                    dragY = 0f
                                    onMoveDown()
                                } else if (dragX < -horizontalPagePx && currentPage > 0) {
                                    dragX = 0f
                                    dragY = 0f
                                    dragging = false
                                    onMoveLeftPage()
                                } else if (dragX > horizontalPagePx) {
                                    dragX = 0f
                                    dragY = 0f
                                    dragging = false
                                    onMoveRightPage()
                                }
                            },
                        )
                    }
                } else {
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = longClickHandler,
                    )
                },
            )
            .then(
                if (editingWidgets) {
                    Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.4.dp, Color(0xAA7FD0FF), RoundedCornerShape(22.dp))
                        .padding(2.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        when (widgetId) {
            "photo" -> PhotoGlassWidget(
                aspectMode = photoAspect,
                photoVersion = photoVersion,
                battPct = runtime.battPct,
                dailyQuote = runtime.dailyQuote,
                onCycleQuote = runtime.onCycleQuote,
                onClick = runtime.onPickWidgetPhoto,
                onLongClick = longClickHandler,
            )

            "weather" -> WeatherDualGlassWidget(
                themeMode = themeMode,
                snapshot = runtime.weatherSnap,
                cityNameFallback = WeatherRepository.INDONESIA_CITIES[runtime.weatherCityIdx].name,
                loading = runtime.weatherLoading,
                onOpenCityPicker = runtime.onOpenWeatherCityPicker,
                onRefresh = runtime.onRefreshWeather,
                onLongClick = longClickHandler,
            )

            "music_online" -> OnlineMusicGlassWidget(
                themeMode = themeMode,
                onLongClick = longClickHandler,
            )

            "waifu" -> WaifuCompanionGlassWidget(
                photoVersion = photoVersion,
                battPct = runtime.battPct,
                ramPct = runtime.ramPct,
                dailyQuote = runtime.dailyQuote,
                cleaningRam = runtime.cleaningRam,
                onCleanRam = runtime.onCleanRam,
                onCycleQuote = runtime.onCycleQuote,
                onPickPhoto = runtime.onPickWidgetPhoto,
                onLongClick = longClickHandler,
            )

            "specs44" -> Specs4x4GlassWidget(
                themeMode = themeMode,
                maxDisplayHz = runtime.maxDisplayHz,
                battPct = runtime.battPct,
                battTemp = runtime.battTemp,
                battVoltMv = runtime.battVoltMv,
                battWatts = runtime.battWatts,
                battCharging = runtime.battCharging,
                ramPct = runtime.ramPct,
                ramSub = "${runtime.ramUsedGb}/${runtime.ramTotalGb} GB",
                cpuPct = runtime.cpuGpu.totalCpuPct,
                gpuPct = runtime.cpuGpu.gpu.loadPct,
                gpuSub = if (runtime.cpuGpu.gpu.freqMhz > 0) "${runtime.cpuGpu.gpu.freqMhz} MHz" else if (runtime.cpuGpu.shellAvailable) "Aktif" else "Shizuku",
                fpsState = runtime.fpsState,
                pingMs = runtime.netPingMs,
                downBps = runtime.netDownBps,
                upBps = runtime.netUpBps,
                bitsUnit = runtime.bitsUnit,
                cleaningRam = runtime.cleaningRam,
                onCleanRam = runtime.onCleanRam,
                onOpenWakana = runtime.onOpenWakana,
                onLongClick = longClickHandler,
            )

            "rings" -> RingsSystemGlassWidget(
                themeMode = themeMode,
                battPct = runtime.battPct,
                battCharging = runtime.battCharging,
                ramPct = runtime.ramPct,
                ramSub = "${runtime.ramUsedGb}/${runtime.ramTotalGb} GB",
                cpuPct = runtime.cpuGpu.totalCpuPct,
                gpuPct = runtime.cpuGpu.gpu.loadPct,
                gpuSub = if (runtime.cpuGpu.gpu.freqMhz > 0) "${runtime.cpuGpu.gpu.freqMhz} MHz" else if (runtime.cpuGpu.shellAvailable) "Aktif" else "Shizuku",
                cleaningRam = runtime.cleaningRam,
                onCleanRam = runtime.onCleanRam,
                onOpenWakana = runtime.onOpenWakana,
                onLongClick = longClickHandler,
            )

            "glance" -> Android18GlanceGlassWidget(
                nowMs = runtime.nowMs,
                battPct = runtime.battPct,
                battTemp = runtime.battTemp,
                battCharging = runtime.battCharging,
                ramPct = runtime.ramPct,
                fpsState = runtime.fpsState,
                torchOn = runtime.torchOn,
                fwRunning = runtime.fwRunning,
                cleaningRam = runtime.cleaningRam,
                onCleanRam = runtime.onCleanRam,
                onTorch = runtime.onToggleTorch,
                onFirewall = runtime.onToggleFirewall,
                onOpenWakana = runtime.onOpenWakana,
                onLongClick = longClickHandler,
            )

            "clock_row" -> {
                val showBatteryInRow = showTelemetryInRow && (showClockInRow || specLayout == 0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showClockInRow) {
                        ClockGlassWidget(
                            nowMs = runtime.nowMs,
                            themeMode = themeMode,
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp)
                                .testTag("launcher_widget_clock"),
                            onClick = runtime.onOpenWakana,
                            onLongClick = longClickHandler,
                        )
                    }
                    if (showBatteryInRow) {
                        BatteryDetailsGlassWidget(
                            battPct = runtime.battPct,
                            battTemp = runtime.battTemp,
                            battVoltMv = runtime.battVoltMv,
                            battWatts = runtime.battWatts,
                            battCharging = runtime.battCharging,
                            fpsState = runtime.fpsState,
                            themeMode = themeMode,
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp)
                                .testTag("launcher_widget_telemetry"),
                            onClick = runtime.onOpenWakana,
                            onLongClick = longClickHandler,
                        )
                    }
                }
            }

            "network" -> NetworkAndRamGlassWidget(
                themeMode = themeMode,
                pingMs = runtime.netPingMs,
                pingNote = runtime.netNote,
                downBps = runtime.netDownBps,
                upBps = runtime.netUpBps,
                bitsUnit = runtime.bitsUnit,
                ramPct = runtime.ramPct,
                cleaningRam = runtime.cleaningRam,
                onCleanRam = runtime.onCleanRam,
                onLongClick = longClickHandler,
            )

            "cores" -> CpuGpuCoresGlassWidget(
                themeMode = themeMode,
                snapshot = runtime.cpuGpu,
                onOpenWakana = runtime.onOpenWakana,
                onLongClick = longClickHandler,
            )

            "controls" -> QuickControlsGlassWidget(
                themeMode = themeMode,
                fwRunning = runtime.fwRunning,
                recRunning = runtime.recRunning,
                torchOn = runtime.torchOn,
                cleaningRam = runtime.cleaningRam,
                onFirewall = runtime.onToggleFirewall,
                onRecord = runtime.onToggleRecord,
                onTorch = runtime.onToggleTorch,
                onCleanRam = runtime.onCleanRam,
                onStandBy = runtime.onStandBy,
                onLongClick = longClickHandler,
            )

            "media" -> MediaGlassWidget(
                themeMode = themeMode,
                media = runtime.mediaSnap,
                onLongClick = longClickHandler,
            )
        }

        if (editingWidgets) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xD90E141F))
                    .border(1.dp, Color(0x887FD0FF), CircleShape)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canMoveUp) {
                    WidgetMoveChip(
                        icon = Icons.Rounded.ArrowUpward,
                        desc = "Geser widget ke atas",
                        onClick = onMoveUp,
                        testTag = "widget_up_$widgetId",
                    )
                }
                if (canMoveDown) {
                    WidgetMoveChip(
                        icon = Icons.Rounded.ArrowDownward,
                        desc = "Geser widget ke bawah",
                        onClick = onMoveDown,
                        testTag = "widget_down_$widgetId",
                    )
                }
                if (currentPage > 0) {
                    WidgetMoveChip(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        desc = "Pindah ke halaman kiri",
                        onClick = onMoveLeftPage,
                        testTag = "widget_left_$widgetId",
                    )
                }
                WidgetMoveChip(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    desc = "Pindah ke halaman kanan",
                    onClick = onMoveRightPage,
                    testTag = "widget_right_$widgetId",
                )
                WidgetMoveChip(
                    icon = Icons.Rounded.Close,
                    desc = "Sembunyikan widget",
                    tint = Color(0xFFFF7A7A),
                    onClick = onHideWidget,
                    testTag = "widget_hide_$widgetId",
                )
            }
        }
    }
}

@Composable
private fun WidgetMoveChip(
    icon: ImageVector,
    desc: String,
    tint: Color = WakanaPalette.White,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(0x26FFFFFF))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun OnlineMusicGlassWidget(
    themeMode: Int,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val state by OnlineMusicEngine.state.collectAsStateWithLifecycle()
    var searchDialogOpen by remember { mutableStateOf(false) }
    var queueDialogOpen by remember { mutableStateOf(false) }
    var queryInput by remember { mutableStateOf(state.searchQuery) }

    val accent = when {
        state.poweredOn -> Color(0xFF5CE09A)
        themeMode == 2 -> Color(0xFFFF9CE3)
        else -> Color(0xFF7FD0FF)
    }

    IosGlassWidgetCard(
        themeMode = themeMode,
        contentPadding = 9.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_online_music"),
        onClick = {
            if (!state.poweredOn) {
                OnlineMusicEngine.setPoweredOn(context, true, autoPlay = true)
            } else {
                queueDialogOpen = true
            }
        },
        onLongClick = onLongClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MUSIK INTERNET · OPEN-SOURCE",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        text = if (state.poweredOn) state.activeSources else "Lagu Baru · Lama · DJ (Nonaktif / 0% Beban)",
                        fontSize = 9.sp,
                        color = WakanaPalette.Mist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    onClick = {
                        OnlineMusicEngine.setPoweredOn(context, !state.poweredOn, autoPlay = true)
                    },
                    shape = CircleShape,
                    color = if (state.poweredOn) Color(0x3D5CE09A) else Color(0x28FFFFFF),
                    border = BorderStroke(
                        1.dp,
                        if (state.poweredOn) Color(0xAA5CE09A) else Color(0x55FFFFFF),
                    ),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("launcher_music_power_switch"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (state.poweredOn) "Matikan musik internet" else "Nyalakan musik internet",
                            tint = if (state.poweredOn) Color(0xFF5CE09A) else WakanaPalette.Silver,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (state.poweredOn) "ON" else "OFF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.poweredOn) Color(0xFF5CE09A) else WakanaPalette.White,
                        )
                    }
                }
            }

            if (!state.poweredOn) {
                Text(
                    text = "Streaming murni dari internet tanpa file lokal. Ketuk ON untuk langsung memutar lagu lama, hits baru, atau DJ.",
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = WakanaPalette.Silver,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OnlineMusicEngine.MusicCategory.entries.forEach { cat ->
                        val selected = state.category == cat && state.searchQuery.isEmpty()
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color(0x3D5CE09A) else Color(0x1EFFFFFF))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xAA5CE09A) else Color(0x33FFFFFF),
                                    CircleShape,
                                )
                                .clickable { OnlineMusicEngine.selectCategory(context, cat) }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 9.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) Color(0xFFB8FFD7) else WakanaPalette.Silver,
                            )
                        }
                    }
                }

                val curTrack = state.currentTrack
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x240A0F18))
                        .clickable { queueDialogOpen = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x2E5CE09A)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (curTrack?.isLiveStream == true) Icons.Rounded.QueueMusic else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color(0xFF5CE09A),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                state.loading -> "Menarik lagu dari API open-source…"
                                curTrack != null -> curTrack.title
                                state.errorMsg.isNotEmpty() -> state.errorMsg
                                else -> "Siap memutar musik internet"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WakanaPalette.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                state.buffering && curTrack != null -> "Buffering ${curTrack.source} · ${curTrack.artist}"
                                curTrack != null -> "${curTrack.source} · ${curTrack.artist}"
                                else -> "Ketuk daftar atau tombol cari"
                            },
                            fontSize = 10.sp,
                            color = if (state.errorMsg.isNotEmpty()) Color(0xFFFFD666) else WakanaPalette.Mist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari lagu atau DJ di internet",
                        tint = WakanaPalette.Silver,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                queryInput = state.searchQuery
                                searchDialogOpen = true
                            }
                            .padding(9.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Lagu sebelumnya",
                        tint = WakanaPalette.Silver,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { OnlineMusicEngine.prev(context) }
                            .padding(9.dp),
                    )
                    Icon(
                        imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.playing) "Jeda" else "Putar",
                        tint = WakanaPalette.White,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x335CE09A))
                            .clickable { OnlineMusicEngine.togglePlayPause(context) }
                            .padding(9.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Lagu berikutnya",
                        tint = WakanaPalette.Silver,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { OnlineMusicEngine.next(context) }
                            .padding(9.dp),
                    )
                }
            }
        }
    }

    if (searchDialogOpen) {
        AlertDialog(
            onDismissRequest = { searchDialogOpen = false },
            containerColor = Color(0xF210141C),
            title = {
                Text("Cari Musik di Internet", color = WakanaPalette.White)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cari judul lagu lama, lagu baru, DJ, remix, atau artis via Audius, Radio Browser & iTunes.",
                        fontSize = 12.sp,
                        color = WakanaPalette.Silver,
                    )
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = { queryInput = it },
                        singleLine = true,
                        placeholder = { Text("Contoh: DJ remix, 90s hits, pop indo…") },
                        colors = wakanaFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        searchDialogOpen = false
                        OnlineMusicEngine.searchInternet(context, queryInput)
                    },
                ) {
                    Text("Cari & Putar", color = Color(0xFF5CE09A))
                }
            },
            dismissButton = {
                TextButton(onClick = { searchDialogOpen = false }) {
                    Text("Batal", color = WakanaPalette.Mist)
                }
            },
        )
    }

    if (queueDialogOpen) {
        AlertDialog(
            onDismissRequest = { queueDialogOpen = false },
            containerColor = Color(0xF210141C),
            title = {
                Text("Daftar Stream Internet (${state.tracks.size})", color = WakanaPalette.White)
            },
            text = {
                if (state.tracks.isEmpty()) {
                    Text(
                        text = if (state.loading) "Sedang mengambil dari API…" else "Belum ada daftar lagu. Ketuk Muat Ulang atau Cari.",
                        color = WakanaPalette.Silver,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(state.tracks) { idx, tr ->
                            val active = idx == state.currentIndex
                            Surface(
                                onClick = {
                                    queueDialogOpen = false
                                    OnlineMusicEngine.playTrack(context, idx)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) Color(0x385CE09A) else Color(0x1EFFFFFF),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) Color(0xAA5CE09A) else Color(0x28FFFFFF),
                                ),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = tr.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color(0xFFB8FFD7) else WakanaPalette.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${tr.source} · ${tr.artist} · ${tr.genre}",
                                        fontSize = 10.5.sp,
                                        color = WakanaPalette.Silver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        queueDialogOpen = false
                        queryInput = state.searchQuery
                        searchDialogOpen = true
                    },
                ) {
                    Text("Cari Lagu", color = Color(0xFF7FD0FF))
                }
            },
            dismissButton = {
                TextButton(onClick = { queueDialogOpen = false }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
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
    onLongClick: (() -> Unit)? = null,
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
        contentPadding = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_specs_4x4"),
        onClick = onOpenWakana,
        onLongClick = onLongClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WakanaPalette.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "· A${Build.VERSION.RELEASE} · ${cpuCores}C · $abi",
                        fontSize = 8.5.sp,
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
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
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
                    ringSize = 28.dp,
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
                    ringSize = 28.dp,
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
                    ringSize = 28.dp,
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
                    ringSize = 28.dp,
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
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0x1EFFFFFF))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Daya $wattStr · $tempStr · $voltStr · $fpsStr",
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = WakanaPalette.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Ping ${NetMath.formatPing(pingMs)} · ↓ ${NetMath.formatRate(downBps, bitsUnit)} · ↑ ${NetMath.formatRate(upBps, bitsUnit)}",
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGlassWidget(
    aspectMode: Int,
    photoVersion: Int,
    battPct: Int,
    dailyQuote: WaifuDailyQuotes.WaifuQuote,
    onCycleQuote: () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var customBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoVersion) {
        customBmp = withContext(Dispatchers.IO) {
            CustomImageStore.loadWidgetPhotoBitmap(context, maxDim = 960)
        }
    }

    val frameModifier = when (aspectMode) {
        1 -> Modifier.fillMaxWidth().height(126.dp) // 6x4 lebar
        2 -> Modifier.width(120.dp).height(148.dp) // 4x6 vertikal
        else -> Modifier.size(144.dp) // 4x4 persegi
    }
    val sizeLabel = IosLauncherManager.PHOTO_ASPECT_LABELS.getOrElse(aspectMode) { "4×4" }
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = frameModifier
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x88FFFFFF), Color(0x22FFFFFF)),
                ),
                shape = shape,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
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
    onLongClick: (() -> Unit)? = null,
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
        contentPadding = 7.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_waifu"),
        onClick = onCycleQuote,
        onLongClick = onLongClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(listOf(Color(0xFFFF9CE3), Color(0xFF7FD0FF))),
                        shape = RoundedCornerShape(14.dp),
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
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Wakana · ${dailyQuote.badge} · BAT ${if (battPct >= 0) "$battPct%" else "–"}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFB8EB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = dailyQuote.text,
                    fontSize = 10.5.sp,
                    lineHeight = 13.5.sp,
                    color = WakanaPalette.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = onCleanRam,
                shape = CircleShape,
                color = Color(0x36FF9CE3),
                border = BorderStroke(1.dp, Color(0x70FF9CE3)),
                modifier = Modifier.heightIn(min = 38.dp).testTag("launcher_waifu_ram_btn"),
            ) {
                Column(
                    modifier = Modifier
                        .clickable(onClick = onCleanRam)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = "Bersihkan RAM",
                        tint = Color(0xFFFFB8EB),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = if (cleaningRam) "…" else "RAM $ramPct%",
                        fontSize = 8.5.sp,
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
    onLongClick: (() -> Unit)? = null,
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
        onLongClick = onLongClick,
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
    onLongClick: (() -> Unit)? = null,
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

    IosGlassWidgetCard(
        modifier = modifier,
        themeMode = themeMode,
        contentPadding = 7.dp,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dayFmt.format(dateObj).replaceFirstChar { it.uppercase() },
                fontSize = 10.sp,
                color = dayColor,
            )
            Text(
                text = timeFmt.format(dateObj),
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1).sp,
                color = WakanaPalette.White,
            )
            Text(
                text = dateFmt.format(dateObj),
                fontSize = 10.sp,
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
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(
        modifier = modifier,
        themeMode = themeMode,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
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
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier.fillMaxWidth().testTag("launcher_widget_rings"),
        onLongClick = onLongClick,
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
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier.fillMaxWidth().testTag("launcher_widget_network"),
        onLongClick = onLongClick,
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
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_cores"),
        onClick = if (!snapshot.shellAvailable) onOpenWakana else null,
        onLongClick = onLongClick,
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
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(themeMode = themeMode, modifier = Modifier.fillMaxWidth(), onLongClick = onLongClick) {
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
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    IosGlassWidgetCard(
        themeMode = themeMode,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("launcher_widget_media"),
        onClick = { WakanaNotificationService.Bridge.openMediaApp(context) },
        onLongClick = onLongClick,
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

@Composable
private fun WeatherDualGlassWidget(
    themeMode: Int,
    snapshot: WeatherRepository.DualWeatherSnapshot?,
    cityNameFallback: String,
    loading: Boolean,
    onOpenCityPicker: () -> Unit,
    onRefresh: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    IosGlassWidgetCard(
        themeMode = themeMode,
        contentPadding = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 144.dp)
            .testTag("launcher_widget_weather"),
        onLongClick = onLongClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CUACA · OPEN-METEO",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF7FD0FF),
                    )
                    if (snapshot?.errorNote?.isNotEmpty() == true) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "· Offline",
                            fontSize = 9.sp,
                            color = Color(0xFFFFD666),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                            .clickable(onClick = onOpenCityPicker)
                            .testTag("launcher_weather_city_btn")
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Pilih Kota: ${snapshot?.indonesia?.cityName ?: cityNameFallback} ▾",
                            fontSize = 9.5.sp,
                            color = WakanaPalette.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                            .clickable(onClick = onRefresh)
                            .testTag("launcher_weather_refresh_btn"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang cuaca",
                            tint = if (loading) Color(0xFF7FD0FF) else WakanaPalette.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeatherCityPanel(
                    tag = "INDONESIA",
                    city = snapshot?.indonesia,
                    fallbackTitle = cityNameFallback,
                    loading = loading,
                    accent = Color(0xFF64D2FF),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCityPicker,
                )
                WeatherCityPanel(
                    tag = "JEPANG · JST",
                    city = snapshot?.atami,
                    fallbackTitle = "Atami, Shizuoka",
                    loading = loading,
                    accent = Color(0xFFFF9CE3),
                    modifier = Modifier.weight(1f),
                    onClick = onRefresh,
                )
            }
        }
    }
}

@Composable
private fun WeatherCityPanel(
    tag: String,
    city: WeatherRepository.CityWeather?,
    fallbackTitle: String,
    loading: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0x240B111C))
            .border(1.dp, accent.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tag,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = city?.localTime ?: "--:--",
                fontSize = 9.sp,
                color = WakanaPalette.Silver,
            )
        }
        Text(
            text = city?.let { "${it.cityName} · ${it.region.substringBefore(",")}" } ?: fallbackTitle,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = WakanaPalette.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (city != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = weatherIconFor(city.weatherCode, city.isDay),
                    contentDescription = city.conditionId,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${city.tempC.roundToInt()}°C",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WakanaPalette.White,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${city.minC.roundToInt()}°/${city.maxC.roundToInt()}°",
                    fontSize = 9.5.sp,
                    color = WakanaPalette.Silver,
                )
            }
            Text(
                text = "${city.conditionId} · Lembap ${city.humidityPct}%",
                fontSize = 9.5.sp,
                color = WakanaPalette.Mist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = if (loading) "Mengambil cuaca…" else "Ketuk ↻ muat ulang",
                fontSize = 10.sp,
                color = WakanaPalette.Silver,
                maxLines = 2,
            )
        }
    }
}

private fun weatherIconFor(code: Int, isDay: Boolean): ImageVector = when {
    code == 0 || code == 1 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    code in listOf(2, 3, 45, 48) -> Icons.Rounded.Cloud
    code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> Icons.Rounded.WaterDrop
    code in listOf(71, 73, 75, 77, 85, 86) -> Icons.Rounded.AcUnit
    code in listOf(95, 96, 99) -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}
