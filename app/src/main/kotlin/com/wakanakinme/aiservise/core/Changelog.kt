package com.wakanakinme.aiservise.core

import android.content.Context

/** Reads CHANGELOG.md (bundled as changelog.txt asset) for in-app history and "what's new". */
object Changelog {
    @JvmStatic
    fun full(c: Context): String = try {
        c.assets.open("changelog.txt").use { stream ->
            pretty(stream.bufferedReader(Charsets.UTF_8).readText())
        }
    } catch (_: Throwable) {
        "Riwayat perubahan tidak tersedia."
    }

    @JvmStatic
    fun latest(c: Context): String {
        val all = full(c)
        val a = all.indexOf("\n## ")
        if (a < 0) return all
        val b = all.indexOf("\n## ", a + 4)
        return (if (b < 0) all.substring(a + 1) else all.substring(a + 1, b)).trim()
    }

    private fun pretty(md: String): String =
        md.replace("\r", "")
            .replace("\n- ", "\n• ")
            .replace("\n  - ", "\n   – ")
}
