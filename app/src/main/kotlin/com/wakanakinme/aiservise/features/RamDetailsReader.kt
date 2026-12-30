package com.wakanakinme.aiservise.features

import android.app.ActivityManager
import android.content.Context
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Represents one active swap device/file from /proc/swaps (e.g. zram0 or vendor RAM Expansion file).
 */
data class SwapDeviceInfo(
    val path: String,
    val type: String,
    val sizeKb: Long,
    val usedKb: Long,
    val priority: Int,
) {
    val sizeMb: Long get() = (sizeKb / 1024.0).roundToLong().coerceAtLeast(0L)
    val usedMb: Long get() = (usedKb / 1024.0).roundToLong().coerceAtLeast(0L)
    val usedPct: Float get() = if (sizeKb > 0L) (usedKb.toFloat() / sizeKb.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Complete on-demand snapshot of Android RAM, kernel memory pools, zRAM, and Swap.
 * No background thread or polling is ever created — read() runs strictly when requested by the user.
 */
data class RamDetailsSnapshot(
    val measuredAtMs: Long,
    val hasShellDetail: Boolean,
    // ActivityManager.MemoryInfo (matches stock Android Settings & Game Space RAM % / Free)
    val amTotalKb: Long,
    val amAvailKb: Long,
    val amThresholdKb: Long,
    val lowMemory: Boolean,
    // /proc/meminfo pools
    val memTotalKb: Long,
    val memFreeKb: Long,
    val memAvailableKb: Long,
    val buffersKb: Long,
    val cachedKb: Long,
    val anonPagesKb: Long,
    val mappedKb: Long,
    val shmemKb: Long,
    val dirtyKb: Long,
    val slabKb: Long,
    val sReclaimableKb: Long,
    val sUnreclaimKb: Long,
    val kernelStackKb: Long,
    val pageTablesKb: Long,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
    // zRAM sysfs (/sys/block/zram0/disksize & mm_stat)
    val zramDiskBytes: Long,
    val zramOrigBytes: Long,
    val zramComprBytes: Long,
    val zramMemUsedBytes: Long,
    // /proc/swaps entries
    val swapDevices: List<SwapDeviceInfo>,
    // Raw summary lines from dumpsys meminfo (only when Shizuku/Root active)
    val dumpTotalRamKb: Long,
    val dumpUsedRamKb: Long,
    val dumpUsedPssKb: Long,
    val dumpUsedKernelKb: Long,
    val dumpFreeRamKb: Long,
    val dumpCachedPssKb: Long,
    val dumpCachedKernelKb: Long,
    val dumpFreeOnlyKb: Long,
    val dumpLostRamKb: Long,
    val dumpZramPhysKb: Long,
    val dumpZramSwapUsedKb: Long,
    val dumpZramSwapTotalKb: Long,
) {
    val activeTotalKb: Long get() = if (amTotalKb > 0L) amTotalKb else memTotalKb
    val activeUsedKb: Long
        get() = when {
            amTotalKb > 0L -> (amTotalKb - amAvailKb).coerceAtLeast(0L)
            memTotalKb > 0L && memAvailableKb > 0L -> (memTotalKb - memAvailableKb).coerceAtLeast(0L)
            else -> 0L
        }
    val activeAvailKb: Long get() = if (amTotalKb > 0L) amAvailKb else memAvailableKb
    val swapUsedKb: Long get() = (swapTotalKb - swapFreeKb).coerceAtLeast(0L)
    val activeUsedFraction: Float
        get() = if (activeTotalKb > 0L) (activeUsedKb.toFloat() / activeTotalKb.toFloat()).coerceIn(0f, 1f) else 0f
    val swapUsedFraction: Float
        get() = if (swapTotalKb > 0L) (swapUsedKb.toFloat() / swapTotalKb.toFloat()).coerceIn(0f, 1f) else 0f
    val zramRatio: Float
        get() = if (zramOrigBytes > 0L && zramComprBytes > 0L) {
            (zramOrigBytes.toDouble() / zramComprBytes.toDouble()).toFloat()
        } else if (dumpZramSwapUsedKb > 0L && dumpZramPhysKb > 0L) {
            (dumpZramSwapUsedKb.toDouble() / dumpZramPhysKb.toDouble()).toFloat()
        } else {
            0f
        }
    val hasDumpsysSummary: Boolean get() = dumpTotalRamKb > 0L || dumpUsedRamKb > 0L
    val hasZramInfo: Boolean get() = zramDiskBytes > 0L || dumpZramSwapTotalKb > 0L || dumpZramPhysKb > 0L
}

object RamDetailsReader {
    private const val MARK_SWAPS = "===SWAPS==="
    private const val MARK_ZRAM = "===ZRAM==="
    private const val MARK_DUMP = "===DUMP==="

    private val WS = Regex("\\s+")
    private val USED_RAM_RE = Regex(
        """Used RAM:\s*([0-9,.\s]+)[Kk](?:.*?\(\s*([0-9,.\s]+)[Kk]\s*used pss\s*\+\s*([0-9,.\s]+)[Kk]\s*kernel)?""",
        RegexOption.IGNORE_CASE,
    )
    private val FREE_RAM_RE = Regex(
        """Free RAM:\s*([0-9,.\s]+)[Kk](?:.*?\(\s*([0-9,.\s]+)[Kk]\s*cached pss\s*\+\s*([0-9,.\s]+)[Kk]\s*cached kernel\s*\+\s*([0-9,.\s]+)[Kk]\s*free)?""",
        RegexOption.IGNORE_CASE,
    )
    private val TOTAL_RAM_RE = Regex("""Total RAM:\s*([0-9,.\s]+)[Kk]""", RegexOption.IGNORE_CASE)
    private val LOST_RAM_RE = Regex("""Lost RAM:\s*([0-9,.\s]+)[Kk]""", RegexOption.IGNORE_CASE)
    private val ZRAM_RE = Regex(
        """ZRAM:\s*([0-9,.\s]+)[Kk]\s*physical used for\s*([0-9,.\s]+)[Kk]\s*in swap\s*\(\s*([0-9,.\s]+)[Kk]\s*total swap""",
        RegexOption.IGNORE_CASE,
    )

    private const val SHELL_SCRIPT =
        "cat /proc/meminfo 2>/dev/null\n" +
            "echo $MARK_SWAPS\n" +
            "cat /proc/swaps 2>/dev/null\n" +
            "echo $MARK_ZRAM\n" +
            "cat /sys/block/zram0/disksize 2>/dev/null\n" +
            "echo ---\n" +
            "cat /sys/block/zram0/mm_stat 2>/dev/null\n" +
            "echo $MARK_DUMP\n" +
            "dumpsys meminfo 2>/dev/null | grep -E \"Total RAM:|Free RAM:|Used RAM:|Lost RAM:|ZRAM:\""

    suspend fun read(ctx: Context): RamDetailsSnapshot = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        var amTotalKb = 0L
        var amAvailKb = 0L
        var amThresholdKb = 0L
        var lowMemory = false
        try {
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                amTotalKb = mi.totalMem / 1024L
                amAvailKb = mi.availMem / 1024L
                amThresholdKb = mi.threshold / 1024L
                lowMemory = mi.lowMemory
            }
        } catch (_: Throwable) {
        }

        val memMap = HashMap<String, Long>(64)
        try {
            val f = File("/proc/meminfo")
            if (f.canRead()) {
                f.useLines { seq -> parseMeminfoLines(seq, memMap) }
            }
        } catch (_: Throwable) {
        }

        val swapDevices = ArrayList<SwapDeviceInfo>()
        var zramDiskBytes = 0L
        var zramOrigBytes = 0L
        var zramComprBytes = 0L
        var zramMemUsedBytes = 0L

        var dumpTotalRamKb = 0L
        var dumpUsedRamKb = 0L
        var dumpUsedPssKb = 0L
        var dumpUsedKernelKb = 0L
        var dumpFreeRamKb = 0L
        var dumpCachedPssKb = 0L
        var dumpCachedKernelKb = 0L
        var dumpFreeOnlyKb = 0L
        var dumpLostRamKb = 0L
        var dumpZramPhysKb = 0L
        var dumpZramSwapUsedKb = 0L
        var dumpZramSwapTotalKb = 0L

        val hasShell = ShizukuManager.hasShellAccess(app)
        if (hasShell) {
            val res = ShellCommandRunner.runShell(SHELL_SCRIPT, 4500L)
            if (res.ok() && res.out.isNotBlank()) {
                var section = 0 // 0=meminfo, 1=swaps, 2=zram disksize, 3=zram mm_stat, 4=dumpsys
                val memLines = ArrayList<String>(64)
                for (raw in res.out.lineSequence()) {
                    val line = raw.trim()
                    when (line) {
                        MARK_SWAPS -> {
                            section = 1
                            continue
                        }
                        MARK_ZRAM -> {
                            section = 2
                            continue
                        }
                        MARK_DUMP -> {
                            section = 4
                            continue
                        }
                    }
                    when (section) {
                        0 -> if (line.isNotEmpty()) memLines.add(line)
                        1 -> {
                            if (line.isEmpty() || line.startsWith("Filename", ignoreCase = true)) continue
                            val parts = line.split(WS)
                            if (parts.size >= 5) {
                                val sizeKb = parts[2].toLongOrNull() ?: continue
                                val usedKb = parts[3].toLongOrNull() ?: 0L
                                val prio = parts[4].toIntOrNull() ?: 0
                                swapDevices.add(
                                    SwapDeviceInfo(
                                        path = parts[0],
                                        type = parts[1],
                                        sizeKb = sizeKb,
                                        usedKb = usedKb,
                                        priority = prio,
                                    ),
                                )
                            }
                        }
                        2 -> {
                            if (line == "---") {
                                section = 3
                            } else if (line.isNotEmpty() && zramDiskBytes == 0L) {
                                zramDiskBytes = line.toLongOrNull() ?: 0L
                            }
                        }
                        3 -> {
                            if (line.isNotEmpty() && zramOrigBytes == 0L) {
                                val parts = line.split(WS)
                                if (parts.size >= 3) {
                                    zramOrigBytes = parts[0].toLongOrNull() ?: 0L
                                    zramComprBytes = parts[1].toLongOrNull() ?: 0L
                                    zramMemUsedBytes = parts[2].toLongOrNull() ?: 0L
                                }
                            }
                        }
                        4 -> {
                            if (line.isEmpty()) continue
                            TOTAL_RAM_RE.find(line)?.let { m ->
                                dumpTotalRamKb = parseDigits(m.groupValues[1])
                            }
                            USED_RAM_RE.find(line)?.let { m ->
                                dumpUsedRamKb = parseDigits(m.groupValues[1])
                                if (m.groupValues.size > 2) dumpUsedPssKb = parseDigits(m.groupValues[2])
                                if (m.groupValues.size > 3) dumpUsedKernelKb = parseDigits(m.groupValues[3])
                            }
                            FREE_RAM_RE.find(line)?.let { m ->
                                dumpFreeRamKb = parseDigits(m.groupValues[1])
                                if (m.groupValues.size > 2) dumpCachedPssKb = parseDigits(m.groupValues[2])
                                if (m.groupValues.size > 3) dumpCachedKernelKb = parseDigits(m.groupValues[3])
                                if (m.groupValues.size > 4) dumpFreeOnlyKb = parseDigits(m.groupValues[4])
                            }
                            LOST_RAM_RE.find(line)?.let { m ->
                                dumpLostRamKb = parseDigits(m.groupValues[1])
                            }
                            ZRAM_RE.find(line)?.let { m ->
                                dumpZramPhysKb = parseDigits(m.groupValues[1])
                                dumpZramSwapUsedKb = parseDigits(m.groupValues[2])
                                dumpZramSwapTotalKb = parseDigits(m.groupValues[3])
                            }
                        }
                    }
                }
                if (memMap.isEmpty() && memLines.isNotEmpty()) {
                    parseMeminfoLines(memLines.asSequence(), memMap)
                }
            }
        }

        // Also attempt read-only /proc/swaps when shell isn't enabled (some older Android builds allow it)
        if (swapDevices.isEmpty()) {
            try {
                val sf = File("/proc/swaps")
                if (sf.canRead()) {
                    sf.useLines { seq ->
                        seq.forEach { raw ->
                            val line = raw.trim()
                            if (line.isEmpty() || line.startsWith("Filename", ignoreCase = true)) return@forEach
                            val parts = line.split(WS)
                            if (parts.size >= 5) {
                                val sizeKb = parts[2].toLongOrNull() ?: return@forEach
                                swapDevices.add(
                                    SwapDeviceInfo(
                                        path = parts[0],
                                        type = parts[1],
                                        sizeKb = sizeKb,
                                        usedKb = parts[3].toLongOrNull() ?: 0L,
                                        priority = parts[4].toIntOrNull() ?: 0,
                                    ),
                                )
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        RamDetailsSnapshot(
            measuredAtMs = System.currentTimeMillis(),
            hasShellDetail = hasShell,
            amTotalKb = amTotalKb,
            amAvailKb = amAvailKb,
            amThresholdKb = amThresholdKb,
            lowMemory = lowMemory,
            memTotalKb = memMap["MemTotal"] ?: 0L,
            memFreeKb = memMap["MemFree"] ?: 0L,
            memAvailableKb = memMap["MemAvailable"] ?: 0L,
            buffersKb = memMap["Buffers"] ?: 0L,
            cachedKb = memMap["Cached"] ?: 0L,
            anonPagesKb = memMap["AnonPages"] ?: 0L,
            mappedKb = memMap["Mapped"] ?: 0L,
            shmemKb = memMap["Shmem"] ?: 0L,
            dirtyKb = memMap["Dirty"] ?: 0L,
            slabKb = memMap["Slab"] ?: 0L,
            sReclaimableKb = memMap["SReclaimable"] ?: 0L,
            sUnreclaimKb = memMap["SUnreclaim"] ?: 0L,
            kernelStackKb = memMap["KernelStack"] ?: 0L,
            pageTablesKb = memMap["PageTables"] ?: 0L,
            swapTotalKb = memMap["SwapTotal"] ?: 0L,
            swapFreeKb = memMap["SwapFree"] ?: 0L,
            zramDiskBytes = zramDiskBytes,
            zramOrigBytes = zramOrigBytes,
            zramComprBytes = zramComprBytes,
            zramMemUsedBytes = zramMemUsedBytes,
            swapDevices = swapDevices,
            dumpTotalRamKb = dumpTotalRamKb,
            dumpUsedRamKb = dumpUsedRamKb,
            dumpUsedPssKb = dumpUsedPssKb,
            dumpUsedKernelKb = dumpUsedKernelKb,
            dumpFreeRamKb = dumpFreeRamKb,
            dumpCachedPssKb = dumpCachedPssKb,
            dumpCachedKernelKb = dumpCachedKernelKb,
            dumpFreeOnlyKb = dumpFreeOnlyKb,
            dumpLostRamKb = dumpLostRamKb,
            dumpZramPhysKb = dumpZramPhysKb,
            dumpZramSwapUsedKb = dumpZramSwapUsedKb,
            dumpZramSwapTotalKb = dumpZramSwapTotalKb,
        )
    }

    private fun parseMeminfoLines(lines: Sequence<String>, out: MutableMap<String, Long>) {
        for (raw in lines) {
            val idx = raw.indexOf(':')
            if (idx <= 0) continue
            val key = raw.substring(0, idx).trim()
            val rest = raw.substring(idx + 1).trim()
            val valStr = rest.substringBefore(' ').trim()
            val kb = valStr.toLongOrNull() ?: continue
            out[key] = kb
        }
    }

    private fun parseDigits(raw: String): Long {
        if (raw.isEmpty()) return 0L
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') sb.append(ch)
        }
        return if (sb.isEmpty()) 0L else sb.toString().toLongOrNull() ?: 0L
    }

    fun formatKb(kb: Long): String {
        if (kb <= 0L) return "0 MB"
        val mb = kb / 1024.0
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB (%.0f MB)", mb / 1024.0, mb)
        } else {
            String.format(Locale.US, "%.0f MB", mb)
        }
    }

    fun formatBytes(bytes: Long): String = formatKb(bytes / 1024L)

    fun formatGbShort(kb: Long): String {
        val gb = kb / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
