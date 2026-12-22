package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Persists user-picked gallery images for custom wallpapers, the standard Photo Widget,
 * and the clean borderless Photo Widget inside app-private filesDir using Android's
 * zero-permission Photo Picker.
 */
object CustomImageStore {
    private const val WALLPAPER_FILE = "custom_launcher_wallpaper.jpg"
    private const val WIDGET_PHOTO_FILE = "custom_widget_photo.jpg"
    private const val CLEAN_PHOTO_FILE = "custom_clean_photo.jpg"
    private const val CLEAN_PHOTO_ORIG_FILE = "custom_clean_photo_orig.jpg"
    private const val WALLPAPER_ORIG_FILE = "custom_wallpaper_orig.jpg"

    fun wallpaperFile(ctx: Context): File = File(ctx.filesDir, WALLPAPER_FILE)
    fun wallpaperOrigFile(ctx: Context): File = File(ctx.filesDir, WALLPAPER_ORIG_FILE)
    fun widgetPhotoFile(ctx: Context): File = File(ctx.filesDir, WIDGET_PHOTO_FILE)

    private fun sanitizeKey(key: String): String =
        key.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { "default" }

    fun cleanPhotoFile(ctx: Context, key: String = "default"): File {
        val safe = sanitizeKey(key)
        return if (safe == "default") {
            File(ctx.filesDir, CLEAN_PHOTO_FILE)
        } else {
            File(ctx.filesDir, "custom_clean_photo_$safe.jpg")
        }
    }

    fun cleanPhotoOrigFile(ctx: Context, key: String = "default"): File {
        val safe = sanitizeKey(key)
        return if (safe == "default") {
            File(ctx.filesDir, CLEAN_PHOTO_ORIG_FILE)
        } else {
            File(ctx.filesDir, "custom_clean_photo_orig_$safe.jpg")
        }
    }

    fun hasCustomWallpaper(ctx: Context): Boolean = wallpaperFile(ctx).let { it.exists() && it.length() > 0L }
    fun hasCustomWidgetPhoto(ctx: Context): Boolean = widgetPhotoFile(ctx).let { it.exists() && it.length() > 0L }
    fun hasCustomCleanPhoto(ctx: Context, key: String = "default"): Boolean =
        cleanPhotoFile(ctx, key).let { it.exists() && it.length() > 0L }

    fun deleteCleanPhotoFiles(ctx: Context, key: String) {
        try {
            cleanPhotoFile(ctx, key).delete()
            cleanPhotoOrigFile(ctx, key).delete()
        } catch (_: Throwable) {
        }
    }

    fun saveWallpaperFromUri(ctx: Context, uri: Uri): Boolean =
        decodeDownsampledAndSave(ctx, uri, wallpaperFile(ctx), maxDim = 3200, quality = 98)

    fun saveWidgetPhotoFromUri(ctx: Context, uri: Uri): Boolean =
        decodeDownsampledAndSave(ctx, uri, widgetPhotoFile(ctx), maxDim = 1200, quality = 90)

    fun saveWallpaperBitmap(ctx: Context, bmp: Bitmap, quality: Int = 98): Boolean =
        saveBitmapToFile(bmp, wallpaperFile(ctx), maxDim = 3200, quality = quality)

    fun saveWallpaperOrigBitmap(ctx: Context, bmp: Bitmap): Boolean =
        saveBitmapToFile(bmp, wallpaperOrigFile(ctx), maxDim = 4096, quality = 98)

    fun saveCleanPhotoBitmap(
        ctx: Context,
        bmp: Bitmap,
        key: String = "default",
        quality: Int = 92,
    ): Boolean = saveBitmapToFile(bmp, cleanPhotoFile(ctx, key), maxDim = 1600, quality = quality)

    fun saveCleanPhotoOrigBitmap(
        ctx: Context,
        bmp: Bitmap,
        key: String = "default",
    ): Boolean = saveBitmapToFile(bmp, cleanPhotoOrigFile(ctx, key), maxDim = 2048, quality = 90)

    fun loadWallpaperBitmap(ctx: Context): Bitmap? =
        loadFileBitmap(wallpaperFile(ctx), maxDim = 3200)
            ?: loadFileBitmap(wallpaperFile(ctx), maxDim = 2048)

    fun loadWallpaperOrigBitmap(ctx: Context): Bitmap? =
        loadFileBitmap(wallpaperOrigFile(ctx), maxDim = 4096) ?: loadWallpaperBitmap(ctx)

    fun loadWidgetPhotoBitmap(ctx: Context, maxDim: Int = 960): Bitmap? =
        loadFileBitmap(widgetPhotoFile(ctx), maxDim = maxDim)

    fun loadCleanPhotoBitmap(
        ctx: Context,
        key: String = "default",
        maxDim: Int = 1400,
    ): Bitmap? = loadFileBitmap(cleanPhotoFile(ctx, key), maxDim = maxDim)

    fun loadCleanPhotoOrigBitmap(
        ctx: Context,
        key: String = "default",
    ): Bitmap? = loadFileBitmap(cleanPhotoOrigFile(ctx, key), maxDim = 2048)
        ?: loadCleanPhotoBitmap(ctx, key, 1800)

    /**
     * Loads a software Bitmap from a Photo Picker URI, respecting EXIF orientation on API 28+.
     */
    fun loadRawBitmapFromUri(ctx: Context, uri: Uri, maxDim: Int = 4096): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(ctx.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val largest = maxOf(w, h)
                    if (largest > maxDim) {
                        val scale = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sample = 1
                while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Produces the exact cropped bitmap corresponding to the interactive pan/zoom transform
     * inside a crop viewport of width:height = [viewportAspect].
     *
     * @param scale Zoom multiplier >= 1f relative to the base "cover/fit" framing.
     * @param panX Px-normalized horizontal pan fraction relative to viewport width.
     * @param panY Px-normalized vertical pan fraction relative to viewport height.
     */
    fun cropBitmapWithTransform(
        src: Bitmap,
        viewportAspect: Float,
        scale: Float,
        panXNorm: Float,
        panYNorm: Float,
        maxOutDim: Int = 3200,
    ): Bitmap {
        val sw = src.width.toFloat().coerceAtLeast(1f)
        val sh = src.height.toFloat().coerceAtLeast(1f)
        val targetAspect = viewportAspect.coerceIn(0.25f, 4f)
        val srcAspect = sw / sh

        // Base visible region in source pixels when scale == 1 (center-crop cover)
        val baseCropW: Float
        val baseCropH: Float
        if (srcAspect > targetAspect) {
            baseCropH = sh
            baseCropW = sh * targetAspect
        } else {
            baseCropW = sw
            baseCropH = sw / targetAspect
        }

        val safeScale = scale.coerceIn(1f, 6f)
        val cropW = (baseCropW / safeScale).coerceIn(16f, sw)
        val cropH = (baseCropH / safeScale).coerceIn(16f, sh)

        // panXNorm / panYNorm: fraction of viewport width/height moved by user's finger.
        // Moving the image right (+panX) shifts the crop window left (-cropLeft).
        val cx = sw * 0.5f - panXNorm * cropW
        val cy = sh * 0.5f - panYNorm * cropH
        val left = (cx - cropW * 0.5f).coerceIn(0f, sw - cropW).roundToInt()
        val top = (cy - cropH * 0.5f).coerceIn(0f, sh - cropH).roundToInt()
        val cw = cropW.roundToInt().coerceIn(1, src.width - left)
        val ch = cropH.roundToInt().coerceIn(1, src.height - top)

        val cropped = Bitmap.createBitmap(src, left, top, cw, ch)
        val largest = maxOf(cropped.width, cropped.height)
        return if (largest > maxOutDim) {
            val ratio = maxOutDim.toFloat() / largest.toFloat()
            val nw = (cropped.width * ratio).roundToInt().coerceAtLeast(1)
            val nh = (cropped.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(cropped, nw, nh, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }
    }

    private fun saveBitmapToFile(
        bmp: Bitmap,
        dest: File,
        maxDim: Int,
        quality: Int,
    ): Boolean {
        return try {
            val largest = maxOf(bmp.width, bmp.height)
            val toWrite = if (largest > maxDim) {
                val ratio = maxDim.toFloat() / largest.toFloat()
                val nw = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
                val nh = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, nw, nh, true)
            } else {
                bmp
            }
            val safe = min(100, quality.coerceAtLeast(40))
            FileOutputStream(dest).use { out ->
                toWrite.compress(Bitmap.CompressFormat.JPEG, safe, out)
            }
            if (toWrite !== bmp) toWrite.recycle()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun decodeDownsampledAndSave(
        ctx: Context,
        uri: Uri,
        dest: File,
        maxDim: Int,
        quality: Int,
    ): Boolean {
        return try {
            val bmp = loadRawBitmapFromUri(ctx, uri, maxDim = maxDim) ?: return false
            val ok = saveBitmapToFile(bmp, dest, maxDim = maxDim, quality = quality)
            bmp.recycle()
            ok
        } catch (_: Throwable) {
            false
        }
    }

    private fun loadFileBitmap(file: File, maxDim: Int): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }
}
