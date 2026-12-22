package com.wakanakinme.aiservise.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val HOME_GRID_COLS = 5
private const val HOME_GRID_ROWS = 12
private const val APP_ROW_SPAN = 2

private data class PlacedWidgetItem(
    val widgetId: String,
    val row: Int,
    val rowSpan: Int,
    val col: Int = 0,
    val colSpan: Int = 5,
)

private data class PlacedAppItem(
    val app: LauncherAppEntry,
    val row: Int,
    val col: Int,
)

private data class HomePageGridLayout(
    val widgets: List<PlacedWidgetItem>,
    val apps: List<PlacedAppItem>,
    val freeHintRow: Int?,
)

private sealed interface FloatingDragItem {
    val originPage: Int
    val fingerRootX: Float
    val fingerRootY: Float
    val itemTopLeftOffsetX: Float
    val itemTopLeftOffsetY: Float
    val moved: Boolean

    data class AppDrag(
        val app: LauncherAppEntry,
        override val originPage: Int,
        val originRow: Int,
        val originCol: Int,
        override val fingerRootX: Float,
        override val fingerRootY: Float,
        override val itemTopLeftOffsetX: Float,
        override val itemTopLeftOffsetY: Float,
        override val moved: Boolean = false,
    ) : FloatingDragItem

    data class WidgetDrag(
        val widgetId: String,
        val rowSpan: Int,
        val colSpan: Int,
        override val originPage: Int,
        val originRow: Int,
        val originCol: Int,
        override val fingerRootX: Float,
        override val fingerRootY: Float,
        override val itemTopLeftOffsetX: Float,
        override val itemTopLeftOffsetY: Float,
        override val moved: Boolean = false,
    ) : FloatingDragItem
}

/**
 * Optional iPhone 17 / 18 Pro Max Liquid Glass Home Launcher.
 * Only handles system Home button presses when the user explicitly opts in via
 * [IosLauncherManager.setHomeLauncherEnabled].
 */
class IosLauncherActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PREVIEW_ONLY = "preview_only"
        const val EXTRA_PICK_WIDGET_PHOTO = "pick_widget_photo"
        const val EXTRA_FORCE_DESKTOP = "force_desktop"
        const val EXTRA_OPEN_CONTROL_CENTER_TAB = "open_control_center_tab"
        const val EXTRA_OPEN_LOCK_SCREEN = "open_lock_screen"
    }

    private var isHomeModeState by mutableStateOf(false)
    private var pickPhotoRequestId by mutableIntStateOf(0)
    private var homeResetNonce by mutableIntStateOf(0)
    private var forceDesktopRequestId by mutableIntStateOf(0)
    private var openCcRequestId by mutableIntStateOf(0)
    private var openCcTargetTab by mutableIntStateOf(0)
    private var openLockRequestId by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        com.wakanakinme.aiservise.ai.configureAppCheck(this, intent)
        applyPeakRefreshRate()
        handleLaunchIntent(intent, fromNewIntent = false)
        setContent {
            WakanaTheme {
                IosLauncherScreen(
                    isHomeMode = isHomeModeState,
                    pickPhotoRequestId = pickPhotoRequestId,
                    homeResetNonce = homeResetNonce,
                    forceDesktopRequestId = forceDesktopRequestId,
                    openCcRequestId = openCcRequestId,
                    openCcTargetTab = openCcTargetTab,
                    openLockRequestId = openLockRequestId,
                    onUpdateOrientation = { mode ->
                        val desired = if (mode == 1) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                        if (requestedOrientation != desired) {
                            requestedOrientation = desired
                        }
                    },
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
        applyPeakRefreshRate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent, fromNewIntent = true)
    }

    private fun handleLaunchIntent(intent: Intent?, fromNewIntent: Boolean) {
        val pickPhoto = intent?.getBooleanExtra(EXTRA_PICK_WIDGET_PHOTO, false) == true
        if (pickPhoto) {
            intent?.removeExtra(EXTRA_PICK_WIDGET_PHOTO)
            pickPhotoRequestId++
        }
        val forceDesktop = intent?.getBooleanExtra(EXTRA_FORCE_DESKTOP, false) == true
        if (forceDesktop) {
            intent?.removeExtra(EXTRA_FORCE_DESKTOP)
            forceDesktopRequestId++
        }
        val ccTab = intent?.getIntExtra(EXTRA_OPEN_CONTROL_CENTER_TAB, -1) ?: -1
        if (ccTab in 0..1) {
            intent?.removeExtra(EXTRA_OPEN_CONTROL_CENTER_TAB)
            openCcTargetTab = ccTab
            openCcRequestId++
        }
        val openLock = intent?.getBooleanExtra(EXTRA_OPEN_LOCK_SCREEN, false) == true
        if (openLock) {
            intent?.removeExtra(EXTRA_OPEN_LOCK_SCREEN)
            openLockRequestId++
        }
        val previewOnly = intent?.getBooleanExtra(EXTRA_PREVIEW_ONLY, false) == true
        val isHomeIntent = intent?.hasCategory(Intent.CATEGORY_HOME) == true
        isHomeModeState = isHomeIntent && !previewOnly
        if (!pickPhoto && (isHomeIntent || fromNewIntent)) {
            homeResetNonce++
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun IosLauncherScreen(
    isHomeMode: Boolean,
    pickPhotoRequestId: Int,
    homeResetNonce: Int,
    forceDesktopRequestId: Int,
    openCcRequestId: Int,
    openCcTargetTab: Int,
    openLockRequestId: Int,
    onUpdateOrientation: (Int) -> Unit,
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
    var dexModeEnabled by remember { mutableStateOf(prefs.launcherDexModeEnabled()) }
    LaunchedEffect(forceDesktopRequestId) {
        if (forceDesktopRequestId > 0) {
            dexModeEnabled = true
            prefs.setLauncherDexModeEnabled(true)
            com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
        }
    }
    LaunchedEffect(dexModeEnabled) {
        onUpdateOrientation(if (dexModeEnabled) 1 else 0)
        com.wakanakinme.aiservise.pro.FreeformWindowLauncher.applyDexOrientationShellAsync(context, dexModeEnabled)
        com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
    }

    remember {
        if (!prefs.launcherGridV2Migrated()) {
            val migratedApps = prefs.launcherAppSlotMap().mapValues { (_, pos) ->
                Prefs.LauncherCellPos(pos.page, (pos.row * 2).coerceIn(0, HOME_GRID_ROWS - APP_ROW_SPAN), pos.col)
            }
            if (migratedApps.isNotEmpty()) prefs.saveAllLauncherAppSlots(migratedApps)
            val migratedWidgets = prefs.launcherWidgetSlotMap().mapValues { (_, pos) ->
                Prefs.WidgetSlotPos(pos.page, (pos.row * 2).coerceIn(0, HOME_GRID_ROWS - 1), pos.col)
            }
            if (migratedWidgets.isNotEmpty()) prefs.saveAllLauncherWidgetSlots(migratedWidgets)
            prefs.setLauncherGridV2Migrated(true)
        }
        true
    }

    var wClock by remember { mutableStateOf(prefs.launcherWidgetClock()) }
    var wOriginClock by remember { mutableStateOf(prefs.launcherWidgetOriginClock()) }
    var wTelemetry by remember { mutableStateOf(prefs.launcherWidgetTelemetry()) }
    var wAtAGlance by remember { mutableStateOf(prefs.launcherWidgetAtAGlance()) }
    var wWaifu by remember { mutableStateOf(prefs.launcherWidgetWaifu()) }
    var wNetwork by remember { mutableStateOf(prefs.launcherWidgetNetwork()) }
    var wCores by remember { mutableStateOf(prefs.launcherWidgetCores()) }
    var wControls by remember { mutableStateOf(prefs.launcherWidgetControls()) }
    var wPhoto by remember { mutableStateOf(prefs.launcherWidgetPhoto()) }
    var cleanPhotoItems by remember { mutableStateOf(CleanPhotoWidgetStore.load(context)) }
    val cleanPhotoItemById = remember(cleanPhotoItems) { cleanPhotoItems.associateBy { it.id } }
    var pendingCleanPhotoWidgetId by remember { mutableStateOf<String?>(null) }
    var pendingWallpaperCropBmp by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCleanPhotoCropBmp by remember { mutableStateOf<Bitmap?>(null) }
    var viewingCleanPhotoBmp by remember { mutableStateOf<Bitmap?>(null) }
    var controlCenterOpen by remember { mutableStateOf(false) }
    var controlCenterTab by remember { mutableIntStateOf(0) }
    var lockScreenOpen by remember { mutableStateOf(false) }
    LaunchedEffect(openCcRequestId) {
        if (openCcRequestId > 0) {
            controlCenterTab = openCcTargetTab.coerceIn(0, 1)
            lockScreenOpen = false
            controlCenterOpen = true
        }
    }
    LaunchedEffect(openLockRequestId) {
        if (openLockRequestId > 0) {
            controlCenterOpen = false
            lockScreenOpen = true
        }
    }
    var wWeather by remember { mutableStateOf(prefs.launcherWidgetWeather()) }
    var wAssistant by remember { mutableStateOf(prefs.launcherWidgetAssistant()) }
    var widgetOrder by remember { mutableStateOf(prefs.launcherWidgetOrder()) }
    var widgetPageMap by remember { mutableStateOf(prefs.launcherWidgetPageMap()) }
    var widgetSlotMap by remember { mutableStateOf(prefs.launcherWidgetSlotMap()) }
    var photoAspect by remember { mutableIntStateOf(prefs.launcherPhotoAspect()) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    var photoVersion by remember { mutableIntStateOf(0) }
    val originAdaptive = rememberOriginAdaptiveColors(wallpaperIdx = wallpaperIdx, wallpaperVersion = wallpaperVersion)

    var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var activeDockGroup by remember { mutableIntStateOf(prefs.launcherActiveDockGroup()) }
    var favoriteApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var toolApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var healingApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var dockCollectionTick by remember { mutableIntStateOf(0) }
    var dockGroupEditorTarget by remember { mutableStateOf<Int?>(null) }
    var drawerCategoryFilter by remember { mutableIntStateOf(0) }
    var extraPages by remember { mutableIntStateOf(prefs.launcherExtraPages()) }
    var appPageMap by remember { mutableStateOf(prefs.launcherAppPageMap()) }
    var appSlotMap by remember { mutableStateOf(prefs.launcherAppSlotMap()) }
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
    var addToSlotTarget by remember { mutableStateOf<Prefs.LauncherCellPos?>(null) }
    var activeWidgetMenu by remember { mutableStateOf<String?>(null) }
    var moveWidgetTarget by remember { mutableStateOf<String?>(null) }
    var floatingDrag by remember { mutableStateOf<FloatingDragItem?>(null) }

    var activeImageSourceTarget by remember { mutableStateOf<ImagePickTarget?>(null) }

    val handleWallpaperUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    CustomImageStore.loadRawBitmapFromUri(context, uri, maxDim = 4096)
                }
                if (bmp != null) {
                    pendingWallpaperCropBmp = bmp
                } else {
                    Toast.makeText(context, "Gagal memuat gambar wallpaper", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
        onResult = handleWallpaperUri,
    )
    val wallpaperFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = handleWallpaperUri,
    )

    val handleWidgetPhotoUri: (Uri?) -> Unit = { uri ->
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

    val widgetPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
        onResult = handleWidgetPhotoUri,
    )
    val widgetPhotoFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = handleWidgetPhotoUri,
    )

    val handleCleanPhotoUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    CustomImageStore.loadRawBitmapFromUri(context, uri, maxDim = 2048)
                }
                if (bmp != null) {
                    if (pendingCleanPhotoWidgetId == null) {
                        val fallbackId = cleanPhotoItems.firstOrNull()?.id ?: "photo_clean"
                        pendingCleanPhotoWidgetId = fallbackId
                    }
                    pendingCleanPhotoCropBmp = bmp
                } else {
                    Toast.makeText(context, "Gagal memuat foto widget", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cleanPhotoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
        onResult = handleCleanPhotoUri,
    )
    val cleanPhotoFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        onResult = handleCleanPhotoUri,
    )

    val addCleanPhotoWidget: () -> CleanPhotoWidgetItem? = {
        if (cleanPhotoItems.size >= CLEAN_PHOTO_MAX_INSTANCES) {
            Toast.makeText(context, "Maksimal $CLEAN_PHOTO_MAX_INSTANCES widget foto bersih", Toast.LENGTH_SHORT).show()
            null
        } else {
            val newItem = CleanPhotoWidgetItem(
                id = CleanPhotoWidgetStore.nextNewId(cleanPhotoItems),
                aspect = 0,
                scaleMode = 0,
            )
            val next = cleanPhotoItems + newItem
            cleanPhotoItems = next
            CleanPhotoWidgetStore.save(context, next)
            newItem
        }
    }

    val updateCleanPhotoItem: (CleanPhotoWidgetItem) -> Unit = { updated ->
        val exists = cleanPhotoItems.any { it.id == updated.id }
        val next = if (exists) {
            cleanPhotoItems.map { if (it.id == updated.id) updated else it }
        } else {
            cleanPhotoItems + updated
        }
        cleanPhotoItems = next
        CleanPhotoWidgetStore.save(context, next)
    }

    val deleteCleanPhotoWidget: (String) -> Unit = { targetId ->
        val next = cleanPhotoItems.filterNot { it.id == targetId }
        cleanPhotoItems = next
        CleanPhotoWidgetStore.save(context, next)
        prefs.setLauncherWidgetPage(targetId, null)
        widgetPageMap = prefs.launcherWidgetPageMap()
        widgetSlotMap = prefs.launcherWidgetSlotMap()
        val slotKey = cleanPhotoSlotKey(targetId)
        scope.launch {
            withContext(Dispatchers.IO) { CustomImageStore.deleteCleanPhotoFiles(context, slotKey) }
            photoVersion++
        }
        Toast.makeText(context, "${cleanPhotoDisplayLabel(targetId)} dihapus", Toast.LENGTH_SHORT).show()
    }

    val launchCleanPhotoPickerFor: (String) -> Unit = { targetId ->
        pendingCleanPhotoWidgetId = targetId
        activeImageSourceTarget = ImagePickTarget.CLEAN_PHOTO
    }

    val recropCleanPhotoFor: (String) -> Unit = { targetId ->
        val slotKey = cleanPhotoSlotKey(targetId)
        scope.launch {
            val orig = withContext(Dispatchers.IO) {
                CustomImageStore.loadCleanPhotoOrigBitmap(context, key = slotKey)
            }
            if (orig != null) {
                pendingCleanPhotoWidgetId = targetId
                pendingCleanPhotoCropBmp = orig
            } else {
                launchCleanPhotoPickerFor(targetId)
            }
        }
    }

    val recropWallpaper: () -> Unit = {
        scope.launch {
            val orig = withContext(Dispatchers.IO) {
                CustomImageStore.loadWallpaperOrigBitmap(context)
            }
            if (orig != null) {
                pendingWallpaperCropBmp = orig
            } else {
                Toast.makeText(context, "Belum ada wallpaper kustom untuk dicrop", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(pickPhotoRequestId) {
        if (pickPhotoRequestId > 0) {
            activeImageSourceTarget = ImagePickTarget.WIDGET_PHOTO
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
                wPhoto = prefs.launcherWidgetPhoto()
                cleanPhotoItems = CleanPhotoWidgetStore.load(context)
                wWeather = prefs.launcherWidgetWeather()
                wAssistant = prefs.launcherWidgetAssistant()
                widgetOrder = prefs.launcherWidgetOrder()
                widgetPageMap = prefs.launcherWidgetPageMap()
                widgetSlotMap = prefs.launcherWidgetSlotMap()
                photoAspect = prefs.launcherPhotoAspect()
                extraPages = prefs.launcherExtraPages()
                appPageMap = prefs.launcherAppPageMap()
                appSlotMap = prefs.launcherAppSlotMap()
                activeDockGroup = prefs.launcherActiveDockGroup()
                dexModeEnabled = prefs.launcherDexModeEnabled()
                wallpaperVersion++
                photoVersion++
                dockCollectionTick++
                appCatalogTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Live sync Beranda & Semua Apk whenever apps are installed, uninstalled, updated, frozen, or unfrozen
    DisposableEffect(context) {
        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if ((action == Intent.ACTION_PACKAGE_REMOVED && !replacing) ||
                    action == Intent.ACTION_PACKAGE_FULLY_REMOVED
                ) {
                    val pkg = intent.data?.schemeSpecificPart
                    if (!pkg.isNullOrBlank()) {
                        IosLauncherManager.pruneUninstalledPackage(context, pkg)
                        appPageMap = prefs.launcherAppPageMap()
                        appSlotMap = prefs.launcherAppSlotMap()
                    }
                }
                dockCollectionTick++
                appCatalogTick++
            }
        }
        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addDataScheme("package")
        }
        val suspendFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGES_SUSPENDED)
            addAction(Intent.ACTION_PACKAGES_UNSUSPENDED)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
        }
        ContextCompat.registerReceiver(context, pkgReceiver, pkgFilter, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(context, pkgReceiver, suspendFilter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            try {
                context.unregisterReceiver(pkgReceiver)
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(iconStyle, tintIdx, appCatalogTick) {
        val loaded = withContext(Dispatchers.Default) {
            IosLauncherManager.loadLaunchableApps(context, iconStyle, tintIdx)
        }
        allApps = loaded
    }

    LaunchedEffect(allApps, dockCollectionTick) {
        if (allApps.isEmpty()) {
            dockApps = emptyList()
            favoriteApps = emptyList()
            toolApps = emptyList()
            healingApps = emptyList()
        } else {
            dockApps = IosLauncherManager.resolveDockApps(context, allApps)
            favoriteApps = IosLauncherManager.resolveFavoriteApps(context, allApps)
            toolApps = IosLauncherManager.resolveToolApps(context, allApps)
            healingApps = IosLauncherManager.resolveHealingApps(context, allApps)
        }
    }

    val activeApps = allApps
    val nonDockApps = remember(activeApps, dockApps) {
        val dockSet = dockApps.map { it.packageName }.toSet()
        activeApps.filter { it.packageName !in dockSet }
    }

    val enabledWidgetIds = remember(
        wOriginClock, wAssistant, wPhoto, cleanPhotoItems, wWeather, wWaifu, wTelemetry, specLayout,
        wAtAGlance, wClock, wNetwork, wCores, wControls, widgetOrder,
    ) {
        val activeSet = buildSet {
            if (wOriginClock) add("origin_clock")
            if (wAssistant) add("assistant")
            if (wPhoto) add("photo")
            cleanPhotoItems.forEach { add(it.id) }
            if (wWeather) add("weather")
            if (wWaifu) add("waifu")
            if (wTelemetry && (specLayout == 1 || specLayout == 2)) add("specs44")
            if (wTelemetry && (specLayout == 0 || specLayout == 2)) add("rings")
            if (wAtAGlance) add("glance")
            if (wClock || (wTelemetry && specLayout == 0)) add("clock_row")
            if (wNetwork) add("network")
            if (wCores) add("cores")
            if (wControls) add("controls")
        }
        widgetOrder.filter { it in activeSet } + activeSet.filter { it !in widgetOrder }
    }

    val hideWidgetById: (String) -> Unit = { id ->
        if (isCleanPhotoWidgetId(id)) {
            deleteCleanPhotoWidget(id)
        } else {
            when {
                id == "origin_clock" -> { wOriginClock = false; prefs.setLauncherWidgetOriginClock(false) }
                id == "assistant" -> { wAssistant = false; prefs.setLauncherWidgetAssistant(false) }
                id == "photo" -> { wPhoto = false; prefs.setLauncherWidgetPhoto(false) }
                id == "weather" -> { wWeather = false; prefs.setLauncherWidgetWeather(false) }
                id == "waifu" -> { wWaifu = false; prefs.setLauncherWidgetWaifu(false) }
                id == "specs44" -> {
                    if (specLayout == 2) {
                        specLayout = 0
                        prefs.setLauncherSpecLayout(0)
                    } else {
                        wTelemetry = false
                        prefs.setLauncherWidgetTelemetry(false)
                    }
                }
                id == "rings" -> {
                    if (specLayout == 2) {
                        specLayout = 1
                        prefs.setLauncherSpecLayout(1)
                    } else {
                        wTelemetry = false
                        prefs.setLauncherWidgetTelemetry(false)
                    }
                }
                id == "glance" -> { wAtAGlance = false; prefs.setLauncherWidgetAtAGlance(false) }
                id == "clock_row" -> {
                    wClock = false
                    prefs.setLauncherWidgetClock(false)
                    if (wTelemetry && specLayout == 0) {
                        wTelemetry = false
                        prefs.setLauncherWidgetTelemetry(false)
                    }
                }
                id == "network" -> { wNetwork = false; prefs.setLauncherWidgetNetwork(false) }
                id == "cores" -> { wCores = false; prefs.setLauncherWidgetCores(false) }
                id == "controls" -> { wControls = false; prefs.setLauncherWidgetControls(false) }
            }
            Toast.makeText(context, "${widgetDisplayTitle(id)} disembunyikan", Toast.LENGTH_SHORT).show()
        }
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
            val nextSlots = widgetSlotMap.toMutableMap()
            val s1 = nextSlots[id]
            val s2 = nextSlots[neighborId]
            if (s1 != null && s2 != null && s1.page == s2.page) {
                nextSlots[id] = s2
                nextSlots[neighborId] = s1
                widgetSlotMap = nextSlots
                prefs.saveAllLauncherWidgetSlots(nextSlots)
            }
        }
    }

    val moveWidgetToPage: (String, Int) -> Unit = { id, targetPage ->
        val safePage = targetPage.coerceIn(0, 20)
        prefs.setLauncherWidgetPage(id, safePage)
        widgetPageMap = prefs.launcherWidgetPageMap()
        widgetSlotMap = prefs.launcherWidgetSlotMap()
        pendingScrollPage = safePage
    }

    val widgetRuntime = rememberLauncherWidgetRuntimeState(
        refreshIntervalMs = refreshMs,
        needClock = wClock || wOriginClock || lockScreenOpen || (wTelemetry && specLayout == 0),
        needTelemetry = wTelemetry,
        needAtAGlance = wAtAGlance,
        needWaifu = wWaifu || wPhoto,
        needNetwork = wNetwork || (systemBarStyle == 4 && prefs.liquidShowNetSpeed()) || (wTelemetry && (specLayout == 1 || specLayout == 2)),
        needCores = wCores,
        needWeather = wWeather || wOriginClock || lockScreenOpen,
        onOpenWakana = onOpenWakana,
        onPickWidgetPhoto = {
            activeImageSourceTarget = ImagePickTarget.WIDGET_PHOTO
        },
        onToast = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
        cleanPhotoAspect = cleanPhotoItems.firstOrNull()?.aspect ?: prefs.launcherCleanPhotoAspect(),
        cleanPhotoScaleMode = cleanPhotoItems.firstOrNull()?.scaleMode ?: prefs.launcherCleanPhotoScaleMode(),
        cleanPhotoItems = cleanPhotoItemById,
        onViewCleanPhoto = { viewingCleanPhotoBmp = it },
        onPickCleanPhoto = {
            val targetId = cleanPhotoItems.firstOrNull()?.id ?: addCleanPhotoWidget()?.id ?: return@rememberLauncherWidgetRuntimeState
            launchCleanPhotoPickerFor(targetId)
        },
        onPickCleanPhotoForId = launchCleanPhotoPickerFor,
        onRecropCleanPhoto = recropCleanPhotoFor,
        onUpdateCleanPhotoItem = updateCleanPhotoItem,
        onAddCleanPhotoWidget = addCleanPhotoWidget,
        onDeleteCleanPhotoWidget = deleteCleanPhotoWidget,
        adaptiveColors = originAdaptive,
        onOpenOriginLockScreen = { lockScreenOpen = true },
        onOpenControlCenter = { tab ->
            controlCenterTab = tab
            controlCenterOpen = true
        },
    )

    val bgLongPressInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showDesktopMode = dexModeEnabled

        if (showDesktopMode) {
            DesktopModeScreen(
                allApps = allApps,
                themeMode = themeMode,
                specLayout = specLayout,
                photoAspect = photoAspect,
                photoVersion = photoVersion,
                wallpaperIdx = wallpaperIdx,
                wallpaperVersion = wallpaperVersion,
                iconStyle = iconStyle,
                tintIdx = tintIdx,
                widgetRuntime = widgetRuntime,
                isHomeMode = isHomeMode,
                onSwitchToVertical = {
                    dexModeEnabled = false
                    prefs.setLauncherDexModeEnabled(false)
                    onUpdateOrientation(0)
                    com.wakanakinme.aiservise.pro.FreeformWindowLauncher.applyDexOrientationShellAsync(context, false)
                    com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                },
                onOpenWakana = onOpenWakana,
                onPickGalleryWallpaper = {
                    activeImageSourceTarget = ImagePickTarget.WALLPAPER
                },
                onExitPreview = onExitPreview,
            )
        } else {
    val shadeBlurDp by animateDpAsState(
        targetValue = if (controlCenterOpen || lockScreenOpen) 36.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "originShadeBlur",
    )
    IosLiquidWallpaper(
        presetIndex = wallpaperIdx,
        customWallpaperVersion = wallpaperVersion,
        modifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && shadeBlurDp > 0.5.dp) {
            Modifier.blur(shadeBlurDp)
        } else {
            Modifier
        },
    ) {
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
                        adaptive = originAdaptive,
                        netDownBps = widgetRuntime.netDownBps,
                        onOpenNotifications = {
                            controlCenterTab = 1
                            controlCenterOpen = true
                        },
                        onClickSettings = {
                            if (systemBarStyle == 4) {
                                controlCenterTab = 0
                                controlCenterOpen = true
                            } else {
                                homeMenuOpen = true
                            }
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = editingWidgets,
                enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140)),
            ) {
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
                val density = LocalDensity.current
                var canvasRootOffsetX by remember { mutableFloatStateOf(0f) }
                var canvasRootOffsetY by remember { mutableFloatStateOf(0f) }
                var canvasWidthPx by remember { mutableFloatStateOf(1f) }
                var canvasHeightPx by remember { mutableFloatStateOf(1f) }

                val coresCompact = !widgetRuntime.cpuGpu.shellAvailable &&
                    widgetRuntime.cpuGpu.cores.all { it.freqMhz <= 0 }

                val pageLayouts = remember(
                    nonDockApps, extraPages, appPageMap, appSlotMap,
                    widgetPageMap, widgetSlotMap, enabledWidgetIds, photoAspect, cleanPhotoItemById, coresCompact,
                ) {
                    val maxPinnedAppPage = maxOf(
                        appPageMap.values.maxOrNull() ?: 0,
                        appSlotMap.values.maxOfOrNull { it.page } ?: 0,
                    )
                    val maxWidgetPage = enabledWidgetIds.maxOfOrNull { id ->
                        (widgetSlotMap[id]?.page ?: widgetPageMap[id] ?: 0).coerceIn(0, 20)
                    } ?: 0
                    val totalHomePages = (maxOf(maxPinnedAppPage, maxWidgetPage) + 1 + extraPages).coerceAtLeast(1)

                    val out = ArrayList<HomePageGridLayout>(totalHomePages)
                    for (p in 0 until totalHomePages) {
                        val occupied = Array(HOME_GRID_ROWS) { BooleanArray(HOME_GRID_COLS) }
                        val placedWidgets = ArrayList<PlacedWidgetItem>()

                        val pageWidgets = enabledWidgetIds.filter { id ->
                            (widgetSlotMap[id]?.page ?: widgetPageMap[id] ?: 0).coerceIn(0, 20) == p
                        }

                        // Place widgets first honoring exact (row, col) and true compact footprint
                        val sortedWidgets = pageWidgets.sortedWith(
                            compareBy<String>(
                                { if (widgetSlotMap[it]?.page == p) 0 else 1 },
                                { widgetSlotMap[it]?.row ?: Int.MAX_VALUE },
                                { widgetSlotMap[it]?.col ?: Int.MAX_VALUE },
                            ),
                        )
                        for (wId in sortedWidgets) {
                            val cleanAspect = cleanPhotoItemById[wId]?.aspect ?: 0
                            val span = widgetRowSpan(
                                widgetId = wId,
                                photoAspect = photoAspect,
                                coresCompact = coresCompact,
                                cleanPhotoAspect = cleanAspect,
                            ).coerceIn(1, 6)
                            val colSpan = widgetColSpan(
                                widgetId = wId,
                                photoAspect = photoAspect,
                                cleanPhotoAspect = cleanAspect,
                            ).coerceIn(1, HOME_GRID_COLS)
                            val slot = widgetSlotMap[wId]?.takeIf { it.page == p }
                            val chosen = findFreeWidgetSlot(occupied, span, colSpan, slot?.row, slot?.col)
                            if (chosen != null) {
                                val (chosenRow, chosenCol) = chosen
                                for (r in chosenRow until (chosenRow + span).coerceAtMost(HOME_GRID_ROWS)) {
                                    for (c in chosenCol until (chosenCol + colSpan).coerceAtMost(HOME_GRID_COLS)) {
                                        occupied[r][c] = true
                                    }
                                }
                                placedWidgets.add(PlacedWidgetItem(wId, chosenRow, span, chosenCol, colSpan))
                            }
                        }

                        // Place apps honoring exact (row, col) slots with 2-subRow footprint
                        val placedApps = ArrayList<PlacedAppItem>()
                        val pageApps = nonDockApps.filter { app ->
                            val sp = appSlotMap[app.packageName]?.page
                            val pp = appPageMap[app.packageName]
                            (sp ?: pp) == p
                        }.sortedWith(
                            compareBy<LauncherAppEntry>(
                                { if (appSlotMap[it.packageName]?.page == p) 0 else 1 },
                                { appSlotMap[it.packageName]?.row ?: Int.MAX_VALUE },
                                { appSlotMap[it.packageName]?.col ?: Int.MAX_VALUE },
                            ),
                        )
                        for (app in pageApps) {
                            val slot = appSlotMap[app.packageName]?.takeIf { it.page == p }
                            val chosen = findFreeAppCell(occupied, slot?.row, slot?.col)
                            if (chosen != null) {
                                for (dr in 0 until APP_ROW_SPAN) {
                                    if (chosen.first + dr < HOME_GRID_ROWS) {
                                        occupied[chosen.first + dr][chosen.second] = true
                                    }
                                }
                                placedApps.add(PlacedAppItem(app, chosen.first, chosen.second))
                            }
                        }

                        var hintRow: Int? = null
                        if (p == 0 && placedApps.isEmpty() && placedWidgets.isNotEmpty()) {
                            for (r in 0..(HOME_GRID_ROWS - APP_ROW_SPAN)) {
                                val bothFree = (r until r + APP_ROW_SPAN).all { rr ->
                                    (0 until HOME_GRID_COLS).none { occupied[rr][it] }
                                }
                                if (bothFree) {
                                    hintRow = r
                                    break
                                }
                            }
                        }

                        out.add(
                            HomePageGridLayout(
                                widgets = placedWidgets.sortedWith(compareBy({ it.row }, { it.col })),
                                apps = placedApps,
                                freeHintRow = hintRow,
                            ),
                        )
                    }
                    out
                }

                val totalPages = pageLayouts.size + 1 // +1 rightmost page for All Apps drawer
                val pagerState = rememberPagerState(pageCount = { totalPages.coerceAtLeast(2) })

                val pageSpring = remember {
                    spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                }

                LaunchedEffect(pageLayouts.size) {
                    computedAppPageCount = pageLayouts.size
                }
                LaunchedEffect(pendingScrollPage, totalPages) {
                    val target = pendingScrollPage ?: return@LaunchedEffect
                    pendingScrollPage = null
                    if (target in 0 until totalPages) {
                        pagerState.animateScrollToPage(target, animationSpec = pageSpring)
                    }
                }

                // Always return cleanly to Page 1 (Page 0) whenever Home button / launcher intent arrives
                LaunchedEffect(homeResetNonce) {
                    if (homeResetNonce > 0) {
                        searchOpen = false
                        searchQuery = ""
                        drawerSearchQuery = ""
                        homeMenuOpen = false
                        customizeOpen = false
                        editingWidgets = false
                        activeAppMenu = null
                        moveAppTarget = null
                        addToPageTarget = null
                        addToSlotTarget = null
                        activeWidgetMenu = null
                        moveWidgetTarget = null
                        floatingDrag = null
                        if (pagerState.currentPage != 0) {
                            pagerState.animateScrollToPage(0, animationSpec = pageSpring)
                        }
                    }
                }

                // Auto-flip page when hovering near left/right edge while floating-dragging
                val activeDragNow = floatingDrag
                val dragEdgeDirection = remember(activeDragNow, canvasRootOffsetX, canvasWidthPx, pagerState.currentPage) {
                    if (activeDragNow == null || !activeDragNow.moved) {
                        0
                    } else {
                        val localX = activeDragNow.fingerRootX - canvasRootOffsetX
                        val edgePx = with(density) { 28.dp.toPx() }
                        when {
                            localX < edgePx && pagerState.currentPage > 0 -> -1
                            localX > canvasWidthPx - edgePx && pagerState.currentPage < pageLayouts.lastIndex -> +1
                            else -> 0
                        }
                    }
                }
                LaunchedEffect(dragEdgeDirection, pagerState.currentPage) {
                    if (dragEdgeDirection != 0) {
                        delay(420L)
                        val target = (pagerState.currentPage + dragEdgeDirection).coerceIn(0, pageLayouts.lastIndex)
                        if (target != pagerState.currentPage) {
                            pagerState.animateScrollToPage(target, animationSpec = pageSpring)
                        }
                    }
                }

                BackHandler {
                    when {
                        lockScreenOpen -> lockScreenOpen = false
                        controlCenterOpen -> controlCenterOpen = false
                        viewingCleanPhotoBmp != null -> viewingCleanPhotoBmp = null
                        pendingCleanPhotoCropBmp != null -> {
                            pendingCleanPhotoCropBmp = null
                            pendingCleanPhotoWidgetId = null
                        }
                        pendingWallpaperCropBmp != null -> pendingWallpaperCropBmp = null
                        dockGroupEditorTarget != null -> dockGroupEditorTarget = null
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
                        pagerState.currentPage != 0 -> scope.launch {
                            pagerState.animateScrollToPage(0, animationSpec = pageSpring)
                        }
                        !isHomeMode -> onExitPreview()
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                canvasRootOffsetX = pos.x
                                canvasRootOffsetY = pos.y
                                canvasWidthPx = coords.size.width.toFloat().coerceAtLeast(1f)
                                canvasHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
                            },
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !searchOpen && !editingWidgets && floatingDrag == null && !controlCenterOpen && !lockScreenOpen,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val rawOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                            val absOffset = abs(rawOffset)
                            val pageScale = if (themeMode == 3) 1f - (absOffset * 0.06f) else 1f - (absOffset * 0.025f)
                            val pageAlpha = if (themeMode == 3) 1f - (absOffset * 0.28f) else 1f
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        alpha = pageAlpha
                                        translationX = rawOffset * (if (themeMode == 3) 26f else 10f)
                                    },
                            ) {
                                if (page < pageLayouts.size) {
                                    val pageLayout = pageLayouts[page]
                                    val widgetsOnPage = pageLayout.widgets
                                    val appsOnPage = pageLayout.apps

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
                                                    text = "Geser ke kanan untuk lihat semua aplikasi, atau tahan titik mana saja di layar untuk menaruh apk bebas.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = WakanaPalette.Mist,
                                                    textAlign = TextAlign.Center,
                                                )
                                                WakanaButton(
                                                    text = "Taruh Aplikasi ke Halaman Ini",
                                                    primary = true,
                                                    onClick = {
                                                        addToSlotTarget = Prefs.LauncherCellPos(page, 0, 0)
                                                        addToPageTarget = page
                                                    },
                                                    modifier = Modifier.testTag("launcher_fill_page_button"),
                                                )
                                                WakanaButton(
                                                    text = "Lihat Semua Aplikasi →",
                                                    primary = false,
                                                    onClick = {
                                                        scope.launch { pagerState.animateScrollToPage(pageLayouts.size) }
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

                                    if (widgetsOnPage.isEmpty() && appsOnPage.isEmpty()) {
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
                                        val touchSlopPx = with(density) { 12.dp.toPx() }
                                        val finishFloatingDrag: () -> Unit = finish@{
                                            val drag = floatingDrag ?: return@finish
                                            floatingDrag = null
                                            if (!drag.moved) {
                                                when (drag) {
                                                    is FloatingDragItem.AppDrag -> activeAppMenu = drag.app
                                                    is FloatingDragItem.WidgetDrag -> activeWidgetMenu = drag.widgetId
                                                }
                                                return@finish
                                            }
                                            val dropPage = pagerState.currentPage.coerceIn(0, pageLayouts.lastIndex)
                                            val cellWPx = canvasWidthPx / HOME_GRID_COLS
                                            val cellHPx = canvasHeightPx / HOME_GRID_ROWS
                                            val localCenterX = (drag.fingerRootX - canvasRootOffsetX - drag.itemTopLeftOffsetX) + cellWPx / 2f
                                            val topLocalY = drag.fingerRootY - canvasRootOffsetY - drag.itemTopLeftOffsetY

                                            when (drag) {
                                                is FloatingDragItem.AppDrag -> {
                                                    val maxAppRow = (HOME_GRID_ROWS - APP_ROW_SPAN).coerceAtLeast(0)
                                                    val targetRow = (topLocalY / cellHPx).roundToInt().coerceIn(0, maxAppRow)
                                                    val targetCol = (localCenterX / cellWPx).toInt().coerceIn(0, HOME_GRID_COLS - 1)
                                                    val targetLayout = pageLayouts[dropPage]
                                                    val hitWidget = targetLayout.widgets.any { w ->
                                                        rangesOverlap(targetRow, APP_ROW_SPAN, w.row, w.rowSpan) &&
                                                            targetCol in w.col until (w.col + w.colSpan)
                                                    }
                                                    if (hitWidget) {
                                                        Toast.makeText(context, "Area ditempati widget — pilih slot kosong ya", Toast.LENGTH_SHORT).show()
                                                        return@finish
                                                    }
                                                    val nextSlots = appSlotMap.toMutableMap()
                                                    val occupant = targetLayout.apps.firstOrNull { other ->
                                                        other.app.packageName != drag.app.packageName &&
                                                            other.col == targetCol &&
                                                            rangesOverlap(targetRow, APP_ROW_SPAN, other.row, APP_ROW_SPAN)
                                                    }
                                                    if (occupant != null) {
                                                        nextSlots[occupant.app.packageName] = Prefs.LauncherCellPos(
                                                            drag.originPage,
                                                            drag.originRow,
                                                            drag.originCol,
                                                        )
                                                    }
                                                    nextSlots[drag.app.packageName] = Prefs.LauncherCellPos(dropPage, targetRow, targetCol)
                                                    appSlotMap = nextSlots
                                                    prefs.saveAllLauncherAppSlots(nextSlots)
                                                    appPageMap = prefs.launcherAppPageMap()
                                                }

                                                is FloatingDragItem.WidgetDrag -> {
                                                    val maxStartRow = (HOME_GRID_ROWS - drag.rowSpan).coerceAtLeast(0)
                                                    val maxStartCol = (HOME_GRID_COLS - drag.colSpan).coerceAtLeast(0)
                                                    val leftLocalX = drag.fingerRootX - canvasRootOffsetX - drag.itemTopLeftOffsetX
                                                    val targetRow = (topLocalY / cellHPx).roundToInt().coerceIn(0, maxStartRow)
                                                    val targetCol = (leftLocalX / cellWPx).roundToInt().coerceIn(0, maxStartCol)
                                                    val targetLayout = pageLayouts[dropPage]
                                                    val nextWidgetSlots = widgetSlotMap.toMutableMap()
                                                    val blockingWidget = targetLayout.widgets.firstOrNull { other ->
                                                        other.widgetId != drag.widgetId &&
                                                            rangesOverlap(targetRow, drag.rowSpan, other.row, other.rowSpan) &&
                                                            rangesOverlap(targetCol, drag.colSpan, other.col, other.colSpan)
                                                    }
                                                    if (blockingWidget != null) {
                                                        nextWidgetSlots[blockingWidget.widgetId] = Prefs.WidgetSlotPos(
                                                            drag.originPage,
                                                            drag.originRow.coerceIn(0, (HOME_GRID_ROWS - blockingWidget.rowSpan).coerceAtLeast(0)),
                                                            drag.originCol.coerceIn(0, (HOME_GRID_COLS - blockingWidget.colSpan).coerceAtLeast(0)),
                                                        )
                                                    }
                                                    nextWidgetSlots[drag.widgetId] = Prefs.WidgetSlotPos(dropPage, targetRow, targetCol)
                                                    widgetSlotMap = nextWidgetSlots
                                                    prefs.saveAllLauncherWidgetSlots(nextWidgetSlots)
                                                    widgetPageMap = prefs.launcherWidgetPageMap()
                                                }
                                            }
                                        }

                                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                            val cellW = maxWidth / HOME_GRID_COLS
                                            val cellH = maxHeight / HOME_GRID_ROWS
                                            val cellWPx = canvasWidthPx / HOME_GRID_COLS
                                            val cellHPx = canvasHeightPx / HOME_GRID_ROWS

                                            // 1. Background 5x12 interactive empty sub-cells
                                            for (r in 0 until HOME_GRID_ROWS) {
                                                for (c in 0 until HOME_GRID_COLS) {
                                                    val cellOccupied = widgetsOnPage.any {
                                                        r in it.row until (it.row + it.rowSpan) &&
                                                            c in it.col until (it.col + it.colSpan)
                                                    } || appsOnPage.any {
                                                        r in it.row until (it.row + APP_ROW_SPAN) && it.col == c
                                                    }
                                                    if (!cellOccupied) {
                                                        val showSlotOutline = editingWidgets || floatingDrag != null
                                                        Box(
                                                            modifier = Modifier
                                                                .offset(x = cellW * c, y = cellH * r)
                                                                .size(width = cellW, height = cellH)
                                                                .padding(2.dp)
                                                                .then(
                                                                    if (showSlotOutline) {
                                                                        Modifier
                                                                            .clip(RoundedCornerShape(12.dp))
                                                                            .border(
                                                                                1.dp,
                                                                                Color(0x28FFFFFF),
                                                                                RoundedCornerShape(12.dp),
                                                                            )
                                                                    } else {
                                                                        Modifier
                                                                    },
                                                                )
                                                                .combinedClickable(
                                                                    interactionSource = remember(page, r, c) { MutableInteractionSource() },
                                                                    indication = null,
                                                                    onClick = {
                                                                        if (editingWidgets) {
                                                                            addToSlotTarget = Prefs.LauncherCellPos(
                                                                                page,
                                                                                r.coerceIn(0, HOME_GRID_ROWS - APP_ROW_SPAN),
                                                                                c,
                                                                            )
                                                                            addToPageTarget = page
                                                                        }
                                                                    },
                                                                    onLongClick = { homeMenuOpen = true },
                                                                ),
                                                        )
                                                    }
                                                }
                                            }

                                            // 2. Drop-target glow preview while floating-dragging
                                            val drag = floatingDrag
                                            if (drag != null && drag.moved && page == pagerState.currentPage) {
                                                when (drag) {
                                                    is FloatingDragItem.AppDrag -> {
                                                        val cx = (drag.fingerRootX - canvasRootOffsetX - drag.itemTopLeftOffsetX) + cellWPx / 2f
                                                        val ty = drag.fingerRootY - canvasRootOffsetY - drag.itemTopLeftOffsetY
                                                        val tr = (ty / cellHPx).roundToInt().coerceIn(0, HOME_GRID_ROWS - APP_ROW_SPAN)
                                                        val tc = (cx / cellWPx).toInt().coerceIn(0, HOME_GRID_COLS - 1)
                                                        Box(
                                                            modifier = Modifier
                                                                .offset(x = cellW * tc, y = cellH * tr)
                                                                .size(cellW, cellH * APP_ROW_SPAN)
                                                                .padding(3.dp)
                                                                .clip(RoundedCornerShape(16.dp))
                                                                .background(Color(0x407FD0FF))
                                                                .border(1.5.dp, Color(0xCC7FD0FF), RoundedCornerShape(16.dp)),
                                                        )
                                                    }

                                                    is FloatingDragItem.WidgetDrag -> {
                                                        val maxStartRow = (HOME_GRID_ROWS - drag.rowSpan).coerceAtLeast(0)
                                                        val maxStartCol = (HOME_GRID_COLS - drag.colSpan).coerceAtLeast(0)
                                                        val ty = drag.fingerRootY - canvasRootOffsetY - drag.itemTopLeftOffsetY
                                                        val lx = drag.fingerRootX - canvasRootOffsetX - drag.itemTopLeftOffsetX
                                                        val tr = (ty / cellHPx).roundToInt().coerceIn(0, maxStartRow)
                                                        val tc = (lx / cellWPx).roundToInt().coerceIn(0, maxStartCol)
                                                        Box(
                                                            modifier = Modifier
                                                                .offset(x = cellW * tc, y = cellH * tr)
                                                                .size(cellW * drag.colSpan, cellH * drag.rowSpan)
                                                                .padding(3.dp)
                                                                .clip(RoundedCornerShape(22.dp))
                                                                .background(Color(0x337FD0FF))
                                                                .border(1.8.dp, Color(0xCC7FD0FF), RoundedCornerShape(22.dp)),
                                                        )
                                                    }
                                                }
                                            }

                                            // 3. Widgets placed at exact (row, col) with compact height & width footprints
                                            widgetsOnPage.forEach { pw ->
                                                val wId = pw.widgetId
                                                val isThisDragging = (floatingDrag as? FloatingDragItem.WidgetDrag)?.widgetId == wId
                                                var itemRootX by remember(wId, page) { mutableFloatStateOf(0f) }
                                                var itemRootY by remember(wId, page) { mutableFloatStateOf(0f) }

                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = cellW * pw.col, y = cellH * pw.row)
                                                        .size(width = cellW * pw.colSpan, height = cellH * pw.rowSpan)
                                                        .padding(
                                                            horizontal = if (pw.colSpan < HOME_GRID_COLS) 3.dp else 0.dp,
                                                            vertical = 2.dp,
                                                        )
                                                        .graphicsLayer { alpha = if (isThisDragging) 0.16f else 1f }
                                                        .onGloballyPositioned { coords ->
                                                            val p = coords.positionInRoot()
                                                            itemRootX = p.x
                                                            itemRootY = p.y
                                                        }
                                                        .then(
                                                            if (editingWidgets) {
                                                                Modifier.pointerInput(wId, page, pw.row, pw.col, pw.rowSpan, pw.colSpan) {
                                                                    var startX = 0f
                                                                    var startY = 0f
                                                                    var curX = 0f
                                                                    var curY = 0f
                                                                    detectDragGestures(
                                                                        onDragStart = { localStart ->
                                                                            startX = itemRootX + localStart.x
                                                                            startY = itemRootY + localStart.y
                                                                            curX = startX
                                                                            curY = startY
                                                                            floatingDrag = FloatingDragItem.WidgetDrag(
                                                                                widgetId = wId,
                                                                                rowSpan = pw.rowSpan,
                                                                                colSpan = pw.colSpan,
                                                                                originPage = page,
                                                                                originRow = pw.row,
                                                                                originCol = pw.col,
                                                                                fingerRootX = startX,
                                                                                fingerRootY = startY,
                                                                                itemTopLeftOffsetX = localStart.x,
                                                                                itemTopLeftOffsetY = localStart.y,
                                                                                moved = true,
                                                                            )
                                                                        },
                                                                        onDragEnd = { finishFloatingDrag() },
                                                                        onDragCancel = { floatingDrag = null },
                                                                        onDrag = { change, dragAmount ->
                                                                            change.consume()
                                                                            curX += dragAmount.x
                                                                            curY += dragAmount.y
                                                                            val prev = floatingDrag as? FloatingDragItem.WidgetDrag ?: return@detectDragGestures
                                                                            floatingDrag = prev.copy(
                                                                                fingerRootX = curX,
                                                                                fingerRootY = curY,
                                                                                moved = true,
                                                                            )
                                                                        },
                                                                    )
                                                                }
                                                            } else {
                                                                Modifier.pointerInput(wId, page, pw.row, pw.col, pw.rowSpan, pw.colSpan) {
                                                                    var startX = 0f
                                                                    var startY = 0f
                                                                    var curX = 0f
                                                                    var curY = 0f
                                                                    detectDragGesturesAfterLongPress(
                                                                        onDragStart = { localStart ->
                                                                            startX = itemRootX + localStart.x
                                                                            startY = itemRootY + localStart.y
                                                                            curX = startX
                                                                            curY = startY
                                                                            floatingDrag = FloatingDragItem.WidgetDrag(
                                                                                widgetId = wId,
                                                                                rowSpan = pw.rowSpan,
                                                                                colSpan = pw.colSpan,
                                                                                originPage = page,
                                                                                originRow = pw.row,
                                                                                originCol = pw.col,
                                                                                fingerRootX = startX,
                                                                                fingerRootY = startY,
                                                                                itemTopLeftOffsetX = localStart.x,
                                                                                itemTopLeftOffsetY = localStart.y,
                                                                                moved = false,
                                                                            )
                                                                        },
                                                                        onDragEnd = { finishFloatingDrag() },
                                                                        onDragCancel = { floatingDrag = null },
                                                                        onDrag = { change, dragAmount ->
                                                                            change.consume()
                                                                            curX += dragAmount.x
                                                                            curY += dragAmount.y
                                                                            val dist = hypot((curX - startX).toDouble(), (curY - startY).toDouble()).toFloat()
                                                                            val prev = floatingDrag as? FloatingDragItem.WidgetDrag ?: return@detectDragGesturesAfterLongPress
                                                                            floatingDrag = prev.copy(
                                                                                fingerRootX = curX,
                                                                                fingerRootY = curY,
                                                                                moved = prev.moved || dist > touchSlopPx,
                                                                            )
                                                                        },
                                                                    )
                                                                }
                                                            },
                                                        ),
                                                ) {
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
                                                        canMoveUp = pw.row > 0,
                                                        canMoveDown = pw.row + pw.rowSpan < HOME_GRID_ROWS,
                                                        currentPage = page,
                                                        onMoveUp = {
                                                            val nextRow = (pw.row - 1).coerceAtLeast(0)
                                                            prefs.setLauncherWidgetSlot(wId, Prefs.WidgetSlotPos(page, nextRow, pw.col))
                                                            widgetSlotMap = prefs.launcherWidgetSlotMap()
                                                        },
                                                        onMoveDown = {
                                                            val nextRow = (pw.row + 1).coerceAtMost((HOME_GRID_ROWS - pw.rowSpan).coerceAtLeast(0))
                                                            prefs.setLauncherWidgetSlot(wId, Prefs.WidgetSlotPos(page, nextRow, pw.col))
                                                            widgetSlotMap = prefs.launcherWidgetSlotMap()
                                                        },
                                                        onMoveLeftPage = { moveWidgetToPage(wId, (page - 1).coerceAtLeast(0)) },
                                                        onMoveRightPage = { moveWidgetToPage(wId, page + 1) },
                                                        onHideWidget = { hideWidgetById(wId) },
                                                        onLongPressWidget = { activeWidgetMenu = it },
                                                        externalDragHandled = true,
                                                    )
                                                }
                                            }

                                            // 4. Optional clean quick hint on an empty band on Page 0 only when no apps placed yet
                                            val hintRow = pageLayout.freeHintRow
                                            if (hintRow != null && !editingWidgets && appsOnPage.isEmpty()) {
                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = 0.dp, y = cellH * hintRow)
                                                        .size(width = maxWidth, height = cellH * APP_ROW_SPAN)
                                                        .padding(vertical = 2.dp),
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
                                                                    text = "Bebas Atur Atas, Bawah, Kiri, Kanan",
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = WakanaPalette.White,
                                                                )
                                                                Text(
                                                                    text = "Tahan & geser widget/apk melayang bebas ke slot mana saja.",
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
                                                                        .clickable {
                                                                            addToSlotTarget = Prefs.LauncherCellPos(0, hintRow, 0)
                                                                            addToPageTarget = 0
                                                                        }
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
                                                                            scope.launch { pagerState.animateScrollToPage(pageLayouts.size) }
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

                                            // 5. Apps placed freely at exact (row, col) with smooth long-press floating drag
                                            appsOnPage.forEach { pa ->
                                                val app = pa.app
                                                val isThisDragging = (floatingDrag as? FloatingDragItem.AppDrag)?.app?.packageName == app.packageName
                                                var appRootX by remember(app.packageName, page) { mutableFloatStateOf(0f) }
                                                var appRootY by remember(app.packageName, page) { mutableFloatStateOf(0f) }

                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = cellW * pa.col, y = cellH * pa.row)
                                                        .size(width = cellW, height = cellH * APP_ROW_SPAN)
                                                        .graphicsLayer { alpha = if (isThisDragging) 0.14f else 1f }
                                                        .onGloballyPositioned { coords ->
                                                            val p = coords.positionInRoot()
                                                            appRootX = p.x
                                                            appRootY = p.y
                                                        }
                                                        .pointerInput(app.packageName, page, pa.row, pa.col) {
                                                            var startX = 0f
                                                            var startY = 0f
                                                            var curX = 0f
                                                            var curY = 0f
                                                            detectDragGesturesAfterLongPress(
                                                                onDragStart = { localStart ->
                                                                    startX = appRootX + localStart.x
                                                                    startY = appRootY + localStart.y
                                                                    curX = startX
                                                                    curY = startY
                                                                    floatingDrag = FloatingDragItem.AppDrag(
                                                                        app = app,
                                                                        originPage = page,
                                                                        originRow = pa.row,
                                                                        originCol = pa.col,
                                                                        fingerRootX = startX,
                                                                        fingerRootY = startY,
                                                                        itemTopLeftOffsetX = localStart.x,
                                                                        itemTopLeftOffsetY = localStart.y,
                                                                        moved = false,
                                                                    )
                                                                },
                                                                onDragEnd = { finishFloatingDrag() },
                                                                onDragCancel = { floatingDrag = null },
                                                                onDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    curX += dragAmount.x
                                                                    curY += dragAmount.y
                                                                    val dist = hypot((curX - startX).toDouble(), (curY - startY).toDouble()).toFloat()
                                                                    val prev = floatingDrag as? FloatingDragItem.AppDrag ?: return@detectDragGesturesAfterLongPress
                                                                    floatingDrag = prev.copy(
                                                                        fingerRootX = curX,
                                                                        fingerRootY = curY,
                                                                        moved = prev.moved || dist > touchSlopPx,
                                                                    )
                                                                },
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    IosAppIconTile(
                                                        app = app,
                                                        showLabel = true,
                                                        compact5Col = true,
                                                        onClick = { IosLauncherManager.launchApp(context, app) },
                                                        onLongClick = {},
                                                        disableLongClick = true,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    AllAppsDrawerPage(
                                        allApps = activeApps,
                                        favoritePkgs = favoriteApps.map { it.packageName }.toSet(),
                                        toolPkgs = toolApps.map { it.packageName }.toSet(),
                                        healingPkgs = healingApps.map { it.packageName }.toSet(),
                                        selectedCategory = drawerCategoryFilter,
                                        onSelectCategory = { drawerCategoryFilter = it },
                                        onManageCategory = { cat -> dockGroupEditorTarget = cat },
                                        query = drawerSearchQuery,
                                        onQueryChange = { drawerSearchQuery = it },
                                        onLaunch = { IosLauncherManager.launchApp(context, it) },
                                        onLongPress = { activeAppMenu = it },
                                    )
                                }
                            }
                        }

                            // 6. Top-level floating overlay layer ("geser melayang") rendered right under the finger across pages
                            val floatItem = floatingDrag
                            if (floatItem != null) {
                                val cellW = with(density) { (canvasWidthPx / HOME_GRID_COLS).toDp() }
                                val cellH = with(density) { (canvasHeightPx / HOME_GRID_ROWS).toDp() }
                                val posX = (floatItem.fingerRootX - canvasRootOffsetX - floatItem.itemTopLeftOffsetX).roundToInt()
                                val posY = (floatItem.fingerRootY - canvasRootOffsetY - floatItem.itemTopLeftOffsetY).roundToInt()

                                when (floatItem) {
                                    is FloatingDragItem.AppDrag -> {
                                        Box(
                                            modifier = Modifier
                                                .zIndex(120f)
                                                .offset { IntOffset(posX, posY) }
                                                .size(cellW, cellH * APP_ROW_SPAN)
                                                .graphicsLayer {
                                                    scaleX = 1.14f
                                                    scaleY = 1.14f
                                                    alpha = 0.94f
                                                }
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(Color(0x55121826))
                                                .border(1.4.dp, Color(0xAA7FD0FF), RoundedCornerShape(18.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            IosAppIconTile(
                                                app = floatItem.app,
                                                showLabel = true,
                                                compact5Col = true,
                                                onClick = {},
                                                onLongClick = {},
                                                disableLongClick = true,
                                            )
                                        }
                                    }

                                    is FloatingDragItem.WidgetDrag -> {
                                        Box(
                                            modifier = Modifier
                                                .zIndex(120f)
                                                .offset { IntOffset(posX, posY) }
                                                .size(cellW * floatItem.colSpan, cellH * floatItem.rowSpan)
                                                .graphicsLayer {
                                                    scaleX = 0.96f
                                                    scaleY = 0.96f
                                                    alpha = 0.92f
                                                }
                                                .clip(RoundedCornerShape(22.dp))
                                                .border(2.dp, Color(0xCC7FD0FF), RoundedCornerShape(22.dp)),
                                        ) {
                                            SingleLauncherWidgetItem(
                                                widgetId = floatItem.widgetId,
                                                themeMode = themeMode,
                                                showClockInRow = wClock,
                                                showTelemetryInRow = wTelemetry,
                                                specLayout = specLayout,
                                                photoAspect = photoAspect,
                                                photoVersion = photoVersion,
                                                runtime = widgetRuntime,
                                                editingWidgets = false,
                                                canMoveUp = false,
                                                canMoveDown = false,
                                                currentPage = floatItem.originPage,
                                                onMoveUp = {},
                                                onMoveDown = {},
                                                onMoveLeftPage = {},
                                                onMoveRightPage = {},
                                                onHideWidget = {},
                                                onLongPressWidget = {},
                                                externalDragHandled = true,
                                            )
                                        }
                                    }
                                }
                            }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = searchOpen,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
                            ),
                            exit = fadeOut(tween(140)) + scaleOut(
                                targetScale = 0.96f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(140f),
                        ) {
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
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Bottom indicator bar: [Cari] · [page dots] · [Semua Apk]
                    val inAllApps = pagerState.currentPage == totalPages - 1 && !searchOpen
                    val searchPillInteract = remember { MutableInteractionSource() }
                    val searchPillPressed by searchPillInteract.collectIsPressedAsState()
                    val searchPillScale by animateFloatAsState(
                        targetValue = if (searchPillPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "searchPillScale",
                    )
                    val allAppsInteract = remember { MutableInteractionSource() }
                    val allAppsPressed by allAppsInteract.collectIsPressedAsState()
                    val allAppsScale by animateFloatAsState(
                        targetValue = if (allAppsPressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "allAppsPillScale",
                    )
                    val allAppsBg by animateColorAsState(
                        targetValue = if (inAllApps) Color(0x4764D2FF) else Color(0x28FFFFFF),
                        animationSpec = tween(220),
                        label = "allAppsPillBg",
                    )
                    val allAppsBorder by animateColorAsState(
                        targetValue = if (inAllApps) Color(0xCC7FD0FF) else Color(0x48FFFFFF),
                        animationSpec = tween(220),
                        label = "allAppsPillBorder",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .graphicsLayer {
                                    scaleX = searchPillScale
                                    scaleY = searchPillScale
                                }
                                .clip(CircleShape)
                                .background(if (searchOpen) Color(0x44FFFFFF) else Color(0x24FFFFFF))
                                .border(1.dp, if (searchOpen) Color(0xAAFFFFFF) else Color(0x38FFFFFF), CircleShape)
                                .clickable(
                                    interactionSource = searchPillInteract,
                                    indication = androidx.compose.foundation.LocalIndication.current,
                                ) { searchOpen = !searchOpen }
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
                                    text = "Cari",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WakanaPalette.White,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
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
                                val dotWidth by animateDpAsState(
                                    targetValue = if (active) 14.dp else 6.dp,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                                    label = "dotWidth_$i",
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = when {
                                        active && isDrawerDot -> Color(0xFF7FD0FF)
                                        active -> WakanaPalette.White
                                        isDrawerDot -> Color(0x667FD0FF)
                                        else -> Color(0x4DFFFFFF)
                                    },
                                    animationSpec = tween(200),
                                    label = "dotColor_$i",
                                )
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .clickable {
                                            searchOpen = false
                                            scope.launch {
                                                pagerState.animateScrollToPage(i, animationSpec = pageSpring)
                                            }
                                        },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .graphicsLayer {
                                        scaleX = allAppsScale
                                        scaleY = allAppsScale
                                    }
                                    .clip(CircleShape)
                                    .background(allAppsBg)
                                    .border(1.dp, allAppsBorder, CircleShape)
                                    .clickable(
                                        interactionSource = allAppsInteract,
                                        indication = androidx.compose.foundation.LocalIndication.current,
                                    ) {
                                        searchOpen = false
                                        val target = if (pagerState.currentPage == pageLayouts.size) 0 else pageLayouts.size
                                        scope.launch {
                                            pagerState.animateScrollToPage(target, animationSpec = pageSpring)
                                        }
                                    }
                                    .testTag("launcher_all_apps_pill")
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = "Semua Apk aktif",
                                        tint = if (inAllApps) Color(0xFF7FD0FF) else Color(0xFFAEE2FF),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Semua",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (inAllApps) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (inAllApps) Color(0xFF7FD0FF) else WakanaPalette.White,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x3364D2FF))
                                    .border(1.dp, Color(0x997FD0FF), CircleShape)
                                    .clickable {
                                        searchOpen = false
                                        dexModeEnabled = true
                                        prefs.setLauncherDexModeEnabled(true)
                                        onUpdateOrientation(1)
                                        com.wakanakinme.aiservise.pro.FreeformWindowLauncher.applyDexOrientationShellAsync(context, true)
                                        com.wakanakinme.aiservise.overlay.OverlayService.applyNow()
                                    }
                                    .testTag("launcher_beranda_dex_btn")
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.DesktopWindows,
                                        contentDescription = "Aktifkan Mode DeX",
                                        tint = Color(0xFF7FD0FF),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "DeX",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WakanaPalette.White,
                                    )
                                }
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
                                    text = "Control Center & Notifikasi",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        controlCenterTab = 0
                                        controlCenterOpen = true
                                    },
                                    modifier = Modifier.testTag("launcher_menu_control_center"),
                                )
                                WakanaButton(
                                    text = "Layar Kunci OriginOS 7",
                                    primary = false,
                                    onClick = {
                                        homeMenuOpen = false
                                        lockScreenOpen = true
                                    },
                                    modifier = Modifier.testTag("launcher_menu_lock_screen"),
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
                                        scope.launch { pagerState.animateScrollToPage(pageLayouts.size) }
                                    },
                                    modifier = Modifier.testTag("launcher_menu_all_apps"),
                                )
                                WakanaButton(
                                    text = "+ Taruh Aplikasi di Halaman Ini",
                                    primary = false,
                                    onClick = {
                                        val curP = pagerState.currentPage.coerceIn(0, (pageLayouts.size - 1).coerceAtLeast(0))
                                        homeMenuOpen = false
                                        addToSlotTarget = null
                                        addToPageTarget = curP
                                    },
                                    modifier = Modifier.testTag("launcher_menu_place_app"),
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
                                            val newPageIdx = pageLayouts.size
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

            // Floating Frosted Liquid Glass Multi-Dock (Utama, Favorit, Apk Tool, Apk Healing)
            val dockFillColors = when (themeMode) {
                1 -> listOf(Color(0x3820354F), Color(0x220E1624))
                2 -> listOf(Color(0x3B442144), Color(0x24130D1B))
                3 -> listOf(
                    Color(0x36FFFFFF),
                    Color(0x1EFFFFFF),
                    Color(0x18FFFFFF),
                )
                else -> listOf(Color(0x38FFFFFF), Color(0x1D0E1218))
            }
            val dockRimColors = when (themeMode) {
                1 -> listOf(Color(0x667FD0FF), Color(0x1880A8FF))
                2 -> listOf(Color(0x6DFF9CE3), Color(0x188CEBFF))
                3 -> listOf(
                    Color(0x8EFFFFFF),
                    Color(0x36FFFFFF),
                    Color(0x24FFFFFF),
                )
                else -> listOf(Color(0x66FFFFFF), Color(0x18FFFFFF))
            }
            val currentDockApps = when (activeDockGroup) {
                1 -> favoriteApps
                2 -> toolApps
                3 -> healingApps
                else -> dockApps
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dockShape = RoundedCornerShape(if (themeMode == 3) 28.dp else 26.dp)
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(Brush.verticalGradient(colors = dockFillColors))
                        .border(
                            width = if (themeMode == 3) 0.9.dp else 1.dp,
                            brush = Brush.verticalGradient(colors = dockRimColors),
                            shape = dockShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            data class DockTabMeta(
                                val idx: Int,
                                val label: String,
                                val icon: ImageVector,
                                val accent: Color,
                            )
                            val dockTabs = listOf(
                                DockTabMeta(0, "Utama", Icons.Rounded.Apps, WakanaPalette.White),
                                DockTabMeta(1, "Favorit", Icons.Rounded.Favorite, Color(0xFFFF7DB8)),
                                DockTabMeta(2, "Apk Tool", Icons.Rounded.Build, Color(0xFF7FD0FF)),
                                DockTabMeta(3, "Apk Healing", Icons.Rounded.Spa, Color(0xFF5CE09A)),
                            )
                            dockTabs.forEach { tab ->
                                val selected = activeDockGroup == tab.idx
                                val chipBg by animateColorAsState(
                                    targetValue = if (selected) tab.accent.copy(alpha = 0.24f) else Color(0x18FFFFFF),
                                    animationSpec = tween(200),
                                    label = "dockTabBg_${tab.idx}",
                                )
                                val chipBorder by animateColorAsState(
                                    targetValue = if (selected) tab.accent.copy(alpha = 0.85f) else Color(0x28FFFFFF),
                                    animationSpec = tween(200),
                                    label = "dockTabBorder_${tab.idx}",
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(chipBg)
                                        .border(1.dp, chipBorder, CircleShape)
                                        .clickable {
                                            activeDockGroup = tab.idx
                                            prefs.setLauncherActiveDockGroup(tab.idx)
                                        }
                                        .testTag("launcher_dock_tab_${tab.idx}")
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) tab.accent else WakanaPalette.Mist,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = tab.label,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) WakanaPalette.White else WakanaPalette.Silver,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        if (activeDockGroup in 1..3) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x28FFFFFF))
                                    .border(1.dp, Color(0x4DFFFFFF), CircleShape)
                                    .clickable { dockGroupEditorTarget = activeDockGroup }
                                    .testTag("launcher_dock_manage_button")
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Atur isi dok",
                                    tint = Color(0xFF7FD0FF),
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Atur",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WakanaPalette.White,
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = activeDockGroup to currentDockApps,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.97f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
                            )) togetherWith fadeOut(tween(120))
                        },
                        label = "dockStripTransition",
                    ) { (group, items) ->
                        if (items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x16FFFFFF))
                                    .border(1.dp, Color(0x2AFFFFFF), RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (group in 1..3) {
                                            dockGroupEditorTarget = group
                                        } else {
                                            pendingScrollPage = computedAppPageCount
                                        }
                                    }
                                    .testTag("launcher_dock_empty_add"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color(0xFF7FD0FF),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = when (group) {
                                            1 -> "Pilih Apk Favorit Anda"
                                            2 -> "Pilih Apk Tool Anda"
                                            3 -> "Pilih Apk Healing Anda"
                                            else -> "Pilih Apk Dock Utama"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WakanaPalette.White,
                                    )
                                }
                            }
                        } else if (items.size <= 5) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                items.forEach { app ->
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
                        } else {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                items(items, key = { "dock_${group}_${it.packageName}" }) { app ->
                                    IosAppIconTile(
                                        app = app,
                                        showLabel = false,
                                        compact5Col = true,
                                        onClick = { IosLauncherManager.launchApp(context, app) },
                                        onLongClick = { activeAppMenu = app },
                                        modifier = Modifier.width(56.dp),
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
    }

    // Long-press app action dialog
    activeAppMenu?.let { app ->
        val inDock = dockApps.any { it.packageName == app.packageName }
        val inFavorite = favoriteApps.any { it.packageName == app.packageName }
        val inTool = toolApps.any { it.packageName == app.packageName }
        val inHealing = healingApps.any { it.packageName == app.packageName }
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
                    val freeformSpec = remember(activeAppMenu) {
                        com.wakanakinme.aiservise.pro.FreeformWindowLauncher.computeBoundsForApp(
                            context,
                            app.packageName,
                            app.activityName,
                        )
                    }
                    val freeformOrientLabel = if (freeformSpec.orientation == com.wakanakinme.aiservise.pro.FreeformWindowLauncher.AppOrientation.LANDSCAPE) {
                        "Horizontal"
                    } else {
                        "Vertikal"
                    }
                    WakanaButton(
                        text = "Mengambang ($freeformOrientLabel · ${freeformSpec.widthDp}×${freeformSpec.heightDp}dp)",
                        primary = false,
                        onClick = {
                            activeAppMenu = null
                            val res = com.wakanakinme.aiservise.pro.FreeformWindowLauncher.launchInFreeform(context, app)
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("launcher_app_open_freeform_button"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        @Composable
                        fun DockCollectionToggleChip(
                            label: String,
                            active: Boolean,
                            accent: Color,
                            modifier: Modifier = Modifier,
                            onClick: () -> Unit,
                        ) {
                            Box(
                                modifier = modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) accent.copy(alpha = 0.24f) else Color(0x1EFFFFFF))
                                    .border(
                                        1.dp,
                                        if (active) accent.copy(alpha = 0.85f) else Color(0x33FFFFFF),
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable(onClick = onClick)
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (active) "✓ $label" else "+ $label",
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) accent else WakanaPalette.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        DockCollectionToggleChip(
                            label = "Favorit",
                            active = inFavorite,
                            accent = Color(0xFFFF7DB8),
                            modifier = Modifier.weight(1f),
                        ) {
                            val current = prefs.launcherFavoriteApps().toMutableList()
                            if (inFavorite) {
                                current.removeAll { it == app.packageName }
                            } else if (app.packageName !in current) {
                                current.add(app.packageName)
                            }
                            prefs.setLauncherFavoriteApps(current)
                            dockCollectionTick++
                            Toast.makeText(
                                context,
                                if (inFavorite) "${app.label} dihapus dari Favorit" else "${app.label} masuk Dok Favorit",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }

                        DockCollectionToggleChip(
                            label = "Tool",
                            active = inTool,
                            accent = Color(0xFF7FD0FF),
                            modifier = Modifier.weight(1f),
                        ) {
                            val base = if (prefs.launcherToolAppsCustomized()) {
                                prefs.launcherToolApps()
                            } else {
                                toolApps.map { it.packageName }
                            }
                            val current = base.toMutableList()
                            if (inTool) {
                                current.removeAll { it == app.packageName }
                            } else if (app.packageName !in current) {
                                current.add(app.packageName)
                            }
                            prefs.setLauncherToolApps(current)
                            dockCollectionTick++
                            Toast.makeText(
                                context,
                                if (inTool) "${app.label} dihapus dari Apk Tool" else "${app.label} masuk Dok Apk Tool",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }

                        DockCollectionToggleChip(
                            label = "Healing",
                            active = inHealing,
                            accent = Color(0xFF5CE09A),
                            modifier = Modifier.weight(1f),
                        ) {
                            val base = if (prefs.launcherHealingAppsCustomized()) {
                                prefs.launcherHealingApps()
                            } else {
                                healingApps.map { it.packageName }
                            }
                            val current = base.toMutableList()
                            if (inHealing) {
                                current.removeAll { it == app.packageName }
                            } else if (app.packageName !in current) {
                                current.add(app.packageName)
                            }
                            prefs.setLauncherHealingApps(current)
                            dockCollectionTick++
                            Toast.makeText(
                                context,
                                if (inHealing) "${app.label} dihapus dari Apk Healing" else "${app.label} masuk Dok Apk Healing",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    if (!inDock) {
                        if (pinnedPage == null) {
                            WakanaButton(
                                text = "Taruh di Beranda (Halaman 1)",
                                primary = false,
                                onClick = {
                                    prefs.setLauncherAppPage(app.packageName, 0)
                                    appPageMap = prefs.launcherAppPageMap()
                                    appSlotMap = prefs.launcherAppSlotMap()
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
                                    appSlotMap = prefs.launcherAppSlotMap()
                                    activeAppMenu = null
                                    Toast.makeText(context, "${app.label} dihapus dari Beranda", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }
                    WakanaButton(
                        text = if (inDock) "Keluarkan dari Dock Utama" else "Sematkan ke Dock Utama",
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
                            dockCollectionTick++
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

    // Multi-select editor dialog for Dok Favorit, Apk Tool, and Apk Healing
    dockGroupEditorTarget?.let { group ->
        val initialSelected = remember(group, favoriteApps, toolApps, healingApps) {
            when (group) {
                1 -> favoriteApps.map { it.packageName }
                2 -> toolApps.map { it.packageName }
                else -> healingApps.map { it.packageName }
            }
        }
        DockCollectionPickerDialog(
            group = group,
            allApps = activeApps,
            initialSelected = initialSelected,
            onDismiss = { dockGroupEditorTarget = null },
            onSave = { selectedPkgs ->
                when (group) {
                    1 -> prefs.setLauncherFavoriteApps(selectedPkgs)
                    2 -> prefs.setLauncherToolApps(selectedPkgs)
                    else -> prefs.setLauncherHealingApps(selectedPkgs)
                }
                activeDockGroup = group
                prefs.setLauncherActiveDockGroup(group)
                dockCollectionTick++
                dockGroupEditorTarget = null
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
                                appSlotMap = prefs.launcherAppSlotMap()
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
                            appSlotMap = prefs.launcherAppSlotMap()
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
                                appSlotMap = prefs.launcherAppSlotMap()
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

    // Pick app to add onto custom page / exact cell
    addToPageTarget?.let { targetPage ->
        val slotHint = addToSlotTarget
        AlertDialog(
            onDismissRequest = {
                addToPageTarget = null
                addToSlotTarget = null
            },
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
                                if (slotHint != null && slotHint.page == targetPage) {
                                    prefs.setLauncherAppSlot(app.packageName, slotHint)
                                    appSlotMap = prefs.launcherAppSlotMap()
                                } else {
                                    prefs.setLauncherAppPage(app.packageName, targetPage)
                                }
                                appPageMap = prefs.launcherAppPageMap()
                                if (targetPage >= prevPopulated && extraPages > 0) {
                                    val delta = targetPage - prevPopulated + 1
                                    val dec = (extraPages - delta).coerceAtLeast(0)
                                    extraPages = dec
                                    prefs.setLauncherExtraPages(dec)
                                }
                                addToPageTarget = null
                                addToSlotTarget = null
                                Toast.makeText(context, "${app.label} dipindah ke Halaman ${targetPage + 1}", Toast.LENGTH_SHORT).show()
                            },
                            onLongClick = {},
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        addToPageTarget = null
                        addToSlotTarget = null
                    },
                ) {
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
        val cleanCfg = if (isCleanPhotoWidgetId(wId)) cleanPhotoItemById[wId] ?: CleanPhotoWidgetItem(id = wId) else null
        AlertDialog(
            onDismissRequest = { activeWidgetMenu = null },
            containerColor = Color(0xEE10141C),
            title = {
                Text(text = widgetDisplayTitle(wId), color = WakanaPalette.White)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (cleanCfg != null) {
                        WakanaButton(
                            text = "Ganti Foto (Galeri + Crop)",
                            primary = true,
                            onClick = {
                                activeWidgetMenu = null
                                launchCleanPhotoPickerFor(wId)
                            },
                            modifier = Modifier.testTag("widget_menu_clean_pick"),
                        )
                        if (CustomImageStore.hasCustomCleanPhoto(context, key = cleanCfg.slotKey)) {
                            WakanaButton(
                                text = "Crop Ulang Foto Ini",
                                primary = false,
                                onClick = {
                                    activeWidgetMenu = null
                                    recropCleanPhotoFor(wId)
                                },
                                modifier = Modifier.testTag("widget_menu_clean_recrop"),
                            )
                        }
                        Text(
                            text = "Mode Tampil di Widget",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        WakanaSegmented(
                            options = listOf("Crop Penuh", "Utuh Semua"),
                            selectedIndex = cleanCfg.scaleMode.coerceIn(0, 1),
                            onSelected = { mode -> updateCleanPhotoItem(cleanCfg.copy(scaleMode = mode)) },
                            testTagPrefix = "widget_menu_clean_scale",
                        )
                        Text(
                            text = "Ukuran Petak Widget",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        WakanaSegmented(
                            options = CLEAN_PHOTO_ASPECT_LABELS,
                            selectedIndex = cleanCfg.aspect.coerceIn(0, CLEAN_PHOTO_ASPECT_LABELS.lastIndex),
                            onSelected = { idx -> updateCleanPhotoItem(cleanCfg.copy(aspect = idx)) },
                            testTagPrefix = "widget_menu_clean_aspect",
                        )
                        WakanaButton(
                            text = "+ Tambah Widget Foto Bersih Lain",
                            primary = false,
                            onClick = {
                                val created = addCleanPhotoWidget()
                                activeWidgetMenu = null
                                if (created != null) {
                                    launchCleanPhotoPickerFor(created.id)
                                }
                            },
                            modifier = Modifier.testTag("widget_menu_clean_add_more"),
                        )
                        WakanaHairline()
                    }
                    WakanaButton(
                        text = "Mode Pindah Bebas (Seret / Panah)",
                        primary = cleanCfg == null,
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
                        text = if (cleanCfg != null) "Hapus Widget Foto Ini" else "Sembunyikan Widget",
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
                            3 -> {
                                iconStyle = IosIconRenderer.STYLE_ORIGIN_OS
                                prefs.setLauncherIconStyle(IosIconRenderer.STYLE_ORIGIN_OS)
                                wOriginClock = true
                                prefs.setLauncherWidgetOriginClock(true)
                                if (wallpaperIdx != 6) {
                                    wallpaperIdx = 9
                                    prefs.setLauncherWallpaper(9)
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
                                        activeImageSourceTarget = ImagePickTarget.WALLPAPER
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
                    text = "Pilih Wallpaper (File / Galeri + Crop)",
                    primary = false,
                    onClick = {
                        activeImageSourceTarget = ImagePickTarget.WALLPAPER
                    },
                    modifier = Modifier.testTag("launcher_sheet_pick_wallpaper"),
                )
                if (CustomImageStore.hasCustomWallpaper(context)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaButton(
                        text = "Crop Ulang Wallpaper Saat Ini",
                        primary = false,
                        onClick = {
                            customizeOpen = false
                            recropWallpaper()
                        },
                        modifier = Modifier.testTag("launcher_sheet_recrop_wallpaper"),
                    )
                }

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
                    title = "Widget Istri AI Wakana Kinme (ON/OFF)",
                    subtitle = "Saklar Mode Panggil Istri Tercinta (hemat daya penuh saat OFF) + panggil suara atau ketik perintah.",
                    checked = wAssistant,
                    onCheckedChange = { wAssistant = it; prefs.setLauncherWidgetAssistant(it) },
                    switchTestTag = "launcher_sheet_w_assistant",
                )
                WakanaSwitchRow(
                    title = "Widget Jam Transparan OriginOS 7",
                    subtitle = "Jam besar bercahaya Dynamic Glow dengan pil tanggal & cuaca live. Ketuk untuk Layar Kunci OriginOS 7.",
                    checked = wOriginClock,
                    onCheckedChange = { wOriginClock = it; prefs.setLauncherWidgetOriginClock(it) },
                    switchTestTag = "launcher_sheet_w_origin_clock",
                )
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
                        text = "Ganti Foto Widget (File / Galeri)",
                        primary = false,
                        onClick = {
                            activeImageSourceTarget = ImagePickTarget.WIDGET_PHOTO
                        },
                        modifier = Modifier.testTag("launcher_sheet_pick_widget_photo"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                WakanaHairline()
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Widget Foto Bersih (Bisa Lebih Dari Satu)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = WakanaPalette.White,
                )
                Text(
                    text = "Tanpa teks atau tombol Ganti. Ketuk sekali untuk lihat penuh (ketuk bebas untuk kembali), tahan lama untuk atur ukuran 4×4, 4×6, 6×4, 2×2, atau Penuh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(8.dp))
                cleanPhotoItems.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x1EFFFFFF),
                        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${item.label} · ${CLEAN_PHOTO_ASPECT_LABELS.getOrElse(item.aspect) { "4×4" }}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WakanaPalette.White,
                                )
                                TextButton(onClick = { deleteCleanPhotoWidget(item.id) }) {
                                    Text("Hapus", fontSize = 11.sp, color = Color(0xFFFF8F8F))
                                }
                            }
                            WakanaSegmented(
                                options = CLEAN_PHOTO_ASPECT_LABELS,
                                selectedIndex = item.aspect.coerceIn(0, CLEAN_PHOTO_ASPECT_LABELS.lastIndex),
                                onSelected = { idx -> updateCleanPhotoItem(item.copy(aspect = idx)) },
                                testTagPrefix = "launcher_sheet_clean_aspect_${item.slotKey}",
                            )
                            WakanaSegmented(
                                options = listOf("Crop Penuh", "Utuh Semua"),
                                selectedIndex = item.scaleMode.coerceIn(0, 1),
                                onSelected = { mode -> updateCleanPhotoItem(item.copy(scaleMode = mode)) },
                                testTagPrefix = "launcher_sheet_clean_mode_${item.slotKey}",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WakanaButton(
                                    text = "Pilih Foto (+ Crop)",
                                    primary = false,
                                    onClick = {
                                        customizeOpen = false
                                        launchCleanPhotoPickerFor(item.id)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (CustomImageStore.hasCustomCleanPhoto(context, key = item.slotKey)) {
                                    WakanaButton(
                                        text = "Crop Ulang",
                                        primary = false,
                                        onClick = {
                                            customizeOpen = false
                                            recropCleanPhotoFor(item.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                WakanaButton(
                    text = "+ Tambah Widget Foto Bersih (${cleanPhotoItems.size}/$CLEAN_PHOTO_MAX_INSTANCES)",
                    primary = true,
                    onClick = {
                        val created = addCleanPhotoWidget()
                        if (created != null) {
                            customizeOpen = false
                            launchCleanPhotoPickerFor(created.id)
                        }
                    },
                    modifier = Modifier.testTag("launcher_sheet_add_clean_photo"),
                )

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

    // Root-level manual wallpaper crop dialog (works in both Mode HP and Mode DeX)
    pendingWallpaperCropBmp?.let { srcBmp ->
        ImageCropDialog(
            sourceBitmap = srcBmp,
            title = "Crop Manual Wallpaper",
            aspectOptions = WALLPAPER_CROP_OPTIONS,
            initialAspectIndex = if (dexModeEnabled) 1 else 0,
            allowKeepFull = false,
            onConfirmCrop = { cropped ->
                pendingWallpaperCropBmp = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val savedOrig = CustomImageStore.saveWallpaperOrigBitmap(context, srcBmp)
                        val savedCrop = CustomImageStore.saveWallpaperBitmap(context, cropped)
                        savedOrig && savedCrop
                    }
                    if (ok) {
                        wallpaperIdx = 6
                        prefs.setLauncherWallpaper(6)
                        wallpaperVersion++
                        Toast.makeText(context, "Wallpaper kustom diterapkan", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Gagal menyimpan wallpaper", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { pendingWallpaperCropBmp = null },
        )
    }

    // Root-level manual crop dialog for any Clean Photo Widget instance
    pendingCleanPhotoCropBmp?.let { srcBmp ->
        val targetId = pendingCleanPhotoWidgetId ?: cleanPhotoItems.firstOrNull()?.id ?: "photo_clean"
        val targetItem = cleanPhotoItemById[targetId] ?: CleanPhotoWidgetItem(id = targetId)
        val initialAspectOpt = when (targetItem.aspect) {
            1 -> 1 // 4x6
            2 -> 2 // 6x4
            else -> 0 // 4x4
        }
        ImageCropDialog(
            sourceBitmap = srcBmp,
            title = "Crop ${targetItem.label}",
            aspectOptions = CLEAN_PHOTO_CROP_OPTIONS,
            initialAspectIndex = initialAspectOpt,
            allowKeepFull = true,
            onConfirmCrop = { cropped ->
                pendingCleanPhotoCropBmp = null
                pendingCleanPhotoWidgetId = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val savedOrig = CustomImageStore.saveCleanPhotoOrigBitmap(context, srcBmp, key = targetItem.slotKey)
                        val savedCrop = CustomImageStore.saveCleanPhotoBitmap(context, cropped, key = targetItem.slotKey)
                        savedOrig && savedCrop
                    }
                    if (ok) {
                        updateCleanPhotoItem(targetItem.copy(scaleMode = 0))
                        photoVersion++
                        Toast.makeText(context, "${targetItem.label} diperbarui", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Gagal menyimpan foto widget", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onKeepFull = {
                pendingCleanPhotoCropBmp = null
                pendingCleanPhotoWidgetId = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val savedOrig = CustomImageStore.saveCleanPhotoOrigBitmap(context, srcBmp, key = targetItem.slotKey)
                        val savedCrop = CustomImageStore.saveCleanPhotoBitmap(context, srcBmp, key = targetItem.slotKey)
                        savedOrig && savedCrop
                    }
                    if (ok) {
                        updateCleanPhotoItem(targetItem.copy(scaleMode = 1))
                        photoVersion++
                        Toast.makeText(context, "${targetItem.label}: tampil utuh", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Gagal menyimpan foto widget", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = {
                pendingCleanPhotoCropBmp = null
                pendingCleanPhotoWidgetId = null
            },
        )
    }

    // Root-level clean full-screen photo viewer (tap anywhere to close)
    viewingCleanPhotoBmp?.let { fullBmp ->
        CleanPhotoFullViewerDialog(
            bitmap = fullBmp,
            onDismiss = { viewingCleanPhotoBmp = null },
        )
    }

    // Root-level image source chooser: ALL device folders (OpenDocument) or Gallery (Photo Picker)
    activeImageSourceTarget?.let { target ->
        ImageSourcePickerDialog(
            target = target,
            onPickFromFiles = {
                when (target) {
                    ImagePickTarget.WALLPAPER -> wallpaperFileLauncher.launch(arrayOf("image/*"))
                    ImagePickTarget.WIDGET_PHOTO -> widgetPhotoFileLauncher.launch(arrayOf("image/*"))
                    ImagePickTarget.CLEAN_PHOTO -> cleanPhotoFileLauncher.launch(arrayOf("image/*"))
                }
            },
            onPickFromGallery = {
                val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                when (target) {
                    ImagePickTarget.WALLPAPER -> wallpaperPickerLauncher.launch(req)
                    ImagePickTarget.WIDGET_PHOTO -> widgetPhotoPickerLauncher.launch(req)
                    ImagePickTarget.CLEAN_PHOTO -> cleanPhotoPickerLauncher.launch(req)
                }
            },
            onDismiss = { activeImageSourceTarget = null },
        )
    }

    // Root-level OriginOS 7 Control Center & Notification Panel
    OriginControlCenterOverlay(
        visible = controlCenterOpen,
        initialTab = controlCenterTab,
        adaptive = originAdaptive,
        runtime = widgetRuntime,
        allApps = allApps,
        backdropBlurred = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        onOpenLockScreen = { lockScreenOpen = true },
        onOpenCustomize = { customizeOpen = true },
        onDismiss = { controlCenterOpen = false },
    )

    // Root-level OriginOS 7 Lock Screen mode (depth effect + giant glowing clock)
    OriginLockScreenDialog(
        visible = lockScreenOpen,
        nowMs = widgetRuntime.nowMs,
        adaptive = originAdaptive,
        weatherSnap = widgetRuntime.weatherSnap,
        torchOn = widgetRuntime.torchOn,
        onToggleTorch = widgetRuntime.onToggleTorch,
        onUnlock = { lockScreenOpen = false },
    )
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
    disableLongClick: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.89f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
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
            .then(
                if (disableLongClick) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = onClick,
                    )
                } else {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                },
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
    favoritePkgs: Set<String>,
    toolPkgs: Set<String>,
    healingPkgs: Set<String>,
    selectedCategory: Int,
    onSelectCategory: (Int) -> Unit,
    onManageCategory: (Int) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunch: (LauncherAppEntry) -> Unit,
    onLongPress: (LauncherAppEntry) -> Unit,
) {
    val filtered = remember(allApps, query, selectedCategory, favoritePkgs, toolPkgs, healingPkgs) {
        val q = query.trim()
        allApps.filter { app ->
            val catOk = when (selectedCategory) {
                1 -> app.packageName in favoritePkgs
                2 -> app.packageName in toolPkgs
                3 -> app.packageName in healingPkgs
                else -> true
            }
            catOk && (q.isEmpty() || app.label.contains(q, ignoreCase = true))
        }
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
                text = "Semua Apk (${filtered.size})",
                style = MaterialTheme.typography.titleMedium,
                color = WakanaPalette.White,
            )
            Text(
                text = "Aktif saja · Tahan untuk atur dok",
                fontSize = 10.sp,
                color = WakanaPalette.Silver,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Cari di semua aplikasi aktif…") },
            colors = wakanaFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("launcher_all_apps_search"),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cats = listOf(
                Triple(0, "Semua", WakanaPalette.White),
                Triple(1, "Favorit (${favoritePkgs.size})", Color(0xFFFF7DB8)),
                Triple(2, "Apk Tool (${toolPkgs.size})", Color(0xFF7FD0FF)),
                Triple(3, "Apk Healing (${healingPkgs.size})", Color(0xFF5CE09A)),
            )
            cats.forEach { (idx, label, accent) ->
                val sel = selectedCategory == idx
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .background(if (sel) accent.copy(alpha = 0.24f) else Color(0x1CFFFFFF))
                        .border(
                            1.dp,
                            if (sel) accent.copy(alpha = 0.85f) else Color(0x30FFFFFF),
                            CircleShape,
                        )
                        .clickable { onSelectCategory(idx) }
                        .testTag("launcher_drawer_cat_$idx")
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) WakanaPalette.White else WakanaPalette.Silver,
                    )
                }
            }
            if (selectedCategory in 1..3) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .background(Color(0x287FD0FF))
                        .border(1.dp, Color(0x887FD0FF), CircleShape)
                        .clickable { onManageCategory(selectedCategory) }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Atur",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF7FD0FF),
                    )
                }
            }
        }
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
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(180),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = tween(140),
                    ),
                )
            }
        }
    }
}

@Composable
private fun DockCollectionPickerDialog(
    group: Int,
    allApps: List<LauncherAppEntry>,
    initialSelected: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val title = when (group) {
        1 -> "Atur Dok Apk Favorit"
        2 -> "Atur Dok Apk Tool"
        else -> "Atur Dok Apk Healing"
    }
    val accent = when (group) {
        1 -> Color(0xFFFF7DB8)
        2 -> Color(0xFF7FD0FF)
        else -> Color(0xFF5CE09A)
    }
    var search by remember { mutableStateOf("") }
    var selectedOrder by remember(group, initialSelected) { mutableStateOf(initialSelected) }
    val filtered = remember(allApps, search) {
        val q = search.trim()
        if (q.isEmpty()) allApps else allApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF210141C),
        title = {
            Column {
                Text(text = title, color = WakanaPalette.White)
                Text(
                    text = "${selectedOrder.size} aplikasi dipilih (aktif saja)",
                    fontSize = 11.sp,
                    color = accent,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    placeholder = { Text("Cari aplikasi…") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filtered, key = { "pick_${group}_${it.packageName}" }) { app ->
                        val checked = app.packageName in selectedOrder
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) accent.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                                .clickable {
                                    selectedOrder = if (checked) {
                                        selectedOrder.filterNot { it == app.packageName }
                                    } else {
                                        selectedOrder + app.packageName
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WakanaPalette.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.categoryGroup,
                                    fontSize = 10.sp,
                                    color = WakanaPalette.Silver,
                                    maxLines = 1,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accent,
                                    uncheckedColor = WakanaPalette.Silver,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedOrder) }) {
                Text("Simpan", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = WakanaPalette.Mist)
            }
        },
    )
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xE0070A12))
            .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(24.dp))
            .padding(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Cari aplikasi aktif…") },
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
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(180),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = tween(140),
                    ),
                )
            }
        }
    }
}

private fun rangesOverlap(aStart: Int, aSpan: Int, bStart: Int, bSpan: Int): Boolean {
    val aEnd = aStart + aSpan
    val bEnd = bStart + bSpan
    return aStart < bEnd && bStart < aEnd
}

private fun findFreeWidgetSlot(
    occupied: Array<BooleanArray>,
    rowSpan: Int,
    colSpan: Int,
    desiredRow: Int?,
    desiredCol: Int?,
): Pair<Int, Int>? {
    val maxStartRow = (HOME_GRID_ROWS - rowSpan).coerceAtLeast(0)
    val maxStartCol = (HOME_GRID_COLS - colSpan).coerceAtLeast(0)
    fun areaFree(startRow: Int, startCol: Int): Boolean {
        if (startRow < 0 || startRow + rowSpan > HOME_GRID_ROWS) return false
        if (startCol < 0 || startCol + colSpan > HOME_GRID_COLS) return false
        for (r in startRow until startRow + rowSpan) {
            for (c in startCol until startCol + colSpan) {
                if (occupied[r][c]) return false
            }
        }
        return true
    }

    if (desiredRow != null) {
        val dr = desiredRow.coerceIn(0, maxStartRow)
        val dc = (desiredCol ?: 0).coerceIn(0, maxStartCol)
        if (areaFree(dr, dc)) return dr to dc
        for (c in 0..maxStartCol) {
            if (areaFree(dr, c)) return dr to c
        }
        for (offset in 1..maxStartRow) {
            if (dr + offset <= maxStartRow) {
                for (c in 0..maxStartCol) {
                    if (areaFree(dr + offset, c)) return (dr + offset) to c
                }
            }
            if (dr - offset >= 0) {
                for (c in 0..maxStartCol) {
                    if (areaFree(dr - offset, c)) return (dr - offset) to c
                }
            }
        }
    } else {
        for (r in 0..maxStartRow) {
            for (c in 0..maxStartCol) {
                if (areaFree(r, c)) return r to c
            }
        }
    }
    return null
}

private fun findFreeAppCell(
    occupied: Array<BooleanArray>,
    desiredRow: Int?,
    desiredCol: Int?,
): Pair<Int, Int>? {
    val maxStartRow = (HOME_GRID_ROWS - APP_ROW_SPAN).coerceAtLeast(0)
    fun cellFree(r: Int, c: Int): Boolean {
        if (r < 0 || r + APP_ROW_SPAN > HOME_GRID_ROWS || c !in 0 until HOME_GRID_COLS) return false
        for (dr in 0 until APP_ROW_SPAN) {
            if (occupied[r + dr][c]) return false
        }
        return true
    }

    if (desiredRow != null && desiredCol != null) {
        val rr = desiredRow.coerceIn(0, maxStartRow)
        val cc = desiredCol.coerceIn(0, HOME_GRID_COLS - 1)
        if (cellFree(rr, cc)) return rr to cc
        val rowSpanCount = maxStartRow + 1
        val startIdx = rr * HOME_GRID_COLS + cc
        val total = rowSpanCount * HOME_GRID_COLS
        for (step in 1 until total) {
            val idx = (startIdx + step) % total
            val r = idx / HOME_GRID_COLS
            val c = idx % HOME_GRID_COLS
            if (cellFree(r, c)) return r to c
        }
        return null
    }
    for (r in 0..maxStartRow) {
        for (c in 0 until HOME_GRID_COLS) {
            if (cellFree(r, c)) return r to c
        }
    }
    return null
}

