package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.fps.ForegroundTracker
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Stacked iPhone-style overlapping App Switcher (Halaman Terbaru Aksesibilitas).
 * Displays captured real screen previews inside full-height phone-proportion cards,
 * cascades older cards behind on the left edge, slides front cards off to the right,
 * and supports per-app Lock, Split 2 Apps, swipe-up dismiss, and centered "Bersihkan".
 */
class IosRecentsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        requestPeakRefreshRate()
        setContent {
            WakanaTheme {
                IosRecentsScreen(
                    onClose = { finish() },
                    onLaunchSplitPair = { first, second ->
                        launchSplitPair(first, second)
                    },
                )
            }
        }
    }

    private fun launchSplitPair(first: LauncherAppEntry, second: LauncherAppEntry) {
        if (WakanaAccessibilityService.instance == null) {
            Toast.makeText(
                this,
                "Aktifkan layanan Aksesibilitas Wakana untuk Split 2 Aplikasi otomatis",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        val launchedFirst = IosLauncherManager.launchApp(this, first)
        if (!launchedFirst) {
            Toast.makeText(this, "Gagal membuka ${first.label}", Toast.LENGTH_SHORT).show()
            return
        }
        val mainH = Handler(Looper.getMainLooper())
        mainH.postDelayed({
            val toggled = WakanaAccessibilityService.perform(WakanaAccessibilityService.SPLIT_SCREEN)
            if (!toggled) {
                Toast.makeText(this, "HP tidak mendukung Split Screen lewat aksesibilitas", Toast.LENGTH_SHORT).show()
            }
            mainH.postDelayed({
                try {
                    val i = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        if (second.activityName.isNotEmpty()) {
                            component = second.componentName
                        } else {
                            setPackage(second.packageName)
                        }
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    }
                    startActivity(i)
                    RecentAppsTracker.record(this, second.packageName)
                } catch (_: Throwable) {
                    IosLauncherManager.launchApp(this, second)
                }
            }, 380L)
        }, 280L)
        finish()
    }

    private fun requestPeakRefreshRate() {
        try {
            val disp = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestMode.modeId
                if (Build.VERSION.SDK_INT >= 30) {
                    lp.preferredRefreshRate = bestMode.refreshRate
                }
                window.attributes = lp
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        @JvmStatic
        fun launch(ctx: Context) {
            val appCtx = ctx.applicationContext
            val fireActivity = Runnable {
                try {
                    val i = Intent(appCtx, IosRecentsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    appCtx.startActivity(i)
                } catch (_: Throwable) {
                }
            }
            val liveApp = WakanaAccessibilityService.currentCaptureTargetPkg()
            if (
                liveApp.isNotBlank() &&
                liveApp != appCtx.packageName &&
                WakanaAccessibilityService.instance != null &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            ) {
                val started = AtomicBoolean(false)
                val mainH = Handler(Looper.getMainLooper())
                val startOnce = {
                    if (started.compareAndSet(false, true)) {
                        if (Looper.myLooper() == Looper.getMainLooper()) {
                            fireActivity.run()
                        } else {
                            mainH.post(fireActivity)
                        }
                    }
                }
                mainH.postDelayed({ startOnce() }, 130L)
                WakanaAccessibilityService.capturePreviewFor(liveApp) {
                    startOnce()
                }
            } else {
                fireActivity.run()
            }
        }
    }
}

@Composable
private fun IosRecentsScreen(
    onClose: () -> Unit,
    onLaunchSplitPair: (LauncherAppEntry, LauncherAppEntry) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()

    val themeMode = remember { prefs.launcherThemeMode() }
    val wallpaperIdx = remember { prefs.launcherWallpaper() }
    val iconStyle = remember { prefs.launcherIconStyle() }
    val tintIdx = remember { prefs.launcherTintIndex() }
    val previewVersion by RecentAppsTracker.previewVersion.collectAsStateWithLifecycle()

    var recents by remember { mutableStateOf<List<Pair<LauncherAppEntry, Long>>>(emptyList()) }
    var allLaunchable by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
    var lockedPkgs by remember { mutableStateOf(prefs.launcherLockedRecentPackages()) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var splitPrimaryApp by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var splitSearch by remember { mutableStateOf("") }

    BackHandler {
        if (splitPrimaryApp != null) {
            splitPrimaryApp = null
        } else {
            onClose()
        }
    }

    LaunchedEffect(refreshTick) {
        if (recents.isEmpty()) loading = true
        val pair = withContext(Dispatchers.Default) {
            val r = RecentAppsTracker.listRecent(context, iconStyle, tintIdx)
            val all = if (allLaunchable.isEmpty()) {
                IosLauncherManager.loadLaunchableApps(context, iconStyle, tintIdx)
            } else {
                allLaunchable
            }
            r to all
        }
        recents = pair.first
        allLaunchable = pair.second
        loading = false
    }

    // Oldest at index 0 (left stack), newest at lastIndex (front-most card on right-center).
    val deckItems = remember(recents) { recents.reversed() }

    IosLiquidWallpaper(presetIndex = wallpaperIdx, customWallpaperVersion = 0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9C05070D))
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 4.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        Text(
                            text = "Memuat riwayat aplikasi…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WakanaPalette.Silver,
                        )
                    } else if (deckItems.isEmpty()) {
                        IosGlassWidgetCard(
                            themeMode = themeMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Belum ada riwayat aplikasi terbaru",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WakanaPalette.White,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Buka aplikasi apa saja saat Aksesibilitas aktif agar muncul dalam tumpukan kartu geser ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WakanaPalette.Silver,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        val density = LocalDensity.current
                        val phoneAspect = (maxWidth / maxHeight).coerceIn(0.48f, 0.64f)
                        val cardHeight = (maxHeight * 0.76f).coerceIn(260.dp, 540.dp)
                        val cardWidth = (cardHeight * phoneAspect).coerceIn(maxWidth * 0.62f, maxWidth * 0.74f)
                        val maxWidthPx = with(density) { maxWidth.toPx() }
                        val cardWidthPx = with(density) { cardWidth.toPx() }

                        val pagerState = rememberPagerState(
                            initialPage = deckItems.lastIndex,
                            pageCount = { deckItems.size },
                        )

                        LaunchedEffect(deckItems.size) {
                            if (deckItems.isNotEmpty() && pagerState.currentPage >= deckItems.size) {
                                pagerState.scrollToPage(deckItems.lastIndex)
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(0.dp),
                            pageSpacing = 0.dp,
                            beyondViewportPageCount = 5,
                            key = { idx -> deckItems[idx].first.packageName },
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val (app, openedMs) = deckItems[page]
                            val isLocked = app.packageName in lockedPkgs
                            val previewBmp = remember(app.packageName, previewVersion) {
                                RecentAppsTracker.loadPreviewImage(context, app.packageName)
                            }

                            val rel = page - (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            val baseCancel = -rel * maxWidthPx
                            val restRightShift = if (deckItems.size > 1) {
                                ((maxWidthPx - cardWidthPx) * 0.34f).coerceAtLeast(0f)
                            } else {
                                0f
                            }
                            val deckDeltaX = when {
                                rel > 0f -> rel * (maxWidthPx * 1.12f)
                                rel >= -1f -> rel * (cardWidthPx * 0.23f)
                                else -> (-cardWidthPx * 0.23f) + (rel + 1f) * (cardWidthPx * 0.085f)
                            }
                            val scale = when {
                                rel > 0f -> 1f + 0.02f * rel.coerceAtMost(1f)
                                else -> (1f - 0.06f * (-rel).coerceAtMost(3.5f)).coerceAtLeast(0.78f)
                            }
                            val alpha = when {
                                rel > 0f -> (1f - rel * 1.15f).coerceIn(0f, 1f)
                                rel < -3.2f -> (1f - ((-rel - 3.2f) * 0.9f)).coerceIn(0f, 0.72f)
                                else -> (1f - 0.08f * (-rel)).coerceAtLeast(0.70f)
                            }
                            val zOrder = if (rel > 0f) 100f + rel * 12f else 100f + rel
                            val isFront = abs(rel) < 0.35f
                            var dragOffsetY by remember(app.packageName) { mutableFloatStateOf(0f) }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(zOrder)
                                    .graphicsLayer {
                                        translationX = baseCancel + restRightShift + deckDeltaX
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                StackedRecentCard(
                                    app = app,
                                    openedMs = openedMs,
                                    previewBitmap = previewBmp,
                                    themeMode = themeMode,
                                    isLocked = isLocked,
                                    isFront = isFront,
                                    modifier = Modifier
                                        .width(cardWidth)
                                        .height(cardHeight)
                                        .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                                        .pointerInput(app.packageName, isLocked) {
                                            detectVerticalDragGestures(
                                                onDragEnd = {
                                                    if (dragOffsetY < -140f) {
                                                        if (isLocked) {
                                                            dragOffsetY = 0f
                                                            Toast.makeText(
                                                                context,
                                                                "${app.label} terkunci — buka kunci dulu untuk menutup",
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        } else {
                                                            scope.launch {
                                                                withContext(Dispatchers.IO) {
                                                                    RecentAppsTracker.dismissAndForceStopIfPossible(
                                                                        context,
                                                                        app.packageName,
                                                                    )
                                                                }
                                                                refreshTick++
                                                            }
                                                        }
                                                    } else {
                                                        dragOffsetY = 0f
                                                    }
                                                },
                                                onDragCancel = { dragOffsetY = 0f },
                                                onVerticalDrag = { _, dragAmount ->
                                                    val next = dragOffsetY + dragAmount
                                                    dragOffsetY = next.coerceAtMost(20f)
                                                },
                                            )
                                        },
                                    onOpen = {
                                        if (isFront) {
                                            IosLauncherManager.launchApp(context, app)
                                            onClose()
                                        } else {
                                            scope.launch { pagerState.animateScrollToPage(page) }
                                        }
                                    },
                                    onToggleLock = {
                                        val next = lockedPkgs.toMutableSet()
                                        val nowLocked = if (app.packageName in next) {
                                            next.remove(app.packageName)
                                            false
                                        } else {
                                            next.add(app.packageName)
                                            true
                                        }
                                        lockedPkgs = next
                                        prefs.setLauncherLockedRecentPackages(next)
                                        Toast.makeText(
                                            context,
                                            if (nowLocked) "${app.label} dikunci (aman dari Bersihkan)" else "Kunci ${app.label} dibuka",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onSplit = {
                                        splitSearch = ""
                                        splitPrimaryApp = app
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Bottom bar: centered "Bersihkan" pill + bottom-right circular close button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp),
                ) {
                    Surface(
                        onClick = {
                            scope.launch {
                                val (cleared, ramResult) = withContext(Dispatchers.IO) {
                                    val c = RecentAppsTracker.clearUnlocked(context, lockedPkgs)
                                    val r = RamCleaner.clean(context)
                                    c to r
                                }
                                refreshTick++
                                val mb = ramResult.freedBytes / 1048576L
                                val lockedNote = if (lockedPkgs.isNotEmpty()) " (${lockedPkgs.size} terkunci dipertahankan)" else ""
                                val msg = when {
                                    cleared > 0 && mb >= 10L -> "Dibersihkan $cleared aplikasi · $mb MB RAM bebas$lockedNote"
                                    cleared > 0 -> "Dibersihkan $cleared aplikasi$lockedNote"
                                    lockedPkgs.isNotEmpty() -> "Semua aplikasi tersisa dalam status terkunci"
                                    else -> "Pembersihan RAM selesai"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = CircleShape,
                        color = Color(0x38FFFFFF),
                        border = BorderStroke(1.2.dp, Color(0x68FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .heightIn(min = 48.dp)
                            .testTag("recents_clean_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = "Bersihkan aplikasi terbaru",
                                tint = Color(0xFF7FD0FF),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Bersihkan",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WakanaPalette.White,
                            )
                        }
                    }

                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = Color(0x2EFFFFFF),
                        border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .testTag("recents_close_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup",
                                tint = WakanaPalette.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Second app picker dialog for Split 2 Apps
    splitPrimaryApp?.let { firstApp ->
        val candidates = remember(allLaunchable, recents, splitSearch, firstApp.packageName) {
            val recentPkgs = recents.map { it.first.packageName }.toSet()
            val q = splitSearch.trim()
            val base = allLaunchable.filter { it.packageName != firstApp.packageName }
            val filtered = if (q.isEmpty()) base else base.filter { it.label.contains(q, ignoreCase = true) }
            filtered.sortedByDescending { it.packageName in recentPkgs }
        }
        AlertDialog(
            onDismissRequest = { splitPrimaryApp = null },
            containerColor = Color(0xF510141C),
            title = {
                Text(
                    text = "Split ${firstApp.label} dengan…",
                    color = WakanaPalette.White,
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = splitSearch,
                        onValueChange = { splitSearch = it },
                        singleLine = true,
                        placeholder = { Text("Cari aplikasi ke-2…") },
                        colors = wakanaFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recents_split_search"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(candidates, key = { it.packageName }) { secondApp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x1EFFFFFF))
                                    .clickable {
                                        splitPrimaryApp = null
                                        onLaunchSplitPair(firstApp, secondApp)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = secondApp.icon,
                                    contentDescription = secondApp.label,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = secondApp.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WakanaPalette.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = secondApp.categoryGroup,
                                        fontSize = 10.sp,
                                        color = WakanaPalette.Silver,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { splitPrimaryApp = null }) {
                    Text("Batal", color = WakanaPalette.Mist)
                }
            },
        )
    }
}

@Composable
private fun StackedRecentCard(
    app: LauncherAppEntry,
    openedMs: Long,
    previewBitmap: ImageBitmap?,
    themeMode: Int,
    isLocked: Boolean,
    isFront: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onToggleLock: () -> Unit,
    onSplit: () -> Unit,
) {
    val ageText = remember(openedMs) { formatRelativeAge(openedMs) }
    val cardShape = RoundedCornerShape(22.dp)
    val cardGradient = when (themeMode) {
        1 -> listOf(Color(0xF51A2C44), Color(0xEB0E1522))
        2 -> listOf(Color(0xF53B1E3D), Color(0xEB150D1E))
        else -> listOf(Color(0xF51F2633), Color(0xEB0C1018))
    }
    val rimColor = when {
        isLocked -> Color(0xBB64D2FF)
        isFront -> Color(0x78FFFFFF)
        else -> Color(0x45FFFFFF)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        // Compact peeking top-edge header: [Icon] [App Name] [Optional Lock]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isLocked) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Terkunci",
                    tint = Color(0xFF64D2FF),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // Tall phone-proportion screen frame card body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(cardShape)
                .background(Brush.verticalGradient(colors = cardGradient))
                .border(if (isLocked) 1.6.dp else 1.1.dp, rimColor, cardShape)
                .clickable(onClick = onOpen),
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = "Pratinjau layar ${app.label}",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Fallback when app hasn't been visited with Accessibility active or is FLAG_SECURE
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = WakanaPalette.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$ageText · Buka sejenak dengan Aksesibilitas aktif untuk pratinjau layar",
                        fontSize = 11.sp,
                        color = WakanaPalette.Mist,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Bottom quick action pills (visible cleanly on active front card only)
            if (isFront) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC060910)),
                            ),
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = onToggleLock,
                            shape = CircleShape,
                            color = if (isLocked) Color(0x5264D2FF) else Color(0x66121722),
                            border = BorderStroke(
                                1.dp,
                                if (isLocked) Color(0xAA64D2FF) else Color(0x66FFFFFF),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("recents_lock_${app.packageName}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = if (isLocked) "Buka kunci" else "Kunci aplikasi",
                                    tint = if (isLocked) Color(0xFF64D2FF) else WakanaPalette.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isLocked) "Terkunci" else "Kunci",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WakanaPalette.White,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            onClick = onSplit,
                            shape = CircleShape,
                            color = Color(0x66121722),
                            border = BorderStroke(1.dp, Color(0x66FFFFFF)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("recents_split_${app.packageName}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Splitscreen,
                                    contentDescription = "Split 2 Aplikasi",
                                    tint = Color(0xFFFF9CE3),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Split 2",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WakanaPalette.White,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeAge(ts: Long): String {
    val diffSec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Baru saja"
        diffSec < 3600 -> "${diffSec / 60} mnt lalu"
        diffSec < 86400 -> "${diffSec / 3600} jam lalu"
        else -> "${diffSec / 86400} hari lalu"
    }
}
