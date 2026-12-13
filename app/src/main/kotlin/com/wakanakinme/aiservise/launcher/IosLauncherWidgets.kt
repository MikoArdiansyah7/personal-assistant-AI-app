package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.provider.AlarmClock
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x40FFFFFF), Color(0x220C1017)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x6EFFFFFF), Color(0x1EFFFFFF)),
                ),
                shape = shape,
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(14.dp),
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IosLauncherWidgetsSection(
    showClock: Boolean,
    showTelemetry: Boolean,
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

    LaunchedEffect(showClock, showTelemetry, showCores) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (showTelemetry || showCores) {
                refreshRamNow()
                val snap = withContext(Dispatchers.IO) { telemetryReader.sample(context) }
                cpuGpu = snap
            }
            delay(1500)
        }
    }

    DisposableEffect(showNetwork) {
        val netMonitor = if (showNetwork) {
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

    DisposableEffect(Unit) {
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showPhoto) {
            PhotoGlassWidget(
                aspectMode = photoAspect,
                photoVersion = photoVersion,
                battPct = battPct,
                onClick = onPickWidgetPhoto,
            )
        }

        if (showClock || showTelemetry) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showClock) {
                    ClockGlassWidget(
                        nowMs = nowMs,
                        modifier = Modifier
                            .weight(1f)
                            .height(126.dp)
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
                        modifier = Modifier
                            .weight(1f)
                            .height(126.dp)
                            .testTag("launcher_widget_telemetry"),
                        onClick = onOpenWakana,
                    )
                }
            }
        }

        if (showTelemetry) {
            RingsSystemGlassWidget(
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
                snapshot = cpuGpu,
                onOpenWakana = onOpenWakana,
            )
        }

        if (showControls) {
            QuickControlsGlassWidget(
                fwRunning = fwRunning,
                recRunning = recRunning,
                torchOn = torchOn,
                cleaningRam = cleaningRam,
                onFirewall = {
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
                },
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
            MediaGlassWidget(media = mediaSnap)
        }
    }
}

@Composable
private fun PhotoGlassWidget(
    aspectMode: Int,
    photoVersion: Int,
    battPct: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var customBmp by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoVersion) {
        customBmp = withContext(Dispatchers.IO) {
            CustomImageStore.loadWidgetPhotoBitmap(context, maxDim = 960)
        }
    }

    val ratio = when (aspectMode) {
        1 -> 6f / 4f // 6x4 lebar
        2 -> 4f / 6f // 4x6 tinggi
        else -> 1f   // 4x4 kotak
    }
    val sizeLabel = IosLauncherManager.PHOTO_ASPECT_LABELS.getOrElse(aspectMode) { "4×4" }
    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(if (aspectMode == 2) Modifier.widthIn(max = 250.dp) else Modifier)
                .fillMaxWidth()
                .aspectRatio(ratio)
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
                    contentDescription = "Widget Foto $sizeLabel",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xA60B0F17))
                    .border(1.dp, Color(0x55FFFFFF), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = WakanaPalette.White,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Foto $sizeLabel${if (battPct >= 0) " · $battPct%" else ""} · Ketuk ganti",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.White,
                )
            }
        }
    }
}

@Composable
private fun ClockGlassWidget(
    nowMs: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val locale = remember { Locale.forLanguageTag("id-ID") }
    val timeFmt = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val dayFmt = remember(locale) { SimpleDateFormat("EEEE", locale) }
    val dateFmt = remember(locale) { SimpleDateFormat("d MMMM", locale) }
    val dateObj = Date(nowMs)

    IosGlassWidgetCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dayFmt.format(dateObj).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFFF9F4A),
            )
            Text(
                text = timeFmt.format(dateObj),
                fontSize = 36.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1).sp,
                color = WakanaPalette.White,
            )
            Text(
                text = dateFmt.format(dateObj),
                style = MaterialTheme.typography.bodySmall,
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    IosGlassWidgetCard(modifier = modifier, onClick = onClick) {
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
    IosGlassWidgetCard(modifier = Modifier.fillMaxWidth().testTag("launcher_widget_rings")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ring Sistem Liquid Glass",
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = "Bersihkan RAM",
                            tint = Color(0xFF5CE09A),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (cleaningRam) "Membersihkan…" else "Bersih RAM",
                            style = MaterialTheme.typography.labelMedium,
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
                )
                LiquidRingGauge(
                    title = "RAM",
                    valueText = "$ramPct%",
                    subText = ramSub,
                    progress = ramPct / 100f,
                    ringColor = Color(0xFF64B5FF),
                    onClick = onCleanRam,
                    modifier = Modifier.weight(1f),
                )
                LiquidRingGauge(
                    title = "CPU",
                    valueText = if (cpuPct >= 0) "$cpuPct%" else "–",
                    subText = if (cpuPct >= 0) "Semua core" else "Shizuku",
                    progress = if (cpuPct >= 0) cpuPct / 100f else 0f,
                    ringColor = Color(0xFFC59BFF),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
                )
                LiquidRingGauge(
                    title = "GPU",
                    valueText = if (gpuPct >= 0) "$gpuPct%" else "–",
                    subText = gpuSub,
                    progress = if (gpuPct >= 0) gpuPct / 100f else 0f,
                    ringColor = Color(0xFFFF6B8B),
                    onClick = onOpenWakana,
                    modifier = Modifier.weight(1f),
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
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 5.dp.toPx()
                val inset = strokeW / 2f + 2.dp.toPx()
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
                val p = progress.coerceIn(0f, 1f)
                if (p > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * p,
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = WakanaPalette.White,
            maxLines = 1,
        )
        Text(
            text = subText,
            fontSize = 10.sp,
            color = WakanaPalette.Mist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NetworkAndRamGlassWidget(
    pingMs: Int,
    pingNote: String,
    downBps: Long,
    upBps: Long,
    bitsUnit: Boolean,
    ramPct: Int,
    cleaningRam: Boolean,
    onCleanRam: () -> Unit,
) {
    IosGlassWidgetCard(modifier = Modifier.fillMaxWidth().testTag("launcher_widget_network")) {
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
    snapshot: CpuGpuSnapshot,
    onOpenWakana: () -> Unit,
) {
    IosGlassWidgetCard(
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x22FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 2.6.dp.toPx()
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
                if (loadPct >= 0) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * (loadPct / 100f).coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = tl,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }
            Text(
                text = if (loadPct >= 0) "$loadPct" else "–",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
            )
        }
        Spacer(modifier = Modifier.width(5.dp))
        Column {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = WakanaPalette.White,
                maxLines = 1,
            )
            Text(
                text = if (freqMhz > 0) "${freqMhz}M" else if (loadPct >= 0) "$loadPct%" else "–",
                fontSize = 9.sp,
                color = WakanaPalette.Mist,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun QuickControlsGlassWidget(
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
    IosGlassWidgetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
        shape = RoundedCornerShape(16.dp),
        color = if (active) activeColor.copy(alpha = 0.24f) else Color(0x1EFFFFFF),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) activeColor.copy(alpha = 0.7f) else Color(0x28FFFFFF),
        ),
        modifier = modifier
            .heightIn(min = 58.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else WakanaPalette.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) activeColor else WakanaPalette.Silver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediaGlassWidget(
    media: WakanaNotificationService.MediaSnapshot,
) {
    val context = LocalContext.current
    IosGlassWidgetCard(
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
