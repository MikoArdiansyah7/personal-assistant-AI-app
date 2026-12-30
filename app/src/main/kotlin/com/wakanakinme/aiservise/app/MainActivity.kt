package com.wakanakinme.aiservise.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.overlay.CutoutDetector
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import com.wakanakinme.aiservise.ui.components.AppPickerDialog
import com.wakanakinme.aiservise.ui.components.RingGauge
import com.wakanakinme.aiservise.ui.components.SparklineChart
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaGlassBackground
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaInfoRow
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.WakanaTextDialog
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme

/** Main Jetpack Compose dashboard with four adaptive Full Liquid Glass tabs: Beranda, Game Space, Fitur, Profil. */
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        applyPeakRefreshRate()
        com.wakanakinme.aiservise.ai.configureAppCheck(this, intent)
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

    override fun onResume() {
        super.onResume()
        applyPeakRefreshRate()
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
    NavTab(R.string.nav_gamespace, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_gamespace"),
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
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            viewModel.emitToast("Izin notifikasi ditolak; notifikasi kontrol overlay tidak ditampilkan.")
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

    val handleIslandToggle: (Boolean) -> Unit = { checked ->
        if (checked && Build.VERSION.SDK_INT >= 33 &&
            Perms.canDrawOverlays(context) && !Perms.notificationsGranted(context)
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        CutoutDetector.detectAndSave(view)
        viewModel.setIslandEnabled(checked)
    }

    DisposableEffect(view) {
        view.post {
            CutoutDetector.detectAndSave(view)
            viewModel.refresh()
        }
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            CutoutDetector.detectAndSave(v)
            insets
        }
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
        }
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

    WakanaGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideLayout = maxWidth >= 600.dp

            if (wideLayout) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        NavigationRail(
                            containerColor = Color(0x880D1016),
                            contentColor = MaterialTheme.colorScheme.onBackground,
                        ) {
                            Spacer(modifier = Modifier.height(14.dp))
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
                                        selectedIconColor = Color(0xFF0B0E14),
                                        selectedTextColor = Color.White,
                                        indicatorColor = Color(0xEBFFFFFF),
                                        unselectedIconColor = WakanaPalette.Silver,
                                        unselectedTextColor = WakanaPalette.Mist,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                        VerticalDivider(thickness = 1.dp, color = WakanaPalette.Line)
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
                                onIslandToggle = handleIslandToggle,
                                onOpenOverlaySettings = onOpenOverlaySettings,
                                onOpenRecorderSettings = onOpenRecorderSettings,
                                modifier = Modifier.widthIn(max = 620.dp),
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        LiquidGlassBottomBar(
                            selectedTab = state.selectedTab,
                            onSelect = { viewModel.selectTab(it) },
                        )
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
                            onIslandToggle = handleIslandToggle,
                            onOpenOverlaySettings = onOpenOverlaySettings,
                            onOpenRecorderSettings = onOpenRecorderSettings,
                            modifier = Modifier.widthIn(max = 600.dp),
                        )
                    }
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
private fun LiquidGlassBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val pillShape = RoundedCornerShape(32.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .clip(pillShape)
                .background(Color(0x940A0D13))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x36FFFFFF), Color(0x18FFFFFF), Color(0x12FFFFFF)),
                    ),
                )
                .border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x9EFFFFFF), Color(0x32FFFFFF), Color(0x18FFFFFF)),
                    ),
                    shape = pillShape,
                )
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NAV_TABS.forEachIndexed { index, tab ->
                val selected = selectedTab == index
                val label = stringResource(tab.titleRes)
                val pillBg by animateColorAsState(
                    targetValue = if (selected) Color(0xECFFFFFF) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "navPillBg_$index",
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.94f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                    label = "navPillScale_$index",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) Color(0xFF0B0E14) else Color(0xD8FFFFFF),
                    animationSpec = tween(180),
                    label = "navIconTint_$index",
                )
                val textTint by animateColorAsState(
                    targetValue = if (selected) Color(0xFF0B0E14) else Color(0xB8FFFFFF),
                    animationSpec = tween(180),
                    label = "navTextTint_$index",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillBg)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    width = 0.75.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.White, Color(0x88FFFFFF)),
                                    ),
                                    shape = RoundedCornerShape(26.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(index) }
                        .testTag(tab.testTag)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = textTint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    state: MainUiState,
    viewModel: MainViewModel,
    onOverlayToggle: (Boolean) -> Unit,
    onIslandToggle: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenRecorderSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = state.selectedTab,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            val slideSpec = spring<androidx.compose.ui.unit.IntOffset>(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessMediumLow,
            )
            (slideInHorizontally(animationSpec = slideSpec) { w -> dir * (w / 5) } + fadeIn(tween(180)))
                .togetherWith(
                    slideOutHorizontally(animationSpec = slideSpec) { w -> -dir * (w / 6) } + fadeOut(tween(140)),
                )
        },
        label = "mainTabContent",
    ) { tab ->
        when (tab) {
            0 -> HomeTab(
                state = state,
                viewModel = viewModel,
                onOverlayToggle = onOverlayToggle,
                onIslandToggle = onIslandToggle,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onOpenRecorderSettings = onOpenRecorderSettings,
                modifier = modifier,
            )
            1 -> GameSpaceTab(
                state = state,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onToast = { viewModel.emitToast(it) },
                modifier = modifier,
            )
            2 -> FeaturesTab(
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
}

@Composable
private fun HomeTab(
    state: MainUiState,
    viewModel: MainViewModel,
    onOverlayToggle: (Boolean) -> Unit,
    onIslandToggle: (Boolean) -> Unit,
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
        // Liquid Glass Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mark),
                contentDescription = stringResource(R.string.cd_logo),
                modifier = Modifier.size(44.dp),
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
                shape = RoundedCornerShape(16.dp),
                color = Color(0x1EFFFFFF),
                border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
            ) {
                Text(
                    text = "v${state.versionName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Fixed 16:5 monochrome brand banner with glass rim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 5f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xAA0C0F14))
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(WakanaPalette.GlassEdgeTop, WakanaPalette.GlassEdgeBottom),
                    ),
                    shape = RoundedCornerShape(24.dp),
                ),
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
                    .height(74.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xD6040507)),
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

        // FPS + Floating Ball + Dynamic Island Hero Card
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

            Spacer(modifier = Modifier.height(12.dp))
            val homeContext = LocalContext.current
            val fpsTestUrl = stringResource(R.string.fps_test_url)
            CreatorLinkRow(
                icon = Icons.Outlined.Speed,
                label = "Test FPS (Google Drive)",
                value = "Ketuk untuk salin link: $fpsTestUrl",
                testTag = "home_fps_test_link",
                trailingIcon = Icons.Outlined.ContentCopy,
                onClick = {
                    copyTextToClipboard(homeContext, fpsTestUrl, "Link Test FPS") {
                        viewModel.emitToast(it)
                    }
                },
            )

            WakanaHairline()

            WakanaSwitchRow(
                title = "Bola melayang",
                subtitle = "Tampil di atas aplikasi lain, bisa digeser & menu cepat",
                checked = state.overlayEnabled,
                onCheckedChange = onOverlayToggle,
                switchTestTag = "home_overlay_switch",
            )

            if (state.overlayEnabled && state.overlayRunning) {
                Spacer(modifier = Modifier.height(6.dp))
                WakanaButton(
                    text = if (state.overlayHidden) "Tampilkan bola lagi" else "Sembunyikan bola sementara",
                    primary = false,
                    onClick = { viewModel.toggleOverlayHidden() },
                    modifier = Modifier.testTag("home_hide_overlay_button"),
                )
            }

            WakanaHairline()

            val cameraPosLabel = when (if (state.islandAlign == 0) state.islandCutoutAlign else state.islandAlign) {
                1 -> "Kiri"
                3 -> "Kanan"
                else -> "Tengah"
            }
            val alignPrefix = if (state.islandAlign == 0) "Otomatis ikut kamera ($cameraPosLabel)" else "Manual ($cameraPosLabel)"
            WakanaSwitchRow(
                title = "Dynamic Island",
                subtitle = "Gaya iPhone 18 Pro Max (Android 8+) · $alignPrefix · titik kuning rekam layar",
                checked = state.islandEnabled,
                onCheckedChange = onIslandToggle,
                switchTestTag = "home_island_switch",
            )

            Spacer(modifier = Modifier.height(8.dp))
            WakanaButton(
                text = "Atur Bola & Dynamic Island",
                primary = false,
                onClick = onOpenOverlaySettings,
                modifier = Modifier.testTag("home_overlay_settings_button"),
            )
        }

        // Shizuku & Root (su / ADB Root) Card
        WakanaCard {
            WakanaSectionTitle("Shizuku & Root")
            val shellReady = state.shizukuState == ShizukuManager.READY || state.isRootActive
            val shizukuHint = when {
                state.isRootActive ->
                    "Hak akses uid 0 aktif. FPS, CPU, RAM cleaner Android 14+, dan kontrol sistem penuh berjalan."
                state.shizukuState == ShizukuManager.READY ->
                    "FPS dari SurfaceFlinger, CPU dari /proc/stat lewat Shizuku."
                state.shizukuState == ShizukuManager.NO_PERMISSION ->
                    "Ketuk Minta izin lalu Izinkan, atau aktifkan Root jika HP sudah di-root."
                state.suBinaryPresent ->
                    "Binary su terdeteksi. Aktifkan dukungan Root atau sambungkan Shizuku / ADB Root."
                else ->
                    "Sambungkan Shizuku / Shizuku Next, ADB Root, atau su Root untuk FPS & CPU."
            }
            WakanaStatusRow(
                title = state.shizukuDescription,
                subtitle = shizukuHint,
                ready = shellReady,
            )
            WakanaHairline()
            WakanaSwitchRow(
                title = "Dukungan Root (su / ADB Root)",
                subtitle = if (state.rootAvailable) {
                    "su aktif (uid 0) · dipakai otomatis saat Shizuku tidak aktif"
                } else {
                    "Pakai Magisk / KernelSU / APatch / ADB Root bila tersedia"
                },
                checked = state.rootEnabled,
                onCheckedChange = { viewModel.setRootEnabled(it) },
                switchTestTag = "home_root_switch",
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
                        text = "Shizuku",
                        primary = false,
                        onClick = { viewModel.openShizukuManager() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shizuku_open_button"),
                    )
                }
                WakanaButton(
                    text = "Cek Root",
                    primary = false,
                    onClick = { viewModel.recheckRoot() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_recheck_root_button"),
                )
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
                title = "Akses Notifikasi (Dynamic Island)",
                granted = state.notifAccess,
                actionLabel = "Izinkan",
                onAction = { viewModel.openPermissionIntent(Perms.notificationListenerSettings()) },
                testTag = "perm_notif_access_button",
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
                subtitle = "Berlaku bila Bola atau Dynamic Island sedang aktif",
                checked = state.restoreOnBoot,
                onCheckedChange = { viewModel.setRestoreOnBoot(it) },
                switchTestTag = "home_restore_boot_switch",
            )
            val appCtx = LocalContextHelper.get(viewModel)
            val showOemBg = remember(state.ignoringBattery) {
                Perms.isTranssionOrMtk(appCtx) || Perms.duraSpeedEnabled(appCtx) == 1
            }
            Text(
                text = "Bila rekaman layar, overlay, atau firewall berhenti saat keluar ke Beranda: kunci aplikasi di Terbaru, matikan optimasi baterai, serta aktifkan Mulai Otomatis (Auto-Start) / matikan DuraSpeed.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showOemBg) {
                    WakanaButton(
                        text = "Atur latar belakang & Auto-Start HP",
                        primary = false,
                        onClick = { Perms.openOemBackgroundSettings(appCtx) },
                        modifier = Modifier.testTag("home_oem_bg_button"),
                    )
                }
                WakanaButton(
                    text = "Buka info aplikasi",
                    primary = false,
                    onClick = { viewModel.openAppDetails() },
                    modifier = Modifier.testTag("home_app_info_button"),
                )
            }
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
                    text = "Fitur yang dimatikan tidak muncul di menu bola melayang. Fitur baru muncul di sini otomatis.",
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
                        com.wakanakinme.aiservise.ui.components.WakanaSegmented(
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
                        Spacer(modifier = Modifier.height(10.dp))
                        val featContext = LocalContext.current
                        val fpsTestUrl = stringResource(R.string.fps_test_url)
                        WakanaButton(
                            text = "Salin link Test FPS (Google Drive)",
                            primary = false,
                            onClick = {
                                copyTextToClipboard(featContext, fpsTestUrl, "Link Test FPS") {
                                    viewModel.emitToast(it)
                                }
                            },
                            modifier = Modifier.testTag("feature_fps_test_button"),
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
                            text = "Butuh Shizuku atau Root (Android 11+). Tanpa keduanya, peringatan sistem yang muncul harus ditekan OK secara manual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }

                    "firewall" -> {
                        WakanaHairline()
                        Text(
                            text = "Mode offline ketat aktif saat firewall menyala: seluruh aplikasi sistem, bawaan HP, Google, maupun aplikasi pengguna diputus lewat VPN lokal & DNS blackhole. Internet hanya terbuka untuk aplikasi yang sedang dibuka di layar, dan langsung tertutup lagi saat kembali ke Beranda, Terbaru, atau layar mati.",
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

                    "wakana_ai" -> {
                        val aiContext = LocalContext.current
                        val aiSnap by com.wakanakinme.aiservise.ai.WakanaAssistantState.snapshot.collectAsStateWithLifecycle()
                        val aiPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(aiContext) }
                        var aiActive by remember(aiSnap.enabled) {
                            mutableStateOf(
                                (aiPrefs.wakanaAiAssistantEnabled() && com.wakanakinme.aiservise.ai.WakanaVoiceService.running) ||
                                    aiSnap.enabled,
                            )
                        }
                        var aiInputText by remember { mutableStateOf("") }
                        val micPermLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission(),
                        ) { granted ->
                            if (granted) {
                                aiActive = true
                                com.wakanakinme.aiservise.ai.WakanaVoiceService.setEnabled(aiContext, true, listenNow = false)
                                viewModel.refresh()
                            } else {
                                aiActive = false
                                viewModel.emitToast("Izin mikrofon ditolak; ketuk Ketik jika ingin obrolan teks.")
                            }
                        }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Mode Panggil Istri Tercinta (ON / OFF)",
                            subtitle = if (aiActive) "Aktif (Mode Teks) · Pop-up chat transparan & mic langsung" else "Tertidur · 0% beban baterai, RAM & CPU",
                            checked = aiActive,
                            onCheckedChange = { on ->
                                if (on) {
                                    if (com.wakanakinme.aiservise.ai.WakanaVoiceService.hasMicPermission(aiContext)) {
                                        aiActive = true
                                        com.wakanakinme.aiservise.ai.WakanaVoiceService.setEnabled(aiContext, true, listenNow = false)
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    aiActive = false
                                    com.wakanakinme.aiservise.ai.WakanaVoiceService.setEnabled(aiContext, false)
                                }
                                viewModel.refresh()
                            },
                            switchTestTag = "feature_wakana_ai_mode_switch",
                        )

                        if (aiSnap.subtitleId.isNotBlank() || aiSnap.errorText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            colors = listOf(Color(0x905A1E52), Color(0x882A204C), Color(0x90123B63)),
                                        ),
                                    )
                                    .border(
                                        1.dp,
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            colors = listOf(Color(0xCCFF9CE3), Color(0xCC7FD0FF)),
                                        ),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (aiSnap.jpLine.isNotBlank()) {
                                    Text(
                                        text = aiSnap.jpLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFFCEF3),
                                    )
                                }
                                Text(
                                    text = if (aiSnap.errorText.isNotBlank()) aiSnap.errorText else aiSnap.subtitleId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (aiSnap.errorText.isNotBlank()) Color(0xFFFFB2B2) else WakanaPalette.White,
                                )
                                if (aiSnap.lastActionNote.isNotBlank()) {
                                    Text(
                                        text = "Aksi: ${aiSnap.lastActionNote}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFBBE6FF),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.material3.OutlinedTextField(
                            value = aiInputText,
                            onValueChange = { aiInputText = it },
                            singleLine = true,
                            placeholder = { Text("Tulis perintah ke Wakana, Anata…") },
                            colors = com.wakanakinme.aiservise.ui.components.wakanaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("feature_wakana_ai_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WakanaButton(
                                text = "Panggil Suara",
                                primary = false,
                                onClick = {
                                    if (com.wakanakinme.aiservise.ai.WakanaVoiceService.hasMicPermission(aiContext)) {
                                        aiActive = true
                                        com.wakanakinme.aiservise.ai.WakanaVoiceService.triggerCommandListen(aiContext)
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("feature_wakana_ai_voice_btn"),
                            )
                            WakanaButton(
                                text = "Kirim ke Wakana",
                                primary = true,
                                onClick = {
                                    val clean = aiInputText.trim()
                                    if (clean.isNotEmpty()) {
                                        com.wakanakinme.aiservise.ai.WakanaVoiceService.submitUserText(aiContext, clean)
                                        aiInputText = ""
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("feature_wakana_ai_send_btn"),
                            )
                        }
                    }

                    "game_translate" -> {
                        val gtContext = LocalContext.current
                        val gtPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(gtContext) }
                        val gtState by com.wakanakinme.aiservise.ai.GameScreenTranslator.state.collectAsStateWithLifecycle()
                        var bubbleOn by remember { mutableStateOf(gtPrefs.gameTranslateOverlayEnabled()) }
                        var autoOn by remember(gtState.autoMode) {
                            mutableStateOf(gtPrefs.gameTranslateAutoMode())
                        }
                        var showOrigOn by remember(gtState.showOriginal) {
                            mutableStateOf(gtPrefs.gameTranslateShowOriginal())
                        }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Gelembung terjemah mengambang (文A)",
                            subtitle = if (bubbleOn) {
                                "Aktif · Ketuk 文A di game untuk terjemahkan layar 1 ketukan"
                            } else {
                                "Mati · Nyalakan saat bermain game Jepang / asing (0% beban saat mati)"
                            },
                            checked = bubbleOn,
                            onCheckedChange = { on ->
                                if (on && !com.wakanakinme.aiservise.core.Perms.canDrawOverlays(gtContext)) {
                                    viewModel.emitToast("Berikan izin tampil di atas aplikasi lain dulu.")
                                    com.wakanakinme.aiservise.core.Perms.launch(
                                        gtContext,
                                        com.wakanakinme.aiservise.core.Perms.overlaySettings(gtContext),
                                    )
                                } else {
                                    bubbleOn = on
                                    gtPrefs.setGameTranslateOverlayEnabled(on)
                                    com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(gtContext)
                                    viewModel.refresh()
                                }
                            },
                            switchTestTag = "feature_game_translate_bubble_switch",
                        )

                        WakanaSwitchRow(
                            title = "Mode Auto (Otomatis ~2,7 detik, hemat kuota)",
                            subtitle = if (autoOn) {
                                "Auto aktif · Hanya menerjemahkan ulang bila layar/dialog berubah"
                            } else {
                                "Manual · Terjemahkan hanya saat mengetuk 文A atau ↻"
                            },
                            checked = autoOn,
                            onCheckedChange = { on ->
                                autoOn = on
                                com.wakanakinme.aiservise.ai.GameScreenTranslator.setAutoMode(gtContext, on)
                            },
                            switchTestTag = "feature_game_translate_auto_switch",
                        )

                        WakanaSwitchRow(
                            title = "Tampilkan teks asli (JP / EN / CN / KR)",
                            subtitle = "Menampilkan teks sumber di atas terjemahan Bahasa Indonesia untuk belajar atau cek nama.",
                            checked = showOrigOn,
                            onCheckedChange = { on ->
                                showOrigOn = on
                                com.wakanakinme.aiservise.ai.GameScreenTranslator.setShowOriginal(gtContext, on)
                            },
                            switchTestTag = "feature_game_translate_orig_switch",
                        )

                        if (gtState.translationId.isNotBlank() || gtState.errorText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            colors = listOf(Color(0x905A1E52), Color(0x882A204C), Color(0x90123B63)),
                                        ),
                                    )
                                    .border(
                                        1.dp,
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            colors = listOf(Color(0xCCFF9CE3), Color(0xCC7FD0FF)),
                                        ),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                val headLabel = if (gtState.errorText.isNotBlank()) {
                                    "PERLU CEK"
                                } else {
                                    "${gtState.sourceLang.ifBlank { "GAME" }} → ID"
                                }
                                Text(
                                    text = headLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (gtState.errorText.isNotBlank()) Color(0xFFFF9DB4) else Color(0xFFBBE6FF),
                                )
                                if (showOrigOn && gtState.originalText.isNotBlank() && gtState.errorText.isBlank()) {
                                    Text(
                                        text = gtState.originalText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFFCEF3),
                                    )
                                }
                                Text(
                                    text = gtState.errorText.ifBlank { gtState.translationId },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (gtState.errorText.isNotBlank()) Color(0xFFFFB2B2) else WakanaPalette.White,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val busyNow = gtState.phase == com.wakanakinme.aiservise.ai.GameTranslatePhase.CAPTURING ||
                            gtState.phase == com.wakanakinme.aiservise.ai.GameTranslatePhase.TRANSLATING
                        WakanaButton(
                            text = if (busyNow) "Menerjemahkan layar…" else "Terjemah layar sekarang",
                            primary = true,
                            onClick = {
                                if (busyNow) return@WakanaButton
                                if (!com.wakanakinme.aiservise.core.Perms.accessibilityEnabled(gtContext)) {
                                    viewModel.emitToast("Aktifkan Aksesibilitas Wakana terlebih dahulu.")
                                    com.wakanakinme.aiservise.core.Perms.launch(
                                        gtContext,
                                        com.wakanakinme.aiservise.core.Perms.accessibilitySettings(),
                                    )
                                } else {
                                    com.wakanakinme.aiservise.ai.GameScreenTranslator.translateScreenNow(gtContext)
                                }
                            },
                            modifier = Modifier.testTag("feature_game_translate_now_btn"),
                        )
                    }

                    "hud_hw" -> {
                        val hContext = LocalContext.current
                        val hPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(hContext) }
                        var hud1On by remember { mutableStateOf(hPrefs.hud1Enabled()) }
                        var hud1Detail by remember { mutableStateOf(hPrefs.hud1DetailMode()) }
                        var hud1Scale by remember { mutableIntStateOf(hPrefs.hud1Scale()) }
                        var hud1Opacity by remember { mutableIntStateOf(hPrefs.hud1Opacity()) }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Tampilkan Overlay 1",
                            subtitle = if (hud1On) {
                                "Aktif · Ketuk overlay untuk pindah Normal ↔ Detail"
                            } else {
                                "Mati · 0% beban baterai & CPU"
                            },
                            checked = hud1On,
                            onCheckedChange = { on ->
                                if (on && !com.wakanakinme.aiservise.core.Perms.canDrawOverlays(hContext)) {
                                    viewModel.emitToast("Berikan izin tampil di atas aplikasi lain dulu.")
                                    com.wakanakinme.aiservise.core.Perms.launch(
                                        hContext,
                                        com.wakanakinme.aiservise.core.Perms.overlaySettings(hContext),
                                    )
                                } else {
                                    hud1On = on
                                    hPrefs.setHud1Enabled(on)
                                    com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(hContext)
                                    viewModel.refresh()
                                }
                            },
                            switchTestTag = "feature_hud1_switch",
                        )
                        WakanaSwitchRow(
                            title = "Mode Detail (#RAM/Swap, Core, FPS, PWR)",
                            subtitle = "Bisa juga langsung ketuk overlay di layar.",
                            checked = hud1Detail,
                            onCheckedChange = { detail ->
                                hud1Detail = detail
                                hPrefs.setHud1DetailMode(detail)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.refresh()
                            },
                            switchTestTag = "feature_hud1_detail_switch",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Ukuran",
                            value = hud1Scale,
                            min = 30,
                            max = 160,
                            unit = "%",
                            onValueChange = {
                                hud1Scale = it
                                hPrefs.setHud1Scale(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud1_scale_slider",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Transparansi",
                            value = hud1Opacity,
                            min = 15,
                            max = 100,
                            unit = "%",
                            onValueChange = {
                                hud1Opacity = it
                                hPrefs.setHud1Opacity(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud1_opacity_slider",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaButton(
                            text = "Reset posisi Overlay 1",
                            primary = false,
                            onClick = {
                                hPrefs.setHud1Pos(0.06f, 0.14f)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.emitToast("Posisi Overlay 1 direset.")
                            },
                            modifier = Modifier.testTag("feature_hud1_reset_btn"),
                        )
                        com.wakanakinme.aiservise.ui.components.HardwareVirtualSensorControls(
                            prefs = hPrefs,
                            hud1Active = hud1On,
                            testTagPrefix = "feature_hud1",
                            onFeedback = { viewModel.emitToast(it) },
                        )
                    }

                    "hud_net_fps" -> {
                        val nContext = LocalContext.current
                        val nPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(nContext) }
                        var hud2On by remember { mutableStateOf(nPrefs.hud2Enabled()) }
                        var hud2Scale by remember { mutableIntStateOf(nPrefs.hud2Scale()) }
                        var hud2Opacity by remember { mutableIntStateOf(nPrefs.hud2Opacity()) }
                        var hud2Sig by remember { mutableStateOf(nPrefs.hud2ShowSignal() || nPrefs.wifiLowLatencyEnabled()) }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Tampilkan Overlay 2 (Grafik FPS & Net)",
                            subtitle = if (hud2On) {
                                "Aktif · Menampilkan FPS desimal, ms, PING, UP/DOWN & grafik"
                            } else {
                                "Mati · 0% beban baterai, jaringan & CPU"
                            },
                            checked = hud2On,
                            onCheckedChange = { on ->
                                if (on && !com.wakanakinme.aiservise.core.Perms.canDrawOverlays(nContext)) {
                                    viewModel.emitToast("Berikan izin tampil di atas aplikasi lain dulu.")
                                    com.wakanakinme.aiservise.core.Perms.launch(
                                        nContext,
                                        com.wakanakinme.aiservise.core.Perms.overlaySettings(nContext),
                                    )
                                } else {
                                    hud2On = on
                                    nPrefs.setHud2Enabled(on)
                                    com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(nContext)
                                    viewModel.refresh()
                                }
                            },
                            switchTestTag = "feature_hud2_switch",
                        )
                        WakanaSwitchRow(
                            title = "Tampilkan sinyal (dBm) & Jitter (±ms)",
                            subtitle = "Menampilkan angka sinyal Wi-Fi (-dBm), band, dan kestabilan ping (±ms) di Overlay 2.",
                            checked = hud2Sig,
                            onCheckedChange = { show ->
                                hud2Sig = show
                                nPrefs.setHud2ShowSignal(show)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            switchTestTag = "feature_hud2_signal_switch",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Ukuran",
                            value = hud2Scale,
                            min = 30,
                            max = 160,
                            unit = "%",
                            onValueChange = {
                                hud2Scale = it
                                nPrefs.setHud2Scale(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud2_scale_slider",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Transparansi",
                            value = hud2Opacity,
                            min = 15,
                            max = 100,
                            unit = "%",
                            onValueChange = {
                                hud2Opacity = it
                                nPrefs.setHud2Opacity(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud2_opacity_slider",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaButton(
                            text = "Reset posisi Overlay 2",
                            primary = false,
                            onClick = {
                                nPrefs.setHud2Pos(0.50f, 0.08f)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.emitToast("Posisi Overlay 2 direset.")
                            },
                            modifier = Modifier.testTag("feature_hud2_reset_btn"),
                        )
                    }

                    "hud_process" -> {
                        val pContext = LocalContext.current
                        val pPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(pContext) }
                        var hud3On by remember { mutableStateOf(pPrefs.hud3Enabled()) }
                        var hud3Filter by remember { mutableIntStateOf(pPrefs.hud3Filter()) }
                        var hud3Scale by remember { mutableIntStateOf(pPrefs.hud3Scale()) }
                        var hud3Opacity by remember { mutableIntStateOf(pPrefs.hud3Opacity()) }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Tampilkan Overlay 3 (Monitor Proses)",
                            subtitle = if (hud3On) {
                                "Aktif · RAM dalam angka MB & CPU (%). Ketuk overlay untuk ganti filter."
                            } else {
                                "Mati · berhenti total (0% RAM, CPU, GPU & baterai)."
                            },
                            checked = hud3On,
                            onCheckedChange = { on ->
                                if (on && !com.wakanakinme.aiservise.core.Perms.canDrawOverlays(pContext)) {
                                    com.wakanakinme.aiservise.core.Perms.launch(
                                        pContext,
                                        com.wakanakinme.aiservise.core.Perms.overlaySettings(pContext),
                                    )
                                    viewModel.emitToast("Izinkan tampil di atas aplikasi lain dulu.")
                                } else {
                                    hud3On = on
                                    pPrefs.setHud3Enabled(on)
                                    com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(pContext)
                                    viewModel.refresh()
                                }
                            },
                            switchTestTag = "feature_hud3_switch",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        com.wakanakinme.aiservise.ui.components.WakanaSegmented(
                            options = listOf("Semua", "Bloat/Sys", "App Sendiri"),
                            selectedIndex = hud3Filter.coerceIn(0, 2),
                            onSelected = { idx ->
                                hud3Filter = idx
                                pPrefs.setHud3Filter(idx)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.refresh()
                            },
                            testTagPrefix = "feature_hud3_filter",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Ukuran",
                            value = hud3Scale,
                            min = 30,
                            max = 160,
                            unit = "%",
                            onValueChange = {
                                hud3Scale = it
                                pPrefs.setHud3Scale(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud3_scale_slider",
                        )
                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Transparansi",
                            value = hud3Opacity,
                            min = 15,
                            max = 100,
                            unit = "%",
                            onValueChange = {
                                hud3Opacity = it
                                pPrefs.setHud3Opacity(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_hud3_opacity_slider",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaButton(
                            text = "Reset posisi Overlay 3",
                            primary = false,
                            onClick = {
                                pPrefs.setHud3Pos(0.06f, 0.34f)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.emitToast("Posisi Overlay 3 direset.")
                            },
                            modifier = Modifier.testTag("feature_hud3_reset_btn"),
                        )
                    }

                    "wifi_low_latency" -> {
                        val llContext = LocalContext.current
                        val llPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(llContext) }
                        var llOn by remember { mutableStateOf(llPrefs.wifiLowLatencyEnabled()) }
                        var liveSig by remember {
                            mutableStateOf(com.wakanakinme.aiservise.pro.WifiLowLatencyEngine.readSignalInfo(llContext))
                        }
                        var liveNet by remember {
                            mutableStateOf(com.wakanakinme.aiservise.overlay.NetMonitor.Reading(-1L, -1L, -1, ""))
                        }

                        DisposableEffect(llContext) {
                            val mon = com.wakanakinme.aiservise.overlay.NetMonitor(llContext, llPrefs) { reading ->
                                liveNet = reading
                                liveSig = com.wakanakinme.aiservise.pro.WifiLowLatencyEngine.readSignalInfo(llContext)
                            }.also { it.start() }
                            onDispose { mon.stop() }
                        }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Kunci Wi-Fi Low-Latency (Cloud Game)",
                            subtitle = if (llOn) {
                                "Aktif · Mencegah Wi-Fi masuk mode hemat daya dan menampilkan sinyal + jitter di Overlay 2"
                            } else {
                                "Mati · 0% beban baterai & radio Wi-Fi"
                            },
                            checked = llOn,
                            onCheckedChange = { on ->
                                llOn = on
                                llPrefs.setWifiLowLatencyEnabled(on)
                                com.wakanakinme.aiservise.pro.WifiLowLatencyEngine.sync(llContext)
                                com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(llContext)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                liveSig = com.wakanakinme.aiservise.pro.WifiLowLatencyEngine.readSignalInfo(llContext)
                                viewModel.refresh()
                            },
                            switchTestTag = "feature_wifi_low_latency_switch",
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x28FFFFFF))
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val sigStr = when {
                                liveSig.rssiDbm != -127 -> "${liveSig.band} · ${liveSig.rssiDbm} dBm (${liveSig.signalPct}%)"
                                liveSig.band.isNotEmpty() -> liveSig.band
                                else -> "Tidak terhubung"
                            }
                            val linkStr = if (liveSig.linkMbps > 0) "${liveSig.linkMbps} Mbps" else "–"
                            val pingStr = com.wakanakinme.aiservise.core.NetMath.formatPing(liveNet.pingMs)
                            val jitterStr = if (liveNet.jitterMs >= 0) "±${liveNet.jitterMs} ms" else "–"
                            val lockLabel = when {
                                liveSig.lockHeld && liveSig.lowLatencySupported -> "Aktif (Hardware Low-Latency)"
                                liveSig.lockHeld -> "Aktif (High-Perf Wi-Fi Lock)"
                                else -> "Mati"
                            }
                            Text(
                                text = "Sinyal: $sigStr  ·  Link: $linkStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFBBE6FF),
                            )
                            Text(
                                text = "PING: $pingStr  ·  Jitter: $jitterStr  ·  Kunci: $lockLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = WakanaPalette.White,
                            )
                            Text(
                                text = "Semakin kecil angka Jitter (±ms) dan semakin dekat sinyal ke -45 dBm, semakin mulus aliran game cloud.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WakanaPalette.Mist,
                            )
                        }
                    }

                    "auto_tap" -> {
                        val atContext = LocalContext.current
                        val atPrefs = remember { com.wakanakinme.aiservise.data.Prefs.get(atContext) }
                        var atOn by remember { mutableStateOf(atPrefs.autoTapEnabled()) }
                        var atMs by remember { mutableIntStateOf(atPrefs.autoTapIntervalMs()) }
                        var atPauseOn by remember { mutableStateOf(atPrefs.autoTapHumanPauseEnabled()) }
                        var atPauseMs by remember { mutableIntStateOf(atPrefs.autoTapHumanPauseMs()) }
                        var atCount by remember { mutableIntStateOf(atPrefs.autoTapTargets().size.coerceAtLeast(1)) }

                        WakanaHairline()
                        WakanaSwitchRow(
                            title = "Tampilkan Auto Tap (1–20 Titik)",
                            subtitle = if (atOn) {
                                "Aktif · Urut 1 → $atCount → 1 setiap $atMs ms"
                            } else {
                                "Mati · 0% beban baterai & CPU"
                            },
                            checked = atOn,
                            onCheckedChange = { on ->
                                if (on && !Perms.canDrawOverlays(atContext)) {
                                    viewModel.emitToast("Berikan izin tampil di atas aplikasi lain dulu.")
                                    Perms.launch(atContext, Perms.overlaySettings(atContext))
                                } else {
                                    atOn = on
                                    atPrefs.setAutoTapEnabled(on)
                                    com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(atContext)
                                    viewModel.refresh()
                                }
                            },
                            switchTestTag = "feature_auto_tap_switch",
                        )

                        if (!Perms.accessibilityEnabled(atContext)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            WakanaButton(
                                text = "Aktifkan Aksesibilitas Wakana",
                                primary = false,
                                onClick = { Perms.launch(atContext, Perms.accessibilitySettings()) },
                                modifier = Modifier.testTag("feature_auto_tap_a11y_btn"),
                            )
                        }

                        com.wakanakinme.aiservise.ui.components.WakanaSliderRow(
                            label = "Jeda antar tap",
                            value = atMs.coerceIn(15, 2000),
                            min = 15,
                            max = 2000,
                            unit = " ms",
                            onValueChange = {
                                atMs = it
                                atPrefs.setAutoTapIntervalMs(it)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            sliderTestTag = "feature_auto_tap_ms_slider",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(-50 to "-50", -10 to "-10", 10 to "+10", 50 to "+50").forEach { (delta, lbl) ->
                                WakanaButton(
                                    text = "${lbl}ms",
                                    primary = false,
                                    onClick = {
                                        val next = (atMs + delta).coerceIn(15, 10000)
                                        atMs = next
                                        atPrefs.setAutoTapIntervalMs(next)
                                        com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        WakanaSwitchRow(
                            title = "Auto-Stop saat disentuh tangan",
                            subtitle = "Saat jari Anda menyentuh layar, Auto Tap jeda otomatis selama ${String.format(java.util.Locale.US, "%.1f", atPauseMs / 1000f)} detik agar mudah dihentikan.",
                            checked = atPauseOn,
                            onCheckedChange = { on ->
                                atPauseOn = on
                                atPrefs.setAutoTapHumanPauseEnabled(on)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                            },
                            switchTestTag = "feature_auto_tap_human_pause_switch",
                        )

                        if (atPauseOn) {
                            val pauseOpts = listOf(1000, 2000, 3000, 5000)
                            val pauseIdx = pauseOpts.indexOf(atPauseMs).let { if (it >= 0) it else 1 }
                            com.wakanakinme.aiservise.ui.components.WakanaSegmented(
                                options = listOf("1 dtk", "2 dtk", "3 dtk", "5 dtk"),
                                selectedIndex = pauseIdx,
                                onSelected = { idx ->
                                    val ms = pauseOpts[idx]
                                    atPauseMs = ms
                                    atPrefs.setAutoTapHumanPauseMs(ms)
                                    com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                },
                                testTagPrefix = "feature_auto_tap_pause_dur",
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        WakanaButton(
                            text = "Reset titik ke 1 tengah & posisi bilah",
                            primary = false,
                            onClick = {
                                atPrefs.setAutoTapTargets(listOf(0.50f to 0.50f))
                                atPrefs.setAutoTapBarPos(0.04f, 0.28f)
                                atCount = 1
                                com.wakanakinme.aiservise.overlay.OverlayService.syncOrStop(atContext)
                                com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                viewModel.emitToast("Titik & posisi Auto Tap direset.")
                            },
                            modifier = Modifier.testTag("feature_auto_tap_reset_btn"),
                        )
                    }
                }
            }
        }

        proSuiteItems(onToast = { viewModel.emitToast(it) })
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
    val context = LocalContext.current
    val creatorName = stringResource(R.string.creator_name)
    val creatorEmail = stringResource(R.string.creator_email)
    val creatorGithub = stringResource(R.string.creator_github)

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportSettingsToUri(uri)
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importSettingsFromUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // App Brand Card Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.profile_default),
                contentDescription = stringResource(R.string.cd_profile_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, WakanaPalette.GlassEdgeTop, CircleShape),
            )
            Spacer(modifier = Modifier.width(16.dp))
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

        // Creator Info & Bug Report Card (Khimdev)
        WakanaCard {
            WakanaSectionTitle("Pembuat & Laporan Bug")
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.profile_khimdev),
                    contentDescription = stringResource(R.string.cd_creator_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, WakanaPalette.GlassEdgeTop, CircleShape),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = creatorName,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = WakanaPalette.White,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Developer Wakana Kinme Ai Servise",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }
            }

            WakanaHairline()

            // Email link row
            CreatorLinkRow(
                icon = Icons.Outlined.Email,
                label = "Email laporan bug",
                value = creatorEmail,
                testTag = "creator_email_row",
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Email Khimdev", creatorEmail))
                    val mail = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:$creatorEmail?subject=${Uri.encode("Laporan Bug Wakana Kinme v${state.versionName}")}")
                    }
                    try {
                        context.startActivity(mail)
                    } catch (_: Throwable) {
                        viewModel.emitToast("Email $creatorEmail disalin ke papan klip")
                    }
                },
            )

            Spacer(modifier = Modifier.height(8.dp))

            // GitHub link row
            CreatorLinkRow(
                icon = Icons.Outlined.Code,
                label = "Repositori GitHub",
                value = creatorGithub,
                testTag = "creator_github_row",
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(creatorGithub)))
                    } catch (_: Throwable) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("GitHub Khimdev", creatorGithub))
                        viewModel.emitToast("Tautan GitHub disalin")
                    }
                },
            )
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
            WakanaSectionTitle(stringResource(R.string.backup_section_title))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.backup_section_desc),
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
            Spacer(modifier = Modifier.height(12.dp))
            WakanaButton(
                text = stringResource(R.string.backup_export_json),
                primary = true,
                onClick = { exportJsonLauncher.launch("wakana-kinme-settings.json") },
                modifier = Modifier.testTag("profile_export_json_button"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            WakanaButton(
                text = stringResource(R.string.backup_import_json),
                primary = false,
                onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.testTag("profile_import_json_button"),
            )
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

@Composable
private fun CreatorLinkRow(
    icon: ImageVector,
    label: String,
    value: String,
    testTag: String,
    trailingIcon: ImageVector = Icons.AutoMirrored.Rounded.OpenInNew,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, WakanaPalette.Line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = WakanaPalette.White,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = WakanaPalette.Mist,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = WakanaPalette.Silver,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun copyTextToClipboard(
    context: Context,
    text: String,
    clipLabel: String,
    onToast: (String) -> Unit,
) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
    onToast("$clipLabel disalin ke papan klip")
}

private fun openExternalUrl(
    context: Context,
    url: String,
    clipLabel: String,
    onToast: (String) -> Unit,
) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Throwable) {
        copyTextToClipboard(context, url, clipLabel, onToast)
    }
}
