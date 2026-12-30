package com.wakanakinme.aiservise.fps

import android.os.SystemClock
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner

/** Display/compositor FPS from SurfaceFlinger TimeStats frame counter (Android 10+). */
class TimeStatsDetector : FpsDetector {
    private var lastFrames: Long = -1
    private var lastNs: Long = 0
    private var triedEnable: Boolean = false
    private var retryAt: Long = 0L
    private var detailText: String = ""

    override fun name(): String = "SurfaceFlinger (TimeStats)"
    override fun detail(): String = detailText

    override fun reset() {
        lastFrames = -1
        triedEnable = false
        retryAt = 0L
    }

    override fun measure(pkg: String?): Float {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs < retryAt) return FpsDetector.UNAVAILABLE
        var r = ShellCommandRunner.runShell("dumpsys SurfaceFlinger --timestats -dump 2>&1", 2000)
        var nowNs = System.nanoTime()
        var c = FpsMath.parseTimeStatsTotalFrames(r.out)
        if (c < 0 && (!triedEnable || FpsMath.isTimeStatsDisabled(r.out))) {
            triedEnable = true
            ShellCommandRunner.runShell("dumpsys SurfaceFlinger --timestats -enable 2>&1", 1500)
            r = ShellCommandRunner.runShell("dumpsys SurfaceFlinger --timestats -dump 2>&1", 2000)
            nowNs = System.nanoTime()
            c = FpsMath.parseTimeStatsTotalFrames(r.out)
        }
        if (c <= 0L) {
            lastFrames = -1
            retryAt = nowMs + 15_000L
            val o = r.out.trim()
            detailText = if (c == 0L) {
                "timestats belum merekam frame"
            } else {
                "timestats tidak dibaca" +
                    if (o.isEmpty()) "" else ": ${o.substring(0, o.length.coerceAtMost(60))}"
            }
            return FpsDetector.UNAVAILABLE
        }
        retryAt = 0L
        detailText = "penghitung frame TimeStats"
        if (lastFrames < 0 || nowNs - lastNs > 5_000_000_000L) {
            lastFrames = c
            lastNs = nowNs
            return FpsDetector.WARMING
        }
        val dc = c - lastFrames
        val dt = (nowNs - lastNs) / 1e9
        lastFrames = c
        lastNs = nowNs
        if (dc < 0 || dt < 0.05) return FpsDetector.WARMING
        val fps = (dc / dt).toFloat()
        return if (fps < 0.5f) 0f else fps
    }
}
