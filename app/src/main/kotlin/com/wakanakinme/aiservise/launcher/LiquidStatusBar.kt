package com.wakanakinme.aiservise.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.WakanaNotificationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * LiquidOS (OriginOS 7 inspired) adaptive top status bar:
 * - Modern tabular clock font
 * - Active notification badge (taps open Notification Panel directly)
 * - Live Network Speed indicator
 * - Dual SIM signal bars + Wi-Fi + Bluetooth indicators
 * - OriginOS Battery Capsule with charging pulse animation & 3 display styles
 * - Adaptive tint reacting to wallpaper luminance & accent color
 */
@Composable
fun LiquidOsStatusBar(
    adaptive: OriginAdaptiveColors,
    netDownBps: Long,
    onOpenControlCenter: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isResumed by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battPct by remember { mutableIntStateOf(-1) }
    var battCharging by remember { mutableStateOf(false) }
    var notifCount by remember { mutableIntStateOf(WakanaNotificationService.Bridge.recentNotifs.size) }
    var statusSnap by remember { mutableStateOf(LiquidStatusSnapshot()) }

    val batteryStyle = prefs.liquidBatteryStyle()
    val showNetSpeed = prefs.liquidShowNetSpeed()
    val showDualSim = prefs.liquidShowDualSim()
    val hideSensitive = prefs.liquidHideSensitiveMode()
    val ultraPowerOn = prefs.liquidUltraPowerOn()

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
            notifCount = WakanaNotificationService.Bridge.recentNotifs.size
            statusSnap = withContext(Dispatchers.IO) { LiquidOsSystemEngine.readSnapshot(context) }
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

    DisposableEffect(Unit) {
        val l = object : WakanaNotificationService.Bridge.Listener {
            override fun onNotifPosted(notif: WakanaNotificationService.NotifSnapshot?) {
                notifCount = WakanaNotificationService.Bridge.recentNotifs.size
            }
        }
        WakanaNotificationService.Bridge.addListener(l)
        onDispose { WakanaNotificationService.Bridge.removeListener(l) }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeText = timeFmt.format(Date(nowMs))
    val fgTint = adaptive.statusIconColor
    val pillBg = if (adaptive.isLightBackground) Color(0x40FFFFFF) else Color(0x28FFFFFF)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.68f),
            Color.White.copy(alpha = 0.20f),
        ),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .clip(CircleShape)
            .background(pillBg)
            .border(0.8.dp, rimBrush, CircleShape)
            .testTag("liquid_os_status_bar")
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left half: Modern tabular clock + Notification badge + Ultra Power bolt -> Notifications Panel
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenNotifications)
                .testTag("liquid_status_left_notif"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = timeText,
                style = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                    fontFeatureSettings = "tnum",
                    color = fgTint,
                ),
            )
            if (ultraPowerOn) {
                Icon(
                    imageVector = Icons.Rounded.ElectricBolt,
                    contentDescription = "Ultra Power aktif",
                    tint = LiquidOsSystemEngine.ULTRA_POWER_COLOR,
                    modifier = Modifier.size(12.dp),
                )
            }
            if (!hideSensitive && notifCount > 0) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(fgTint.copy(alpha = 0.20f))
                        .border(0.6.dp, fgTint.copy(alpha = 0.35f), CircleShape)
                        .testTag("liquid_status_notif_badge")
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = "$notifCount notifikasi",
                        tint = fgTint,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = if (notifCount > 9) "9+" else "$notifCount",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = fgTint,
                    )
                }
            }
            if (showNetSpeed && netDownBps >= 0L) {
                Text(
                    text = formatCompactSpeed(netDownBps),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = fgTint.copy(alpha = 0.80f),
                    maxLines = 1,
                )
            }
        }

        // Right half: Dual SIM + Wi-Fi + Bluetooth + OriginOS Battery Capsule -> Quick Settings Panel
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenControlCenter)
                .testTag("liquid_status_right_qs"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End),
        ) {
            if (statusSnap.btEnabled) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = "Bluetooth aktif",
                    tint = fgTint,
                    modifier = Modifier.size(12.dp),
                )
            }
            if (showDualSim) {
                DualSimSignalBars(
                    levels = statusSnap.simSignalLevels,
                    tint = fgTint,
                    dimTint = fgTint.copy(alpha = 0.28f),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                tint = if (statusSnap.wifiConnected) fgTint else fgTint.copy(alpha = 0.42f),
                modifier = Modifier.size(13.dp),
            )
            OriginBatteryIndicator(
                pct = battPct,
                charging = battCharging,
                style = batteryStyle,
                fgTint = fgTint,
                accent = fgTint,
            )
        }
    }
}

@Composable
private fun DualSimSignalBars(
    levels: List<Int>,
    tint: Color,
    dimTint: Color,
) {
    val sim1 = levels.getOrElse(0) { 3 }.coerceIn(0, 4)
    val hasSim2 = levels.size >= 2
    val sim2 = if (hasSim2) levels[1].coerceIn(0, 4) else 0

    Canvas(
        modifier = Modifier
            .width(16.dp)
            .height(11.dp),
    ) {
        val barCount = 4
        val gap = 1.4.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val topH = if (hasSim2) size.height * 0.56f else size.height
        for (i in 0 until barCount) {
            val h = topH * (0.34f + 0.22f * i)
            val x = i * (barW + gap)
            val y = topH - h
            drawRoundRect(
                color = if (i < sim1) tint else dimTint,
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = CornerRadius(1.2f, 1.2f),
            )
        }
        if (hasSim2) {
            val botY = size.height * 0.72f
            val botH = size.height * 0.28f
            for (i in 0 until barCount) {
                val x = i * (barW + gap)
                drawRoundRect(
                    color = if (i < sim2) tint.copy(alpha = 0.85f) else dimTint,
                    topLeft = Offset(x, botY),
                    size = Size(barW, botH),
                    cornerRadius = CornerRadius(1f, 1f),
                )
            }
        }
    }
}

@Composable
private fun OriginBatteryIndicator(
    pct: Int,
    charging: Boolean,
    style: Int,
    fgTint: Color,
    accent: Color,
) {
    val clamped = pct.coerceIn(0, 100)
    val label = if (pct >= 0) "$clamped%" else "–"
    val baseFill = when {
        charging -> Color(0xFF47E5B0)
        clamped in 0..19 -> Color(0xFFFF6B81)
        clamped in 20..35 -> Color(0xFFFFB74D)
        else -> accent
    }

    val pulseAlpha = if (charging) {
        val inf = rememberInfiniteTransition(label = "battChargePulse")
        val anim by inf.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "battPulseVal",
        )
        anim
    } else {
        1f
    }

    when (style) {
        1 -> {
            // Percentage-only minimalist style
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (charging) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Mengisi daya",
                        tint = Color(0xFF47E5B0).copy(alpha = pulseAlpha),
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (charging) Color(0xFF47E5B0) else fgTint,
                )
            }
        }

        2 -> {
            // Compact capsule
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                BatteryCapsuleGlyph(
                    fraction = clamped / 100f,
                    fillColor = baseFill.copy(alpha = pulseAlpha),
                    borderColor = fgTint.copy(alpha = 0.65f),
                    widthDp = 22f,
                )
                Text(
                    text = if (pct >= 0) "$clamped" else "–",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (charging) Color(0xFF47E5B0) else fgTint,
                )
            }
        }

        else -> {
            // 0 = OriginOS Battery Capsule with glowing fill + charging bolt
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(fgTint.copy(alpha = 0.14f))
                    .border(
                        width = 0.9.dp,
                        color = if (charging) Color(0xFF47E5B0).copy(alpha = pulseAlpha) else fgTint.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(7.dp),
                    )
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (charging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Mengisi daya",
                            tint = Color(0xFF47E5B0).copy(alpha = pulseAlpha),
                            modifier = Modifier.size(10.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(baseFill),
                        )
                    }
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (charging) Color(0xFF47E5B0) else fgTint,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryCapsuleGlyph(
    fraction: Float,
    fillColor: Color,
    borderColor: Color,
    widthDp: Float,
) {
    Canvas(
        modifier = Modifier
            .width(widthDp.dp)
            .height(10.dp),
    ) {
        val bodyW = size.width - 2.5.dp.toPx()
        val r = size.height / 2f
        drawRoundRect(
            color = borderColor.copy(alpha = 0.35f),
            topLeft = Offset.Zero,
            size = Size(bodyW, size.height),
            cornerRadius = CornerRadius(r, r),
        )
        val innerPad = 1.5.dp.toPx()
        val fillW = ((bodyW - innerPad * 2f) * fraction.coerceIn(0.08f, 1f))
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(innerPad, innerPad),
            size = Size(fillW, (size.height - innerPad * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(r, r),
        )
        // Rounded battery tip
        drawCircle(
            color = borderColor.copy(alpha = 0.65f),
            radius = 1.2.dp.toPx(),
            center = Offset(size.width - 1.2.dp.toPx(), size.height / 2f),
        )
    }
}

private fun formatCompactSpeed(bps: Long): String {
    if (bps < 1024L) return "${bps}B/s"
    val kb = bps / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt()}K/s"
    return String.format(Locale.US, "%.1fM/s", kb / 1024.0)
}
