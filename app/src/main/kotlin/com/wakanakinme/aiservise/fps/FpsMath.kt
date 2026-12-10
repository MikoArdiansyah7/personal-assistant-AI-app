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
    private val RESUMED = Pattern.compile("ActivityRecord\\{[^ ]+ u\\d+ ([A-Za-z0-9_.]+)/")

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
        for (raw in all) {
            val n = raw.trim()
            if (n.isEmpty() || !n.contains(pkg)) continue
            if (n.startsWith("Background for") || n.startsWith("Bounds for") ||
                n.startsWith("Dim Layer") || n.startsWith("Task=") ||
                n.startsWith("ActivityRecord{") || n.startsWith("WindowToken{") ||
                n.contains("Splash Screen") || n.startsWith("Surface(")
            ) continue
            if (n.contains("SurfaceView")) surface.add(n) else other.add(n)
        }
        surface.addAll(other)
        return if (surface.size > 6) ArrayList(surface.subList(0, 6)) else surface
    }

    @JvmStatic
    fun parseResumedPackage(out: String?): String? {
        if (out == null) return null
        val m = RESUMED.matcher(out)
        return if (m.find()) m.group(1) else null
    }
}
