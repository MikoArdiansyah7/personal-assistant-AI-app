package com.wakanakinme.aiservise.pro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FpsRepository
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * iPhone 17 / 18 Pro Max StandBy OLED dock mode:
 * Pure black screen with giant clock, Night Red toggle, live charging wattage, and FPS/Focus telemetry.
 */
class StandByActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            WakanaTheme {
                StandByScreen(onExit = { finish() })
            }
        }
    }
}

@Composable
private fun StandByScreen(onExit: () -> Unit) {
    val context = LocalContext.current
    var nightRed by remember { mutableStateOf(true) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var battPct by remember { mutableIntStateOf(-1) }
    var battTemp by remember { mutableStateOf(Float.NaN) }
    var battCharging by remember { mutableStateOf(false) }
    var battWatts by remember { mutableStateOf(0.0) }
    var fpsState by remember { mutableStateOf(FpsRepository.get()) }
    var timerSec by remember { mutableIntStateOf(ProFeaturesEngine.remainingTimerSeconds()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            timerSec = ProFeaturesEngine.remainingTimerSeconds()
            delay(1000L)
        }
    }

    DisposableEffect(Unit) {
        val fpsListener = FpsRepository.Listener { s -> fpsState = s }
        FpsRepository.addListener(fpsListener)

        val batReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent?) {
                if (i == null) return
                val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                val mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val pl = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lvl >= 0 && sc > 0) battPct = (lvl * 100f / sc).roundToInt()
                if (t != Int.MIN_VALUE) battTemp = t / 10f
                battCharging = st == BatteryManager.BATTERY_STATUS_CHARGING || pl
                try {
                    val bm = c.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val raw = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
                    if (raw != Long.MIN_VALUE && mv > 0) {
                        val res = PowerMath.compute(raw, mv, st, pl, Prefs.get(c).powerConvention())
                        battWatts = res.watts
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val sticky = ContextCompat.registerReceiver(
                context,
                batReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            if (sticky != null) batReceiver.onReceive(context, sticky)
        } catch (_: Throwable) {
        }
        onDispose {
            FpsRepository.removeListener(fpsListener)
            try {
                context.unregisterReceiver(batReceiver)
            } catch (_: Throwable) {
            }
        }
    }

    val accent = if (nightRed) Color(0xFFFF3B30) else Color(0xFFF5F7FA)
    val muted = if (nightRed) Color(0xFFB82822) else Color(0xFF8E96A4)
    val cardBg = if (nightRed) Color(0x18FF3B30) else Color(0x14FFFFFF)
    val cardBorder = if (nightRed) Color(0x40FF3B30) else Color(0x2EFFFFFF)

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val secFmt = remember { SimpleDateFormat("ss", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID")) }
    val dateObj = remember(nowMs) { Date(nowMs) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                nightRed = !nightRed
            }
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { nightRed = !nightRed },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("standby_night_mode_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NightsStay,
                    contentDescription = "Ubah warna StandBy",
                    tint = accent,
                )
            }
            IconButton(
                onClick = onExit,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("standby_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Tutup StandBy",
                    tint = accent,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = dateFmt.format(dateObj),
                color = muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = timeFmt.format(dateObj),
                    color = accent,
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                )
                Text(
                    text = ":${secFmt.format(dateObj)}",
                    color = muted,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 14.dp, start = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StandByMetricBox(
                    label = if (battCharging) "MENGISI" else "BATERAI",
                    value = if (battPct >= 0) "$battPct%" else "–",
                    sub = if (abs(battWatts) > 0.1) String.format(Locale.US, "%+.1fW", battWatts) else "Siaga",
                    accent = accent,
                    muted = muted,
                    bg = cardBg,
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                )
                StandByMetricBox(
                    label = "SUHU",
                    value = if (!battTemp.isNaN()) String.format(Locale.US, "%.1f°C", battTemp) else "–",
                    sub = if (fpsState.ok()) "${fpsState.fps.roundToInt()} FPS" else "OLED Idle",
                    accent = accent,
                    muted = muted,
                    bg = cardBg,
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                )
                if (timerSec > 0) {
                    StandByMetricBox(
                        label = "FOKUS",
                        value = String.format(Locale.US, "%02d:%02d", timerSec / 60, timerSec % 60),
                        sub = "Aktif",
                        accent = accent,
                        muted = muted,
                        bg = cardBg,
                        border = cardBorder,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Surface(
            color = Color.Transparent,
            border = BorderStroke(1.dp, cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            Text(
                text = "Ketuk layar untuk ganti mode Merah Malam / Putih OLED",
                style = MaterialTheme.typography.labelMedium,
                color = muted,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun StandByMetricBox(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    muted: Color,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, color = muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, color = accent, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text(text = sub, color = muted, fontSize = 12.sp)
    }
}
