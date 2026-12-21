package com.wakanakinme.aiservise.app

import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.CustomImageStore
import com.wakanakinme.aiservise.launcher.DesktopLiveWallpaperDialog
import com.wakanakinme.aiservise.launcher.DesktopWallpaperState
import com.wakanakinme.aiservise.launcher.IosIconRenderer
import com.wakanakinme.aiservise.launcher.IosLauncherManager
import com.wakanakinme.aiservise.launcher.IosWidgetUpdater
import com.wakanakinme.aiservise.launcher.LauncherAppEntry
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.pro.FreeformWindowLauncher
import com.wakanakinme.aiservise.pro.ProFeaturesEngine
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSliderRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Dedicated Launcher, Recents, Icon Style, and Widget tab.
 */
@Composable
fun LauncherTab(
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "launcher_tab_header") {
            Column {
                Text(
                    text = "Launcher",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Atur Launcher Beranda iOS, Halaman Terbaru (Recents), tema, gaya ikon, wallpaper, dan widget untuk Beranda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "pro_ios_launcher") { IosLauncherAndWidgetsCard(onToast) }
    }
}

/**
 * Functional iPhone 17 / 18 Pro Max-inspired utilities adapted cleanly for Android 8-17.
 */
fun LazyListScope.proSuiteItems(
    onToast: (String) -> Unit,
) {
    item(key = "pro_suite_header") {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(
                text = "Fitur Pro iPhone 17 / 18 Pro Max",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Fitur utilitas tambahan: Action Button, timer fokus, StandBy OLED, filter malam, suara latar, baterai, senter, sensor, dan privasi papan klip.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
        }
    }

    item(key = "pro_freeform_window") { FreeformFloatingWindowCard(onToast) }
    item(key = "pro_action_button") { ActionButtonProCard() }
    item(key = "pro_live_timer") { LiveFocusTimerCard(onToast) }
    item(key = "pro_standby") { StandByModeCard() }
    item(key = "pro_night_dim_wake") { NightShiftAndWakeCard(onToast) }
    item(key = "pro_ambient_sound") { BackgroundSoundsCard() }
    item(key = "pro_charge_limit") { BatteryHealthChargeLimitCard() }
    item(key = "pro_torch_camera") { TorchProAndCameraCard() }
    item(key = "pro_level_compass") { WaterpassAndCompassCard() }
    item(key = "pro_clipboard_guard") { ClipboardPrivacyCard(onToast) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IosLauncherAndWidgetsCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()

    var homeEnabled by remember { mutableStateOf(prefs.iosLauncherHomeEnabled()) }
    var iosRecentsEnabled by remember { mutableStateOf(prefs.iosRecentsEnabled()) }
    var isDefaultHome by remember { mutableStateOf(IosLauncherManager.isDefaultHomeLauncher(context)) }
    var themeMode by remember { mutableIntStateOf(prefs.launcherThemeMode()) }
    var systemBarStyle by remember { mutableIntStateOf(prefs.launcherSystemBarStyle()) }
    var specLayout by remember { mutableIntStateOf(prefs.launcherSpecLayout()) }
    var refreshMs by remember { mutableIntStateOf(prefs.launcherRefreshIntervalMs()) }
    var iconStyle by remember { mutableIntStateOf(prefs.launcherIconStyle()) }
    var tintIdx by remember { mutableIntStateOf(prefs.launcherTintIndex()) }
    var photoAspect by remember { mutableIntStateOf(prefs.launcherPhotoAspect()) }
    var desktopMode by remember { mutableIntStateOf(prefs.launcherDesktopMode()) }
    var desktopTaskbarAlign by remember { mutableIntStateOf(prefs.launcherDesktopTaskbarAlign()) }
    var desktopFreeform by remember { mutableStateOf(prefs.launcherDesktopOpenAsFreeform()) }
    var liveWpState by remember { mutableStateOf(DesktopWallpaperState.fromPrefs(prefs)) }
    var showLiveWpDialog by remember { mutableStateOf(false) }
    var showShortcutPicker by remember { mutableStateOf(false) }
    var showLauncherGuide by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    CustomImageStore.saveWallpaperFromUri(context, uri)
                }
                if (ok) {
                    prefs.setLauncherWallpaper(6)
                    onToast("Wallpaper Launcher kustom diterapkan")
                } else {
                    onToast("Gagal memuat gambar wallpaper")
                }
            }
        }
    }

    val photoWidgetPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    CustomImageStore.saveWidgetPhotoFromUri(context, uri)
                }
                if (ok) {
                    prefs.setLauncherWidgetPhoto(true)
                    withContext(Dispatchers.IO) { IosWidgetUpdater.refreshAll(context) }
                    onToast("Foto widget diperbarui untuk Launcher & Beranda HP")
                } else {
                    onToast("Gagal memuat foto widget")
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeEnabled = prefs.iosLauncherHomeEnabled()
                iosRecentsEnabled = prefs.iosRecentsEnabled()
                isDefaultHome = IosLauncherManager.isDefaultHomeLauncher(context)
                themeMode = prefs.launcherThemeMode()
                systemBarStyle = prefs.launcherSystemBarStyle()
                specLayout = prefs.launcherSpecLayout()
                refreshMs = prefs.launcherRefreshIntervalMs()
                iconStyle = prefs.launcherIconStyle()
                tintIdx = prefs.launcherTintIndex()
                photoAspect = prefs.launcherPhotoAspect()
                desktopMode = prefs.launcherDesktopMode()
                desktopTaskbarAlign = prefs.launcherDesktopTaskbarAlign()
                desktopFreeform = prefs.launcherDesktopOpenAsFreeform()
                liveWpState = DesktopWallpaperState.fromPrefs(prefs)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    WakanaCard {
        WakanaSectionTitle("Launcher, Widget & Ikon (LiquidOS · iPhone 18 · Android 18 · Waifu)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "100% opsional & hemat daya (mengikuti Hz layar HP hingga 120–244+ Hz, telemetri otomatis berhenti saat di latar belakang, tanpa pengaruh ke layanan inti Wakana).",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )

        WakanaSwitchRow(
            title = "Aktifkan Launcher Beranda iOS (Opsional)",
            subtitle = when {
                isDefaultHome -> "Sedang menjadi launcher Beranda utama HP Anda."
                homeEnabled -> "Opsi Beranda aktif. Ketuk Pilih Launcher HP jika ingin menjadikannya default."
                else -> "Mati · tombol Home tetap memakai launcher bawaan HP seperti biasa."
            },
            checked = homeEnabled,
            onCheckedChange = { on ->
                homeEnabled = on
                IosLauncherManager.setHomeLauncherEnabled(context, on)
                if (on) {
                    IosLauncherManager.openHomeSettings(context)
                    onToast("Pilih Wakana (iOS) bila ingin menjadikannya Beranda utama")
                } else {
                    isDefaultHome = IosLauncherManager.isDefaultHomeLauncher(context)
                    onToast("Opsi Launcher Beranda iOS dimatikan")
                }
            },
            switchTestTag = "pro_ios_launcher_home_switch",
        )

        WakanaSwitchRow(
            title = "Halaman Terbaru (Recents) ala iPhone",
            subtitle = "Ganti tampilan Terbaru di tombol Aksesibilitas / Bola / Launcher menjadi kartu geser horizontal seperti iPhone.",
            checked = iosRecentsEnabled,
            onCheckedChange = { on ->
                iosRecentsEnabled = on
                prefs.setIosRecentsEnabled(on)
                onToast(if (on) "Halaman Terbaru ala iPhone aktif" else "Tombol Terbaru memakai tampilan bawaan Android")
            },
            switchTestTag = "pro_ios_recents_switch",
        )

        Spacer(modifier = Modifier.height(6.dp))
        WakanaButton(
            text = "Buka Pratinjau Launcher iOS",
            primary = true,
            onClick = { IosLauncherManager.openPreviewLauncher(context) },
            modifier = Modifier.testTag("pro_ios_launcher_preview_button"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Ganti Wallpaper Launcher dari Galeri",
            primary = false,
            onClick = {
                wallpaperPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            modifier = Modifier.testTag("pro_ios_pick_wallpaper_button"),
        )
        if (homeEnabled && !isDefaultHome) {
            Spacer(modifier = Modifier.height(8.dp))
            WakanaButton(
                text = "Pilih Launcher Utama di Pengaturan HP",
                primary = false,
                onClick = { IosLauncherManager.openHomeSettings(context) },
                modifier = Modifier.testTag("pro_ios_launcher_choose_button"),
            )
        }

        WakanaHairline()
        Text(
            text = "Mode DeX / Desktop Horizontal (ala Samsung DeX / Windows 11)",
            style = MaterialTheme.typography.titleSmall,
            color = WakanaPalette.White,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tata letak ikon, taskbar, widget & live wallpaper DeX terpisah dari Mode HP. Aktif/nonaktif cukup tekan tombol DeX di Beranda Launcher dan tombol Mode HP di taskbar DeX.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        WakanaSwitchRow(
            title = "Mode DeX Aktif",
            subtitle = if (desktopMode == 1) {
                "Saat ini Launcher berada di Mode DeX (Horizontal)."
            } else {
                "Saat ini Launcher berada di Mode HP (Berdiri)."
            },
            checked = desktopMode == 1,
            onCheckedChange = { on ->
                desktopMode = if (on) 1 else 0
                prefs.setLauncherDexModeEnabled(on)
                OverlayService.applyNow()
                onToast(if (on) "Mode DeX diaktifkan (Dynamic Island disembunyikan)" else "Kembali ke Mode HP (Dynamic Island aktif)")
            },
            switchTestTag = "pro_desktop_mode_switch",
        )
        Spacer(modifier = Modifier.height(6.dp))
        WakanaButton(
            text = if (liveWpState.enabled && liveWpState.folderUri.isNotBlank()) {
                "Live Wallpaper Folder: ${liveWpState.folderName.ifBlank { "Aktif" }} (Hemat)"
            } else {
                "Atur Live Wallpaper Folder (Hemat RAM/CPU/Baterai)"
            },
            primary = false,
            onClick = { showLiveWpDialog = true },
            modifier = Modifier.testTag("pro_desktop_live_wp_btn"),
        )
        WakanaSwitchRow(
            title = "Buka aplikasi sebagai jendela Freeform",
            subtitle = "Default di Mode Desktop: ikon & taskbar membuka jendela mengambang ala Windows/DeX.",
            checked = desktopFreeform,
            onCheckedChange = { on ->
                desktopFreeform = on
                prefs.setLauncherDesktopOpenAsFreeform(on)
            },
            switchTestTag = "pro_desktop_freeform_switch",
        )
        Text(
            text = "Posisi Ikon Taskbar Desktop",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(6.dp))
        WakanaSegmented(
            options = listOf("Tengah (Win 11)", "Kiri (DeX)"),
            selectedIndex = desktopTaskbarAlign,
            onSelected = { idx ->
                desktopTaskbarAlign = idx
                prefs.setLauncherDesktopTaskbarAlign(idx)
            },
            testTagPrefix = "pro_desktop_taskbar_align",
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Reset Tata Letak Desktop Saja",
            primary = false,
            onClick = {
                prefs.resetLauncherDesktopLayout()
                onToast("Tata letak Desktop direset (mode berdiri tidak berubah)")
            },
            modifier = Modifier.testTag("pro_desktop_reset_layout_btn"),
        )

        if (showLiveWpDialog) {
            DesktopLiveWallpaperDialog(
                state = liveWpState,
                mediaCount = null,
                ecoPauseReason = null,
                onStateChanged = { liveWpState = it },
                onRefreshFolder = {},
                onDismiss = { showLiveWpDialog = false },
            )
        }

        WakanaHairline()
        Text(
            text = "Tema Launcher (iPhone 18 · Android 17/18 · Waifu · OriginOS 7 / LiquidOS)",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaSegmented(
            options = IosLauncherManager.THEME_LABELS,
            selectedIndex = themeMode,
            onSelected = { idx ->
                themeMode = idx
                prefs.setLauncherThemeMode(idx)
                systemBarStyle = idx
                prefs.setLauncherSystemBarStyle(idx)
                when (idx) {
                    1 -> {
                        if (prefs.launcherWallpaper() !in listOf(6, 7)) {
                            prefs.setLauncherWallpaper(7)
                        }
                    }
                    2 -> {
                        if (prefs.launcherWallpaper() !in listOf(5, 6, 8)) {
                            prefs.setLauncherWallpaper(8)
                        }
                    }
                    else -> Unit
                }
            },
            testTagPrefix = "pro_ios_theme",
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Gaya Icon Bar Sistem di Launcher",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 2,
        ) {
            IosLauncherManager.SYSTEM_BAR_LABELS.forEachIndexed { idx, label ->
                val selected = idx == systemBarStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color(0x1EFFFFFF))
                        .border(1.dp, if (selected) WakanaPalette.White else WakanaPalette.Line, RoundedCornerShape(14.dp))
                        .clickable {
                            systemBarStyle = idx
                            prefs.setLauncherSystemBarStyle(idx)
                        }
                        .testTag("pro_ios_sys_bar_$idx")
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                        maxLines = 1,
                    )
                }
            }
        }

        WakanaHairline()
        Text(
            text = "Gaya Ikon Aplikasi (Opsional)",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            IosIconRenderer.STYLE_LABELS.forEachIndexed { idx, label ->
                val selected = idx == iconStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color(0x1EFFFFFF))
                        .border(1.dp, if (selected) WakanaPalette.White else WakanaPalette.Line, RoundedCornerShape(14.dp))
                        .clickable {
                            iconStyle = idx
                            prefs.setLauncherIconStyle(idx)
                        }
                        .testTag("pro_ios_icon_style_$idx")
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                        maxLines = 1,
                    )
                }
            }
        }

        if (iconStyle == IosIconRenderer.STYLE_TINTED_GLASS) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Warna Tinted Glass: ${IosIconRenderer.TINT_LABELS[tintIdx.coerceIn(0, IosIconRenderer.TINT_LABELS.lastIndex)]}",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IosIconRenderer.TINT_COLORS.forEachIndexed { idx, argb ->
                    val selected = idx == tintIdx
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) WakanaPalette.White else Color(0x44FFFFFF),
                                shape = CircleShape,
                            )
                            .clickable {
                                tintIdx = idx
                                prefs.setLauncherTintIndex(idx)
                            },
                    )
                }
            }
        }

        WakanaHairline()
        Text(
            text = "Tata Letak Widget Info Spesifikasi & Interval Muat Ulang",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaSegmented(
            options = IosLauncherManager.SPEC_LAYOUT_LABELS,
            selectedIndex = specLayout,
            onSelected = { idx ->
                specLayout = idx
                prefs.setLauncherSpecLayout(idx)
            },
            testTagPrefix = "pro_ios_spec_layout",
        )
        Spacer(modifier = Modifier.height(8.dp))
        val refreshChoices = listOf(2000, 2500, 3000, 4000)
        val refreshLabels = listOf("2.0d", "2.5d", "3.0d", "4.0d")
        WakanaSegmented(
            options = refreshLabels,
            selectedIndex = refreshChoices.indexOfFirst { it >= refreshMs }.let { if (it >= 0) it else 1 },
            onSelected = { idx ->
                refreshMs = refreshChoices[idx]
                prefs.setLauncherRefreshIntervalMs(refreshMs)
            },
            testTagPrefix = "pro_ios_refresh_ms",
        )

        WakanaHairline()
        Text(
            text = "Pasang Widget ke Beranda HP Biasa (Tanpa Ganti Launcher)",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Info Spek 4×4",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinSpecs4x4Widget(context)
                    onToast(
                        if (ok) "Konfirmasi widget Info Spek 4×4 di layar Beranda" else "Tahan Beranda HP > Widget > Wakana Spek 4×4",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_specs_4x4"),
            )
            WakanaButton(
                text = "Info Spek Panjang",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinSpecsWideWidget(context)
                    onToast(
                        if (ok) "Konfirmasi widget Info Spek Panjang di layar Beranda" else "Tahan Beranda HP > Widget > Wakana Spek Panjang",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_specs_wide"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Android 17/18",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinAndroid18Widget(context)
                    onToast(
                        if (ok) "Konfirmasi widget Android 17/18 di layar Beranda" else "Tahan Beranda HP > Widget > Wakana Android 18",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_android18"),
            )
            WakanaButton(
                text = "Waifu Companion",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinWaifuWidget(context)
                    onToast(
                        if (ok) "Konfirmasi widget Waifu Companion di layar Beranda" else "Tahan Beranda HP > Widget > Wakana Waifu",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_waifu"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Pasang Widget Jam & FPS (iOS)",
            primary = false,
            onClick = {
                val ok = IosLauncherManager.requestPinClockWidget(context)
                onToast(
                    if (ok) {
                        "Konfirmasi penambahan widget di layar Beranda Anda"
                    } else {
                        "Tambahkan widget 'Wakana Jam & FPS (iOS)' dengan menekan lama layar Beranda HP > Widget"
                    },
                )
            },
            modifier = Modifier.testTag("pro_ios_pin_clock_widget_button"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Pasang Widget Kontrol Cepat & RAM (iOS)",
            primary = false,
            onClick = {
                val ok = IosLauncherManager.requestPinControlWidget(context)
                onToast(
                    if (ok) {
                        "Konfirmasi penambahan widget di layar Beranda Anda"
                    } else {
                        "Tambahkan widget 'Wakana Kontrol Cepat (iOS)' dengan menekan lama layar Beranda HP > Widget"
                    },
                )
            },
            modifier = Modifier.testTag("pro_ios_pin_ctrl_widget_button"),
        )
        WakanaHairline()
        Text(
            text = "Widget Foto Liquid Glass (4×4 · 6×4 · 4×6)",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Pilih Foto Widget dari Galeri",
            primary = false,
            onClick = {
                photoWidgetPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            modifier = Modifier.testTag("pro_ios_pick_photo_widget_button"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaSegmented(
            options = IosLauncherManager.PHOTO_ASPECT_LABELS,
            selectedIndex = photoAspect,
            onSelected = { idx ->
                photoAspect = idx
                prefs.setLauncherPhotoAspect(idx)
                prefs.setLauncherWidgetPhoto(true)
            },
            testTagPrefix = "pro_ios_photo_aspect",
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Foto 4×4",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinPhoto4x4Widget(context)
                    onToast(
                        if (ok) "Konfirmasi penambahan widget Foto 4×4" else "Tahan Beranda HP > Widget > Wakana Foto 4×4",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_photo_4x4"),
            )
            WakanaButton(
                text = "Foto 6×4",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinPhoto6x4Widget(context)
                    onToast(
                        if (ok) "Konfirmasi penambahan widget Foto 6×4" else "Tahan Beranda HP > Widget > Wakana Foto 6×4",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_photo_6x4"),
            )
            WakanaButton(
                text = "Foto 4×6",
                primary = false,
                onClick = {
                    val ok = IosLauncherManager.requestPinPhoto4x6Widget(context)
                    onToast(
                        if (ok) "Konfirmasi penambahan widget Foto 4×6" else "Tahan Beranda HP > Widget > Wakana Foto 4×6",
                    )
                },
                modifier = Modifier.weight(1f).testTag("pro_ios_pin_photo_4x6"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Pasang Ikon Aplikasi Gaya iPhone ke Beranda",
            primary = false,
            onClick = { showShortcutPicker = true },
            modifier = Modifier.testTag("pro_ios_pin_shortcut_button"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        WakanaButton(
            text = "Panduan Step-by-Step Aktivasi & Halaman Baru",
            primary = false,
            onClick = { showLauncherGuide = true },
            modifier = Modifier.testTag("pro_ios_launcher_guide_button"),
        )
    }

    if (showLauncherGuide) {
        AlertDialog(
            onDismissRequest = { showLauncherGuide = false },
            containerColor = Color(0xF50E121A),
            title = {
                Text(
                    text = "Panduan Launcher, Halaman Baru & Widget",
                    color = WakanaPalette.White,
                )
            },
            text = {
                Text(
                    text = "A. Cara Aktifkan Launcher (Android 17/18 · iPhone 18 · Waifu):\n" +
                        "1. Ketuk 'Buka Pratinjau Launcher iOS' untuk mencoba tanpa mengubah Beranda HP.\n" +
                        "2. Untuk menjadikan Launcher Utama, nyalakan saklar 'Aktifkan Launcher Beranda iOS (Opsional)' lalu pilih 'Wakana iOS Beranda'.\n" +
                        "3. Halaman Beranda depan menampilkan Widget & aplikasi pilihanmu saja; geser ke halaman kanan ('Semua Aplikasi') untuk melihat seluruh aplikasi dan tahan ikon untuk menaruhnya di Beranda.\n" +
                        "4. Tahan area kosong atau tahan Widget untuk mengatur posisi bebas (geser atas/bawah maupun pindah antar halaman Launcher) serta pilih wilayah Cuaca (Jakarta, Cakung, Jaktim, Jaksel, Pangandaran, dll + Atami Jepang).\n" +
                        "5. Nyalakan 'Halaman Terbaru (Recents) ala iPhone' agar gestur Aksesibilitas / Bola membuka pengalih kartu bertumpuk (bisa Kunci aplikasi, Split 2 Apk, dan Bersihkan).\n\n" +
                        "B. Cara Pasang Widget & Ikon Tanpa Ganti Launcher:\n" +
                        "1. Biarkan saklar Launcher dalam keadaan Mati.\n" +
                        "2. Pilih Gaya Ikon (Asli HP / Squircle / Dark Glass / Tinted / Android 18 / Waifu).\n" +
                        "3. Pasang Widget Info Spek (4×4 atau Panjang), Cuaca Indonesia & Atami Jepang, Android 17/18, Waifu Companion, Foto 4×4/6×4/4×6, Jam, atau Kontrol Cepat langsung dari kartu ini atau menu Widget Beranda HP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Silver,
                )
            },
            confirmButton = {
                TextButton(onClick = { showLauncherGuide = false }) {
                    Text("Mengerti", color = WakanaPalette.White)
                }
            },
        )
    }

    if (showShortcutPicker) {
        StyledShortcutAppPickerDialog(
            iconStyle = iconStyle,
            tintIdx = tintIdx,
            onSelectApp = { app ->
                showShortcutPicker = false
                val ok = IosLauncherManager.pinStyledAppShortcut(
                    context,
                    app.packageName,
                    iconStyle,
                    tintIdx,
                )
                onToast(
                    if (ok) {
                        "Konfirmasi pemasangan ikon ${app.label} di layar Beranda"
                    } else {
                        "Launcher bawaan HP ini belum mendukung semat ikon otomatis"
                    },
                )
            },
            onDismiss = { showShortcutPicker = false },
        )
    }
}

@Composable
private fun StyledShortcutAppPickerDialog(
    iconStyle: Int,
    tintIdx: Int,
    onSelectApp: (LauncherAppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val effectiveStyle = if (iconStyle == IosIconRenderer.STYLE_ORIGINAL) {
        IosIconRenderer.STYLE_SQUIRCLE
    } else {
        iconStyle
    }
    var apps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(effectiveStyle, tintIdx) {
        loading = true
        apps = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, effectiveStyle, tintIdx)
        }
        loading = false
    }

    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF50E121A),
        title = {
            Text(
                text = "Pilih Aplikasi untuk Ikon iOS",
                color = WakanaPalette.White,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Cari aplikasi…") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (loading) {
                    Text(
                        text = "Memuat daftar aplikasi…",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x16FFFFFF))
                                    .clickable { onSelectApp(app) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WakanaPalette.White,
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
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = WakanaPalette.White)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionButtonProCard() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var actionType by remember { mutableIntStateOf(prefs.actionButtonType()) }
    var shakeEnabled by remember { mutableStateOf(prefs.shakeActionEnabled()) }

    WakanaCard {
        WakanaSectionTitle("1. Action Button & Goyangkan HP")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Pilih fungsi utama Action Button di Dynamic Island atau picu cepat dengan menggoyangkan perangkat.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProFeaturesEngine.ACTION_LABELS.forEachIndexed { idx, label ->
                val selected = actionType == idx
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color(0x18FFFFFF))
                        .border(1.dp, if (selected) WakanaPalette.White else WakanaPalette.Line, RoundedCornerShape(14.dp))
                        .clickable {
                            actionType = idx
                            prefs.setActionButtonType(idx)
                        }
                        .testTag("pro_action_chip_$idx")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = "Jalankan: ${ProFeaturesEngine.ACTION_LABELS[actionType]}",
            primary = true,
            onClick = { ProFeaturesEngine.executeActionButton(context) },
            modifier = Modifier.testTag("pro_action_run_button"),
        )
        WakanaHairline()
        WakanaSwitchRow(
            title = "2. Goyangkan HP (Shake Action)",
            subtitle = "Goyangkan ponsel cukup kuat untuk menjalankan aksi di atas secara instan.",
            checked = shakeEnabled,
            onCheckedChange = { on ->
                shakeEnabled = on
                prefs.setShakeActionEnabled(on)
                OverlayService.syncOrStop(context)
                OverlayService.applyNow()
            },
            switchTestTag = "pro_shake_switch",
        )
    }
}

@Composable
private fun LiveFocusTimerCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var minutes by remember { mutableIntStateOf(prefs.focusTimerMinutes()) }
    var running by remember { mutableStateOf(ProFeaturesEngine.isTimerRunning()) }
    var remainingSec by remember { mutableIntStateOf(ProFeaturesEngine.remainingTimerSeconds()) }

    DisposableEffect(Unit) {
        val listener = Runnable {
            running = ProFeaturesEngine.isTimerRunning()
            remainingSec = ProFeaturesEngine.remainingTimerSeconds()
        }
        ProFeaturesEngine.addListener(listener)
        onDispose { ProFeaturesEngine.removeListener(listener) }
    }

    val presets = listOf(5, 15, 25, 45)
    WakanaCard {
        WakanaSectionTitle("3. Live Activity Timer Fokus (Dynamic Island)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (running) {
                String.format(Locale.US, "Berjalan: %02d:%02d tersisa di Dynamic Island", remainingSec / 60, remainingSec % 60)
            } else {
                "Menampilkan hitung mundur langsung di Dynamic Island & StandBy Mode dengan getar penanda saat selesai."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (running) Color(0xFFFFD666) else WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        WakanaSegmented(
            options = presets.map { "${it}m" },
            selectedIndex = presets.indexOf(minutes).let { if (it >= 0) it else 2 },
            onSelected = { idx ->
                minutes = presets[idx]
                prefs.setFocusTimerMinutes(minutes)
            },
            testTagPrefix = "pro_timer_preset",
        )
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = if (running) "Hentikan Timer Fokus" else "Mulai Timer ${minutes} Menit",
            primary = !running,
            onClick = {
                if (running) {
                    ProFeaturesEngine.stopFocusTimer()
                    onToast("Timer Fokus dihentikan")
                } else {
                    ProFeaturesEngine.startFocusTimer(context, minutes)
                    onToast("Timer ${minutes}m tampil di Dynamic Island")
                }
            },
            modifier = Modifier.testTag("pro_timer_toggle_button"),
        )
    }
}

@Composable
private fun StandByModeCard() {
    val context = LocalContext.current
    WakanaCard {
        WakanaSectionTitle("4. Mode StandBy OLED (Jam Meja Malam)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tampilan jam digital layar penuh hitam OLED pekat saat ponsel ditaruh di meja, lengkap dengan mode merah malam, watt pengisian, suhu, dan FPS.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = "Buka Mode StandBy",
            primary = true,
            onClick = { ProFeaturesEngine.launchStandBy(context) },
            modifier = Modifier.testTag("pro_standby_open_button"),
        )
    }
}

@Composable
private fun NightShiftAndWakeCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var nightShift by remember { mutableStateOf(prefs.nightShiftEnabled()) }
    var warmth by remember { mutableIntStateOf(prefs.nightShiftWarmth()) }
    var extraDim by remember { mutableIntStateOf(prefs.extraDimLevel()) }
    var keepAwake by remember { mutableStateOf(prefs.keepAwakeEnabled()) }

    fun ensureOverlayAndSync() {
        if (!Perms.canDrawOverlays(context)) {
            Toast.makeText(context, "Izinkan tampilan di atas aplikasi lain untuk filter layar.", Toast.LENGTH_LONG).show()
            Perms.launch(context, Perms.overlaySettings(context))
            return
        }
        OverlayService.syncOrStop(context)
        OverlayService.applyNow()
    }

    WakanaCard {
        WakanaSectionTitle("5. Night Shift, Redup Ekstra & 6. Tetap Menyala")
        Spacer(modifier = Modifier.height(4.dp))
        WakanaSwitchRow(
            title = "Night Shift (Cahaya Hangat)",
            subtitle = "Mengurangi cahaya biru di malam hari tanpa akses root.",
            checked = nightShift,
            onCheckedChange = { on ->
                nightShift = on
                prefs.setNightShiftEnabled(on)
                ensureOverlayAndSync()
            },
            switchTestTag = "pro_night_shift_switch",
        )
        WakanaSliderRow(
            label = "Kehangatan",
            value = warmth,
            min = 10,
            max = 100,
            unit = "%",
            onValueChange = {
                warmth = it
                prefs.setNightShiftWarmth(it)
                if (nightShift) OverlayService.applyNow()
            },
            sliderTestTag = "pro_night_warmth_slider",
        )
        WakanaSliderRow(
            label = "Redup Ekstra",
            value = extraDim,
            min = 0,
            max = 60,
            unit = "%",
            onValueChange = {
                extraDim = it
                prefs.setExtraDimLevel(it)
                ensureOverlayAndSync()
            },
            sliderTestTag = "pro_extra_dim_slider",
        )
        WakanaHairline()
        WakanaSwitchRow(
            title = "Layar Tetap Menyala (Always Awake)",
            subtitle = "Mencegah layar mati otomatis saat memantau FPS, membaca, atau bermain game.",
            checked = keepAwake,
            onCheckedChange = { on ->
                keepAwake = on
                prefs.setKeepAwakeEnabled(on)
                ensureOverlayAndSync()
                onToast(if (on) "Layar dijaga tetap menyala" else "Pengatur waktu layar kembali normal")
            },
            switchTestTag = "pro_keep_awake_switch",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundSoundsCard() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var activeType by remember { mutableIntStateOf(ProFeaturesEngine.ambientPlayingType) }
    var vol by remember { mutableIntStateOf(prefs.ambientSoundVol()) }

    DisposableEffect(Unit) {
        val l = Runnable { activeType = ProFeaturesEngine.ambientPlayingType }
        ProFeaturesEngine.addListener(l)
        onDispose { ProFeaturesEngine.removeListener(l) }
    }

    WakanaCard {
        WakanaSectionTitle("7. Background Sounds (Suara Latar Fokus)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Suara latar sintetis 100% offline bergaya iOS untuk fokus, relaksasi, atau tidur.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProFeaturesEngine.AMBIENT_LABELS.forEachIndexed { idx, label ->
                val selected = activeType == idx
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color(0x18FFFFFF))
                        .border(1.dp, if (selected) WakanaPalette.White else WakanaPalette.Line, RoundedCornerShape(14.dp))
                        .clickable {
                            activeType = idx
                            ProFeaturesEngine.setAmbientSound(context, idx, vol)
                        }
                        .testTag("pro_ambient_chip_$idx")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        WakanaSliderRow(
            label = "Volume",
            value = vol,
            min = 10,
            max = 100,
            unit = "%",
            onValueChange = {
                vol = it
                prefs.setAmbientSoundVol(it)
            },
            sliderTestTag = "pro_ambient_vol_slider",
        )
    }
}

@Composable
private fun BatteryHealthChargeLimitCard() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var limitOn by remember { mutableStateOf(prefs.chargeLimitEnabled()) }
    var limitPct by remember { mutableIntStateOf(prefs.chargeLimitPct()) }
    var battHealthText by remember { mutableStateOf("Memeriksa kesehatan baterai...") }

    DisposableEffect(Unit) {
        val br = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent?) {
                if (i == null) return
                val mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                val health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "Baik"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Panas berlebih"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "Lemah"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tegangan tinggi"
                    else -> "Normal"
                }
                val vStr = if (mv > 0) String.format(Locale.US, "%.2fV", mv / 1000f) else "–"
                battHealthText = String.format(Locale.US, "Kondisi: %s · Tegangan %s · Suhu %.1f°C", health, vStr, temp)
            }
        }
        try {
            val st = ContextCompat.registerReceiver(context, br, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED)
            if (st != null) br.onReceive(context, st)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                context.unregisterReceiver(br)
            } catch (_: Throwable) {
            }
        }
    }

    WakanaCard {
        WakanaSectionTitle("8. Batas Pengisian Daya & Kesehatan Baterai")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = battHealthText,
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Silver,
        )
        WakanaSwitchRow(
            title = "Alarm batas cas (${limitPct}%)",
            subtitle = "Kirim notifikasi & getaran saat baterai mencapai target agar umur baterai awet seperti iPhone Pro Max.",
            checked = limitOn,
            onCheckedChange = {
                limitOn = it
                prefs.setChargeLimitEnabled(it)
            },
            switchTestTag = "pro_charge_limit_switch",
        )
        WakanaSliderRow(
            label = "Target cas",
            value = limitPct,
            min = 70,
            max = 95,
            unit = "%",
            onValueChange = {
                limitPct = it
                prefs.setChargeLimitPct(it)
            },
            sliderTestTag = "pro_charge_limit_slider",
        )
    }
}

@Composable
private fun TorchProAndCameraCard() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var strength by remember { mutableIntStateOf(prefs.torchStrengthPct()) }
    var torchOn by remember { mutableStateOf(ProFeaturesEngine.torchOn) }
    var sosOn by remember { mutableStateOf(ProFeaturesEngine.torchSosRunning) }

    DisposableEffect(Unit) {
        val l = Runnable {
            torchOn = ProFeaturesEngine.torchOn
            sosOn = ProFeaturesEngine.torchSosRunning
        }
        ProFeaturesEngine.addListener(l)
        onDispose { ProFeaturesEngine.removeListener(l) }
    }

    WakanaCard {
        WakanaSectionTitle("9. Kontrol Senter Pro, SOS & 10. Kamera Cepat")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (Build.VERSION.SDK_INT >= 33) {
                "Atur intensitas kecerahan senter, nyalakan sinyal darurat SOS, atau buka kamera foto/video seketika."
            } else {
                "Nyalakan senter, sinyal kedip darurat SOS, atau buka kamera foto/video seketika."
            },
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        if (Build.VERSION.SDK_INT >= 33) {
            Spacer(modifier = Modifier.height(6.dp))
            WakanaSliderRow(
                label = "Terang senter",
                value = strength,
                min = 20,
                max = 100,
                unit = "%",
                onValueChange = {
                    strength = it
                    ProFeaturesEngine.setTorchStrength(context, it)
                },
                sliderTestTag = "pro_torch_strength_slider",
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = if (torchOn && !sosOn) "Matikan Senter" else "Senter",
                primary = torchOn && !sosOn,
                onClick = { ProFeaturesEngine.toggleTorch(context, strength) },
                modifier = Modifier.weight(1f).testTag("pro_torch_toggle_button"),
            )
            WakanaButton(
                text = if (sosOn) "Stop SOS" else "Kedip SOS",
                primary = sosOn,
                onClick = { ProFeaturesEngine.toggleSos(context) },
                modifier = Modifier.weight(1f).testTag("pro_torch_sos_button"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Kamera Foto",
                primary = false,
                onClick = { ProFeaturesEngine.launchCamera(context, video = false) },
                modifier = Modifier.weight(1f).testTag("pro_camera_photo_button"),
            )
            WakanaButton(
                text = "Kamera Video",
                primary = false,
                onClick = { ProFeaturesEngine.launchCamera(context, video = true) },
                modifier = Modifier.weight(1f).testTag("pro_camera_video_button"),
            )
        }
    }
}

@Composable
private fun WaterpassAndCompassCard() {
    val context = LocalContext.current
    var active by remember { mutableStateOf(false) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var azimuthDeg by remember { mutableIntStateOf(0) }
    var wasLevel by remember { mutableStateOf(false) }

    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val g = FloatArray(3)
        val m = FloatArray(3)
        var hasG = false
        var hasM = false
        val rot = FloatArray(9)
        val orient = FloatArray(3)

        val l = object : SensorEventListener {
            override fun onSensorChanged(ev: SensorEvent) {
                if (ev.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    System.arraycopy(ev.values, 0, g, 0, 3)
                    hasG = true
                    val norm = sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]).coerceAtLeast(0.01f)
                    rollDeg = Math.toDegrees(atan2(g[0].toDouble(), g[2].toDouble())).toFloat()
                    pitchDeg = Math.toDegrees(atan2(g[1].toDouble(), norm.toDouble())).toFloat()
                    val isLevel = abs(rollDeg) < 1.2f && abs(pitchDeg) < 1.2f
                    if (isLevel && !wasLevel) ProFeaturesEngine.vibrateTick(context)
                    wasLevel = isLevel
                } else if (ev.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    System.arraycopy(ev.values, 0, m, 0, 3)
                    hasM = true
                }
                if (hasG && hasM && SensorManager.getRotationMatrix(rot, null, g, m)) {
                    SensorManager.getOrientation(rot, orient)
                    val deg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).roundToInt()
                    azimuthDeg = deg
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (accel != null) sm.registerListener(l, accel, SensorManager.SENSOR_DELAY_UI)
        if (mag != null) sm.registerListener(l, mag, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(l) }
    }

    val cardinal = when {
        azimuthDeg < 23 || azimuthDeg >= 338 -> "U"
        azimuthDeg < 68 -> "TL"
        azimuthDeg < 113 -> "T"
        azimuthDeg < 158 -> "TG"
        azimuthDeg < 203 -> "S"
        azimuthDeg < 248 -> "BD"
        azimuthDeg < 293 -> "B"
        else -> "BL"
    }

    WakanaCard {
        WakanaSectionTitle("11. Waterpass Level & Kompas (Sensor Asli)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Mengukur kemiringan bidang (0,0° rata dengan getar) dan arah kompas langsung dari sensor percepatan & magnet perangkat.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        if (active) {
            Spacer(modifier = Modifier.height(12.dp))
            val isFlat = abs(rollDeg) < 1.5f && abs(pitchDeg) < 1.5f
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Canvas(modifier = Modifier.size(72.dp)) {
                    val rad = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = if (isFlat) Color(0xFF66EE99) else Color(0x55FFFFFF),
                        radius = rad - 2f,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = Color(0x44FFFFFF),
                        radius = rad * 0.25f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    val dx = (-rollDeg / 35f).coerceIn(-1f, 1f) * (rad * 0.65f)
                    val dy = (pitchDeg / 35f).coerceIn(-1f, 1f) * (rad * 0.65f)
                    drawCircle(
                        color = if (isFlat) Color(0xFF66EE99) else WakanaPalette.White,
                        radius = 7.dp.toPx(),
                        center = Offset(center.x + dx, center.y + dy),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFlat) "Rata Sempurna (0°)" else String.format(Locale.US, "Miring X %.1f° · Y %.1f°", rollDeg, pitchDeg),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFlat) Color(0xFF66EE99) else WakanaPalette.White,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Kompas: $azimuthDeg° ($cardinal)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WakanaPalette.Silver,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = if (active) "Tutup Sensor Level & Kompas" else "Aktifkan Sensor Level & Kompas",
            primary = !active,
            onClick = { active = !active },
            modifier = Modifier.testTag("pro_level_compass_button"),
        )
    }
}

@Composable
private fun ClipboardPrivacyCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var autoClear by remember { mutableStateOf(prefs.autoClearClipEnabled()) }

    WakanaCard {
        WakanaSectionTitle("Privasi Papan Klip (Clipboard Guard)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Hapus riwayat teks salinan sensitif seperti kata sandi atau PIN dalam satu ketukan seperti perlindungan papan klip iOS.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = "Bersihkan Papan Klip Sekarang",
            primary = false,
            onClick = {
                ProFeaturesEngine.clearClipboard(context, silent = true)
                onToast("Papan klip dikosongkan")
            },
            modifier = Modifier.testTag("pro_clear_clipboard_button"),
        )
        WakanaSwitchRow(
            title = "Auto-hapus setelah 60 detik",
            subtitle = "Jadwalkan pembersihan otomatis papan klip tiap kali diaktifkan.",
            checked = autoClear,
            onCheckedChange = { on ->
                autoClear = on
                prefs.setAutoClearClipEnabled(on)
                if (on) {
                    ProFeaturesEngine.scheduleAutoClearClipboard(context)
                    onToast("Papan klip akan dibersihkan dalam 60 detik")
                }
            },
            switchTestTag = "pro_auto_clear_clip_switch",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeformFloatingWindowCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }

    var preset by remember { mutableIntStateOf(prefs.freeformPreset()) }
    var customWDp by remember { mutableIntStateOf(prefs.freeformWidthDp()) }
    var customHDp by remember { mutableIntStateOf(prefs.freeformHeightDp()) }
    var customWText by remember { mutableStateOf(customWDp.toString()) }
    var customHText by remember { mutableStateOf(customHDp.toString()) }
    var anchor by remember { mutableIntStateOf(prefs.freeformAnchor()) }
    var multiTask by remember { mutableStateOf(prefs.freeformMultipleTask()) }
    var autoOrient by remember { mutableStateOf(prefs.freeformAutoOrient()) }
    var forceAllHorizontal by remember { mutableStateOf(prefs.freeformForceAllHorizontal()) }
    var controlBarEnabled by remember { mutableStateOf(prefs.freeformControlBarEnabled()) }
    var freeformReady by remember { mutableStateOf(FreeformWindowLauncher.isSystemFreeformEnabled(context)) }
    var hasShell by remember { mutableStateOf(ShizukuManager.hasShellAccess(context)) }
    var deckPkgs by remember { mutableStateOf(prefs.freeformDeckPackages()) }
    var activeApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showMultiPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        activeApps = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, prefs.launcherIconStyle(), prefs.launcherTintIndex())
                .filterNot { it.packageName == context.packageName }
        }
    }

    val deckEntries = remember(deckPkgs, activeApps) {
        val byPkg = activeApps.associateBy { it.packageName }
        deckPkgs.mapNotNull { byPkg[it] }.take(FreeformWindowLauncher.MAX_MULTI_APPS)
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                freeformReady = FreeformWindowLauncher.isSystemFreeformEnabled(context)
                hasShell = ShizukuManager.hasShellAccess(context)
                deckPkgs = prefs.freeformDeckPackages()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val boundsSpec = remember(preset, customWDp, customHDp, anchor, autoOrient, forceAllHorizontal) {
        FreeformWindowLauncher.computeBounds(
            context,
            if (forceAllHorizontal) FreeformWindowLauncher.AppOrientation.LANDSCAPE else FreeformWindowLauncher.AppOrientation.PORTRAIT,
        )
    }
    val landscapeBoundsSpec = remember(preset, customWDp, customHDp, anchor, autoOrient, forceAllHorizontal) {
        FreeformWindowLauncher.computeBounds(
            context,
            if (forceAllHorizontal || autoOrient) FreeformWindowLauncher.AppOrientation.LANDSCAPE else FreeformWindowLauncher.AppOrientation.PORTRAIT,
        )
    }
    val deckPreviewSpecs = remember(preset, customWDp, customHDp, autoOrient, deckEntries) {
        val count = deckEntries.size
        if (count <= 1) {
            emptyList()
        } else {
            deckEntries.mapIndexed { idx, app ->
                FreeformWindowLauncher.computeDeckBounds(context, idx, count, app.packageName, app.activityName)
            }
        }
    }

    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
    val screenMaxWDp = max(360, (boundsSpec.screenWidthPx / density).roundToInt() - 20)
    val screenMaxHDp = max(520, (boundsSpec.screenHeightPx / density).roundToInt() - 56)

    fun applyCustomSize(wDp: Int, hDp: Int) {
        val clampedW = wDp.coerceIn(FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP, screenMaxWDp)
        val clampedH = hDp.coerceIn(FreeformWindowLauncher.MIN_CUSTOM_HEIGHT_DP, screenMaxHDp)
        customWDp = clampedW
        customHDp = clampedH
        customWText = clampedW.toString()
        customHText = clampedH.toString()
        prefs.setFreeformWidthDp(clampedW)
        prefs.setFreeformHeightDp(clampedH)
    }

    WakanaCard {
        WakanaSectionTitle("Jendela Mengambang (Freeform · Hingga 5 Apk)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Buka hingga 5 aplikasi sekaligus sebagai jendela mengambang (pop-up Freeform murni, bukan split layar) dengan ukuran ringkas hingga kustom ${FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP}×${FreeformWindowLauncher.MIN_CUSTOM_HEIGHT_DP} dp.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Ukuran jendela",
            style = MaterialTheme.typography.labelMedium,
            color = WakanaPalette.Silver,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x16FFFFFF))
                .border(1.dp, WakanaPalette.Line, RoundedCornerShape(18.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
            ) {
                FreeformWindowLauncher.PRESET_LABELS.forEachIndexed { idx, label ->
                    val selected = preset == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFFF3F5F8) else Color.Transparent)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    preset = idx
                                    prefs.setFreeformPreset(idx)
                                },
                            )
                            .testTag("freeform_preset_$idx")
                            .padding(horizontal = 3.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) WakanaPalette.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (preset == 4) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple("Saku 140×200", 140, 200),
                    Triple("Ringkas 180×260", 180, 260),
                    Triple("Sedang 240×340", 240, 340),
                ).forEachIndexed { i, (label, qw, qh) ->
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x1EFFFFFF))
                            .border(1.dp, WakanaPalette.Line, RoundedCornerShape(14.dp))
                            .clickable { applyCustomSize(qw, qh) }
                            .testTag("freeform_quick_chip_$i")
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = WakanaPalette.White,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            WakanaSliderRow(
                label = "Lebar",
                value = customWDp,
                min = FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP,
                max = screenMaxWDp,
                unit = "dp",
                onValueChange = { v -> applyCustomSize(v, customHDp) },
                sliderTestTag = "freeform_custom_width_slider",
            )
            WakanaSliderRow(
                label = "Tinggi",
                value = customHDp,
                min = FreeformWindowLauncher.MIN_CUSTOM_HEIGHT_DP,
                max = screenMaxHDp,
                unit = "dp",
                onValueChange = { v -> applyCustomSize(customWDp, v) },
                sliderTestTag = "freeform_custom_height_slider",
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = customWText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        customWText = digits
                        digits.toIntOrNull()?.let { v ->
                            if (v >= FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP) {
                                val clamped = v.coerceIn(FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP, 1200)
                                customWDp = clamped
                                prefs.setFreeformWidthDp(clamped)
                            }
                        }
                    },
                    label = { Text("Lebar (dp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = wakanaFieldColors(),
                    modifier = Modifier.weight(1f).testTag("freeform_custom_width_input"),
                )
                OutlinedTextField(
                    value = customHText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        customHText = digits
                        digits.toIntOrNull()?.let { v ->
                            if (v >= FreeformWindowLauncher.MIN_CUSTOM_HEIGHT_DP) {
                                val clamped = v.coerceIn(FreeformWindowLauncher.MIN_CUSTOM_HEIGHT_DP, 1600)
                                customHDp = clamped
                                prefs.setFreeformHeightDp(clamped)
                            }
                        }
                    },
                    label = { Text("Tinggi (dp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = wakanaFieldColors(),
                    modifier = Modifier.weight(1f).testTag("freeform_custom_height_input"),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Posisi awal (1 aplikasi)",
            style = MaterialTheme.typography.labelMedium,
            color = WakanaPalette.Silver,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FreeformWindowLauncher.ANCHOR_LABELS.forEachIndexed { idx, label ->
                val selected = anchor == idx
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color(0x18FFFFFF))
                        .border(1.dp, if (selected) WakanaPalette.White else WakanaPalette.Line, RoundedCornerShape(14.dp))
                        .clickable {
                            anchor = idx
                            prefs.setFreeformAnchor(idx)
                        }
                        .testTag("freeform_anchor_$idx")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        val isLandscape = boundsSpec.screenWidthPx > boundsSpec.screenHeightPx
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .border(1.dp, WakanaPalette.Line, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Canvas(
                modifier = if (isLandscape) {
                    Modifier.size(width = 88.dp, height = 52.dp)
                } else {
                    Modifier.size(width = 52.dp, height = 96.dp)
                },
            ) {
                val r = 6.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF0A0D14),
                    cornerRadius = CornerRadius(r, r),
                )
                drawRoundRect(
                    color = Color(0x55FFFFFF),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                val sw = boundsSpec.screenWidthPx.coerceAtLeast(1).toFloat()
                val sh = boundsSpec.screenHeightPx.coerceAtLeast(1).toFloat()
                val rects = if (deckPreviewSpecs.isNotEmpty()) {
                    deckPreviewSpecs.map { it.rect }
                } else if (!forceAllHorizontal && autoOrient && preset != 4) {
                    listOf(boundsSpec.rect, landscapeBoundsSpec.rect)
                } else {
                    listOf(landscapeBoundsSpec.rect)
                }
                rects.forEachIndexed { idx, rect ->
                    val rx = (rect.left / sw) * size.width
                    val ry = (rect.top / sh) * size.height
                    val rw = (rect.width() / sw) * size.width
                    val rh = (rect.height() / sh) * size.height
                    val fillAlpha = if (idx == rects.lastIndex) 0.42f else 0.24f
                    val boxColor = if (idx % 2 == 0) Color(0xFF7FD0FF) else Color(0xFFFF9CE3)
                    drawRoundRect(
                        color = boxColor.copy(alpha = fillAlpha),
                        topLeft = Offset(rx, ry),
                        size = Size(rw, rh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xDDF0F6FF),
                        topLeft = Offset(rx, ry),
                        size = Size(rw, rh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val presetName = FreeformWindowLauncher.PRESET_LABELS.getOrElse(preset) { "Kustom" }
                Text(
                    text = if (forceAllHorizontal) {
                        "Pratinjau $presetName · Horizontal ${landscapeBoundsSpec.widthDp}×${landscapeBoundsSpec.heightDp} dp"
                    } else {
                        "Pratinjau $presetName · V ${boundsSpec.widthDp}×${boundsSpec.heightDp} / H ${landscapeBoundsSpec.widthDp}×${landscapeBoundsSpec.heightDp} dp"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = WakanaPalette.White,
                )
                Text(
                    text = "Ukuran ringkas ala pop-up Samsung (50% lebih kecil). Batas terkecil tetap mengikuti izin minimum OS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF7FD0FF),
                )
                Text(
                    text = "Bilah kontrol: — (latar belakang) · □ (penuh) · ✕ (tutup)",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Silver,
                )
                if (deckPreviewSpecs.isNotEmpty()) {
                    Text(
                        text = "Mode multi (${deckPreviewSpecs.size} apk) tampil horizontal utuh",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }
            }
        }

        WakanaSwitchRow(
            title = "Wajib Horizontal untuk Semua Aplikasi",
            subtitle = "Paksa semua apk & game terbuka mendatar (landscape). Saat Shizuku/Root aktif, Mode DeX ikut mengabaikan kunci potret apk.",
            checked = forceAllHorizontal,
            onCheckedChange = { on ->
                forceAllHorizontal = on
                prefs.setFreeformForceAllHorizontal(on)
                if (prefs.launcherDexModeEnabled()) {
                    FreeformWindowLauncher.applyDexOrientationShellAsync(context, on)
                }
            },
            switchTestTag = "freeform_force_horizontal_switch",
        )

        if (!forceAllHorizontal) {
            WakanaSwitchRow(
                title = "Sesuaikan Bentuk Otomatis (Vertikal / Game Horizontal)",
                subtitle = "Apk biasa tampil memanjang vertikal; game/video landscape otomatis membuka jendela lebar 16:9.",
                checked = autoOrient,
                onCheckedChange = { on ->
                    autoOrient = on
                    prefs.setFreeformAutoOrient(on)
                },
                switchTestTag = "freeform_auto_orient_switch",
            )
        }

        WakanaSwitchRow(
            title = "Bilah Kontrol ala Windows (— · □ · ✕)",
            subtitle = "Menampilkan bilah geser kecil berisi ubah bentuk (⇄), perkecil ke latar belakang (—), layar penuh (□), & tutup (✕).",
            checked = controlBarEnabled,
            onCheckedChange = { on ->
                controlBarEnabled = on
                prefs.setFreeformControlBarEnabled(on)
            },
            switchTestTag = "freeform_control_bar_switch",
        )

        WakanaSwitchRow(
            title = "Mode Multi-Task Mengambang Terpisah",
            subtitle = "Pakai FLAG_ACTIVITY_NEW_TASK + MULTIPLE_TASK agar tiap aplikasi membuka jendela pop-up baru tanpa masuk ke Split Layar.",
            checked = multiTask,
            onCheckedChange = { on ->
                multiTask = on
                prefs.setFreeformMultipleTask(on)
            },
            switchTestTag = "freeform_multitask_switch",
        )

        WakanaHairline()
        Text(
            text = "Buka Banyak Aplikasi Sekaligus (Maks. 5 Jendela di 1 Layar)",
            style = MaterialTheme.typography.labelMedium,
            color = WakanaPalette.White,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (deckEntries.isEmpty()) {
            Text(
                text = "Belum ada daftar multi-jendela. Ketuk tombol di bawah untuk memilih hingga 5 aplikasi sekaligus.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                deckEntries.forEachIndexed { idx, app ->
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x22FFFFFF))
                            .border(1.dp, WakanaPalette.Line, RoundedCornerShape(14.dp))
                            .clickable {
                                val next = deckPkgs.filterNot { it == app.packageName }
                                deckPkgs = next
                                prefs.setFreeformDeckPackages(next)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "${idx + 1}. ${app.label} ×",
                            style = MaterialTheme.typography.labelMedium,
                            color = WakanaPalette.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Pilih Aplikasi (${deckEntries.size}/5)",
                primary = false,
                onClick = { showMultiPicker = true },
                modifier = Modifier.weight(1f).testTag("freeform_multi_pick_button"),
            )
            WakanaButton(
                text = if (deckEntries.isEmpty()) "Buka Semua" else "Buka ${deckEntries.size} Sekaligus",
                primary = deckEntries.isNotEmpty(),
                onClick = {
                    if (deckEntries.isEmpty()) {
                        showMultiPicker = true
                    } else {
                        FreeformWindowLauncher.launchDeckInFreeform(context, deckEntries) { okCount, total ->
                            onToast("Membuka $okCount dari $total jendela mengambang (Freeform)")
                        }
                    }
                },
                modifier = Modifier.weight(1f).testTag("freeform_multi_launch_button"),
            )
        }

        if (!freeformReady) {
            WakanaHairline()
            Text(
                text = "Info sistem: Flag Freeform Android belum menyala. Aktifkan 'Jendela bentuk bebas' di Opsi Pengembang atau via Shizuku/Root agar ukuran pop-up tidak dipaksa layar penuh.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Warn,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasShell) {
                    WakanaButton(
                        text = "Aktifkan via Shizuku/Root",
                        primary = false,
                        onClick = {
                            FreeformWindowLauncher.enableFreeformViaShellAsync(context) { ok, msg ->
                                freeformReady = ok || FreeformWindowLauncher.isSystemFreeformEnabled(context)
                                onToast(msg)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("freeform_enable_shell_button"),
                    )
                }
                WakanaButton(
                    text = "Opsi Pengembang",
                    primary = false,
                    onClick = {
                        if (!FreeformWindowLauncher.openDeveloperOptions(context)) {
                            onToast("Buka Setelan > Sistem > Opsi Pengembang secara manual")
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("freeform_dev_options_button"),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = "Pilih & Buka 1 Aplikasi Mengambang",
            primary = deckEntries.isEmpty(),
            onClick = { showAppPicker = true },
            modifier = Modifier.testTag("freeform_pick_launch_button"),
        )
    }

    if (showAppPicker) {
        FreeformAppPickerDialog(
            onSelectApp = { app ->
                showAppPicker = false
                val res = FreeformWindowLauncher.launchInFreeform(context, app)
                onToast(res.message)
            },
            onDismiss = { showAppPicker = false },
        )
    }

    if (showMultiPicker) {
        FreeformMultiAppPickerDialog(
            allApps = activeApps,
            initialSelected = deckPkgs,
            onSave = { picked ->
                deckPkgs = picked
                prefs.setFreeformDeckPackages(picked)
                showMultiPicker = false
            },
            onDismiss = { showMultiPicker = false },
        )
    }
}

@Composable
private fun FreeformMultiAppPickerDialog(
    allApps: List<LauncherAppEntry>,
    initialSelected: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selected by remember(initialSelected) { mutableStateOf(initialSelected) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF50E121A),
        title = {
            Text(
                text = "Pilih Hingga ${FreeformWindowLauncher.MAX_MULTI_APPS} Aplikasi (${selected.size}/${FreeformWindowLauncher.MAX_MULTI_APPS})",
                color = WakanaPalette.White,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Cari aplikasi aktif…") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("freeform_multi_picker_search"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                        val orderIdx = selected.indexOf(app.packageName)
                        val isPicked = orderIdx >= 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isPicked) Color(0x305CE09A) else Color(0x16FFFFFF))
                                .border(
                                    1.dp,
                                    if (isPicked) Color(0xFF5CE09A) else Color.Transparent,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    if (isPicked) {
                                        selected = selected.filterNot { it == app.packageName }
                                    } else if (selected.size >= FreeformWindowLauncher.MAX_MULTI_APPS) {
                                        Toast.makeText(
                                            context,
                                            "Maksimal ${FreeformWindowLauncher.MAX_MULTI_APPS} aplikasi mengambang sekaligus",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        selected = selected + app.packageName
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WakanaPalette.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isPicked) {
                                Text(
                                    text = "#${orderIdx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF5CE09A),
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (selected.isNotEmpty()) {
                TextButton(onClick = { selected = emptyList() }) {
                    Text("Kosongkan", color = WakanaPalette.Mist)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) {
                Text("Simpan (${selected.size})", color = WakanaPalette.White)
            }
        },
    )
}

@Composable
private fun FreeformAppPickerDialog(
    onSelectApp: (LauncherAppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val iconStyle = remember { prefs.launcherIconStyle() }
    val tintIdx = remember { prefs.launcherTintIndex() }
    var apps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        apps = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, iconStyle, tintIdx)
                .filterNot { it.packageName == context.packageName }
        }
        loading = false
    }

    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF50E121A),
        title = {
            Text(
                text = "Buka dalam Mode Freeform",
                color = WakanaPalette.White,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Cari aplikasi…") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("freeform_picker_search"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (loading) {
                    Text(
                        text = "Memuat daftar aplikasi aktif…",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else if (filtered.isEmpty()) {
                    Text(
                        text = "Tidak ada aplikasi cocok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x16FFFFFF))
                                    .clickable { onSelectApp(app) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WakanaPalette.White,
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
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = WakanaPalette.White)
            }
        },
    )
}

