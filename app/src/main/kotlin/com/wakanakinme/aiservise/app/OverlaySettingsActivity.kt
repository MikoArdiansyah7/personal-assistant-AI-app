package com.wakanakinme.aiservise.app

import android.Manifest
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.NetMath
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.fps.FpsState
import com.wakanakinme.aiservise.overlay.CutoutDetector
import com.wakanakinme.aiservise.overlay.DynamicIslandView
import com.wakanakinme.aiservise.overlay.FpsBubbleView
import com.wakanakinme.aiservise.overlay.Gestures
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.components.ChoiceOption
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaChoiceDialog
import com.wakanakinme.aiservise.ui.components.WakanaGlassBackground
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSliderRow
import com.wakanakinme.aiservise.ui.components.WakanaStatusRow
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.WakanaValueRow
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.delay

/** Size, transparency, colour and behaviour of the Dynamic Island and floating ball. */
class OverlaySettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            WakanaTheme {
                OverlaySettingsScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverlaySettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { Prefs.get(context) }
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var islandEnabled by remember { mutableStateOf(prefs.islandEnabled()) }
    var islandScale by remember { mutableIntStateOf(prefs.islandScale()) }
    var islandHeightDp by remember { mutableIntStateOf(prefs.islandHeightDp()) }
    var islandRecDotColor by remember { mutableIntStateOf(prefs.islandRecDotColor()) }
    var islandAlign by remember { mutableIntStateOf(prefs.islandAlign()) }
    var islandOffsetX by remember { mutableIntStateOf(prefs.islandOffsetX()) }
    var islandOffsetY by remember { mutableIntStateOf(prefs.islandOffsetY()) }
    var islandLandAlign by remember { mutableIntStateOf(prefs.islandLandAlign()) }
    var islandLandOffsetX by remember { mutableIntStateOf(prefs.islandLandOffsetX()) }
    var islandLandOffsetY by remember { mutableIntStateOf(prefs.islandLandOffsetY()) }
    var islandLockInLandscape by remember { mutableStateOf(prefs.islandLockInLandscape()) }
    var islandShowRecorderDot by remember { mutableStateOf(prefs.islandShowRecorderDot()) }
    var islandShowMedia by remember { mutableStateOf(prefs.islandShowMedia()) }
    var islandShowNotif by remember { mutableStateOf(prefs.islandShowNotif()) }
    var islandShowFps by remember { mutableStateOf(prefs.islandShowFps()) }
    var detectedCutoutAlign by remember { mutableIntStateOf(prefs.islandCutoutAlign()) }
    var detectedCutoutRatio by remember { mutableFloatStateOf(prefs.islandCutoutXRatio()) }
    var notifListenerOk by remember { mutableStateOf(Perms.notificationListenerEnabled(context)) }
    var pendingIslandEnable by remember { mutableStateOf(false) }

    var bubbleSizeDp by remember { mutableIntStateOf(prefs.bubbleSizeDp()) }
    var bubbleOpacity by remember { mutableIntStateOf(prefs.bubbleOpacity()) }
    var bubbleTheme by remember { mutableIntStateOf(prefs.bubbleTheme()) }
    var ringEnabled by remember { mutableStateOf(prefs.ringEnabled()) }
    var tempLimit by remember { mutableIntStateOf(prefs.tempLimit()) }
    var menuScaleIndex by remember {
        val sc = prefs.menuScale()
        mutableIntStateOf(if (sc <= 92) 0 else if (sc >= 110) 2 else 1)
    }
    var menuPosition by remember { mutableIntStateOf(prefs.menuPosition()) }
    var menuPortraitY by remember { mutableIntStateOf(prefs.menuPortraitY()) }
    var showOverlayOnShot by remember { mutableStateOf(prefs.showOverlayOnShot()) }
    var showOverlayOnRecord by remember { mutableStateOf(prefs.showOverlayOnRecord()) }
    var netInfoEnabled by remember { mutableStateOf(prefs.netInfoEnabled()) }
    var netTarget by remember { mutableIntStateOf(prefs.netTarget().coerceIn(0, 2)) }
    var netHost by remember { mutableStateOf(prefs.netHost()) }
    var netHostError by remember { mutableStateOf("") }
    var netUnit by remember { mutableIntStateOf(if (prefs.netUnit() == 1) 1 else 0) }
    var gestureDouble by remember { mutableIntStateOf(prefs.gestureDouble()) }
    var gestureLong by remember { mutableIntStateOf(prefs.gestureLong()) }
    var snapToEdge by remember { mutableStateOf(prefs.snapToEdge()) }
    var showFpsNumber by remember { mutableStateOf(prefs.showFpsNumber()) }
    var hideNumberWhenUnavailable by remember { mutableStateOf(prefs.hideNumberWhenUnavailable()) }
    var restoreOnBoot by remember { mutableStateOf(prefs.restoreOnBoot()) }

    var overlayRunning by remember { mutableStateOf(OverlayService.running) }
    var overlayHidden by remember { mutableStateOf(OverlayService.isHidden()) }

    var alertHot by remember { mutableStateOf(false) }
    var alertCharge by remember { mutableStateOf(false) }
    var alertTriggerId by remember { mutableIntStateOf(0) }
    var activeGestureDialog by remember { mutableStateOf<Boolean?>(null) } // true = double tap, false = long press

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(alertTriggerId) {
        if (alertTriggerId > 0) {
            delay(15_000)
            alertHot = false
            alertCharge = false
        }
    }

    DisposableEffect(view) {
        view.post {
            CutoutDetector.detectAndSave(view)
            detectedCutoutAlign = prefs.islandCutoutAlign()
            detectedCutoutRatio = prefs.islandCutoutXRatio()
        }
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            CutoutDetector.detectAndSave(v)
            detectedCutoutAlign = prefs.islandCutoutAlign()
            detectedCutoutRatio = prefs.islandCutoutXRatio()
            insets
        }
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayRunning = OverlayService.running
                overlayHidden = OverlayService.isHidden()
                notifListenerOk = Perms.notificationListenerEnabled(context)
                islandOffsetX = prefs.islandOffsetX()
                islandOffsetY = prefs.islandOffsetY()
                islandLandOffsetX = prefs.islandLandOffsetX()
                islandLandOffsetY = prefs.islandLandOffsetY()
                if (pendingIslandEnable && Perms.canDrawOverlays(context)) {
                    pendingIslandEnable = false
                    islandEnabled = true
                    prefs.setIslandEnabled(true)
                    OverlayService.syncOrStop(context)
                    OverlayService.applyNow()
                } else {
                    islandEnabled = prefs.islandEnabled()
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                alertHot = false
                alertCharge = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    WakanaGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.overlay_settings_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("overlay_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color(0xAA0C0F14),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Dynamic Island (iPhone 18 Pro Max Style)
                val detectedAlignLabel = when (detectedCutoutAlign) {
                    1 -> "Kiri"
                    3 -> "Kanan"
                    else -> "Tengah"
                }
                val effectiveAlign = if (islandAlign == 0) detectedCutoutAlign else islandAlign
                val cameraCenterRatio = when (effectiveAlign) {
                    1 -> if (islandAlign == 0) detectedCutoutRatio.coerceIn(0.08f, 0.35f) else 0.16f
                    3 -> if (islandAlign == 0) detectedCutoutRatio.coerceIn(0.65f, 0.92f) else 0.84f
                    else -> if (islandAlign == 0) detectedCutoutRatio.coerceIn(0.35f, 0.65f) else 0.50f
                }

                WakanaCard {
                    WakanaSectionTitle("Dynamic Island (iPhone 17 / 18 Pro Max)")
                    Spacer(modifier = Modifier.height(6.dp))

                    // Live top bezel & punch-hole preview
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF0A0D12), Color(0xFF040508)),
                                ),
                            )
                            .border(1.dp, WakanaPalette.GlassEdgeBottom, RoundedCornerShape(22.dp)),
                    ) {
                        val previewW = maxWidth
                        val pillScale = (islandScale / 100f).coerceIn(0.65f, 1.5f)
                        val pillW = (84.dp * pillScale).coerceAtMost(previewW - 24.dp)
                        val pillH = (islandHeightDp * 0.82f).coerceIn(18f, 40f).dp
                        val punchSize = 9.dp
                        val punchX = (previewW - punchSize) * cameraCenterRatio
                        val basePillX = (previewW - pillW) * cameraCenterRatio
                        val scaledOffsetX = (islandOffsetX * 0.42f).dp
                        val scaledOffsetY = (6f + (islandOffsetY - 6) * 0.28f).coerceIn(2f, 52f).dp
                        val clampedPillX = (basePillX + scaledOffsetX).coerceIn(8.dp, (previewW - pillW - 8.dp).coerceAtLeast(8.dp))

                        // Subtle detected / chosen front camera guide
                        Box(
                            modifier = Modifier
                                .offset(x = punchX, y = 8.dp)
                                .size(punchSize)
                                .clip(CircleShape)
                                .border(0.8.dp, Color(0x2CA0B0C8), CircleShape),
                        )

                        // Seamless smooth pure-black OLED Dynamic Island capsule
                        Row(
                            modifier = Modifier
                                .offset(x = clampedPillX, y = scaledOffsetY)
                                .size(width = pillW, height = pillH)
                                .clip(CircleShape)
                                .background(Color(0xFF000000))
                                .border(0.5.dp, Color(0x1CFFFFFF), CircleShape)
                                .padding(start = 9.dp, end = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (islandShowFps) {
                                    Text(
                                        text = "120",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = WakanaPalette.Silver,
                                    )
                                }
                                if (islandShowMedia) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.size(width = 2.dp, height = 5.dp).clip(CircleShape).background(Color.White))
                                        Box(Modifier.size(width = 2.dp, height = 9.dp).clip(CircleShape).background(Color.White))
                                        Box(Modifier.size(width = 2.dp, height = 4.dp).clip(CircleShape).background(WakanaPalette.Silver))
                                    }
                                }
                                if (islandShowRecorderDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(Color(DynamicIslandView.recDotColorValue(islandRecDotColor))),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Kamera depan terdeteksi: $detectedAlignLabel · Ketuk Island untuk buka hub",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSwitchRow(
                        title = "Aktifkan Dynamic Island",
                        subtitle = "Otomatis mengikuti kamera depan di Portrait & Horizontal (kiri/kanan), animasi spring hemat RAM, serta logo notif privasi.",
                        checked = islandEnabled,
                        onCheckedChange = { checked ->
                            if (checked && !Perms.canDrawOverlays(context)) {
                                pendingIslandEnable = true
                                Toast.makeText(
                                    context,
                                    "Izinkan tampilan di atas aplikasi lain agar Dynamic Island dapat muncul.",
                                    Toast.LENGTH_LONG,
                                ).show()
                                Perms.launch(context, Perms.overlaySettings(context))
                            } else {
                                if (checked && Build.VERSION.SDK_INT >= 33 && !Perms.notificationsGranted(context)) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                CutoutDetector.detectAndSave(view)
                                detectedCutoutAlign = prefs.islandCutoutAlign()
                                detectedCutoutRatio = prefs.islandCutoutXRatio()
                                islandEnabled = checked
                                prefs.setIslandEnabled(checked)
                                OverlayService.syncOrStop(context)
                                OverlayService.applyNow()
                            }
                        },
                        switchTestTag = "island_enable_switch",
                    )

                    WakanaSliderRow(
                        label = "Panjang tompel",
                        value = islandScale,
                        min = 65,
                        max = 150,
                        unit = "%",
                        onValueChange = {
                            islandScale = it
                            prefs.setIslandScale(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_scale_slider",
                    )
                    WakanaSliderRow(
                        label = "Besar / Tebal tompel",
                        value = islandHeightDp,
                        min = 20,
                        max = 48,
                        unit = "dp",
                        onValueChange = {
                            islandHeightDp = it
                            prefs.setIslandHeightDp(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_height_slider",
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Warna titik indikator rekam (gaya iPhone)",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Oranye", "Kuning", "Merah", "Hijau"),
                        selectedIndex = islandRecDotColor.coerceIn(0, 3),
                        onSelected = { idx ->
                            islandRecDotColor = idx
                            prefs.setIslandRecDotColor(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "island_dot_color",
                    )

                    WakanaHairline()
                    Text(
                        text = "Posisi Portrait (Berdiri)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSegmented(
                        options = listOf("Auto", "Kiri", "Tengah", "Kanan"),
                        selectedIndex = islandAlign.coerceIn(0, 3),
                        onSelected = { idx ->
                            islandAlign = idx
                            prefs.setIslandAlign(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "island_align",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSliderRow(
                        label = "Geser X (Portrait)",
                        value = islandOffsetX,
                        min = -150,
                        max = 150,
                        unit = "dp",
                        onValueChange = {
                            islandOffsetX = it
                            prefs.setIslandOffsetX(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_offset_x_slider",
                    )
                    WakanaSliderRow(
                        label = "Geser Y (Portrait)",
                        value = islandOffsetY,
                        min = -12,
                        max = 140,
                        unit = "dp",
                        onValueChange = {
                            islandOffsetY = it
                            prefs.setIslandOffsetY(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_offset_y_slider",
                    )

                    WakanaHairline()
                    Text(
                        text = "Posisi Horizontal (Landscape)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Terpisah dari Portrait: tompel otomatis tegak di sisi kiri/kanan mengikuti kamera depan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Auto", "Kiri", "Kanan"),
                        selectedIndex = islandLandAlign.coerceIn(0, 2),
                        onSelected = { idx ->
                            islandLandAlign = idx
                            prefs.setIslandLandAlign(idx)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "island_land_align",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSliderRow(
                        label = "Jarak tepi (X)",
                        value = islandLandOffsetX,
                        min = -12,
                        max = 140,
                        unit = "dp",
                        onValueChange = {
                            islandLandOffsetX = it
                            prefs.setIslandLandOffsetX(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_land_offset_x_slider",
                    )
                    WakanaSliderRow(
                        label = "Geser atas/bawah (Y)",
                        value = islandLandOffsetY,
                        min = -180,
                        max = 180,
                        unit = "dp",
                        onValueChange = {
                            islandLandOffsetY = it
                            prefs.setIslandLandOffsetY(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "island_land_offset_y_slider",
                    )
                    WakanaSwitchRow(
                        title = "Tembus sentuhan saat Horizontal (Anti-Senggol)",
                        subtitle = "Saat HP miring (mis. main game), tompel tetap terlihat tetapi sentuhan tembus ke layar.",
                        checked = islandLockInLandscape,
                        onCheckedChange = {
                            islandLockInLandscape = it
                            prefs.setIslandLockInLandscape(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_lock_landscape_switch",
                    )

                    WakanaHairline()
                    WakanaSwitchRow(
                        title = "Titik indikator rekam layar",
                        subtitle = "Statis di kanan saat berdiri, di atas saat horizontal kiri, dan di bawah saat horizontal kanan.",
                        checked = islandShowRecorderDot,
                        onCheckedChange = {
                            islandShowRecorderDot = it
                            prefs.setIslandShowRecorderDot(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_rec_dot_switch",
                    )
                    WakanaSwitchRow(
                        title = "Kontrol musik & visualizer",
                        subtitle = "Gelombang suara & tombol Putar/Jeda/Lanjut langsung dari Island.",
                        checked = islandShowMedia,
                        onCheckedChange = {
                            islandShowMedia = it
                            prefs.setIslandShowMedia(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_media_switch",
                    )
                    WakanaSwitchRow(
                        title = "Logo notifikasi masuk (Mode Privasi)",
                        subtitle = "Hanya menampilkan logo aplikasi tanpa teks atau isi pesan (WhatsApp/chat aman).",
                        checked = islandShowNotif,
                        onCheckedChange = {
                            islandShowNotif = it
                            prefs.setIslandShowNotif(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_notif_switch",
                    )
                    WakanaSwitchRow(
                        title = "Angka FPS di Island",
                        subtitle = "Tampilkan FPS real-time di dalam tompel.",
                        checked = islandShowFps,
                        onCheckedChange = {
                            islandShowFps = it
                            prefs.setIslandShowFps(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "island_fps_switch",
                    )

                    WakanaHairline()
                    WakanaStatusRow(
                        title = "Akses Notifikasi & Media",
                        subtitle = if (notifListenerOk) {
                            "Aktif — kontrol musik & pop-up logo notifikasi tersambung."
                        } else {
                            "Opsional agar Dynamic Island dapat menampilkan lagu aktif dan logo notifikasi masuk."
                        },
                        ready = notifListenerOk,
                        fixLabel = if (notifListenerOk) null else "Izinkan",
                        onFix = if (notifListenerOk) null else {
                            { Perms.launch(context, Perms.notificationListenerSettings()) }
                        },
                        fixTestTag = "island_notif_listener_fix",
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaButton(
                        text = "Reset posisi & ukuran Island",
                        primary = false,
                        onClick = {
                            islandAlign = 0
                            islandScale = 100
                            islandHeightDp = 28
                            islandRecDotColor = 0
                            islandOffsetX = 0
                            islandOffsetY = 6
                            islandLandAlign = 0
                            islandLandOffsetX = 6
                            islandLandOffsetY = 0
                            islandLockInLandscape = false
                            prefs.setIslandAlign(0)
                            prefs.setIslandScale(100)
                            prefs.setIslandHeightDp(28)
                            prefs.setIslandRecDotColor(0)
                            prefs.setIslandOffsetX(0)
                            prefs.setIslandOffsetY(6)
                            prefs.setIslandLandAlign(0)
                            prefs.setIslandLandOffsetX(6)
                            prefs.setIslandLandOffsetY(0)
                            prefs.setIslandLockInLandscape(false)
                            OverlayService.applyNow()
                        },
                        modifier = Modifier.testTag("island_reset_pos_button"),
                    )
                }

                // Live Bubble Preview Card
                WakanaCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val pxSize = with(density) { bubbleSizeDp.dp.roundToPx() }
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    val bubble = FpsBubbleView(ctx).apply {
                                        setState(FpsState.of(FpsState.OK, 120f, "contoh", ""))
                                        setBattery(78, 30f, false)
                                    }
                                    addView(
                                        bubble,
                                        FrameLayout.LayoutParams(pxSize, pxSize, Gravity.CENTER),
                                    )
                                }
                            },
                            update = { container ->
                                val bubble = container.getChildAt(0) as FpsBubbleView
                                bubble.setStyle(bubbleTheme, showFpsNumber, hideNumberWhenUnavailable)
                                bubble.setRing(ringEnabled, tempLimit.toFloat())
                                bubble.alpha = (bubbleOpacity / 100f).coerceIn(0.2f, 1f)
                                bubble.previewAlerts(alertHot, alertCharge)
                                val lp = bubble.layoutParams as FrameLayout.LayoutParams
                                if (lp.width != pxSize) {
                                    lp.width = pxSize
                                    lp.height = pxSize
                                    bubble.layoutParams = lp
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        text = "Pratinjau tampilan. Angka 120 dan ring 78% hanya contoh; bola asli menampilkan FPS terukur dan baterai sebenarnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Tampilan
                WakanaCard {
                    WakanaSectionTitle("Tampilan")
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSliderRow(
                        label = "Ukuran",
                        value = bubbleSizeDp,
                        min = 36,
                        max = 96,
                        unit = "dp",
                        onValueChange = {
                            bubbleSizeDp = it
                            prefs.setBubbleSizeDp(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_size_slider",
                    )
                    WakanaSliderRow(
                        label = "Transparansi",
                        value = bubbleOpacity,
                        min = 30,
                        max = 100,
                        unit = "%",
                        onValueChange = {
                            bubbleOpacity = it
                            prefs.setBubbleOpacity(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_opacity_slider",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Warna bola",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Hitam", "Putih", "Perak"),
                        selectedIndex = bubbleTheme.coerceIn(0, 2),
                        onSelected = {
                            bubbleTheme = it
                            prefs.setBubbleTheme(it)
                            OverlayService.applyNow()
                        },
                        testTagPrefix = "overlay_theme",
                    )
                }

                // Ring Baterai
                WakanaCard {
                    WakanaSectionTitle("Ring baterai")
                    WakanaSwitchRow(
                        title = "Ring baterai di pinggir bola",
                        subtitle = "Panjang ring = sisa baterai. 100-90 pink, 89-80 ungu, 79-50 hijau, 49-25 kuning, 24-0 merah.",
                        checked = ringEnabled,
                        onCheckedChange = {
                            ringEnabled = it
                            prefs.setRingEnabled(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_ring_switch",
                    )
                    WakanaSliderRow(
                        label = "Batas suhu",
                        value = tempLimit,
                        min = 35,
                        max = 50,
                        unit = "°C",
                        onValueChange = {
                            tempLimit = it
                            prefs.setTempLimit(it)
                            OverlayService.applyNow()
                        },
                        sliderTestTag = "overlay_temp_slider",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Suhu baterai mencapai batas: ring berkedip merah 3 kali, jeda 5 detik, diulang sampai suhu turun. Sedang mengisi daya: berkedip biru dengan pola sama. Keduanya bersamaan: biru 3 kali, jeda 5 detik, merah 3 kali, jeda 5 detik, bergantian.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WakanaButton(
                            text = "Uji suhu",
                            primary = false,
                            onClick = {
                                alertHot = true
                                alertCharge = false
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_hot"),
                        )
                        WakanaButton(
                            text = "Uji cas",
                            primary = false,
                            onClick = {
                                alertHot = false
                                alertCharge = true
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_charge"),
                        )
                        WakanaButton(
                            text = "Uji keduanya",
                            primary = false,
                            onClick = {
                                alertHot = true
                                alertCharge = true
                                alertTriggerId++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ring_test_both"),
                        )
                    }
                }

                // Menu Bola
                WakanaCard {
                    WakanaSectionTitle("Menu bola")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ukuran menu",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Kecil", "Sedang", "Besar"),
                        selectedIndex = menuScaleIndex,
                        onSelected = { idx ->
                            menuScaleIndex = idx
                            prefs.setMenuScale(if (idx == 0) 85 else if (idx == 1) 100 else 118)
                        },
                        testTagPrefix = "overlay_menu_scale",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Posisi menu",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Dekat bola", "Sisi layar"),
                        selectedIndex = menuPosition.coerceIn(0, 1),
                        onSelected = { idx ->
                            menuPosition = idx
                            prefs.setMenuPosition(idx)
                        },
                        testTagPrefix = "overlay_menu_pos",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sisi layar (bawaan): menu muncul di sisi yang sama dengan bola. Dekat bola: menu muncul di samping bola. Berlaku saat menu dibuka lagi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    WakanaSliderRow(
                        label = "Tinggi menu",
                        value = menuPortraitY,
                        min = 20,
                        max = 80,
                        unit = "%",
                        onValueChange = {
                            menuPortraitY = it
                            prefs.setMenuPortraitY(it)
                        },
                        sliderTestTag = "overlay_menu_y_slider",
                    )
                    Text(
                        text = "Tinggi menu saat HP berdiri (50% = tengah layar). Saat HP mendatar posisi menu tidak berubah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    WakanaHairline()
                    WakanaSwitchRow(
                        title = "Perlihatkan overlay saat tangkap layar (SS)",
                        subtitle = "Nyala: bola & Dynamic Island tetap terlihat di hasil SS. Mati: sembunyi sebentar saat SS diambil.",
                        checked = showOverlayOnShot,
                        onCheckedChange = {
                            showOverlayOnShot = it
                            prefs.setShowOverlayOnShot(it)
                        },
                        switchTestTag = "overlay_show_on_shot_switch",
                    )
                    WakanaSwitchRow(
                        title = "Perlihatkan overlay saat rekam layar",
                        subtitle = "Nyala: bola & Dynamic Island tetap terlihat saat merekam. Mati: otomatis sembunyi selama perekaman agar hasil video bersih.",
                        checked = showOverlayOnRecord,
                        onCheckedChange = {
                            showOverlayOnRecord = it
                            prefs.setShowOverlayOnRecord(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_show_on_record_switch",
                    )
                }

                // Info Jaringan
                WakanaCard {
                    WakanaSectionTitle("Info jaringan")
                    WakanaSwitchRow(
                        title = "Ping dan kecepatan di halaman Info",
                        subtitle = "Tampil di menu bola, tab Info. Hanya mengukur saat halaman itu terbuka.",
                        checked = netInfoEnabled,
                        onCheckedChange = {
                            netInfoEnabled = it
                            prefs.setNetInfoEnabled(it)
                        },
                        switchTestTag = "overlay_net_info_switch",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Target ping",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("Cloudflare", "Google", "Kustom"),
                        selectedIndex = netTarget,
                        onSelected = {
                            netTarget = it
                            prefs.setNetTarget(it)
                        },
                        testTagPrefix = "overlay_net_target",
                    )
                    if (netTarget == 2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = netHost,
                            onValueChange = { raw ->
                                netHost = raw
                                val trimmed = raw.trim()
                                if (trimmed.isEmpty() || NetMath.parseTarget(trimmed) != null) {
                                    netHostError = ""
                                    prefs.setNetHost(trimmed)
                                } else {
                                    netHostError = "Isi nama host atau alamat IP, boleh dengan :port (contoh server.com:7777)."
                                }
                            },
                            singleLine = true,
                            placeholder = { Text("contoh: 1.1.1.1 atau server.game.com:7777") },
                            isError = netHostError.isNotEmpty(),
                            colors = wakanaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overlay_net_host_input"),
                        )
                        if (netHostError.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = netHostError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Satuan kecepatan",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    WakanaSegmented(
                        options = listOf("MB/s (byte)", "Mbps (bit)"),
                        selectedIndex = netUnit,
                        onSelected = {
                            netUnit = it
                            prefs.setNetUnit(it)
                        },
                        testTagPrefix = "overlay_net_unit",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Ping dihitung dari lama sambungan TCP ke target (bukan ICMP) dan ditampilkan 0 sampai 9999 ms. Tanda strip berarti belum ada jawaban: tidak ada koneksi, atau firewall sedang menyala (aplikasi ini ikut diblokir). Kecepatan adalah total semua aplikasi di HP. 1 MB/s sama dengan 8 Mbps. Izin Internet dipakai aplikasi ini hanya untuk ping.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Gestur Bola
                WakanaCard {
                    WakanaSectionTitle("Gestur bola")
                    WakanaValueRow(
                        title = "Ketuk dua kali",
                        subtitle = null,
                        value = Gestures.nameOf(gestureDouble),
                        onClick = { activeGestureDialog = true },
                        testTag = "overlay_gesture_double_row",
                    )
                    WakanaHairline()
                    WakanaValueRow(
                        title = "Tahan",
                        subtitle = null,
                        value = Gestures.nameOf(gestureLong),
                        onClick = { activeGestureDialog = false },
                        testTag = "overlay_gesture_long_row",
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Jalankan Kembali, Beranda, dan lainnya langsung dari bola tanpa membuka menu. Ketuk satu kali tetap membuka menu; bila Ketuk dua kali dipakai, menu terbuka dengan jeda singkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Perilaku
                WakanaCard {
                    WakanaSectionTitle("Perilaku")
                    WakanaSwitchRow(
                        title = "Tempel ke tepi layar",
                        subtitle = "Bola menempel ke sisi terdekat setelah digeser",
                        checked = snapToEdge,
                        onCheckedChange = {
                            snapToEdge = it
                            prefs.setSnapToEdge(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_snap_switch",
                    )
                    WakanaSwitchRow(
                        title = "Tampilkan angka FPS",
                        subtitle = "Matikan bila hanya ingin tombol kosong",
                        checked = showFpsNumber,
                        onCheckedChange = {
                            showFpsNumber = it
                            prefs.setShowFpsNumber(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_show_fps_switch",
                    )
                    WakanaSwitchRow(
                        title = "Sembunyikan angka bila FPS tidak tersedia",
                        subtitle = "Kalau tidak, bola menampilkan tanda strip",
                        checked = hideNumberWhenUnavailable,
                        onCheckedChange = {
                            hideNumberWhenUnavailable = it
                            prefs.setHideNumberWhenUnavailable(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "overlay_hide_unavail_switch",
                    )
                    WakanaSwitchRow(
                        title = "Nyalakan lagi setelah HP restart",
                        subtitle = "Hanya bila bola sedang aktif",
                        checked = restoreOnBoot,
                        onCheckedChange = {
                            restoreOnBoot = it
                            prefs.setRestoreOnBoot(it)
                        },
                        switchTestTag = "overlay_restore_boot_switch",
                    )
                }

                WakanaButton(
                    text = "Reset posisi bola",
                    primary = false,
                    onClick = {
                        prefs.setBubblePos(1f, 0.62f)
                        OverlayService.applyNow()
                    },
                    modifier = Modifier.testTag("overlay_reset_pos_button"),
                )

                if (overlayRunning) {
                    WakanaButton(
                        text = if (overlayHidden) "Tampilkan bola lagi" else "Sembunyikan sementara",
                        primary = false,
                        onClick = {
                            OverlayService.setHiddenFromUi(!OverlayService.isHidden())
                            overlayHidden = OverlayService.isHidden()
                        },
                        modifier = Modifier.testTag("overlay_hide_button"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }

    activeGestureDialog?.let { isDouble ->
        val currentId = if (isDouble) gestureDouble else gestureLong
        val selectedIndex = Gestures.indexOf(currentId)
        WakanaChoiceDialog(
            title = if (isDouble) "Ketuk dua kali" else "Tahan",
            subtitle = null,
            options = Gestures.NAMES.map { ChoiceOption(title = it) },
            selectedIndex = selectedIndex,
            onSelect = { idx ->
                val id = Gestures.IDS[idx]
                if (isDouble) {
                    gestureDouble = id
                    prefs.setGestureDouble(id)
                } else {
                    gestureLong = id
                    prefs.setGestureLong(id)
                }
            },
            onDismiss = { activeGestureDialog = null },
        )
    }
}
