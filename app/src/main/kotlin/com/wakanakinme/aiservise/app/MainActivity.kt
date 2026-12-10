package com.wakanakinme.aiservise.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.components.AppPickerDialog
import com.wakanakinme.aiservise.ui.components.RingGauge
import com.wakanakinme.aiservise.ui.components.SparklineChart
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaInfoRow
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.WakanaTextDialog
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme

/** Main Jetpack Compose dashboard with three adaptive tabs: Beranda, Fitur, Profil. */
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        super.onCreate(savedInstanceState)
        setContent {
            WakanaTheme {
                MainScreen(
                    viewModel = viewModel,
                    onOpenOverlaySettings = {
                        startActivity(Intent(this, OverlaySettingsActivity::class.java))
                    },
                    onOpenRecorderSettings = {
                        startActivity(Intent(this, RecorderSettingsActivity::class.java))
                    },
                )
            }
        }
    }
}

private data class NavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_TABS = listOf(
    NavTab(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(R.string.nav_features, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_features"),
    NavTab(R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
)

@Composable
private fun MainScreen(
    viewModel: MainViewModel,
    onOpenOverlaySettings: () -> Unit,
    onOpenRecorderSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            viewModel.emitToast("Izin notifikasi ditolak; notifikasi kontrol bola melayang tidak ditampilkan.")
        }
    }

    val handleOverlayToggle: (Boolean) -> Unit = { checked ->
        if (checked && Build.VERSION.SDK_INT >= 33 &&
            Perms.canDrawOverlays(context) && !Perms.notificationsGranted(context)
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.setOverlay(checked)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.toastFlow.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    BackHandler(enabled = state.selectedTab != 0) {
        viewModel.selectTab(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val wideLayout = maxWidth >= 600.dp

        if (wideLayout) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NAV_TABS.forEachIndexed { index, tab ->
                            val selected = state.selectedTab == index
                            val label = stringResource(tab.titleRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = WakanaPalette.Black,
                                    selectedTextColor = WakanaPalette.White,
                                    indicatorColor = WakanaPalette.White,
                                    unselectedIconColor = WakanaPalette.Mist,
                                    unselectedTextColor = WakanaPalette.Mist,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                    VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        TabContent(
                            state = state,
                            viewModel = viewModel,
                            onOverlayToggle = handleOverlayToggle,
                            onOpenOverlaySettings = onOpenOverlaySettings,
                            onOpenRecorderSettings = onOpenRecorderSettings,
                            modifier = Modifier.widthIn(max = 600.dp),
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                            tonalElevation = 0.dp,
                        ) {
                            NAV_TABS.forEachIndexed { index, tab ->
                                val selected = state.selectedTab == index
                                val label = stringResource(tab.titleRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(index) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WakanaPalette.Black,
                                        selectedTextColor = WakanaPalette.White,
                                        indicatorColor = WakanaPalette.White,
                                        unselectedIconColor = WakanaPalette.Mist,
                                        unselectedTextColor = WakanaPalette.Mist,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    TabContent(
                        state = state,
                        viewModel = viewModel,
                        onOverlayToggle = handleOverlayToggle,
                        onOpenOverlaySettings = onOpenOverlaySettings,
                        onOpenRecorderSettings = onOpenRecorderSettings,
                        modifier = Modifier.widthIn(max = 600.dp),
                    )
                }
            }
        }
    }

    state.textDialog?.let { dlg ->
        WakanaTextDialog(
            title = dlg.title,
            text = dlg.text,
            monospace = dlg.monospace,
            copyable = dlg.copyable,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Wakana Kinme", dlg.text))
                viewModel.emitToast("Disalin")
            },
            onShare = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, dlg.text)
                }
                context.startActivity(Intent.createChooser(share, "Bagikan diagnostik"))
            },
            onDismiss = { viewModel.dismissDialog() },
        )
    }
}

@Composable
private fun TabContent(
    state: MainUiState,
    viewModel: MainViewModel,
    onOverlayToggle: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenRecorderSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.selectedTab) {
        0 -> HomeTab(
            state = state,
            viewModel = viewModel,
            onOverlayToggle = onOverlayToggle,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onOpenRecorderSettings = onOpenRecorderSettings,
            modifier = modifier,
        )
        1 -> FeaturesTab(
            state = state,
            viewModel = viewModel,
            onOpenRecorderSettings = onOpenRecorderSettings,
            modifier = modifier,
        )
        else -> ProfileTab(
            state = state,
            viewModel = viewModel,
            modifier = modifier,
        )
    }
}

@Composable
private fun HomeTab(
    state: MainUiState,
    viewModel: MainViewModel,
    onOverlayToggle: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenRecorderSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header with logo mark, brand name, and version pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mark),
                contentDescription = stringResource(R.string.cd_logo),
                modifier = Modifier.size(42.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.brand_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WakanaPalette.Black,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = "v${state.versionName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
        }

        // Fixed 16:5 monochrome brand banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 5f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, WakanaPalette.HairBorderBright, RoundedCornerShape(22.dp)),
        ) {
            Image(
                painter = painterResource(R.drawable.banner_default),
                contentDescription = stringResource(R.string.cd_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                androidx.compose.ui.graphics.Color.Transparent,
                                androidx.compose.ui.graphics.Color(0xCC000000),
                            ),
                        ),
                    ),
            )
            Text(
                text = stringResource(R.string.brand_full),
                style = MaterialTheme.typography.titleMedium,
                color = WakanaPalette.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp),
            )
        }

        // Status FPS + Floating Ball toggle
        WakanaCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RingGauge(
                    ok = state.fpsState.ok(),
                    fps = state.fpsState.fps,
                    refreshHz = state.refreshHz,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    WakanaSectionTitle("Status FPS")
                    Spacer(modifier = Modifier.height(5.dp))
                    val fpsStatusText = if (state.fpsState.ok()) {
                        "Terukur · ${state.fpsState.source}"
                    } else {
                        val headline = state.fpsState.headline()
                        val detail = state.fpsState.detail
                        if (detail.isNotEmpty() && state.fpsState.kind != FpsState.IDLE) {
                            val clipped = if (detail.length > 110) detail.take(110) + "…" else detail
                            "$headline\n$clipped"
                        } else {
                            headline
                        }
                    }
                    Text(
                        text = fpsStatusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SparklineChart(data = state.fpsHistory)
                }
            }

            WakanaHairline()

            WakanaSwitchRow(
                title = "Bola melayang",
                subtitle = "Tampil di atas aplikasi lain dan bisa digeser",
                checked = state.overlayEnabled,
                onCheckedChange = onOverlayToggle,
                switchTestTag = "home_overlay_switch",
            )

            if (state.overlayRunning) {
                Spacer(modifier = Modifier.height(10.dp))
                WakanaButton(
                    text = if (state.overlayHidden) "Tampilkan bola lagi" else "Sembunyikan sementara",
                    primary = false,
                    onClick = { viewModel.toggleOverlayHidden() },
                    modifier = Modifier.testTag("home_hide_overlay_button"),
                )
            }
        }

        // Shizuku Card
        WakanaCard {
            WakanaSectionTitle("Shizuku")
            val shizukuHint = when (state.shizukuState) {
                ShizukuManager.NOT_INSTALLED ->
                    "Pasang Shizuku untuk mengukur FPS dan CPU. Navigasi, kecerahan, dan volume tetap jalan tanpa Shizuku."
                ShizukuManager.NOT_RUNNING ->
                    "Jalankan Shizuku lewat Debugging nirkabel. Setelah HP restart perlu dijalankan lagi."
                ShizukuManager.OUTDATED ->
                    "Perbarui aplikasi Shizuku ke versi terbaru."
                ShizukuManager.NO_PERMISSION ->
                    "Ketuk Minta izin, lalu pilih Izinkan."
                else ->
                    "FPS dari data SurfaceFlinger, CPU dari /proc/stat. Tanpa root."
            }
            WakanaStatusRow(
                title = state.shizukuDescription,
                subtitle = shizukuHint,
                ready = state.shizukuState == ShizukuManager.READY,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.shizukuState == ShizukuManager.NO_PERMISSION) {
                    WakanaButton(
                        text = "Minta izin",
                        primary = true,
                        onClick = { viewModel.requestShizukuPermission() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shizuku_request_button"),
                    )
                }
                if (state.shizukuState != ShizukuManager.NOT_INSTALLED) {
                    WakanaButton(
                        text = "Buka Shizuku",
                        primary = false,
                        onClick = { viewModel.openShizukuManager() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shizuku_open_button"),
                    )
                }
                WakanaButton(
                    text = "Panduan",
                    primary = false,
                    onClick = { viewModel.showShizukuGuide() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shizuku_guide_button"),
                )
            }
        }

        // Screen Recorder Card
        WakanaCard {
            WakanaSectionTitle("Perekam layar")
            Spacer(modifier = Modifier.height(6.dp))
            val recLine = when {
                !state.recorderSupported -> "Butuh Android 10 atau lebih baru."
                state.recorderRunning -> "Sedang merekam · file ke-${state.recorderFileCount}"
                else -> state.recorderSummaryLine
            }
            Text(
                text = recLine,
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.recorderSupported) {
                    WakanaButton(
                        text = if (state.recorderRunning) "Berhenti merekam" else "Mulai merekam",
                        primary = !state.recorderRunning,
                        onClick = { viewModel.toggleRecorder() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_recorder_toggle_button"),
                    )
                }
                WakanaButton(
                    text = "Pengaturan",
                    primary = false,
                    onClick = onOpenRecorderSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_recorder_settings_button"),
                )
            }
        }

        // Overlay Settings Button
        WakanaButton(
            text = "Pengaturan overlay",
            primary = false,
            onClick = onOpenOverlaySettings,
            modifier = Modifier.testTag("home_overlay_settings_button"),
        )

        // Active Features Card
        WakanaCard {
            WakanaSectionTitle("Fitur aktif")
            Spacer(modifier = Modifier.height(4.dp))
            val activeFeatures = state.features.filter { it.enabled }
            if (activeFeatures.isEmpty()) {
                Text(
                    text = "Belum ada fitur yang aktif. Nyalakan di tab Fitur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            } else {
                activeFeatures.forEach { item ->
                    WakanaStatusRow(
                        title = item.title,
                        subtitle = item.statusText,
                        ready = item.ready,
                        fixLabel = item.fixLabel,
                        onFix = item.fixRunnable?.let { { viewModel.runFix(item) } },
                        fixTestTag = "home_feature_fix_${item.id}",
                    )
                }
            }
        }

        // Permissions & System Card
        WakanaCard {
            WakanaSectionTitle("Pengaturan aplikasi dan sistem")
            Spacer(modifier = Modifier.height(4.dp))
            PermissionStatusRow(
                title = "Tampil di atas aplikasi lain",
                granted = state.canDrawOverlays,
                actionLabel = "Izinkan",
                onAction = { viewModel.openPermissionIntent(Perms.overlaySettings(LocalContextHelper.get(viewModel))) },
                testTag = "perm_overlay_button",
            )
            PermissionStatusRow(
                title = "Layanan aksesibilitas",
                granted = state.accessibilityEnabled,
                actionLabel = "Aktifkan",
                onAction = { viewModel.openPermissionIntent(Perms.accessibilitySettings()) },
                testTag = "perm_accessibility_button",
            )
            PermissionStatusRow(
                title = "Ubah setelan sistem",
                granted = state.canWriteSettings,
                actionLabel = "Izinkan",
                onAction = { viewModel.openPermissionIntent(Perms.writeSettings(LocalContextHelper.get(viewModel))) },
                testTag = "perm_write_settings_button",
            )
            PermissionStatusRow(
                title = "Akses Jangan Ganggu (untuk Mute)",
                granted = state.dndAccess,
                actionLabel = "Izinkan",
                onAction = { viewModel.openPermissionIntent(Perms.dndSettings()) },
                testTag = "perm_dnd_button",
            )
            PermissionStatusRow(
                title = "Abaikan optimasi baterai",
                granted = state.ignoringBattery,
                actionLabel = "Atur",
                onAction = { viewModel.openPermissionIntent(Perms.batteryRequest(LocalContextHelper.get(viewModel))) },
                testTag = "perm_battery_button",
            )
            WakanaHairline()
            WakanaSwitchRow(
                title = "Nyalakan lagi setelah HP restart",
                subtitle = "Hanya bila bola sedang aktif",
                checked = state.restoreOnBoot,
                onCheckedChange = { viewModel.setRestoreOnBoot(it) },
                switchTestTag = "home_restore_boot_switch",
            )
            Text(
                text = "Bila bola sering hilang: kunci aplikasi di daftar Terbaru, matikan optimasi baterai, dan izinkan mulai otomatis di info aplikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            WakanaButton(
                text = "Buka info aplikasi",
                primary = false,
                onClick = { viewModel.openAppDetails() },
                modifier = Modifier.testTag("home_app_info_button"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

private object LocalContextHelper {
    fun get(vm: MainViewModel): Context = vm.getApplication()
}

@Composable
private fun PermissionStatusRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
) {
    WakanaStatusRow(
        title = title,
        subtitle = if (granted) "Aktif" else "Belum diizinkan",
        ready = granted,
        fixLabel = if (granted) null else actionLabel,
        onFix = if (granted) null else onAction,
        fixTestTag = testTag,
    )
}

@Composable
private fun FeaturesTab(
    state: MainUiState,
    viewModel: MainViewModel,
    onOpenRecorderSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAppPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Fitur",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Fitur yang dimatikan tidak muncul di menu bola melayang. Fitur baru akan muncul di sini otomatis.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(state.features, key = { it.id }) { item ->
            WakanaCard {
                WakanaSwitchRow(
                    title = item.title,
                    subtitle = null,
                    checked = item.enabled,
                    onCheckedChange = { viewModel.setFeatureEnabled(item.id, it) },
                    switchTestTag = "feature_switch_${item.id}",
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
                WakanaStatusRow(
                    title = item.statusText,
                    subtitle = null,
                    ready = item.ready,
                    fixLabel = item.fixLabel,
                    onFix = item.fixRunnable?.let { { viewModel.runFix(item) } },
                    fixTestTag = "feature_fix_${item.id}",
                )

                when (item.id) {
                    "fps" -> {
                        WakanaHairline()
                        Text(
                            text = "Interval pembaruan angka",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val intervalIdx = when (state.fpsIntervalMs) {
                            500 -> 0
                            2000 -> 2
                            else -> 1
                        }
                        WakanaSegmented(
                            options = listOf("0,5 detik", "1 detik", "2 detik"),
                            selectedIndex = intervalIdx,
                            onSelected = { idx ->
                                viewModel.setFpsIntervalMs(
                                    when (idx) {
                                        0 -> 500
                                        2 -> 2000
                                        else -> 1000
                                    },
                                )
                            },
                            testTagPrefix = "fps_interval",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Interval lebih panjang lebih hemat baterai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }

                    "volume" -> {
                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Volume penuh saat headset (tanpa tanya)",
                            subtitle = "Bila slider Media dinaikkan melewati batas aman headset, aplikasi langsung melepas batas itu, sama seperti menekan OK pada peringatan sistem.",
                            checked = state.fullHeadsetVolume,
                            onCheckedChange = { viewModel.setFullHeadsetVolume(it) },
                            switchTestTag = "feature_full_headset_switch",
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Butuh Shizuku (Android 11). Tanpa Shizuku, peringatan sistem yang muncul harus kamu tekan OK. Volume tinggi terlalu lama bisa merusak pendengaran.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }

                    "firewall" -> {
                        WakanaHairline()
                        Text(
                            text = "Selama firewall menyala, pesan dan notifikasi baru tidak masuk karena semua aplikasi diputus. Matikan firewall untuk menerimanya. Hanya satu VPN yang bisa aktif; firewall menggantikan VPN lain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        WakanaButton(
                            text = if (state.firewallRunning) "Matikan firewall" else "Nyalakan firewall",
                            primary = !state.firewallRunning,
                            onClick = { viewModel.toggleFirewall() },
                            modifier = Modifier.testTag("feature_firewall_toggle_button"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WakanaButton(
                            text = "Pengecualian: ${state.firewallExceptions.size} aplikasi",
                            primary = false,
                            onClick = { showAppPicker = true },
                            modifier = Modifier.testTag("feature_firewall_exceptions_button"),
                        )
                    }

                    "recorder" -> {
                        WakanaHairline()
                        Text(
                            text = state.recorderSummaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (state.recorderSupported) {
                            WakanaButton(
                                text = if (state.recorderRunning) "Berhenti merekam" else "Mulai merekam",
                                primary = !state.recorderRunning,
                                onClick = { viewModel.toggleRecorder() },
                                modifier = Modifier.testTag("feature_recorder_toggle_button"),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        WakanaButton(
                            text = "Pengaturan perekam layar",
                            primary = false,
                            onClick = onOpenRecorderSettings,
                            modifier = Modifier.testTag("feature_recorder_settings_button"),
                        )
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            initialSelected = state.firewallExceptions,
            onSave = { viewModel.saveFirewallExceptions(it) },
            onDismiss = { showAppPicker = false },
        )
    }
}

@Composable
private fun ProfileTab(
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.profile_default),
                contentDescription = stringResource(R.string.cd_profile_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .border(1.dp, WakanaPalette.HairBorderBright, CircleShape),
            )
            Spacer(modifier = Modifier.width(18.dp))
            Column {
                Text(
                    text = stringResource(R.string.brand_title),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.brand_full),
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }
        }

        WakanaCard {
            WakanaSectionTitle("Tentang")
            Spacer(modifier = Modifier.height(6.dp))
            WakanaInfoRow("Versi", "${state.versionName} (kode ${state.versionCode})")
            WakanaInfoRow("Paket", state.packageName)
            WakanaInfoRow("Perangkat", state.deviceModel)
            WakanaInfoRow("Android", state.androidVersion)
        }

        WakanaCard {
            WakanaSectionTitle("Bantuan")
            Spacer(modifier = Modifier.height(10.dp))
            WakanaButton(
                text = "Riwayat perubahan",
                primary = false,
                onClick = { viewModel.showChangelog() },
                modifier = Modifier.testTag("profile_changelog_button"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            WakanaButton(
                text = "Diagnostik (salin atau bagikan)",
                primary = false,
                onClick = { viewModel.showDiagnostics() },
                modifier = Modifier.testTag("profile_diagnostics_button"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            WakanaButton(
                text = "Atur ulang semua pengaturan",
                primary = false,
                onClick = { viewModel.resetAllSettings() },
                modifier = Modifier.testTag("profile_reset_button"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
