package com.wakanakinme.aiservise.launcher

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Optional iPhone 17 / 18 Pro Max Liquid Glass Home Launcher.
 * Only handles system Home button presses when the user explicitly opts in via
 * [IosLauncherManager.setHomeLauncherEnabled].
 */
class IosLauncherActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PREVIEW_ONLY = "preview_only"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val isHomeMode = intent?.hasCategory(Intent.CATEGORY_HOME) == true &&
            !intent.getBooleanExtra(EXTRA_PREVIEW_ONLY, false)
        setContent {
            WakanaTheme {
                IosLauncherScreen(
                    isHomeMode = isHomeMode,
                    onExitPreview = { finish() },
                    onOpenWakana = {
                        startActivity(Intent(this, MainActivity::class.java))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun IosLauncherScreen(
    isHomeMode: Boolean,
    onExitPreview: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()

    var iconStyle by remember { mutableIntStateOf(prefs.launcherIconStyle()) }
    var tintIdx by remember { mutableIntStateOf(prefs.launcherTintIndex()) }
    var wallpaperIdx by remember { mutableIntStateOf(prefs.launcherWallpaper()) }
    var homeAliasEnabled by remember { mutableStateOf(prefs.iosLauncherHomeEnabled()) }

    var wClock by remember { mutableStateOf(prefs.launcherWidgetClock()) }
    var wTelemetry by remember { mutableStateOf(prefs.launcherWidgetTelemetry()) }
    var wControls by remember { mutableStateOf(prefs.launcherWidgetControls()) }
    var wMedia by remember { mutableStateOf(prefs.launcherWidgetMedia()) }

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var customizeOpen by remember { mutableStateOf(false) }
    var activeAppMenu by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var openCategory by remember { mutableStateOf<Pair<String, List<LauncherAppEntry>>?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                iconStyle = prefs.launcherIconStyle()
                tintIdx = prefs.launcherTintIndex()
                wallpaperIdx = prefs.launcherWallpaper()
                homeAliasEnabled = prefs.iosLauncherHomeEnabled()
                wClock = prefs.launcherWidgetClock()
                wTelemetry = prefs.launcherWidgetTelemetry()
                wControls = prefs.launcherWidgetControls()
                wMedia = prefs.launcherWidgetMedia()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(iconStyle, tintIdx) {
        val loaded = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, iconStyle, tintIdx)
        }
        allApps = loaded
        dockApps = IosLauncherManager.resolveDockApps(context, loaded)
    }

    val nonDockApps = remember(allApps, dockApps) {
        val dockSet = dockApps.map { it.packageName }.toSet()
        allApps.filter { it.packageName !in dockSet }
    }

    val page0AppCap = when {
        (wClock || wTelemetry) && wControls && wMedia -> 4
        (wClock || wTelemetry) && (wControls || wMedia) -> 8
        wClock || wTelemetry || wControls || wMedia -> 12
        else -> 20
    }

    val appPages = remember(nonDockApps, page0AppCap) {
        val pages = ArrayList<List<LauncherAppEntry>>()
        val firstSlice = nonDockApps.take(page0AppCap)
        pages.add(firstSlice)
        var offset = firstSlice.size
        while (offset < nonDockApps.size) {
            val end = minOf(nonDockApps.size, offset + 20)
            pages.add(nonDockApps.subList(offset, end))
            offset = end
        }
        pages
    }

    val totalPages = appPages.size + 1 // +1 for App Library
    val pagerState = rememberPagerState(pageCount = { totalPages.coerceAtLeast(2) })

    BackHandler {
        when {
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            openCategory != null -> openCategory = null
            activeAppMenu != null -> activeAppMenu = null
            customizeOpen -> customizeOpen = false
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
            !isHomeMode -> onExitPreview()
        }
    }

    IosLiquidWallpaper(presetIndex = wallpaperIdx) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp),
        ) {
            // Top bar leaving generous space for Dynamic Island / camera notch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTopPill(
                    icon = Icons.Rounded.Tune,
                    label = "Atur",
                    onClick = { customizeOpen = true },
                    testTag = "launcher_customize_button",
                )
                GlassTopPill(
                    icon = if (isHomeMode) Icons.Rounded.Apps else Icons.Rounded.Home,
                    label = if (isHomeMode) "Wakana" else "Keluar",
                    onClick = {
                        if (isHomeMode) onOpenWakana() else onExitPreview()
                    },
                    testTag = "launcher_exit_button",
                )
            }

            if (searchOpen) {
                SpotlightSearchOverlay(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    apps = allApps,
                    onLaunch = {
                        IosLauncherManager.launchApp(context, it)
                        searchOpen = false
                        searchQuery = ""
                    },
                    onLongPress = { activeAppMenu = it },
                    onClose = {
                        searchOpen = false
                        searchQuery = ""
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                ) { page ->
                    if (page < appPages.size) {
                        val appsOnPage = appPages[page]
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (page == 0 && (wClock || wTelemetry || wControls || wMedia)) {
                                IosLauncherWidgetsSection(
                                    showClock = wClock,
                                    showTelemetry = wTelemetry,
                                    showControls = wControls,
                                    showMedia = wMedia,
                                    onOpenWakana = onOpenWakana,
                                    onToast = {
                                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                    },
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(appsOnPage, key = { "${it.packageName}/${it.activityName}" }) { app ->
                                    IosAppIconTile(
                                        app = app,
                                        showLabel = true,
                                        onClick = { IosLauncherManager.launchApp(context, app) },
                                        onLongClick = { activeAppMenu = app },
                                    )
                                }
                            }
                        }
                    } else {
                        AppLibraryPage(
                            allApps = allApps,
                            onOpenCategory = { cat, list -> openCategory = cat to list },
                            onLaunch = { IosLauncherManager.launchApp(context, it) },
                            onLongPress = { activeAppMenu = it },
                        )
                    }
                }
            }

            // Page indicator dots + Spotlight Search pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF))
                        .border(1.dp, Color(0x40FFFFFF), CircleShape)
                        .clickable { searchOpen = !searchOpen }
                        .testTag("launcher_spotlight_pill")
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari aplikasi",
                            tint = WakanaPalette.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pagerState.currentPage == totalPages - 1) "Perpustakaan" else "Cari",
                            style = MaterialTheme.typography.labelMedium,
                            color = WakanaPalette.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until totalPages) {
                        val active = i == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .size(if (active) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (active) WakanaPalette.White else Color(0x4DFFFFFF)),
                        )
                    }
                }
            }

            // Floating Frosted Liquid Glass Dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dockShape = RoundedCornerShape(30.dp)
                Row(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x38FFFFFF), Color(0x1D0E1218)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0x66FFFFFF), Color(0x18FFFFFF)),
                            ),
                            shape = dockShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dockApps.forEach { app ->
                        IosAppIconTile(
                            app = app,
                            showLabel = false,
                            onClick = { IosLauncherManager.launchApp(context, app) },
                            onLongClick = { activeAppMenu = app },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    // App Library Category Expansion Modal
    openCategory?.let { (catName, apps) ->
        AlertDialog(
            onDismissRequest = { openCategory = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = catName, color = WakanaPalette.White)
            },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 360.dp),
                ) {
                    items(apps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                        IosAppIconTile(
                            app = app,
                            showLabel = true,
                            onClick = {
                                openCategory = null
                                IosLauncherManager.launchApp(context, app)
                            },
                            onLongClick = { activeAppMenu = app },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openCategory = null }) {
                    Text("Tutup", color = WakanaPalette.White)
                }
            },
        )
    }

    // Long-press app action dialog
    activeAppMenu?.let { app ->
        val inDock = dockApps.any { it.packageName == app.packageName }
        AlertDialog(
            onDismissRequest = { activeAppMenu = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = app.label, color = WakanaPalette.White)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakanaButton(
                        text = "Buka aplikasi",
                        primary = true,
                        onClick = {
                            activeAppMenu = null
                            IosLauncherManager.launchApp(context, app)
                        },
                    )
                    WakanaButton(
                        text = if (inDock) "Keluarkan dari Dock" else "Sematkan ke Dock",
                        primary = false,
                        onClick = {
                            val current = dockApps.map { it.packageName }.toMutableList()
                            if (inDock) {
                                current.removeAll { it == app.packageName }
                            } else {
                                if (current.size >= 4) current.removeAt(current.lastIndex)
                                current.add(app.packageName)
                            }
                            prefs.setLauncherDockPackages(current)
                            dockApps = IosLauncherManager.resolveDockApps(context, allApps)
                            activeAppMenu = null
                        },
                    )
                    if (IosLauncherManager.canPinShortcut(context)) {
                        WakanaButton(
                            text = "Pasang Ikon iOS ke Beranda HP",
                            primary = false,
                            onClick = {
                                val ok = IosLauncherManager.pinStyledAppShortcut(
                                    context,
                                    app.packageName,
                                    iconStyle,
                                    tintIdx,
                                )
                                activeAppMenu = null
                                Toast.makeText(
                                    context,
                                    if (ok) "Konfirmasi pemasangan ikon di layar beranda" else "Launcher HP tidak mendukung pintasan semat",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )
                    }
                    WakanaButton(
                        text = "Info aplikasi",
                        primary = false,
                        onClick = {
                            activeAppMenu = null
                            IosLauncherManager.openAppInfo(context, app.packageName)
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeAppMenu = null }) {
                    Text("Batal", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Customize Launcher, Icons, Wallpaper & Widgets Sheet
    if (customizeOpen) {
        ModalBottomSheet(
            onDismissRequest = { customizeOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xF50E121A),
            contentColor = WakanaPalette.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                WakanaSectionTitle("Launcher & Ikon iPhone 17/18 Pro Max")
                Spacer(modifier = Modifier.height(8.dp))

                WakanaSwitchRow(
                    title = "Aktifkan sebagai Beranda HP (Opsional)",
                    subtitle = "Saat mati, tombol Home tetap membuka launcher bawaan HP Anda seperti biasa.",
                    checked = homeAliasEnabled,
                    onCheckedChange = { on ->
                        homeAliasEnabled = on
                        IosLauncherManager.setHomeLauncherEnabled(context, on)
                        if (on) {
                            IosLauncherManager.openHomeSettings(context)
                        }
                    },
                    switchTestTag = "launcher_sheet_home_switch",
                )

                WakanaHairline()
                Text(
                    text = "Gaya ikon aplikasi (Opsional)",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSegmented(
                    options = IosIconRenderer.STYLE_LABELS,
                    selectedIndex = iconStyle,
                    onSelected = { idx ->
                        iconStyle = idx
                        prefs.setLauncherIconStyle(idx)
                    },
                    testTagPrefix = "launcher_sheet_icon_style",
                )

                if (iconStyle == IosIconRenderer.STYLE_TINTED_GLASS) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Warna Tinted Glass",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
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
                    text = "Wallpaper Liquid Glass",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 3,
                ) {
                    IosLauncherManager.WALLPAPER_LABELS.forEachIndexed { idx, label ->
                        val selected = idx == wallpaperIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0xFFF3F5F8) else Color(0x1EFFFFFF))
                                .clickable {
                                    wallpaperIdx = idx
                                    prefs.setLauncherWallpaper(idx)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label.substringBefore(" "),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) WakanaPalette.Black else WakanaPalette.White,
                                maxLines = 1,
                            )
                        }
                    }
                }

                WakanaHairline()
                WakanaSectionTitle("Widget di Beranda Launcher")
                WakanaSwitchRow(
                    title = "Widget Jam & Kalender iOS",
                    subtitle = null,
                    checked = wClock,
                    onCheckedChange = { wClock = it; prefs.setLauncherWidgetClock(it) },
                )
                WakanaSwitchRow(
                    title = "Widget Baterai, Watt, Suhu & FPS",
                    subtitle = null,
                    checked = wTelemetry,
                    onCheckedChange = { wTelemetry = it; prefs.setLauncherWidgetTelemetry(it) },
                )
                WakanaSwitchRow(
                    title = "Widget Kontrol Cepat Pro Max",
                    subtitle = null,
                    checked = wControls,
                    onCheckedChange = { wControls = it; prefs.setLauncherWidgetControls(it) },
                )
                WakanaSwitchRow(
                    title = "Widget Pemutar Musik",
                    subtitle = null,
                    checked = wMedia,
                    onCheckedChange = { wMedia = it; prefs.setLauncherWidgetMedia(it) },
                )

                Spacer(modifier = Modifier.height(10.dp))
                WakanaButton(
                    text = "Pilih Launcher Bawaan HP (Pengaturan)",
                    primary = false,
                    onClick = { IosLauncherManager.openHomeSettings(context) },
                )
                Spacer(modifier = Modifier.height(8.dp))
                WakanaButton(
                    text = "Buka Dasbor Wakana Kinme",
                    primary = true,
                    onClick = {
                        customizeOpen = false
                        onOpenWakana()
                    },
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun GlassTopPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Color(0x24FFFFFF))
            .border(1.dp, Color(0x38FFFFFF), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = WakanaPalette.White,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = WakanaPalette.White,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosAppIconTile(
    app: LauncherAppEntry,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(58.dp),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.label,
                fontSize = 11.sp,
                color = WakanaPalette.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AppLibraryPage(
    allApps: List<LauncherAppEntry>,
    onOpenCategory: (String, List<LauncherAppEntry>) -> Unit,
    onLaunch: (LauncherAppEntry) -> Unit,
    onLongPress: (LauncherAppEntry) -> Unit,
) {
    val grouped = remember(allApps) {
        allApps.groupBy { it.categoryGroup }.toList().sortedByDescending { it.second.size }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Perpustakaan Aplikasi",
            style = MaterialTheme.typography.titleLarge,
            color = WakanaPalette.White,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(grouped, key = { it.first }) { (cat, apps) ->
                IosGlassWidgetCard(
                    onClick = { onOpenCategory(cat, apps) },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelLarge,
                            color = WakanaPalette.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val top3 = apps.take(3)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            top3.forEach { item ->
                                Image(
                                    bitmap = item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onLaunch(item) },
                                )
                            }
                            if (apps.size > 3) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x28FFFFFF))
                                        .clickable { onOpenCategory(cat, apps) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+${apps.size - 3}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WakanaPalette.Silver,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightSearchOverlay(
    query: String,
    onQueryChange: (String) -> Unit,
    apps: List<LauncherAppEntry>,
    onLaunch: (LauncherAppEntry) -> Unit,
    onLongPress: (LauncherAppEntry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(query, apps) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Cari aplikasi…") },
                colors = wakanaFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("launcher_spotlight_input"),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pencarian",
                    tint = WakanaPalette.White,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                IosAppIconTile(
                    app = app,
                    showLabel = true,
                    onClick = { onLaunch(app) },
                    onLongClick = { onLongPress(app) },
                )
            }
        }
    }
}
