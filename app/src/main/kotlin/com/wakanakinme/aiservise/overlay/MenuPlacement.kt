package com.wakanakinme.aiservise.overlay

import kotlin.math.max
import kotlin.math.min

/**
 * Where the menu card goes (top-left of its visible rectangle, in pixels).
 */
object MenuPlacement {
    @JvmStatic
    fun compute(
        screenW: Int,
        screenH: Int,
        bx: Float,
        by: Float,
        bs: Float,
        vw: Float,
        vh: Float,
        topM: Float,
        botM: Float,
        mX: Float,
        gap: Float,
        mode: Int,
        portraitYPct: Int
    ): FloatArray {
        val availH = screenH - topM - botM
        val right = bx + bs / 2f > screenW / 2f
        var x: Float
        var y: Float
        if (mode == 1) {
            x = if (right) screenW - mX - vw else mX
            y = if (screenH >= screenW) {
                topM + max(0f, availH - vh) * (portraitYPct / 100f)
            } else {
                screenH - botM - vh
            }
        } else {
            x = if (right) bx - gap - vw else bx + bs + gap
            y = by + bs / 2f - vh / 2f
        }
        x = max(mX, min(x, screenW - mX - vw))
        y = max(topM, min(y, screenH - botM - vh))
        return floatArrayOf(x, y)
    }
}
