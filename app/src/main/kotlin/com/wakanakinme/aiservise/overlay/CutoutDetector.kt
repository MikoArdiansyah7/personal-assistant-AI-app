package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.os.Build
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
 * Dynamic Island follows the physical front camera in Portrait (top) and Landscape (left/right edges).
 */
object CutoutDetector {
    const val EDGE_TOP = 0
    const val EDGE_LEFT = 1
    const val EDGE_RIGHT = 2

    data class IslandAnchor(
        val edge: Int,
        val ratioAlongEdge: Float,
        val baseInsetDp: Int,
    )

    fun detectAndSave(view: View) {
        val ctx = view.context
        val prefs = Prefs.get(ctx)
        if (Build.VERSION.SDK_INT < 28) {
            prefs.setIslandCutoutAlign(2)
            prefs.setIslandCutoutXRatio(0.5f)
            prefs.setIslandCutoutTopDp(6)
            return
        }
        try {
            val insets = view.rootWindowInsets ?: return
            val cutout = insets.displayCutout ?: return
            val dm = ctx.resources.displayMetrics
            val screenW = max(1, view.width.takeIf { it > 0 } ?: dm.widthPixels)
            val screenH = max(1, view.height.takeIf { it > 0 } ?: dm.heightPixels)
            val density = dm.density.coerceAtLeast(1f)
            val rotation = readRotation(ctx, ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            savePortraitCutoutFromRects(prefs, cutout, screenW, screenH, density, rotation)
        } catch (_: Throwable) {
        }
    }

    @Suppress("DEPRECATION")
    fun resolveAnchor(
        ctx: Context,
        wm: WindowManager,
        screenW: Int,
        screenH: Int,
        viewCutout: DisplayCutout? = null,
    ): IslandAnchor {
        val prefs = Prefs.get(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val rotation = readRotation(ctx, wm)
        val liveCutout = if (Build.VERSION.SDK_INT >= 28) {
            readLiveCutout(wm, viewCutout)
        } else {
            null
        }

        if (Build.VERSION.SDK_INT >= 28 && liveCutout != null) {
            savePortraitCutoutFromRects(prefs, liveCutout, screenW, screenH, density, rotation)
        }

        val isLandscape = screenW > screenH
        if (!isLandscape) {
            val userAlign = prefs.islandAlign()
            if (userAlign == 0) {
                val topRect = if (Build.VERSION.SDK_INT >= 28 && liveCutout != null) {
                    liveCutout.boundingRects
                        .filter { it.top < screenH * 0.18f && it.width() > 0 && it.height() > 0 }
                        .minByOrNull { it.top }
                } else null
                if (topRect != null && Build.VERSION.SDK_INT >= 28) {
                    val ratio = (topRect.centerX().toFloat() / screenW.toFloat()).coerceIn(0.05f, 0.95f)
                    val topDp = max(3, (topRect.top / density).roundToInt()).coerceIn(2, 40)
                    return IslandAnchor(EDGE_TOP, ratio, topDp)
                }
                return IslandAnchor(
                    edge = EDGE_TOP,
                    ratioAlongEdge = prefs.islandCutoutXRatio(),
                    baseInsetDp = prefs.islandCutoutTopDp(),
                )
            }
            val manualRatio = when (userAlign) {
                1 -> 0.16f
                3 -> 0.84f
                else -> 0.50f
            }
            return IslandAnchor(EDGE_TOP, manualRatio, 6)
        }

        // Landscape: locate physical camera along LEFT or RIGHT edge
        var detectedEdge = when (rotation) {
            Surface.ROTATION_90 -> EDGE_LEFT
            Surface.ROTATION_270 -> EDGE_RIGHT
            else -> EDGE_LEFT
        }
        val savedPortRatio = prefs.islandCutoutXRatio()
        var detectedYRatio = when (detectedEdge) {
            EDGE_LEFT -> (1f - savedPortRatio).coerceIn(0.08f, 0.92f)
            else -> savedPortRatio.coerceIn(0.08f, 0.92f)
        }
        var detectedInsetDp = prefs.islandCutoutTopDp()

        if (Build.VERSION.SDK_INT >= 28 && liveCutout != null && liveCutout.boundingRects.isNotEmpty()) {
            val leftRect = liveCutout.boundingRects
                .filter { it.left < screenW * 0.22f && it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.left }
            val rightRect = liveCutout.boundingRects
                .filter { it.right > screenW * 0.78f && it.width() > 0 && it.height() > 0 }
                .maxByOrNull { it.right }

            val sideRect = when {
                rotation == Surface.ROTATION_90 && leftRect != null -> {
                    detectedEdge = EDGE_LEFT; leftRect
                }
                rotation == Surface.ROTATION_270 && rightRect != null -> {
                    detectedEdge = EDGE_RIGHT; rightRect
                }
                leftRect != null -> {
                    detectedEdge = EDGE_LEFT; leftRect
                }
                rightRect != null -> {
                    detectedEdge = EDGE_RIGHT; rightRect
                }
                else -> null
            }
            if (sideRect != null) {
                detectedYRatio = (sideRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.06f, 0.94f)
                val rawInsetPx = if (detectedEdge == EDGE_LEFT) sideRect.left else (screenW - sideRect.right)
                detectedInsetDp = max(2, (rawInsetPx / density).roundToInt()).coerceIn(2, 40)
            }
        }

        val landAlign = prefs.islandLandAlign()
        return when (landAlign) {
            1 -> {
                val r = if (detectedEdge == EDGE_LEFT) detectedYRatio else (1f - savedPortRatio).coerceIn(0.08f, 0.92f)
                val ins = if (detectedEdge == EDGE_LEFT) detectedInsetDp else prefs.islandCutoutTopDp()
                IslandAnchor(EDGE_LEFT, r, ins)
            }
            2 -> {
                val r = if (detectedEdge == EDGE_RIGHT) detectedYRatio else savedPortRatio.coerceIn(0.08f, 0.92f)
                val ins = if (detectedEdge == EDGE_RIGHT) detectedInsetDp else prefs.islandCutoutTopDp()
                IslandAnchor(EDGE_RIGHT, r, ins)
            }
            else -> IslandAnchor(detectedEdge, detectedYRatio, detectedInsetDp)
        }
    }

    @Suppress("DEPRECATION")
    private fun readRotation(ctx: Context, wm: WindowManager?): Int {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                ctx.display?.rotation ?: wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            } else {
                wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        } catch (_: Throwable) {
            Surface.ROTATION_0
        }
    }

    @Suppress("DEPRECATION")
    private fun readLiveCutout(wm: WindowManager, viewCutout: DisplayCutout?): DisplayCutout? {
        if (viewCutout != null) return viewCutout
        return try {
            when {
                Build.VERSION.SDK_INT >= 30 -> ApiCompat.maxWindowDisplayCutout(wm)
                Build.VERSION.SDK_INT >= 29 -> wm.defaultDisplay?.let { ApiCompat.displayCutoutCompat(it) }
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun savePortraitCutoutFromRects(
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

        if (screenH >= screenW) {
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
        } else if (rotation == Surface.ROTATION_90) {
            val leftRect = rects
                .filter { it.left < screenW * 0.22f && it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.left } ?: return
            val yRatio = (leftRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
            val portRatio = (1f - yRatio).coerceIn(0.05f, 0.95f)
            val align = when {
                portRatio < 0.36f -> 1
                portRatio > 0.64f -> 3
                else -> 2
            }
            val insetDp = max(3, (leftRect.left / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutAlign(align)
            prefs.setIslandCutoutXRatio(portRatio)
            prefs.setIslandCutoutTopDp(insetDp)
        } else if (rotation == Surface.ROTATION_270) {
            val rightRect = rects
                .filter { it.right > screenW * 0.78f && it.width() > 0 && it.height() > 0 }
                .maxByOrNull { it.right } ?: return
            val yRatio = (rightRect.centerY().toFloat() / screenH.toFloat()).coerceIn(0.05f, 0.95f)
            val align = when {
                yRatio < 0.36f -> 1
                yRatio > 0.64f -> 3
                else -> 2
            }
            val insetDp = max(3, ((screenW - rightRect.right) / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutAlign(align)
            prefs.setIslandCutoutXRatio(yRatio)
            prefs.setIslandCutoutTopDp(insetDp)
        }
    }

    fun effectiveAlign(c: Context): Int {
        val prefs = Prefs.get(c)
        val user = prefs.islandAlign()
        return if (user == 0) prefs.islandCutoutAlign() else user
    }
}
