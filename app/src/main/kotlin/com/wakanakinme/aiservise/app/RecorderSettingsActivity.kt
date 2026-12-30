package com.wakanakinme.aiservise.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.core.applyPeakRefreshRate
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.record.EncoderProbe
import com.wakanakinme.aiservise.record.RecorderMath
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.record.RecorderText
import com.wakanakinme.aiservise.record.StorageTarget
import com.wakanakinme.aiservise.ui.components.ChoiceOption
import com.wakanakinme.aiservise.ui.components.CustomSizeDialog
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaChoiceDialog
import com.wakanakinme.aiservise.ui.components.WakanaGlassBackground
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.components.WakanaValueRow
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** All screen recorder settings. Changes apply from the next recording. */
class RecorderSettingsActivity : ComponentActivity() {
    private var nativeW = 1080
    private var nativeH = 2400

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        applyPeakRefreshRate()
        readNativeScreenSize()
        setContent {
            WakanaTheme {
                RecorderSettingsScreen(
                    nativeW = nativeW,
                    nativeH = nativeH,
                    onBack = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyPeakRefreshRate()
    }

    @Suppress("DEPRECATION")
    private fun readNativeScreenSize() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.maximumWindowMetrics.bounds
            nativeW = min(bounds.width(), bounds.height())
            nativeH = max(bounds.width(), bounds.height())
        } else {
            val dm = android.util.DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(dm)
            nativeW = min(dm.widthPixels, dm.heightPixels)
            nativeH = max(dm.widthPixels, dm.heightPixels)
        }
    }
}

private enum class RecorderDialogKind {
    SIZE,
    VIDEO_BITRATE,
    CODEC,
    FPS,
    AUDIO_SOURCE,
    AUDIO_BITRATE,
    SAMPLE_RATE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecorderSettingsScreen(
    nativeW: Int,
    nativeH: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var sizeMode by remember { mutableIntStateOf(prefs.recSizeMode()) }
    var sizeShort by remember { mutableIntStateOf(prefs.recSizeShort()) }
    var customW by remember { mutableIntStateOf(prefs.recCustomW()) }
    var customH by remember { mutableIntStateOf(prefs.recCustomH()) }
    var videoKbps by remember { mutableIntStateOf(prefs.recVideoKbps()) }
    var codec by remember { mutableIntStateOf(prefs.recCodec()) }
    var fps by remember { mutableIntStateOf(prefs.recFps()) }
    var cfrGlEnabled by remember { mutableStateOf(prefs.recCfrGlEnabled()) }
    var audioOn by remember { mutableStateOf(prefs.recAudioOn()) }
    var audioSource by remember { mutableIntStateOf(prefs.recAudioSource()) }
    var audioKbps by remember { mutableIntStateOf(prefs.recAudioKbps()) }
    var sampleRate by remember { mutableIntStateOf(prefs.recSampleRate()) }
    var channels by remember { mutableIntStateOf(prefs.recChannels()) }
    var splitOn by remember { mutableStateOf(prefs.recSplitOn()) }
    var splitMb by remember { mutableIntStateOf(prefs.recSplitMb()) }
    var splitText by remember { mutableStateOf(prefs.recSplitMb().toString()) }
    var splitErr by remember { mutableStateOf("") }
    var folderLabel by remember { mutableStateOf(StorageTarget.label(prefs.recFolderUri(), prefs.recFolderLabel())) }
    var lastReport by remember { mutableStateOf(prefs.recLastReport()) }
    var showOverlayOnShot by remember { mutableStateOf(prefs.showOverlayOnShot()) }
    var showOverlayOnRecord by remember { mutableStateOf(prefs.showOverlayOnRecord()) }

    var recRunning by remember { mutableStateOf(RecorderService.running) }
    var recFileCount by remember { mutableIntStateOf(max(1, RecorderService.fileCount)) }
    var tickNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var ignoringBattery by remember { mutableStateOf(Perms.ignoringBattery(context)) }
    var duraSpeed by remember { mutableIntStateOf(Perms.duraSpeedEnabled(context)) }
    val oemDevice = remember { Perms.isTranssionOrMtk(context) }

    var activeDialog by remember { mutableStateOf<RecorderDialogKind?>(null) }
    var showCustomSizeDialog by remember { mutableStateOf(false) }

    val commitSplit: () -> Unit = {
        val v = RecorderMath.splitFromText(splitText, prefs.recSplitMb())
        val changed = RecorderMath.splitStatus(splitText) != RecorderMath.MB_OK
        prefs.setRecSplitMb(v)
        splitMb = v
        if (changed) {
            splitText = v.toString()
            splitErr = ""
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            val label = StorageTarget.labelFor(tree)
            prefs.setRecFolder(tree.toString(), label)
            folderLabel = StorageTarget.label(tree.toString(), label)
        } catch (_: Throwable) {
            Toast.makeText(
                context,
                "Folder ini tidak bisa dipakai tetap. Pilih folder lain.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val listener = Runnable {
            recRunning = RecorderService.running
            recFileCount = max(1, RecorderService.fileCount)
            lastReport = prefs.recLastReport()
        }
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    RecorderService.addListener(listener)
                    listener.run()
                    showOverlayOnShot = prefs.showOverlayOnShot()
                    showOverlayOnRecord = prefs.showOverlayOnRecord()
                    ignoringBattery = Perms.ignoringBattery(context)
                    duraSpeed = Perms.duraSpeedEnabled(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    RecorderService.removeListener(listener)
                    commitSplit()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            RecorderService.removeListener(listener)
            lifecycleOwner.lifecycle.removeObserver(obs)
        }
    }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (true) {
            recRunning = RecorderService.running
            recFileCount = max(1, RecorderService.fileCount)
            tickNow = System.currentTimeMillis()
            delay(1000)
        }
    }

    val resolveSize: (Int, Int, Int, Int) -> RecorderMath.Size = { mode, shortSide, cw, ch ->
        var info = EncoderProbe.probe(codec)
        if (!info.supported) info = EncoderProbe.probe(RecorderMath.CODEC_H264)
        RecorderMath.planSize(
            nativeW, nativeH, mode, shortSide, cw, ch,
            info.alignW, info.alignH, info.minW, info.maxW, info.minH, info.maxH,
        )
    }

    val audioKbpsUsed = RecorderMath.clampAudioKbps(
        RecorderMath.snapSampleRate(sampleRate),
        if (channels == 1) 1 else 2,
        RecorderMath.snapTo(RecorderMath.AUDIO_KBPS, audioKbps),
    )
    val snappedVideoKbps = RecorderMath.snapTo(RecorderMath.VIDEO_KBPS, videoKbps)
    val snappedFps = RecorderMath.snapTo(RecorderMath.FPS_OPTIONS, fps)
    val snappedSampleRate = RecorderMath.snapSampleRate(sampleRate)

    WakanaGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.recorder_settings_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("recorder_back_button"),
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
                // Status Card
                WakanaCard {
                    val supported = RecorderService.supported()
                    val statusLine = when {
                        !supported -> "Butuh Android 10 atau lebih baru"
                        recRunning -> {
                            val elapsed = max(0L, (tickNow - RecorderService.startedAt) / 1000L)
                            String.format(
                                Locale.US,
                                "Merekam · %02d:%02d:%02d · file ke-%d",
                                elapsed / 3600L,
                                (elapsed / 60L) % 60L,
                                elapsed % 60L,
                                recFileCount,
                            )
                        }
                        else -> "Siap merekam"
                    }
                    val applyNote = if (recRunning) {
                        "Perubahan pengaturan berlaku mulai rekaman berikutnya."
                    } else {
                        "Android akan menanyakan izin merekam layar setiap kali mulai. Merekam juga bisa dari tombol Rekam di menu bola (halaman Layar)."
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = applyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    WakanaButton(
                        text = when {
                            !supported -> "Tidak tersedia"
                            recRunning -> "Berhenti merekam"
                            else -> "Mulai merekam"
                        },
                        primary = !recRunning,
                        onClick = {
                            if (!supported) {
                                Toast.makeText(
                                    context,
                                    "Perekam layar butuh Android 10 atau lebih baru",
                                    Toast.LENGTH_LONG,
                                ).show()
                            } else {
                                RecorderService.toggle(context)
                            }
                        },
                        modifier = Modifier.testTag("recorder_start_stop_button"),
                    )
                    val reportMentionsBg = lastReport.contains("latar depan", ignoreCase = true) ||
                        lastReport.contains("foreground", ignoreCase = true) ||
                        lastReport.contains("OEM", ignoreCase = true)
                    if (supported && (!ignoringBattery || duraSpeed == 1 || oemDevice || reportMentionsBg)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val bgHint = buildString {
                            append("Jika rekaman berhenti saat keluar ke Beranda atau pindah aplikasi: ")
                            val tips = ArrayList<String>()
                            if (!ignoringBattery) tips.add("matikan optimasi baterai")
                            if (duraSpeed == 1) tips.add("matikan DuraSpeed / kecualikan aplikasi ini")
                            if (oemDevice) tips.add("aktifkan Mulai Otomatis (Auto-Start) di Phone Master & kunci aplikasi di Terbaru")
                            if (tips.isEmpty()) tips.add("matikan pembatasan latar belakang sistem & kunci aplikasi di Terbaru")
                            append(tips.joinToString(", "))
                            append(".")
                        }
                        Text(
                            text = bgHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!ignoringBattery || duraSpeed == 1) WakanaPalette.Warn else WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WakanaButton(
                            text = "Atur izin latar belakang HP",
                            primary = false,
                            onClick = { Perms.openOemBackgroundSettings(context) },
                            modifier = Modifier.testTag("recorder_oem_bg_button"),
                        )
                    }
                }

                // Video Card
                WakanaCard {
                    WakanaSectionTitle("Video")
                    Spacer(modifier = Modifier.height(4.dp))
                    WakanaValueRow(
                        title = "Ukuran layar",
                        subtitle = "Resolusi video yang direkam",
                        value = when (sizeMode) {
                            RecorderMath.SIZE_NATIVE -> "Asli"
                            RecorderMath.SIZE_CUSTOM -> "Kustom $customW×$customH"
                            else -> "${sizeShort}p"
                        },
                        onClick = { activeDialog = RecorderDialogKind.SIZE },
                        testTag = "recorder_size_row",
                    )
                    WakanaHairline()
                    WakanaValueRow(
                        title = "Bit rata-rata video",
                        subtitle = "Jumlah data video per detik",
                        value = RecorderText.mbps(snappedVideoKbps),
                        onClick = { activeDialog = RecorderDialogKind.VIDEO_BITRATE },
                        testTag = "recorder_bitrate_row",
                    )
                    WakanaHairline()
                    WakanaValueRow(
                        title = "Pengodean video",
                        subtitle = "H.264, MPEG_4_SP, atau H.265 (HEVC)",
                        value = RecorderMath.codecName(codec),
                        onClick = { activeDialog = RecorderDialogKind.CODEC },
                        testTag = "recorder_codec_row",
                    )
                    WakanaHairline()
                    WakanaValueRow(
                        title = "Target frame rate",
                        subtitle = "Batas FPS video. Mode CFR GPU (aktif bawaan) membantu mengunci 60 fps agar stabil di layar 90/120 Hz.",
                        value = "$snappedFps fps",
                        onClick = { activeDialog = RecorderDialogKind.FPS },
                        testTag = "recorder_fps_row",
                    )
                    WakanaHairline()
                    WakanaSwitchRow(
                        title = "Stabilisasi CFR via GPU OpenGL (Disarankan)",
                        subtitle = "Nyala (bawaan): pakai GPU OpenGL agar ritme frame stabil di 60 fps (mencegah turun ke 45–50 fps di layar 120 Hz). Mati: rekam langsung tanpa GL.",
                        checked = cfrGlEnabled,
                        onCheckedChange = {
                            cfrGlEnabled = it
                            prefs.setRecCfrGlEnabled(it)
                        },
                        switchTestTag = "recorder_cfr_gl_switch",
                    )

                    val sz = resolveSize(sizeMode, sizeShort, customW, customH)
                    val info = EncoderProbe.probe(codec)
                    val bps = RecorderMath.bytesPerSecond(snappedVideoKbps, audioOn, audioKbpsUsed)
                    val summaryText = buildString {
                        append("Hasil: ").append(sz).append(" (tegak) · ").append(snappedFps)
                            .append(" fps").append(if (cfrGlEnabled) " (CFR GPU)" else " (Langsung tanpa GL)")
                            .append(" · ").append(RecorderMath.codecName(codec))
                            .append(" · ").append(RecorderText.mbps(snappedVideoKbps))
                        if (!info.supported) {
                            append("\nPerhatian: ").append(RecorderMath.codecName(codec))
                                .append(" tidak didukung HP ini, perekaman akan memakai H.264.")
                        } else {
                            append("\nEncoder: ").append(
                                if (info.hardware) "hardware (hemat daya)" else "software (lebih berat dan hangat)",
                            )
                            if (!info.sizeAndRate(sz.w, sz.h, snappedFps)) {
                                append("\nInfo: tabel encoder melaporkan batas di bawah ").append(snappedFps)
                                    .append(" fps pada ukuran ini; perekaman tetap mencoba ").append(snappedFps)
                                    .append(" fps terlebih dahulu dan hanya menurunkan jika ditolak encoder.")
                            }
                        }
                        append("\nKualitas perkiraan: ").append(
                            RecorderMath.qualityLabel(
                                RecorderMath.qualityTier(snappedVideoKbps, sz.w, sz.h, snappedFps, codec),
                            ),
                        )
                        append(
                            String.format(
                                Locale.US,
                                "\nData: sekitar %.0f MB per menit, %.1f GB per jam (video dan audio; paling besar saat layar sibuk, layar diam jauh lebih kecil).",
                                RecorderMath.mbPerMinute(bps),
                                RecorderMath.gbPerHour(bps),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Tampilan Overlay saat SS & Rekam Layar
                WakanaCard {
                    WakanaSectionTitle("Tampilan overlay")
                    WakanaSwitchRow(
                        title = "Perlihatkan overlay saat rekam layar",
                        subtitle = "Nyala: bola & Dynamic Island tampil saat merekam. Mati: sembunyi otomatis selama merekam agar hasil video bersih.",
                        checked = showOverlayOnRecord,
                        onCheckedChange = {
                            showOverlayOnRecord = it
                            prefs.setShowOverlayOnRecord(it)
                            OverlayService.applyNow()
                        },
                        switchTestTag = "recorder_show_overlay_on_record_switch",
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
                        switchTestTag = "recorder_show_overlay_on_shot_switch",
                    )
                }

                // Audio Card
                WakanaCard {
                    WakanaSectionTitle("Audio")
                    WakanaSwitchRow(
                        title = "Rekam audio",
                        subtitle = "Matikan untuk video tanpa suara (file lebih kecil)",
                        checked = audioOn,
                        onCheckedChange = {
                            audioOn = it
                            prefs.setRecAudioOn(it)
                        },
                        switchTestTag = "recorder_audio_switch",
                    )
                    if (audioOn) {
                        WakanaHairline()
                        WakanaValueRow(
                            title = "Sumber suara",
                            subtitle = "Internal, mikrofon, atau keduanya",
                            value = RecorderText.sourceLabel(
                                if (RecorderService.internalAudioSupported()) audioSource else RecorderMath.SRC_MIC,
                            ),
                            onClick = { activeDialog = RecorderDialogKind.AUDIO_SOURCE },
                            testTag = "recorder_audio_source_row",
                        )
                        WakanaHairline()
                        WakanaValueRow(
                            title = "Bit rata-rata audio",
                            subtitle = "Jumlah data suara per detik",
                            value = "$audioKbpsUsed kbps",
                            onClick = { activeDialog = RecorderDialogKind.AUDIO_BITRATE },
                            testTag = "recorder_audio_bitrate_row",
                        )
                        WakanaHairline()
                        WakanaValueRow(
                            title = "Tingkat sampel audio",
                            subtitle = "Seberapa sering suara dicuplik",
                            value = "$snappedSampleRate Hz",
                            onClick = { activeDialog = RecorderDialogKind.SAMPLE_RATE },
                            testTag = "recorder_sample_rate_row",
                        )
                        WakanaHairline()
                        Text(
                            text = "Saluran audio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WakanaSegmented(
                            options = listOf("Stereo", "Mono"),
                            selectedIndex = if (channels == 1) 1 else 0,
                            onSelected = { idx ->
                                channels = if (idx == 1) 1 else 2
                                prefs.setRecChannels(channels)
                            },
                            testTagPrefix = "recorder_channels",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Stereo menjaga posisi suara kiri dan kanan (arah musuh di game). Mono memakai separuh data suara, cukup untuk suara bicara.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }
                }

                // File Card
                WakanaCard {
                    WakanaSectionTitle("File")
                    WakanaSwitchRow(
                        title = "File baru otomatis",
                        subtitle = "Saat ukuran file mencapai batas, rekaman lanjut ke file baru tanpa berhenti. Bagian yang berisi momen montage tinggal disimpan, sisanya mudah dihapus.",
                        checked = splitOn,
                        onCheckedChange = {
                            splitOn = it
                            prefs.setRecSplitOn(it)
                        },
                        switchTestTag = "recorder_split_switch",
                    )
                    if (splitOn) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Batas ukuran file (MB)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = splitText,
                            onValueChange = { raw ->
                                if (raw.length <= 5) {
                                    splitText = raw
                                    when (RecorderMath.splitStatus(raw)) {
                                        RecorderMath.MB_OK -> {
                                            splitErr = ""
                                            val v = raw.trim().toInt()
                                            splitMb = v
                                            prefs.setRecSplitMb(v)
                                        }
                                        RecorderMath.MB_LOW -> splitErr = "Minimal 100 MB. Nilai di bawah itu tidak dipakai."
                                        RecorderMath.MB_HIGH -> splitErr = "Maksimal 4000 MB. Nilai di atas itu tidak dipakai."
                                        RecorderMath.MB_INVALID -> splitErr = "Isi dengan angka saja."
                                        else -> splitErr = "Isi angka 100 sampai 4000."
                                    }
                                }
                            },
                            singleLine = true,
                            placeholder = { Text("100 - 4000") },
                            isError = splitErr.isNotEmpty(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    commitSplit()
                                    focusManager.clearFocus()
                                },
                            ),
                            colors = wakanaFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { fs ->
                                    if (!fs.isFocused) commitSplit()
                                }
                                .testTag("recorder_split_mb_input"),
                        )
                        if (splitErr.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = splitErr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ketik angka 100 sampai 4000. Tidak boleh kurang dari 100 dan tidak boleh lebih dari 4000 (satu file MP4 maksimal sekitar 4 GB).",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val bps = RecorderMath.bytesPerSecond(snappedVideoKbps, audioOn, audioKbpsUsed)
                        val perFile = RecorderMath.secondsPerFile(RecorderMath.splitBytes(splitMb), bps)
                        Text(
                            text = "Dengan pengaturan sekarang, file baru dimulai kira-kira tiap ${RecorderMath.formatDuration(perFile)} ($splitMb MB). Ukuran file sedikit di bawah batas karena pemotongan harus di titik keyframe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }

                    WakanaHairline()
                    Text(
                        text = "Lokasi penyimpanan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = folderLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WakanaButton(
                            text = "Pilih folder",
                            primary = false,
                            onClick = {
                                try {
                                    folderPickerLauncher.launch(null)
                                } catch (_: Throwable) {
                                    Toast.makeText(
                                        context,
                                        "Pemilih folder tidak tersedia di HP ini",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recorder_pick_folder_button"),
                        )
                        WakanaButton(
                            text = "Kembali ke bawaan",
                            primary = false,
                            onClick = {
                                prefs.setRecFolder("", "")
                                folderLabel = StorageTarget.label("", "")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recorder_reset_folder_button"),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bawaan: Movies/Wakana Kinme, tampil di galeri tanpa izin penyimpanan. Android tidak mengizinkan memilih folder induk seperti Download atau Android/data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }

                // Laporan rekaman terakhir
                WakanaCard {
                    WakanaSectionTitle("Laporan rekaman terakhir")
                    Spacer(modifier = Modifier.height(6.dp))
                    SelectionContainer {
                        Text(
                            text = if (lastReport.isEmpty()) {
                                "Belum ada rekaman. Setelah satu rekaman selesai, ringkasannya muncul di sini: encoder yang dipakai, status suara, peringatan. Salin dan kirim bila ada yang janggal."
                            } else {
                                lastReport
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    WakanaButton(
                        text = "Salin laporan",
                        primary = false,
                        onClick = {
                            val r = prefs.recLastReport()
                            if (r.isEmpty()) {
                                Toast.makeText(context, "Belum ada laporan", Toast.LENGTH_SHORT).show()
                            } else {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Laporan rekaman", r))
                                Toast.makeText(context, "Laporan disalin", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("recorder_copy_report_button"),
                    )
                }

                // Perlu diketahui
                WakanaCard {
                    WakanaSectionTitle("Perlu diketahui")
                    Spacer(modifier = Modifier.height(6.dp))
                    val notes = listOf(
                        "Android menanyakan izin merekam layar setiap kali perekaman dimulai. Itu aturan sistem, tidak bisa dilewati.",
                        "Arah video mengikuti arah layar saat perekaman dimulai. Memutar HP di tengah rekaman membuat gambar punya bidang hitam di tepi.",
                        "Bola melayang dan angka FPS-nya ikut terekam karena berada di atas layar.",
                        "Audio internal tidak bisa merekam aplikasi yang melarang perekaman suaranya (sebagian aplikasi streaming dan panggilan); hasilnya sunyi.",
                        "Bila perekaman terputus mendadak (HP mati atau aplikasi dimatikan paksa), file yang sedang ditulis bisa rusak. File yang sudah selesai aman; ini salah satu alasan memakai file baru otomatis.",
                        "Merekam game 60 fps dengan bit rate tinggi membuat HP lebih hangat dan bisa menurunkan FPS game.",
                        "Android 8 dan 9: perekam layar bekerja, tetapi suara internal tidak ada (hanya mikrofon) dan penyimpanan bawaan butuh izin penyimpanan. Android 14 ke atas: Android bisa menawarkan merekam satu aplikasi saja; pilih seluruh layar agar semuanya terekam.",
                    )
                    notes.forEach { n ->
                        Text(
                            text = "•  $n",
                            style = MaterialTheme.typography.bodySmall,
                            color = WakanaPalette.Mist,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }

    when (activeDialog) {
        RecorderDialogKind.SIZE -> {
            val presets = RecorderMath.presetsFor(nativeW)
            val ops = ArrayList<ChoiceOption>()
            ops.add(
                ChoiceOption(
                    title = "Asli",
                    desc = "${resolveSize(RecorderMath.SIZE_NATIVE, 0, 0, 0)} · sama dengan layar HP, paling tajam dan paling besar",
                ),
            )
            presets.forEach { s ->
                val note = when {
                    s >= 900 -> "sedikit lebih ringan dari asli"
                    s >= 720 -> "tajam dan hemat"
                    s >= 540 -> "hemat, cukup untuk tampilan biasa"
                    s >= 480 -> "kecil, teks mulai buram"
                    else -> "sangat kecil"
                }
                ops.add(
                    ChoiceOption(
                        title = "${s}p",
                        desc = "${resolveSize(RecorderMath.SIZE_PRESET, s, 0, 0)} · $note",
                        badge = if (s == 720) "Disarankan" else null,
                    ),
                )
            }
            ops.add(
                ChoiceOption(
                    title = "Kustom",
                    desc = "Tentukan lebar × tinggi sendiri" + if (sizeMode == RecorderMath.SIZE_CUSTOM) " · sekarang $customW×$customH" else "",
                ),
            )
            val sel = when (sizeMode) {
                RecorderMath.SIZE_NATIVE -> 0
                RecorderMath.SIZE_CUSTOM -> ops.size - 1
                else -> {
                    var idx = 1
                    var best = Int.MAX_VALUE
                    presets.forEachIndexed { i, pVal ->
                        val d = abs(pVal - sizeShort)
                        if (d < best) {
                            best = d
                            idx = i + 1
                        }
                    }
                    if (presets.isEmpty()) 0 else idx
                }
            }
            WakanaChoiceDialog(
                title = "Ukuran layar",
                subtitle = "Makin besar makin tajam, tetapi file makin besar dan HP lebih berat. Ukuran mengikuti arah layar saat mulai merekam (tegak atau mendatar) dan rasio layar tetap terjaga.",
                options = ops,
                selectedIndex = sel,
                onSelect = { i ->
                    when {
                        i == 0 -> {
                            sizeMode = RecorderMath.SIZE_NATIVE
                            prefs.setRecSizeMode(RecorderMath.SIZE_NATIVE)
                        }
                        i == presets.size + 1 -> {
                            showCustomSizeDialog = true
                        }
                        else -> {
                            sizeMode = RecorderMath.SIZE_PRESET
                            sizeShort = presets[i - 1]
                            prefs.setRecSizeMode(RecorderMath.SIZE_PRESET)
                            prefs.setRecSizeShort(sizeShort)
                        }
                    }
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.VIDEO_BITRATE -> {
            val info = EncoderProbe.probe(codec)
            var sel = 0
            val ops = RecorderMath.VIDEO_KBPS.mapIndexed { idx, k ->
                if (k == snappedVideoKbps) sel = idx
                val badge = String.format(Locale.US, "≈ %.0f MB/menit", RecorderMath.mbPerMinute(k * 125L))
                val ok = !info.supported || (k * 1000L in info.minBps..info.maxBps)
                ChoiceOption(
                    title = RecorderText.mbps(k),
                    desc = if (ok) bitrateNote(k) else "Di luar batas encoder HP ini (${info.minBps / 1_000_000} sampai ${info.maxBps / 1_000_000} Mbps).",
                    badge = badge,
                    enabled = ok,
                )
            }
            WakanaChoiceDialog(
                title = "Bit rata-rata video",
                subtitle = "Jumlah data video per detik (Mbps = juta bit per detik). Makin besar makin tajam saat banyak gerakan, tetapi file makin besar dan encoder makin berat. Nilainya rata-rata: bagian layar yang diam memakai jauh lebih sedikit. Angka MB/menit untuk video saja, paling besar saat layar sibuk.",
                options = ops,
                selectedIndex = sel,
                onSelect = { idx ->
                    videoKbps = RecorderMath.VIDEO_KBPS[idx]
                    prefs.setRecVideoKbps(videoKbps)
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.CODEC -> {
            val notes = arrayOf(
                "Pengodean paling umum: diputar di hampir semua HP, TV, laptop, dan aplikasi edit (CapCut, Premiere, DaVinci, dan lainnya). Semua HP modern punya encoder hardware sehingga hemat daya dan panas. Efisiensi sedang: butuh bit rate lebih besar dari HEVC untuk kualitas yang sama.",
                "MPEG-4 Part 2 Simple Profile, pengodean tua era 2000-an. Boros: butuh bit rate sekitar 2 sampai 3 kali H.264 untuk kualitas serupa. Di HP modern biasanya hanya ada encoder software sehingga ukuran terbatas, CPU lebih berat, dan bisa tidak tersedia. Pakai hanya bila perangkat atau aplikasi lama menuntutnya.",
                "Generasi lebih baru: ukuran file sekitar 30 sampai 50 persen lebih kecil pada kualitas yang sama (atau gambar lebih bagus pada bit rate yang sama). Kekurangan: perangkat, pemutar, dan aplikasi edit lama atau sebagian situs tidak bisa memutarnya; encoding lebih berat dan bisa lebih hangat; tidak semua HP mendukung.",
            )
            val ops = (0..2).map { c ->
                val info = EncoderProbe.probe(c)
                val dev = if (!info.supported) {
                    "Tidak didukung HP ini"
                } else if (info.hardware) {
                    "Di HP ini: encoder hardware"
                } else {
                    "Di HP ini: encoder software"
                }
                ChoiceOption(
                    title = RecorderMath.codecName(c),
                    desc = "${notes[c]}\n$dev",
                    badge = if (c == 0) "Disarankan" else null,
                    enabled = info.supported,
                )
            }
            WakanaChoiceDialog(
                title = "Pengodean video",
                subtitle = "Cara video dimampatkan. Pilihan ini menentukan ukuran file, kompatibilitas, dan beban HP.",
                options = ops,
                selectedIndex = codec.coerceIn(0, 2),
                onSelect = { idx ->
                    codec = idx
                    prefs.setRecCodec(idx)
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.FPS -> {
            val notes = arrayOf(
                "Hemat ruang dan daya, tetapi gerakan terlihat patah-patah. Untuk tutorial atau layar yang jarang bergerak.",
                "Gaya film. Cukup halus untuk video biasa.",
                "Standar dan seimbang. Cocok untuk kebanyakan aplikasi dan game santai.",
                "Lebih halus dari 30 fps dengan beban sedang.",
                "Halus untuk game dan scroll cepat. Butuh bit rate lebih tinggi (disarankan 10 Mbps atau lebih di 1080p) dan membuat HP lebih hangat.",
                "Sangat halus; hanya bila encoder mendukung di ukuran yang dipilih. Beban berat.",
                "Setara layar 120 Hz. Sebagian besar encoder tidak sanggup di ukuran besar. Beban sangat berat.",
            )
            val info = EncoderProbe.probe(codec)
            val sz = resolveSize(sizeMode, sizeShort, customW, customH)
            var sel = 0
            val ops = RecorderMath.FPS_OPTIONS.mapIndexed { idx, f ->
                if (f == snappedFps) sel = idx
                val ok = !info.supported || info.sizeAndRate(sz.w, sz.h, f)
                ChoiceOption(
                    title = "$f fps",
                    desc = if (ok) notes[idx] else "Encoder HP ini tidak mendukung $f fps pada ukuran $sz. Perekaman akan menurunkannya otomatis.",
                    badge = if (f == 30) "Disarankan" else null,
                )
            }
            WakanaChoiceDialog(
                title = "Frame rate terkunci (CFR)",
                subtitle = "Video direkam konstan tepat pada FPS pilihan (mis. 30 atau 60 fps): jika game turun di bawah target, frame tetap dipacu halus sesuai FPS pilihan; jika game di atas 60 fps, encoder tetap dikunci agar ringan & mulus.",
                options = ops,
                selectedIndex = sel,
                onSelect = { idx ->
                    fps = RecorderMath.FPS_OPTIONS[idx]
                    prefs.setRecFps(fps)
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.AUDIO_SOURCE -> {
            val internalOk = RecorderService.internalAudioSupported()
            val need = if (internalOk) "" else " (butuh Android 10 ke atas, tidak tersedia di HP ini)"
            val ops = listOf(
                ChoiceOption(
                    title = "Internal",
                    desc = "Suara dari dalam HP (game, musik, video) tanpa suara sekitar. Memakai fitur rekam audio sistem Android 10 ke atas. Aplikasi yang melarang perekaman suaranya (sebagian aplikasi streaming dan panggilan) akan terdengar sunyi. Suara panggilan telepon tidak terekam.$need",
                    badge = if (internalOk) "Disarankan" else null,
                    enabled = internalOk,
                ),
                ChoiceOption(
                    title = "Internal + mikrofon",
                    desc = "Suara HP digabung dengan suaramu lewat mikrofon, cocok untuk komentar saat bermain. Pakai headset: bila suara keluar lewat speaker, mikrofon ikut menangkapnya sehingga suara terdengar dobel atau bergema.$need",
                    enabled = internalOk,
                ),
                ChoiceOption(
                    title = "Mikrofon",
                    desc = "Hanya suara dari mikrofon (suara sekitar dan suaramu).",
                ),
            )
            WakanaChoiceDialog(
                title = "Sumber suara",
                subtitle = "Mikrofon butuh izin mikrofon; Android memintanya saat perekaman dimulai.",
                options = ops,
                selectedIndex = audioSource.coerceIn(0, 2),
                onSelect = { idx ->
                    audioSource = idx
                    prefs.setRecAudioSource(idx)
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.AUDIO_BITRATE -> {
            val notes = arrayOf(
                "Hemat. Suara bicara jelas, musik kurang tajam.",
                "Cukup untuk suara game dan bicara.",
                "Seimbang dan umum dipakai; kualitas baik untuk game dan musik. Pilihan awal.",
                "Sedikit lebih halus dari 128.",
                "Tinggi; musik jernih.",
                "Sangat tinggi; selisih dengan 192 sulit terdengar.",
                "Maksimum AAC. File lebih besar tanpa beda yang terdengar bagi kebanyakan orang.",
            )
            val ch = if (channels == 1) 1 else 2
            val cur = RecorderMath.snapTo(RecorderMath.AUDIO_KBPS, audioKbps)
            var sel = 0
            val ops = RecorderMath.AUDIO_KBPS.mapIndexed { idx, k ->
                if (k == cur) sel = idx
                val clamped = RecorderMath.clampAudioKbps(snappedSampleRate, ch, k)
                ChoiceOption(
                    title = "$k kbps",
                    desc = if (clamped == k) notes[idx] else "Terlalu tinggi untuk $snappedSampleRate Hz ${if (ch == 1) "mono" else "stereo"}; akan dipakai $clamped kbps.",
                    badge = String.format(Locale.US, "≈ %.1f MB/menit", k * 125L * 60.0 / RecorderMath.MIB.toDouble()),
                )
            }
            WakanaChoiceDialog(
                title = "Bit rata-rata audio",
                subtitle = "Jumlah data suara per detik (AAC). Suara memakai jauh lebih sedikit data daripada video.",
                options = ops,
                selectedIndex = sel,
                onSelect = { idx ->
                    audioKbps = RecorderMath.AUDIO_KBPS[idx]
                    prefs.setRecAudioKbps(audioKbps)
                },
                onDismiss = { activeDialog = null },
            )
        }

        RecorderDialogKind.SAMPLE_RATE -> {
            val notes = arrayOf(
                "Kualitas telepon. Frekuensi tinggi hilang; hemat.",
                "Suara bicara lebih jelas; musik agak tumpul.",
                "Cukup untuk sebagian besar suara game.",
                "Standar CD. Musik terdengar penuh.",
                "Standar video dan sama dengan sistem audio Android, jadi tanpa konversi tambahan. Disarankan.",
            )
            var sel = 0
            val ops = RecorderMath.SAMPLE_RATES.mapIndexed { idx, r ->
                if (r == snappedSampleRate) sel = idx
                ChoiceOption(
                    title = "$r Hz",
                    desc = notes[idx],
                    badge = if (r == 48000) "Disarankan" else null,
                )
            }
            WakanaChoiceDialog(
                title = "Tingkat sampel audio",
                subtitle = "Berapa kali suara dicuplik tiap detik. Makin tinggi makin lengkap frekuensi tinggi yang terekam, dengan beban yang hampir sama.",
                options = ops,
                selectedIndex = sel,
                onSelect = { idx ->
                    sampleRate = RecorderMath.SAMPLE_RATES[idx]
                    prefs.setRecSampleRate(sampleRate)
                },
                onDismiss = { activeDialog = null },
            )
        }

        null -> {}
    }

    if (showCustomSizeDialog) {
        CustomSizeDialog(
            initialW = customW,
            initialH = customH,
            onSave = { cw, ch ->
                customW = cw
                customH = ch
                sizeMode = RecorderMath.SIZE_CUSTOM
                prefs.setRecCustom(cw, ch)
                prefs.setRecSizeMode(RecorderMath.SIZE_CUSTOM)
            },
            onDismiss = { showCustomSizeDialog = false },
        )
    }
}

private fun bitrateNote(kbps: Int): String = when (kbps) {
    1000 -> "Paling hemat. Cukup untuk layar yang jarang bergerak (teks, obrolan, tutorial) di ukuran kecil. Game atau gerakan cepat tampak pecah dan buram."
    2000 -> "Hemat. Layar biasa di 480p sampai 540p. Gerakan cepat masih kasar."
    4000 -> "Ringan. Layar aplikasi biasa dan video santai di 720p 30 fps."
    6000 -> "Seimbang dan umum dipakai. 720p 30 sampai 60 fps, atau 1080p 30 fps untuk aplikasi biasa."
    8000 -> "Baik. 1080p 30 fps, atau 720p 60 fps dengan gerakan sedang. Pilihan awal Wakana Kinme."
    10000 -> "Baik untuk game santai di 1080p 30 sampai 60 fps."
    12000 -> "Game bergerak cepat di 1080p 60 fps; detail tekstur masih terjaga."
    16000 -> "Kualitas tinggi untuk game cepat 1080p 60 fps. Enak diedit dan di-zoom."
    20000 -> "Sangat baik. Cocok untuk bahan montage yang akan diedit ulang lalu dikompres lagi."
    24000 -> "Sangat baik. File besar, pastikan penyimpanan cukup."
    32000 -> "Tinggi sekali, untuk arsip atau edit berat. Encoder bekerja keras sehingga HP bisa hangat."
    40000 -> "Hampir tanpa kehilangan detail. File sangat besar dan HP cepat hangat."
    else -> "Maksimum. Hanya perlu bila bahan akan diolah berkali-kali. File sangat besar; tidak semua encoder HP sanggup."
}
