package com.wakanakinme.aiservise.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.wakanakinme.aiservise.core.PowerMath
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.shizuku.ShellCommandRunner
import com.wakanakinme.aiservise.shizuku.ShizukuManager
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt

data class CpuClusterInfo(
    val label: String,       // e.g. "#0~5"
    val freqMhz: Int,        // e.g. 500
    val cores: List<CpuCoreInfo>,
)

data class CpuCoreInfo(
    val index: Int,
    val loadPct: Int,        // -1 if unavailable
)

data class HardwareHudSnapshot(
    val cpuTotalPct: Int = -1,
    val cpuPeakMhz: Int = 0,
    val cpuTempC: Float = -1.0f,
    val gpuLoadPct: Int = -1,
    val gpuMhz: Int = 0,
    val battPct: Int = 0,
    val battCharging: Boolean = false,
    val battTempC: Float = 0f,
    val ramPct: Int = 0,
    val swapPct: Int = 0,
    val powerWatts: Float = -1.0f,
    val clusters: List<CpuClusterInfo> = emptyList(),
)

/**
 * Battery-conscious telemetry sampler for Overlay 1 (Hardware HUD).
 * Only runs its background polling thread between start() and stop().
 */
class HardwareHudSampler(
    context: Context,
    private val onSnapshot: (HardwareHudSnapshot) -> Unit,
) {
    private val app = context.applicationContext
    private val prefs = Prefs.get(app)
    private val main = Handler(Looper.getMainLooper())
    private val prevStats = HashMap<String, LongArray>()
    private val ws = Regex("\\s+")

    @Volatile
    private var alive: AtomicBoolean? = null

    fun start() {
        if (alive != null) return
        prevStats.clear()
        val flag = AtomicBoolean(true)
        alive = flag
        Thread({ loop(flag) }, "wk-hud1").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        alive?.set(false)
        alive = null
        main.removeCallbacksAndMessages(null)
        prevStats.clear()
    }

    private fun loop(flag: AtomicBoolean) {
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        while (flag.get()) {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val interactive = pm?.isInteractive ?: true
            if (interactive) {
                val snap = collectOnce()
                if (flag.get()) {
                    main.post {
                        if (flag.get()) onSnapshot(snap)
                    }
                }
            }
            val sleepMs = if (interactive) 1000L else 3000L
            val spent = android.os.SystemClock.elapsedRealtime() - t0
            if (spent < sleepMs) {
                try {
                    Thread.sleep(sleepMs - spent)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun collectOnce(): HardwareHudSnapshot {
        val (ramPct, swapPct) = readRamAndSwap()
        val (battPct, battCharging, battTempC, powerWatts) = readBatteryAndPower()

        var cpuTotalPct = -1
        var cpuPeakMhz = 0
        var cpuTempC = -1.0f
        var gpuLoadPct = -1
        var gpuMhz = 0
        var clusters: List<CpuClusterInfo> = emptyList()

        if (ShizukuManager.hasShellAccess(app)) {
            val script = """
                echo "===STAT==="
                head -n 20 /proc/stat 2>/dev/null
                echo "===CPUF==="
                for d in /sys/devices/system/cpu/cpu[0-9]*; do
                  n=${'$'}{d##*cpu}
                  f=${'$'}(cat "${'$'}d/cpufreq/scaling_cur_freq" 2>/dev/null || cat "${'$'}d/cpufreq/cpuinfo_cur_freq" 2>/dev/null)
                  mx=${'$'}(cat "${'$'}d/cpufreq/cpuinfo_max_freq" 2>/dev/null)
                  rel=${'$'}(cat "${'$'}d/cpufreq/related_cpus" 2>/dev/null || cat "${'$'}d/cpufreq/affected_cpus" 2>/dev/null)
                  echo "C:${'$'}n:${'$'}f:${'$'}mx:${'$'}rel"
                done
                echo "===GPU==="
                echo "KGSL_BUSY:${'$'}(cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null)"
                echo "KGSL_CLK:${'$'}(cat /sys/class/kgsl/kgsl-3d0/clock_mhz 2>/dev/null)"
                echo "KGSL_FREQ:${'$'}(cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null)"
                echo "MALI_UTIL:${'$'}(cat /sys/class/misc/mali0/device/utilization 2>/dev/null || cat /proc/mali/utilization 2>/dev/null)"
                echo "GED_LOAD:${'$'}(cat /sys/module/ged/parameters/gpu_loading 2>/dev/null || cat /sys/kernel/ged/hal/gpu_utilization 2>/dev/null)"
                for g in /sys/class/devfreq/*gpu* /sys/class/devfreq/*mali* /sys/class/devfreq/*kgsl*; do
                  [ -d "${'$'}g" ] || continue
                  echo "DF_LOAD:${'$'}(cat "${'$'}g/load" 2>/dev/null)"
                  echo "DF_FREQ:${'$'}(cat "${'$'}g/cur_freq" 2>/dev/null)"
                done
                echo "===THERM==="
                for tz in /sys/class/thermal/thermal_zone*; do
                  [ -d "${'$'}tz" ] || continue
                  t=${'$'}(cat "${'$'}tz/type" 2>/dev/null)
                  v=${'$'}(cat "${'$'}tz/temp" 2>/dev/null)
                  echo "TZ:${'$'}t:${'$'}v"
                done
            """.trimIndent()

            val res = ShellCommandRunner.runShell(script, 2200)
            if (res.ok() && res.out.isNotBlank()) {
                var section = ""
                val coreLoads = LinkedHashMap<Int, Int>()
                val coreFreqs = LinkedHashMap<Int, Int>()
                val coreMaxFreqs = LinkedHashMap<Int, Int>()
                val coreRel = LinkedHashMap<Int, String>()

                var kgslBusy = ""
                var kgslClk = ""
                var kgslFreq = ""
                var maliUtil = ""
                var gedLoad = ""
                var dfLoad = ""
                var dfFreq = ""

                val thermZones = ArrayList<Pair<String, Float>>()

                for (raw in res.out.lines()) {
                    val line = raw.trim()
                    if (line.isEmpty()) continue
                    when (line) {
                        "===STAT===" -> { section = "STAT"; continue }
                        "===CPUF===" -> { section = "CPUF"; continue }
                        "===GPU===" -> { section = "GPU"; continue }
                        "===THERM===" -> { section = "THERM"; continue }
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
                                            cpuTotalPct = pct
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
                                    val idx = p[1].trim().toIntOrNull()
                                    val curKhz = p[2].trim().toLongOrNull()
                                    val maxKhz = p.getOrNull(3)?.trim()?.toLongOrNull()
                                    val relStr = p.getOrNull(4)?.trim().orEmpty()
                                    if (idx != null) {
                                        if (curKhz != null && curKhz > 0L) {
                                            coreFreqs[idx] = (curKhz / 1000L).toInt()
                                        }
                                        if (maxKhz != null && maxKhz > 0L) {
                                            coreMaxFreqs[idx] = (maxKhz / 1000L).toInt()
                                        }
                                        if (relStr.isNotEmpty()) {
                                            coreRel[idx] = relStr
                                        }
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
                        "THERM" -> {
                            if (line.startsWith("TZ:")) {
                                val rest = line.substringAfter("TZ:")
                                val sep = rest.lastIndexOf(':')
                                if (sep > 0) {
                                    val type = rest.substring(0, sep).trim()
                                    val rawVal = rest.substring(sep + 1).trim().toFloatOrNull()
                                    val norm = normalizeTempC(rawVal)
                                    if (norm != null) {
                                        thermZones.add(type to norm)
                                    }
                                }
                            }
                        }
                    }
                }

                clusters = buildClusters(coreLoads, coreFreqs, coreMaxFreqs, coreRel)
                cpuPeakMhz = coreFreqs.values.maxOrNull() ?: 0
                if (cpuTotalPct < 0 && coreLoads.isNotEmpty()) {
                    val valid = coreLoads.values.filter { it >= 0 }
                    if (valid.isNotEmpty()) cpuTotalPct = valid.average().roundToInt()
                }
                cpuTempC = pickCpuTemp(thermZones) ?: -1.0f

                gpuLoadPct = parsePercent(kgslBusy)
                    ?: parsePercent(dfLoad.substringBefore('@'))
                    ?: parsePercent(maliUtil)
                    ?: parsePercent(gedLoad)
                    ?: -1

                gpuMhz = kgslClk.trim().toIntOrNull()?.takeIf { it > 0 }
                    ?: hzToMhz(kgslFreq.trim().toLongOrNull())
                    ?: hzToMhz(dfFreq.trim().toLongOrNull())
                    ?: parseMhzFromDfLoad(dfLoad)
                    ?: 0
            }
        } else {
            prevStats.clear()
            val (pubFreqs, pubMaxFreqs, pubRel) = readPublicCpuInfo()
            clusters = buildClusters(emptyMap(), pubFreqs, pubMaxFreqs, pubRel)
            cpuPeakMhz = pubFreqs.values.maxOrNull() ?: 0
            cpuTempC = readPublicCpuTemp() ?: -1.0f
        }

        return HardwareHudSnapshot(
            cpuTotalPct = cpuTotalPct,
            cpuPeakMhz = cpuPeakMhz,
            cpuTempC = cpuTempC,
            gpuLoadPct = gpuLoadPct,
            gpuMhz = gpuMhz,
            battPct = battPct,
            battCharging = battCharging,
            battTempC = battTempC,
            ramPct = ramPct,
            swapPct = swapPct,
            powerWatts = powerWatts,
            clusters = clusters,
        )
    }

    private fun readRamAndSwap(): Pair<Int, Int> {
        var memTotalKb = -1L
        var memAvailKb = -1L
        var swapTotalKb = -1L
        var swapFreeKb = -1L
        try {
            File("/proc/meminfo").forEachLine { line ->
                when {
                    line.startsWith("MemTotal:") -> memTotalKb = parseMemKb(line)
                    line.startsWith("MemAvailable:") -> memAvailKb = parseMemKb(line)
                    line.startsWith("SwapTotal:") -> swapTotalKb = parseMemKb(line)
                    line.startsWith("SwapFree:") -> swapFreeKb = parseMemKb(line)
                }
            }
        } catch (_: Throwable) {
        }

        var ramPct = if (memTotalKb > 0L && memAvailKb >= 0L) {
            (((memTotalKb - memAvailKb).coerceAtLeast(0L) * 100.0) / memTotalKb).roundToInt().coerceIn(0, 100)
        } else {
            -1
        }
        if (ramPct < 0) {
            try {
                val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                ramPct = if (mi.totalMem > 0L) {
                    (((mi.totalMem - mi.availMem).coerceAtLeast(0L) * 100.0) / mi.totalMem).roundToInt().coerceIn(0, 100)
                } else {
                    0
                }
            } catch (_: Throwable) {
                ramPct = 0
            }
        }

        val swapPct = if (swapTotalKb > 0L && swapFreeKb >= 0L) {
            (((swapTotalKb - swapFreeKb).coerceAtLeast(0L) * 100.0) / swapTotalKb).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        return ramPct to swapPct
    }

    private fun parseMemKb(line: String): Long {
        val parts = line.trim().split(ws)
        return parts.getOrNull(1)?.toLongOrNull() ?: -1L
    }

    private data class BattPower(val pct: Int, val charging: Boolean, val tempC: Float, val watts: Float)

    private fun readBatteryAndPower(): BattPower {
        return try {
            val b = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return BattPower(0, false, 0f, -1.0f)
            val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val tenth = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val mv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val pct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100) else 0
            val charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING
            val tempC = if (tenth != Int.MIN_VALUE) tenth / 10f else 0f

            val bm = app.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val raw = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
            val watts = if (raw != Long.MIN_VALUE && mv > 0) {
                val r = PowerMath.compute(raw, mv, status, plugged, prefs.powerConvention())
                if (r.convention != prefs.powerConvention()) prefs.setPowerConvention(r.convention)
                abs(r.watts).toFloat()
            } else {
                -1.0f
            }
            BattPower(pct, charging, tempC, watts)
        } catch (_: Throwable) {
            BattPower(0, false, 0f, -1.0f)
        }
    }

    private fun readPublicCpuInfo(): Triple<Map<Int, Int>, Map<Int, Int>, Map<Int, String>> {
        val count = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        val freqs = LinkedHashMap<Int, Int>()
        val maxFreqs = LinkedHashMap<Int, Int>()
        val rels = LinkedHashMap<Int, String>()
        for (i in 0 until count) {
            try {
                val curF = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                if (curF.canRead()) {
                    val khz = curF.readText().trim().toLongOrNull()
                    if (khz != null && khz > 0L) freqs[i] = (khz / 1000L).toInt()
                }
            } catch (_: Throwable) {
            }
            try {
                val maxF = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
                if (maxF.canRead()) {
                    val khz = maxF.readText().trim().toLongOrNull()
                    if (khz != null && khz > 0L) maxFreqs[i] = (khz / 1000L).toInt()
                }
            } catch (_: Throwable) {
            }
            try {
                val relF = File("/sys/devices/system/cpu/cpu$i/cpufreq/related_cpus")
                if (relF.canRead()) {
                    val s = relF.readText().trim()
                    if (s.isNotEmpty()) rels[i] = s
                }
            } catch (_: Throwable) {
            }
        }
        return Triple(freqs, maxFreqs, rels)
    }

    private fun readPublicCpuTemp(): Float? {
        val zones = ArrayList<Pair<String, Float>>()
        try {
            val dir = File("/sys/class/thermal")
            val files = dir.listFiles() ?: return null
            for (f in files) {
                if (!f.name.startsWith("thermal_zone")) continue
                val typeF = File(f, "type")
                val tempF = File(f, "temp")
                if (!typeF.canRead() || !tempF.canRead()) continue
                val type = typeF.readText().trim()
                val raw = tempF.readText().trim().toFloatOrNull()
                val norm = normalizeTempC(raw) ?: continue
                zones.add(type to norm)
            }
        } catch (_: Throwable) {
            return null
        }
        return pickCpuTemp(zones)
    }

    private fun buildClusters(
        loads: Map<Int, Int>,
        freqs: Map<Int, Int>,
        maxFreqs: Map<Int, Int>,
        relMap: Map<Int, String>,
    ): List<CpuClusterInfo> {
        val totalCores = maxOf(
            Runtime.getRuntime().availableProcessors().coerceIn(1, 16),
            ((loads.keys + freqs.keys + maxFreqs.keys).maxOrNull()?.plus(1)) ?: 0,
        )
        if (totalCores <= 0) return emptyList()

        // Group consecutive cores belonging to the same clock domain
        val groups = ArrayList<MutableList<Int>>()
        var currentGroup: MutableList<Int>? = null
        var lastKey = ""

        for (i in 0 until totalCores) {
            val relKey = relMap[i]?.split(ws)?.mapNotNull { it.toIntOrNull() }?.sorted()?.joinToString(",")
            val maxKey = maxFreqs[i]?.toString()
            val curKey = freqs[i]?.toString()
            val key = relKey ?: maxKey ?: curKey ?: "solo_$i"
            if (currentGroup != null && key == lastKey) {
                currentGroup.add(i)
            } else {
                currentGroup = mutableListOf(i)
                groups.add(currentGroup)
                lastKey = key
            }
        }

        return groups.map { indices ->
            val first = indices.first()
            val last = indices.last()
            val label = if (first == last) "#$first" else "#$first~$last"
            val clusterFreq = indices.mapNotNull { freqs[it] }.maxOrNull() ?: 0
            val coreInfos = indices.map { idx ->
                CpuCoreInfo(
                    index = idx,
                    loadPct = loads[idx] ?: -1,
                )
            }
            CpuClusterInfo(
                label = label,
                freqMhz = clusterFreq,
                cores = coreInfos,
            )
        }
    }

    private fun normalizeTempC(raw: Float?): Float? {
        if (raw == null || !raw.isFinite() || raw <= 0f) return null
        val c = when {
            raw > 1000f -> raw / 1000f
            raw > 200f -> raw / 10f
            else -> raw
        }
        return if (c in 1f..125f) c else null
    }

    private fun pickCpuTemp(zones: List<Pair<String, Float>>): Float? {
        if (zones.isEmpty()) return null
        val ignored = listOf("battery", "bms", "usb", "chg", "charger", "pmic", "gpu", "skin", "xo")
        val p1 = zones.firstOrNull { (type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("cpu") || t.contains("tsens") || t.contains("mtktscpu") || t.contains("ap_ntc"))
        }
        if (p1 != null) return p1.second
        val p2 = zones.firstOrNull { (type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("soc") || t.contains("big") || t.contains("little") || t.contains("cluster"))
        }
        return p2?.second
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
