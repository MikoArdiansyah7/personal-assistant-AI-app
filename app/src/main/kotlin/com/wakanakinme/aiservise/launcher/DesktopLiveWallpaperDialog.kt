package com.wakanakinme.aiservise.launcher

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.WakanaSwitchRow
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlin.math.roundToInt

/**
 * Shared eco-mode Live Wallpaper Folder configuration dialog used by both
 * Desktop Mode and Wakana's Launcher settings card.
 */
@Composable
fun DesktopLiveWallpaperDialog(
    state: DesktopWallpaperState,
    mediaCount: Int?,
    ecoPauseReason: String?,
    onStateChanged: (DesktopWallpaperState) -> Unit,
    onRefreshFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            DesktopLiveWallpaperScanner.persistFolderPermission(context, treeUri)
            val name = DesktopLiveWallpaperScanner.resolveFolderDisplayName(context, treeUri)
            val uriStr = treeUri.toString()
            prefs.setDesktopLiveWpFolderUri(uriStr)
            prefs.setDesktopLiveWpFolderName(name)
            prefs.setDesktopLiveWpEnabled(true)
            val next = state.copy(
                enabled = true,
                folderUri = uriStr,
                folderName = name,
            )
            onStateChanged(next)
            onRefreshFolder()
            Toast.makeText(context, "Folder Live Wallpaper: $name", Toast.LENGTH_SHORT).show()
        }
    }

    val intervalOptions = remember { listOf(10, 20, 45, 90) }
    val intervalLabels = remember { listOf("10 dtk", "20 dtk", "45 dtk", "90 dtk") }
    val selectedIntervalIdx = remember(state.intervalSec) {
        intervalOptions.indexOfFirst { it >= state.intervalSec }.let {
            if (it >= 0) it else intervalOptions.lastIndex
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF510141C),
        title = {
            Text(
                text = "Live Wallpaper Desktop (Folder)",
                color = WakanaPalette.White,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Baca foto/video langsung dari folder tanpa izin penyimpanan penuh. Mode Hemat Ekstra memakai RAM 50% lebih kecil (RGB_565, ≤1280px) & menjeda otomatis saat menu terbuka atau hemat daya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )

                WakanaSwitchRow(
                    title = "Aktifkan Live Wallpaper Folder",
                    subtitle = when {
                        state.folderUri.isBlank() -> "Belum ada folder dipilih"
                        mediaCount != null && mediaCount == 0 -> "${state.folderName} · 0 media cocok"
                        mediaCount != null && ecoPauseReason != null -> "${state.folderName} · $mediaCount file · Dijeda ($ecoPauseReason)"
                        mediaCount != null -> "${state.folderName} · $mediaCount file siap"
                        else -> state.folderName.ifBlank { "Folder tersimpan" }
                    },
                    checked = state.enabled,
                    onCheckedChange = { on ->
                        if (on && state.folderUri.isBlank()) {
                            folderPicker.launch(null)
                        } else {
                            prefs.setDesktopLiveWpEnabled(on)
                            onStateChanged(state.copy(enabled = on))
                        }
                    },
                    switchTestTag = "desktop_live_wp_enable_switch",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WakanaButton(
                        text = if (state.folderUri.isBlank()) "Pilih Folder" else "Ganti Folder",
                        primary = true,
                        onClick = { folderPicker.launch(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("desktop_live_wp_pick_folder_btn"),
                    )
                    if (state.folderUri.isNotBlank()) {
                        WakanaButton(
                            text = "Hapus",
                            primary = false,
                            onClick = {
                                prefs.clearDesktopLiveWpFolder()
                                onStateChanged(
                                    state.copy(
                                        enabled = false,
                                        folderUri = "",
                                        folderName = "",
                                    ),
                                )
                                onRefreshFolder()
                                Toast.makeText(context, "Folder Live Wallpaper dihapus", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("desktop_live_wp_clear_folder_btn"),
                        )
                    }
                }

                WakanaHairline()

                Text(
                    text = "Profil Hemat RAM / CPU / Baterai",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.Mist,
                )
                WakanaSegmented(
                    options = listOf("Hemat Ekstra", "Seimbang"),
                    selectedIndex = state.ecoMode.coerceIn(0, 1),
                    onSelected = { idx ->
                        prefs.setDesktopLiveWpEcoMode(idx)
                        onStateChanged(state.copy(ecoMode = idx))
                    },
                    testTagPrefix = "desktop_live_wp_eco",
                )

                Text(
                    text = "Filter Isi Folder",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.Mist,
                )
                WakanaSegmented(
                    options = listOf("Semua", "Foto", "Video"),
                    selectedIndex = state.mediaFilter.coerceIn(0, 2),
                    onSelected = { idx ->
                        prefs.setDesktopLiveWpMediaFilter(idx)
                        onStateChanged(state.copy(mediaFilter = idx))
                    },
                    testTagPrefix = "desktop_live_wp_filter",
                )

                Text(
                    text = "Interval Ganti Foto (Slideshow)",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.Mist,
                )
                WakanaSegmented(
                    options = intervalLabels,
                    selectedIndex = selectedIntervalIdx,
                    onSelected = { idx ->
                        val sec = intervalOptions[idx]
                        prefs.setDesktopLiveWpIntervalSec(sec)
                        onStateChanged(state.copy(intervalSec = sec))
                    },
                    testTagPrefix = "desktop_live_wp_interval",
                )

                WakanaSwitchRow(
                    title = "Jeda saat Hemat Daya / Baterai ≤15%",
                    subtitle = "Hentikan pemutaran video & timer slideshow saat baterai menipis.",
                    checked = state.pauseLowPower,
                    onCheckedChange = { on ->
                        prefs.setDesktopLiveWpPauseLowPower(on)
                        onStateChanged(state.copy(pauseLowPower = on))
                    },
                    switchTestTag = "desktop_live_wp_low_power_switch",
                )

                WakanaSwitchRow(
                    title = "Jeda Video saat Menu Terbuka",
                    subtitle = "Mengurangi beban CPU/GPU ketika Start Menu atau dialog tampil.",
                    checked = state.pauseOnMenu,
                    onCheckedChange = { on ->
                        prefs.setDesktopLiveWpPauseOnMenu(on)
                        onStateChanged(state.copy(pauseOnMenu = on))
                    },
                    switchTestTag = "desktop_live_wp_pause_menu_switch",
                )

                WakanaSwitchRow(
                    title = "Urutan Acak (Shuffle)",
                    subtitle = "Acak foto/video dari folder setiap pergantian.",
                    checked = state.shuffle,
                    onCheckedChange = { on ->
                        prefs.setDesktopLiveWpShuffle(on)
                        onStateChanged(state.copy(shuffle = on))
                    },
                    switchTestTag = "desktop_live_wp_shuffle_switch",
                )

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Gelapkan Latar untuk Kontras Ikon: ${state.scrimPct}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = WakanaPalette.Mist,
                )
                Slider(
                    value = state.scrimPct.toFloat(),
                    onValueChange = { v ->
                        val pct = v.roundToInt().coerceIn(0, 70)
                        prefs.setDesktopLiveWpScrimPct(pct)
                        onStateChanged(state.copy(scrimPct = pct))
                    },
                    valueRange = 0f..70f,
                    colors = SliderDefaults.colors(
                        thumbColor = WakanaPalette.White,
                        activeTrackColor = Color(0xFF7FD0FF),
                        inactiveTrackColor = Color(0x33FFFFFF),
                    ),
                    modifier = Modifier.testTag("desktop_live_wp_scrim_slider"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai", color = WakanaPalette.White)
            }
        },
    )
}
