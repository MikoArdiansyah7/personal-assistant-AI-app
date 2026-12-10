package com.wakanakinme.aiservise.fps

import com.wakanakinme.aiservise.shizuku.ShellCommandRunner

/** Display-level FPS from SurfaceFlinger's page flip counter (service call SurfaceFlinger 1013). */
class FlipCountDetector : FpsDetector {
    private var lastCount: Long = -1
    private var lastNs: Long = 0
    private var detailText: String = ""

    override fun name(): String = "SurfaceFlinger (seluruh layar)"
    override fun detail(): String = detailText
    override fun reset() {
        lastCount = -1
    }

    override fun measure(pkg: String?): Float {
        val r = ShellCommandRunner.runShell("service call SurfaceFlinger 1013 2>&1", 1500)
        val nowNs = System.nanoTime()
        val c = FpsMath.parseFlipCount(r.out)
        if (c < 0) {
            lastCount = -1
            val o = r.out.trim()
            detailText = "service call 1013 tidak dibaca" +
                if (o.isEmpty()) "" else ": ${o.substring(0, o.length.coerceAtMost(60))}"
            return FpsDetector.UNAVAILABLE
        }
        detailText = "penghitung page flip layar"
        if (lastCount < 0 || nowNs - lastNs > 5_000_000_000L) {
            lastCount = c
            lastNs = nowNs
            return FpsDetector.WARMING
        }
        val dc = c - lastCount
        val dt = (nowNs - lastNs) / 1e9
        lastCount = c
        lastNs = nowNs
        if (dc < 0 || dt < 0.05) return FpsDetector.WARMING
        val fps = (dc / dt).toFloat()
        return if (fps <= 2.2f) 0f else fps
    }
}
