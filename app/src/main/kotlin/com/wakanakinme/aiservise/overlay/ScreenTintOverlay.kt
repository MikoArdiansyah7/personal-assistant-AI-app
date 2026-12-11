package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.wakanakinme.aiservise.core.ApiCompat
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import kotlin.math.roundToInt

/**
 * Non-touchable overlay windows for:
 * 1) Night Shift (warm amber eye-comfort tint) & Extra Dim (reduced white point)
 * 2) Keep Screen Awake (FLAG_KEEP_SCREEN_ON on a 1x1 transparent anchor)
 */
class ScreenTintOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var tintView: View? = null
    private var wakeView: View? = null

    fun sync() {
        val prefs = Prefs.get(ctx)
        val wantNight = prefs.nightShiftEnabled()
        val warmth = prefs.nightShiftWarmth()
        val extraDim = prefs.extraDimLevel()
        val needTint = wantNight || extraDim > 0

        if (needTint) {
            val argb = blendTintColor(wantNight, warmth, extraDim)
            if (tintView == null) {
                val v = View(ctx).apply {
                    isClickable = false
                    isFocusable = false
                    setBackgroundColor(argb)
                }
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    if (Build.VERSION.SDK_INT >= 28) ApiCompat.cutoutShortEdges(this)
                }
                try {
                    wm.addView(v, lp)
                    tintView = v
                } catch (t: Throwable) {
                    Dbg.d("tint", "gagal pasang filter layar: $t")
                }
            } else {
                tintView?.setBackgroundColor(argb)
            }
        } else {
            removeTint()
        }

        val wantWake = prefs.keepAwakeEnabled()
        if (wantWake && wakeView == null) {
            val v = View(ctx).apply {
                isClickable = false
                isFocusable = false
                setBackgroundColor(Color.TRANSPARENT)
            }
            val lp = WindowManager.LayoutParams(
                1,
                1,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            try {
                wm.addView(v, lp)
                wakeView = v
            } catch (_: Throwable) {
            }
        } else if (!wantWake && wakeView != null) {
            removeWake()
        }
    }

    fun destroy() {
        removeTint()
        removeWake()
    }

    private fun removeTint() {
        val v = tintView ?: return
        tintView = null
        try {
            wm.removeView(v)
        } catch (_: Throwable) {
        }
    }

    private fun removeWake() {
        val v = wakeView ?: return
        wakeView = null
        try {
            wm.removeView(v)
        } catch (_: Throwable) {
        }
    }

    private fun blendTintColor(nightOn: Boolean, warmth: Int, dimPct: Int): Int {
        // Combine warm amber Night Shift with neutral black Extra Dim, capped at <= 52% alpha so text stays legible
        val warmAlpha = if (nightOn) (warmth / 100f) * 0.30f else 0f
        val dimAlpha = (dimPct / 100f) * 0.68f
        val totalAlpha = (warmAlpha + dimAlpha - warmAlpha * dimAlpha).coerceIn(0f, 0.54f)
        if (totalAlpha <= 0.005f) return Color.TRANSPARENT

        val warmShare = (warmAlpha / totalAlpha).coerceIn(0f, 1f)
        val r = (255 * warmShare).roundToInt().coerceIn(0, 255)
        val g = (140 * warmShare).roundToInt().coerceIn(0, 255)
        val b = (32 * warmShare).roundToInt().coerceIn(0, 255)
        val a = (totalAlpha * 255f).roundToInt().coerceIn(0, 140)
        return Color.argb(a, r, g, b)
    }

    companion object {
        @Suppress("DEPRECATION")
        private fun overlayType(): Int =
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
    }
}
