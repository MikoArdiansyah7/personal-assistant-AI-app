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
import kotlin.math.pow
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
    val gpuTempC: Float = -1.0f,
    val gpuLoadPct: Int = -1,
    val gpuMhz: Int = 0,
    val gpuMaxMhz: Int = 0,
    val gpuLoadVirtual: Boolean = false,
    val gpuFreqVirtual: Boolean = false,
    val cpuTempVirtual: Boolean = false,
    val gpuTempVirtual: Boolean = false,
    val gpuMaxSource: String = "",        // "Manual", "Kernel", "Default", ""
    val cpuTopologyLabel: String = "",    // "Big.LITTLE", "Simetris", "Single", ""
    val virtualSensorsEnabled: Boolean = true,
    val battPct: Int = 0,
    val battCharging: Boolean = false,
    val battTempC: Float = 0f,
    val ramPct: Int = 0,
    val swapPct: Int = 0,
    val powerWatts: Float = -1.0f,
    val powerChargingPositive: Boolean = false,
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
    companion object {
        private const val DEFAULT_VIRTUAL_GPU_MAX_MHZ = 800
        private const val MAX_GPU_THERM_SCANS = 3

        @Volatile
        var latestHudSnapshot: HardwareHudSnapshot? = null
            private set
    }

    private val app = context.applicationContext
    private val batteryManager = app.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val prefs = Prefs.get(app)
    private val main = Handler(Looper.getMainLooper())
    private val prevStats = HashMap<String, LongArray>()
    private val cachedMaxFreqs = LinkedHashMap<Int, Int>()
    private val cachedRel = LinkedHashMap<Int, String>()
    private var cachedCpuThermPath: String? = null
    private var cachedGpuThermPath: String? = null
    private var gpuThermScanTries = 0
    private var cachedKernelGpuMaxMhz = 0
    private var staticTopoCached = false
    private var emaGpuLoad = -1f
    private var emaCpuTemp = -1f
    private var emaGpuTemp = -1f
    private val ws = Regex("\\s+")

    @Volatile
    private var alive: AtomicBoolean? = null

    fun start() {
        if (alive != null) return
        prevStats.clear()
        resetEma()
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
        resetEma()
        latestHudSnapshot = null
    }

    private fun resetEma() {
        emaGpuLoad = -1f
        emaCpuTemp = -1f
        emaGpuTemp = -1f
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
            val recording = com.wakanakinme.aiservise.record.RecorderService.running
            val sleepMs = when {
                !interactive -> 3000L
                recording -> 2000L
                else -> 1000L
            }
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
        val virtualEnabled = prefs.hud1VirtualSensors()
        val manualGpuMaxMhz = prefs.hud1GpuMaxMhzManual()
        if (!virtualEnabled) resetEma()

        val (ramPct, swapPct) = readRamAndSwap()
        val batt = readBatteryAndPower()
        val battPct = batt.pct
        val battCharging = batt.charging
        val battTempC = batt.tempC
        val powerWatts = batt.watts
        val powerChargingPositive = batt.chargingPositive

        var cpuTotalPct = -1
        var cpuPeakMhz = 0
        var cpuTempC = -1.0f
        var gpuTempC = -1.0f
        var gpuLoadPct = -1
        var gpuMhz = 0
        var clusters: List<CpuClusterInfo> = emptyList()

        val coreLoads = LinkedHashMap<Int, Int>()
        val coreFreqs = LinkedHashMap<Int, Int>()
        val coreMaxFreqs = LinkedHashMap<Int, Int>(cachedMaxFreqs)

        if (ShizukuManager.hasShellAccess(app)) {
            val needTopo = !staticTopoCached
            val cpuThermPath = cachedCpuThermPath
            val gpuThermPath = cachedGpuThermPath
            val needThermScan = cpuThermPath == null || (gpuThermPath == null && gpuThermScanTries < MAX_GPU_THERM_SCANS)
            val needGpuMax = cachedKernelGpuMaxMhz <= 0

            // Pure POSIX `read` builtins avoid ~100-160 fork()/exec() subshells per poll,
            // preventing CPU spikes and FPS drops while gaming or screen recording.
            val cpuExtra = if (needTopo) {
                """
                  mx=""; read -r mx < "${'$'}d/cpufreq/cpuinfo_max_freq" 2>/dev/null
                  rel=""; read -r rel < "${'$'}d/cpufreq/related_cpus" 2>/dev/null || read -r rel < "${'$'}d/cpufreq/affected_cpus" 2>/dev/null
                  echo "C:${'$'}n:${'$'}f:${'$'}mx:${'$'}rel"
                """.trimIndent()
            } else {
                """echo "C:${'$'}n:${'$'}f::""""
            }
            val gpuMaxBlock = if (needGpuMax) {
                """
                v=""; read -r v < /sys/class/kgsl/kgsl-3d0/max_gpuclk 2>/dev/null; echo "KGSL_MAX:${'$'}v"
                v=""; read -r v < /sys/class/kgsl/kgsl-3d0/devfreq/max_freq 2>/dev/null; echo "KGSL_DF_MAX:${'$'}v"
                v=""; read -r v < /sys/class/misc/mali0/device/max_freq 2>/dev/null; echo "MALI_MAX:${'$'}v"
                v=""; read -r v < /sys/class/misc/mali0/device/devfreq/max_freq 2>/dev/null; echo "MALI_DF_MAX:${'$'}v"
                """.trimIndent()
            } else {
                ""
            }
            val dfMaxLine = if (needGpuMax) {
                """v=""; read -r v < "${'$'}g/max_freq" 2>/dev/null; echo "DF_MAX:${'$'}v""""
            } else {
                ""
            }
            val thermBlock = if (!needThermScan) {
                val gLine = if (gpuThermPath != null) {
                    """tg=""; read -r tg < "$gpuThermPath" 2>/dev/null; echo "TG:${'$'}tg""""
                } else {
                    ""
                }
                """
                echo "===THERM_ONE==="
                tc=""; read -r tc < "$cpuThermPath" 2>/dev/null
                echo "TC:${'$'}tc"
                $gLine
                """.trimIndent()
            } else {
                """
                echo "===THERM==="
                for tz in /sys/class/thermal/thermal_zone*; do
                  [ -d "${'$'}tz" ] || continue
                  t=""; read -r t < "${'$'}tz/type" 2>/dev/null
                  v=""; read -r v < "${'$'}tz/temp" 2>/dev/null
                  echo "TZ:${'$'}tz:${'$'}t:${'$'}v"
                done
                """.trimIndent()
            }
            val script = """
                echo "===STAT==="
                i=0
                while IFS= read -r l && [ "${'$'}i" -lt 20 ]; do
                  case "${'$'}l" in cpu*) echo "${'$'}l" ;; esac
                  i=${'$'}((i+1))
                done < /proc/stat
                echo "===CPUF==="
                for d in /sys/devices/system/cpu/cpu[0-9]*; do
                  n=${'$'}{d##*cpu}
                  f=""; read -r f < "${'$'}d/cpufreq/scaling_cur_freq" 2>/dev/null || read -r f < "${'$'}d/cpufreq/cpuinfo_cur_freq" 2>/dev/null
                  $cpuExtra
                done
                echo "===GPU==="
                v=""; read -r v < /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null; echo "KGSL_BUSY:${'$'}v"
                v=""; read -r v < /sys/class/kgsl/kgsl-3d0/clock_mhz 2>/dev/null; echo "KGSL_CLK:${'$'}v"
                v=""; read -r v < /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null; echo "KGSL_FREQ:${'$'}v"
                v=""; read -r v < /sys/class/misc/mali0/device/utilization 2>/dev/null || read -r v < /proc/mali/utilization 2>/dev/null; echo "MALI_UTIL:${'$'}v"
                v=""; read -r v < /sys/module/ged/parameters/gpu_loading 2>/dev/null || read -r v < /sys/kernel/ged/hal/gpu_utilization 2>/dev/null; echo "GED_LOAD:${'$'}v"
                $gpuMaxBlock
                for g in /sys/class/devfreq/*gpu* /sys/class/devfreq/*mali* /sys/class/devfreq/*kgsl*; do
                  [ -d "${'$'}g" ] || continue
                  v=""; read -r v < "${'$'}g/load" 2>/dev/null; echo "DF_LOAD:${'$'}v"
                  v=""; read -r v < "${'$'}g/cur_freq" 2>/dev/null; echo "DF_FREQ:${'$'}v"
                  $dfMaxLine
                done
                $thermBlock
            """.trimIndent()

            val res = ShellCommandRunner.runShell(script, 2200)
            if (res.ok() && res.out.isNotBlank()) {
                var section = ""
                val coreRel = LinkedHashMap<Int, String>(cachedRel)

                var kgslBusy = ""
                var kgslClk = ""
                var kgslFreq = ""
                var maliUtil = ""
                var gedLoad = ""
                var dfLoad = ""
                var dfFreq = ""
                var kgslMax = ""
                var kgslDfMax = ""
                var maliMax = ""
                var maliDfMax = ""
                var dfMax = ""

                val thermZones = ArrayList<Triple<String, String, Float>>()
                var singleCpuThermVal: Float? = null
                var singleGpuThermVal: Float? = null

                for (raw in res.out.lines()) {
                    val line = raw.trim()
                    if (line.isEmpty()) continue
                    when (line) {
                        "===STAT===" -> { section = "STAT"; continue }
                        "===CPUF===" -> { section = "CPUF"; continue }
                        "===GPU===" -> { section = "GPU"; continue }
                        "===THERM===" -> { section = "THERM"; continue }
                        "===THERM_ONE===" -> { section = "THERM_ONE"; continue }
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
                                            val mhz = (maxKhz / 1000L).toInt()
                                            coreMaxFreqs[idx] = mhz
                                            cachedMaxFreqs[idx] = mhz
                                        }
                                        if (relStr.isNotEmpty()) {
                                            coreRel[idx] = relStr
                                            cachedRel[idx] = relStr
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
                                line.startsWith("KGSL_MAX:") -> if (kgslMax.isEmpty()) kgslMax = line.substringAfter(":")
                                line.startsWith("KGSL_DF_MAX:") -> if (kgslDfMax.isEmpty()) kgslDfMax = line.substringAfter(":")
                                line.startsWith("MALI_MAX:") -> if (maliMax.isEmpty()) maliMax = line.substringAfter(":")
                                line.startsWith("MALI_DF_MAX:") -> if (maliDfMax.isEmpty()) maliDfMax = line.substringAfter(":")
                                line.startsWith("DF_MAX:") -> if (dfMax.isEmpty()) dfMax = line.substringAfter(":")
                            }
                        }
                        "THERM_ONE" -> {
                            when {
                                line.startsWith("TC:") -> singleCpuThermVal = normalizeTempC(line.substringAfter("TC:").trim().toFloatOrNull())
                                line.startsWith("TG:") -> singleGpuThermVal = normalizeTempC(line.substringAfter("TG:").trim().toFloatOrNull())
                            }
                        }
                        "THERM" -> {
                            if (line.startsWith("TZ:")) {
                                val rest = line.substringAfter("TZ:")
                                val p = rest.split(':')
                                if (p.size >= 3) {
                                    val path = p[0].trim()
                                    val type = p.subList(1, p.size - 1).joinToString(":").trim()
                                    val rawVal = p.last().trim().toFloatOrNull()
                                    val norm = normalizeTempC(rawVal)
                                    if (norm != null) {
                                        thermZones.add(Triple(path, type, norm))
                                    }
                                }
                            }
                        }
                    }
                }

                if (needTopo && (coreMaxFreqs.isNotEmpty() || coreRel.isNotEmpty())) {
                    staticTopoCached = true
                }
                clusters = buildClusters(coreLoads, coreFreqs, coreMaxFreqs, coreRel)
                cpuPeakMhz = coreFreqs.values.maxOrNull() ?: 0
                if (cpuTotalPct < 0 && coreLoads.isNotEmpty()) {
                    val valid = coreLoads.values.filter { it >= 0 }
                    if (valid.isNotEmpty()) cpuTotalPct = valid.average().roundToInt()
                }
                if (!needThermScan) {
                    if (singleCpuThermVal != null) {
                        cpuTempC = singleCpuThermVal
                    } else {
                        cachedCpuThermPath = null
                    }
                    if (gpuThermPath != null) {
                        if (singleGpuThermVal != null) {
                            gpuTempC = singleGpuThermVal
                        } else {
                            cachedGpuThermPath = null
                        }
                    }
                } else {
                    val pickedCpu = pickCpuTempZone(thermZones)
                    if (pickedCpu != null) {
                        cachedCpuThermPath = "${pickedCpu.first}/temp"
                        cpuTempC = pickedCpu.third
                    }
                    val pickedGpu = pickGpuTempZone(thermZones)
                    if (pickedGpu != null) {
                        cachedGpuThermPath = "${pickedGpu.first}/temp"
                        gpuTempC = pickedGpu.third
                    } else {
                        gpuThermScanTries++
                    }
                }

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

                if (needGpuMax) {
                    val detectedMax = hzToMhz(kgslMax.trim().toLongOrNull())
                        ?: hzToMhz(kgslDfMax.trim().toLongOrNull())
                        ?: hzToMhz(maliMax.trim().toLongOrNull())
                        ?: hzToMhz(maliDfMax.trim().toLongOrNull())
                        ?: hzToMhz(dfMax.trim().toLongOrNull())
                        ?: 0
                    if (detectedMax in 150..5000) cachedKernelGpuMaxMhz = detectedMax
                }
            }
        } else {
            prevStats.clear()
            cachedMaxFreqs.clear()
            cachedRel.clear()
            cachedCpuThermPath = null
            cachedGpuThermPath = null
            gpuThermScanTries = 0
            cachedKernelGpuMaxMhz = 0
            staticTopoCached = false
            val (pubFreqs, pubMaxFreqs, pubRel) = readPublicCpuInfo()
            coreFreqs.putAll(pubFreqs)
            coreMaxFreqs.putAll(pubMaxFreqs)
            clusters = buildClusters(emptyMap(), pubFreqs, pubMaxFreqs, pubRel)
            cpuPeakMhz = pubFreqs.values.maxOrNull() ?: 0
            val (pubCpuTemp, pubGpuTemp) = readPublicThermalTemps()
            cpuTempC = pubCpuTemp ?: -1.0f
            gpuTempC = pubGpuTemp ?: -1.0f
            val pubGpu = readPublicGpuInfo()
            gpuLoadPct = pubGpu.loadPct
            gpuMhz = pubGpu.curMhz
            if (pubGpu.maxMhz in 150..5000) cachedKernelGpuMaxMhz = pubGpu.maxMhz
        }

        // Topology classification: Big.LITTLE vs symmetric octa-core (e.g. Redmi 5 Plus / SD625)
        val totalCores = maxOf(
            Runtime.getRuntime().availableProcessors().coerceIn(1, 16),
            ((coreLoads.keys + coreFreqs.keys + coreMaxFreqs.keys).maxOrNull()?.plus(1)) ?: 0,
        )
        val maxFreqVals = coreMaxFreqs.values.filter { it > 0 }
        val minMaxFreq = maxFreqVals.minOrNull() ?: 0
        val maxMaxFreq = maxFreqVals.maxOrNull() ?: 0
        val isBigLittle = minMaxFreq > 0 && maxMaxFreq > (minMaxFreq * 1.12f)
        val cpuTopologyLabel = when {
            isBigLittle -> "Big.LITTLE"
            totalCores >= 2 -> "Simetris"
            else -> "Single"
        }

        // Determine active GPU max frequency ceiling (Manual > Kernel > Default 800 MHz for virtual)
        val (activeMaxGpuMhz, gpuMaxSource) = when {
            manualGpuMaxMhz > 0 -> manualGpuMaxMhz to "Manual"
            cachedKernelGpuMaxMhz > 0 -> cachedKernelGpuMaxMhz to "Kernel"
            else -> DEFAULT_VIRTUAL_GPU_MAX_MHZ to "Default"
        }

        // Clamp real hardware GPU MHz only if the user explicitly set a manual ceiling
        val realGpuMhz = gpuMhz
        if (realGpuMhz > 0 && manualGpuMaxMhz > 0) {
            gpuMhz = realGpuMhz.coerceAtMost(manualGpuMaxMhz)
        }
        val reportedGpuMaxMhz = when {
            manualGpuMaxMhz > 0 -> manualGpuMaxMhz
            cachedKernelGpuMaxMhz > 0 -> cachedKernelGpuMaxMhz
            realGpuMhz > 0 -> maxOf(DEFAULT_VIRTUAL_GPU_MAX_MHZ, realGpuMhz)
            else -> DEFAULT_VIRTUAL_GPU_MAX_MHZ
        }

        // Apply virtual fallback per metric only when Virtual Sensors toggle is ON
        var gpuLoadVirtual = false
        var gpuFreqVirtual = false
        var cpuTempVirtual = false
        var gpuTempVirtual = false

        val avgCpuClockRatio = computeWeightedClockRatio(coreFreqs, coreMaxFreqs, isBigLittle, maxMaxFreq)

        if (virtualEnabled) {
            if (gpuLoadPct < 0) {
                val rawTarget = estimateVirtualGpuLoad(
                    coreLoads = coreLoads,
                    coreFreqs = coreFreqs,
                    coreMaxFreqs = coreMaxFreqs,
                    isBigLittle = isBigLittle,
                    maxMaxFreq = maxMaxFreq,
                    avgClockRatio = avgCpuClockRatio,
                )
                emaGpuLoad = if (emaGpuLoad < 0f) rawTarget else emaGpuLoad * 0.60f + rawTarget * 0.40f
                gpuLoadPct = emaGpuLoad.roundToInt().coerceIn(0, 100)
                gpuLoadVirtual = true
            } else {
                emaGpuLoad = gpuLoadPct.toFloat()
            }

            if (gpuMhz <= 0 && gpuLoadPct >= 0) {
                val ceiling = activeMaxGpuMhz.coerceAtLeast(200)
                val idleFloor = (ceiling * 0.18f).roundToInt().coerceIn(100, (ceiling * 0.50f).roundToInt())
                gpuMhz = (idleFloor + (ceiling - idleFloor) * (gpuLoadPct / 100f))
                    .roundToInt()
                    .coerceIn(idleFloor, ceiling)
                gpuFreqVirtual = true
            }

            val anchorBattTemp = if (battTempC in 10f..75f) battTempC else 34.0f
            val cpuLoadRatio = if (cpuTotalPct >= 0) cpuTotalPct.coerceIn(0, 100) / 100f else avgCpuClockRatio
            val gpuLoadRatio = gpuLoadPct.coerceIn(0, 100) / 100f
            val peakClockRatio = if (maxMaxFreq > 0 && cpuPeakMhz > 0) {
                (cpuPeakMhz.toFloat() / maxMaxFreq.toFloat()).coerceIn(0f, 1f)
            } else {
                avgCpuClockRatio
            }
            val chargeOffset = if (battCharging) 1.5f else 0f

            if (cpuTempC < 0f) {
                val targetCpu = (anchorBattTemp + 4.0f + cpuLoadRatio * 18.0f + peakClockRatio * 8.0f + chargeOffset)
                    .coerceIn(anchorBattTemp + 1.0f, 88.0f)
                emaCpuTemp = if (emaCpuTemp < 0f) targetCpu else emaCpuTemp * 0.78f + targetCpu * 0.22f
                cpuTempC = emaCpuTemp
                cpuTempVirtual = true
            } else {
                emaCpuTemp = cpuTempC
            }

            if (gpuTempC < 0f) {
                val targetGpu = if (!cpuTempVirtual && cpuTempC >= 10f) {
                    (cpuTempC - 2.5f + gpuLoadRatio * 5.0f).coerceIn(anchorBattTemp, 85.0f)
                } else {
                    (anchorBattTemp + 2.5f + gpuLoadRatio * 19.0f + peakClockRatio * 4.5f + chargeOffset * 0.7f)
                        .coerceIn(anchorBattTemp + 0.5f, 85.0f)
                }
                emaGpuTemp = if (emaGpuTemp < 0f) targetGpu else emaGpuTemp * 0.78f + targetGpu * 0.22f
                gpuTempC = emaGpuTemp
                gpuTempVirtual = true
            } else {
                emaGpuTemp = gpuTempC
            }
        }

        val snap = HardwareHudSnapshot(
            cpuTotalPct = cpuTotalPct,
            cpuPeakMhz = cpuPeakMhz,
            cpuTempC = cpuTempC,
            gpuTempC = gpuTempC,
            gpuLoadPct = gpuLoadPct,
            gpuMhz = gpuMhz,
            gpuMaxMhz = reportedGpuMaxMhz,
            gpuLoadVirtual = gpuLoadVirtual,
            gpuFreqVirtual = gpuFreqVirtual,
            cpuTempVirtual = cpuTempVirtual,
            gpuTempVirtual = gpuTempVirtual,
            gpuMaxSource = gpuMaxSource,
            cpuTopologyLabel = cpuTopologyLabel,
            virtualSensorsEnabled = virtualEnabled,
            battPct = battPct,
            battCharging = battCharging,
            battTempC = battTempC,
            ramPct = ramPct,
            swapPct = swapPct,
            powerWatts = powerWatts,
            powerChargingPositive = powerChargingPositive,
            clusters = clusters,
        )
        latestHudSnapshot = snap
        return snap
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

    private data class BattPower(
        val pct: Int,
        val charging: Boolean,
        val tempC: Float,
        val watts: Float,
        val chargingPositive: Boolean,
    )

    private fun readBatteryAndPower(): BattPower {
        return try {
            val b = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return BattPower(0, false, 0f, -1.0f, false)
            val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val tenth = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val mv = b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val pct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt().coerceIn(0, 100) else 0
            val charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING
            val tempC = if (tenth != Int.MIN_VALUE) tenth / 10f else 0f

            val raw = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Long.MIN_VALUE
            var chargingPositive = false
            val watts = if (raw != Long.MIN_VALUE && mv > 0) {
                val r = PowerMath.compute(raw, mv, status, plugged, prefs.powerConvention())
                if (r.convention != prefs.powerConvention()) prefs.setPowerConvention(r.convention)
                chargingPositive = r.watts > 0.02
                abs(r.watts).toFloat()
            } else {
                -1.0f
            }
            BattPower(pct, charging, tempC, watts, chargingPositive)
        } catch (_: Throwable) {
            BattPower(0, false, 0f, -1.0f, false)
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

    private data class PublicGpuInfo(
        val loadPct: Int = -1,
        val curMhz: Int = 0,
        val maxMhz: Int = 0,
    )

    private fun readPublicGpuInfo(): PublicGpuInfo {
        var loadPct = -1
        var curMhz = 0
        var maxMhz = 0

        fun readText(path: String): String? = try {
            val f = File(path)
            if (f.canRead()) f.readText().trim().takeIf { it.isNotEmpty() } else null
        } catch (_: Throwable) {
            null
        }

        // Load %
        readText("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")?.let { loadPct = parsePercent(it) ?: -1 }
        if (loadPct < 0) {
            readText("/sys/class/misc/mali0/device/utilization")?.let { loadPct = parsePercent(it) ?: -1 }
        }
        if (loadPct < 0) {
            readText("/sys/module/ged/parameters/gpu_loading")?.let { loadPct = parsePercent(it) ?: -1 }
        }

        // Current MHz
        readText("/sys/class/kgsl/kgsl-3d0/clock_mhz")?.toIntOrNull()?.takeIf { it > 0 }?.let { curMhz = it }
        if (curMhz <= 0) {
            hzToMhz(readText("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")?.toLongOrNull())?.let { curMhz = it }
        }

        // Max MHz
        hzToMhz(readText("/sys/class/kgsl/kgsl-3d0/max_gpuclk")?.toLongOrNull())?.let { maxMhz = it }
        if (maxMhz <= 0) {
            hzToMhz(readText("/sys/class/kgsl/kgsl-3d0/devfreq/max_freq")?.toLongOrNull())?.let { maxMhz = it }
        }
        if (maxMhz <= 0) {
            hzToMhz(readText("/sys/class/misc/mali0/device/max_freq")?.toLongOrNull())?.let { maxMhz = it }
        }

        // Devfreq scan fallback for non-root devices that expose GPU devfreq
        if (loadPct < 0 || curMhz <= 0 || maxMhz <= 0) {
            try {
                val dfDir = File("/sys/class/devfreq")
                val entries = dfDir.listFiles() ?: emptyArray()
                for (g in entries) {
                    val name = g.name.lowercase()
                    if (!name.contains("gpu") && !name.contains("mali") && !name.contains("kgsl")) continue
                    if (loadPct < 0) {
                        val rawLoad = readText(File(g, "load").absolutePath)
                        if (rawLoad != null) {
                            loadPct = parsePercent(rawLoad.substringBefore('@')) ?: -1
                            if (curMhz <= 0) curMhz = parseMhzFromDfLoad(rawLoad) ?: 0
                        }
                    }
                    if (curMhz <= 0) {
                        curMhz = hzToMhz(readText(File(g, "cur_freq").absolutePath)?.toLongOrNull()) ?: 0
                    }
                    if (maxMhz <= 0) {
                        maxMhz = hzToMhz(readText(File(g, "max_freq").absolutePath)?.toLongOrNull()) ?: 0
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return PublicGpuInfo(loadPct = loadPct, curMhz = curMhz, maxMhz = maxMhz)
    }

    private fun readPublicThermalTemps(): Pair<Float?, Float?> {
        val zones = ArrayList<Pair<String, Float>>()
        try {
            val dir = File("/sys/class/thermal")
            val files = dir.listFiles() ?: return null to null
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
            return null to null
        }
        return pickCpuTemp(zones) to pickGpuTemp(zones)
    }

    private fun computeWeightedClockRatio(
        coreFreqs: Map<Int, Int>,
        coreMaxFreqs: Map<Int, Int>,
        isBigLittle: Boolean,
        maxMaxFreq: Int,
    ): Float {
        if (coreFreqs.isEmpty() || coreMaxFreqs.isEmpty() || maxMaxFreq <= 0) return 0.25f
        var wSum = 0.0
        var vSum = 0.0
        for ((idx, cur) in coreFreqs) {
            val mx = coreMaxFreqs[idx] ?: continue
            if (mx <= 0 || cur <= 0) continue
            val ratio = (cur.toDouble() / mx.toDouble()).coerceIn(0.0, 1.0)
            val w = if (isBigLittle) (mx.toDouble() / maxMaxFreq.toDouble()).pow(2.5) else 1.0
            vSum += ratio * w
            wSum += w
        }
        return if (wSum > 0.0) (vSum / wSum).toFloat().coerceIn(0f, 1f) else 0.25f
    }

    private fun estimateVirtualGpuLoad(
        coreLoads: Map<Int, Int>,
        coreFreqs: Map<Int, Int>,
        coreMaxFreqs: Map<Int, Int>,
        isBigLittle: Boolean,
        maxMaxFreq: Int,
        avgClockRatio: Float,
    ): Float {
        val validLoads = coreLoads.filterValues { it >= 0 }
        // No Shizuku / blocked /proc/stat fallback: map weighted CPU clock ratio [0.25..1.0] -> [5..95]
        if (validLoads.isEmpty()) {
            val norm = ((avgClockRatio - 0.25f) / 0.75f).coerceIn(0f, 1f)
            return (5f + norm * 90f).coerceIn(0f, 100f)
        }
        return if (isBigLittle && maxMaxFreq > 0) {
            var wSum = 0.0
            var loadSum = 0.0
            for ((idx, load) in validLoads) {
                val mx = coreMaxFreqs[idx] ?: maxMaxFreq
                val w = (mx.toDouble() / maxMaxFreq.toDouble()).coerceIn(0.25, 1.0).pow(2.5)
                loadSum += load.coerceIn(0, 100) * w
                wSum += w
            }
            val weightedLoad = if (wSum > 0.0) (loadSum / wSum).toFloat() else validLoads.values.average().toFloat()
            val clockPct = (avgClockRatio * 100f).coerceIn(0f, 100f)
            (weightedLoad * 0.72f + clockPct * 0.28f).coerceIn(0f, 100f)
        } else {
            // Symmetric octa-core (e.g. Redmi 5 Plus / SD625): blend top active half + overall avg + clock ratio
            val sortedDesc = validLoads.values.sortedDescending()
            val topCount = (sortedDesc.size / 2).coerceIn(1, 4)
            val topAvg = sortedDesc.take(topCount).average().toFloat()
            val allAvg = sortedDesc.average().toFloat()
            val clockPct = (avgClockRatio * 100f).coerceIn(0f, 100f)
            (topAvg * 0.60f + allAvg * 0.25f + clockPct * 0.15f).coerceIn(0f, 100f)
        }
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

    private fun pickGpuTemp(zones: List<Pair<String, Float>>): Float? {
        if (zones.isEmpty()) return null
        val ignored = listOf("battery", "bms", "usb", "chg", "charger", "pmic", "xo")
        return zones.firstOrNull { (type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("gpu") || t.contains("gpuss") || t.contains("mali") || t.contains("kgsl") || t.contains("adreno") || t.contains("mtktsgpu"))
        }?.second
    }

    private fun pickCpuTempZone(zones: List<Triple<String, String, Float>>): Triple<String, String, Float>? {
        if (zones.isEmpty()) return null
        val ignored = listOf("battery", "bms", "usb", "chg", "charger", "pmic", "gpu", "skin", "xo")
        val p1 = zones.firstOrNull { (_, type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("cpu") || t.contains("tsens") || t.contains("mtktscpu") || t.contains("ap_ntc"))
        }
        if (p1 != null) return p1
        return zones.firstOrNull { (_, type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("soc") || t.contains("big") || t.contains("little") || t.contains("cluster"))
        }
    }

    private fun pickGpuTempZone(zones: List<Triple<String, String, Float>>): Triple<String, String, Float>? {
        if (zones.isEmpty()) return null
        val ignored = listOf("battery", "bms", "usb", "chg", "charger", "pmic", "xo")
        return zones.firstOrNull { (_, type, _) ->
            val t = type.lowercase()
            ignored.none { t.contains(it) } &&
                (t.contains("gpu") || t.contains("gpuss") || t.contains("mali") || t.contains("kgsl") || t.contains("adreno") || t.contains("mtktsgpu"))
        }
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
