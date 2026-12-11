package com.wakanakinme.aiservise.shizuku

import android.content.pm.PackageManager
import com.wakanakinme.aiservise.core.Dbg
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Runs read-only diagnostics and system commands through Shizuku (ADB / ADB Root) or su Root.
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

    private fun quote(s: String): String = "'${s.replace("'", "'\"'\"'")}'"

    private fun canUseShizuku(): Boolean = try {
        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    fun runShell(script: String, timeoutMs: Long, vararg args: String): Result {
        if (canUseShizuku()) {
            return runViaShizuku(script, timeoutMs, *args)
        }
        if (ShizukuManager.isSuRootAvailable()) {
            return runViaSu(script, timeoutMs, *args)
        }
        return Result(-1, "", false, "Shizuku atau Root belum terhubung")
    }

    private fun runViaShizuku(script: String, timeoutMs: Long, vararg args: String): Result {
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
        var isStream: InputStream? = null
        return try {
            p = Shizuku.newProcess(cmd, null, null)
            val stream = p.inputStream
            isStream = stream
            val bos = ByteArrayOutputStream()
            val reader = Thread({
                val buf = ByteArray(8192)
                var n: Int
                try {
                    while (stream.read(buf).also { n = it } > 0) {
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
            Dbg.d("shell", "shizuku gagal: $t")
            Result(-1, "", false, t.toString())
        } finally {
            try {
                isStream?.close()
            } catch (_: Throwable) {
            }
            try {
                p?.destroy()
            } catch (_: Throwable) {
            }
        }
    }

    private fun runViaSu(script: String, timeoutMs: Long, vararg args: String): Result {
        val fullCmd = buildString {
            append("sh -c ").append(quote(script)).append(" sh")
            for (a in args) append(' ').append(quote(a))
        }
        var p: Process? = null
        var isStream: InputStream? = null
        return try {
            p = ProcessBuilder("su", "-c", fullCmd).redirectErrorStream(true).start()
            val stream = p.inputStream
            isStream = stream
            val bos = ByteArrayOutputStream()
            val reader = Thread({
                val buf = ByteArray(8192)
                var n: Int
                try {
                    while (stream.read(buf).also { n = it } > 0) {
                        if (bos.size() < 768 * 1024) bos.write(buf, 0, n)
                    }
                } catch (_: IOException) {
                }
            }, "wk-su-reader").apply {
                isDaemon = true
                start()
            }
            val done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!done) {
                p.destroyForcibly()
                reader.join(300)
                return Result(-1, bos.toString("UTF-8"), true, null)
            }
            reader.join(800)
            val code = p.exitValue()
            Result(code, bos.toString("UTF-8"), false, null)
        } catch (t: Throwable) {
            Dbg.d("shell", "su gagal: $t")
            Result(-1, "", false, t.toString())
        } finally {
            try {
                isStream?.close()
            } catch (_: Throwable) {
            }
            try {
                p?.destroy()
            } catch (_: Throwable) {
            }
        }
    }
}
