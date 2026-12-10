package com.wakanakinme.aiservise.core

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small in-memory log (last lines) shown in the diagnostics dialog. */
object Dbg {
    private val lines = ArrayDeque<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    @JvmStatic
    @Synchronized
    fun d(tag: String, msg: String) {
        Log.d("WKAS", "$tag: $msg")
        lines.addLast("${fmt.format(Date())} $tag: $msg")
        while (lines.size > 120) lines.removeFirst()
    }

    @JvmStatic
    @Synchronized
    fun dump(): String = buildString {
        for (s in lines) append(s).append('\n')
    }
}
