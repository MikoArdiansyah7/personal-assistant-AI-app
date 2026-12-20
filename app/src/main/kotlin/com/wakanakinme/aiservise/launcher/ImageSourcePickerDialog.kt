package com.wakanakinme.aiservise.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakanakinme.aiservise.ui.theme.WakanaPalette

enum class ImagePickTarget(val dialogTitle: String) {
    WALLPAPER("Pilih Sumber Wallpaper"),
    WIDGET_PHOTO("Pilih Sumber Foto Widget"),
    CLEAN_PHOTO("Pilih Sumber Foto Bersih"),
}

/**
 * Lets the user pick an image either from:
 * - System File Manager (OpenDocument with image MIME filter), which reveals ALL image files
 *   across every folder on the phone (Download, Telegram, Discord, .nomedia, SD card), OR
 * - Android Photo Picker (PickVisualMedia ImageOnly), for fast gallery browsing.
 *
 * Requires zero storage permissions and is 100% Google Play Policy compliant.
 */
@Composable
fun ImageSourcePickerDialog(
    target: ImagePickTarget,
    onPickFromFiles: () -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF510141C),
        title = {
            Text(
                text = target.dialogTitle,
                color = WakanaPalette.White,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Kalau foto tidak muncul di Galeri (misal dari Download, Telegram, atau folder tersembunyi), pilih \"Semua File & Folder\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                SourceOptionCard(
                    icon = Icons.Rounded.FolderOpen,
                    accent = Color(0xFF7FD0FF),
                    title = "Semua File & Folder",
                    subtitle = "Buka pengelola file HP — lihat semua foto tanpa harus masuk galeri",
                    testTag = "img_source_all_files",
                    onClick = {
                        onDismiss()
                        onPickFromFiles()
                    },
                )
                SourceOptionCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    accent = Color(0xFFFF9CE3),
                    title = "Galeri Foto",
                    subtitle = "Pilih cepat dari album & foto terbaru di galeri",
                    testTag = "img_source_gallery",
                    onClick = {
                        onDismiss()
                        onPickFromGallery()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = WakanaPalette.Mist)
            }
        },
    )
}

@Composable
private fun SourceOptionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WakanaPalette.White,
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = WakanaPalette.Mist,
                )
            }
        }
    }
}
