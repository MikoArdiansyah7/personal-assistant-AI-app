package com.wakanakinme.aiservise.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import java.util.function.Consumer
import kotlin.math.roundToInt
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.wakanakinme.aiservise.app.MainActivity
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.theme.WakanaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-screen translucent system-wide Liquid Glass shade activity launched when
 * the user swipes down from the top edge (or taps a quick shortcut) from ANY app.
 * Reuses the exact Full Liquid Glass OriginControlCenterOverlay and OriginLockScreenDialog
 * with live Android 12+ background window blur underneath.
 */
class LiquidShadeActivity : ComponentActivity() {
    companion object {
        const val EXTRA_INITIAL_TAB = "liquid_shade_initial_tab"
        const val EXTRA_OPEN_LOCK_SCREEN = "liquid_shade_open_lock"

        fun launch(
            ctx: Context,
            initialTab: Int = 0,
            openLockScreen: Boolean = false,
        ) {
            try {
                val i = Intent(ctx, LiquidShadeActivity::class.java).apply {
                    putExtra(EXTRA_INITIAL_TAB, initialTab.coerceIn(0, 1))
                    putExtra(EXTRA_OPEN_LOCK_SCREEN, openLockScreen)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION,
                    )
                }
                ctx.startActivity(i)
            } catch (_: Throwable) {
            }
        }
    }

    private var initialTabState by mutableIntStateOf(0)
    private var openLockState by mutableStateOf(false)
    private var visibleState by mutableStateOf(true)
    private var openNonce by mutableIntStateOf(0)
    private var crossWindowBlurEnabled by mutableStateOf(false)
    private var blurEnabledListener: Consumer<Boolean>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val blurPx = (48f * resources.displayMetrics.density).roundToInt().coerceIn(96, 180)
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = blurPx
                }
                window.setBackgroundBlurRadius(blurPx)
                crossWindowBlurEnabled = windowManager.isCrossWindowBlurEnabled
                val listener = Consumer<Boolean> { enabled ->
                    crossWindowBlurEnabled = enabled
                }
                blurEnabledListener = listener
                windowManager.addCrossWindowBlurEnabledListener(listener)
            } catch (_: Throwable) {
                crossWindowBlurEnabled = false
            }
        }
        disableTransitions()
        readExtras(intent)

        setContent {
            WakanaTheme {
                val context = LocalContext.current
                val prefs = remember { Prefs.get(context) }
                val adaptive = remember { OriginAdaptiveColors.forPreset(prefs.launcherWallpaper()) }
                var allApps by remember { mutableStateOf<List<LauncherAppEntry>>(emptyList()) }
                var lockScreenOpen by remember(openNonce) { mutableStateOf(openLockState) }
                var closing by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    allApps = withContext(Dispatchers.Default) {
                        try {
                            IosLauncherManager.loadLaunchableApps(context, IosIconRenderer.STYLE_ORIGIN_OS, 0)
                        } catch (_: Throwable) {
                            emptyList()
                        }
                    }
                }

                LaunchedEffect(closing) {
                    if (closing) {
                        visibleState = false
                        delay(200)
                        finish()
                        disableTransitions()
                    }
                }

                val dismissShade: () -> Unit = {
                    if (!closing) closing = true
                }

                BackHandler {
                    if (lockScreenOpen) {
                        lockScreenOpen = false
                    } else {
                        dismissShade()
                    }
                }

                val runtime = rememberLauncherWidgetRuntimeState(
                    refreshIntervalMs = 2500,
                    needClock = lockScreenOpen,
                    needTelemetry = false,
                    needAtAGlance = false,
                    needWaifu = false,
                    needNetwork = prefs.liquidShowNetSpeed(),
                    needCores = false,
                    needWeather = lockScreenOpen,
                    onOpenWakana = {
                        try {
                            startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Throwable) {
                        }
                        dismissShade()
                    },
                    onPickWidgetPhoto = {},
                    onToast = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
                    adaptiveColors = adaptive,
                    onOpenOriginLockScreen = { lockScreenOpen = true },
                    onOpenControlCenter = { tab ->
                        initialTabState = tab.coerceIn(0, 1)
                        lockScreenOpen = false
                        visibleState = true
                    },
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    OriginControlCenterOverlay(
                        visible = visibleState && !lockScreenOpen,
                        initialTab = initialTabState,
                        adaptive = adaptive,
                        runtime = runtime,
                        allApps = allApps,
                        backdropBlurred = crossWindowBlurEnabled,
                        onOpenLockScreen = { lockScreenOpen = true },
                        onOpenCustomize = {
                            try {
                                startActivity(
                                    Intent(context, MainActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } catch (_: Throwable) {
                            }
                            dismissShade()
                        },
                        onDismiss = dismissShade,
                    )

                    OriginLockScreenDialog(
                        visible = lockScreenOpen,
                        nowMs = runtime.nowMs,
                        adaptive = adaptive,
                        weatherSnap = runtime.weatherSnap,
                        torchOn = runtime.torchOn,
                        onToggleTorch = runtime.onToggleTorch,
                        onUnlock = {
                            lockScreenOpen = false
                            dismissShade()
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    override fun finish() {
        super.finish()
        disableTransitions()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurEnabledListener?.let { listener ->
                try {
                    windowManager.removeCrossWindowBlurEnabledListener(listener)
                } catch (_: Throwable) {
                }
            }
            blurEnabledListener = null
        }
        super.onDestroy()
    }

    private fun readExtras(intent: Intent?) {
        val tab = intent?.getIntExtra(EXTRA_INITIAL_TAB, 0) ?: 0
        val lock = intent?.getBooleanExtra(EXTRA_OPEN_LOCK_SCREEN, false) == true
        initialTabState = tab.coerceIn(0, 1)
        openLockState = lock
        visibleState = true
        openNonce++
    }

    @Suppress("DEPRECATION")
    private fun disableTransitions() {
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            overridePendingTransition(0, 0)
        }
    }
}
