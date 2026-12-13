package com.wakanakinme.aiservise.launcher

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.ui.graphics.graphicsLayer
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
        const val EXTRA_PICK_WIDGET_PHOTO = "pick_widget_photo"
    }

    private var isHomeModeState by mutableStateOf(false)
    private var pickPhotoRequestId by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        applyMaxDisplayRefreshRate()
        handleLaunchIntent(intent)
        setContent {
            WakanaTheme {
                IosLauncherScreen(
                    isHomeMode = isHomeModeState,
                    pickPhotoRequestId = pickPhotoRequestId,
                    onExitPreview = { finish() },
                    onOpenWakana = {
                        startActivity(Intent(this, MainActivity::class.java))
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyMaxDisplayRefreshRate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        isHomeModeState = intent?.hasCategory(Intent.CATEGORY_HOME) == true &&
            !intent.getBooleanExtra(EXTRA_PREVIEW_ONLY, false)
        if (intent?.getBooleanExtra(EXTRA_PICK_WIDGET_PHOTO, false) == true) {
            intent.removeExtra(EXTRA_PICK_WIDGET_PHOTO)
            pickPhotoRequestId++
        }
    }

    private fun applyMaxDisplayRefreshRate() {
        try {
            val activeDisplay = if (Build.VERSION.SDK_INT >= 30) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = bestMode.modeId
                preferredRefreshRate = bestMode.refreshRate
            }
        } catch (_: Throwable) {
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun IosLauncherScreen(
    isHomeMode: Boolean,
    pickPhotoRequestId: Int,
    onExitPreview: () -> Unit,
    onOpenWakana: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()

    var themeMode by remember { mutableIntStateOf(prefs.launcherThemeMode()) }
    var systemBarStyle by remember { mutableIntStateOf(prefs.launcherSystemBarStyle()) }
    var specLayout by remember { mutableIntStateOf(prefs.launcherSpecLayout()) }
    var refreshMs by remember { mutableIntStateOf(prefs.launcherRefreshIntervalMs()) }
    var iconStyle by remember { mutableIntStateOf(prefs.launcherIconStyle()) }
    var tintIdx by remember { mutableIntStateOf(prefs.launcherTintIndex()) }
    var wallpaperIdx by remember { mutableIntStateOf(prefs.launcherWallpaper()) }
    var homeAliasEnabled by remember { mutableStateOf(prefs.iosLauncherHomeEnabled()) }

    var wClock by remember { mutableStateOf(prefs.launcherWidgetClock()) }
    var wTelemetry by remember { mutableStateOf(prefs.launcherWidgetTelemetry()) }
    var wAtAGlance by remember { mutableStateOf(prefs.launcherWidgetAtAGlance()) }
    var wWaifu by remember { mutableStateOf(prefs.launcherWidgetWaifu()) }
    var wNetwork by remember { mutableStateOf(prefs.launcherWidgetNetwork()) }
    var wCores by remember { mutableStateOf(prefs.launcherWidgetCores()) }
    var wControls by remember { mutableStateOf(prefs.launcherWidgetControls()) }
    var wMedia by remember { mutableStateOf(prefs.launcherWidgetMedia()) }
    var wPhoto by remember { mutableStateOf(prefs.launcherWidgetPhoto()) }
    var photoAspect by remember { mutableIntStateOf(prefs.launcherPhotoAspect()) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    var photoVersion by remember { mutableIntStateOf(0) }

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var extraPages by remember { mutableIntStateOf(prefs.launcherExtraPages()) }
    var appPageMap by remember { mutableStateOf(prefs.launcherAppPageMap()) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var customizeOpen by remember { mutableStateOf(false) }
    var activeAppMenu by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var moveAppTarget by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var addToPageTarget by remember { mutableStateOf<Int?>(null) }
    var openCategory by remember { mutableStateOf<Pair<String, List<LauncherAppEntry>>?>(null) }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    CustomImageStore.saveWallpaperFromUri(context, uri)
                }
                if (ok) {
                    wallpaperIdx = 6
                    prefs.setLauncherWallpaper(6)
                    wallpaperVersion++
                    Toast.makeText(context, "Wallpaper kustom diterapkan", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Gagal memuat gambar wallpaper", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val widgetPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    CustomImageStore.saveWidgetPhotoFromUri(context, uri)
                }
                if (ok) {
                    wPhoto = true
                    prefs.setLauncherWidgetPhoto(true)
                    photoVersion++
                    withContext(Dispatchers.IO) { IosWidgetUpdater.refreshAll(context) }
                    Toast.makeText(context, "Foto widget diperbarui", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Gagal memuat foto widget", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(pickPhotoRequestId) {
        if (pickPhotoRequestId > 0) {
            widgetPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                themeMode = prefs.launcherThemeMode()
                systemBarStyle = prefs.launcherSystemBarStyle()
                specLayout = prefs.launcherSpecLayout()
                refreshMs = prefs.launcherRefreshIntervalMs()
                iconStyle = prefs.launcherIconStyle()
                tintIdx = prefs.launcherTintIndex()
                wallpaperIdx = prefs.launcherWallpaper()
                homeAliasEnabled = prefs.iosLauncherHomeEnabled()
                wClock = prefs.launcherWidgetClock()
                wTelemetry = prefs.launcherWidgetTelemetry()
                wAtAGlance = prefs.launcherWidgetAtAGlance()
                wWaifu = prefs.launcherWidgetWaifu()
                wNetwork = prefs.launcherWidgetNetwork()
                wCores = prefs.launcherWidgetCores()
                wControls = prefs.launcherWidgetControls()
                wMedia = prefs.launcherWidgetMedia()
                wPhoto = prefs.launcherWidgetPhoto()
                photoAspect = prefs.launcherPhotoAspect()
                extraPages = prefs.launcherExtraPages()
                appPageMap = prefs.launcherAppPageMap()
                wallpaperVersion++
                photoVersion++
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

    val activeWidgetCount = (if (wPhoto) 1 else 0) +
        (if (wClock || wTelemetry) 1 else 0) +
        (if (wTelemetry) 1 else 0) +
        (if (wAtAGlance) 1 else 0) +
        (if (wWaifu) 1 else 0) +
        (if (wNetwork) 1 else 0) +
        (if (wCores) 1 else 0) +
        (if (wControls) 1 else 0) +
        (if (wMedia) 1 else 0)
    val hasAnyWidget = activeWidgetCount > 0

    val page0AppCap = when {
        activeWidgetCount >= 4 -> 8
        activeWidgetCount >= 1 -> 12
        else -> 20
    }

    val appPages = remember(nonDockApps, page0AppCap, extraPages, appPageMap) {
        val unassigned = ArrayList<LauncherAppEntry>()
        var maxRequestedPage = 0
        for (app in nonDockApps) {
            val p = appPageMap[app.packageName]
            if (p != null) {
                if (p > maxRequestedPage) maxRequestedPage = p
            } else {
                unassigned.add(app)
            }
        }
        val seqPages = ArrayList<MutableList<LauncherAppEntry>>()
        val firstSlice = unassigned.take(page0AppCap)
        seqPages.add(firstSlice.toMutableList())
        var offset = firstSlice.size
        while (offset < unassigned.size) {
            val end = minOf(unassigned.size, offset + 20)
            seqPages.add(unassigned.subList(offset, end).toMutableList())
            offset = end
        }
        val totalHomePages = maxOf(seqPages.size, maxRequestedPage + 1) + extraPages
        val pages = ArrayList<MutableList<LauncherAppEntry>>(totalHomePages)
        for (i in 0 until totalHomePages) {
            pages.add(if (i < seqPages.size) seqPages[i] else ArrayList())
        }
        for (app in nonDockApps) {
            val p = appPageMap[app.packageName] ?: continue
            if (p in 0 until pages.size) {
                pages[p].add(app)
            }
        }
        pages.map { it.toList() }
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

    IosLiquidWallpaper(presetIndex = wallpaperIdx, customWallpaperVersion = wallpaperVersion) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp),
        ) {
            // Optional themed top system icon bar (iPhone 18 / Android 17-18 / Waifu / Minimal)
            Box(modifier = Modifier.padding(top = 6.dp)) {
                LauncherSystemIconBar(
                    barStyle = systemBarStyle,
                    onClickSettings = { customizeOpen = true },
                )
            }

            // Action pills row leaving clear space for camera cutout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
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
                    icon = Icons.Rounded.Add,
                    label = "+ Halaman",
                    onClick = {
                        if (extraPages >= 12) {
                            Toast.makeText(context, "Maksimal 12 halaman tambahan", Toast.LENGTH_SHORT).show()
                        } else {
                            val nextExtras = extraPages + 1
                            extraPages = nextExtras
                            prefs.setLauncherExtraPages(nextExtras)
                            val newPageIdx = appPages.size
                            scope.launch {
                                pagerState.animateScrollToPage(newPageIdx)
                            }
                            Toast.makeText(context, "Halaman ${newPageIdx + 1} dibuat", Toast.LENGTH_SHORT).show()
                        }
                    },
                    testTag = "launcher_add_page_button",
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
                        val showEmptyCard: @Composable () -> Unit = {
                            IosGlassWidgetCard(themeMode = themeMode, modifier = Modifier.widthIn(max = 320.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Halaman ${page + 1}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WakanaPalette.White,
                                    )
                                    Text(
                                        text = "Halaman baru masih kosong. Tambahkan aplikasi atau tahan ikon di halaman lain untuk memindahkannya ke sini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WakanaPalette.Mist,
                                        textAlign = TextAlign.Center,
                                    )
                                    WakanaButton(
                                        text = "Tambah Aplikasi ke Halaman Ini",
                                        primary = true,
                                        onClick = { addToPageTarget = page },
                                        modifier = Modifier.testTag("launcher_fill_page_button"),
                                    )
                                    if (extraPages > 0) {
                                        WakanaButton(
                                            text = "Hapus Halaman Kosong",
                                            primary = false,
                                            onClick = {
                                                val dec = (extraPages - 1).coerceAtLeast(0)
                                                extraPages = dec
                                                prefs.setLauncherExtraPages(dec)
                                                scope.launch {
                                                    pagerState.animateScrollToPage((page - 1).coerceAtLeast(0))
                                                }
                                            },
                                            modifier = Modifier.testTag("launcher_remove_empty_page_button"),
                                        )
                                    }
                                }
                            }
                        }

                        if (page == 0 && hasAnyWidget) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                item(key = "page0_widgets", span = { GridItemSpan(4) }) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        IosLauncherWidgetsSection(
                                            themeMode = themeMode,
                                            specLayout = specLayout,
                                            refreshIntervalMs = refreshMs,
                                            showClock = wClock,
                                            showTelemetry = wTelemetry,
                                            showAtAGlance = wAtAGlance,
                                            showWaifu = wWaifu,
                                            showNetwork = wNetwork,
                                            showCores = wCores,
                                            showControls = wControls,
                                            showMedia = wMedia,
                                            showPhoto = wPhoto,
                                            photoAspect = photoAspect,
                                            photoVersion = photoVersion,
                                            onOpenWakana = onOpenWakana,
                                            onPickWidgetPhoto = {
                                                widgetPhotoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            onToast = {
                                                Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                            },
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                                if (appsOnPage.isEmpty()) {
                                    item(key = "page0_empty", span = { GridItemSpan(4) }) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            showEmptyCard()
                                        }
                                    }
                                } else {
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
                        } else if (appsOnPage.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                showEmptyCard()
                            }
                        } else {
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
                            themeMode = themeMode,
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
            val dockFillColors = when (themeMode) {
                1 -> listOf(Color(0x3820354F), Color(0x220E1624))
                2 -> listOf(Color(0x3B442144), Color(0x24130D1B))
                else -> listOf(Color(0x38FFFFFF), Color(0x1D0E1218))
            }
            val dockRimColors = when (themeMode) {
                1 -> listOf(Color(0x667FD0FF), Color(0x1880A8FF))
                2 -> listOf(Color(0x6DFF9CE3), Color(0x188CEBFF))
                else -> listOf(Color(0x66FFFFFF), Color(0x18FFFFFF))
            }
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
                        .background(Brush.verticalGradient(colors = dockFillColors))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(colors = dockRimColors),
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
                        text = "Pindahkan ke Halaman…",
                        primary = false,
                        onClick = {
                            activeAppMenu = null
                            moveAppTarget = app
                        },
                    )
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

    // Move app to specific page dialog
    moveAppTarget?.let { app ->
        AlertDialog(
            onDismissRequest = { moveAppTarget = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = "Pindah ${app.label} ke…", color = WakanaPalette.White)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    appPages.indices.forEach { pIdx ->
                        WakanaButton(
                            text = "Halaman ${pIdx + 1}",
                            primary = appPageMap[app.packageName] == pIdx,
                            onClick = {
                                prefs.setLauncherAppPage(app.packageName, pIdx)
                                appPageMap = prefs.launcherAppPageMap()
                                moveAppTarget = null
                                scope.launch { pagerState.animateScrollToPage(pIdx) }
                            },
                        )
                    }
                    WakanaButton(
                        text = "+ Buat Halaman Baru & Pindahkan",
                        primary = false,
                        onClick = {
                            val newIdx = appPages.size
                            prefs.setLauncherAppPage(app.packageName, newIdx)
                            appPageMap = prefs.launcherAppPageMap()
                            moveAppTarget = null
                            scope.launch { pagerState.animateScrollToPage(newIdx) }
                        },
                    )
                    if (appPageMap.containsKey(app.packageName)) {
                        WakanaButton(
                            text = "Kembalikan Urutan Otomatis",
                            primary = false,
                            onClick = {
                                prefs.setLauncherAppPage(app.packageName, null)
                                appPageMap = prefs.launcherAppPageMap()
                                moveAppTarget = null
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveAppTarget = null }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Pick app to add onto custom page
    addToPageTarget?.let { targetPage ->
        AlertDialog(
            onDismissRequest = { addToPageTarget = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = "Tambah ke Halaman ${targetPage + 1}", color = WakanaPalette.White)
            },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 340.dp),
                ) {
                    items(nonDockApps, key = { "add_${it.packageName}/${it.activityName}" }) { app ->
                        IosAppIconTile(
                            app = app,
                            showLabel = true,
                            onClick = {
                                val prevPopulated = appPages.size - extraPages
                                prefs.setLauncherAppPage(app.packageName, targetPage)
                                appPageMap = prefs.launcherAppPageMap()
                                if (targetPage >= prevPopulated && extraPages > 0) {
                                    val delta = targetPage - prevPopulated + 1
                                    val dec = (extraPages - delta).coerceAtLeast(0)
                                    extraPages = dec
                                    prefs.setLauncherExtraPages(dec)
                                }
                                addToPageTarget = null
                                Toast.makeText(context, "${app.label} dipindah ke Halaman ${targetPage + 1}", Toast.LENGTH_SHORT).show()
                            },
                            onLongClick = {},
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addToPageTarget = null }) {
                    Text("Tutup", color = WakanaPalette.White)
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
                WakanaSectionTitle("Tema Launcher, Android 17/18, Waifu & iPhone 18")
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
                    text = "Tema Visual Launcher",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                                iconStyle = IosIconRenderer.STYLE_ANDROID_18
                                prefs.setLauncherIconStyle(IosIconRenderer.STYLE_ANDROID_18)
                                if (wallpaperIdx !in listOf(6, 7)) {
                                    wallpaperIdx = 7
                                    prefs.setLauncherWallpaper(7)
                                }
                            }
                            2 -> {
                                iconStyle = IosIconRenderer.STYLE_WAIFU_PASTEL
                                prefs.setLauncherIconStyle(IosIconRenderer.STYLE_WAIFU_PASTEL)
                                if (wallpaperIdx !in listOf(5, 6, 8)) {
                                    wallpaperIdx = 8
                                    prefs.setLauncherWallpaper(8)
                                }
                            }
                            else -> {
                                iconStyle = IosIconRenderer.STYLE_DARK_GLASS
                                prefs.setLauncherIconStyle(IosIconRenderer.STYLE_DARK_GLASS)
                            }
                        }
                    },
                    testTagPrefix = "launcher_sheet_theme",
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Gaya Icon Bar Sistem",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                                .clickable {
                                    systemBarStyle = idx
                                    prefs.setLauncherSystemBarStyle(idx)
                                }
                                .testTag("launcher_sheet_sys_bar_$idx")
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
                    text = "Gaya ikon aplikasi (Opsional)",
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
                    IosIconRenderer.STYLE_LABELS.forEachIndexed { idx, label ->
                        val selected = idx == iconStyle
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0xFFF3F5F8) else Color(0x1EFFFFFF))
                                .clickable {
                                    iconStyle = idx
                                    prefs.setLauncherIconStyle(idx)
                                }
                                .testTag("launcher_sheet_icon_style_$idx")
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
                                    if (idx == 6 && !CustomImageStore.hasCustomWallpaper(context)) {
                                        wallpaperPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    } else {
                                        wallpaperIdx = idx
                                        prefs.setLauncherWallpaper(idx)
                                    }
                                }
                                .testTag("launcher_sheet_wallpaper_$idx")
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
                Spacer(modifier = Modifier.height(8.dp))
                WakanaButton(
                    text = "Pilih Wallpaper dari Galeri",
                    primary = false,
                    onClick = {
                        wallpaperPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("launcher_sheet_pick_wallpaper"),
                )

                WakanaHairline()
                WakanaSectionTitle("Widget di Beranda Launcher")
                Text(
                    text = "Tata Letak Widget Info & Spesifikasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSegmented(
                    options = IosLauncherManager.SPEC_LAYOUT_LABELS,
                    selectedIndex = specLayout,
                    onSelected = { idx ->
                        specLayout = idx
                        prefs.setLauncherSpecLayout(idx)
                    },
                    testTagPrefix = "launcher_sheet_spec_layout",
                )
                Spacer(modifier = Modifier.height(10.dp))
                val refreshChoices = listOf(2000, 2500, 3000, 4000)
                val refreshLabels = listOf("2.0d", "2.5d", "3.0d", "4.0d")
                Text(
                    text = "Interval Muat Ulang Info (Hemat Baterai)",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WakanaSegmented(
                    options = refreshLabels,
                    selectedIndex = refreshChoices.indexOfFirst { it >= refreshMs }.let { if (it >= 0) it else 1 },
                    onSelected = { idx ->
                        refreshMs = refreshChoices[idx]
                        prefs.setLauncherRefreshIntervalMs(refreshMs)
                    },
                    testTagPrefix = "launcher_sheet_refresh_ms",
                )
                Spacer(modifier = Modifier.height(8.dp))

                WakanaSwitchRow(
                    title = "Widget Jam & Kalender",
                    subtitle = null,
                    checked = wClock,
                    onCheckedChange = { wClock = it; prefs.setLauncherWidgetClock(it) },
                )
                WakanaSwitchRow(
                    title = "Widget Ring & Info Spesifikasi HP (4×4 / Panjang)",
                    subtitle = "Model HP, Hz maks layar, ring Baterai/RAM/CPU/GPU, Watt, °C, V, FPS & Bersih RAM.",
                    checked = wTelemetry,
                    onCheckedChange = { wTelemetry = it; prefs.setLauncherWidgetTelemetry(it) },
                )
                WakanaSwitchRow(
                    title = "Widget Android 17/18 At-a-Glance",
                    subtitle = "Tanggal Expressive Material 18 + chip cepat RAM, Firewall, Senter & Baterai.",
                    checked = wAtAGlance,
                    onCheckedChange = { wAtAGlance = it; prefs.setLauncherWidgetAtAGlance(it) },
                    switchTestTag = "launcher_sheet_w_at_a_glance",
                )
                WakanaSwitchRow(
                    title = "Widget Waifu Companion",
                    subtitle = "Kartu companion Sakura Glass dengan status baterai, RAM & tombol bersihkan RAM.",
                    checked = wWaifu,
                    onCheckedChange = { wWaifu = it; prefs.setLauncherWidgetWaifu(it) },
                    switchTestTag = "launcher_sheet_w_waifu",
                )
                WakanaSwitchRow(
                    title = "Widget Jaringan (Ping, Unduh, Unggah + RAM)",
                    subtitle = null,
                    checked = wNetwork,
                    onCheckedChange = { wNetwork = it; prefs.setLauncherWidgetNetwork(it) },
                    switchTestTag = "launcher_sheet_w_network",
                )
                WakanaSwitchRow(
                    title = "Widget CPU & GPU Tiap Core",
                    subtitle = "Aktifkan Shizuku, ADB, atau Root agar beban (%) & MHz tiap core tampil live.",
                    checked = wCores,
                    onCheckedChange = { wCores = it; prefs.setLauncherWidgetCores(it) },
                    switchTestTag = "launcher_sheet_w_cores",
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
                WakanaSwitchRow(
                    title = "Widget Foto Liquid Glass",
                    subtitle = "Mendukung ukuran 4×4, 6×4 (lebar), dan 4×6 (tinggi).",
                    checked = wPhoto,
                    onCheckedChange = { wPhoto = it; prefs.setLauncherWidgetPhoto(it) },
                    switchTestTag = "launcher_sheet_w_photo",
                )
                if (wPhoto) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ukuran Widget Foto",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSegmented(
                        options = IosLauncherManager.PHOTO_ASPECT_LABELS,
                        selectedIndex = photoAspect,
                        onSelected = { idx ->
                            photoAspect = idx
                            prefs.setLauncherPhotoAspect(idx)
                        },
                        testTagPrefix = "launcher_sheet_photo_aspect",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaButton(
                        text = "Ganti Foto Widget dari Galeri",
                        primary = false,
                        onClick = {
                            widgetPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("launcher_sheet_pick_widget_photo"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                WakanaButton(
                    text = "+ Buat Halaman Baru di Launcher",
                    primary = false,
                    onClick = {
                        if (extraPages >= 12) {
                            Toast.makeText(context, "Maksimal 12 halaman tambahan", Toast.LENGTH_SHORT).show()
                        } else {
                            val nextExtras = extraPages + 1
                            extraPages = nextExtras
                            prefs.setLauncherExtraPages(nextExtras)
                            val newPageIdx = appPages.size
                            customizeOpen = false
                            scope.launch { pagerState.animateScrollToPage(newPageIdx) }
                        }
                    },
                    modifier = Modifier.testTag("launcher_sheet_add_page_button"),
                )
                Spacer(modifier = Modifier.height(8.dp))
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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "iconPressScale",
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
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
    themeMode: Int,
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
                    themeMode = themeMode,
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
