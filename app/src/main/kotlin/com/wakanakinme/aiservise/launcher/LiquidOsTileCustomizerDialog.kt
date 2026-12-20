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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors

/**
 * Customizes LiquidOS Control Center tiles (show/hide + reorder) and Status Bar options
 * (Battery Capsule / Percentage / Compact, Dual SIM, Network Speed).
 */
@Composable
fun LiquidOsTileCustomizerDialog(
    adaptive: OriginAdaptiveColors,
    orderedTiles: List<LiquidTileMeta>,
    hiddenTileIds: Set<String>,
    batteryStyle: Int,
    showNetSpeed: Boolean,
    showDualSim: Boolean,
    onChangeBatteryStyle: (Int) -> Unit,
    onToggleNetSpeed: (Boolean) -> Unit,
    onToggleDualSim: (Boolean) -> Unit,
    onToggleTileVisible: (String, Boolean) -> Unit,
    onMoveTile: (String, Int) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xE80C1016),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Atur Tile & Status Bar",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset bawaan",
                        tint = adaptive.accent,
                    )
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "header_status") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Gaya Baterai Status Bar (OriginOS 7)",
                            style = MaterialTheme.typography.labelMedium,
                            color = adaptive.accent,
                        )
                        WakanaSegmented(
                            options = listOf("Kapsul", "Persen", "Kompak"),
                            selectedIndex = batteryStyle.coerceIn(0, 2),
                            onSelected = onChangeBatteryStyle,
                            testTagPrefix = "liquid_batt_style",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Indikator Dual SIM", fontSize = 12.sp, color = Color.White)
                            Switch(
                                checked = showDualSim,
                                onCheckedChange = onToggleDualSim,
                                colors = SwitchDefaults.colors(checkedTrackColor = adaptive.accent),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Kecepatan Jaringan Live", fontSize = 12.sp, color = Color.White)
                            Switch(
                                checked = showNetSpeed,
                                onCheckedChange = onToggleNetSpeed,
                                colors = SwitchDefaults.colors(checkedTrackColor = adaptive.accent),
                            )
                        }
                        Text(
                            text = "Catatan Arsitektur: LiquidOS berjalan sebagai 2 lapis (Lapisan 1: Launcher UI; Lapisan 2: Shizuku/ADB/Root). Launcher biasa tidak bisa mengganti status bar bawaan XOS secara permanen.",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = Color(0x99FFFFFF),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pilih & Urutkan Tile Control Center (${orderedTiles.size - hiddenTileIds.size}/${orderedTiles.size} tampil)",
                            style = MaterialTheme.typography.labelMedium,
                            color = adaptive.accent,
                        )
                    }
                }

                itemsIndexed(orderedTiles, key = { _, tile -> tile.id }) { idx, tile ->
                    val visible = tile.id !in hiddenTileIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (visible) Color(0x22FFFFFF) else Color(0x10FFFFFF))
                            .border(
                                width = 0.8.dp,
                                color = if (visible) adaptive.accent.copy(alpha = 0.4f) else Color(0x22FFFFFF),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = visible,
                            onCheckedChange = { checked -> onToggleTileVisible(tile.id, checked) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = adaptive.accent,
                                checkmarkColor = Color(0xFF0A1422),
                                uncheckedColor = Color(0x88FFFFFF),
                            ),
                        )
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = null,
                            tint = if (visible) adaptive.accent else Color(0x70FFFFFF),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tile.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (visible) Color.White else Color(0x88FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tile.category} · ${tile.subtitleHint}",
                                fontSize = 9.5.sp,
                                color = Color(0x99FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onMoveTile(tile.id, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Naik",
                                tint = if (idx > 0) Color.White else Color(0x38FFFFFF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMoveTile(tile.id, +1) },
                            enabled = idx < orderedTiles.lastIndex,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Turun",
                                tint = if (idx < orderedTiles.lastIndex) Color.White else Color(0x38FFFFFF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("liquid_tile_customizer_done"),
            ) {
                Text("Selesai", color = adaptive.accent, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

/**
 * Dialog allowing users to choose which apps stay running during Ultra Power extreme mode (60 Hz).
 * Dialer, SystemUI, Wakana, and Shizuku are always kept safe automatically.
 */
@Composable
fun UltraPowerAppPickerDialog(
    adaptive: OriginAdaptiveColors,
    allApps: List<LauncherAppEntry>,
    selectedPkgs: Set<String>,
    onTogglePkg: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(allApps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xE80C1016),
        title = {
            Text(
                text = "Aplikasi Pilihan Ultra Power (${selectedPkgs.size})",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Telepon, Wakana, Shizuku & sistem inti tetap aktif demi keamanan. Aplikasi lain yang tidak dicentang akan dihentikan saat Ultra Power aktif (butuh Shizuku/Root).",
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = Color(0xB8FFFFFF),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari aplikasi...", fontSize = 12.sp) },
                    singleLine = true,
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = app.packageName in selectedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) LiquidOsSystemEngine.ULTRA_POWER_COLOR.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                                .clickable { onTogglePkg(app.packageName, !checked) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onTogglePkg(app.packageName, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = LiquidOsSystemEngine.ULTRA_POWER_COLOR,
                                    checkmarkColor = Color(0xFF0A1422),
                                ),
                            )
                            Image(
                                bitmap = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = app.label,
                                fontSize = 12.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Simpan", color = LiquidOsSystemEngine.ULTRA_POWER_COLOR, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
