package com.wakanakinme.aiservise.fps

import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import java.util.concurrent.atomic.AtomicBoolean

/** Tracks which app is in front via Accessibility events and resumed activity fallback. */
object ForegroundTracker {
    fun interface Listener {
        fun onForeground(pkg: String)
    }

    @Volatile
    private var hint: String = ""
    @Volatile
    private var rawPkg: String = ""
    @Volatile
    private var listener: Listener? = null
    private val DIRTY = AtomicBoolean(true)

    @JvmStatic
    fun pkg(): String = hint

    @JvmStatic
    fun onWindowChanged(pkg: String?) {
        if (!pkg.isNullOrEmpty() && pkg != hint) {
            hint = pkg
            DIRTY.set(true)
        }
    }

    @JvmStatic
    fun consumeDirty(): Boolean = DIRTY.getAndSet(false)

    @JvmStatic
    fun setListener(l: Listener?) {
        listener = l
    }

    @JvmStatic
    fun raw(): String = rawPkg

    @JvmStatic
    fun onWindowChangedRaw(pkg: String?) {
        if (pkg.isNullOrEmpty() || pkg == rawPkg) return
        rawPkg = pkg
        listener?.onForeground(pkg)
    }

    @JvmStatic
    fun resolveViaShell(): String? {
        val r = ShellCommandRunner.runShell(
            "dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity'",
            2500
        )
        return if (r.ok()) FpsMath.parseResumedPackage(r.out) else null
    }
}
