package com.wakanakinme.aiservise.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.HardwareHudSampler
import com.wakanakinme.aiservise.overlay.HardwareHudSnapshot
import com.wakanakinme.aiservise.overlay.OverlayService
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.delay

private val GPU_MAX_PRESETS = listOf(
    0, 650, 800, 900, 1000, 1100, 1200,
    1500, 2000, 2500, 3000, 3500, 4000, 4500, 5000,
)

private fun formatGpuMhzLabel(mhz: Int): String = when {
    mhz == 0 -> "Auto"
    mhz < 1000 -> "$mhz"
    mhz % 1000 == 0 -> "${mhz / 1000} GHz"
    else -> String.format(java.util.Locale.US, "%.1f GHz", mhz / 1000f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareVirtualSensorControls(
    prefs: Prefs,
    hud1Active: Boolean,
    testTagPrefix: String,
    onFeedback: (String) -> Unit,
) {
    var virtualOn by remember { mutableStateOf(prefs.hud1VirtualSensors()) }
    var manualGpuMax by remember { mutableIntStateOf(prefs.hud1GpuMaxMhzManual()) }
    var maxInput by remember { mutableStateOf(if (manualGpuMax > 0) manualGpuMax.toString() else "0") }
    var liveSnap by remember { mutableStateOf<HardwareHudSnapshot?>(HardwareHudSampler.latestHudSnapshot) }

    // Keep state in sync if changed elsewhere, and poll live snapshot only while HUD 1 is active
    LaunchedEffect(hud1Active, virtualOn, manualGpuMax) {
        virtualOn = prefs.hud1VirtualSensors()
        manualGpuMax = prefs.hud1GpuMaxMhzManual()
        if (!hud1Active) {
            liveSnap = null
            return@LaunchedEffect
        }
        while (true) {
            liveSnap = HardwareHudSampler.latestHudSnapshot
            delay(1_000L)
        }
    }

    WakanaHairline()

    WakanaSwitchRow(
        title = "Sensor Virtual (Auto-Fallback)",
        subtitle = if (virtualOn) {
            "ON: Prioritaskan sensor asli HP. Jika GPU %, clock GPU, atau suhu CPU/GPU kosong, otomatis hitung estimasi virtual bertanda ~."
        } else {
            "OFF: Murni baca sensor asli saja. Jika diblokir sistem, tampil tanda – tanpa estimasi."
        },
        checked = virtualOn,
        onCheckedChange = { enabled ->
            virtualOn = enabled
            prefs.setHud1VirtualSensors(enabled)
            OverlayService.applyNow()
            onFeedback(
                if (enabled) {
                    "Sensor Virtual aktif (fallback otomatis)."
                } else {
                    "Sensor Virtual mati (murni sensor asli)."
                },
            )
        },
        switchTestTag = "${testTagPrefix}_virtual_switch",
    )

    Spacer(modifier = Modifier.height(6.dp))

    // Live source readout card
    val boxShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(boxShape)
            .background(WakanaPalette.GlassPill)
            .border(1.dp, WakanaPalette.Line, boxShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Status Sumber Data",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        val snap = liveSnap
        if (hud1Active && snap != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SourceChip("GPU %", sourceLabel(snap.gpuLoadPct >= 0, snap.gpuLoadVirtual))
                SourceChip("Clock GPU", sourceLabel(snap.gpuMhz > 0, snap.gpuFreqVirtual))
                SourceChip("Suhu CPU", sourceLabel(snap.cpuTempC >= 0f, snap.cpuTempVirtual))
                SourceChip("Suhu GPU", sourceLabel(snap.gpuTempC >= 0f, snap.gpuTempVirtual))
            }
            val topo = snap.cpuTopologyLabel.ifEmpty { "Auto" }
            val maxTxt = when {
                snap.gpuMaxMhz >= 1000 -> "${formatGpuMhzLabel(snap.gpuMaxMhz)} (${snap.gpuMaxMhz} MHz · ${snap.gpuMaxSource.ifEmpty { "Auto" }})"
                snap.gpuMaxMhz > 0 -> "${snap.gpuMaxMhz} MHz (${snap.gpuMaxSource.ifEmpty { "Auto" }})"
                else -> "Auto"
            }
            Text(
                text = "Topologi CPU: $topo · Batas GPU: $maxTxt",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Silver,
            )
        } else {
            Text(
                text = "Aktifkan Overlay 1 untuk melihat status langsung apakah tiap sensor terbaca Asli atau Virtual (~).",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // GPU Max MHz ceiling (Auto from kernel vs Manual spec override)
    Text(
        text = "Batas Maksimum GPU (MHz)",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "Dipakai saat sistem tidak bisa membaca max_freq asli GPU (contoh: Redmi 5 Plus / SD625 = 650 MHz, Helio = 1000 MHz, atau variasi virtual hingga 5 GHz / 5000 MHz). Pilih Auto (0) untuk membaca dari kernel.",
        style = MaterialTheme.typography.bodySmall,
        color = WakanaPalette.Mist,
    )
    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GPU_MAX_PRESETS.forEach { mhz ->
            val selected = manualGpuMax == mhz
            val label = formatGpuMhzLabel(mhz)
            Surface(
                onClick = {
                    manualGpuMax = mhz
                    maxInput = mhz.toString()
                    prefs.setHud1GpuMaxMhzManual(mhz)
                    OverlayService.applyNow()
                    onFeedback(
                        if (mhz == 0) {
                            "Batas GPU disetel Otomatis (baca dari sistem)."
                        } else {
                            "Batas maksimum GPU dikunci ke ${formatGpuMhzLabel(mhz)} ($mhz MHz)."
                        },
                    )
                },
                shape = RoundedCornerShape(24.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else WakanaPalette.GlassPill,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else WakanaPalette.Line,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_gpu_preset_${mhz}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else WakanaPalette.Silver,
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = maxInput,
            onValueChange = { raw ->
                maxInput = raw.filter { it.isDigit() }.take(4)
            },
            label = { Text("Manual MHz (0 = Auto)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WakanaPalette.LineHi,
                unfocusedBorderColor = WakanaPalette.Line,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = WakanaPalette.Silver,
                focusedLabelColor = WakanaPalette.Silver,
                unfocusedLabelColor = WakanaPalette.Mist,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("${testTagPrefix}_gpu_max_input"),
        )
        Spacer(modifier = Modifier.width(8.dp))
        WakanaButton(
            text = "Simpan",
            primary = false,
            onClick = {
                val parsed = maxInput.trim().toIntOrNull()
                if (parsed == null || (parsed != 0 && parsed !in 200..5000)) {
                    onFeedback("Isi 0 (Auto) atau angka antara 200–5000 MHz (hingga 5 GHz).")
                    return@WakanaButton
                }
                manualGpuMax = parsed
                maxInput = parsed.toString()
                prefs.setHud1GpuMaxMhzManual(parsed)
                OverlayService.applyNow()
                onFeedback(
                    if (parsed == 0) {
                        "Batas GPU disetel Otomatis (baca dari sistem)."
                    } else {
                        "Batas maksimum GPU disimpan: ${formatGpuMhzLabel(parsed)} ($parsed MHz)."
                    },
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("${testTagPrefix}_gpu_max_save_btn"),
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Keterangan: Angka bertanda ~ (mis. ~GPU, ~650MHz, ~41.5°C) berarti hasil estimasi virtual dari topologi core CPU (Big.LITTLE lebih dominan ke core besar; Octa-Core simetris seperti Redmi 5 Plus memakai gabungan core aktif) serta suhu baterai sebagai acuan dasar.",
        style = MaterialTheme.typography.bodySmall,
        color = WakanaPalette.Mist,
        lineHeight = 16.sp,
    )
}

private enum class SensorSource { REAL, VIRTUAL, NONE }

private fun sourceLabel(hasValue: Boolean, isVirtual: Boolean): SensorSource = when {
    !hasValue -> SensorSource.NONE
    isVirtual -> SensorSource.VIRTUAL
    else -> SensorSource.REAL
}

@Composable
private fun SourceChip(label: String, source: SensorSource) {
    val bg: Color
    val border: Color
    val textColor: Color
    val statusText: String
    when (source) {
        SensorSource.REAL -> {
            bg = Color(0x2200E699)
            border = Color(0x6600E699)
            textColor = Color(0xFF9EFFDB)
            statusText = "Asli"
        }
        SensorSource.VIRTUAL -> {
            bg = Color(0x2200D4FF)
            border = Color(0x6600D4FF)
            textColor = Color(0xFF9EEBFF)
            statusText = "Virtual (~)"
        }
        SensorSource.NONE -> {
            bg = Color(0x1FFFFFFF)
            border = WakanaPalette.Line
            textColor = WakanaPalette.Mist
            statusText = "Kosong"
        }
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$label: $statusText",
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
        )
    }
}
