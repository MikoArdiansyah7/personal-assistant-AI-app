package com.wakanakinme.aiservise.fps

import com.wakanakinme.aiservise.shizuku.ShellCommandRunner

/** Per-app UI FPS from HWUI framestats timestamps (dumpsys gfxinfo <pkg> framestats). */
class GfxInfoDetector : FpsDetector {
    private var detailText: String = ""

    override fun name(): String = "HWUI (gfxinfo aplikasi)"
    override fun detail(): String = detailText

    override fun reset() {}

    override fun measure(pkg: String?): Float {
        if (pkg.isNullOrEmpty()) {
            detailText = "aplikasi di depan belum diketahui"
            return FpsDetector.UNAVAILABLE
        }
        val r = ShellCommandRunner.runShell("dumpsys gfxinfo \"\$1\" framestats 2>&1", 2500, pkg)
        val nowNs = System.nanoTime()
        val present = FpsMath.parseGfxInfoTimestamps(r.out)
        if (present.isEmpty()) {
            detailText = "tidak ada data framestats untuk $pkg"
            return FpsDetector.UNAVAILABLE
        }
        detailText = "$pkg (${present.size} frame)"
        return FpsMath.fpsFromPresent(present, nowNs)
    }
}
