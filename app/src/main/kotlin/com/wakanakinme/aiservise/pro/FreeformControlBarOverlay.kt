package com.wakanakinme.aiservise.pro

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.launcher.IosLauncherActivity
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight, zero-polling draggable Windows-style control bar for Freeform floating windows.
 *
 * Provides:
 *  - `⇄` Quick flip orientation (Vertikal <-> Horizontal) if an app misreports its ratio
 *  - `_` Minimize (send app to background without closing so games/audio keep running;
 *        collapses bar to a tiny restore chip to pop the window right back)
 *  - `□` / `❐` Fullscreen toggle (expand to full screen or pop back to Freeform)
 *  - `✕` Close (force-stop via Shizuku if available, else killBackgroundProcesses + dismiss)
 */
object FreeformControlBarOverlay {
    private var appCtx: Context? = null
    private var wm: WindowManager? = null
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var mainHandler = Handler(Looper.getMainLooper())

    private var activePkg: String = ""
    private var activeActivity: String = ""
    private var activeLabel: String = ""
    private var activeOrientation: FreeformWindowLauncher.AppOrientation =
        FreeformWindowLauncher.AppOrientation.PORTRAIT
    private var isMinimized: Boolean = false
    private var isFullscreen: Boolean = false

    fun show(
        ctx: Context,
        packageName: String,
        activityName: String,
        label: String,
        orientation: FreeformWindowLauncher.AppOrientation,
    ) {
        val context = ctx.applicationContext
        if (!Perms.canDrawOverlays(context)) return
        mainHandler.post {
            appCtx = context
            if (wm == null) {
                wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            }
            activePkg = packageName
            activeActivity = activityName
            activeLabel = label.ifBlank { packageName }
            activeOrientation = orientation
            isMinimized = false
            isFullscreen = false
            rebuildAndAttach(context)
        }
    }

    fun dismiss() {
        mainHandler.post {
            removeView()
            activePkg = ""
            activeActivity = ""
            activeLabel = ""
            isMinimized = false
            isFullscreen = false
        }
    }

    private fun removeView() {
        val v = rootView
        val manager = wm
        if (v != null && manager != null) {
            try {
                manager.removeView(v)
            } catch (_: Throwable) {
            }
        }
        rootView = null
    }

    private fun dp(ctx: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics).roundToInt()

    private fun roundedBg(fill: Int, stroke: Int, strokePx: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = radiusPx
            if (strokePx > 0) setStroke(strokePx, stroke)
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildAndAttach(ctx: Context) {
        val manager = wm ?: return
        val prevLp = layoutParams
        removeView()

        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(
                fill = if (isMinimized) Color.parseColor("#E6101826") else Color.parseColor("#E00D1118"),
                stroke = if (isMinimized) Color.parseColor("#997FD0FF") else Color.parseColor("#55FFFFFF"),
                strokePx = dp(ctx, 1f).coerceAtLeast(1),
                radiusPx = dp(ctx, 20f).toFloat(),
            )
            setPadding(dp(ctx, 8f), dp(ctx, 2f), dp(ctx, 4f), dp(ctx, 2f))
            elevation = dp(ctx, 8f).toFloat()
        }

        val shortName = activeLabel.let { if (it.length > 10) it.take(9) + "…" else it }

        if (isMinimized) {
            // Compact minimized taskbar chip: tap to restore back to Freeform window, X to dismiss
            val restoreBtn = TextView(ctx).apply {
                text = "▣ $shortName"
                setTextColor(Color.parseColor("#F2F6FF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = dp(ctx, 40f)
                setPadding(dp(ctx, 6f), 0, dp(ctx, 8f), 0)
                contentDescription = "Pulihkan $activeLabel"
                setOnClickListener {
                    isMinimized = false
                    isFullscreen = false
                    FreeformWindowLauncher.launchInFreeform(
                        ctx = ctx,
                        packageName = activePkg,
                        activityName = activeActivity,
                        label = activeLabel,
                        explicitSpec = FreeformWindowLauncher.computeBounds(ctx, activeOrientation),
                    )
                    rebuildAndAttach(ctx)
                }
            }
            bar.addView(restoreBtn)
            bar.addView(
                makeWinBtn(ctx, "✕", Color.parseColor("#FF8A8A"), "Tutup bilah kontrol") {
                    closeTargetApp(ctx)
                },
            )
        } else {
            // Full Windows-style floating control bar: [Title drag] [⇄] [_] [□] [✕]
            val orientTag = if (activeOrientation == FreeformWindowLauncher.AppOrientation.LANDSCAPE) "H" else "V"
            val titleView = TextView(ctx).apply {
                text = "⋮ $shortName ($orientTag)"
                setTextColor(Color.parseColor("#DCE6F5"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL
                minHeight = dp(ctx, 38f)
                setPadding(dp(ctx, 2f), 0, dp(ctx, 6f), 0)
                contentDescription = "Seret bilah kontrol $activeLabel"
            }
            bar.addView(titleView)

            // Quick orientation flip (Vertikal <-> Horizontal)
            bar.addView(
                makeWinBtn(ctx, "⇄", Color.parseColor("#9AD7FF"), "Ubah bentuk Vertikal atau Horizontal") {
                    val nextOrient = if (activeOrientation == FreeformWindowLauncher.AppOrientation.LANDSCAPE) {
                        FreeformWindowLauncher.AppOrientation.PORTRAIT
                    } else {
                        FreeformWindowLauncher.AppOrientation.LANDSCAPE
                    }
                    activeOrientation = nextOrient
                    isFullscreen = false
                    // Save manual preference for this app so next launch remembers it
                    com.wakanakinme.aiservise.data.Prefs.get(ctx).setFreeformAppOrientOverride(
                        activePkg,
                        if (nextOrient == FreeformWindowLauncher.AppOrientation.LANDSCAPE) 2 else 1,
                    )
                    val spec = FreeformWindowLauncher.computeBounds(ctx, nextOrient)
                    FreeformWindowLauncher.launchInFreeform(
                        ctx = ctx,
                        packageName = activePkg,
                        activityName = activeActivity,
                        label = activeLabel,
                        explicitSpec = spec,
                    )
                    Toast.makeText(
                        ctx,
                        if (nextOrient == FreeformWindowLauncher.AppOrientation.LANDSCAPE) {
                            "Horizontal (${spec.widthDp}×${spec.heightDp} dp)"
                        } else {
                            "Vertikal (${spec.widthDp}×${spec.heightDp} dp)"
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                    rebuildAndAttach(ctx)
                },
            )

            // Minimize (_) — keep app running in background
            bar.addView(
                makeWinBtn(ctx, "—", Color.parseColor("#FFFFFF"), "Perkecil dan jalankan di latar belakang") {
                    minimizeToBackground(ctx)
                },
            )

            // Fullscreen / Restore Freeform (□ / ❐)
            bar.addView(
                makeWinBtn(
                    ctx,
                    if (isFullscreen) "❐" else "□",
                    Color.parseColor("#FFFFFF"),
                    if (isFullscreen) "Kembali ke jendela mengambang" else "Perbesar layar penuh",
                ) {
                    if (isFullscreen) {
                        isFullscreen = false
                        FreeformWindowLauncher.launchInFreeform(
                            ctx = ctx,
                            packageName = activePkg,
                            activityName = activeActivity,
                            label = activeLabel,
                            explicitSpec = FreeformWindowLauncher.computeBounds(ctx, activeOrientation),
                        )
                    } else {
                        isFullscreen = true
                        FreeformWindowLauncher.launchFullscreen(
                            ctx = ctx,
                            packageName = activePkg,
                            activityName = activeActivity,
                            label = activeLabel,
                        )
                    }
                    rebuildAndAttach(ctx)
                },
            )

            // Close (✕)
            bar.addView(
                makeWinBtn(ctx, "✕", Color.parseColor("#FF8080"), "Tutup aplikasi") {
                    closeTargetApp(ctx)
                },
            )
        }

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = prevLp ?: WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(ctx, 34f)
        }

        attachDragBehavior(ctx, bar, lp)
        layoutParams = lp
        try {
            manager.addView(bar, lp)
            rootView = bar
        } catch (t: Throwable) {
            Dbg.d("freeform", "controlBar addView failed: $t")
        }
    }

    private fun makeWinBtn(
        ctx: Context,
        glyph: String,
        textColor: Int,
        desc: String,
        onClick: () -> Unit,
    ): TextView = TextView(ctx).apply {
        text = glyph
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minWidth = dp(ctx, 38f)
        minHeight = dp(ctx, 38f)
        background = roundedBg(
            fill = Color.parseColor("#18FFFFFF"),
            stroke = Color.TRANSPARENT,
            strokePx = 0,
            radiusPx = dp(ctx, 14f).toFloat(),
        )
        contentDescription = desc
        setPadding(dp(ctx, 6f), 0, dp(ctx, 6f), 0)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginStart = dp(ctx, 3f)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragBehavior(ctx: Context, view: View, lp: WindowManager.LayoutParams) {
        val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startLpX = 0
        var startLpY = 0
        var dragging = false

        val dragListener = View.OnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startLpX = lp.x
                    startLpY = lp.y
                    dragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        lp.x = startLpX + dx.roundToInt()
                        lp.y = (startLpY + dy.roundToInt()).coerceAtLeast(dp(ctx, 12f))
                        try {
                            wm?.updateViewLayout(view, lp)
                        } catch (_: Throwable) {
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging
                else -> false
            }
        }
        view.setOnTouchListener(dragListener)
        if (view is LinearLayout && view.childCount > 0) {
            view.getChildAt(0).setOnTouchListener(dragListener)
        }
    }

    private fun minimizeToBackground(ctx: Context) {
        isMinimized = true
        isFullscreen = false
        val acc = WakanaAccessibilityService.instance
        if (acc != null) {
            try {
                acc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            } catch (_: Throwable) {
                launchHomeFallback(ctx)
            }
        } else {
            launchHomeFallback(ctx)
        }
        Toast.makeText(ctx, "$activeLabel berjalan di latar belakang · ketuk chip untuk buka lagi", Toast.LENGTH_SHORT).show()
        rebuildAndAttach(ctx)
    }

    private fun launchHomeFallback(ctx: Context) {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(homeIntent)
        } catch (_: Throwable) {
            try {
                val i = Intent(ctx, IosLauncherActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
            } catch (_: Throwable) {
            }
        }
    }

    private fun closeTargetApp(ctx: Context) {
        val pkg = activePkg
        val label = activeLabel
        dismiss()
        if (pkg.isBlank()) return

        // Return to Home first so the closed window isn't left stranded on screen
        val acc = WakanaAccessibilityService.instance
        if (acc != null) {
            try {
                acc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            } catch (_: Throwable) {
                launchHomeFallback(ctx)
            }
        } else {
            launchHomeFallback(ctx)
        }

        if (ShizukuManager.hasShellAccess(ctx)) {
            Thread({
                ShellCommandRunner.runShell("am force-stop $pkg", 3000L)
                mainHandler.post {
                    Toast.makeText(ctx, "$label ditutup", Toast.LENGTH_SHORT).show()
                }
            }, "wk-freeform-close").apply {
                isDaemon = true
                start()
            }
        } else {
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                am?.killBackgroundProcesses(pkg)
            } catch (_: Throwable) {
            }
            Toast.makeText(ctx, "$label ditutup ke latar belakang", Toast.LENGTH_SHORT).show()
        }
    }
}
