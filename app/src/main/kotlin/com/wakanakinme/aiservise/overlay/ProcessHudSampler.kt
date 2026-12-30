package com.wakanakinme.aiservise.overlay

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

enum class AppProcCategory(val badge: String) {
    BLOAT("XOS"),
    SYSTEM("SYS"),
    USER("APP"),
}

data class ProcessHudEntry(
    val packageName: String,
    val label: String,
    val category: AppProcCategory,
    val ramMb: Int,
    val cpuPct: Float, // -1f while waiting for the second delta sample
)

data class ProcessHudSnapshot(
    val accessOk: Boolean = true,
    val statusMessage: String = "",
    val entries: List<ProcessHudEntry> = emptyList(),
    val ramMetric: String = "PSS",
    val systemUsedMb: Int = 0,
    val osRamMb: Int = 0,
    val osNativeMb: Int = 0,
    val osKernelMb: Int = 0,
    val osCpuPct: Float = -1f,
)

/**
 * Lightweight, zero-mock process monitor sampler for Overlay 3.
 * Reads real per-process PSS (converted strictly to MB, matching Android's RAM accounting without
 * double-counting shared Zygote/ART libraries) via dumpsys meminfo, falling back to ps RSS only
 * if dumpsys meminfo is unavailable. CPU% uses /proc/[pid]/stat deltas.
 * Runs its daemon thread strictly between start() and stop() — zero load when disabled.
 */
class ProcessHudSampler(
    context: Context,
    private val onSnapshot: (ProcessHudSnapshot) -> Unit,
) {
    private val app = context.applicationContext
    private val pm: PackageManager = app.packageManager
    private val main = Handler(Looper.getMainLooper())
    private val ws = Regex("\\s+")

    private val prevPidTicks = HashMap<Int, Long>()
    private var prevTotalCpuTicks = -1L

    private data class AppMeta(val label: String, val category: AppProcCategory)

    private val metaCache = HashMap<String, AppMeta>()
    private val nonAppCache = HashSet<String>()

    // Reused per-tick scratch maps to avoid repeated GC allocations
    private val pidNameMap = HashMap<Int, String>(256)
    private val pidPssKbMap = HashMap<Int, Long>(256)
    private val curPidTicks = HashMap<Int, Long>(256)
    private val statRssPagesMap = HashMap<Int, Long>(256)
    private val fallbackRssMap = HashMap<Int, Long>(256)
    private val pkgRamKb = HashMap<String, Long>(64)
    private val pkgCpuDelta = HashMap<String, Long>(64)
    private val pkgMeta = HashMap<String, AppMeta>(64)

    @Volatile
    private var alive: AtomicBoolean? = null

    fun start() {
        if (alive != null) return
        prevPidTicks.clear()
        prevTotalCpuTicks = -1L
        val flag = AtomicBoolean(true)
        alive = flag
        Thread({ loop(flag) }, "wk-proc-hud").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        alive?.set(false)
        alive = null
        main.removeCallbacksAndMessages(null)
        prevPidTicks.clear()
        prevTotalCpuTicks = -1L
        metaCache.clear()
        nonAppCache.clear()
        pidNameMap.clear()
        pidPssKbMap.clear()
        curPidTicks.clear()
        statRssPagesMap.clear()
        fallbackRssMap.clear()
        pkgRamKb.clear()
        pkgCpuDelta.clear()
        pkgMeta.clear()
    }

    private fun loop(flag: AtomicBoolean) {
        val powerMgr = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        while (flag.get()) {
            val t0 = SystemClock.elapsedRealtime()
            val interactive = powerMgr?.isInteractive ?: true
            val sleepMs: Long

            if (!interactive) {
                sleepMs = 3000L
            } else if (!ShizukuManager.hasShellAccess(app)) {
                val snap = ProcessHudSnapshot(
                    accessOk = false,
                    statusMessage = "Aktifkan Shizuku / Root",
                    entries = emptyList(),
                )
                postIfAlive(flag, snap)
                sleepMs = 2500L
            } else {
                val snap = collectOnce()
                postIfAlive(flag, snap)
                sleepMs = if (RecorderService.running) 5000L else 3000L
            }

            val spent = SystemClock.elapsedRealtime() - t0
            if (spent < sleepMs) {
                try {
                    Thread.sleep(sleepMs - spent)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun postIfAlive(flag: AtomicBoolean, snap: ProcessHudSnapshot) {
        if (flag.get()) {
            main.post {
                if (flag.get()) onSnapshot(snap)
            }
        }
    }

    private fun collectOnce(): ProcessHudSnapshot {
        val res = ShellCommandRunner.runShell(SAMPLE_SCRIPT, 4500L)
        if (!res.ok() || res.out.isBlank()) {
            return ProcessHudSnapshot(
                accessOk = false,
                statusMessage = "Gagal baca proses",
                entries = emptyList(),
            )
        }

        val lines = res.out.lineSequence()
        var section = 0 // 0 = /proc/stat header, 1 = dumpsys meminfo, 2 = /proc/*/stat
        var inPssList = false
        var pssListDone = false
        var pssFoundCount = 0
        var totalCpuTicks = -1L
        var systemUsedKb = -1L
        var kernelKb = -1L

        pidNameMap.clear()
        pidPssKbMap.clear()
        curPidTicks.clear()
        statRssPagesMap.clear()
        fallbackRssMap.clear()

        for (raw in lines) {
            val line = raw.trim()
            when (line) {
                MARK_MEM -> {
                    section = 1
                    continue
                }
                MARK_ST -> {
                    section = 2
                    continue
                }
            }
            when (section) {
                0 -> {
                    if (line.isEmpty()) continue
                    if (totalCpuTicks < 0L && line.startsWith("cpu")) {
                        val parts = line.split(ws)
                        var sum = 0L
                        for (i in 1 until parts.size) {
                            sum += parts[i].toLongOrNull() ?: 0L
                        }
                        if (sum > 0L) totalCpuTicks = sum
                    }
                }
                1 -> {
                    if (line.isEmpty()) {
                        if (inPssList && pssFoundCount > 0) {
                            inPssList = false
                            pssListDone = true
                        }
                        continue
                    }
                    if (!pssListDone && !inPssList && line.startsWith("Total PSS by process:", ignoreCase = true)) {
                        inPssList = true
                        continue
                    }
                    if (inPssList) {
                        if (line.startsWith("Total PSS by", ignoreCase = true) ||
                            line.startsWith("Total RAM:", ignoreCase = true)
                        ) {
                            inPssList = false
                            pssListDone = true
                        } else {
                            val m = DUMPSYS_PSS_REGEX.find(line)
                            if (m != null) {
                                val kb = parseDigitsLong(m.groupValues[1])
                                val procName = m.groupValues[2]
                                val pid = m.groupValues[3].toIntOrNull()
                                if (pid != null && kb != null && kb >= 0L && procName.isNotEmpty()) {
                                    pidNameMap[pid] = procName
                                    pidPssKbMap[pid] = kb
                                    pssFoundCount++
                                }
                            }
                            continue
                        }
                    }
                    if (systemUsedKb < 0L && line.startsWith("Used RAM:", ignoreCase = true)) {
                        val m = DUMPSYS_USED_RAM_REGEX.find(line)
                        if (m != null) {
                            systemUsedKb = parseDigitsLong(m.groupValues[1]) ?: -1L
                            if (m.groupValues.size > 2 && m.groupValues[2].isNotEmpty()) {
                                kernelKb = parseDigitsLong(m.groupValues[2]) ?: -1L
                            }
                        }
                    }
                }
                2 -> {
                    if (line.isEmpty()) continue
                    val lp = line.indexOf('(')
                    val rp = line.lastIndexOf(')')
                    if (lp <= 0 || rp <= lp) continue
                    val pid = line.substring(0, lp).trim().toIntOrNull() ?: continue
                    val tail = line.substring(rp + 1).trim()
                    if (tail.isEmpty()) continue
                    val fields = tail.split(ws)
                    if (fields.size > 12) {
                        val utime = fields[11].toLongOrNull() ?: 0L
                        val stime = fields[12].toLongOrNull() ?: 0L
                        curPidTicks[pid] = utime + stime
                        if (fields.size > 21) {
                            val pages = fields[21].toLongOrNull() ?: 0L
                            if (pages > 0L) statRssPagesMap[pid] = pages
                        }
                    }
                }
            }
        }

        val usePss = pidPssKbMap.isNotEmpty()
        val pidRamKbMap = if (usePss) {
            pidPssKbMap
        } else {
            val psRes = ShellCommandRunner.runShell(PS_FALLBACK_SCRIPT, 2500L)
            if (psRes.ok() && psRes.out.isNotBlank()) {
                for (raw in psRes.out.lineSequence()) {
                    val line = raw.trim()
                    if (line.isEmpty()) continue
                    val parts = line.split(ws)
                    if (parts.size < 3) continue
                    val pid = parts[0].toIntOrNull() ?: continue
                    val rssKb = parts[1].toLongOrNull() ?: continue
                    val procName = if (parts.size == 3) parts[2] else parts.subList(2, parts.size).joinToString(" ")
                    if (procName.isNotEmpty()) {
                        pidNameMap[pid] = procName
                        fallbackRssMap[pid] = rssKb
                    }
                }
            }
            fallbackRssMap
        }

        val totalDelta = if (prevTotalCpuTicks > 0L && totalCpuTicks > prevTotalCpuTicks) {
            totalCpuTicks - prevTotalCpuTicks
        } else {
            -1L
        }

        pkgRamKb.clear()
        pkgCpuDelta.clear()
        pkgMeta.clear()
        var nativeRamKb = 0L
        var nativeCpuDelta = 0L

        for ((pid, rawName) in pidNameMap) {
            val basePkg = rawName.substringBefore(':').trim()
            val ramKb = pidRamKbMap[pid]
                ?: if (!usePss) (statRssPagesMap[pid] ?: 0L) * 4L else 0L
            val meta = if (basePkg.isNotEmpty() && basePkg.contains('.')) resolveMeta(basePkg) else null

            if (meta != null) {
                pkgMeta[basePkg] = meta
                pkgRamKb[basePkg] = (pkgRamKb[basePkg] ?: 0L) + ramKb
                if (totalDelta > 0L) {
                    val cur = curPidTicks[pid]
                    val prev = prevPidTicks[pid]
                    if (cur != null && prev != null && cur >= prev) {
                        pkgCpuDelta[basePkg] = (pkgCpuDelta[basePkg] ?: 0L) + (cur - prev)
                    }
                }
            } else if (usePss) {
                // Non-APK Android system/native daemons (e.g. system_server, surfaceflinger, HALs)
                nativeRamKb += ramKb
                if (totalDelta > 0L) {
                    val cur = curPidTicks[pid]
                    val prev = prevPidTicks[pid]
                    if (cur != null && prev != null && cur >= prev) {
                        nativeCpuDelta += (cur - prev)
                    }
                }
            }
        }

        prevPidTicks.clear()
        prevPidTicks.putAll(curPidTicks)
        prevTotalCpuTicks = totalCpuTicks

        val entries = ArrayList<ProcessHudEntry>(pkgMeta.size)
        for ((pkg, meta) in pkgMeta) {
            val ramKb = pkgRamKb[pkg] ?: 0L
            val ramMb = (ramKb / 1024f).roundToInt().coerceAtLeast(0)
            if (ramMb <= 0) continue
            val cpuPct = if (totalDelta > 0L) {
                val d = pkgCpuDelta[pkg] ?: 0L
                ((d.toDouble() / totalDelta.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
            } else {
                -1f
            }
            entries.add(
                ProcessHudEntry(
                    packageName = pkg,
                    label = meta.label,
                    category = meta.category,
                    ramMb = ramMb,
                    cpuPct = cpuPct,
                ),
            )
        }

        entries.sortWith(
            compareByDescending<ProcessHudEntry> { it.ramMb }
                .thenByDescending { it.cpuPct },
        )

        val systemUsedMb = if (systemUsedKb > 0L) (systemUsedKb / 1024f).roundToInt() else 0
        val osNativeMb = if (usePss) (nativeRamKb / 1024f).roundToInt().coerceAtLeast(0) else 0
        val osKernelMb = if (usePss && kernelKb > 0L) (kernelKb / 1024f).roundToInt().coerceAtLeast(0) else 0
        val osRamMb = osNativeMb + osKernelMb
        val osCpuPct = if (usePss && totalDelta > 0L) {
            ((nativeCpuDelta.toDouble() / totalDelta.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
        } else {
            -1f
        }
        return ProcessHudSnapshot(
            accessOk = true,
            statusMessage = "",
            entries = entries,
            ramMetric = if (usePss) "PSS" else "RSS",
            systemUsedMb = systemUsedMb,
            osRamMb = osRamMb,
            osNativeMb = osNativeMb,
            osKernelMb = osKernelMb,
            osCpuPct = osCpuPct,
        )
    }

    private fun parseDigitsLong(raw: String): Long? {
        val digits = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') digits.append(ch)
        }
        return if (digits.isEmpty()) null else digits.toString().toLongOrNull()
    }

    private fun resolveMeta(pkg: String): AppMeta? {
        metaCache[pkg]?.let { return it }
        if (nonAppCache.contains(pkg)) return null
        return try {
            @Suppress("DEPRECATION")
            val info = pm.getApplicationInfo(pkg, 0)
            val rawLabel = try {
                pm.getApplicationLabel(info)?.toString()?.trim()
            } catch (_: Throwable) {
                null
            }
            val label = if (!rawLabel.isNullOrEmpty()) rawLabel else pkg.substringAfterLast('.')
            val isSystem = (info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            val cat = when {
                isXosOrVendorBloat(pkg, isSystem) -> AppProcCategory.BLOAT
                isSystem -> AppProcCategory.SYSTEM
                else -> AppProcCategory.USER
            }
            AppMeta(label, cat).also {
                if (metaCache.size > 512) metaCache.clear()
                metaCache[pkg] = it
            }
        } catch (_: PackageManager.NameNotFoundException) {
            if (nonAppCache.size > 512) nonAppCache.clear()
            nonAppCache.add(pkg)
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun isXosOrVendorBloat(pkg: String, isSystem: Boolean): Boolean {
        val lower = pkg.lowercase(Locale.US)
        for (prefix in XOS_BLOAT_PREFIXES) {
            if (lower.startsWith(prefix)) return true
        }
        if (isSystem) {
            for (kw in SYSTEM_BLOAT_KEYWORDS) {
                if (lower.contains(kw)) return true
            }
        }
        return false
    }

    companion object {
        const val FILTER_ALL = 0
        const val FILTER_BLOAT_SYS = 1
        const val FILTER_USER = 2

        private const val MARK_MEM = "===MEM==="
        private const val MARK_ST = "===ST==="

        private val DUMPSYS_PSS_REGEX = Regex("""^\s*([0-9,.\s]+)[Kk]:\s*(\S+)\s*\(pid\s+(\d+)""")
        private val DUMPSYS_USED_RAM_REGEX = Regex(
            """^\s*Used RAM:\s*([0-9,.\s]+)[Kk](?:.*?\+\s*([0-9,.\s]+)[Kk]\s*kernel)?""",
            RegexOption.IGNORE_CASE,
        )

        private const val SAMPLE_SCRIPT =
            "head -n 1 /proc/stat\n" +
                "echo $MARK_MEM\n" +
                "dumpsys meminfo 2>/dev/null\n" +
                "echo $MARK_ST\n" +
                "cat /proc/[0-9]*/stat 2>/dev/null"

        private const val PS_FALLBACK_SCRIPT =
            "ps -A -o PID,RSS,NAME 2>/dev/null || ps -o PID,RSS,NAME 2>/dev/null"

        private val XOS_BLOAT_PREFIXES = arrayOf(
            "com.transsion.",
            "com.trassion.",
            "com.infinix.",
            "com.tecno.",
            "com.itel.",
            "com.rlk.",
            "com.hoffnung.",
            "com.afmobi.",
            "com.shalltry.",
            "com.talpa.",
            "com.palm.",
            "com.aha.",
            "com.phx.",
            "com.scorpio.",
            "com.skyroam.",
            "com.xpark.",
            "com.gallery20",
            "com.facemoji.",
            "com.idea.backup.",
            "net.bat.",
            "cn.wps.",
            "com.opera.",
            "com.yandex.",
        )

        private val SYSTEM_BLOAT_KEYWORDS = arrayOf(
            "xos", "hios", "carlcare", "palmstore", "palmpay", "ahagames",
            "visha", "boomplay", "xshare", "xclub", "xnote", "xtheme",
            "magazine", "gamearena", "hiassist", "smartpanel", "phonemaster",
        )
    }
}
