package com.wakanakinme.aiservise.core

import java.util.Locale

/** Pure helpers for the network line of the Info page. */
object NetMath {
    const val PING_MAX = 9999

    @JvmStatic
    fun rate(prev: Long, cur: Long, dtMs: Long): Long {
        if (prev < 0 || cur < 0 || dtMs <= 0 || cur < prev) return -1L
        return (cur - prev) * 1000L / dtMs
    }

    @JvmStatic
    fun clampPing(ms: Long): Int = ms.coerceIn(0L, PING_MAX.toLong()).toInt()

    @JvmStatic
    fun formatPing(ms: Int): String = if (ms < 0) "–" else "$ms ms"

    @JvmStatic
    fun formatRate(bytesPerSec: Long, bits: Boolean): String {
        if (bytesPerSec < 0) return "–"
        if (bits) {
            val b = bytesPerSec * 8.0
            if (b < 1000) return String.format(Locale.US, "%.0f bps", b)
            if (b < 1e6) return String.format(Locale.US, "%.0f kbps", b / 1e3)
            if (b < 1e8) return String.format(Locale.US, "%.1f Mbps", b / 1e6)
            return String.format(Locale.US, "%.0f Mbps", b / 1e6)
        }
        if (bytesPerSec < 1000) return "$bytesPerSec B/s"
        if (bytesPerSec < 1_000_000) {
            val k = bytesPerSec / 1e3
            return String.format(Locale.US, if (k >= 100) "%.0f KB/s" else "%.1f KB/s", k)
        }
        val m = bytesPerSec / 1e6
        return String.format(
            Locale.US,
            if (m >= 100) "%.0f MB/s" else if (m >= 10) "%.1f MB/s" else "%.2f MB/s",
            m
        )
    }

    @JvmStatic
    fun parseTarget(text: String?): Array<String>? {
        if (text == null) return null
        val t = text.trim()
        if (t.isEmpty() || t.length > 200) return null
        var host = t
        var port = 443
        val colon = t.lastIndexOf(':')
        if (colon > 0 && t.indexOf(':') == colon) {
            host = t.substring(0, colon).trim()
            val ps = t.substring(colon + 1).trim()
            if (ps.isEmpty() || ps.length > 5) return null
            if (ps.any { it < '0' || it > '9' }) return null
            port = ps.toInt()
            if (port < 1 || port > 65535) return null
        }
        if (host.isEmpty()) return null
        for (c in host) {
            val ok = (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '.' || c == '-'
            if (!ok) return null
        }
        if (host.startsWith(".") || host.endsWith(".") || host.startsWith("-")) return null
        return arrayOf(host, port.toString())
    }
}
