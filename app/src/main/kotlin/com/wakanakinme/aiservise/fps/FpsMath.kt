package com.wakanakinme.aiservise.fps

import java.util.regex.Pattern

/** Pure parsing and math for SurfaceFlinger FPS measurements. */
object FpsMath {
    class Latency {
        @JvmField var periodNs: Long = 0
        @JvmField var present: LongArray = LongArray(0)
        @JvmField var valid: Int = 0
    }

    private val WS = Regex("\\s+")
    private val HEX_WORD = Pattern.compile("(?<![0-9A-Za-z])([0-9a-fA-F]{8})(?![0-9A-Za-z])")
    private val RESUMED = Pattern.compile("(?:ActivityRecord|Window)\\{[^}]*\\bu\\d+\\s+([A-Za-z0-9_.]+)/")
    private val PKG_SLASH = Pattern.compile("\\b([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)/")
    private val TIMESTATS_FRAMES = Pattern.compile("\\btotalFrames\\s*[:=]\\s*(\\d+)")

    @JvmStatic
    fun lines(s: String?): List<String> {
        if (s == null) return emptyList()
        val out = ArrayList<String>()
        for (l in s.split('\n')) {
            val t = l.trim()
            if (t.isNotEmpty()) out.add(t)
        }
        return out
    }

    @JvmStatic
    fun parseLatency(out: String?): Latency {
        val r = Latency()
        if (out == null) return r
        val rawLines = out.split('\n')
        val tmp = LongArray(rawLines.size)
        var n = 0
        var first = true
        for (raw in rawLines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val tok = line.split(WS)
            if (first && tok.size == 1) {
                first = false
                try {
                    r.periodNs = tok[0].toLong()
                } catch (_: NumberFormatException) {
                }
                continue
            }
            first = false
            if (tok.size < 3) continue
            val actual = try {
                tok[1].toLong()
            } catch (_: NumberFormatException) {
                continue
            }
            if (actual <= 0 || actual == Long.MAX_VALUE) continue
            tmp[n++] = actual
        }
        val arr = tmp.copyOf(n)
        arr.sort()
        r.present = arr
        r.valid = n
        return r
    }

    @JvmStatic
    fun fpsFromPresent(present: LongArray?, nowNs: Long): Float {
        if (present == null || present.isEmpty()) return -1f
        val last = present[present.size - 1]
        val age = nowNs - last
        val clockOk = age > -2_000_000_000L && age < 3_600_000_000_000L
        if (clockOk && age > 1_500_000_000L) return 0f
        val startWin = last - 1_000_000_000L
        var cnt = 0
        var first = last
        var i = present.size - 1
        while (i >= 0 && present[i] > startWin) {
            cnt++
            first = present[i]
            i--
        }
        if (cnt >= 2) {
            val dt = (last - first) / 1e9
            if (dt >= 0.2) return ((cnt - 1) / dt).toFloat()
            return cnt.toFloat()
        }
        return if (cnt >= 1) 1f else 0f
    }

    @JvmStatic
    fun parseFlipCount(out: String?): Long {
        if (out == null) return -1L
        val idx = out.indexOf("Parcel(")
        if (idx < 0) return -1L
        val m = HEX_WORD.matcher(out.substring(idx + 7))
        var status: String? = null
        while (m.find()) {
            if (status == null) {
                status = m.group(1)
                continue
            }
            if (status.toLong(16) != 0L) return -1L
            return m.group(1)!!.toLong(16)
        }
        return -1L
    }

    @JvmStatic
    fun candidateLayers(all: List<String>?, pkg: String?): List<String> {
        val surface = ArrayList<String>()
        val other = ArrayList<String>()
        if (pkg.isNullOrEmpty() || all == null) return surface
        for (i in all.indices.reversed()) {
            val n = all[i].trim()
            if (n.isEmpty() || !n.contains(pkg)) continue
            if (n.startsWith("Background for") || n.startsWith("Bounds for") ||
                n.startsWith("Dim Layer") || n.startsWith("Task=") ||
                n.startsWith("ActivityRecord{") || n.startsWith("WindowToken{") ||
                n.contains("Splash Screen") || n.startsWith("Surface(") ||
                n.contains("SnapshotStartingWindow") || n.contains("Letterbox") ||
                n.startsWith("IME") || n.contains("InputMethod") ||
                n.contains("NavigationBar") || n.contains("StatusBar")
            ) continue
            if (n.contains("SurfaceView")) surface.add(n) else other.add(n)
        }
        surface.addAll(other)
        return if (surface.size > 12) ArrayList(surface.subList(0, 12)) else surface
    }

    @JvmStatic
    fun parseResumedPackage(out: String?): String? {
        if (out == null) return null
        var fallback: String? = null
        for (raw in out.split('\n')) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val m1 = RESUMED.matcher(line)
            val pkg = if (m1.find()) {
                m1.group(1)
            } else {
                val m2 = PKG_SLASH.matcher(line)
                if (m2.find()) m2.group(1) else null
            } ?: continue
            if (pkg == "com.android.systemui" || pkg == "android" || pkg.contains("inputmethod")) {
                if (fallback == null) fallback = pkg
                continue
            }
            return pkg
        }
        return fallback
    }

    @JvmStatic
    fun isTimeStatsDisabled(out: String?): Boolean {
        if (out == null) return false
        return out.contains("is disabled", ignoreCase = true) ||
            out.contains("isEnabled: false", ignoreCase = true) ||
            out.contains("enabled: false", ignoreCase = true) ||
            out.contains("enabled = false", ignoreCase = true)
    }

    @JvmStatic
    fun parseTimeStatsTotalFrames(out: String?): Long {
        if (out == null) return -1L
        val m = TIMESTATS_FRAMES.matcher(out)
        if (!m.find()) return -1L
        return try {
            m.group(1)!!.toLong()
        } catch (_: NumberFormatException) {
            -1L
        }
    }

    @JvmStatic
    fun parseGfxInfoTimestamps(out: String?): LongArray {
        if (out == null) return LongArray(0)
        val lines = out.split('\n')
        val outList = ArrayList<Long>(128)
        var inBlock = false
        var frameCol = -1
        for (raw in lines) {
            val line = raw.trim()
            if (line == "---PROFILEDATA---") {
                inBlock = !inBlock
                frameCol = -1
                continue
            }
            if (!inBlock || line.isEmpty()) continue
            val cols = line.split(',')
            if (frameCol < 0) {
                if (line.startsWith("Flags")) {
                    var swapCol = -1
                    for (i in cols.indices) {
                        val h = cols[i].trim()
                        if (h == "FrameCompleted") {
                            frameCol = i
                            break
                        } else if (h == "SwapBuffers") {
                            swapCol = i
                        }
                    }
                    if (frameCol < 0) frameCol = if (swapCol >= 0) swapCol else if (cols.size > 13) 13 else -1
                }
                continue
            }
            if (cols.size <= frameCol) continue
            val flags = cols[0].trim().toLongOrNull() ?: continue
            if ((flags and 1L) != 0L) continue
            val ts = cols[frameCol].trim().toLongOrNull() ?: continue
            if (ts <= 0L || ts == Long.MAX_VALUE) continue
            outList.add(ts)
        }
        if (outList.isEmpty()) return LongArray(0)
        val arr = outList.toLongArray()
        arr.sort()
        return arr
    }
}
