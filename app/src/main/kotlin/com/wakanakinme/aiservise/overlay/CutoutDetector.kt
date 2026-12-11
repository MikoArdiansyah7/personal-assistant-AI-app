package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.os.Build
import android.view.View
import com.wakanakinme.aiservise.data.Prefs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Inspects top DisplayCutout bounds on Android 9+ so the Dynamic Island automatically
 * follows left, center, or right punch-hole front cameras.
 */
object CutoutDetector {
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
            val cutout = insets.displayCutout
            val dm = ctx.resources.displayMetrics
            val screenW = max(1, view.width.takeIf { it > 0 } ?: dm.widthPixels)
            val screenH = max(1, view.height.takeIf { it > 0 } ?: dm.heightPixels)
            val density = dm.density.coerceAtLeast(1f)
            if (cutout == null || cutout.boundingRects.isEmpty()) {
                val safeTopDp = (cutout?.safeInsetTop ?: 0).let {
                    if (it > 0) max(4, (it / density * 0.25f).roundToInt()) else 6
                }
                prefs.setIslandCutoutAlign(2)
                prefs.setIslandCutoutXRatio(0.5f)
                prefs.setIslandCutoutTopDp(safeTopDp)
                return
            }
            val topCutout = cutout.boundingRects
                .filter { it.top < screenH * 0.18f && it.width() > 0 && it.height() > 0 }
                .minByOrNull { it.top }
                ?: return
            val centerRatio = (topCutout.centerX().toFloat() / screenW.toFloat()).coerceIn(0.05f, 0.95f)
            val align = when {
                centerRatio < 0.36f -> 1 // kiri
                centerRatio > 0.64f -> 3 // kanan
                else -> 2 // tengah
            }
            val topDp = max(3, (topCutout.top / density).roundToInt()).coerceIn(2, 40)
            prefs.setIslandCutoutAlign(align)
            prefs.setIslandCutoutXRatio(centerRatio)
            prefs.setIslandCutoutTopDp(topDp)
        } catch (_: Throwable) {
        }
    }

    fun effectiveAlign(c: Context): Int {
        val prefs = Prefs.get(c)
        val user = prefs.islandAlign()
        return if (user == 0) prefs.islandCutoutAlign() else user
    }
}
