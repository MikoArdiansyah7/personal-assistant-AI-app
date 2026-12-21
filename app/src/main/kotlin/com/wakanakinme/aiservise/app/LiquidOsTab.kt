package com.wakanakinme.aiservise.app

import android.content.Intent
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.GameSpaceManager
import com.wakanakinme.aiservise.launcher.IosIconRenderer
import com.wakanakinme.aiservise.launcher.IosLauncherManager
import com.wakanakinme.aiservise.launcher.LauncherAppEntry
import com.wakanakinme.aiservise.launcher.LiquidOsSystemEngine
import com.wakanakinme.aiservise.launcher.LiquidOsTileCustomizerDialog
import com.wakanakinme.aiservise.launcher.LiquidShadeActivity
import com.wakanakinme.aiservise.launcher.OriginAdaptiveColors
import com.wakanakinme.aiservise.launcher.OriginGlowCard
import com.wakanakinme.aiservise.launcher.UltraPowerAppPickerDialog
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSliderRow
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated LiquidOS / OriginOS 7 Full Liquid Glass hub tab.
 * Gives 1-tap activation, direct Control Center / Notifications / Lock Screen shortcuts,
 * clear step-by-step usage guide, and live Status Bar / Tile customization.
 */
@Composable
fun LiquidOsTab(
    state: MainUiState,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()
    val adaptive = remember { OriginAdaptiveColors.forPreset(9) }

    var liquidActive by remember { mutableStateOf(IosLauncherManager.isLiquidOsActive(context)) }
    var isDefaultHome by remember { mutableStateOf(IosLauncherManager.isDefaultHomeLauncher(context)) }
    var batteryStyle by remember { mutableIntStateOf(prefs.liquidBatteryStyle()) }
    var showDualSim by remember { mutableStateOf(prefs.liquidShowDualSim()) }
    var showNetSpeed by remember { mutableStateOf(prefs.liquidShowNetSpeed()) }
    var hideSensitive by remember { mutableStateOf(prefs.liquidHideSensitiveMode()) }
    var globalShadeEnabled by remember { mutableStateOf(prefs.liquidGlobalShadeEnabled()) }
    var replaceSystemBar by remember { mutableStateOf(prefs.liquidReplaceSystemBar()) }
    var shadeZoneMode by remember { mutableIntStateOf(prefs.liquidShadeZoneMode()) }
    var shadeHeightDp by remember { mutableIntStateOf(prefs.liquidShadeHeightDp()) }
    var shadeShowPill by remember { mutableStateOf(prefs.liquidShadeShowPill()) }
    var tileOrder by remember { mutableStateOf(LiquidOsSystemEngine.orderedTiles(prefs)) }
    var hiddenTiles by remember { mutableStateOf(LiquidOsSystemEngine.effectiveHiddenTiles(prefs)) }
    var ultraAllowedPkgs by remember { mutableStateOf(prefs.liquidUltraPowerAllowedPkgs()) }
    var gameSpaceCount by remember { mutableIntStateOf(prefs.gameSpaceSlotPackages().size) }
    var showTileCustomizer by remember { mutableStateOf(false) }
    var showUltraPicker by remember { mutableStateOf(false) }
    var pickerApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }

    fun refreshLocal() {
        liquidActive = IosLauncherManager.isLiquidOsActive(context)
        isDefaultHome = IosLauncherManager.isDefaultHomeLauncher(context)
        batteryStyle = prefs.liquidBatteryStyle()
        showDualSim = prefs.liquidShowDualSim()
        showNetSpeed = prefs.liquidShowNetSpeed()
        hideSensitive = prefs.liquidHideSensitiveMode()
        globalShadeEnabled = prefs.liquidGlobalShadeEnabled()
        replaceSystemBar = prefs.liquidReplaceSystemBar()
        shadeZoneMode = prefs.liquidShadeZoneMode()
        shadeHeightDp = prefs.liquidShadeHeightDp()
        shadeShowPill = prefs.liquidShadeShowPill()
        tileOrder = LiquidOsSystemEngine.orderedTiles(prefs)
        hiddenTiles = LiquidOsSystemEngine.effectiveHiddenTiles(prefs)
        ultraAllowedPkgs = prefs.liquidUltraPowerAllowedPkgs()
        gameSpaceCount = prefs.gameSpaceSlotPackages().size
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshLocal()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(showUltraPicker) {
        if (showUltraPicker && pickerApps.isEmpty()) {
            pickerApps = withContext(Dispatchers.Default) {
                IosLauncherManager.loadLaunchableApps(context, IosIconRenderer.STYLE_ORIGIN_OS, 0)
            }
        }
    }

    val openLiquidQuick: (Int?, Boolean) -> Unit = { ccTab, lock ->
        if (!liquidActive) {
            IosLauncherManager.activateLiquidOs(context)
            refreshLocal()
        }
        IosLauncherManager.openPreviewLauncher(
            ctx = context,
            openControlCenterTab = ccTab,
            openLockScreen = lock,
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "liquidos_header") {
            Column {
                Text(
                    text = "LiquidOS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pusat aktivasi Full Liquid Glass: Status Bar, Control Center 25 tile, Notifikasi grup, & Layar Kunci.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1-Tap Hero Activation Card
        item(key = "liquidos_hero") {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 26.dp,
                contentPadding = 16.dp,
                glowStrength = 1.1f,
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
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "LiquidOS",
                                    tint = Color(0xFF0B0E14),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Full Liquid Glass",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = if (isDefaultHome) {
                                        "Aktif sebagai Beranda utama HP"
                                    } else if (liquidActive) {
                                        "Siap dipakai (mode pratinjau)"
                                    } else {
                                        "Tekan tombol di bawah untuk mulai"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xCCFFFFFF),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (liquidActive) Color(0xE8FFFFFF) else Color(0x28FFFFFF))
                                .border(
                                    width = 0.8.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color(0xA6FFFFFF), Color(0x26FFFFFF)),
                                    ),
                                    shape = CircleShape,
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (liquidActive) "AKTIF" else "BELUM",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (liquidActive) Color(0xFF0B0E14) else Color.White,
                            )
                        }
                    }

                    // Big 1-Tap Pearl-White CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xF0FFFFFF))
                            .clickable {
                                IosLauncherManager.activateLiquidOs(context)
                                refreshLocal()
                                onToast("LiquidOS Full Liquid Glass diaktifkan!")
                                IosLauncherManager.openPreviewLauncher(context)
                            }
                            .testTag("liquidos_activate_and_open_btn")
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (liquidActive) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF0B0E14),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (liquidActive) "Buka LiquidOS Sekarang" else "Aktifkan & Buka LiquidOS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0B0E14),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassActionPill(
                            text = if (isDefaultHome) "Home Utama ✓" else "Jadikan Home",
                            onClick = {
                                if (!liquidActive) {
                                    IosLauncherManager.activateLiquidOs(context)
                                    refreshLocal()
                                }
                                IosLauncherManager.openHomeSettings(context)
                                onToast("Pilih Wakana iOS Beranda sebagai launcher utama")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("liquidos_set_home_btn"),
                        )
                        GlassActionPill(
                            text = "Buka Pratinjau",
                            onClick = { openLiquidQuick(null, false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("liquidos_preview_btn"),
                        )
                    }
                }
            }
        }

        // System-Wide Top-Edge Pull-Down & OS Status Bar Replacement (WORKS IN ANY APP)
        item(key = "liquidos_global_pull") {
            WakanaCard {
                WakanaSectionTitle("Tarik Tepi Atas & Ganti Bar Bawaan OS")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ganti status bar atas bawaan HP dengan bar kaca LiquidOS (jam, notif, jaringan, baterai live). Ketuk atau tarik turun dari tepi atas di aplikasi mana pun untuk buka Quick Settings Android 17 Liquid Glass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                // Big direct 1-tap ON/OFF pill button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (globalShadeEnabled && replaceSystemBar && state.canDrawOverlays) {
                                Color(0xF2FFFFFF)
                            } else {
                                Color(0x28FFFFFF)
                            },
                        )
                        .border(
                            width = 0.85.dp,
                            brush = Brush.verticalGradient(listOf(Color(0x96FFFFFF), Color(0x26FFFFFF))),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable {
                            val next = !(globalShadeEnabled && replaceSystemBar)
                            if (next && !Perms.canDrawOverlays(context)) {
                                onToast("Izinkan 'Tampil di atas aplikasi lain' lalu aktifkan kembali")
                                try {
                                    context.startActivity(Perms.overlaySettings(context))
                                } catch (_: Throwable) {
                                }
                                return@clickable
                            }
                            replaceSystemBar = next
                            globalShadeEnabled = next
                            scope.launch {
                                val msg = LiquidOsSystemEngine.setReplaceSystemBarMode(context, next)
                                OverlayService.syncOrStop(context)
                                OverlayService.applyNow()
                                onToast(msg)
                            }
                        }
                        .testTag("liquidos_replace_bar_big_btn")
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (globalShadeEnabled && replaceSystemBar && state.canDrawOverlays) {
                            "Bar & Tarik Atas OS: AKTIF"
                        } else {
                            "Aktifkan Pengganti Bar OS"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (globalShadeEnabled && replaceSystemBar && state.canDrawOverlays) {
                            Color(0xFF0B0E14)
                        } else {
                            Color.White
                        },
                    )
                    Text(
                        text = if (globalShadeEnabled && replaceSystemBar && state.canDrawOverlays) "MATIKAN" else "NYALAKAN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (globalShadeEnabled && replaceSystemBar && state.canDrawOverlays) {
                            Color(0xFF0B0E14)
                        } else {
                            Color(0xE0FFFFFF)
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSwitchRow(
                    title = "Tarik Tepi Atas (Semua Aplikasi)",
                    subtitle = if (globalShadeEnabled && state.canDrawOverlays) {
                        "Aktif · tarik turun dari tepi paling atas!"
                    } else if (!state.canDrawOverlays) {
                        "Perlu izin Tampil di Atas Aplikasi Lain"
                    } else {
                        "Mati"
                    },
                    checked = globalShadeEnabled && state.canDrawOverlays,
                    onCheckedChange = { on ->
                        if (on && !Perms.canDrawOverlays(context)) {
                            onToast("Izinkan 'Tampil di atas aplikasi lain' lalu aktifkan kembali")
                            try {
                                context.startActivity(Perms.overlaySettings(context))
                            } catch (_: Throwable) {
                            }
                            return@WakanaSwitchRow
                        }
                        globalShadeEnabled = on
                        prefs.setLiquidGlobalShadeEnabled(on)
                        if (!on && replaceSystemBar) {
                            replaceSystemBar = false
                            scope.launch {
                                LiquidOsSystemEngine.setReplaceSystemBarMode(context, false)
                            }
                        }
                        OverlayService.syncOrStop(context)
                        OverlayService.applyNow()
                        onToast(
                            if (on) "Aktif! Tarik turun dari tepi paling atas layar" else "Tarik tepi atas dimatikan",
                        )
                    },
                    switchTestTag = "liquidos_global_shade_switch",
                )
                WakanaSwitchRow(
                    title = "Ganti Status Bar Bawaan OS",
                    subtitle = "Tampilkan bar kaca LiquidOS di atas + sembunyikan bar asli lewat Shizuku/Root.",
                    checked = replaceSystemBar && globalShadeEnabled && state.canDrawOverlays,
                    onCheckedChange = { on ->
                        if (on && !Perms.canDrawOverlays(context)) {
                            onToast("Izinkan 'Tampil di atas aplikasi lain' lalu aktifkan kembali")
                            try {
                                context.startActivity(Perms.overlaySettings(context))
                            } catch (_: Throwable) {
                            }
                            return@WakanaSwitchRow
                        }
                        replaceSystemBar = on
                        if (on) globalShadeEnabled = true
                        scope.launch {
                            val msg = LiquidOsSystemEngine.setReplaceSystemBarMode(context, on)
                            OverlayService.syncOrStop(context)
                            OverlayService.applyNow()
                            onToast(msg)
                        }
                    },
                    switchTestTag = "liquidos_replace_bar_switch",
                )
                if (globalShadeEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Zona Tarik Atas",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSegmented(
                        options = listOf("Kiri/Kanan", "Penuh", "Kanan"),
                        selectedIndex = shadeZoneMode,
                        onSelected = { idx ->
                            shadeZoneMode = idx
                            prefs.setLiquidShadeZoneMode(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "liquidos_shade_zone",
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (shadeZoneMode) {
                            0 -> "Kiri atas → Notifikasi · Kanan atas → Quick Settings (terpisah)"
                            1 -> "Tarik di mana saja sepanjang tepi atas → Quick Settings"
                            else -> "Area tarik ringkas di pojok kanan atas saja"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xAAFFFFFF),
                    )
                    WakanaSwitchRow(
                        title = "Tampilkan Garis Pegangan Tipis",
                        subtitle = "Garis putih halus di tepi atas agar mudah terlihat.",
                        checked = shadeShowPill,
                        onCheckedChange = { on ->
                            shadeShowPill = on
                            prefs.setLiquidShadeShowPill(on)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "liquidos_shade_pill_switch",
                    )
                    WakanaSliderRow(
                        label = "Tinggi Area Tarik",
                        value = shadeHeightDp,
                        min = 16,
                        max = 52,
                        unit = " dp",
                        onValueChange = { iv ->
                            val clamped = iv.coerceIn(16, 52)
                            shadeHeightDp = clamped
                            prefs.setLiquidShadeHeightDp(clamped)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "liquidos_shade_height_slider",
                    )
                }
            }
        }

        // Dedicated Horizontal Game Space Slot Hub
        item(key = "liquidos_game_space") {
            OriginGlowCard(
                adaptive = adaptive,
                cornerRadius = 24.dp,
                contentPadding = 16.dp,
                glowStrength = 0.95f,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xE8FFFFFF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "Game Space",
                                    tint = Color(0xFF0B0E14),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Game Space Slot",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "$gameSpaceCount game di slot · wajib horizontal · overlay otomatis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xCCFFFFFF),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xF0FFFFFF))
                            .clickable { GameSpaceManager.openGameSpace(context) }
                            .testTag("liquidos_open_game_space_btn")
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = Color(0xFF0B0E14),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buka Game Space (Horizontal)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0B0E14),
                        )
                    }
                }
            }
        }

        // Instant Direct Launchers (Opens translucent glass shade right over current screen!)
        item(key = "liquidos_quick_launch") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickJumpTile(
                    icon = Icons.Rounded.Notifications,
                    label = "Notifikasi (Kiri)",
                    onClick = { LiquidShadeActivity.launch(context, initialTab = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liquidos_open_notif_btn"),
                )
                QuickJumpTile(
                    icon = Icons.Rounded.Tune,
                    label = "Quick Settings",
                    onClick = { LiquidShadeActivity.launch(context, initialTab = 0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liquidos_open_cc_btn"),
                )
                QuickJumpTile(
                    icon = Icons.Rounded.Lock,
                    label = "Layar Kunci",
                    onClick = { LiquidShadeActivity.launch(context, initialTab = 0, openLockScreen = true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liquidos_open_lock_btn"),
                )
            }
        }

        // Clear 3-Step Visual Guide
        item(key = "liquidos_guide") {
            WakanaCard {
                WakanaSectionTitle("Bingung Pakainya? Cukup 3 Langkah")
                Spacer(modifier = Modifier.height(6.dp))
                GuideStepRow("1", "Ketuk \"Aktifkan & Buka LiquidOS\"", "Tema, Status Bar, ikon kaca, dan wallpaper langsung aktif otomatis.")
                WakanaHairline()
                GuideStepRow("2", "Kiri atas = Notif · Kanan atas = Quick Settings", "Tarik atau ketuk sisi kiri atas untuk panel Notifikasi, dan sisi kanan atas untuk Quick Settings (terpisah).")
                WakanaHairline()
                GuideStepRow("3", "Ketuk Jam / Tahan Beranda", "Ketuk widget jam besar untuk Layar Kunci, atau tahan area kosong untuk atur widget & foto.")
            }
        }

        // Live Status Bar & Control Center Quick Controls
        item(key = "liquidos_controls") {
            WakanaCard {
                WakanaSectionTitle("Pengaturan Status Bar & Control Center")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Gaya Baterai OriginOS",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSegmented(
                    options = listOf("Kapsul", "Persen", "Kompak"),
                    selectedIndex = batteryStyle,
                    onSelected = { idx ->
                        batteryStyle = idx
                        prefs.setLiquidBatteryStyle(idx)
                    },
                    testTagPrefix = "liquidos_tab_batt",
                )
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSwitchRow(
                    title = "Indikator Dual SIM",
                    subtitle = "Tampilkan status sinyal SIM 1 & SIM 2 di Status Bar atas.",
                    checked = showDualSim,
                    onCheckedChange = { on ->
                        showDualSim = on
                        prefs.setLiquidShowDualSim(on)
                    },
                    switchTestTag = "liquidos_tab_dualsim",
                )
                WakanaSwitchRow(
                    title = "Kecepatan Jaringan Live",
                    subtitle = "Pantau KB/s & MB/s real-time saat berada di LiquidOS.",
                    checked = showNetSpeed,
                    onCheckedChange = { on ->
                        showNetSpeed = on
                        prefs.setLiquidShowNetSpeed(on)
                    },
                    switchTestTag = "liquidos_tab_netspeed",
                )
                WakanaSwitchRow(
                    title = "Mode Sembunyikan Privasi",
                    subtitle = "Sembunyikan isi detail pada panel Notifikasi LiquidOS.",
                    checked = hideSensitive,
                    onCheckedChange = { on ->
                        hideSensitive = on
                        prefs.setLiquidHideSensitiveMode(on)
                    },
                    switchTestTag = "liquidos_tab_hide",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WakanaButton(
                        text = "Atur ${tileOrder.size - hiddenTiles.size}/${tileOrder.size} Tile",
                        primary = true,
                        onClick = { showTileCustomizer = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("liquidos_customize_tiles_btn"),
                    )
                    WakanaButton(
                        text = "Whitelist 60 Hz",
                        primary = false,
                        onClick = { showUltraPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("liquidos_ultra_whitelist_btn"),
                    )
                }
            }
        }

        // System Permissions Status (Layer 1 & Layer 2)
        item(key = "liquidos_perms") {
            val shizukuReady = state.shizukuState == ShizukuManager.READY
            WakanaCard {
                WakanaSectionTitle("Status Izin (Lapisan 1 & 2)")
                Spacer(modifier = Modifier.height(6.dp))
                WakanaStatusRow(
                    title = "Akses Notifikasi (Grup Notif)",
                    subtitle = if (state.notifAccess) "Aktif" else "Belum Aktif — perlu izin untuk panel grup notifikasi",
                    ready = state.notifAccess,
                    fixLabel = if (!state.notifAccess) "Izinkan" else null,
                    onFix = if (!state.notifAccess) {
                        {
                            try {
                                context.startActivity(Perms.notificationListenerSettings())
                            } catch (_: Throwable) {
                                onToast("Buka Setelan > Akses Notifikasi > Wakana Kinme")
                            }
                        }
                    } else {
                        null
                    },
                    fixTestTag = "liquidos_grant_notif_btn",
                )
                WakanaHairline()
                WakanaStatusRow(
                    title = "Shizuku (Kontrol Penuh Semua Tile)",
                    subtitle = if (shizukuReady) "Aktif — Wi-Fi, BT, Data, Pesawat, DND, DNS, ADB & 60 Hz bisa langsung ON/OFF" else "Hubungkan Shizuku agar semua tombol langsung ON/OFF tanpa buka Setelan",
                    ready = shizukuReady,
                )
                WakanaStatusRow(
                    title = "Akses Root",
                    subtitle = if (state.isRootActive) "Aktif — alternatif penuh selain Shizuku" else "Opsional",
                    ready = state.isRootActive,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Dengan Shizuku/Root aktif, tekan sekali untuk langsung ON/OFF dan tahan lama untuk buka halaman Setelan lengkapnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }
        }
    }

    if (showTileCustomizer) {
        LiquidOsTileCustomizerDialog(
            adaptive = adaptive,
            orderedTiles = tileOrder,
            hiddenTileIds = hiddenTiles,
            batteryStyle = batteryStyle,
            showNetSpeed = showNetSpeed,
            showDualSim = showDualSim,
            onChangeBatteryStyle = { idx ->
                batteryStyle = idx
                prefs.setLiquidBatteryStyle(idx)
            },
            onToggleNetSpeed = { on ->
                showNetSpeed = on
                prefs.setLiquidShowNetSpeed(on)
            },
            onToggleDualSim = { on ->
                showDualSim = on
                prefs.setLiquidShowDualSim(on)
            },
            onToggleTileVisible = { id, visible ->
                val updated = if (visible) hiddenTiles - id else hiddenTiles + id
                hiddenTiles = updated
                prefs.setLiquidHiddenTiles(updated)
                prefs.setLiquidTileOrder(tileOrder.map { it.id })
            },
            onMoveTile = { id, delta ->
                val list = tileOrder.toMutableList()
                val idx = list.indexOfFirst { it.id == id }
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx in list.indices && target != idx) {
                    val item = list.removeAt(idx)
                    list.add(target, item)
                    tileOrder = list
                    prefs.setLiquidTileOrder(list.map { it.id })
                }
            },
            onResetDefaults = {
                prefs.setLiquidTileOrder(emptyList())
                prefs.setLiquidHiddenTiles(emptySet())
                tileOrder = LiquidOsSystemEngine.orderedTiles(prefs)
                hiddenTiles = LiquidOsSystemEngine.effectiveHiddenTiles(prefs)
                onToast("Susunan tile LiquidOS direset ke bawaan")
            },
            onDismiss = { showTileCustomizer = false },
        )
    }

    if (showUltraPicker) {
        UltraPowerAppPickerDialog(
            adaptive = adaptive,
            allApps = pickerApps,
            selectedPkgs = ultraAllowedPkgs,
            onTogglePkg = { pkg, checked ->
                val updated = if (checked) ultraAllowedPkgs + pkg else ultraAllowedPkgs - pkg
                ultraAllowedPkgs = updated
                prefs.setLiquidUltraPowerAllowedPkgs(updated)
            },
            onDismiss = { showUltraPicker = false },
        )
    }
}

@Composable
private fun GlassActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x28FFFFFF))
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x96FFFFFF), Color(0x26FFFFFF)),
                ),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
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

@Composable
private fun QuickJumpTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x32FFFFFF), Color(0x16FFFFFF)),
                ),
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x8EFFFFFF), Color(0x24FFFFFF)),
                ),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xF0FFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GuideStepRow(
    step: String,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0x2EFFFFFF))
                .border(
                    width = 0.8.dp,
                    color = Color(0x78FFFFFF),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
        }
    }
}
