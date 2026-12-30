package com.wakanakinme.aiservise.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakanakinme.aiservise.features.RamDetailsReader
import com.wakanakinme.aiservise.features.RamDetailsSnapshot
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * On-demand RAM, zRAM, Swap, and kernel breakdown card inside Game Space.
 * Reads memory strictly when the user taps "Cek Detail RAM" — zero background polling or battery impact.
 */
@Composable
fun RamDetailsCard(
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<RamDetailsSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun runCheck() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                snapshot = RamDetailsReader.read(context)
            } catch (_: Throwable) {
                onToast("Gagal membaca detail RAM")
            } finally {
                loading = false
            }
        }
    }

    WakanaCard(modifier = modifier) {
        WakanaSectionTitle("Detail Lengkap RAM, zRAM & Swap")
        Text(
            text = "Hanya dibaca saat tombol ditekan (tidak jalan di latar belakang, 0% beban saat ditutup).",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(10.dp))

        val snap = snapshot
        if (snap == null) {
            WakanaButton(
                text = if (loading) "Membaca RAM..." else "Cek Detail RAM Sekarang",
                primary = true,
                enabled = !loading,
                onClick = { runCheck() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gamespace_check_ram_details_btn"),
            )
            if (loading) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(
                        text = "Mengambil data kernel, zRAM & swap...",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }
            }
        } else {
            val timeStr = remember(snap.measuredAtMs) {
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(snap.measuredAtMs))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Terakhir dicek: $timeStr",
                    fontSize = 11.sp,
                    color = WakanaPalette.Mist,
                )
                val badgeColor = if (snap.hasShellDetail) Color(0xFF00E699) else Color(0xFFFFB347)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(0.7.dp, badgeColor.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (snap.hasShellDetail) "Kernel + Shizuku/Root" else "Kernel Dasar",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1. RAM Fisik (Standard Android / MemTotal - MemAvailable)
            RamPoolHeader(
                title = "RAM Fisik (Aktif)",
                rightLabel = "${RamDetailsReader.formatGbShort(snap.activeUsedKb)} / ${RamDetailsReader.formatGbShort(snap.activeTotalKb)}",
                fraction = snap.activeUsedFraction,
                barColor = if (snap.lowMemory || snap.activeUsedFraction > 0.85f) Color(0xFFFF7A7A) else Color(0xFF7CD1FF),
            )
            Spacer(modifier = Modifier.height(6.dp))
            RamInfoRow("Total RAM Fisik", RamDetailsReader.formatKb(snap.activeTotalKb))
            RamInfoRow("Terpakai (Info HP)", RamDetailsReader.formatKb(snap.activeUsedKb), Color(0xFFEAF3FF))
            RamInfoRow("Tersedia (MemAvailable)", RamDetailsReader.formatKb(snap.activeAvailKb), Color(0xFF00E699))
            if (snap.memFreeKb > 0L) RamInfoRow("Bebas Murni (MemFree)", RamDetailsReader.formatKb(snap.memFreeKb))
            if (snap.cachedKb > 0L) RamInfoRow("Cache File / App (Cached)", RamDetailsReader.formatKb(snap.cachedKb))
            if (snap.buffersKb > 0L) RamInfoRow("Buffer Disk (Buffers)", RamDetailsReader.formatKb(snap.buffersKb))
            if (snap.anonPagesKb > 0L) RamInfoRow("Memori App (AnonPages)", RamDetailsReader.formatKb(snap.anonPagesKb))
            if (snap.shmemKb > 0L) RamInfoRow("Shared / GPU (Shmem)", RamDetailsReader.formatKb(snap.shmemKb))
            if (snap.slabKb > 0L) {
                RamInfoRow(
                    "Kernel Slab (Reclaim/Unreclaim)",
                    "${RamDetailsReader.formatKb(snap.slabKb)}",
                )
            }
            if (snap.sReclaimableKb > 0L || snap.sUnreclaimKb > 0L) {
                RamInfoRow(
                    "  • Reclaim / Unreclaim",
                    "${RamDetailsReader.formatKb(snap.sReclaimableKb)} / ${RamDetailsReader.formatKb(snap.sUnreclaimKb)}",
                )
            }
            if (snap.pageTablesKb > 0L) RamInfoRow("Page Tables", RamDetailsReader.formatKb(snap.pageTablesKb))
            if (snap.kernelStackKb > 0L) RamInfoRow("Kernel Stack", RamDetailsReader.formatKb(snap.kernelStackKb))
            if (snap.amThresholdKb > 0L) {
                RamInfoRow(
                    "Batas RAM Rendah",
                    RamDetailsReader.formatKb(snap.amThresholdKb) + if (snap.lowMemory) " (Rendah!)" else "",
                )
            }

            // 2. Swap & zRAM
            WakanaHairline()
            if (snap.swapTotalKb > 0L || snap.hasZramInfo || snap.swapDevices.isNotEmpty()) {
                val totalSwapKb = if (snap.swapTotalKb > 0L) snap.swapTotalKb else snap.dumpZramSwapTotalKb
                val usedSwapKb = if (snap.swapTotalKb > 0L) snap.swapUsedKb else snap.dumpZramSwapUsedKb
                val freeSwapKb = (totalSwapKb - usedSwapKb).coerceAtLeast(0L)
                val swapFrac = if (totalSwapKb > 0L) (usedSwapKb.toFloat() / totalSwapKb.toFloat()).coerceIn(0f, 1f) else 0f
                RamPoolHeader(
                    title = "Swap & zRAM",
                    rightLabel = "${RamDetailsReader.formatGbShort(usedSwapKb)} / ${RamDetailsReader.formatGbShort(totalSwapKb)}",
                    fraction = swapFrac,
                    barColor = Color(0xFFB39DFF),
                )
                Spacer(modifier = Modifier.height(6.dp))
                RamInfoRow("Total Swap (Semua)", RamDetailsReader.formatKb(totalSwapKb))
                RamInfoRow("Swap Terpakai", RamDetailsReader.formatKb(usedSwapKb), Color(0xFFD9CCFF))
                RamInfoRow("Swap Kosong", RamDetailsReader.formatKb(freeSwapKb))

                if (snap.zramDiskBytes > 0L) {
                    RamInfoRow("Kapasitas zRAM", RamDetailsReader.formatBytes(snap.zramDiskBytes))
                }
                if (snap.zramMemUsedBytes > 0L) {
                    RamInfoRow("zRAM Pakai RAM Fisik", RamDetailsReader.formatBytes(snap.zramMemUsedBytes), Color(0xFFFFCE6B))
                } else if (snap.dumpZramPhysKb > 0L) {
                    RamInfoRow("zRAM Pakai RAM Fisik", RamDetailsReader.formatKb(snap.dumpZramPhysKb), Color(0xFFFFCE6B))
                }
                if (snap.zramOrigBytes > 0L) {
                    RamInfoRow("Data Asli di zRAM", RamDetailsReader.formatBytes(snap.zramOrigBytes))
                } else if (snap.dumpZramSwapUsedKb > 0L) {
                    RamInfoRow("Data di zRAM Swap", RamDetailsReader.formatKb(snap.dumpZramSwapUsedKb))
                }
                if (snap.zramComprBytes > 0L) {
                    RamInfoRow("Ukuran Terkompresi", RamDetailsReader.formatBytes(snap.zramComprBytes))
                }
                if (snap.zramRatio > 0f) {
                    RamInfoRow("Rasio Kompresi zRAM", String.format(Locale.US, "%.2fx", snap.zramRatio))
                }

                if (snap.swapDevices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Daftar Perangkat Swap (/proc/swaps)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCDE0F8),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    snap.swapDevices.forEach { dev ->
                        val shortName = dev.path.substringAfterLast('/')
                        val tag = if (shortName.contains("zram", ignoreCase = true)) {
                            "zRAM"
                        } else if (dev.type.equals("file", ignoreCase = true)) {
                            "Ekspansi/File"
                        } else {
                            dev.type
                        }
                        RamInfoRow(
                            "$shortName ($tag)",
                            "${dev.usedMb} / ${dev.sizeMb} MB",
                        )
                    }
                }
            } else {
                Text(
                    text = "Swap & zRAM",
                    style = MaterialTheme.typography.titleSmall,
                    color = WakanaPalette.White,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "HP ini tidak melaporkan swap/zRAM aktif atau memerlukan Shizuku/Root untuk detail zRAM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }

            // 3. dumpsys meminfo Breakdown (when Shizuku/Root enabled)
            if (snap.hasDumpsysSummary) {
                WakanaHairline()
                Text(
                    text = "Rincian Android (dumpsys meminfo)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = WakanaPalette.White,
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (snap.dumpTotalRamKb > 0L) RamInfoRow("Total RAM", RamDetailsReader.formatKb(snap.dumpTotalRamKb))
                if (snap.dumpUsedRamKb > 0L) {
                    RamInfoRow("Used RAM (PSS + Kernel)", RamDetailsReader.formatKb(snap.dumpUsedRamKb), Color(0xFFFFCE6B))
                }
                if (snap.dumpUsedPssKb > 0L) RamInfoRow("  • Used PSS (Aktif)", RamDetailsReader.formatKb(snap.dumpUsedPssKb))
                if (snap.dumpUsedKernelKb > 0L) RamInfoRow("  • Kernel & Buffer", RamDetailsReader.formatKb(snap.dumpUsedKernelKb))
                if (snap.dumpFreeRamKb > 0L) RamInfoRow("Free RAM (Total)", RamDetailsReader.formatKb(snap.dumpFreeRamKb), Color(0xFF00E699))
                if (snap.dumpCachedPssKb > 0L) RamInfoRow("  • Cached PSS (App tidur)", RamDetailsReader.formatKb(snap.dumpCachedPssKb))
                if (snap.dumpCachedKernelKb > 0L) RamInfoRow("  • Cached Kernel", RamDetailsReader.formatKb(snap.dumpCachedKernelKb))
                if (snap.dumpFreeOnlyKb > 0L) RamInfoRow("  • Free Kosong", RamDetailsReader.formatKb(snap.dumpFreeOnlyKb))
                if (snap.dumpLostRamKb > 0L) RamInfoRow("Lost RAM (DMA/Driver)", RamDetailsReader.formatKb(snap.dumpLostRamKb))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Catatan: 'Used RAM' dumpsys bisa lebih tinggi dari 'Terpakai (Info HP)' karena dumpsys ikut menghitung sebagian zRAM/SwapPss & buffer kernel penuh.",
                    fontSize = 10.5.sp,
                    color = WakanaPalette.Mist,
                )
            } else if (!snap.hasShellDetail) {
                WakanaHairline()
                Text(
                    text = "Aktifkan Shizuku atau Root untuk melihat rincian zRAM fisik, daftar /proc/swaps (RAM Expansion), dan breakdown dumpsys meminfo.",
                    fontSize = 11.sp,
                    color = WakanaPalette.Mist,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WakanaButton(
                    text = if (loading) "Membaca..." else "Cek Ulang",
                    primary = true,
                    enabled = !loading,
                    onClick = { runCheck() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gamespace_recheck_ram_details_btn"),
                )
                WakanaButton(
                    text = "Tutup",
                    primary = false,
                    onClick = { snapshot = null },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gamespace_close_ram_details_btn"),
                )
            }
        }
    }
}

@Composable
private fun RamPoolHeader(
    title: String,
    rightLabel: String,
    fraction: Float,
    barColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = WakanaPalette.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = rightLabel,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = barColor,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x26FFFFFF)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(barColor),
            )
        }
    }
}

@Composable
private fun RamInfoRow(
    label: String,
    value: String,
    valueColor: Color = WakanaPalette.White,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = WakanaPalette.Mist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
        )
    }
}
