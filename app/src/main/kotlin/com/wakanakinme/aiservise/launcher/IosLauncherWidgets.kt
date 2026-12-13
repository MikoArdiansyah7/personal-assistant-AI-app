package com.wakanakinme.aiservise.launcher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.firewall.FirewallVpnService
import com.wakanakinme.aiservise.firewall.VpnPermissionActivity
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.overlay.WakanaNotificationService
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Liquid Glass iPhone 17 / 18 Pro Max wallpaper canvas (pure GPU gradients, zero bitmap memory).
 */
@Composable
fun IosLiquidWallpaper(
    presetIndex: Int,
    content: @Composable BoxScope.() -> Unit,
) {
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
        if (presetIndex == 5) {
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
                            colors = listOf(
                                Color(0x8806080D),
                                Color(0x5206080D),
                                Color(0x9C05070B),
                            ),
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
                    colors = listOf(Color(0x36FFFFFF), Color(0x160E1219)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x66FFFFFF), Color(0x18FFFFFF)),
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

@Composable
fun IosLauncherWidgetsSection(
    showClock: Boolean,
    showTelemetry: Boolean,
    showControls: Boolean,
    showMedia: Boolean,
    onOpenWakana: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battPct by remember { mutableIntStateOf(-1) }
    var battTemp by remember { mutableFloatStateOf(Float.NaN) }
    var battWatts by remember { mutableDoubleStateOf(0.0) }
    var battCharging by remember { mutableStateOf(false) }
    var ramPct by remember { mutableIntStateOf(0) }
    var fpsState by remember { mutableStateOf(FpsRepository.get()) }
    var fwRunning by remember { mutableStateOf(FirewallVpnService.running) }
    var recRunning by remember { mutableStateOf(RecorderService.running) }
    var torchOn by remember { mutableStateOf(ProFeaturesEngine.torchOn) }
    var mediaSnap by remember { mutableStateOf(WakanaNotificationService.Bridge.media) }

    LaunchedEffect(showClock, showTelemetry) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (showTelemetry) {
                try {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val mi = ActivityManager.MemoryInfo()
                    am?.getMemoryInfo(mi)
                    if (mi.totalMem > 0) {
                        ramPct = (((mi.totalMem - mi.availMem) * 100.0) / mi.totalMem)
                            .roundToInt().coerceIn(0, 100)
                    }
                } catch (_: Throwable) {
                }
            }
            delay(1500)
        }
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
                battCharging = st == BatteryManager.BATTERY_STATUS_CHARGING || plugged
                try {
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val raw = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
                    if (raw != Long.MIN_VALUE && mv > 0) {
                        battWatts = PowerMath.compute(raw, mv, st, plugged, Prefs.get(context).powerConvention()).watts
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
                    TelemetryGlassWidget(
                        battPct = battPct,
                        battTemp = battTemp,
                        battWatts = battWatts,
                        battCharging = battCharging,
                        ramPct = ramPct,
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

        if (showControls) {
            QuickControlsGlassWidget(
                fwRunning = fwRunning,
                recRunning = recRunning,
                torchOn = torchOn,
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
                onStandBy = { ProFeaturesEngine.launchStandBy(context) },
            )
        }

        if (showMedia) {
            MediaGlassWidget(media = mediaSnap)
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
private fun TelemetryGlassWidget(
    battPct: Int,
    battTemp: Float,
    battWatts: Double,
    battCharging: Boolean,
    ramPct: Int,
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
                color = WakanaPalette.Silver,
            )
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "RAM Terpakai",
                        style = MaterialTheme.typography.labelMedium,
                        color = WakanaPalette.Mist,
                    )
                    Text(
                        text = "$ramPct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = WakanaPalette.White,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((ramPct / 100f).coerceIn(0.05f, 1f))
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD5DAE2)),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickControlsGlassWidget(
    fwRunning: Boolean,
    recRunning: Boolean,
    torchOn: Boolean,
    onFirewall: () -> Unit,
    onRecord: () -> Unit,
    onTorch: () -> Unit,
    onStandBy: () -> Unit,
) {
    IosGlassWidgetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else WakanaPalette.White,
                modifier = Modifier.size(19.dp),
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
