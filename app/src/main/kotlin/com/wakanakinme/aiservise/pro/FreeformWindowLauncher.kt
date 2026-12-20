package com.wakanakinme.aiservise.pro

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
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
 * mode with smart per-app orientation sizing (tall for vertical apps, wide 16:9 for horizontal games)
 * and optional Windows-style floating controls (_, □, ✕, ⇄).
 * Never sets FLAG_ACTIVITY_LAUNCH_ADJACENT so OEMs launch floating pop-ups rather than split screen.
 */
object FreeformWindowLauncher {
    const val WINDOWING_MODE_FULLSCREEN = 1
    const val WINDOWING_MODE_FREEFORM = 5
    const val MAX_MULTI_APPS = 5

    const val MIN_CUSTOM_WIDTH_DP = 120
    const val MIN_CUSTOM_HEIGHT_DP = 140

    val PRESET_LABELS = listOf("Mini", "Kecil", "Sedang", "Besar", "Kustom")
    val ANCHOR_LABELS = listOf("Tengah", "Kiri Atas", "Kanan Atas", "Kiri Bawah", "Kanan Bawah")

    enum class AppOrientation {
        PORTRAIT,
        LANDSCAPE,
    }

    data class BoundsSpec(
        val rect: Rect,
        val screenWidthPx: Int,
        val screenHeightPx: Int,
        val widthDp: Int,
        val heightDp: Int,
        val orientation: AppOrientation = AppOrientation.PORTRAIT,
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

    /**
     * Detects whether a target app/game naturally runs in horizontal (landscape) or vertical (portrait).
     * Order: user per-app override -> ActivityInfo.screenOrientation -> ApplicationInfo game category.
     */
    @Suppress("DEPRECATION")
    fun detectAppOrientation(
        ctx: Context,
        packageName: String,
        activityName: String = "",
    ): AppOrientation {
        val prefs = Prefs.get(ctx)
        // Respect explicit per-app manual override (e.g. from the ⇄ button) first
        when (prefs.freeformAppOrientOverride(packageName)) {
            1 -> return AppOrientation.PORTRAIT
            2 -> return AppOrientation.LANDSCAPE
        }
        // Global mandatory horizontal mode for ALL apps
        if (prefs.freeformForceAllHorizontal()) {
            return AppOrientation.LANDSCAPE
        }
        if (!prefs.freeformAutoOrient()) {
            return AppOrientation.PORTRAIT
        }
        val pm = ctx.packageManager
        try {
            val resolvedActivity = if (activityName.isNotBlank()) {
                pm.getActivityInfo(ComponentName(packageName, activityName), 0)
            } else {
                pm.getLaunchIntentForPackage(packageName)?.resolveActivityInfo(pm, 0)
            }
            if (resolvedActivity != null) {
                when (resolvedActivity.screenOrientation) {
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
                    -> return AppOrientation.LANDSCAPE

                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
                    ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT,
                    ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
                    -> return AppOrientation.PORTRAIT
                }
            }
        } catch (_: Throwable) {
        }

        // Fallback for Unity/Unreal/Flutter games that declare UNSPECIFIED/FULL_SENSOR
        return try {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val isGame = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                appInfo.category == ApplicationInfo.CATEGORY_GAME) ||
                ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0)
            if (isGame) AppOrientation.LANDSCAPE else AppOrientation.PORTRAIT
        } catch (_: Throwable) {
            AppOrientation.PORTRAIT
        }
    }

    fun computeBoundsForApp(
        ctx: Context,
        packageName: String,
        activityName: String = "",
    ): BoundsSpec {
        val orient = detectAppOrientation(ctx, packageName, activityName)
        return computeBounds(ctx, orient)
    }

    fun computeBounds(
        ctx: Context,
        targetOrientation: AppOrientation? = null,
    ): BoundsSpec {
        val prefs = Prefs.get(ctx)
        val (screenW, screenH) = readScreenSizePx(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val hostLandscape = screenW > screenH
        val orient = targetOrientation ?: if (prefs.freeformForceAllHorizontal()) {
            AppOrientation.LANDSCAPE
        } else {
            AppOrientation.PORTRAIT
        }

        val marginX = (10f * density).roundToInt()
        val marginTop = (40f * density).roundToInt()
        val marginBottom = (24f * density).roundToInt()
        val maxW = max(140, screenW - marginX * 2)
        val maxH = max(140, screenH - marginTop - marginBottom)

        val (rawW, rawH) = if (prefs.freeformPreset() == 4) {
            (prefs.freeformWidthDp() * density).roundToInt() to
                (prefs.freeformHeightDp() * density).roundToInt()
        } else if (orient == AppOrientation.LANDSCAPE) {
            // Anti-zoom horizontal viewport: wide enough in dp so Android does NOT zoom/clip UI
            // while still leaving clear margins so the app floats cleanly above the screen.
            if (hostLandscape) {
                val targetW = when (prefs.freeformPreset()) {
                    0 -> (screenW * 0.56f).roundToInt()
                    1 -> (screenW * 0.64f).roundToInt()
                    2 -> (screenW * 0.72f).roundToInt()
                    else -> (screenW * 0.80f).roundToInt()
                }.coerceIn((360f * density).roundToInt().coerceAtMost(maxW), maxW)
                val targetH = (targetW / 1.78f).roundToInt()
                    .coerceIn((200f * density).roundToInt().coerceAtMost(maxH), maxH)
                val finalW = min(maxW, (targetH * 1.78f).roundToInt())
                finalW to targetH
            } else {
                // On portrait phone screen: use generous width (86-97%) so app renders complete
                // horizontal UI un-zoomed while leaving 65-78% of the vertical screen free.
                val (targetW, ratio) = when (prefs.freeformPreset()) {
                    0 -> (screenW * 0.86f).roundToInt() to 1.78f
                    1 -> (screenW * 0.94f).roundToInt() to 1.70f
                    2 -> (screenW * 0.96f).roundToInt() to 1.48f
                    else -> (screenW * 0.97f).roundToInt() to 1.32f
                }
                val safeW = targetW.coerceIn((280f * density).roundToInt().coerceAtMost(maxW), maxW)
                val targetH = (safeW / ratio).roundToInt()
                    .coerceIn((168f * density).roundToInt().coerceAtMost(maxH), maxH)
                safeW to targetH
            }
        } else {
            // Vertical app (chat / social / tools): ALWAYS compact tall ratio (~9:15.5)
            val targetW = if (hostLandscape) {
                when (prefs.freeformPreset()) {
                    0 -> (screenW * 0.20f).roundToInt()
                    1 -> (screenW * 0.25f).roundToInt()
                    2 -> (screenW * 0.31f).roundToInt()
                    else -> (screenW * 0.38f).roundToInt()
                }
            } else {
                when (prefs.freeformPreset()) {
                    0 -> (screenW * 0.40f).roundToInt()
                    1 -> (screenW * 0.48f).roundToInt()
                    2 -> (screenW * 0.58f).roundToInt()
                    else -> (screenW * 0.72f).roundToInt()
                }
            }.coerceIn((MIN_CUSTOM_WIDTH_DP * density).roundToInt().coerceAtMost(maxW), maxW)
            val targetH = (targetW * 1.65f).roundToInt()
                .coerceIn((MIN_CUSTOM_HEIGHT_DP * density).roundToInt().coerceAtMost(maxH), maxH)
            val finalW = min(targetW, (targetH / 1.45f).roundToInt()).coerceAtLeast(
                (MIN_CUSTOM_WIDTH_DP * density).roundToInt().coerceAtMost(maxW),
            )
            finalW to targetH
        }

        val minW = min(maxW, (MIN_CUSTOM_WIDTH_DP * density).roundToInt())
        val minH = min(maxH, ((if (orient == AppOrientation.LANDSCAPE) 110 else MIN_CUSTOM_HEIGHT_DP) * density).roundToInt())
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
            orientation = orient,
        )
    }

    /**
     * Computes staggered Samsung-style floating pop-up bounds for launching up to 5 apps at once,
     * preserving each app's natural vertical vs horizontal aspect ratio.
     */
    fun computeDeckBounds(
        ctx: Context,
        index: Int,
        totalCount: Int,
        packageName: String = "",
        activityName: String = "",
    ): BoundsSpec {
        val orient = if (packageName.isNotBlank()) {
            detectAppOrientation(ctx, packageName, activityName)
        } else {
            AppOrientation.PORTRAIT
        }
        if (totalCount <= 1) return computeBounds(ctx, orient)

        val prefs = Prefs.get(ctx)
        val (screenW, screenH) = readScreenSizePx(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val hostLandscape = screenW > screenH

        val marginX = (8f * density).roundToInt()
        val marginTop = (38f * density).roundToInt()
        val marginBottom = (22f * density).roundToInt()
        val maxW = max(130, screenW - marginX * 2)
        val maxH = max(130, screenH - marginTop - marginBottom)

        val scale = when (prefs.freeformPreset()) {
            0 -> 0.80f
            1 -> 0.88f
            2 -> 0.96f
            3 -> 1.0f
            else -> 0.90f
        }
        val base = computeBounds(ctx, orient)
        val w = (base.rect.width() * scale).roundToInt()
            .coerceIn(min(maxW, (110f * density).roundToInt()), maxW)
        val h = if (orient == AppOrientation.LANDSCAPE) {
            (w / 1.78f).roundToInt().coerceIn(min(maxH, (104f * density).roundToInt()), maxH)
        } else if (prefs.freeformPreset() == 4) {
            (base.rect.height() * scale).roundToInt().coerceIn(min(maxH, (130f * density).roundToInt()), maxH)
        } else {
            (w * 1.60f).roundToInt().coerceIn(min(maxH, (140f * density).roundToInt()), maxH)
        }
        val clampedW = if (hostLandscape) w else w.coerceAtMost(maxW)

        val rightEdge = max(marginX, screenW - marginX - clampedW)
        val centerX = ((screenW - clampedW) / 2).coerceIn(marginX, rightEdge)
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

        val rect = Rect(left, top, left + clampedW, top + h)
        return BoundsSpec(
            rect = rect,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            widthDp = (clampedW / density).roundToInt(),
            heightDp = (h / density).roundToInt(),
            orientation = orient,
        )
    }

    private fun buildWindowingOptionsBundle(windowingMode: Int, bounds: Rect?): Bundle {
        val opts = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= 24 && bounds != null) {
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
            m.invoke(opts, windowingMode)
        } catch (t: Throwable) {
            Dbg.d("freeform", "setLaunchWindowingMode reflection skip: $t")
        }
        val bundle = opts.toBundle() ?: Bundle()
        bundle.putInt("android.activity.windowingMode", windowingMode)
        return bundle
    }

    fun buildFreeformOptionsBundle(bounds: Rect): Bundle =
        buildWindowingOptionsBundle(WINDOWING_MODE_FREEFORM, bounds)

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
        val spec = explicitSpec ?: computeBoundsForApp(ctx, packageName, activityName)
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

        val orientText = if (spec.orientation == AppOrientation.LANDSCAPE) "Horizontal" else "Vertikal"
        val bundle = buildFreeformOptionsBundle(spec.rect)
        return try {
            ctx.startActivity(intent, bundle)
            RecentAppsTracker.record(ctx, packageName)
            if (prefs.freeformControlBarEnabled()) {
                FreeformControlBarOverlay.show(ctx, packageName, activityName, label, spec.orientation)
            }
            LaunchOutcome(
                success = true,
                message = "Freeform $orientText · $label (${spec.widthDp}×${spec.heightDp} dp)",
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
                    if (prefs.freeformControlBarEnabled()) {
                        FreeformControlBarOverlay.show(ctx, packageName, activityName, label, spec.orientation)
                    }
                    LaunchOutcome(
                        success = true,
                        message = "Freeform $orientText · $label (${spec.widthDp}×${spec.heightDp} dp)",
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
     * Expands an app straight into standard full-screen windowing mode (used by the □ button).
     */
    fun launchFullscreen(
        ctx: Context,
        packageName: String,
        activityName: String = "",
        label: String = packageName,
    ): Boolean {
        val pm = ctx.packageManager
        val intent = if (activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
            }
        } else {
            pm.getLaunchIntentForPackage(packageName)
        } ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val bundle = buildWindowingOptionsBundle(WINDOWING_MODE_FULLSCREEN, null)
        return try {
            ctx.startActivity(intent, bundle)
            RecentAppsTracker.record(ctx, packageName)
            true
        } catch (_: Throwable) {
            try {
                ctx.startActivity(intent)
                true
            } catch (_: Throwable) {
                false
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
                val spec = computeDeckBounds(ctx, idx, target.size, app.packageName, app.activityName)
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

    /**
     * Tells Android WindowManager (Android 12+) to ignore portrait-only orientation locks
     * while Mode DeX is active so ALL apps open horizontally, and safely restores normal
     * orientation behavior when returning to Mode HP.
     */
    fun applyDexOrientationShellAsync(ctx: Context, forceHorizontal: Boolean) {
        if (!ShizukuManager.hasShellAccess(ctx)) return
        val shouldForce = forceHorizontal && Prefs.get(ctx).freeformForceAllHorizontal()
        Thread({
            val flag = if (shouldForce) "true" else "false"
            ShellCommandRunner.runShell("wm set-ignore-orientation-request $flag", 2500L)
        }, "wk-dex-orient").apply {
            isDaemon = true
            start()
        }
    }

    fun enableFreeformViaShellAsync(ctx: Context, onResult: (Boolean, String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        if (!ShizukuManager.hasShellAccess(ctx)) {
            main.post { onResult(false, "Shizuku / Root belum terhubung. Aktifkan lewat Opsi Pengembang.") }
            return
        }
        Thread({
            val forceHoriz = Prefs.get(ctx).freeformForceAllHorizontal()
            val orientCmd = if (forceHoriz) " && wm set-ignore-orientation-request true" else ""
            val res = ShellCommandRunner.runShell(
                "settings put global enable_freeform_support 1 && settings put global force_resizable_activities 1 && settings put global enable_non_resizable_multi_window 1 && settings put global freeform_window_management 1$orientCmd",
                4500L,
            )
            val ok = res.ok() && res.code == 0
            val msg = if (ok) {
                if (forceHoriz) {
                    "Freeform, anti-zoom resize & wajib horizontal aktif di sistem"
                } else {
                    "Dukungan Freeform & Multi-Window Mengambang aktif di sistem Android"
                }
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
