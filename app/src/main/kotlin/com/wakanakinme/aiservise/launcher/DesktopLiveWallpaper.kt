package com.wakanakinme.aiservise.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.DocumentsContract
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max
import kotlin.random.Random

/**
 * Eco-focused folder-based Live Wallpaper engine for Horizontal Desktop Mode.
 *
 * Design goals (RAM / CPU / Battery savings):
 * 1. Zero broad storage permissions: uses Storage Access Framework (`OpenDocumentTree`).
 * 2. Eco image decoding: `inJustDecodeBounds` + `inSampleSize` capped at 1280px (Eco) /
 *    1920px (Balanced), `RGB_565` in Eco mode (50% less RAM than `ARGB_8888`), single active
 *    bitmap with prompt `.recycle()`.
 * 3. Hardware-decoded video playback via native `MediaPlayer` + `TextureView`, permanently
 *    muted (`0f, 0f`) to avoid audio decoder overhead, immediately released on `ON_STOP`.
 * 4. Auto-pause when screen/activity is backgrounded, when a modal/Start Menu covers the
 *    desktop, or when Battery Saver / low battery (<=15% unplugged) is active.
 */
data class DesktopWallpaperMedia(
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
)

data class DesktopWallpaperState(
    val enabled: Boolean,
    val folderUri: String,
    val folderName: String,
    val ecoMode: Int,
    val mediaFilter: Int,
    val intervalSec: Int,
    val shuffle: Boolean,
    val pauseLowPower: Boolean,
    val pauseOnMenu: Boolean,
    val scrimPct: Int,
) {
    companion object {
        fun fromPrefs(prefs: Prefs): DesktopWallpaperState = DesktopWallpaperState(
            enabled = prefs.desktopLiveWpEnabled(),
            folderUri = prefs.desktopLiveWpFolderUri(),
            folderName = prefs.desktopLiveWpFolderName(),
            ecoMode = prefs.desktopLiveWpEcoMode(),
            mediaFilter = prefs.desktopLiveWpMediaFilter(),
            intervalSec = prefs.desktopLiveWpIntervalSec(),
            shuffle = prefs.desktopLiveWpShuffle(),
            pauseLowPower = prefs.desktopLiveWpPauseLowPower(),
            pauseOnMenu = prefs.desktopLiveWpPauseOnMenu(),
            scrimPct = prefs.desktopLiveWpScrimPct(),
        )
    }
}

object DesktopLiveWallpaperScanner {
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp")
    private val VIDEO_EXTS = setOf("mp4", "webm", "mkv", "mov", "3gp")

    fun resolveFolderDisplayName(ctx: Context, treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            ctx.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
            docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder Terpilih" }
        } catch (_: Throwable) {
            treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Folder Terpilih" }
                ?: "Folder Terpilih"
        }
    }

    /**
     * Scans immediate children of a SAF tree folder (capped at [maxItems] to keep RAM bounded).
     * Never loads file contents into memory.
     */
    fun scanFolder(
        ctx: Context,
        treeUriString: String,
        mediaFilter: Int,
        maxItems: Int = 120,
    ): List<DesktopWallpaperMedia> {
        if (treeUriString.isBlank()) return emptyList()
        return try {
            val treeUri = Uri.parse(treeUriString)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            val results = ArrayList<DesktopWallpaperMedia>(32)
            ctx.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && results.size < maxItems) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val isVideo = mime.startsWith("video/") || ext in VIDEO_EXTS
                    val isImage = mime.startsWith("image/") || ext in IMAGE_EXTS
                    if (!isVideo && !isImage) continue
                    when (mediaFilter) {
                        1 -> if (!isImage) continue
                        2 -> if (!isVideo) continue
                    }
                    val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    results.add(DesktopWallpaperMedia(uri = itemUri, name = name, isVideo = isVideo))
                }
            }
            results.sortBy { it.name.lowercase(Locale.ROOT) }
            results
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Decodes a folder image with strict downsampling and optional `RGB_565` config (half RAM).
     */
    fun decodeEcoBitmap(ctx: Context, uri: Uri, ecoMode: Int): Bitmap? {
        val maxDim = if (ecoMode == 0) 1280 else 1920
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while ((bounds.outWidth / sample) > maxDim * 1.35f ||
                (bounds.outHeight / sample) > maxDim * 1.35f
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample.coerceAtLeast(1)
                inPreferredConfig = if (ecoMode == 0) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                @Suppress("DEPRECATION")
                inDither = ecoMode == 0
                inMutable = false
            }
            ctx.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun persistFolderPermission(ctx: Context, uri: Uri) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            ctx.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Throwable) {
        }
    }
}

/**
 * Monitors battery-save / low-battery status with zero polling.
 */
@Composable
fun rememberIsLowPowerDevice(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    fun readLowPower(): Boolean {
        val saverOn = try {
            powerManager?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }
        if (saverOn) return true
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = try {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        } catch (_: Throwable) {
            -1
        }
        val charging = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                bm?.isCharging == true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
        return pct in 1..15 && !charging
    }

    var lowPower by remember { mutableStateOf(readLowPower()) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                lowPower = readLowPower()
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }
    return lowPower
}

/**
 * Wraps [content] in the Desktop Live Wallpaper if enabled and folder has media,
 * otherwise falls back smoothly to [IosLiquidWallpaper].
 */
@Composable
fun DesktopLiveWallpaperHost(
    fallbackPresetIndex: Int,
    fallbackWallpaperVersion: Int,
    config: DesktopWallpaperState,
    pausedByOverlay: Boolean,
    refreshNonce: Int = 0,
    onMediaCountChanged: (Int) -> Unit = {},
    onEcoPauseReasonChanged: (String?) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLowPower = rememberIsLowPowerDevice()

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var mediaItems by remember { mutableStateOf<List<DesktopWallpaperMedia>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(config.enabled, config.folderUri, config.mediaFilter, refreshNonce) {
        if (!config.enabled || config.folderUri.isBlank()) {
            mediaItems = emptyList()
            currentIndex = 0
            onMediaCountChanged(0)
            return@LaunchedEffect
        }
        val scanned = withContext(Dispatchers.IO) {
            DesktopLiveWallpaperScanner.scanFolder(
                ctx = context,
                treeUriString = config.folderUri,
                mediaFilter = config.mediaFilter,
            )
        }
        mediaItems = scanned
        currentIndex = if (scanned.isEmpty()) 0 else currentIndex.coerceIn(0, scanned.lastIndex)
        onMediaCountChanged(scanned.size)
    }

    val pauseReason = when {
        !config.enabled || mediaItems.isEmpty() -> null
        !isResumed -> "Layar latar"
        config.pauseLowPower && isLowPower -> "Hemat Daya Aktif"
        config.pauseOnMenu && pausedByOverlay -> "Menu terbuka"
        else -> null
    }
    LaunchedEffect(pauseReason) {
        onEcoPauseReasonChanged(pauseReason)
    }

    val shouldAnimate = pauseReason == null
    val activeItem = if (config.enabled && mediaItems.isNotEmpty()) {
        mediaItems[currentIndex.coerceIn(0, mediaItems.lastIndex)]
    } else {
        null
    }

    // Helper to pick next index without waking CPU unnecessarily
    fun advanceMedia() {
        val size = mediaItems.size
        if (size <= 1) return
        currentIndex = if (config.shuffle) {
            var next = Random.nextInt(size)
            if (next == currentIndex) next = (next + 1) % size
            next
        } else {
            (currentIndex + 1) % size
        }
    }

    // Slideshow timer ONLY runs when active item is an image, there are >= 2 items, and not paused
    LaunchedEffect(activeItem?.uri, activeItem?.isVideo, mediaItems.size, config.intervalSec, shouldAnimate, config.shuffle) {
        if (activeItem != null && !activeItem.isVideo && mediaItems.size > 1 && shouldAnimate) {
            delay(config.intervalSec.coerceIn(8, 300) * 1000L)
            advanceMedia()
        }
    }

    // Decode ONLY the current image into a single bounded Bitmap and recycle previous when replaced
    var activeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(activeItem?.uri, activeItem?.isVideo, config.ecoMode) {
        if (activeItem == null || activeItem.isVideo) {
            val old = activeBitmap
            activeBitmap = null
            if (old != null && !old.isRecycled) old.recycle()
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            DesktopLiveWallpaperScanner.decodeEcoBitmap(context, activeItem.uri, config.ecoMode)
        }
        val old = activeBitmap
        activeBitmap = decoded
        if (old != null && old != decoded && !old.isRecycled) {
            old.recycle()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val old = activeBitmap
            activeBitmap = null
            if (old != null && !old.isRecycled) old.recycle()
        }
    }

    if (activeItem == null) {
        IosLiquidWallpaper(
            presetIndex = fallbackPresetIndex,
            customWallpaperVersion = fallbackWallpaperVersion,
            content = content,
        )
        return
    }

    val scrimAlpha = (config.scrimPct.coerceIn(0, 70) / 100f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070B)),
    ) {
        if (activeItem.isVideo) {
            // In low-power pause, show calm static scrim without spinning MediaPlayer/codec
            if (isResumed && !(config.pauseLowPower && isLowPower)) {
                EcoVideoWallpaperSurface(
                    videoUri = activeItem.uri,
                    loopSingle = mediaItems.size == 1,
                    isPaused = !shouldAnimate,
                    onVideoCompleted = { advanceMedia() },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                IosLiquidWallpaper(
                    presetIndex = fallbackPresetIndex,
                    customWallpaperVersion = fallbackWallpaperVersion,
                ) {}
            }
        } else {
            val bmp = activeBitmap
            if (bmp != null && !bmp.isRecycled) {
                if (config.ecoMode == 0) {
                    // Eco Extra: instant swap, zero crossfade GPU overdraw
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Crossfade(
                        targetState = bmp,
                        animationSpec = tween(durationMillis = 480),
                        label = "desktopLiveWpFade",
                    ) { frame ->
                        if (!frame.isRecycled) {
                            Image(
                                bitmap = frame.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            } else {
                IosLiquidWallpaper(
                    presetIndex = fallbackPresetIndex,
                    customWallpaperVersion = fallbackWallpaperVersion,
                ) {}
            }
        }

        if (scrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF05070B).copy(alpha = (scrimAlpha + 0.12f).coerceAtMost(0.85f)),
                                Color(0xFF05070B).copy(alpha = scrimAlpha),
                                Color(0xFF030508).copy(alpha = (scrimAlpha + 0.18f).coerceAtMost(0.90f)),
                            ),
                        ),
                    ),
            )
        }

        content()
    }
}

/**
 * Minimal, zero-audio, hardware-decoded looping video background using native [MediaPlayer]
 * inside a [TextureView]. Automatically pauses without releasing on short overlays and
 * fully releases native MediaCodec resources when destroyed or backgrounded.
 */
@Composable
private fun EcoVideoWallpaperSurface(
    videoUri: Uri,
    loopSingle: Boolean,
    isPaused: Boolean,
    onVideoCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }

    fun applyCenterCrop(tv: TextureView, videoW: Int, videoH: Int) {
        if (videoW <= 0 || videoH <= 0 || tv.width <= 0 || tv.height <= 0) return
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        val scale = max(viewW / videoW.toFloat(), viewH / videoH.toFloat())
        val scaledW = videoW * scale
        val scaledH = videoH * scale
        val dx = (viewW - scaledW) / 2f
        val dy = (viewH - scaledH) / 2f
        val matrix = Matrix().apply {
            setScale(scaledW / viewW, scaledH / viewH)
            postTranslate(dx, dy)
        }
        tv.setTransform(matrix)
    }

    fun releasePlayer() {
        val mp = mediaPlayerRef
        mediaPlayerRef = null
        isPrepared = false
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.reset()
                mp.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun startOnSurface(tv: TextureView, surfaceTexture: SurfaceTexture) {
        releasePlayer()
        val surface = Surface(surfaceTexture)
        val mp = MediaPlayer()
        try {
            mp.setSurface(surface)
            mp.setVolume(0f, 0f) // Zero audio decode overhead
            mp.isLooping = loopSingle
            mp.setDataSource(context, videoUri)
            mp.setOnPreparedListener { player ->
                isPrepared = true
                applyCenterCrop(tv, player.videoWidth, player.videoHeight)
                if (!isPaused) {
                    try {
                        player.start()
                    } catch (_: Throwable) {
                    }
                } else {
                    try {
                        player.seekTo(1)
                    } catch (_: Throwable) {
                    }
                }
            }
            mp.setOnVideoSizeChangedListener { _, w, h ->
                applyCenterCrop(tv, w, h)
            }
            mp.setOnCompletionListener {
                if (!loopSingle) onVideoCompleted()
            }
            mp.setOnErrorListener { _, _, _ ->
                if (!loopSingle) onVideoCompleted()
                true
            }
            mp.prepareAsync()
            mediaPlayerRef = mp
        } catch (_: Throwable) {
            try {
                mp.release()
            } catch (_: Throwable) {
            }
            try {
                surface.release()
            } catch (_: Throwable) {
            }
        }
    }

    // Pause / resume existing prepared decoder instantaneously without thrashing RAM
    LaunchedEffect(isPaused, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        try {
            if (isPaused && mp.isPlaying) {
                mp.pause()
            } else if (!isPaused && !mp.isPlaying) {
                mp.start()
            }
        } catch (_: Throwable) {
        }
    }

    // Switch video source when playlist advances
    LaunchedEffect(videoUri, loopSingle, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        val st = tv.surfaceTexture
        if (tv.isAvailable && st != null) {
            startOnSurface(tv, st)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releasePlayer()
            textureViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = true
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        textureViewRef = this@apply
                        startOnSurface(this@apply, st)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        val mp = mediaPlayerRef
                        if (mp != null && isPrepared) {
                            applyCenterCrop(this@apply, mp.videoWidth, mp.videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releasePlayer()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
                textureViewRef = this
            }
        },
    )
}
