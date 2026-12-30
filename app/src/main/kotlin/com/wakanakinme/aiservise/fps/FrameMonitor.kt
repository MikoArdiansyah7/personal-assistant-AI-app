package com.wakanakinme.aiservise.fps

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import com.wakanakinme.aiservise.access.WakanaAccessibilityService
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/** Measurement loop. Ref-counted: runs only while the overlay or dashboard needs it. */
object FrameMonitor {
    private val LOCK = Any()
    private var refs = 0
    private var alive: AtomicBoolean? = null

    @JvmStatic
    fun acquire(c: Context) {
        synchronized(LOCK) {
            refs++
            if (alive == null) start(c.applicationContext)
        }
    }

    @JvmStatic
    fun release() {
        synchronized(LOCK) {
            if (refs > 0) refs--
            if (refs == 0 && alive != null) {
                alive?.set(false)
                alive = null
                FpsRepository.post(FpsState.of(FpsState.IDLE, 0f, "", "monitor berhenti"))
            }
        }
    }

    private fun start(app: Context) {
        ShizukuManager.init()
        ShizukuManager.probeRootAsync(app)
        val flag = AtomicBoolean(true)
        alive = flag
        Thread({ loop(app, flag) }, "wk-fps").apply {
            isDaemon = true
            start()
        }
    }

    private fun resetAll(dets: Array<FpsDetector>, cooldownUntil: LongArray) {
        for (d in dets) d.reset()
        for (i in cooldownUntil.indices) cooldownUntil[i] = 0L
    }

    private fun loop(ctx: Context, flag: AtomicBoolean) {
        val prefs = Prefs.get(ctx)
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val latency = LatencyDetector()
        val timeStats = TimeStatsDetector()
        val flip = FlipCountDetector()
        val gfx = GfxInfoDetector()
        val dets = arrayOf<FpsDetector>(latency, timeStats, flip, gfx)
        val cooldownUntil = LongArray(dets.size)
        var ema = -1f
        var lastSource = ""
        var pkg = ""
        var lastResolve = 0L
        var lastRecording = false
        while (flag.get()) {
            val t0 = SystemClock.elapsedRealtime()
            val recording = RecorderService.running
            if (recording != lastRecording) {
                lastRecording = recording
                if (!recording) {
                    for (i in cooldownUntil.indices) cooldownUntil[i] = 0L
                }
            }
            val minSleep = if (recording) 1000 else 500
            var sleep = prefs.intervalMs().coerceAtLeast(minSleep).toLong()
            try {
                if (!prefs.autoFps()) {
                    FpsRepository.post(FpsState.of(FpsState.IDLE, 0f, "", "Auto FPS dimatikan"))
                    sleep = 1500
                    resetAll(dets, cooldownUntil)
                    ema = -1f
                } else if (pm != null && !pm.isInteractive) {
                    FpsRepository.post(FpsState.of(FpsState.PAUSED, 0f, "", ""))
                    sleep = 3000
                    resetAll(dets, cooldownUntil)
                    ema = -1f
                } else {
                    val hasAccess = ShizukuManager.hasShellAccess(ctx)
                    val st = ShizukuManager.state(ctx)
                    if (!hasAccess) {
                        FpsRepository.post(
                            FpsState.of(FpsState.NO_SHIZUKU, 0f, "", ShizukuManager.describe(ctx, st))
                        )
                        sleep = 2000
                        resetAll(dets, cooldownUntil)
                        ema = -1f
                    } else {
                        val now = SystemClock.elapsedRealtime()
                        val dirty = ForegroundTracker.consumeDirty()
                        if (dirty) {
                            // Clear detector backoff when user switches foreground app
                            for (i in cooldownUntil.indices) cooldownUntil[i] = 0L
                        }
                        val a11yPkg = ForegroundTracker.pkg()
                        val hasA11y = WakanaAccessibilityService.instance != null && a11yPkg.isNotEmpty()
                        val resolveInterval = if (recording) 25_000L else 6_000L
                        if (recording && hasA11y) {
                            // Avoid heavy `dumpsys window` / `activity` Binder locks while recording
                            pkg = a11yPkg
                        } else if (dirty || pkg.isEmpty() || now - lastResolve > resolveInterval) {
                            val r = ForegroundTracker.resolveViaShell()
                            pkg = if (!r.isNullOrEmpty()) r else a11yPkg
                            lastResolve = now
                        }
                        var v = FpsDetector.UNAVAILABLE
                        var used: FpsDetector? = null
                        var warming = false
                        for (i in dets.indices) {
                            val d = dets[i]
                            if (now < cooldownUntil[i]) continue
                            val r = d.measure(pkg)
                            if (r >= 0f) {
                                v = r
                                used = d
                                cooldownUntil[i] = 0L
                                break
                            }
                            if (r == FpsDetector.WARMING) {
                                warming = true
                            } else if (recording) {
                                // Back off failing SurfaceFlinger/gfxinfo detectors while recording so we don't
                                // acquire SurfaceFlinger's mStateLock across 4 detectors every second.
                                val backoff = if (d === gfx) 30_000L else 15_000L
                                cooldownUntil[i] = now + backoff
                            }
                        }
                        if (used != null) {
                            if (used.name() != lastSource) {
                                lastSource = used.name()
                                ema = -1f
                                Dbg.d("fps", "sumber: $lastSource | ${used.detail()}")
                            }
                            ema = if (ema < 0f || abs(v - ema) > 10f) v else (ema * 0.5f + v * 0.5f)
                            FpsRepository.post(FpsState.of(FpsState.OK, ema, used.name(), used.detail()))
                        } else if (warming) {
                            FpsRepository.post(FpsState.of(FpsState.WARMING, 0f, "", ""))
                        } else {
                            ema = -1f
                            val details = dets.mapNotNull {
                                val d = it.detail()
                                if (d.isEmpty()) null else d
                            }.joinToString("; ")
                            FpsRepository.post(FpsState.of(FpsState.UNAVAILABLE, 0f, "", details))
                        }
                    }
                }
            } catch (t: Throwable) {
                Dbg.d("fps", "error: $t")
                FpsRepository.post(FpsState.of(FpsState.UNAVAILABLE, 0f, "", t.toString()))
            }
            val spent = SystemClock.elapsedRealtime() - t0
            try {
                if (spent < sleep) Thread.sleep(sleep - spent)
            } catch (_: InterruptedException) {
                break
            }
        }
    }
}
