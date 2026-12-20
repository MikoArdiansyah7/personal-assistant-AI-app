package com.wakanakinme.aiservise.launcher

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlin.math.min

data class CropAspectOption(
    val label: String,
    /** width / height; null means keep photo's native aspect ratio */
    val ratio: Float?,
)

val WALLPAPER_CROP_OPTIONS = listOf(
    CropAspectOption("HP (9:19)", 9f / 19f),
    CropAspectOption("DeX (16:9)", 16f / 9f),
    CropAspectOption("Kotak", 1f),
    CropAspectOption("Asli", null),
)

val CLEAN_PHOTO_CROP_OPTIONS = listOf(
    CropAspectOption("4×4", 1f),
    CropAspectOption("4×6", 4f / 6f),
    CropAspectOption("6×4", 6f / 4f),
    CropAspectOption("Asli", null),
)

/**
 * Interactive pinch-to-zoom & drag-to-pan manual crop dialog used by both
 * custom Launcher/DeX wallpapers and the clean Photo Widget.
 */
@Composable
fun ImageCropDialog(
    sourceBitmap: Bitmap,
    title: String,
    aspectOptions: List<CropAspectOption>,
    initialAspectIndex: Int = 0,
    allowKeepFull: Boolean = false,
    onConfirmCrop: (Bitmap) -> Unit,
    onKeepFull: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val srcAspect = remember(sourceBitmap) {
        (sourceBitmap.width.toFloat() / sourceBitmap.height.toFloat().coerceAtLeast(1f)).coerceIn(0.25f, 4f)
    }
    var selectedIdx by remember(aspectOptions, initialAspectIndex) {
        mutableIntStateOf(initialAspectIndex.coerceIn(0, aspectOptions.lastIndex))
    }
    val targetAspect = aspectOptions.getOrNull(selectedIdx)?.ratio ?: srcAspect

    var scale by remember(selectedIdx) { mutableFloatStateOf(1f) }
    var panXNorm by remember(selectedIdx) { mutableFloatStateOf(0f) }
    var panYNorm by remember(selectedIdx) { mutableFloatStateOf(0f) }

    // Maximum allowed normalized pan so the photo always covers the entire crop frame
    fun maxPanFor(currentScale: Float): Pair<Float, Float> {
        val safeS = currentScale.coerceIn(1f, 6f)
        val xOverflow = if (srcAspect > targetAspect) {
            ((srcAspect / targetAspect) * safeS - 1f) * 0.5f
        } else {
            (safeS - 1f) * 0.5f
        }
        val yOverflow = if (srcAspect < targetAspect) {
            ((targetAspect / srcAspect) * safeS - 1f) * 0.5f
        } else {
            (safeS - 1f) * 0.5f
        }
        return xOverflow.coerceAtLeast(0f) to yOverflow.coerceAtLeast(0f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF507090F))
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Top action header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("crop_cancel_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Batal crop",
                            tint = WakanaPalette.White,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = null,
                            tint = Color(0xFF7FD0FF),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WakanaPalette.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        color = Color(0xFF56B4FF),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .clickable {
                                val cropped = CustomImageStore.cropBitmapWithTransform(
                                    src = sourceBitmap,
                                    viewportAspect = targetAspect,
                                    scale = scale,
                                    panXNorm = panXNorm,
                                    panYNorm = panYNorm,
                                    maxOutDim = 1800,
                                )
                                onConfirmCrop(cropped)
                            }
                            .testTag("crop_save_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color(0xFF07111F),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Simpan",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF07111F),
                            )
                        }
                    }
                }

                // Aspect ratio switcher chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    aspectOptions.forEachIndexed { idx, opt ->
                        val active = idx == selectedIdx
                        Surface(
                            color = if (active) Color(0x3856B4FF) else Color(0x18FFFFFF),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xAA56B4FF) else Color(0x2AFFFFFF),
                            ),
                            modifier = Modifier
                                .clickable { selectedIdx = idx }
                                .testTag("crop_aspect_$idx"),
                        ) {
                            Text(
                                text = opt.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) Color(0xFF9AD4FF) else WakanaPalette.Mist,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                    if (allowKeepFull && onKeepFull != null) {
                        Surface(
                            color = Color(0x225CE09A),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, Color(0x665CE09A)),
                            modifier = Modifier
                                .clickable { onKeepFull() }
                                .testTag("crop_keep_full_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitScreen,
                                    contentDescription = null,
                                    tint = Color(0xFF5CE09A),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Utuh Semua",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF5CE09A),
                                )
                            }
                        }
                    }
                }

                // Interactive crop frame viewport
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val availW = maxWidth
                    val availH = maxHeight
                    val frameW = min(availW.value, availH.value * targetAspect).dp
                    val frameH = (frameW.value / targetAspect).dp

                    val cropWpx = remember(frameW) { frameW.value.coerceAtLeast(1f) }
                    val cropHpx = remember(frameH) { frameH.value.coerceAtLeast(1f) }

                    Box(
                        modifier = Modifier
                            .width(frameW)
                            .height(frameH)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .clipToBounds()
                            .pointerInput(selectedIdx, sourceBitmap) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                    val (maxPx, maxPy) = maxPanFor(nextScale)
                                    val dxNorm = pan.x / size.width.toFloat().coerceAtLeast(1f)
                                    val dyNorm = pan.y / size.height.toFloat().coerceAtLeast(1f)
                                    scale = nextScale
                                    panXNorm = (panXNorm + dxNorm).coerceIn(-maxPx, maxPx)
                                    panYNorm = (panYNorm + dyNorm).coerceIn(-maxPy, maxPy)
                                }
                            }
                            .border(1.5.dp, Color(0xAA7FD0FF), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val imgBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
                        val renderW = if (srcAspect > targetAspect) {
                            (cropHpx * srcAspect).dp
                        } else {
                            frameW
                        }
                        val renderH = if (srcAspect < targetAspect) {
                            (cropWpx / srcAspect).dp
                        } else {
                            frameH
                        }
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Pratinjau crop",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .size(width = renderW, height = renderH)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = panXNorm * frameW.toPx()
                                    translationY = panYNorm * frameH.toPx()
                                },
                        )

                        // Subtle rule-of-thirds crop guide lines
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = Color(0x4DFFFFFF)
                            val w = size.width
                            val h = size.height
                            drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1f)
                            drawLine(lineColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = 1f)
                            drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1f)
                            drawLine(lineColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = 1f)
                        }
                    }
                }

                // Bottom zoom & reset controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        color = Color(0x18FFFFFF),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    val next = (scale - 0.35f).coerceIn(1f, 5f)
                                    val (mx, my) = maxPanFor(next)
                                    scale = next
                                    panXNorm = panXNorm.coerceIn(-mx, mx)
                                    panYNorm = panYNorm.coerceIn(-my, my)
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Perkecil",
                                    tint = WakanaPalette.White,
                                )
                            }
                            Text(
                                text = "${(scale * 100).toInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WakanaPalette.White,
                            )
                            IconButton(
                                onClick = {
                                    scale = (scale + 0.35f).coerceIn(1f, 5f)
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Perbesar",
                                    tint = WakanaPalette.White,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(Color(0x2EFFFFFF)),
                            )
                            IconButton(
                                onClick = {
                                    scale = 1f
                                    panXNorm = 0f
                                    panYNorm = 0f
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset posisi",
                                    tint = Color(0xFF9AD4FF),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Cubit / geser foto",
                        fontSize = 11.sp,
                        color = WakanaPalette.Mist,
                    )
                }
            }
        }
    }
}
