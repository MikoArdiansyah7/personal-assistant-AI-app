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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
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
    var iosRecentsEnabled by remember { mutableStateOf(prefs.iosRecentsEnabled()) }

    var wClock by remember { mutableStateOf(prefs.launcherWidgetClock()) }
    var wTelemetry by remember { mutableStateOf(prefs.launcherWidgetTelemetry()) }
    var wAtAGlance by remember { mutableStateOf(prefs.launcherWidgetAtAGlance()) }
    var wWaifu by remember { mutableStateOf(prefs.launcherWidgetWaifu()) }
    var wNetwork by remember { mutableStateOf(prefs.launcherWidgetNetwork()) }
    var wCores by remember { mutableStateOf(prefs.launcherWidgetCores()) }
    var wControls by remember { mutableStateOf(prefs.launcherWidgetControls()) }
    var wMedia by remember { mutableStateOf(prefs.launcherWidgetMedia()) }
    var wPhoto by remember { mutableStateOf(prefs.launcherWidgetPhoto()) }
    var wWeather by remember { mutableStateOf(prefs.launcherWidgetWeather()) }
    var wOnlineMusic by remember { mutableStateOf(prefs.launcherWidgetOnlineMusic()) }
    var widgetOrder by remember { mutableStateOf(prefs.launcherWidgetOrder()) }
    var widgetPageMap by remember { mutableStateOf(prefs.launcherWidgetPageMap()) }
    var photoAspect by remember { mutableIntStateOf(prefs.launcherPhotoAspect()) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    var photoVersion by remember { mutableIntStateOf(0) }

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var extraPages by remember { mutableIntStateOf(prefs.launcherExtraPages()) }
    var appPageMap by remember { mutableStateOf(prefs.launcherAppPageMap()) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var drawerSearchQuery by remember { mutableStateOf("") }
    var homeMenuOpen by remember { mutableStateOf(false) }
    var customizeOpen by remember { mutableStateOf(false) }
    var editingWidgets by remember { mutableStateOf(false) }
    var appCatalogTick by remember { mutableIntStateOf(0) }
    var computedAppPageCount by remember { mutableIntStateOf(1) }
    var pendingScrollPage by remember { mutableStateOf<Int?>(null) }
    var activeAppMenu by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var moveAppTarget by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var addToPageTarget by remember { mutableStateOf<Int?>(null) }
    var activeWidgetMenu by remember { mutableStateOf<String?>(null) }
    var moveWidgetTarget by remember { mutableStateOf<String?>(null) }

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
                iosRecentsEnabled = prefs.iosRecentsEnabled()
                wClock = prefs.launcherWidgetClock()
                wTelemetry = prefs.launcherWidgetTelemetry()
                wAtAGlance = prefs.launcherWidgetAtAGlance()
                wWaifu = prefs.launcherWidgetWaifu()
                wNetwork = prefs.launcherWidgetNetwork()
                wCores = prefs.launcherWidgetCores()
                wControls = prefs.launcherWidgetControls()
                wMedia = prefs.launcherWidgetMedia()
                wPhoto = prefs.launcherWidgetPhoto()
                wWeather = prefs.launcherWidgetWeather()
                wOnlineMusic = prefs.launcherWidgetOnlineMusic()
                widgetOrder = prefs.launcherWidgetOrder()
                widgetPageMap = prefs.launcherWidgetPageMap()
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

    LaunchedEffect(iconStyle, tintIdx, appCatalogTick) {
        val loaded = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, iconStyle, tintIdx)
        }
        allApps = loaded
        dockApps = IosLauncherManager.resolveDockApps(context, loaded)
    }

    val activeApps = allApps
    val nonDockApps = remember(activeApps, dockApps) {
        val dockSet = dockApps.map { it.packageName }.toSet()
        activeApps.filter { it.packageName !in dockSet }
    }

    val enabledWidgetIds = remember(
        wPhoto, wWeather, wOnlineMusic, wWaifu, wTelemetry, specLayout,
        wAtAGlance, wClock, wNetwork, wCores, wControls, wMedia, widgetOrder,
    ) {
        val activeSet = buildSet {
            if (wPhoto) add("photo")
            if (wWeather) add("weather")
            if (wOnlineMusic) add("music_online")
            if (wWaifu) add("waifu")
            if (wTelemetry && (specLayout == 1 || specLayout == 2)) add("specs44")
            if (wTelemetry && (specLayout == 0 || specLayout == 2)) add("rings")
            if (wAtAGlance) add("glance")
            if (wClock || (wTelemetry && specLayout == 0)) add("clock_row")
            if (wNetwork) add("network")
            if (wCores) add("cores")
            if (wControls) add("controls")
            if (wMedia) add("media")
        }
        widgetOrder.filter { it in activeSet } + activeSet.filter { it !in widgetOrder }
    }

    val hideWidgetById: (String) -> Unit = { id ->
        when (id) {
            "photo" -> { wPhoto = false; prefs.setLauncherWidgetPhoto(false) }
            "weather" -> { wWeather = false; prefs.setLauncherWidgetWeather(false) }
            "music_online" -> {
                wOnlineMusic = false
                prefs.setLauncherWidgetOnlineMusic(false)
                OnlineMusicEngine.setPoweredOn(context, false)
            }
            "waifu" -> { wWaifu = false; prefs.setLauncherWidgetWaifu(false) }
            "specs44" -> {
                if (specLayout == 2) {
                    specLayout = 0
                    prefs.setLauncherSpecLayout(0)
                } else {
                    wTelemetry = false
                    prefs.setLauncherWidgetTelemetry(false)
                }
            }
            "rings" -> {
                if (specLayout == 2) {
                    specLayout = 1
                    prefs.setLauncherSpecLayout(1)
                } else {
                    wTelemetry = false
                    prefs.setLauncherWidgetTelemetry(false)
                }
            }
            "glance" -> { wAtAGlance = false; prefs.setLauncherWidgetAtAGlance(false) }
            "clock_row" -> {
                wClock = false
                prefs.setLauncherWidgetClock(false)
                if (wTelemetry && specLayout == 0) {
                    wTelemetry = false
                    prefs.setLauncherWidgetTelemetry(false)
                }
            }
            "network" -> { wNetwork = false; prefs.setLauncherWidgetNetwork(false) }
            "cores" -> { wCores = false; prefs.setLauncherWidgetCores(false) }
            "controls" -> { wControls = false; prefs.setLauncherWidgetControls(false) }
            "media" -> { wMedia = false; prefs.setLauncherWidgetMedia(false) }
        }
        Toast.makeText(context, "${widgetDisplayTitle(id)} disembunyikan", Toast.LENGTH_SHORT).show()
    }

    val moveWidgetInOrder: (String, List<String>, Int) -> Unit = { id, pageWidgets, delta ->
        val localIdx = pageWidgets.indexOf(id)
        val neighborId = pageWidgets.getOrNull(localIdx + delta)
        if (neighborId != null) {
            val full = (widgetOrder + enabledWidgetIds).distinct().toMutableList()
            val i1 = full.indexOf(id)
            val i2 = full.indexOf(neighborId)
            if (i1 >= 0 && i2 >= 0) {
                full[i1] = neighborId
                full[i2] = id
                widgetOrder = full
                prefs.setLauncherWidgetOrder(full)
            }
        }
    }

    val moveWidgetToPage: (String, Int) -> Unit = { id, targetPage ->
        val safePage = targetPage.coerceIn(0, 20)
        prefs.setLauncherWidgetPage(id, safePage)
        widgetPageMap = prefs.launcherWidgetPageMap()
        pendingScrollPage = safePage
    }

    val widgetRuntime = rememberLauncherWidgetRuntimeState(
        refreshIntervalMs = refreshMs,
        needClock = wClock || (wTelemetry && specLayout == 0),
        needTelemetry = wTelemetry,
        needAtAGlance = wAtAGlance,
        needWaifu = wWaifu || wPhoto,
        needNetwork = wNetwork || (wTelemetry && (specLayout == 1 || specLayout == 2)),
        needCores = wCores,
        needWeather = wWeather,
        onOpenWakana = onOpenWakana,
        onPickWidgetPhoto = {
            widgetPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onToast = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
    )

    val bgLongPressInteraction = remember { MutableInteractionSource() }

    IosLiquidWallpaper(presetIndex = wallpaperIdx, customWallpaperVersion = wallpaperVersion) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .combinedClickable(
                    interactionSource = bgLongPressInteraction,
                    indication = null,
                    onClick = {},
                    onLongClick = { homeMenuOpen = true },
                )
                .padding(horizontal = 8.dp),
        ) {
            // Optional themed top system icon bar (Minimal/hidden by default)
            if (systemBarStyle != 3) {
                Box(modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)) {
                    LauncherSystemIconBar(
                        barStyle = systemBarStyle,
                        onClickSettings = { homeMenuOpen = true },
                    )
                }
            }

            if (editingWidgets) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(CircleShape)
                        .background(Color(0xD9102033))
                        .border(1.dp, Color(0x997FD0FF), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenWith,
                            contentDescription = null,
                            tint = Color(0xFF7FD0FF),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mode Pindah Widget · Seret atau ketuk panah",
                            fontSize = 11.sp,
                            color = WakanaPalette.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = { editingWidgets = false },
                        shape = CircleShape,
                        color = Color(0x3D5CE09A),
                        border = BorderStroke(1.dp, Color(0xAA5CE09A)),
                        modifier = Modifier.testTag("launcher_edit_widgets_done"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selesai atur widget",
                                tint = Color(0xFF5CE09A),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Selesai",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF5CE09A),
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val appPages = remember(nonDockApps, extraPages, appPageMap, widgetPageMap, enabledWidgetIds) {
                    val maxPinnedAppPage = appPageMap.values.maxOrNull() ?: 0
                    val maxWidgetPage = enabledWidgetIds.maxOfOrNull {
                        (widgetPageMap[it] ?: 0).coerceIn(0, 20)
                    } ?: 0
                    val totalHomePages = (maxOf(maxPinnedAppPage, maxWidgetPage) + 1 + extraPages).coerceAtLeast(1)
                    val pages = ArrayList<MutableList<LauncherAppEntry>>(totalHomePages)
                    for (i in 0 until totalHomePages) {
                        pages.add(ArrayList())
                    }
                    for (app in nonDockApps) {
                        val p = appPageMap[app.packageName] ?: continue
                        if (p in 0 until pages.size) {
                            pages[p].add(app)
                        }
                    }
                    pages.map { it.toList() }
                }

                val totalPages = appPages.size + 1 // +1 rightmost page for All Apps drawer
                val pagerState = rememberPagerState(pageCount = { totalPages.coerceAtLeast(2) })

                LaunchedEffect(appPages.size) {
                    computedAppPageCount = appPages.size
                }
                LaunchedEffect(pendingScrollPage, totalPages) {
                    val target = pendingScrollPage ?: return@LaunchedEffect
                    pendingScrollPage = null
                    if (target in 0 until totalPages) {
                        pagerState.animateScrollToPage(target)
                    }
                }

                BackHandler {
                    when {
                        editingWidgets -> editingWidgets = false
                        searchOpen -> {
                            searchOpen = false
                            searchQuery = ""
                        }
                        homeMenuOpen -> homeMenuOpen = false
                        activeWidgetMenu != null -> activeWidgetMenu = null
                        moveWidgetTarget != null -> moveWidgetTarget = null
                        activeAppMenu != null -> activeAppMenu = null
                        customizeOpen -> customizeOpen = false
                        pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
                        !isHomeMode -> onExitPreview()
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (searchOpen) {
                        SpotlightSearchOverlay(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            apps = activeApps,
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
                            userScrollEnabled = !editingWidgets,
                            modifier = Modifier.weight(1f),
                        ) { page ->
                            if (page < appPages.size) {
                                val appsOnPage = appPages[page]
                                val widgetsOnPage = enabledWidgetIds.filter {
                                    (widgetPageMap[it] ?: 0).coerceIn(0, 20) == page
                                }
                                val showEmptyCard: @Composable () -> Unit = {
                                    IosGlassWidgetCard(
                                        themeMode = themeMode,
                                        modifier = Modifier.widthIn(max = 320.dp),
                                        onLongClick = { homeMenuOpen = true },
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = if (page == 0) "Beranda Bersih" else "Halaman ${page + 1}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = WakanaPalette.White,
                                            )
                                            Text(
                                                text = "Geser ke kanan untuk lihat semua aplikasi, atau taruh aplikasi pilihan ke halaman ini.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WakanaPalette.Mist,
                                                textAlign = TextAlign.Center,
                                            )
                                            WakanaButton(
                                                text = "Taruh Aplikasi ke Halaman Ini",
                                                primary = true,
                                                onClick = { addToPageTarget = page },
                                                modifier = Modifier.testTag("launcher_fill_page_button"),
                                            )
                                            WakanaButton(
                                                text = "Lihat Semua Aplikasi →",
                                                primary = false,
                                                onClick = {
                                                    scope.launch { pagerState.animateScrollToPage(appPages.size) }
                                                },
                                                modifier = Modifier.testTag("launcher_go_all_apps_button"),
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

                                if (widgetsOnPage.isNotEmpty()) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(5),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        contentPadding = PaddingValues(top = 4.dp, bottom = 6.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {},
                                                onLongClick = { homeMenuOpen = true },
                                            ),
                                    ) {
                                        items(
                                            count = widgetsOnPage.size,
                                            key = { idx -> "w_${page}_${widgetsOnPage[idx]}" },
                                            span = { GridItemSpan(5) },
                                        ) { idx ->
                                            val wId = widgetsOnPage[idx]
                                            SingleLauncherWidgetItem(
                                                widgetId = wId,
                                                themeMode = themeMode,
                                                showClockInRow = wClock,
                                                showTelemetryInRow = wTelemetry,
                                                specLayout = specLayout,
                                                photoAspect = photoAspect,
                                                photoVersion = photoVersion,
                                                runtime = widgetRuntime,
                                                editingWidgets = editingWidgets,
                                                canMoveUp = idx > 0,
                                                canMoveDown = idx < widgetsOnPage.lastIndex,
                                                currentPage = page,
                                                onMoveUp = { moveWidgetInOrder(wId, widgetsOnPage, -1) },
                                                onMoveDown = { moveWidgetInOrder(wId, widgetsOnPage, +1) },
                                                onMoveLeftPage = { moveWidgetToPage(wId, (page - 1).coerceAtLeast(0)) },
                                                onMoveRightPage = { moveWidgetToPage(wId, page + 1) },
                                                onHideWidget = { hideWidgetById(wId) },
                                                onLongPressWidget = { activeWidgetMenu = it },
                                            )
                                        }
                                        if (appsOnPage.isEmpty() && page == 0 && !editingWidgets) {
                                            item(key = "page0_empty_hint", span = { GridItemSpan(5) }) {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    IosGlassWidgetCard(
                                                        themeMode = themeMode,
                                                        contentPadding = 10.dp,
                                                        onLongClick = { homeMenuOpen = true },
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = "Beranda Khusus Widget & Pilihan",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = WakanaPalette.White,
                                                                )
                                                                Text(
                                                                    text = "Tahan widget untuk pindah halaman, atau '+' taruh apk.",
                                                                    fontSize = 10.sp,
                                                                    color = WakanaPalette.Silver,
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(38.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color(0x2EFFFFFF))
                                                                        .clickable { addToPageTarget = 0 }
                                                                        .testTag("launcher_page0_add_app"),
                                                                    contentAlignment = Alignment.Center,
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Add,
                                                                        contentDescription = "Taruh aplikasi di Beranda",
                                                                        tint = WakanaPalette.White,
                                                                        modifier = Modifier.size(18.dp),
                                                                    )
                                                                }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(38.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color(0x2EFFFFFF))
                                                                        .clickable {
                                                                            scope.launch { pagerState.animateScrollToPage(appPages.size) }
                                                                        }
                                                                        .testTag("launcher_page0_all_apps"),
                                                                    contentAlignment = Alignment.Center,
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Apps,
                                                                        contentDescription = "Lihat semua aplikasi",
                                                                        tint = Color(0xFF7FD0FF),
                                                                        modifier = Modifier.size(18.dp),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else if (appsOnPage.isNotEmpty()) {
                                            items(appsOnPage, key = { it.packageName }) { app ->
                                                IosAppIconTile(
                                                    app = app,
                                                    showLabel = true,
                                                    compact5Col = true,
                                                    onClick = { IosLauncherManager.launchApp(context, app) },
                                                    onLongClick = { activeAppMenu = app },
                                                )
                                            }
                                        }
                                    }
                                } else if (appsOnPage.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {},
                                                onLongClick = { homeMenuOpen = true },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        showEmptyCard()
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(5),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        contentPadding = PaddingValues(top = 6.dp, bottom = 6.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {},
                                                onLongClick = { homeMenuOpen = true },
                                            ),
                                    ) {
                                        items(appsOnPage, key = { it.packageName }) { app ->
                                            IosAppIconTile(
                                                app = app,
                                                showLabel = true,
                                                compact5Col = true,
                                                onClick = { IosLauncherManager.launchApp(context, app) },
                                                onLongClick = { activeAppMenu = app },
                                            )
                                        }
                                    }
                                }
                            } else {
                                AllAppsDrawerPage(
                                    allApps = activeApps,
                                    query = drawerSearchQuery,
                                    onQueryChange = { drawerSearchQuery = it },
                                    onLaunch = { IosLauncherManager.launchApp(context, it) },
                                    onLongPress = { activeAppMenu = it },
                                )
                            }
                        }
                    }

                    // Clean minimal indicator bar (Search pill + page dots only, no Terbaru button)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clip(CircleShape)
                                .background(Color(0x24FFFFFF))
                                .border(1.dp, Color(0x38FFFFFF), CircleShape)
                                .clickable { searchOpen = !searchOpen }
                                .testTag("launcher_spotlight_pill")
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Cari aplikasi",
                                    tint = WakanaPalette.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (pagerState.currentPage == totalPages - 1) "Semua" else "Cari",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WakanaPalette.White,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = { homeMenuOpen = true },
                            ),
                        ) {
                            for (i in 0 until totalPages) {
                                val active = i == pagerState.currentPage
                                val isDrawerDot = i == totalPages - 1
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                active && isDrawerDot -> Color(0xFF7FD0FF)
                                                active -> WakanaPalette.White
                                                isDrawerDot -> Color(0x667FD0FF)
                                                else -> Color(0x4DFFFFFF)
                                            },
                                        )
                                        .clickable { scope.launch { pagerState.animateScrollToPage(i) } },
                                )
                            }
                        }
                    }
                }

                if (homeMenuOpen) {
                    AlertDialog(
                        onDismissRequest = { homeMenuOpen = false },
                        containerColor = Color(0xF210141C),
                        title = {
                            Text(text = "Atur Layar Beranda", color = WakanaPalette.White)
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                WakanaButton(
                                    text = if (editingWidgets) "Selesai Atur Posisi Widget" else "Geser & Pindah Posisi Widget",
                                    primary = true,
                                    onClick = {
                                        homeMenuOpen = false
                                        editingWidgets = !editingWidgets
                                    },
                                    modifier = Modifier.testTag("launcher_menu_edit_widgets"),
                                )
                                WakanaButton(
                                    text = "Pengaturan Widget, Tema & Ikon",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        customizeOpen = true
                                    },
                                    modifier = Modifier.testTag("launcher_menu_customize"),
                                )
                                WakanaButton(
                                    text = "Ganti Wallpaper dari Galeri",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        wallpaperPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    modifier = Modifier.testTag("launcher_menu_wallpaper"),
                                )
                                WakanaButton(
                                    text = "Lihat Semua Aplikasi",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        scope.launch { pagerState.animateScrollToPage(appPages.size) }
                                    },
                                    modifier = Modifier.testTag("launcher_menu_all_apps"),
                                )
                                WakanaButton(
                                    text = "+ Buat Halaman Baru",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        if (extraPages >= 12) {
                                            Toast.makeText(context, "Maksimal 12 halaman tambahan", Toast.LENGTH_SHORT).show()
                                        } else {
                                            val nextExtras = extraPages + 1
                                            extraPages = nextExtras
                                            prefs.setLauncherExtraPages(nextExtras)
                                            val newPageIdx = appPages.size
                                            scope.launch { pagerState.animateScrollToPage(newPageIdx) }
                                            Toast.makeText(context, "Halaman ${newPageIdx + 1} dibuat", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("launcher_menu_add_page"),
                                )
                                WakanaButton(
                                    text = if (isHomeMode) "Buka Dasbor Wakana" else "Keluar Pratinjau",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        if (isHomeMode) onOpenWakana() else onExitPreview()
                                    },
                                    modifier = Modifier.testTag("launcher_menu_wakana"),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { homeMenuOpen = false }) {
                                Text("Tutup", color = WakanaPalette.Mist)
                            }
                        },
                    )
                }
            }

            // Floating Frosted Liquid Glass Dock (5 slots)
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
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dockShape = RoundedCornerShape(28.dp)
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
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dockApps.forEach { app ->
                        IosAppIconTile(
                            app = app,
                            showLabel = false,
                            compact5Col = true,
                            onClick = { IosLauncherManager.launchApp(context, app) },
                            onLongClick = { activeAppMenu = app },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    // Long-press app action dialog
    activeAppMenu?.let { app ->
        val inDock = dockApps.any { it.packageName == app.packageName }
        val pinnedPage = appPageMap[app.packageName]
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
                    if (!inDock) {
                        if (pinnedPage == null) {
                            WakanaButton(
                                text = "Taruh di Beranda (Halaman 1)",
                                primary = false,
                                onClick = {
                                    prefs.setLauncherAppPage(app.packageName, 0)
                                    appPageMap = prefs.launcherAppPageMap()
                                    activeAppMenu = null
                                    Toast.makeText(context, "${app.label} ditaruh di Beranda", Toast.LENGTH_SHORT).show()
                                },
                            )
                        } else {
                            WakanaButton(
                                text = "Hapus dari Beranda",
                                primary = false,
                                onClick = {
                                    prefs.setLauncherAppPage(app.packageName, null)
                                    appPageMap = prefs.launcherAppPageMap()
                                    activeAppMenu = null
                                    Toast.makeText(context, "${app.label} dihapus dari Beranda", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }
                    WakanaButton(
                        text = if (inDock) "Keluarkan dari Dock" else "Sematkan ke Dock",
                        primary = false,
                        onClick = {
                            val current = dockApps.map { it.packageName }.toMutableList()
                            if (inDock) {
                                current.removeAll { it == app.packageName }
                            } else {
                                if (current.size >= 5) current.removeAt(current.lastIndex)
                                current.add(app.packageName)
                            }
                            prefs.setLauncherDockPackages(current)
                            dockApps = IosLauncherManager.resolveDockApps(context, activeApps)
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
                Text(text = "Taruh ${app.label} ke…", color = WakanaPalette.White)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (0 until computedAppPageCount).forEach { pIdx ->
                        WakanaButton(
                            text = "Halaman ${pIdx + 1}",
                            primary = appPageMap[app.packageName] == pIdx,
                            onClick = {
                                prefs.setLauncherAppPage(app.packageName, pIdx)
                                appPageMap = prefs.launcherAppPageMap()
                                moveAppTarget = null
                                pendingScrollPage = pIdx
                            },
                        )
                    }
                    WakanaButton(
                        text = "+ Buat Halaman Baru & Taruh",
                        primary = false,
                        onClick = {
                            val newIdx = computedAppPageCount
                            prefs.setLauncherAppPage(app.packageName, newIdx)
                            appPageMap = prefs.launcherAppPageMap()
                            moveAppTarget = null
                            pendingScrollPage = newIdx
                        },
                    )
                    if (appPageMap.containsKey(app.packageName)) {
                        WakanaButton(
                            text = "Hapus dari Halaman Beranda",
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
                    items(nonDockApps, key = { "add_${it.packageName}" }) { app ->
                        IosAppIconTile(
                            app = app,
                            showLabel = true,
                            onClick = {
                                val prevPopulated = computedAppPageCount - extraPages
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

    // Long-press widget action dialog
    activeWidgetMenu?.let { wId ->
        val wPage = (widgetPageMap[wId] ?: 0).coerceIn(0, 20)
        val samePageWidgets = enabledWidgetIds.filter { (widgetPageMap[it] ?: 0).coerceIn(0, 20) == wPage }
        val localIdx = samePageWidgets.indexOf(wId)
        AlertDialog(
            onDismissRequest = { activeWidgetMenu = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = widgetDisplayTitle(wId), color = WakanaPalette.White)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakanaButton(
                        text = "Mode Pindah Bebas (Seret / Panah)",
                        primary = true,
                        onClick = {
                            activeWidgetMenu = null
                            editingWidgets = true
                        },
                        modifier = Modifier.testTag("widget_menu_free_move"),
                    )
                    WakanaButton(
                        text = "Pindah ke Halaman Lain…",
                        primary = false,
                        onClick = {
                            activeWidgetMenu = null
                            moveWidgetTarget = wId
                        },
                        modifier = Modifier.testTag("widget_menu_move_page"),
                    )
                    if (localIdx > 0) {
                        WakanaButton(
                            text = "Geser Naik di Halaman Ini",
                            primary = false,
                            onClick = {
                                moveWidgetInOrder(wId, samePageWidgets, -1)
                                activeWidgetMenu = null
                            },
                        )
                    }
                    if (localIdx >= 0 && localIdx < samePageWidgets.lastIndex) {
                        WakanaButton(
                            text = "Geser Turun di Halaman Ini",
                            primary = false,
                            onClick = {
                                moveWidgetInOrder(wId, samePageWidgets, +1)
                                activeWidgetMenu = null
                            },
                        )
                    }
                    WakanaButton(
                        text = "Sembunyikan Widget",
                        primary = false,
                        onClick = {
                            activeWidgetMenu = null
                            hideWidgetById(wId)
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeWidgetMenu = null }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Move widget to specific Home page dialog
    moveWidgetTarget?.let { wId ->
        val curPage = (widgetPageMap[wId] ?: 0).coerceIn(0, 20)
        AlertDialog(
            onDismissRequest = { moveWidgetTarget = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = "Pindah ${widgetDisplayTitle(wId)} ke…", color = WakanaPalette.White)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (0 until computedAppPageCount).forEach { pIdx ->
                        WakanaButton(
                            text = "Halaman ${pIdx + 1}",
                            primary = curPage == pIdx,
                            onClick = {
                                moveWidgetTarget = null
                                moveWidgetToPage(wId, pIdx)
                            },
                        )
                    }
                    WakanaButton(
                        text = "+ Buat Halaman Baru & Taruh",
                        primary = false,
                        onClick = {
                            val newIdx = computedAppPageCount
                            moveWidgetTarget = null
                            moveWidgetToPage(wId, newIdx)
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { moveWidgetTarget = null }) {
                    Text("Tutup", color = WakanaPalette.Mist)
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
                Text(
                    text = "Tips: Tahan area kosong di layar Beranda untuk membuka menu atur cepat kapan saja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Silver,
                )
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

                WakanaSwitchRow(
                    title = "Halaman Terbaru ala iPhone (Recents)",
                    subtitle = "Mengubah tombol Terbaru (Aksesibilitas / Bola / Launcher) menjadi kartu geser horizontal seperti iPhone.",
                    checked = iosRecentsEnabled,
                    onCheckedChange = { on ->
                        iosRecentsEnabled = on
                        prefs.setIosRecentsEnabled(on)
                    },
                    switchTestTag = "launcher_sheet_recents_switch",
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
                                if (wallpaperIdx !in listOf(6, 7)) {
                                    wallpaperIdx = 7
                                    prefs.setLauncherWallpaper(7)
                                }
                            }
                            2 -> {
                                if (wallpaperIdx !in listOf(5, 6, 8)) {
                                    wallpaperIdx = 8
                                    prefs.setLauncherWallpaper(8)
                                }
                            }
                            else -> Unit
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
                    title = "Widget Cuaca Indonesia & Atami (Jepang)",
                    subtitle = "Info cuaca real-time gratis (Open-Meteo): Cakung, Jakarta Timur/Selatan, Pangandaran, kota lain & Atami.",
                    checked = wWeather,
                    onCheckedChange = { wWeather = it; prefs.setLauncherWidgetWeather(it) },
                    switchTestTag = "launcher_sheet_w_weather",
                )
                WakanaSwitchRow(
                    title = "Widget Musik Internet (Open-Source API)",
                    subtitle = "Streaming lagu lama, hits baru, DJ, Indo & Lo-fi langsung dari Audius/Radio Browser/iTunes (ada saklar ON/OFF).",
                    checked = wOnlineMusic,
                    onCheckedChange = {
                        wOnlineMusic = it
                        prefs.setLauncherWidgetOnlineMusic(it)
                        if (!it) OnlineMusicEngine.setPoweredOn(context, false)
                    },
                    switchTestTag = "launcher_sheet_w_online_music",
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
                    text = if (editingWidgets) "Selesai Geser Posisi Widget" else "Atur & Geser Posisi Widget",
                    primary = false,
                    onClick = {
                        customizeOpen = false
                        editingWidgets = true
                    },
                    modifier = Modifier.testTag("launcher_sheet_edit_widgets_button"),
                )
                Spacer(modifier = Modifier.height(8.dp))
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
                            val newPageIdx = computedAppPageCount
                            customizeOpen = false
                            pendingScrollPage = newPageIdx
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosAppIconTile(
    app: LauncherAppEntry,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact5Col: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "iconPressScale",
    )
    val iconSize = when {
        compact5Col && showLabel -> 46.dp
        compact5Col -> 48.dp
        else -> 56.dp
    }
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = if (compact5Col) 3.dp else 4.dp, horizontal = if (compact5Col) 1.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(iconSize),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(if (compact5Col) 3.dp else 5.dp))
            Text(
                text = app.label,
                fontSize = if (compact5Col) 10.sp else 11.sp,
                lineHeight = if (compact5Col) 12.sp else 14.sp,
                color = WakanaPalette.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AllAppsDrawerPage(
    allApps: List<LauncherAppEntry>,
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunch: (LauncherAppEntry) -> Unit,
    onLongPress: (LauncherAppEntry) -> Unit,
) {
    val filtered = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Semua Aplikasi (${allApps.size})",
                style = MaterialTheme.typography.titleMedium,
                color = WakanaPalette.White,
            )
            Text(
                text = "Tahan ikon untuk taruh di Beranda",
                fontSize = 10.sp,
                color = WakanaPalette.Silver,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Cari di semua aplikasi…") },
            colors = wakanaFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("launcher_all_apps_search"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("launcher_all_apps_grid"),
        ) {
            items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                IosAppIconTile(
                    app = app,
                    showLabel = true,
                    compact5Col = true,
                    onClick = { onLaunch(app) },
                    onLongClick = { onLongPress(app) },
                )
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
        Spacer(modifier = Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(filtered, key = { it.packageName }) { app ->
                IosAppIconTile(
                    app = app,
                    showLabel = true,
                    compact5Col = true,
                    onClick = { onLaunch(app) },
                    onLongClick = { onLongPress(app) },
                )
            }
        }
    }
}
