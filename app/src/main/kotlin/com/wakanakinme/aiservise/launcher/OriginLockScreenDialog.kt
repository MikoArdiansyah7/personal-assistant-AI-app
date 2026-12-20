package com.wakanakinme.aiservise.launcher

import android.content.Intent
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Minimalist OriginOS 7 Lock Screen mode with large luminous clock, wallpaper depth orbs,
 * live date & weather pill, quick corner actions, and smooth swipe/tap up to unlock.
 */
@Composable
fun OriginLockScreenDialog(
    visible: Boolean,
    nowMs: Long,
    adaptive: OriginAdaptiveColors,
    weatherSnap: WeatherRepository.DualWeatherSnapshot?,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onUnlock: () -> Unit,
) {
    val context = LocalContext.current
    var dragY by remember(visible) { mutableFloatStateOf(0f) }
    val offsetY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "originLockDragY",
    )

    val hourFmt = remember { SimpleDateFormat("HH", Locale.getDefault()) }
    val minFmt = remember { SimpleDateFormat("mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")) }
    val dateStr = dateFmt.format(Date(nowMs)).replaceFirstChar { it.uppercaseChar() }
    val weatherLine = weatherSnap?.indonesia?.let { w ->
        "${w.tempC.roundToInt()}° · ${w.cityName}"
    } ?: "Cerah · Live"

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + scaleIn(initialScale = 1.04f, animationSpec = spring(dampingRatio = 0.85f)),
        exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.05f, animationSpec = tween(220)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY
                    alpha = (1f + offsetY / 900f).coerceIn(0.4f, 1f)
                }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xCC070A10), Color(0xBA0C121C), Color(0xD805070B)),
                    ),
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragY < -140f) {
                                onUnlock()
                            } else {
                                dragY = 0f
                            }
                        },
                        onDragCancel = { dragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragY = (dragY + dragAmount).coerceAtMost(0f)
                        },
                    )
                },
        ) {
            // Subtle smoky silver-blue optical depth glow behind clock
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x36DCE8F8), Color(0x10B8CCE6), Color.Transparent),
                        center = Offset(size.width * 0.24f, size.height * 0.28f),
                        radius = size.maxDimension * 0.50f,
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.24f, size.height * 0.28f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x28EEF3FA), Color(0x0CC5D3E8), Color.Transparent),
                        center = Offset(size.width * 0.80f, size.height * 0.62f),
                        radius = size.maxDimension * 0.52f,
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.80f, size.height * 0.62f),
                )
                // Soft foreground depth horizon veil
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xB8090C12), Color(0x6606080D), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 1.14f),
                        radius = size.maxDimension * 0.72f,
                    ),
                    radius = size.maxDimension * 0.72f,
                    center = Offset(size.width * 0.5f, size.height * 1.14f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top: frosted Liquid Glass date & live weather pill + giant crystal clock
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 28.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x2AFFFFFF))
                            .border(
                                width = 0.8.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xA6FFFFFF), Color(0x2EFFFFFF)),
                                ),
                                shape = CircleShape,
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = "Cuaca",
                            tint = Color(0xF2FFFFFF),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "$dateStr · $weatherLine",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xF2FFFFFF),
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    Text(
                        text = hourFmt.format(Date(nowMs)),
                        style = TextStyle(
                            fontSize = 112.sp,
                            fontWeight = FontWeight.Thin,
                            letterSpacing = (-4).sp,
                            lineHeight = 104.sp,
                            color = Color(0xF2FFFFFF),
                            shadow = Shadow(
                                color = Color(0x52000000),
                                offset = Offset(0f, 6f),
                                blurRadius = 28f,
                            ),
                        ),
                    )
                    Text(
                        text = minFmt.format(Date(nowMs)),
                        style = TextStyle(
                            fontSize = 112.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-4).sp,
                            lineHeight = 104.sp,
                            color = Color(0xDCFFFFFF),
                            shadow = Shadow(
                                color = Color(0x52000000),
                                offset = Offset(0f, 8f),
                                blurRadius = 28f,
                            ),
                        ),
                    )
                }

                // Bottom corner frosted glass pills + Unlock hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (torchOn) Color(0xECFFFFFF) else Color(0x2AFFFFFF))
                            .border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    colors = if (torchOn) {
                                        listOf(Color.White, Color(0xAAFFFFFF))
                                    } else {
                                        listOf(Color(0x9EFFFFFF), Color(0x28FFFFFF))
                                    },
                                ),
                                shape = CircleShape,
                            )
                            .testTag("origin_lock_torch"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn,
                            contentDescription = "Senter",
                            tint = if (torchOn) Color(0xFF0B0E14) else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onUnlock,
                            )
                            .testTag("origin_lock_unlock")
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = Color(0xE0FFFFFF),
                            modifier = Modifier.size(22.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Buka kunci",
                                tint = Color(0xE8FFFFFF),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Geser / Ketuk Buka",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xE8FFFFFF),
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } catch (_: Throwable) {
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0x2AFFFFFF))
                            .border(
                                width = 0.85.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0x9EFFFFFF), Color(0x28FFFFFF)),
                                ),
                                shape = CircleShape,
                            )
                            .testTag("origin_lock_camera"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Kamera",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
