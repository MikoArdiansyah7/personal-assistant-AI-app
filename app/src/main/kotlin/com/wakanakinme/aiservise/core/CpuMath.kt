package com.wakanakinme.aiservise.core

import kotlin.math.roundToInt

/** CPU usage from two readings of the first line of /proc/stat. */
object CpuMath {
    private val WS = Regex("\\s+")

    @JvmStatic
    fun parseStat(text: String?): LongArray? {
        if (text == null) return null
        for (raw in text.split('\n')) {
            val line = raw.trim()
            if (!line.startsWith("cpu ")) continue
            val t = line.split(WS)
            if (t.size < 5) return null
            var total = 0L
            var idle = 0L
            try {
                for (i in 1 until t.size.coerceAtMost(9)) {
                    val v = t[i].toLong()
                    total += v
                    if (i == 4 || i == 5) idle += v // idle + iowait
                }
            } catch (_: NumberFormatException) {
                return null
            }
            return longArrayOf(total, idle)
        }
        return null
    }

    @JvmStatic
    fun usage(prev: LongArray?, cur: LongArray?): Int {
        if (prev == null || cur == null) return -1
        val dt = cur[0] - prev[0]
        val di = cur[1] - prev[1]
        if (dt <= 0) return -1
        val p = ((dt - di) * 100.0 / dt).roundToInt()
        return p.coerceIn(0, 100)
    }
}
