package com.wakanakinme.aiservise.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.pro.FreeformWindowLauncher
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DESKTOP_ALL_WIDGET_IDS = listOf(
    "clock_row",
    "weather",
    "specs44",
    "rings",
    "waifu",
    "glance",
    "assistant",
    "network",
    "cores",
    "controls",
    "photo",
)

/**
 * Horizontal Samsung DeX / Windows 11-inspired Desktop Mode for Wakana Launcher.
 *
 * All app shortcuts, icon coordinates, taskbar pinned apps, widget list/order, and
 * folder-based eco Live Wallpaper settings are completely independent from the
 * portrait (vertical) Home layout.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopModeScreen(
    allApps: List<LauncherAppEntry>,
    themeMode: Int,
    specLayout: Int,
    photoAspect: Int,
    photoVersion: Int,
    wallpaperIdx: Int,
    wallpaperVersion: Int,
    iconStyle: Int,
    tintIdx: Int,
    widgetRuntime: LauncherWidgetRuntimeState,
    isHomeMode: Boolean,
    onSwitchToVertical: () -> Unit,
    onOpenWakana: () -> Unit,
    onPickGalleryWallpaper: () -> Unit,
    onExitPreview: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }

    var taskbarAlign by remember { mutableIntStateOf(prefs.launcherDesktopTaskbarAlign()) }
    var openAsFreeform by remember { mutableStateOf(prefs.launcherDesktopOpenAsFreeform()) }
    var showWidgetPane by remember { mutableStateOf(prefs.launcherDesktopShowWidgetPane()) }
    var pinnedCustomized by remember { mutableStateOf(prefs.launcherDesktopPinnedCustomized()) }
    var pinnedPkgs by remember { mutableStateOf(prefs.launcherDesktopPinnedApps()) }
    var taskbarCustomized by remember { mutableStateOf(prefs.launcherDesktopTaskbarCustomized()) }
    var taskbarPkgs by remember { mutableStateOf(prefs.launcherDesktopTaskbarApps()) }
    var appPosMap by remember { mutableStateOf(prefs.launcherDesktopAppPosMap()) }
    var desktopWidgets by remember { mutableStateOf(prefs.launcherDesktopWidgets()) }

    var liveWpState by remember { mutableStateOf(DesktopWallpaperState.fromPrefs(prefs)) }
    var liveWpMediaCount by remember { mutableStateOf<Int?>(null) }
    var liveWpPauseReason by remember { mutableStateOf<String?>(null) }
    var liveWpRefreshNonce by remember { mutableIntStateOf(0) }

    var startMenuOpen by remember { mutableStateOf(false) }
    var startSearchQuery by remember { mutableStateOf("") }
    var desktopMenuOpen by remember { mutableStateOf(false) }
    var addShortcutDialogOpen by remember { mutableStateOf(false) }
    var widgetPickerOpen by remember { mutableStateOf(false) }
    var liveWpDialogOpen by remember { mutableStateOf(false) }
    var workspaceDialogOpen by remember { mutableStateOf(false) }
    var workspacePresets by remember { mutableStateOf(DesktopWorkspaceStore.load(context)) }
    var activeAppMenu by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var activeCleanPhotoMenuId by remember { mutableStateOf<String?>(null) }
    var moveAppTarget by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var editingWidgets by remember { mutableStateOf(false) }

    var recentPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(-1) }
    var batteryCharging by remember { mutableStateOf(false) }

    // Sync desktop preferences on resume (in case modified in Wakana Settings)
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                taskbarAlign = prefs.launcherDesktopTaskbarAlign()
                openAsFreeform = prefs.launcherDesktopOpenAsFreeform()
                showWidgetPane = prefs.launcherDesktopShowWidgetPane()
                pinnedCustomized = prefs.launcherDesktopPinnedCustomized()
                pinnedPkgs = prefs.launcherDesktopPinnedApps()
                taskbarCustomized = prefs.launcherDesktopTaskbarCustomized()
                taskbarPkgs = prefs.launcherDesktopTaskbarApps()
                appPosMap = prefs.launcherDesktopAppPosMap()
                desktopWidgets = prefs.launcherDesktopWidgets()
                liveWpState = DesktopWallpaperState.fromPrefs(prefs)
                workspacePresets = DesktopWorkspaceStore.load(context)
                liveWpRefreshNonce++
                recentPkgs = RecentAppsTracker.listRecent(context, iconStyle, tintIdx)
                    .map { it.first.packageName }
                    .toSet()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Low-power clock & date tick (every 20s only while composed)
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
        while (true) {
            val now = Date()
            clockText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(20_000L)
        }
    }

    // Event-driven battery monitor (zero polling)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (sticky != null) receiver.onReceive(context, sticky)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }

    // Build app lookup & independent default lists (first launch only)
    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }
    val ownPkg = context.packageName

    val effectivePinnedApps = remember(allApps, appByPkg, pinnedCustomized, pinnedPkgs) {
        if (pinnedCustomized) {
            pinnedPkgs.mapNotNull { appByPkg[it] }
        } else {
            allApps.filter { it.packageName != ownPkg }.take(10)
        }
    }
    val effectiveTaskbarApps = remember(allApps, appByPkg, taskbarCustomized, taskbarPkgs) {
        if (taskbarCustomized) {
            taskbarPkgs.mapNotNull { appByPkg[it] }
        } else {
            allApps.filter { it.packageName != ownPkg }.take(5)
        }
    }

    fun launchDesktopApp(app: LauncherAppEntry, forceFreeform: Boolean? = null) {
        val useFreeform = forceFreeform ?: openAsFreeform
        startMenuOpen = false
        RecentAppsTracker.record(context, app.packageName)
        recentPkgs = recentPkgs + app.packageName
        if (useFreeform) {
            val outcome = FreeformWindowLauncher.launchInFreeform(context, app)
            if (!outcome.success) {
                Toast.makeText(context, outcome.message, Toast.LENGTH_SHORT).show()
                IosLauncherManager.launchApp(context, app)
            }
        } else {
            IosLauncherManager.launchApp(context, app)
        }
    }

    fun persistPinned(next: List<String>) {
        pinnedCustomized = true
        pinnedPkgs = next.distinct().take(30)
        prefs.setLauncherDesktopPinnedApps(pinnedPkgs)
    }

    fun persistTaskbar(next: List<String>) {
        taskbarCustomized = true
        taskbarPkgs = next.distinct().take(8)
        prefs.setLauncherDesktopTaskbarApps(taskbarPkgs)
    }

    fun persistWidgets(next: List<String>) {
        desktopWidgets = next.distinct()
        prefs.setLauncherDesktopWidgets(desktopWidgets)
    }

    fun setAppCell(pkg: String, col: Int, row: Int) {
        val next = LinkedHashMap(appPosMap)
        val occupiedBy = next.entries.firstOrNull { it.value == (col to row) && it.key != pkg }?.key
        val oldPos = next[pkg]
        next[pkg] = col to row
        if (occupiedBy != null && oldPos != null) {
            next[occupiedBy] = oldPos
        } else if (occupiedBy != null) {
            next.remove(occupiedBy)
        }
        appPosMap = next
        prefs.saveLauncherDesktopAppPosMap(next)
    }

    val anyOverlayOpen = startMenuOpen || desktopMenuOpen || addShortcutDialogOpen ||
        widgetPickerOpen || liveWpDialogOpen || workspaceDialogOpen || activeAppMenu != null ||
        activeCleanPhotoMenuId != null || moveAppTarget != null

    // Handle Android Back button cleanly inside Desktop Mode
    BackHandler(enabled = anyOverlayOpen || !isHomeMode) {
        when {
            moveAppTarget != null -> moveAppTarget = null
            activeCleanPhotoMenuId != null -> activeCleanPhotoMenuId = null
            activeAppMenu != null -> activeAppMenu = null
            workspaceDialogOpen -> workspaceDialogOpen = false
            liveWpDialogOpen -> liveWpDialogOpen = false
            widgetPickerOpen -> widgetPickerOpen = false
            addShortcutDialogOpen -> addShortcutDialogOpen = false
            desktopMenuOpen -> desktopMenuOpen = false
            startMenuOpen -> startMenuOpen = false
            !isHomeMode -> onExitPreview()
        }
    }

    val launchWorkspacePresetNow: (DesktopWorkspaceStore.WorkspacePreset) -> Unit = { preset ->
        Toast.makeText(
            context,
            "Membuka Workspace \"${preset.name}\" (${preset.slots.size} jendela)…",
            Toast.LENGTH_SHORT,
        ).show()
        DesktopWorkspaceStore.launchPreset(
            ctx = context,
            preset = preset,
            appLookup = appByPkg,
            onComplete = { launched, total ->
                if (launched < total) {
                    Toast.makeText(
                        context,
                        "Workspace \"${preset.name}\": $launched/$total jendela terbuka",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }

    val pinnedDesktopWorkspaces = remember(workspacePresets) { workspacePresets.filter { it.pinnedDesktop } }
    val pinnedTaskbarWorkspaces = remember(workspacePresets) { workspacePresets.filter { it.pinnedTaskbar } }

    val glassSurface = when (themeMode) {
        1 -> Color(0xCC111926)
        2 -> Color(0xCC1F1324)
        else -> Color(0xC80D1118)
    }
    val glassBorder = when (themeMode) {
        1 -> Color(0x457FD0FF)
        2 -> Color(0x4DFF9CE3)
        else -> Color(0x3DFFFFFF)
    }
    val accentColor = when (themeMode) {
        1 -> Color(0xFF7FD0FF)
        2 -> Color(0xFFFF9CE3)
        else -> Color(0xFF7CC4FF)
    }

    DesktopLiveWallpaperHost(
        fallbackPresetIndex = wallpaperIdx,
        fallbackWallpaperVersion = wallpaperVersion,
        config = liveWpState,
        pausedByOverlay = anyOverlayOpen,
        refreshNonce = liveWpRefreshNonce,
        onMediaCountChanged = { liveWpMediaCount = it },
        onEcoPauseReasonChanged = { liveWpPauseReason = it },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Main Desktop Workspace (Left/Center shortcut grid + Right collapsible widget pane)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Desktop Icon Canvas (long-press empty area for Desktop menu)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (startMenuOpen) startMenuOpen = false
                                    if (editingWidgets) editingWidgets = false
                                },
                                onLongClick = { desktopMenuOpen = true },
                            ),
                    ) {
                        val cols = remember(maxWidth) { (maxWidth / 88.dp).toInt().coerceIn(4, 7) }
                        val rows = remember(maxHeight) { (maxHeight / 86.dp).toInt().coerceIn(3, 5) }

                        // Place pinned apps into independent desktop coordinates (auto-fill free slots)
                        val placedMap = remember(effectivePinnedApps, appPosMap, cols, rows) {
                            val used = HashSet<Pair<Int, Int>>()
                            val out = HashMap<Pair<Int, Int>, LauncherAppEntry>()
                            val unplaced = ArrayList<LauncherAppEntry>()
                            for (app in effectivePinnedApps) {
                                val pref = appPosMap[app.packageName]
                                if (pref != null && pref.first in 0 until cols && pref.second in 0 until rows && pref !in used) {
                                    used.add(pref)
                                    out[pref] = app
                                } else {
                                    unplaced.add(app)
                                }
                            }
                            // Classic desktop auto-fill: column-major (top-to-bottom on the left)
                            var fillIdx = 0
                            for (app in unplaced) {
                                while (fillIdx < cols * rows) {
                                    val c = fillIdx / rows
                                    val r = fillIdx % rows
                                    fillIdx++
                                    if ((c to r) !in used) {
                                        used.add(c to r)
                                        out[c to r] = app
                                        break
                                    }
                                }
                            }
                            out
                        }

                        val hasPinnedDeskBar = pinnedDesktopWorkspaces.isNotEmpty()
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (hasPinnedDeskBar) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    pinnedDesktopWorkspaces.forEach { preset ->
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = glassSurface.copy(alpha = 0.85f),
                                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 38.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .combinedClickable(
                                                    onClick = { launchWorkspacePresetNow(preset) },
                                                    onLongClick = { workspaceDialogOpen = true },
                                                )
                                                .testTag("desktop_pinned_ws_${preset.id}"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ViewQuilt,
                                                    contentDescription = "Buka Workspace ${preset.name}",
                                                    tint = accentColor,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = preset.name,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WakanaPalette.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${preset.slots.size}",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentColor,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    for (c in 0 until cols) {
                                        val entry = placedMap[c to r]
                                        val targetMove = moveAppTarget
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    if (targetMove != null) {
                                                        Modifier
                                                            .border(
                                                                width = 1.dp,
                                                                color = accentColor.copy(alpha = 0.55f),
                                                                shape = RoundedCornerShape(12.dp),
                                                            )
                                                            .background(accentColor.copy(alpha = 0.08f))
                                                            .clickable {
                                                                setAppCell(targetMove.packageName, c, r)
                                                                moveAppTarget = null
                                                                Toast.makeText(
                                                                    context,
                                                                    "Dipindahkan ke (${c + 1}, ${r + 1})",
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                            }
                                                    } else {
                                                        Modifier
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (entry != null) {
                                                DesktopShortcutTile(
                                                    app = entry,
                                                    isMoving = targetMove?.packageName == entry.packageName,
                                                    onClick = {
                                                        if (targetMove != null) {
                                                            setAppCell(targetMove.packageName, c, r)
                                                            moveAppTarget = null
                                                        } else {
                                                            launchDesktopApp(entry)
                                                        }
                                                    },
                                                    onLongClick = { activeAppMenu = entry },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Subtle move-mode hint chip at top of desktop canvas
                        if (moveAppTarget != null) {
                            Surface(
                                color = Color(0xE6101520),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                ) {
                                    Text(
                                        text = "Ketuk kotak tujuan untuk ${moveAppTarget?.label}",
                                        fontSize = 11.sp,
                                        color = WakanaPalette.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 220.dp),
                                    )
                                    IconButton(
                                        onClick = { moveAppTarget = null },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Batal pindah",
                                            tint = WakanaPalette.Mist,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right Collapsible Live Widget Pane (independent from vertical launcher)
                    AnimatedVisibility(
                        visible = showWidgetPane,
                        enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it / 2 }) + fadeOut(),
                    ) {
                        Surface(
                            color = glassSurface.copy(alpha = 0.66f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, glassBorder),
                            modifier = Modifier
                                .width(248.dp)
                                .fillMaxHeight(),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Widget Desktop",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WakanaPalette.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { editingWidgets = !editingWidgets },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("desktop_widget_edit_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GridView,
                                            contentDescription = "Atur urutan widget",
                                            tint = if (editingWidgets) accentColor else WakanaPalette.Mist,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { widgetPickerOpen = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("desktop_widget_add_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Pilih widget desktop",
                                            tint = WakanaPalette.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            showWidgetPane = false
                                            prefs.setLauncherDesktopShowWidgetPane(false)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("desktop_widget_collapse_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Sembunyikan panel widget",
                                            tint = WakanaPalette.Mist,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (desktopWidgets.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Belum ada widget desktop",
                                                fontSize = 12.sp,
                                                color = WakanaPalette.Mist,
                                                textAlign = TextAlign.Center,
                                            )
                                            WakanaButton(
                                                text = "+ Tambah Widget",
                                                primary = true,
                                                onClick = { widgetPickerOpen = true },
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        itemsIndexed(desktopWidgets, key = { _, id -> id }) { idx, widgetId ->
                                            val cleanItem = widgetRuntime.cleanPhotoItems[widgetId]
                                            val cleanAspect = cleanItem?.aspect ?: widgetRuntime.cleanPhotoAspect
                                            val rowSpan = widgetRowSpan(
                                                widgetId = widgetId,
                                                photoAspect = photoAspect,
                                                coresCompact = true,
                                                cleanPhotoAspect = cleanAspect,
                                            )
                                            val cardHeight = when {
                                                isCleanPhotoWidgetId(widgetId) -> when (cleanAspect) {
                                                    1 -> 252.dp // 4x6 tall
                                                    2 -> 168.dp // 6x4 wide
                                                    3 -> 118.dp // 2x2 mini
                                                    4 -> 260.dp // Penuh
                                                    else -> 212.dp // 4x4
                                                }
                                                widgetId == "clock_row" -> 112.dp
                                                rowSpan >= 4 -> 182.dp
                                                rowSpan == 3 -> 158.dp
                                                else -> 118.dp
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(cardHeight),
                                                ) {
                                                    SingleLauncherWidgetItem(
                                                        widgetId = widgetId,
                                                        themeMode = themeMode,
                                                        showClockInRow = true,
                                                        showTelemetryInRow = true,
                                                        specLayout = specLayout,
                                                        photoAspect = photoAspect,
                                                        photoVersion = photoVersion,
                                                        runtime = widgetRuntime,
                                                        editingWidgets = editingWidgets,
                                                        canMoveUp = idx > 0,
                                                        canMoveDown = idx < desktopWidgets.lastIndex,
                                                        currentPage = 0,
                                                        onMoveUp = {
                                                            if (idx > 0) {
                                                                val m = desktopWidgets.toMutableList()
                                                                val tmp = m[idx - 1]
                                                                m[idx - 1] = m[idx]
                                                                m[idx] = tmp
                                                                persistWidgets(m)
                                                            }
                                                        },
                                                        onMoveDown = {
                                                            if (idx < desktopWidgets.lastIndex) {
                                                                val m = desktopWidgets.toMutableList()
                                                                val tmp = m[idx + 1]
                                                                m[idx + 1] = m[idx]
                                                                m[idx] = tmp
                                                                persistWidgets(m)
                                                            }
                                                        },
                                                        onMoveLeftPage = {},
                                                        onMoveRightPage = {},
                                                        onHideWidget = {
                                                            persistWidgets(desktopWidgets.filterNot { it == widgetId })
                                                        },
                                                        onLongPressWidget = { id ->
                                                            if (isCleanPhotoWidgetId(id)) {
                                                                activeCleanPhotoMenuId = id
                                                            } else {
                                                                editingWidgets = true
                                                            }
                                                        },
                                                        externalDragHandled = true,
                                                    )
                                                }
                                                if (editingWidgets) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = widgetDisplayTitle(widgetId),
                                                            fontSize = 10.sp,
                                                            color = WakanaPalette.Mist,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(start = 4.dp),
                                                        )
                                                        Row {
                                                            IconButton(
                                                                onClick = {
                                                                    if (idx > 0) {
                                                                        val m = desktopWidgets.toMutableList()
                                                                        val tmp = m[idx - 1]
                                                                        m[idx - 1] = m[idx]
                                                                        m[idx] = tmp
                                                                        persistWidgets(m)
                                                                    }
                                                                },
                                                                enabled = idx > 0,
                                                                modifier = Modifier.size(48.dp),
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.ArrowUpward,
                                                                    contentDescription = "Geser naik",
                                                                    tint = if (idx > 0) WakanaPalette.White else Color(0x44FFFFFF),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    if (idx < desktopWidgets.lastIndex) {
                                                                        val m = desktopWidgets.toMutableList()
                                                                        val tmp = m[idx + 1]
                                                                        m[idx + 1] = m[idx]
                                                                        m[idx] = tmp
                                                                        persistWidgets(m)
                                                                    }
                                                                },
                                                                enabled = idx < desktopWidgets.lastIndex,
                                                                modifier = Modifier.size(48.dp),
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.ArrowDownward,
                                                                    contentDescription = "Geser turun",
                                                                    tint = if (idx < desktopWidgets.lastIndex) WakanaPalette.White else Color(0x44FFFFFF),
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    persistWidgets(desktopWidgets.filterNot { it == widgetId })
                                                                },
                                                                modifier = Modifier.size(48.dp),
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.Close,
                                                                    contentDescription = "Hapus widget desktop",
                                                                    tint = Color(0xFFFF8F8F),
                                                                    modifier = Modifier.size(16.dp),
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
                    }
                }

                // Bottom Floating Liquid Glass Taskbar (Windows 11 centered / Samsung DeX left-aligned)
                Surface(
                    color = glassSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 6.dp)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(56.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left / Center App Strip
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (taskbarAlign == 0) {
                                Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
                            } else {
                                Arrangement.spacedBy(2.dp, Alignment.Start)
                            },
                        ) {
                            // Start button
                            IconButton(
                                onClick = { startMenuOpen = !startMenuOpen },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (startMenuOpen) accentColor.copy(alpha = 0.24f) else Color.Transparent)
                                    .testTag("desktop_taskbar_start_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = "Menu Mulai",
                                    tint = if (startMenuOpen) accentColor else WakanaPalette.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            // Quick search button
                            IconButton(
                                onClick = { startMenuOpen = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("desktop_taskbar_search_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Cari aplikasi",
                                    tint = WakanaPalette.Mist,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            // Pinned Workspace 1-tap shortcuts on Taskbar
                            pinnedTaskbarWorkspaces.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accentColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(38.dp)
                                        .padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = { launchWorkspacePresetNow(preset) },
                                            onLongClick = { workspaceDialogOpen = true },
                                        )
                                        .testTag("desktop_taskbar_ws_${preset.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ViewQuilt,
                                            contentDescription = "Workspace ${preset.name}",
                                            tint = accentColor,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = preset.name.take(10),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WakanaPalette.White,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            // Pinned taskbar apps
                            effectiveTaskbarApps.forEach { app ->
                                val isActive = app.packageName in recentPkgs
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = { launchDesktopApp(app) },
                                            onLongClick = { activeAppMenu = app },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(30.dp),
                                    )
                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 3.dp)
                                                .width(14.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(accentColor),
                                        )
                                    }
                                }
                            }
                        }

                        // Subtle separator
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(26.dp)
                                .background(Color(0x28FFFFFF)),
                        )

                        // System Tray (WIN/FULL, Live WP Eco, Widgets, Rotate Back, Clock & Battery)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            // Freeform window toggle chip
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        openAsFreeform = !openAsFreeform
                                        prefs.setLauncherDesktopOpenAsFreeform(openAsFreeform)
                                        Toast.makeText(
                                            context,
                                            if (openAsFreeform) "Buka apk: Jendela Freeform (WIN)" else "Buka apk: Layar Penuh (FULL)",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    .padding(horizontal = 6.dp)
                                    .testTag("desktop_tray_freeform_toggle"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (openAsFreeform) accentColor.copy(alpha = 0.22f) else Color(0x1FFFFFFF))
                                        .border(
                                            1.dp,
                                            if (openAsFreeform) accentColor.copy(alpha = 0.6f) else Color(0x28FFFFFF),
                                            RoundedCornerShape(8.dp),
                                        )
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = if (openAsFreeform) Icons.Rounded.Layers else Icons.Rounded.Fullscreen,
                                        contentDescription = if (openAsFreeform) "Mode Jendela" else "Mode Layar Penuh",
                                        tint = if (openAsFreeform) accentColor else WakanaPalette.White,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (openAsFreeform) "WIN" else "FULL",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (openAsFreeform) accentColor else WakanaPalette.White,
                                    )
                                }
                            }

                            // Multi-Window Workspace presets shortcut
                            IconButton(
                                onClick = { workspaceDialogOpen = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("desktop_tray_workspace_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewQuilt,
                                    contentDescription = "Workspace Multi-Jendela",
                                    tint = if (workspacePresets.isNotEmpty()) accentColor else WakanaPalette.Mist,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            // Live Wallpaper Eco shortcut
                            IconButton(
                                onClick = { liveWpDialogOpen = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("desktop_tray_live_wp_btn"),
                            ) {
                                Icon(
                                    imageVector = if (liveWpState.enabled) Icons.Rounded.Eco else Icons.Rounded.Wallpaper,
                                    contentDescription = "Live Wallpaper Folder Hemat Daya",
                                    tint = if (liveWpState.enabled) Color(0xFF5CE09A) else WakanaPalette.Mist,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            // Toggle Right Widget Pane
                            IconButton(
                                onClick = {
                                    showWidgetPane = !showWidgetPane
                                    prefs.setLauncherDesktopShowWidgetPane(showWidgetPane)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("desktop_tray_widgets_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = "Panel widget desktop",
                                    tint = if (showWidgetPane) accentColor else WakanaPalette.Mist,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            // Switch back to Phone Mode (Mode HP)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onSwitchToVertical)
                                    .padding(horizontal = 4.dp)
                                    .testTag("desktop_tray_phone_mode_btn"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x28FFFFFF))
                                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Smartphone,
                                        contentDescription = "Kembali ke Mode HP",
                                        tint = WakanaPalette.White,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Mode HP",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WakanaPalette.White,
                                    )
                                }
                            }

                            // Clock, Date & Battery indicator
                            Row(
                                modifier = Modifier
                                    .padding(start = 4.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (batteryPct >= 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (batteryCharging) {
                                                Icons.Rounded.BatteryChargingFull
                                            } else {
                                                Icons.Rounded.BatteryStd
                                            },
                                            contentDescription = "Baterai $batteryPct persen",
                                            tint = when {
                                                batteryCharging -> Color(0xFF5CE09A)
                                                batteryPct <= 15 -> Color(0xFFFF8F8F)
                                                else -> WakanaPalette.White
                                            },
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "$batteryPct%",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = WakanaPalette.White,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = clockText.ifBlank { "--:--" },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WakanaPalette.White,
                                        lineHeight = 13.sp,
                                    )
                                    Text(
                                        text = dateText,
                                        fontSize = 9.sp,
                                        color = WakanaPalette.Mist,
                                        lineHeight = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Start Menu Popup
            AnimatedVisibility(
                visible = startMenuOpen,
                enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                modifier = Modifier
                    .align(if (taskbarAlign == 0) Alignment.BottomCenter else Alignment.BottomStart)
                    .padding(start = 12.dp, end = 12.dp, bottom = 72.dp),
            ) {
                val filteredApps = remember(allApps, startSearchQuery) {
                    val q = startSearchQuery.trim()
                    if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
                }
                Surface(
                    color = Color(0xEB10141D),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, glassBorder),
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = startSearchQuery,
                            onValueChange = { startSearchQuery = it },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = WakanaPalette.Mist,
                                )
                            },
                            placeholder = { Text("Cari aplikasi…") },
                            colors = wakanaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("desktop_start_search_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 76.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(filteredApps, key = { it.packageName + "/" + it.activityName }) { app ->
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = { launchDesktopApp(app) },
                                            onLongClick = {
                                                startMenuOpen = false
                                                activeAppMenu = app
                                            },
                                        )
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(38.dp),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = app.label,
                                        fontSize = 10.sp,
                                        color = WakanaPalette.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                        WakanaHairline()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = {
                                        startMenuOpen = false
                                        onSwitchToVertical()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Smartphone,
                                        contentDescription = "Mode HP",
                                        tint = WakanaPalette.Mist,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        startMenuOpen = false
                                        IosRecentsActivity.launch(context)
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = "Aplikasi Terbaru",
                                        tint = WakanaPalette.Mist,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        startMenuOpen = false
                                        workspaceDialogOpen = true
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.ViewQuilt,
                                        contentDescription = "Workspace Multi-Jendela",
                                        tint = if (workspacePresets.isNotEmpty()) accentColor else WakanaPalette.Mist,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        startMenuOpen = false
                                        liveWpDialogOpen = true
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Eco,
                                        contentDescription = "Live Wallpaper Folder",
                                        tint = if (liveWpState.enabled) Color(0xFF5CE09A) else WakanaPalette.Mist,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        startMenuOpen = false
                                        onOpenWakana()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Settings,
                                        contentDescription = "Pengaturan Wakana",
                                        tint = WakanaPalette.Mist,
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    startMenuOpen = false
                                    if (!isHomeMode) onExitPreview()
                                },
                            ) {
                                Text(
                                    text = if (isHomeMode) "Tutup Menu" else "Keluar Pratinjau",
                                    color = accentColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press empty desktop area context menu
    if (desktopMenuOpen) {
        AlertDialog(
            onDismissRequest = { desktopMenuOpen = false },
            containerColor = Color(0xF510141C),
            title = { Text("Menu Desktop Horizontal", color = WakanaPalette.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakanaButton(
                        text = "+ Tambah Pintasan Aplikasi",
                        primary = true,
                        onClick = {
                            desktopMenuOpen = false
                            addShortcutDialogOpen = true
                        },
                    )
                    WakanaButton(
                        text = "Workspace Multi-Jendela (${workspacePresets.size})",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            workspaceDialogOpen = true
                        },
                    )
                    WakanaButton(
                        text = "Live Wallpaper Folder (Hemat Daya)",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            liveWpDialogOpen = true
                        },
                    )
                    WakanaButton(
                        text = "Atur Widget Desktop",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            showWidgetPane = true
                            prefs.setLauncherDesktopShowWidgetPane(true)
                            widgetPickerOpen = true
                        },
                    )
                    WakanaButton(
                        text = "Ganti Wallpaper Statis dari Galeri",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            onPickGalleryWallpaper()
                        },
                    )
                    WakanaButton(
                        text = if (taskbarAlign == 0) "Taskbar: Kiri (ala Samsung DeX)" else "Taskbar: Tengah (ala Windows 11)",
                        primary = false,
                        onClick = {
                            val next = if (taskbarAlign == 0) 1 else 0
                            taskbarAlign = next
                            prefs.setLauncherDesktopTaskbarAlign(next)
                            desktopMenuOpen = false
                        },
                    )
                    WakanaButton(
                        text = "Kembali ke Mode HP",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            onSwitchToVertical()
                        },
                    )
                    WakanaButton(
                        text = "Reset Tata Letak Desktop Saja",
                        primary = false,
                        onClick = {
                            desktopMenuOpen = false
                            prefs.resetLauncherDesktopLayout()
                            pinnedCustomized = false
                            pinnedPkgs = emptyList()
                            taskbarCustomized = false
                            taskbarPkgs = emptyList()
                            appPosMap = emptyMap()
                            desktopWidgets = prefs.launcherDesktopWidgets()
                            showWidgetPane = true
                            Toast.makeText(context, "Tata letak Desktop direset (mode berdiri aman)", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { desktopMenuOpen = false }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Long-press app icon context dialog
    activeAppMenu?.let { app ->
        val isOnDesktop = effectivePinnedApps.any { it.packageName == app.packageName }
        val isOnTaskbar = effectiveTaskbarApps.any { it.packageName == app.packageName }
        AlertDialog(
            onDismissRequest = { activeAppMenu = null },
            containerColor = Color(0xF510141C),
            title = { Text(app.label, color = WakanaPalette.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakanaButton(
                        text = "Buka sebagai Jendela Freeform",
                        primary = true,
                        onClick = {
                            activeAppMenu = null
                            launchDesktopApp(app, forceFreeform = true)
                        },
                    )
                    WakanaButton(
                        text = "Buka Layar Penuh",
                        primary = false,
                        onClick = {
                            activeAppMenu = null
                            launchDesktopApp(app, forceFreeform = false)
                        },
                    )
                    if (isOnDesktop) {
                        WakanaButton(
                            text = "Pindahkan Posisi Ikon",
                            primary = false,
                            onClick = {
                                activeAppMenu = null
                                moveAppTarget = app
                            },
                        )
                    }
                    WakanaButton(
                        text = if (isOnTaskbar) "Lepas dari Taskbar" else "Sematkan ke Taskbar",
                        primary = false,
                        onClick = {
                            val current = effectiveTaskbarApps.map { it.packageName }
                            val next = if (isOnTaskbar) {
                                current.filterNot { it == app.packageName }
                            } else {
                                current + app.packageName
                            }
                            persistTaskbar(next)
                            activeAppMenu = null
                        },
                    )
                    WakanaButton(
                        text = if (isOnDesktop) "Hapus dari Desktop" else "Tambah ke Desktop",
                        primary = false,
                        onClick = {
                            val current = effectivePinnedApps.map { it.packageName }
                            val next = if (isOnDesktop) {
                                current.filterNot { it == app.packageName }
                            } else {
                                current + app.packageName
                            }
                            persistPinned(next)
                            activeAppMenu = null
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeAppMenu = null }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Add shortcut picker dialog (independent desktop pinned list)
    if (addShortcutDialogOpen) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(allApps, search) {
            val q = search.trim()
            if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
        }
        val currentSet = remember(effectivePinnedApps) { effectivePinnedApps.map { it.packageName }.toSet() }
        AlertDialog(
            onDismissRequest = { addShortcutDialogOpen = false },
            containerColor = Color(0xF510141C),
            title = { Text("Pintasan Desktop (${currentSet.size}/30)", color = WakanaPalette.White) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        placeholder = { Text("Cari aplikasi…") },
                        colors = wakanaFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        itemsIndexed(filtered, key = { _, a -> a.packageName + "/" + a.activityName }) { _, app ->
                            val checked = app.packageName in currentSet
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val cur = effectivePinnedApps.map { it.packageName }
                                        val next = if (checked) {
                                            cur.filterNot { it == app.packageName }
                                        } else {
                                            cur + app.packageName
                                        }
                                        persistPinned(next)
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = accentColor),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = app.label,
                                    color = WakanaPalette.White,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addShortcutDialogOpen = false }) {
                    Text("Selesai", color = WakanaPalette.White)
                }
            },
        )
    }

    // Independent Desktop Widget picker dialog
    if (widgetPickerOpen) {
        val cleanItemsList = widgetRuntime.cleanPhotoItems.values.toList()
        AlertDialog(
            onDismissRequest = { widgetPickerOpen = false },
            containerColor = Color(0xF510141C),
            title = { Text("Pilih Widget Desktop", color = WakanaPalette.White) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "Terpisah sepenuhnya dari daftar widget mode berdiri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    DESKTOP_ALL_WIDGET_IDS.forEach { wid ->
                        val checked = wid in desktopWidgets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val next = if (checked) {
                                        desktopWidgets.filterNot { it == wid }
                                    } else {
                                        desktopWidgets + wid
                                    }
                                    persistWidgets(next)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = accentColor),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = widgetDisplayTitle(wid),
                                color = WakanaPalette.White,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaHairline()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Widget Foto Bersih (Bisa Lebih Dari Satu)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                    )
                    cleanItemsList.forEach { item ->
                        val checked = item.id in desktopWidgets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val next = if (checked) {
                                        desktopWidgets.filterNot { it == item.id }
                                    } else {
                                        desktopWidgets + item.id
                                    }
                                    persistWidgets(next)
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = accentColor),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${item.label} · ${CLEAN_PHOTO_ASPECT_LABELS.getOrElse(item.aspect) { "4×4" }}",
                                color = WakanaPalette.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaButton(
                        text = "+ Tambah Foto Bersih Baru",
                        primary = true,
                        onClick = {
                            val created = widgetRuntime.onAddCleanPhotoWidget()
                            if (created != null) {
                                persistWidgets(desktopWidgets + created.id)
                                widgetPickerOpen = false
                                widgetRuntime.onPickCleanPhotoForId(created.id)
                            }
                        },
                        modifier = Modifier.testTag("desktop_add_clean_photo_btn"),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { widgetPickerOpen = false }) {
                    Text("Selesai", color = WakanaPalette.White)
                }
            },
        )
    }

    // Long-press Clean Photo Widget menu inside DeX
    activeCleanPhotoMenuId?.let { targetId ->
        val item = widgetRuntime.cleanPhotoItems[targetId] ?: CleanPhotoWidgetItem(id = targetId)
        AlertDialog(
            onDismissRequest = { activeCleanPhotoMenuId = null },
            containerColor = Color(0xF510141C),
            title = { Text(item.label, color = WakanaPalette.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakanaButton(
                        text = "Ganti Foto (Galeri + Crop)",
                        primary = true,
                        onClick = {
                            activeCleanPhotoMenuId = null
                            widgetRuntime.onPickCleanPhotoForId(targetId)
                        },
                    )
                    if (CustomImageStore.hasCustomCleanPhoto(context, key = item.slotKey)) {
                        WakanaButton(
                            text = "Crop Ulang Foto",
                            primary = false,
                            onClick = {
                                activeCleanPhotoMenuId = null
                                widgetRuntime.onRecropCleanPhoto(targetId)
                            },
                        )
                    }
                    Text(
                        text = "Mode Tampil di Widget",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    WakanaSegmented(
                        options = listOf("Crop Penuh", "Utuh Semua"),
                        selectedIndex = item.scaleMode.coerceIn(0, 1),
                        onSelected = { mode ->
                            widgetRuntime.onUpdateCleanPhotoItem(item.copy(scaleMode = mode))
                        },
                        testTagPrefix = "dex_clean_photo_mode",
                    )
                    Text(
                        text = "Ukuran Widget Foto",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    WakanaSegmented(
                        options = CLEAN_PHOTO_ASPECT_LABELS,
                        selectedIndex = item.aspect.coerceIn(0, CLEAN_PHOTO_ASPECT_LABELS.lastIndex),
                        onSelected = { idx ->
                            widgetRuntime.onUpdateCleanPhotoItem(item.copy(aspect = idx))
                        },
                        testTagPrefix = "dex_clean_photo_aspect",
                    )
                    WakanaButton(
                        text = "+ Tambah Widget Foto Bersih Lain",
                        primary = false,
                        onClick = {
                            val created = widgetRuntime.onAddCleanPhotoWidget()
                            activeCleanPhotoMenuId = null
                            if (created != null) {
                                persistWidgets(desktopWidgets + created.id)
                                widgetRuntime.onPickCleanPhotoForId(created.id)
                            }
                        },
                    )
                    WakanaButton(
                        text = "Atur Urutan Widget",
                        primary = false,
                        onClick = {
                            activeCleanPhotoMenuId = null
                            editingWidgets = true
                        },
                    )
                    WakanaButton(
                        text = "Sembunyikan dari Desktop",
                        primary = false,
                        onClick = {
                            activeCleanPhotoMenuId = null
                            persistWidgets(desktopWidgets.filterNot { it == targetId })
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeCleanPhotoMenuId = null }) {
                    Text("Tutup", color = WakanaPalette.Mist)
                }
            },
        )
    }

    // Live Wallpaper Folder Eco settings dialog
    if (liveWpDialogOpen) {
        DesktopLiveWallpaperDialog(
            state = liveWpState,
            mediaCount = liveWpMediaCount,
            ecoPauseReason = liveWpPauseReason,
            onStateChanged = { liveWpState = it },
            onRefreshFolder = { liveWpRefreshNonce++ },
            onDismiss = { liveWpDialogOpen = false },
        )
    }

    // Multi-Window Workspace presets dialog
    if (workspaceDialogOpen) {
        DesktopWorkspaceDialog(
            allApps = allApps,
            accentColor = accentColor,
            presets = workspacePresets,
            onPresetsChanged = { workspacePresets = it },
            onLaunchPreset = launchWorkspacePresetNow,
            onDismiss = { workspaceDialogOpen = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopShortcutTile(
    app: LauncherAppEntry,
    isMoving: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isMoving) Color(0x337CC4FF) else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = app.label,
            style = TextStyle(
                color = WakanaPalette.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(
                    color = Color(0xD9000000),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f,
                ),
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
