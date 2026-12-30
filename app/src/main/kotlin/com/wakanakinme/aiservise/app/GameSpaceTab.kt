package com.wakanakinme.aiservise.app

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RefreshRateFeature
import com.wakanakinme.aiservise.launcher.GameSpaceManager
import com.wakanakinme.aiservise.launcher.GameSpacePickerDialog
import com.wakanakinme.aiservise.launcher.GameSpaceRemoveConfirmDialog
import com.wakanakinme.aiservise.launcher.IosIconRenderer
import com.wakanakinme.aiservise.launcher.IosLauncherManager
import com.wakanakinme.aiservise.launcher.LauncherAppEntry
import com.wakanakinme.aiservise.launcher.OriginAdaptiveColors
import com.wakanakinme.aiservise.launcher.OriginGlowCard
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.pro.WifiLowLatencyEngine
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated Game Space tab replacing the old LiquidOS hub page.
 * Manages slotted games, horizontal Game Space launcher, automation toggles,
 * quick overlay/HUD switches, RAM cleanup, and live device telemetry.
 */
@Composable
fun GameSpaceTab(
    state: MainUiState,
    onOpenOverlaySettings: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }
    val adaptive = remember { OriginAdaptiveColors.forPreset(9) }

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var slotPkgs by remember { mutableStateOf(prefs.gameSpaceSlotPackages()) }
    var lastPlayedPkg by remember { mutableStateOf(prefs.gameSpaceLastPlayedPkg()) }

    var autoOverlay by remember { mutableStateOf(prefs.gameSpaceAutoOverlay()) }
    var autoHud1 by remember { mutableStateOf(prefs.gameSpaceAutoHud1()) }
    var autoLowLat by remember { mutableStateOf(prefs.gameSpaceAutoLowLatency()) }
    var clearRamOnLaunch by remember { mutableStateOf(prefs.gameSpaceClearRamOnLaunch()) }

    var overlayOn by remember { mutableStateOf(prefs.overlayEnabled()) }
    var hud1On by remember { mutableStateOf(prefs.hud1Enabled()) }
    var hud2On by remember { mutableStateOf(prefs.hud2Enabled()) }
    var hud3On by remember { mutableStateOf(prefs.hud3Enabled()) }
    var lowLatencyOn by remember { mutableStateOf(prefs.wifiLowLatencyEnabled()) }

    var showPicker by remember { mutableStateOf(false) }
    var confirmRemoveEntry by remember { mutableStateOf<LauncherAppEntry?>(null) }

    var displayHz by remember { mutableFloatStateOf(RefreshRateFeature.currentHz(context)) }
    var batteryPct by remember { mutableIntStateOf(-1) }
    var batteryTempC by remember { mutableFloatStateOf(0f) }
    var ramUsedPct by remember { mutableIntStateOf(0) }
    var ramFreeMb by remember { mutableIntStateOf(0) }
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    fun refreshLocal() {
        slotPkgs = prefs.gameSpaceSlotPackages()
        lastPlayedPkg = prefs.gameSpaceLastPlayedPkg()
        autoOverlay = prefs.gameSpaceAutoOverlay()
        autoHud1 = prefs.gameSpaceAutoHud1()
        autoLowLat = prefs.gameSpaceAutoLowLatency()
        clearRamOnLaunch = prefs.gameSpaceClearRamOnLaunch()
        overlayOn = prefs.overlayEnabled()
        hud1On = prefs.hud1Enabled()
        hud2On = prefs.hud2Enabled()
        hud3On = prefs.hud3Enabled()
        lowLatencyOn = prefs.wifiLowLatencyEnabled()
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
                ramFreeMb = (info.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
            }
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(Unit) {
        readRamNow()
        allApps = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, IosIconRenderer.STYLE_ORIGIN_OS, 0)
        }
    }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (true) {
            displayHz = RefreshRateFeature.currentHz(context)
            readRamNow()
            delay(3000L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    refreshLocal()
                    readRamNow()
                }
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> {}
            }
        }
        val batRx = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) batteryPct = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
                val tTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                if (tTenths > 0) batteryTempC = tTenths / 10f
            }
        }
        try {
            val sticky = ContextCompat.registerReceiver(
                context,
                batRx,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            if (sticky != null) batRx.onReceive(context, sticky)
        } catch (_: Throwable) {
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            try {
                context.unregisterReceiver(batRx)
            } catch (_: Throwable) {
            }
        }
    }

    val slottedEntries = remember(allApps, slotPkgs) {
        if (slotPkgs.isEmpty()) {
            emptyList()
        } else {
            val map = allApps.associateBy { it.packageName }
            slotPkgs.mapNotNull { map[it] }
        }
    }

    fun requireOverlayPerm(onGranted: () -> Unit) {
        if (!Perms.canDrawOverlays(context)) {
            onToast("Izinkan 'Tampil di atas aplikasi lain' dahulu")
            Perms.launch(context, Perms.overlaySettings(context))
        } else {
            onGranted()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "gs_header") {
            Column {
                Text(
                    text = "Game Space",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Konsol game cepat, daftar slot game pilihan, optimasi RAM/jaringan, dan kontrol cepat semua overlay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hero Console Card
        item(key = "gs_hero") {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 26.dp,
                contentPadding = 16.dp,
                glowStrength = 1.05f,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xE8FFFFFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "Game Space",
                                    tint = Color(0xFF0B0E14),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Konsol Game Horizontal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "${slotPkgs.size} game terdaftar · siap dimainkan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xCCFFFFFF),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                                .border(
                                    width = 0.8.dp,
                                    brush = Brush.verticalGradient(listOf(Color(0xA6FFFFFF), Color(0x26FFFFFF))),
                                    shape = CircleShape,
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${displayHz.roundToInt()} Hz",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }

                    // Live telemetry strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameStatChip(
                            label = "RAM Bebas",
                            value = "$ramFreeMb MB",
                            modifier = Modifier.weight(1f),
                        )
                        GameStatChip(
                            label = "RAM Pakai",
                            value = "$ramUsedPct%",
                            modifier = Modifier.weight(1f),
                        )
                        GameStatChip(
                            label = "Baterai",
                            value = if (batteryPct >= 0) {
                                if (batteryTempC > 0f) {
                                    "$batteryPct% · ${String.format(Locale.US, "%.0f°", batteryTempC)}"
                                } else "$batteryPct%"
                            } else "—",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Primary launch CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xF0FFFFFF))
                            .clickable { GameSpaceManager.openGameSpace(context) }
                            .testTag("gamespace_open_console_btn")
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF0B0E14),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Buka Game Space (Horizontal)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0B0E14),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GameActionPill(
                            icon = Icons.Rounded.Add,
                            text = "Tambah Game",
                            onClick = { showPicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gamespace_add_game_btn"),
                        )
                        GameActionPill(
                            icon = Icons.Rounded.CleaningServices,
                            text = "Bersihkan RAM",
                            onClick = {
                                val before = ramFreeMb
                                GameSpaceManager.trimBackgroundApps(context)
                                readRamNow()
                                val delta = (ramFreeMb - before).coerceAtLeast(0)
                                val msg = if (delta > 0) {
                                    "RAM dibersihkan (+${delta} MB bebas · total $ramFreeMb MB)"
                                } else {
                                    "Aplikasi latar dibersihkan · RAM bebas $ramFreeMb MB"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gamespace_clean_ram_btn"),
                        )
                    }
                }
            }
        }

        // On-demand RAM, zRAM, Swap & dumpsys breakdown card (zero background load)
        item(key = "gs_ram_details") {
            RamDetailsCard(onToast = onToast)
        }

        // Slotted Games Card
        item(key = "gs_slots") {
            WakanaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WakanaSectionTitle("Slot Game (${slotPkgs.size})")
                    Text(
                        text = "Kelola",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFE0ECFF),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showPicker = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("gamespace_manage_slots_btn"),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (slotPkgs.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Belum ada game di slot. Tambahkan game favorit agar mudah dibuka dan overlay aktif otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        WakanaButton(
                            text = "Pilih Game Sekarang",
                            primary = true,
                            onClick = { showPicker = true },
                            modifier = Modifier.testTag("gamespace_empty_pick_btn"),
                        )
                    }
                } else if (slottedEntries.isEmpty()) {
                    Text(
                        text = "Memuat daftar game…",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    slottedEntries.forEachIndexed { idx, app ->
                        if (idx > 0) WakanaHairline()
                        val isLast = app.packageName == lastPlayedPkg
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    GameSpaceManager.launchSlotGame(context, app.packageName)
                                    lastPlayedPkg = app.packageName
                                }
                                .padding(vertical = 8.dp)
                                .testTag("gamespace_slot_item_${idx}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isLast) "Terakhir dimainkan" else app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isLast) Color(0xFF00E699) else WakanaPalette.Mist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { confirmRemoveEntry = app },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("gamespace_remove_slot_${idx}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus ${app.label} dari slot",
                                    tint = WakanaPalette.Mist,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xEBFFFFFF))
                                    .clickable {
                                        GameSpaceManager.launchSlotGame(context, app.packageName)
                                        lastPlayedPkg = app.packageName
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Main",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0B0E14),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Automation Card
        item(key = "gs_automation") {
            WakanaCard {
                WakanaSectionTitle("Otomasi Saat Game Dibuka")
                Spacer(modifier = Modifier.height(4.dp))
                WakanaSwitchRow(
                    title = "Auto Bola Melayang FPS",
                    subtitle = "Nyalakan bola melayang otomatis saat membuka Game Space atau game di slot.",
                    checked = autoOverlay,
                    onCheckedChange = { on ->
                        autoOverlay = on
                        prefs.setGameSpaceAutoOverlay(on)
                    },
                    switchTestTag = "gamespace_auto_overlay_switch",
                )
                WakanaSwitchRow(
                    title = "Auto Overlay 1 (Monitor Hardware)",
                    subtitle = "Tampilkan CPU / GPU / Baterai / PWR otomatis saat masuk game.",
                    checked = autoHud1,
                    onCheckedChange = { on ->
                        autoHud1 = on
                        prefs.setGameSpaceAutoHud1(on)
                    },
                    switchTestTag = "gamespace_auto_hud1_switch",
                )
                WakanaSwitchRow(
                    title = "Auto Wi-Fi Low-Latency",
                    subtitle = "Kunci Wi-Fi mode latensi rendah otomatis untuk menekan lonjakan ping.",
                    checked = autoLowLat,
                    onCheckedChange = { on ->
                        autoLowLat = on
                        prefs.setGameSpaceAutoLowLatency(on)
                    },
                    switchTestTag = "gamespace_auto_lowlat_switch",
                )
                WakanaSwitchRow(
                    title = "Bersihkan RAM saat mulai game",
                    subtitle = "Tutup proses latar sebelum menjalankan game dari slot.",
                    checked = clearRamOnLaunch,
                    onCheckedChange = { on ->
                        clearRamOnLaunch = on
                        prefs.setGameSpaceClearRamOnLaunch(on)
                    },
                    switchTestTag = "gamespace_auto_ram_switch",
                )
            }
        }

        // Quick Overlay & Performance Switches
        item(key = "gs_overlays") {
            WakanaCard {
                WakanaSectionTitle("Overlay & Performa Cepat")
                Spacer(modifier = Modifier.height(4.dp))
                WakanaSwitchRow(
                    title = "Bola Melayang FPS",
                    subtitle = "Bola AssistiveTouch + angka FPS real-time & menu cepat.",
                    checked = overlayOn,
                    onCheckedChange = { on ->
                        if (on) {
                            requireOverlayPerm {
                                overlayOn = true
                                prefs.setOverlayEnabled(true)
                                OverlayService.syncOrStop(context)
                            }
                        } else {
                            overlayOn = false
                            prefs.setOverlayEnabled(false)
                            OverlayService.syncOrStop(context)
                        }
                    },
                    switchTestTag = "gamespace_quick_bubble_switch",
                )
                WakanaSwitchRow(
                    title = "Overlay 1: Monitor Hardware",
                    subtitle = "CPU, GPU, suhu, RAM/Swap, & daya PWR.",
                    checked = hud1On,
                    onCheckedChange = { on ->
                        if (on) {
                            requireOverlayPerm {
                                hud1On = true
                                prefs.setHud1Enabled(true)
                                OverlayService.syncOrStop(context)
                            }
                        } else {
                            hud1On = false
                            prefs.setHud1Enabled(false)
                            OverlayService.syncOrStop(context)
                        }
                    },
                    switchTestTag = "gamespace_quick_hud1_switch",
                )
                WakanaSwitchRow(
                    title = "Overlay 2: Grafik FPS & Jaringan",
                    subtitle = "FPS desimal, frame time ms, PING, UP/DOWN & grafik.",
                    checked = hud2On,
                    onCheckedChange = { on ->
                        if (on) {
                            requireOverlayPerm {
                                hud2On = true
                                prefs.setHud2Enabled(true)
                                OverlayService.syncOrStop(context)
                            }
                        } else {
                            hud2On = false
                            prefs.setHud2Enabled(false)
                            OverlayService.syncOrStop(context)
                        }
                    },
                    switchTestTag = "gamespace_quick_hud2_switch",
                )
                WakanaSwitchRow(
                    title = "Overlay 3: Monitor Proses (RAM MB / CPU %)",
                    subtitle = "Pantau proses bloatware XOS, sistem, atau app sendiri. Saat mati, berhenti total.",
                    checked = hud3On,
                    onCheckedChange = { on ->
                        if (on) {
                            requireOverlayPerm {
                                hud3On = true
                                prefs.setHud3Enabled(true)
                                OverlayService.syncOrStop(context)
                            }
                        } else {
                            hud3On = false
                            prefs.setHud3Enabled(false)
                            OverlayService.syncOrStop(context)
                        }
                    },
                    switchTestTag = "gamespace_quick_hud3_switch",
                )
                WakanaSwitchRow(
                    title = "Wi-Fi Low-Latency",
                    subtitle = "Cegah chip Wi-Fi masuk hemat daya selama bermain.",
                    checked = lowLatencyOn,
                    onCheckedChange = { on ->
                        lowLatencyOn = on
                        prefs.setWifiLowLatencyEnabled(on)
                        WifiLowLatencyEngine.sync(context)
                        OverlayService.syncOrStop(context)
                        OverlayService.applyNow()
                    },
                    switchTestTag = "gamespace_quick_lowlat_switch",
                )
                Spacer(modifier = Modifier.height(8.dp))
                WakanaButton(
                    text = "Atur Ukuran, Filter & Posisi Overlay",
                    primary = false,
                    onClick = onOpenOverlaySettings,
                    modifier = Modifier.testTag("gamespace_open_overlay_settings_btn"),
                )
            }
        }

        // Permissions Card
        item(key = "gs_perms") {
            val shizukuReady = state.shizukuState == ShizukuManager.READY
            WakanaCard {
                WakanaSectionTitle("Status Izin Game Space")
                Spacer(modifier = Modifier.height(6.dp))
                WakanaStatusRow(
                    title = "Tampil di Atas Aplikasi Lain",
                    subtitle = if (state.canDrawOverlays) "Aktif" else "Diperlukan agar bola & HUD tampil di dalam game",
                    ready = state.canDrawOverlays,
                    fixLabel = if (!state.canDrawOverlays) "Izinkan" else null,
                    onFix = if (!state.canDrawOverlays) {
                        { Perms.launch(context, Perms.overlaySettings(context)) }
                    } else null,
                    fixTestTag = "gamespace_grant_overlay_btn",
                )
                WakanaHairline()
                WakanaStatusRow(
                    title = "Aksesibilitas (Deteksi Game Otomatis)",
                    subtitle = if (state.accessibilityEnabled) "Aktif" else "Opsional — diperlukan agar overlay otomatis muncul saat game dibuka langsung",
                    ready = state.accessibilityEnabled,
                    fixLabel = if (!state.accessibilityEnabled) "Izinkan" else null,
                    onFix = if (!state.accessibilityEnabled) {
                        { Perms.launch(context, Perms.accessibilitySettings()) }
                    } else null,
                    fixTestTag = "gamespace_grant_a11y_btn",
                )
                WakanaHairline()
                WakanaStatusRow(
                    title = "Shizuku / Root",
                    subtitle = if (shizukuReady || state.isRootActive) {
                        "Aktif — pembacaan FPS & proses RAM/CPU app berjalan penuh"
                    } else {
                        "Opsional — dibutuhkan untuk FPS akurat & Overlay 3 Proses Aplikasi"
                    },
                    ready = shizukuReady || state.isRootActive,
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

    confirmRemoveEntry?.let { target ->
        GameSpaceRemoveConfirmDialog(
            appLabel = target.label,
            onConfirm = {
                GameSpaceManager.removeGameFromSlot(context, target.packageName)
                slotPkgs = prefs.gameSpaceSlotPackages()
                confirmRemoveEntry = null
            },
            onDismiss = { confirmRemoveEntry = null },
        )
    }
}

@Composable
private fun GameStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x20FFFFFF))
            .border(0.75.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color(0xB8DCE6F2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GameActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x28FFFFFF))
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(listOf(Color(0x96FFFFFF), Color(0x26FFFFFF))),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
