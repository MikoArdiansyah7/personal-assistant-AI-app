package com.wakanakinme.aiservise.launcher

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.ui.theme.WakanaPalette

/**
 * Clean, text-free full-screen viewer for the Clean Photo Widget.
 *
 * - Tap anywhere freely to dismiss straight back to normal.
 * - Tiny translucent icon-only button in the bottom-right toggles between
 *   full uncropped view (Fit) and full-bleed screen fill (Crop).
 * - Supports pinch-to-zoom & pan for inspecting details.
 */
@Composable
fun CleanPhotoFullViewerDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var viewMode by remember { mutableIntStateOf(prefs.launcherCleanPhotoViewerMode()) } // 0 = Fit, 1 = Crop
    var zoom by remember { mutableFloatStateOf(1f) }
    var offX by remember { mutableFloatStateOf(0f) }
    var offY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onDismiss() },
                        onDoubleTap = {
                            if (zoom > 1.05f) {
                                zoom = 1f
                                offX = 0f
                                offY = 0f
                            } else {
                                zoom = 2.2f
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                        zoom = nextZoom
                        if (nextZoom <= 1.02f) {
                            offX = 0f
                            offY = 0f
                        } else {
                            val maxX = size.width * (nextZoom - 1f) * 0.5f
                            val maxY = size.height * (nextZoom - 1f) * 0.5f
                            offX = (offX + pan.x).coerceIn(-maxX, maxX)
                            offY = (offY + pan.y).coerceIn(-maxY, maxY)
                        }
                    }
                }
                .testTag("clean_photo_full_viewer"),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = "Tampilan penuh foto",
                contentScale = if (viewMode == 1) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = offX
                        translationY = offY
                    },
            )

            // Subtle icon-only Fit / Crop toggle pill (zero text clutter)
            Surface(
                color = Color(0x66080B12),
                shape = CircleShape,
                border = BorderStroke(1.dp, Color(0x44FFFFFF)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 26.dp),
            ) {
                IconButton(
                    onClick = {
                        val next = if (viewMode == 0) 1 else 0
                        viewMode = next
                        zoom = 1f
                        offX = 0f
                        offY = 0f
                        prefs.setLauncherCleanPhotoViewerMode(next)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("clean_photo_viewer_mode_toggle"),
                ) {
                    Icon(
                        imageVector = if (viewMode == 0) Icons.Rounded.Crop else Icons.Rounded.FitScreen,
                        contentDescription = if (viewMode == 0) "Isi layar (Crop)" else "Tampilkan utuh",
                        tint = WakanaPalette.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
