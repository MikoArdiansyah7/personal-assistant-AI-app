package com.wakanakinme.aiservise.fps

import android.os.SystemClock
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner

/** Per-app FPS from SurfaceFlinger frame timestamps. */
class LatencyDetector : FpsDetector {
    private var layer: String? = null
    private var layerPkg: String = ""
    private var selectedAt: Long = 0
    private var retryAt: Long = 0
    private var detailText: String = ""

    override fun name(): String = "SurfaceFlinger (layer aplikasi)"
    override fun detail(): String = detailText
    override fun reset() {
        layer = null
        layerPkg = ""
        retryAt = 0
    }

    override fun measure(pkg: String?): Float {
        if (pkg.isNullOrEmpty()) {
            detailText = "aplikasi di depan belum diketahui"
            layer = null
            return FpsDetector.UNAVAILABLE
        }
        val now = SystemClock.elapsedRealtime()
        val samePkg = pkg == layerPkg
        val currentLayer = layer
        if (currentLayer == null || !samePkg || now - selectedAt > 30_000L) {
            if (samePkg && currentLayer == null && now < retryAt) return FpsDetector.UNAVAILABLE
            return select(pkg, now)
        }
        val r = ShellCommandRunner.runShell(LATENCY, 2000, currentLayer)
        val nowNs = System.nanoTime()
        val l = FpsMath.parseLatency(r.out)
        if (l.valid == 0) {
            detailText = "layer tanpa data frame: $currentLayer"
            layer = null
            retryAt = now + 4000
            return FpsDetector.UNAVAILABLE
        }
        return FpsMath.fpsFromPresent(l.present, nowNs)
    }

    private fun select(pkg: String, now: Long): Float {
        layerPkg = pkg
        selectedAt = now
        val list = ShellCommandRunner.runShell("dumpsys SurfaceFlinger --list 2>&1", 3000)
        val cands = FpsMath.candidateLayers(FpsMath.lines(list.out), pkg)
        layer = null
        if (cands.isEmpty()) {
            detailText = "tidak ada layer untuk $pkg"
            retryAt = now + 5000
            return FpsDetector.UNAVAILABLE
        }
        var best: String? = null
        var bestFps = -1f
        val limit = cands.size.coerceAtMost(6)
        for (i in 0 until limit) {
            val c = cands[i]
            val r = ShellCommandRunner.runShell(LATENCY, 2000, c)
            val nowNs = System.nanoTime()
            val l = FpsMath.parseLatency(r.out)
            if (l.valid == 0) continue
            val f = FpsMath.fpsFromPresent(l.present, nowNs)
            if (f > bestFps) {
                bestFps = f
                best = c
            }
            if (f >= 20f) break
        }
        if (best == null) {
            detailText = "layer $pkg belum punya data frame"
            retryAt = now + 5000
            return FpsDetector.UNAVAILABLE
        }
        layer = best
        detailText = "$best (${cands.size} kandidat)"
        return bestFps
    }

    companion object {
        private const val LATENCY = "dumpsys SurfaceFlinger --latency \"\$1\" 2>&1"
    }
}
