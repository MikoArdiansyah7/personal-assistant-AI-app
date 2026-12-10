package com.wakanakinme.aiservise.shizuku

import com.wakanakinme.aiservise.core.Dbg
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Runs read-only diagnostics commands through Shizuku.
 */
object ShellCommandRunner {
    class Result(
        @JvmField val code: Int,
        out: String?,
        @JvmField val timedOut: Boolean,
        @JvmField val error: String?
    ) {
        @JvmField
        val out: String = out ?: ""

        fun ok(): Boolean = error == null && !timedOut
    }

    @JvmStatic
    fun runShell(script: String, timeoutMs: Long, vararg args: String): Result {
        val cmd = Array(4 + args.size) { idx ->
            when (idx) {
                0 -> "sh"
                1 -> "-c"
                2 -> script
                3 -> "sh"
                else -> args[idx - 4]
            }
        }
        var p: ShizukuRemoteProcess? = null
        return try {
            p = Shizuku.newProcess(cmd, null, null)
            val isStream = p.inputStream
            val bos = ByteArrayOutputStream()
            val reader = Thread({
                val buf = ByteArray(8192)
                var n: Int
                try {
                    while (isStream.read(buf).also { n = it } > 0) {
                        if (bos.size() < 768 * 1024) bos.write(buf, 0, n)
                    }
                } catch (_: IOException) {
                }
            }, "wk-shell-reader").apply {
                isDaemon = true
                start()
            }
            val done = p.waitForTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            if (!done) {
                p.destroy()
                reader.join(300)
                return Result(-1, bos.toString("UTF-8"), true, null)
            }
            reader.join(800)
            val code = p.exitValue()
            Result(code, bos.toString("UTF-8"), false, null)
        } catch (t: Throwable) {
            Dbg.d("shell", "gagal: $t")
            Result(-1, "", false, t.toString())
        } finally {
            if (p != null) {
                try {
                    p.destroy()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
