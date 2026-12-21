package com.wakanakinme.aiservise.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors

/**
 * Searchable app picker allowing users to choose which apps/games appear inside Game Space Slot.
 */
@Composable
fun GameSpacePickerDialog(
    allApps: List<LauncherAppEntry>,
    selectedPkgs: Set<String>,
    onTogglePkg: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var onlySelected by remember { mutableStateOf(false) }

    val filtered = remember(allApps, query, selectedPkgs, onlySelected) {
        val q = query.trim().lowercase()
        allApps
            .filter { app ->
                val matchFilter = !onlySelected || app.packageName in selectedPkgs
                val matchQuery = q.isEmpty() ||
                    app.label.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
                matchFilter && matchQuery
            }
            .sortedWith(
                compareByDescending<LauncherAppEntry> { it.packageName in selectedPkgs }
                    .thenBy { it.label.lowercase() },
            )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xEB10151F))
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(listOf(Color(0x9EFFFFFF), Color(0x28FFFFFF))),
                    shape = RoundedCornerShape(26.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Pilih Game untuk Slot",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = "${selectedPkgs.size} terpilih · hanya yang dicentang tampil di Game Space",
                        fontSize = 11.sp,
                        color = Color(0xBFFFFFFF),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (onlySelected) Color(0xF0FFFFFF) else Color(0x24FFFFFF))
                            .border(0.7.dp, Color(0x66FFFFFF), CircleShape)
                            .clickable { onlySelected = !onlySelected }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("game_picker_filter_selected"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (onlySelected) "Terpilih (${selectedPkgs.size})" else "Semua",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (onlySelected) Color(0xFF0B0E14) else Color.White,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = Color.White,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari nama game atau paket…", color = Color(0x88FFFFFF)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color(0xCCFFFFFF),
                    )
                },
                singleLine = true,
                colors = wakanaFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("game_picker_search"),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Tidak ada aplikasi yang cocok.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xAAFFFFFF),
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = app.packageName in selectedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (checked) Color(0x28FFFFFF) else Color(0x10FFFFFF))
                                .clickable { onTogglePkg(app.packageName, !checked) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("game_picker_row_${app.packageName}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    fontSize = 10.5.sp,
                                    color = Color(0x88FFFFFF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onTogglePkg(app.packageName, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Color(0xF0FFFFFF),
                                    uncheckedColor = Color(0x88FFFFFF),
                                    checkmarkColor = Color(0xFF0B0E14),
                                ),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xF0FFFFFF))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .testTag("game_picker_done_btn"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Selesai",
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0B0E14),
                    )
                }
            }
        }
    }
}

@Composable
fun GameSpaceSettingsDialog(
    autoOverlay: Boolean,
    autoHud1: Boolean,
    autoLowLatency: Boolean,
    clearRamOnLaunch: Boolean,
    hasOverlayPerm: Boolean,
    hasA11yPerm: Boolean,
    onToggleAutoOverlay: (Boolean) -> Unit,
    onToggleAutoHud1: (Boolean) -> Unit,
    onToggleAutoLowLatency: (Boolean) -> Unit,
    onToggleClearRam: (Boolean) -> Unit,
    onOpenOverlayPerm: () -> Unit,
    onOpenA11yPerm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .heightIn(max = 350.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xEB10151F))
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(listOf(Color(0x9EFFFFFF), Color(0x28FFFFFF))),
                    shape = RoundedCornerShape(26.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Pengaturan Game Space",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlassDialogSwitchRow(
                    title = "Auto-tampil Bola Overlay",
                    subtitle = "Tampilkan overlay FPS otomatis saat buka Game Space & game slot.",
                    checked = autoOverlay,
                    onCheckedChange = onToggleAutoOverlay,
                )
                GlassDialogSwitchRow(
                    title = "Auto-tampil HUD Monitor",
                    subtitle = "Otomatis muncul setiap buka game slot, meski di luar Game Space.",
                    checked = autoHud1,
                    onCheckedChange = onToggleAutoHud1,
                )
                GlassDialogSwitchRow(
                    title = "Auto-aktif Wi-Fi Low-Latency",
                    subtitle = "Jaga ping stabil ketika game di slot dibuka.",
                    checked = autoLowLatency,
                    onCheckedChange = onToggleAutoLowLatency,
                )
                GlassDialogSwitchRow(
                    title = "Bersihkan RAM saat buka game",
                    subtitle = "Tutup proses latar ringan sebelum masuk game.",
                    checked = clearRamOnLaunch,
                    onCheckedChange = onToggleClearRam,
                )
                Spacer(modifier = Modifier.height(4.dp))
                GlassPermRow(
                    title = "Izin Tampil di Atas Aplikasi Lain",
                    ok = hasOverlayPerm,
                    actionLabel = "Izinkan",
                    onAction = onOpenOverlayPerm,
                )
                GlassPermRow(
                    title = "Aksesibilitas (deteksi game dari luar)",
                    ok = hasA11yPerm,
                    actionLabel = "Aktifkan",
                    onAction = onOpenA11yPerm,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun GameSpaceRemoveConfirmDialog(
    appLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF010151F))
                .border(0.85.dp, Color(0x70FFFFFF), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Hapus dari slot?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                text = "$appLabel akan dikeluarkan dari daftar Game Space Slot (aplikasinya tetap terpasang di HP).",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xCCFFFFFF),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = Color(0xCCFFFFFF))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xF0FFFFFF))
                        .clickable(onClick = onConfirm)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("game_space_confirm_remove_btn"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Hapus", fontWeight = FontWeight.SemiBold, color = Color(0xFF0B0E14))
                }
            }
        }
    }
}

@Composable
private fun GlassDialogSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x16FFFFFF))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = Color(0xA8FFFFFF),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0B0E14),
                checkedTrackColor = Color(0xF0FFFFFF),
                uncheckedThumbColor = Color(0xCCFFFFFF),
                uncheckedTrackColor = Color(0x28FFFFFF),
            ),
        )
    }
}

@Composable
private fun GlassPermRow(
    title: String,
    ok: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x12FFFFFF))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (ok) "Aktif ✓" else "Belum aktif",
                fontSize = 10.5.sp,
                color = if (ok) Color(0xFF8EF0B8) else Color(0xFFFFCF86),
            )
        }
        if (!ok) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(Color(0xF0FFFFFF))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0B0E14),
                )
            }
        }
    }
}
