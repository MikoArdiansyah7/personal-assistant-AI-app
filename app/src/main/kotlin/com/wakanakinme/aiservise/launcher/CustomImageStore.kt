package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Persists user-picked gallery images for the optional custom wallpaper and Photo Widgets
 * inside app-private filesDir using Android's zero-permission Photo Picker.
 */
object CustomImageStore {
    private const val WALLPAPER_FILE = "custom_launcher_wallpaper.jpg"
    private const val WIDGET_PHOTO_FILE = "custom_widget_photo.jpg"

    fun wallpaperFile(ctx: Context): File = File(ctx.filesDir, WALLPAPER_FILE)
    fun widgetPhotoFile(ctx: Context): File = File(ctx.filesDir, WIDGET_PHOTO_FILE)

    fun hasCustomWallpaper(ctx: Context): Boolean = wallpaperFile(ctx).let { it.exists() && it.length() > 0L }
    fun hasCustomWidgetPhoto(ctx: Context): Boolean = widgetPhotoFile(ctx).let { it.exists() && it.length() > 0L }

    fun saveWallpaperFromUri(ctx: Context, uri: Uri): Boolean =
        decodeDownsampledAndSave(ctx, uri, wallpaperFile(ctx), maxDim = 1600, quality = 90)

    fun saveWidgetPhotoFromUri(ctx: Context, uri: Uri): Boolean =
        decodeDownsampledAndSave(ctx, uri, widgetPhotoFile(ctx), maxDim = 1200, quality = 90)

    fun loadWallpaperBitmap(ctx: Context): Bitmap? =
        loadFileBitmap(wallpaperFile(ctx), maxDim = 1600)

    fun loadWidgetPhotoBitmap(ctx: Context, maxDim: Int = 960): Bitmap? =
        loadFileBitmap(widgetPhotoFile(ctx), maxDim = maxDim)

    private fun decodeDownsampledAndSave(
        ctx: Context,
        uri: Uri,
        dest: File,
        maxDim: Int,
        quality: Int,
    ): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return false

            val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
                val nw = (bmp.width * ratio).toInt().coerceAtLeast(1)
                val nh = (bmp.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, nw, nh, true).also {
                    if (it !== bmp) bmp.recycle()
                }
            } else {
                bmp
            }

            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            scaled.recycle()
            true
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
