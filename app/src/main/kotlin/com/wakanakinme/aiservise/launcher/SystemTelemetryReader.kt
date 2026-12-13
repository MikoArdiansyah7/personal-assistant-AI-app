package com.wakanakinme.aiservise.launcher

import android.content.Context
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.io.File
import kotlin.math.roundToInt

data class CpuCoreReading(
    val index: Int,
    val loadPct: Int, // -1 if first sample / unavailable
    val freqMhz: Int, // -1 if unavailable
)

data class GpuReading(
    val loadPct: Int, // -1 if unavailable
    val freqMhz: Int, // -1 if unavailable
    val label: String,
)

data class CpuGpuSnapshot(
    val shellAvailable: Boolean,
    val totalCpuPct: Int,
    val cores: List<CpuCoreReading>,
    val gpu: GpuReading,
)

/**
 * Reads per-core CPU usage/clocks and GPU utilization/clock via Shizuku / ADB / Root.
 * Never fabricates numbers when shell privileges are disabled.
 */
class SystemTelemetryReader {
    private val prevStats = HashMap<String, LongArray>()
    private val ws = Regex("\\s+")

    fun sample(ctx: Context): CpuGpuSnapshot {
        val shellOk = ShizukuManager.hasShellAccess(ctx)
        if (!shellOk) {
            prevStats.clear()
            // Still check if /sys cpu freq is publicly readable on older Android kernels
            val pubFreqs = readPublicCpuFreqs()
            return CpuGpuSnapshot(
                shellAvailable = false,
                totalCpuPct = -1,
                cores = pubFreqs,
                gpu = GpuReading(-1, -1, "Butuh Shizuku / ADB / Root"),
            )
        }

        val script = """
            echo "===STAT==="
            head -n 20 /proc/stat 2>/dev/null
            echo "===CPUF==="
            for d in /sys/devices/system/cpu/cpu[0-9]*; do
              n=${'$'}{d##*cpu}
              f=${'$'}(cat "${'$'}d/cpufreq/scaling_cur_freq" 2>/dev/null || cat "${'$'}d/cpufreq/cpuinfo_cur_freq" 2>/dev/null)
              echo "C:${'$'}n:${'$'}f"
            done
            echo "===GPU==="
            echo "KGSL_BUSY:${'$'}(cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null)"
            echo "KGSL_CLK:${'$'}(cat /sys/class/kgsl/kgsl-3d0/clock_mhz 2>/dev/null)"
            echo "KGSL_FREQ:${'$'}(cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null)"
            echo "MALI_UTIL:${'$'}(cat /sys/class/misc/mali0/device/utilization 2>/dev/null || cat /proc/mali/utilization 2>/dev/null)"
            echo "GED_LOAD:${'$'}(cat /sys/module/ged/parameters/gpu_loading 2>/dev/null)"
            for g in /sys/class/devfreq/*gpu* /sys/class/devfreq/*mali* /sys/class/devfreq/*kgsl*; do
              [ -d "${'$'}g" ] || continue
              echo "DF_LOAD:${'$'}(cat "${'$'}g/load" 2>/dev/null)"
              echo "DF_FREQ:${'$'}(cat "${'$'}g/cur_freq" 2>/dev/null)"
            done
        """.trimIndent()

        val res = ShellCommandRunner.runShell(script, 2500)
        if (!res.ok() || res.out.isBlank()) {
            return CpuGpuSnapshot(
                shellAvailable = true,
                totalCpuPct = -1,
                cores = emptyList(),
                gpu = GpuReading(-1, -1, "Tidak terbaca"),
            )
        }

        var section = ""
        var totalCpuPct = -1
        val coreLoads = LinkedHashMap<Int, Int>()
        val coreFreqs = LinkedHashMap<Int, Int>()

        var kgslBusy = ""
        var kgslClk = ""
        var kgslFreq = ""
        var maliUtil = ""
        var gedLoad = ""
        var dfLoad = ""
        var dfFreq = ""

        for (raw in res.out.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when (line) {
                "===STAT===" -> { section = "STAT"; continue }
                "===CPUF===" -> { section = "CPUF"; continue }
                "===GPU===" -> { section = "GPU"; continue }
            }
            when (section) {
                "STAT" -> {
                    if (line.startsWith("cpu")) {
                        val parts = line.split(ws)
                        if (parts.size >= 5) {
                            val tag = parts[0]
                            val parsed = parseCpuNums(parts)
                            if (parsed != null) {
                                val prev = prevStats[tag]
                                prevStats[tag] = parsed
                                val pct = calcUsage(prev, parsed)
                                if (tag == "cpu") {
                                    totalCpuPct = pct
                                } else {
                                    val idx = tag.removePrefix("cpu").toIntOrNull()
                                    if (idx != null) coreLoads[idx] = pct
                                }
                            }
                        }
                    }
                }
                "CPUF" -> {
                    if (line.startsWith("C:")) {
                        val p = line.split(':')
                        if (p.size >= 3) {
                            val idx = p[1].toIntOrNull()
                            val khz = p[2].trim().toLongOrNull()
                            if (idx != null && khz != null && khz > 0) {
                                coreFreqs[idx] = (khz / 1000L).toInt()
                            }
                        }
                    }
                }
                "GPU" -> {
                    when {
                        line.startsWith("KGSL_BUSY:") -> if (kgslBusy.isEmpty()) kgslBusy = line.substringAfter(":")
                        line.startsWith("KGSL_CLK:") -> if (kgslClk.isEmpty()) kgslClk = line.substringAfter(":")
                        line.startsWith("KGSL_FREQ:") -> if (kgslFreq.isEmpty()) kgslFreq = line.substringAfter(":")
                        line.startsWith("MALI_UTIL:") -> if (maliUtil.isEmpty()) maliUtil = line.substringAfter(":")
                        line.startsWith("GED_LOAD:") -> if (gedLoad.isEmpty()) gedLoad = line.substringAfter(":")
                        line.startsWith("DF_LOAD:") -> if (dfLoad.isEmpty()) dfLoad = line.substringAfter(":")
                        line.startsWith("DF_FREQ:") -> if (dfFreq.isEmpty()) dfFreq = line.substringAfter(":")
                    }
                }
            }
        }

        val allIndices = (coreLoads.keys + coreFreqs.keys).toSortedSet()
        val cores = allIndices.map { idx ->
            CpuCoreReading(
                index = idx,
                loadPct = coreLoads[idx] ?: -1,
                freqMhz = coreFreqs[idx] ?: -1,
            )
        }

        val gpuLoad = parsePercent(kgslBusy)
            ?: parsePercent(dfLoad.substringBefore('@'))
            ?: parsePercent(maliUtil)
            ?: parsePercent(gedLoad)
            ?: -1

        val gpuMhz = kgslClk.trim().toIntOrNull()?.takeIf { it > 0 }
            ?: hzToMhz(kgslFreq.trim().toLongOrNull())
            ?: hzToMhz(dfFreq.trim().toLongOrNull())
            ?: parseMhzFromDfLoad(dfLoad)
            ?: -1

        val gpuLabel = when {
            gpuLoad >= 0 && gpuMhz > 0 -> "$gpuLoad% · $gpuMhz MHz"
            gpuLoad >= 0 -> "$gpuLoad%"
            gpuMhz > 0 -> "$gpuMhz MHz"
            else -> "GPU aktif"
        }

        return CpuGpuSnapshot(
            shellAvailable = true,
            totalCpuPct = totalCpuPct,
            cores = cores,
            gpu = GpuReading(gpuLoad, gpuMhz, gpuLabel),
        )
    }

    private fun readPublicCpuFreqs(): List<CpuCoreReading> {
        val count = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        val out = ArrayList<CpuCoreReading>(count)
        for (i in 0 until count) {
            val mhz = try {
                val f = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                if (f.canRead()) {
                    val khz = f.readText().trim().toLongOrNull()
                    if (khz != null && khz > 0) (khz / 1000L).toInt() else -1
                } else {
                    -1
                }
            } catch (_: Throwable) {
                -1
            }
            out.add(CpuCoreReading(index = i, loadPct = -1, freqMhz = mhz))
        }
        return out
    }

    private fun parseCpuNums(t: List<String>): LongArray? {
        var total = 0L
        var idle = 0L
        try {
            for (i in 1 until t.size.coerceAtMost(9)) {
                val v = t[i].toLong()
                total += v
                if (i == 4 || i == 5) idle += v
            }
        } catch (_: NumberFormatException) {
            return null
        }
        return longArrayOf(total, idle)
    }

    private fun calcUsage(prev: LongArray?, cur: LongArray?): Int {
        if (prev == null || cur == null) return -1
        val dt = cur[0] - prev[0]
        val di = cur[1] - prev[1]
        if (dt <= 0L) return -1
        return ((dt - di) * 100.0 / dt).roundToInt().coerceIn(0, 100)
    }

    private fun parsePercent(raw: String): Int? {
        val cleaned = raw.trim().replace("%", "").trim()
        if (cleaned.isEmpty()) return null
        val firstToken = cleaned.split(ws).firstOrNull() ?: return null
        val num = firstToken.toDoubleOrNull() ?: return null
        return num.roundToInt().coerceIn(0, 100)
    }

    private fun hzToMhz(hz: Long?): Int? {
        if (hz == null || hz <= 0L) return null
        return if (hz > 1_000_000L) (hz / 1_000_000L).toInt()
        else if (hz > 1000L) (hz / 1000L).toInt()
        else hz.toInt()
    }

    private fun parseMhzFromDfLoad(dfLoad: String): Int? {
        val afterAt = dfLoad.substringAfter('@', "").trim()
        val digits = afterAt.takeWhile { it.isDigit() }
        val hz = digits.toLongOrNull() ?: return null
        return hzToMhz(hz)
    }
}
