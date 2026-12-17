package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.DisplayCutout
import android.view.Surface
import android.view.View
import android.view.WindowManager
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.data.Prefs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Inspects DisplayCutout bounds and current display rotation across Android 8–17 so the
 * Dynamic Island precisely tracks the physical camera separately for Portrait, Landscape Left,
 * and Landscape Right without cross-overwriting cached camera coordinates.
 */
object CutoutDetector {
    const val EDGE_TOP = 0
    const val EDGE_LEFT = 1
    const val EDGE_RIGHT = 2

    const val MODE_PORTRAIT = 0
    const val MODE_LAND_LEFT = 1   // ROTATION_90 (camera along left edge)
    const val MODE_LAND_RIGHT = 2  // ROTATION_270 (camera along right edge)

    data class IslandAnchor(
        val orientationMode: Int,
        val edge: Int,
        val ratioAlongEdge: Float,
        val baseInsetDp: Int,
    )

    @Suppress("DEPRECATION")
    fun readRotation(ctx: Context, wm: WindowManager?): Int {
        // Prefer DisplayManager.getDisplay(DEFAULT_DISPLAY) because ctx.display throws
        // UnsupportedOperationException on non-visual Service contexts (Android 11+).
        try {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val rot = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            if (rot != null) return rot
        } catch (_: Throwable) {
        }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val rot = ctx.display?.rotation
                if (rot != null) return rot
            } catch (_: Throwable) {
            }
        }
        return try {
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        } catch (_: Throwable) {
            Surface.ROTATION_0
        }
    }

    @Suppress("DEPRECATION")
    fun readDisplayBounds(ctx: Context, wm: WindowManager?): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= 30 && wm != null) {
            try {
                val b = wm.maximumWindowMetrics.bounds
                if (b.width() > 0 && b.height() > 0) {
                    return max(320, b.width()) to max(320, b.height())
                }
            } catch (_: Throwable) {
            }
        }
        try {
            val dispMgr = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val disp = dispMgr?.getDisplay(Display.DEFAULT_DISPLAY)
            if (disp != null) {
                val dm = DisplayMetrics()
                disp.getRealMetrics(dm)
                if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                    return max(320, dm.widthPixels) to max(320, dm.heightPixels)
                }
            }
        } catch (_: Throwable) {
        }
        try {
            val disp = wm?.defaultDisplay
            if (disp != null) {
                val dm = DisplayMetrics()
                disp.getRealMetrics(dm)
                if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                    return max(320, dm.widthPixels) to max(320, dm.heightPixels)
                }
            }
        } catch (_: Throwable) {
        }
        val resDm = ctx.resources.displayMetrics
        return max(320, resDm.widthPixels) to max(320, resDm.heightPixels)
    }

    fun detectOrientationMode(
        ctx: Context,
        wm: WindowManager?,
        screenW: Int,
        screenH: Int,
    ): Int {
        if (screenW <= screenH) return MODE_PORTRAIT
        return when (readRotation(ctx, wm)) {
            Surface.ROTATION_270 -> MODE_LAND_RIGHT
            else -> MODE_LAND_LEFT
        }
    }

    fun detectAndSave(view: View) {
        val ctx = view.context
        val prefs = Prefs.get(ctx)
        if (Build.VERSION.SDK_INT < 28) return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val (fullW, fullH) = readDisplayBounds(ctx, wm)
            val maxCutout = if (Build.VERSION.SDK_INT >= 30 && wm != null) {
                ApiCompat.maxWindowDisplayCutout(wm)
            } else null

            val cutout: DisplayCutout
            val refW: Int
            val refH: Int
            if (maxCutout != null) {
                cutout = maxCutout
                refW = fullW
                refH = fullH
            } else {
                val dispCutout = if (Build.VERSION.SDK_INT >= 29) readDisplayCutoutCompat(ctx, wm) else null
                if (dispCutout != null) {
                    cutout = dispCutout
                    refW = fullW
                    refH = fullH
                } else {
                    // Only accept view.rootWindowInsets?.displayCutout when the view actually
                    // spans the full screen (never freeform/split/small overlay windows).
                    val vc = view.rootWindowInsets?.displayCutout ?: return
                    if (view.width < fullW * 0.9f || view.height < fullH * 0.9f) return
                    cutout = vc
                    refW = fullW
                    refH = fullH
                }
            }

            val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
            val rotation = readRotation(ctx, wm)
            saveCutoutForCurrentRotation(prefs, cutout, refW, refH, density, rotation)
        } catch (_: Throwable) {
        }
    }

    fun resolveAnchorForMode(
        ctx: Context,
        wm: WindowManager,
        screenW: Int,
        screenH: Int,
        targetMode: Int,
    ): IslandAnchor {
        val prefs = Prefs.get(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val rotation = readRotation(ctx, wm)
        val physicalMode = detectOrientationMode(ctx, wm, screenW, screenH)
        val liveCutout = if (Build.VERSION.SDK_INT >= 28) {
            readLiveCutout(ctx, wm)
        } else {
            null
        }

        if (Build.VERSION.SDK_INT >= 28 && liveCutout != null) {
            saveCutoutForCurrentRotation(prefs, liveCutout, screenW, screenH, density, rotation)
        }

        return when (targetMode) {
            MODE_LAND_LEFT -> {
                val userAlign = prefs.islandLeftAlign()
                if (userAlign == 0) {
                    val leftRect = if (Build.VERSION.SDK_INT >= 28 && physicalMode == MODE_LAND_LEFT && liveCutout != null) {
                        liveCutout.boundingRects
                            .filter { it.left < screenW * 0.22f && it.width() > 0 && it.height() > 0 }
                            .minByOrNull { it.left }
                    } else null
                    if (leftRect != null && Build.VERSION.SDK_INT >= 28) {
                        val yRatio = (leftRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
                        val insetDp = max(2, (leftRect.left / density).roundToInt()).coerceIn(2, 40)
                        IslandAnchor(MODE_LAND_LEFT, EDGE_LEFT, yRatio, insetDp)
                    } else {
                        val cachedY = prefs.islandCutoutLeftYRatio()
                        val cachedInset = prefs.islandCutoutLeftInsetDp()
                        val fallbackY = if (cachedY in 0.05f..0.95f) {
                            cachedY
                        } else {
                            (1f - prefs.islandCutoutXRatio()).coerceIn(0.08f, 0.92f)
                        }
                        val fallbackInset = if (cachedInset >= 0) cachedInset else prefs.islandCutoutTopDp()
                        IslandAnchor(MODE_LAND_LEFT, EDGE_LEFT, fallbackY, fallbackInset)
                    }
                } else {
                    val manualY = when (userAlign) {
                        1 -> 0.16f
                        3 -> 0.84f
                        else -> 0.50f
                    }
                    IslandAnchor(MODE_LAND_LEFT, EDGE_LEFT, manualY, 6)
                }
            }
            MODE_LAND_RIGHT -> {
                val userAlign = prefs.islandRightAlign()
                if (userAlign == 0) {
                    val rightRect = if (Build.VERSION.SDK_INT >= 28 && physicalMode == MODE_LAND_RIGHT && liveCutout != null) {
                        liveCutout.boundingRects
                            .filter { it.right > screenW * 0.78f && it.width() > 0 && it.height() > 0 }
                            .maxByOrNull { it.right }
                    } else null
                    if (rightRect != null && Build.VERSION.SDK_INT >= 28) {
                        val yRatio = (rightRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
                        val insetDp = max(2, ((screenW - rightRect.right) / density).roundToInt()).coerceIn(2, 40)
                        IslandAnchor(MODE_LAND_RIGHT, EDGE_RIGHT, yRatio, insetDp)
                    } else {
                        val cachedY = prefs.islandCutoutRightYRatio()
                        val cachedInset = prefs.islandCutoutRightInsetDp()
                        val fallbackY = if (cachedY in 0.05f..0.95f) {
                            cachedY
                        } else {
                            prefs.islandCutoutXRatio().coerceIn(0.08f, 0.92f)
                        }
                        val fallbackInset = if (cachedInset >= 0) cachedInset else prefs.islandCutoutTopDp()
                        IslandAnchor(MODE_LAND_RIGHT, EDGE_RIGHT, fallbackY, fallbackInset)
                    }
                } else {
                    val manualY = when (userAlign) {
                        1 -> 0.16f
                        3 -> 0.84f
                        else -> 0.50f
                    }
                    IslandAnchor(MODE_LAND_RIGHT, EDGE_RIGHT, manualY, 6)
                }
            }
            else -> {
                val userAlign = prefs.islandAlign()
                if (userAlign == 0) {
                    val topRect = if (Build.VERSION.SDK_INT >= 28 && physicalMode == MODE_PORTRAIT && liveCutout != null) {
                        liveCutout.boundingRects
                            .filter { it.top < screenH * 0.18f && it.width() > 0 && it.height() > 0 }
                            .minByOrNull { it.top }
                    } else null
                    if (topRect != null && Build.VERSION.SDK_INT >= 28) {
                        val ratio = (topRect.centerX().toFloat() / screenW.toFloat()).coerceIn(0.05f, 0.95f)
                        val topDp = max(3, (topRect.top / density).roundToInt()).coerceIn(2, 40)
                        IslandAnchor(MODE_PORTRAIT, EDGE_TOP, ratio, topDp)
                    } else {
                        IslandAnchor(
                            orientationMode = MODE_PORTRAIT,
                            edge = EDGE_TOP,
                            ratioAlongEdge = prefs.islandCutoutXRatio(),
                            baseInsetDp = prefs.islandCutoutTopDp(),
                        )
                    }
                } else {
                    val manualRatio = when (userAlign) {
                        1 -> 0.16f
                        3 -> 0.84f
                        else -> 0.50f
                    }
                    IslandAnchor(MODE_PORTRAIT, EDGE_TOP, manualRatio, 6)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun readDisplayCutoutCompat(ctx: Context, wm: WindowManager?): DisplayCutout? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val disp = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: wm?.defaultDisplay
            disp?.let { ApiCompat.displayCutoutCompat(it) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readLiveCutout(ctx: Context, wm: WindowManager): DisplayCutout? {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                ApiCompat.maxWindowDisplayCutout(wm)
            } else if (Build.VERSION.SDK_INT >= 29) {
                readDisplayCutoutCompat(ctx, wm)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun saveCutoutForCurrentRotation(
        prefs: Prefs,
        cutout: DisplayCutout,
        screenW: Int,
        screenH: Int,
        density: Float,
        rotation: Int,
    ) {
        if (Build.VERSION.SDK_INT < 28) return
        val rects = cutout.boundingRects
        if (rects.isEmpty()) return

        if (screenH >= screenW && (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180)) {
            val topRect = rects
                .filter { it.top < screenH * 0.18f && it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.top } ?: return
            val ratio = (topRect.centerX().toFloat() / screenW.toFloat()).coerceIn(0.05f, 0.95f)
            val align = when {
                ratio < 0.36f -> 1
                ratio > 0.64f -> 3
                else -> 2
            }
            val topDp = max(3, (topRect.top / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutAlign(align)
            prefs.setIslandCutoutXRatio(ratio)
            prefs.setIslandCutoutTopDp(topDp)
        } else if (screenW > screenH && rotation == Surface.ROTATION_90) {
            val leftRect = rects
                .filter { it.left < screenW * 0.22f && it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.left } ?: return
            val yRatio = (leftRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
            val insetDp = max(2, (leftRect.left / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutLeftYRatio(yRatio)
            prefs.setIslandCutoutLeftInsetDp(insetDp)
        } else if (screenW > screenH && rotation == Surface.ROTATION_270) {
            val rightRect = rects
                .filter { it.right > screenW * 0.78f && it.width() > 0 && it.height() > 0 }
                .maxByOrNull { it.right } ?: return
            val yRatio = (rightRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
            val insetDp = max(2, ((screenW - rightRect.right) / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutRightYRatio(yRatio)
            prefs.setIslandCutoutRightInsetDp(insetDp)
        }
    }

    fun effectiveAlign(c: Context): Int {
        val prefs = Prefs.get(c)
        val user = prefs.islandAlign()
        return if (user == 0) prefs.islandCutoutAlign() else user
    }
}
