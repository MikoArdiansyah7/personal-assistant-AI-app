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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.features.RamCleaner
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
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
        applyPeakRefreshRate()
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

    override fun onResume() {
        super.onResume()
        applyPeakRefreshRate()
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
                mainH.postDelayed({ startOnce() }, 220L)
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
    var clearingUnlockedAnim by remember { mutableStateOf(false) }
    var cleaningFeedbackMsg by remember { mutableStateOf<String?>(null) }
    var splitPrimaryApp by remember { mutableStateOf<LauncherAppEntry?>(null) }
    var splitSearch by remember { mutableStateOf("") }

    LaunchedEffect(cleaningFeedbackMsg) {
        if (cleaningFeedbackMsg != null) {
            delay(2200L)
            cleaningFeedbackMsg = null
        }
    }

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
                        var emptyVisible by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) { emptyVisible = true }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = emptyVisible,
                            enter = fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.92f,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                            ),
                        ) {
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
                        }
                    } else {
                        val density = LocalDensity.current
                        val phoneAspect = (maxWidth / maxHeight).coerceIn(0.48f, 0.64f)
                        val cardHeight = (maxHeight * 0.76f).coerceIn(260.dp, 540.dp)
                        val cardWidth = (cardHeight * phoneAspect).coerceIn(maxWidth * 0.62f, maxWidth * 0.74f)
                        val maxWidthPx = with(density) { maxWidth.toPx() }
                        val cardWidthPx = with(density) { cardWidth.toPx() }
                        val cardHeightPx = with(density) { cardHeight.toPx() }
                        val pageSpring = remember {
                            spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                        }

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
                            userScrollEnabled = !clearingUnlockedAnim,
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
                                ((maxWidthPx - cardWidthPx) * 0.56f).coerceAtLeast(0f)
                            } else {
                                0f
                            }
                            val deckDeltaX = when {
                                rel > 0f -> rel * (maxWidthPx * 1.12f)
                                rel >= -1f -> rel * (cardWidthPx * 0.25f)
                                else -> (-cardWidthPx * 0.25f) + (rel + 1f) * (cardWidthPx * 0.08f)
                            }
                            val scale = when {
                                rel > 0f -> 1f + 0.02f * rel.coerceAtMost(1f)
                                else -> (1f - 0.045f * (-rel).coerceAtMost(3.5f)).coerceAtLeast(0.82f)
                            }
                            val alpha = when {
                                rel > 0f -> (1f - rel * 1.15f).coerceIn(0f, 1f)
                                rel < -3.2f -> (1f - ((-rel - 3.2f) * 0.9f)).coerceIn(0f, 0.72f)
                                else -> (1f - 0.08f * (-rel)).coerceAtLeast(0.70f)
                            }
                            val zOrder = if (rel > 0f) 100f + rel * 12f else 100f + rel
                            val isFront = abs(rel) < 0.35f
                            val dragOffsetY = remember(app.packageName) { Animatable(0f) }

                            // Smooth 240Hz sweep-out / locked-pulse animation when "Bersihkan" is tapped
                            val sweepDelayMs = remember(page, deckItems.size) {
                                ((deckItems.size - 1 - page).coerceAtLeast(0) * 32).coerceAtMost(140)
                            }
                            val sweepOffsetY by animateFloatAsState(
                                targetValue = if (clearingUnlockedAnim && !isLocked) -cardHeightPx * 1.15f else 0f,
                                animationSpec = tween(
                                    durationMillis = 270,
                                    delayMillis = sweepDelayMs,
                                    easing = FastOutSlowInEasing,
                                ),
                                label = "recentsSweepY_${app.packageName}",
                            )
                            val sweepAlpha by animateFloatAsState(
                                targetValue = if (clearingUnlockedAnim && !isLocked) 0f else 1f,
                                animationSpec = tween(
                                    durationMillis = 230,
                                    delayMillis = sweepDelayMs,
                                    easing = FastOutSlowInEasing,
                                ),
                                label = "recentsSweepAlpha_${app.packageName}",
                            )
                            val sweepScale by animateFloatAsState(
                                targetValue = when {
                                    clearingUnlockedAnim && !isLocked -> 0.85f
                                    clearingUnlockedAnim && isLocked -> 1.035f
                                    else -> 1f
                                },
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                label = "recentsSweepScale_${app.packageName}",
                            )
                            val dragRatio = (-dragOffsetY.value / (cardHeightPx * 0.7f)).coerceIn(0f, 1f)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(zOrder)
                                    .graphicsLayer {
                                        translationX = baseCancel + restRightShift + deckDeltaX
                                        translationY = sweepOffsetY
                                        val finalScale = scale * sweepScale * (1f - dragRatio * 0.08f)
                                        scaleX = finalScale
                                        scaleY = finalScale
                                        this.alpha = (alpha * sweepAlpha * (1f - dragRatio * 0.65f)).coerceIn(0f, 1f)
                                        if (clearingUnlockedAnim && !isLocked) {
                                            rotationZ = -4f
                                        }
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
                                        .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                                        .pointerInput(app.packageName, isLocked, clearingUnlockedAnim) {
                                            if (clearingUnlockedAnim) return@pointerInput
                                            detectVerticalDragGestures(
                                                onDragEnd = {
                                                    if (dragOffsetY.value < -140f) {
                                                        if (isLocked) {
                                                            scope.launch {
                                                                dragOffsetY.animateTo(
                                                                    0f,
                                                                    spring(
                                                                        dampingRatio = 0.56f,
                                                                        stiffness = Spring.StiffnessMedium,
                                                                    ),
                                                                )
                                                            }
                                                            Toast.makeText(
                                                                context,
                                                                "${app.label} terkunci — buka kunci dulu untuk menutup",
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        } else {
                                                            scope.launch {
                                                                dragOffsetY.animateTo(
                                                                    -cardHeightPx * 1.25f,
                                                                    tween(200, easing = FastOutSlowInEasing),
                                                                )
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
                                                        scope.launch {
                                                            dragOffsetY.animateTo(
                                                                0f,
                                                                spring(
                                                                    dampingRatio = 0.72f,
                                                                    stiffness = Spring.StiffnessMediumLow,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    scope.launch {
                                                        dragOffsetY.animateTo(
                                                            0f,
                                                            spring(
                                                                dampingRatio = 0.72f,
                                                                stiffness = Spring.StiffnessMediumLow,
                                                            ),
                                                        )
                                                    }
                                                },
                                                onVerticalDrag = { _, dragAmount ->
                                                    scope.launch {
                                                        val next = (dragOffsetY.value + dragAmount).coerceAtMost(24f)
                                                        dragOffsetY.snapTo(next)
                                                    }
                                                },
                                            )
                                        },
                                    onOpen = {
                                        if (clearingUnlockedAnim) return@StackedRecentCard
                                        if (isFront) {
                                            IosLauncherManager.launchApp(context, app)
                                            onClose()
                                        } else {
                                            scope.launch {
                                                pagerState.animateScrollToPage(page, animationSpec = pageSpring)
                                            }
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

                // Animated Liquid Glass feedback pill when cleaning completes
                AnimatedVisibility(
                    visible = cleaningFeedbackMsg != null,
                    enter = fadeIn(tween(180)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
                    ),
                    exit = fadeOut(tween(160)) + slideOutVertically(
                        targetOffsetY = { it / 2 },
                        animationSpec = tween(160),
                    ),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xD90E1624),
                        border = BorderStroke(1.dp, Color(0x995CE09A)),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = cleaningFeedbackMsg.orEmpty(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFA7F7C8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bottom bar: centered "Bersihkan" pill with 240Hz sweep spin + bottom-right close button
                val cleanInteraction = remember { MutableInteractionSource() }
                val cleanPressed by cleanInteraction.collectIsPressedAsState()
                val cleanScale by animateFloatAsState(
                    targetValue = when {
                        cleanPressed -> 0.91f
                        clearingUnlockedAnim -> 0.96f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow),
                    label = "recentsCleanScale",
                )
                val cleanBg by animateColorAsState(
                    targetValue = if (clearingUnlockedAnim) Color(0x5264D2FF) else Color(0x38FFFFFF),
                    animationSpec = tween(220),
                    label = "recentsCleanBg",
                )
                val cleanSpinTrans = rememberInfiniteTransition(label = "recentsCleanSpin")
                val cleanSpinDeg by cleanSpinTrans.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(680, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "recentsCleanDeg",
                )
                val closeInteraction = remember { MutableInteractionSource() }
                val closePressed by closeInteraction.collectIsPressedAsState()
                val closeScale by animateFloatAsState(
                    targetValue = if (closePressed) 0.89f else 1f,
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow),
                    label = "recentsCloseScale",
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp),
                ) {
                    Surface(
                        onClick = {
                            if (clearingUnlockedAnim) return@Surface
                            scope.launch {
                                clearingUnlockedAnim = true
                                val deferred = async(Dispatchers.IO) {
                                    val c = RecentAppsTracker.clearUnlocked(context, lockedPkgs)
                                    val r = RamCleaner.clean(context)
                                    c to r
                                }
                                delay(360L)
                                val (cleared, ramResult) = deferred.await()
                                val nextRecents = withContext(Dispatchers.Default) {
                                    RecentAppsTracker.listRecent(context, iconStyle, tintIdx)
                                }
                                recents = nextRecents
                                clearingUnlockedAnim = false

                                val mb = ramResult.freedBytes / 1048576L
                                val lockedNote = if (lockedPkgs.isNotEmpty()) " (${lockedPkgs.size} terkunci aman)" else ""
                                val msg = when {
                                    cleared > 0 && mb >= 10L -> "Dibersihkan $cleared aplikasi · $mb MB RAM bebas$lockedNote"
                                    cleared > 0 -> "Dibersihkan $cleared aplikasi$lockedNote"
                                    lockedPkgs.isNotEmpty() -> "Semua aplikasi tersisa dalam status terkunci"
                                    else -> "Pembersihan RAM selesai"
                                }
                                cleaningFeedbackMsg = msg
                            }
                        },
                        interactionSource = cleanInteraction,
                        shape = CircleShape,
                        color = cleanBg,
                        border = BorderStroke(1.2.dp, if (clearingUnlockedAnim) Color(0xCC7FD0FF) else Color(0x68FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .heightIn(min = 48.dp)
                            .graphicsLayer {
                                scaleX = cleanScale
                                scaleY = cleanScale
                            }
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
                                tint = if (clearingUnlockedAnim) Color(0xFFAEE2FF) else Color(0xFF7FD0FF),
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        if (clearingUnlockedAnim) rotationZ = cleanSpinDeg
                                    },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (clearingUnlockedAnim) "Menyapu…" else "Bersihkan",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WakanaPalette.White,
                            )
                        }
                    }

                    Surface(
                        onClick = onClose,
                        interactionSource = closeInteraction,
                        shape = CircleShape,
                        color = Color(0x2EFFFFFF),
                        border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = closeScale
                                scaleY = closeScale
                            }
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
                .padding(horizontal = 3.dp, vertical = 5.dp),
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
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = app.label,
                fontSize = 12.sp,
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
