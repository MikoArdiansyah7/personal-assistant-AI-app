package com.wakanakinme.aiservise.pro

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.IosLauncherManager
import com.wakanakinme.aiservise.launcher.LauncherAppEntry
import com.wakanakinme.aiservise.launcher.RecentAppsTracker
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Launches up to 5 installed active apps simultaneously in Android Freeform (floating pop-up window)
 * mode with customizable bounds and staggered placements using ActivityOptions + Intent.
 * Never sets FLAG_ACTIVITY_LAUNCH_ADJACENT so OEMs launch floating pop-ups rather than split screen.
 */
object FreeformWindowLauncher {
    const val WINDOWING_MODE_FREEFORM = 5
    const val MAX_MULTI_APPS = 5

    const val MIN_CUSTOM_WIDTH_DP = 120
    const val MIN_CUSTOM_HEIGHT_DP = 150

    val PRESET_LABELS = listOf("Mini", "Kecil", "Sedang", "Besar", "Kustom")
    val ANCHOR_LABELS = listOf("Tengah", "Kiri Atas", "Kanan Atas", "Kiri Bawah", "Kanan Bawah")

    data class BoundsSpec(
        val rect: Rect,
        val screenWidthPx: Int,
        val screenHeightPx: Int,
        val widthDp: Int,
        val heightDp: Int,
    )

    data class LaunchOutcome(
        val success: Boolean,
        val message: String,
        val bounds: Rect,
    )

    @Suppress("DEPRECATION")
    fun readScreenSizePx(ctx: Context): Pair<Int, Int> {
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            max(1, b.width()) to max(1, b.height())
        } else {
            val dm = android.util.DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(dm)
            max(1, dm.widthPixels) to max(1, dm.heightPixels)
        }
    }

    fun computeBounds(ctx: Context): BoundsSpec {
        val prefs = Prefs.get(ctx)
        val (screenW, screenH) = readScreenSizePx(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val landscape = screenW > screenH

        val marginX = (10f * density).roundToInt()
        val marginTop = (32f * density).roundToInt()
        val marginBottom = (24f * density).roundToInt()
        val maxW = max(140, screenW - marginX * 2)
        val maxH = max(160, screenH - marginTop - marginBottom)
        val minW = min(maxW, (MIN_CUSTOM_WIDTH_DP * density).roundToInt())
        val minH = min(maxH, (MIN_CUSTOM_HEIGHT_DP * density).roundToInt())

        val (rawW, rawH) = when (prefs.freeformPreset()) {
            0 -> if (landscape) {
                (screenW * 0.26f).roundToInt() to (screenH * 0.46f).roundToInt()
            } else {
                (screenW * 0.38f).roundToInt() to (screenH * 0.30f).roundToInt()
            }
            1 -> if (landscape) {
                (screenW * 0.34f).roundToInt() to (screenH * 0.58f).roundToInt()
            } else {
                (screenW * 0.48f).roundToInt() to (screenH * 0.40f).roundToInt()
            }
            2 -> if (landscape) {
                (screenW * 0.44f).roundToInt() to (screenH * 0.70f).roundToInt()
            } else {
                (screenW * 0.60f).roundToInt() to (screenH * 0.50f).roundToInt()
            }
            3 -> if (landscape) {
                (screenW * 0.58f).roundToInt() to (screenH * 0.84f).roundToInt()
            } else {
                (screenW * 0.78f).roundToInt() to (screenH * 0.66f).roundToInt()
            }
            else -> (prefs.freeformWidthDp() * density).roundToInt() to
                (prefs.freeformHeightDp() * density).roundToInt()
        }

        val w = rawW.coerceIn(minW, maxW)
        val h = rawH.coerceIn(minH, maxH)

        val (left, top) = when (prefs.freeformAnchor()) {
            1 -> marginX to marginTop
            2 -> (screenW - marginX - w) to marginTop
            3 -> marginX to (screenH - marginBottom - h)
            4 -> (screenW - marginX - w) to (screenH - marginBottom - h)
            else -> {
                val cx = ((screenW - w) / 2).coerceIn(marginX, max(marginX, screenW - marginX - w))
                val cy = (marginTop + (maxH - h) / 2).coerceIn(marginTop, max(marginTop, screenH - marginBottom - h))
                cx to cy
            }
        }

        val rect = Rect(left, top, left + w, top + h)
        return BoundsSpec(
            rect = rect,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            widthDp = (w / density).roundToInt(),
            heightDp = (h / density).roundToInt(),
        )
    }

    /**
     * Computes staggered Samsung-style floating pop-up bounds for launching up to 5 apps at once.
     */
    fun computeDeckBounds(ctx: Context, index: Int, totalCount: Int): BoundsSpec {
        if (totalCount <= 1) return computeBounds(ctx)

        val prefs = Prefs.get(ctx)
        val (screenW, screenH) = readScreenSizePx(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val landscape = screenW > screenH

        val marginX = (8f * density).roundToInt()
        val marginTop = (30f * density).roundToInt()
        val marginBottom = (22f * density).roundToInt()
        val maxW = max(130, screenW - marginX * 2)
        val maxH = max(150, screenH - marginTop - marginBottom)
        val minW = min(maxW, (110f * density).roundToInt())
        val minH = min(maxH, (140f * density).roundToInt())

        val (rawW, rawH) = when (prefs.freeformPreset()) {
            0 -> if (landscape) {
                (screenW * 0.24f).roundToInt() to (screenH * 0.40f).roundToInt()
            } else {
                (screenW * 0.34f).roundToInt() to (screenH * 0.24f).roundToInt()
            }
            1 -> if (landscape) {
                (screenW * 0.30f).roundToInt() to (screenH * 0.48f).roundToInt()
            } else {
                (screenW * 0.42f).roundToInt() to (screenH * 0.30f).roundToInt()
            }
            2 -> if (landscape) {
                (screenW * 0.38f).roundToInt() to (screenH * 0.58f).roundToInt()
            } else {
                (screenW * 0.52f).roundToInt() to (screenH * 0.36f).roundToInt()
            }
            3 -> if (landscape) {
                (screenW * 0.48f).roundToInt() to (screenH * 0.70f).roundToInt()
            } else {
                (screenW * 0.66f).roundToInt() to (screenH * 0.46f).roundToInt()
            }
            else -> (prefs.freeformWidthDp() * density).roundToInt() to
                (prefs.freeformHeightDp() * density).roundToInt()
        }

        val w = rawW.coerceIn(minW, maxW)
        val h = rawH.coerceIn(minH, maxH)
        val rightEdge = max(marginX, screenW - marginX - w)
        val centerX = ((screenW - w) / 2).coerceIn(marginX, rightEdge)
        val bottomEdge = max(marginTop, screenH - marginBottom - h)
        val midY = (marginTop + (maxH - h) / 2).coerceIn(marginTop, bottomEdge)
        val stepY = (24f * density).roundToInt()

        val (left, top) = when (index % MAX_MULTI_APPS) {
            0 -> marginX to marginTop
            1 -> rightEdge to (marginTop + stepY).coerceAtMost(bottomEdge)
            2 -> centerX to midY
            3 -> marginX to (bottomEdge - stepY).coerceAtLeast(marginTop)
            else -> rightEdge to bottomEdge
        }

        val rect = Rect(left, top, left + w, top + h)
        return BoundsSpec(
            rect = rect,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            widthDp = (w / density).roundToInt(),
            heightDp = (h / density).roundToInt(),
        )
    }

    fun buildFreeformOptionsBundle(bounds: Rect): Bundle {
        val opts = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= 24) {
            opts.setLaunchBounds(bounds)
        }
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                opts.setLaunchDisplayId(Display.DEFAULT_DISPLAY)
            } catch (_: Throwable) {
            }
        }
        try {
            val m = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType,
            )
            m.invoke(opts, WINDOWING_MODE_FREEFORM)
        } catch (t: Throwable) {
            Dbg.d("freeform", "setLaunchWindowingMode reflection skip: $t")
        }
        val bundle = opts.toBundle() ?: Bundle()
        bundle.putInt("android.activity.windowingMode", WINDOWING_MODE_FREEFORM)
        return bundle
    }

    fun launchInFreeform(ctx: Context, entry: LauncherAppEntry): LaunchOutcome {
        return launchInFreeform(ctx, entry.packageName, entry.activityName, entry.label, null)
    }

    fun launchInFreeform(
        ctx: Context,
        packageName: String,
        activityName: String = "",
        label: String = packageName,
        explicitSpec: BoundsSpec? = null,
    ): LaunchOutcome {
        val spec = explicitSpec ?: computeBounds(ctx)
        val pm = ctx.packageManager
        if (!IosLauncherManager.isPackageActiveAndUnfrozen(pm, packageName, activityName.ifBlank { null })) {
            return LaunchOutcome(
                success = false,
                message = "$label sedang dibekukan atau tidak aktif",
                bounds = spec.rect,
            )
        }

        val prefs = Prefs.get(ctx)
        val multiTask = prefs.freeformMultipleTask()
        val intent = if (activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
            }
        } else {
            pm.getLaunchIntentForPackage(packageName)
        } ?: return LaunchOutcome(
            success = false,
            message = "Intent peluncuran $label tidak ditemukan",
            bounds = spec.rect,
        )

        // IMPORTANT: Do NOT set FLAG_ACTIVITY_LAUNCH_ADJACENT, because Android treats it as Split-Screen!
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (multiTask) {
            intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }

        val bundle = buildFreeformOptionsBundle(spec.rect)
        return try {
            ctx.startActivity(intent, bundle)
            RecentAppsTracker.record(ctx, packageName)
            LaunchOutcome(
                success = true,
                message = "Membuka $label dalam mode Freeform (${spec.widthDp}×${spec.heightDp} dp)",
                bounds = spec.rect,
            )
        } catch (t: Throwable) {
            // Retry once cleanly without MULTIPLE_TASK if OEM activity rejects it
            try {
                val fallbackIntent = pm.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (fallbackIntent != null) {
                    ctx.startActivity(fallbackIntent, bundle)
                    RecentAppsTracker.record(ctx, packageName)
                    LaunchOutcome(
                        success = true,
                        message = "Membuka $label dalam mode Freeform (${spec.widthDp}×${spec.heightDp} dp)",
                        bounds = spec.rect,
                    )
                } else {
                    LaunchOutcome(false, "Gagal membuka $label: ${t.message}", spec.rect)
                }
            } catch (t2: Throwable) {
                Dbg.d("freeform", "launchInFreeform gagal: $t2")
                LaunchOutcome(false, "Gagal membuka $label: ${t2.message}", spec.rect)
            }
        }
    }

    /**
     * Launches 1 to 5 apps sequentially into staggered Freeform floating pop-up windows on one screen.
     */
    fun launchDeckInFreeform(
        ctx: Context,
        apps: List<LauncherAppEntry>,
        staggerMs: Long = 220L,
        onComplete: ((launched: Int, total: Int) -> Unit)? = null,
    ) {
        val target = apps.take(MAX_MULTI_APPS)
        if (target.isEmpty()) {
            onComplete?.invoke(0, 0)
            return
        }
        val main = Handler(Looper.getMainLooper())
        var okCount = 0
        target.forEachIndexed { idx, app ->
            val delay = idx * staggerMs
            val fire = Runnable {
                val spec = computeDeckBounds(ctx, idx, target.size)
                val res = launchInFreeform(ctx, app.packageName, app.activityName, app.label, spec)
                if (res.success) okCount++
                if (idx == target.lastIndex) {
                    onComplete?.invoke(okCount, target.size)
                }
            }
            if (delay == 0L) fire.run() else main.postDelayed(fire, delay)
        }
    }

    fun isSystemFreeformEnabled(ctx: Context): Boolean {
        val globalEnabled = try {
            Settings.Global.getInt(ctx.contentResolver, "enable_freeform_support", 0) == 1
        } catch (_: Throwable) {
            false
        }
        val hasFeature = try {
            ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        } catch (_: Throwable) {
            false
        }
        return globalEnabled || hasFeature
    }

    fun enableFreeformViaShellAsync(ctx: Context, onResult: (Boolean, String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        if (!ShizukuManager.hasShellAccess(ctx)) {
            main.post { onResult(false, "Shizuku / Root belum terhubung. Aktifkan lewat Opsi Pengembang.") }
            return
        }
        Thread({
            val res = ShellCommandRunner.runShell(
                "settings put global enable_freeform_support 1 && settings put global force_resizable_activities 1 && settings put global enable_non_resizable_multi_window 1",
                4000L,
            )
            val ok = res.ok() && res.code == 0
            val msg = if (ok) {
                "Dukungan Freeform & Multi-Window Mengambang aktif di sistem Android"
            } else {
                "Gagal mengaktifkan lewat shell (${res.error ?: res.out.ifBlank { "code ${res.code}" }})"
            }
            main.post { onResult(ok, msg) }
        }, "wk-freeform-enable").apply {
            isDaemon = true
            start()
        }
    }

    fun openDeveloperOptions(ctx: Context): Boolean {
        val targets = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in targets) {
            try {
                if (ctx !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                return true
            } catch (_: Throwable) {
            }
        }
        return false
    }
}
