package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Adaptive OriginOS 7 color tokens derived from the active wallpaper preset or custom image.
 * Drives Dynamic Translucent Material fills, Dynamic Glow rims, and adaptive status bar icons.
 */
data class OriginAdaptiveColors(
    val accent: Color,
    val secondaryAccent: Color,
    val isLightBackground: Boolean,
    val statusIconColor: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glowRimTop: Color,
    val glowRimMid: Color,
    val glowRimBottom: Color,
) {
    companion object {
        fun forPreset(presetIndex: Int): OriginAdaptiveColors = when (presetIndex) {
            1 -> buildFromColors(Color(0xFFCFE8FF), Color(0xFF9EC5F8), isLight = false) // Pacific Blue
            2 -> buildFromColors(Color(0xFFF6DFC8), Color(0xFFE6C2A2), isLight = false) // Desert Titanium
            3 -> buildFromColors(Color(0xFFCFF5E6), Color(0xFF9BE4CE), isLight = false) // Emerald Aurora
            4 -> buildFromColors(Color(0xFFFFFFFF), Color(0xFFD8E0EC), isLight = false) // Pure OLED
            5 -> buildFromColors(Color(0xFFF7E4F0), Color(0xFFDCEBFF), isLight = false) // Ilustrasi
            7 -> buildFromColors(Color(0xFFDCEEFF), Color(0xFFE4DFFF), isLight = false) // Android 17/18
            8 -> buildFromColors(Color(0xFFFCE2F3), Color(0xFFD8EEFF), isLight = false) // Waifu Sakura
            9 -> buildFromColors(Color(0xFFFFFFFF), Color(0xFFDCE8F8), isLight = false) // Full Liquid Glass
            else -> buildFromColors(Color(0xFFF2F6FC), Color(0xFFD0DAE8), isLight = false) // Obsidian
        }

        fun buildFromColors(
            accent: Color,
            secondary: Color,
            isLight: Boolean,
        ): OriginAdaptiveColors = OriginAdaptiveColors(
            accent = accent,
            secondaryAccent = secondary,
            isLightBackground = isLight,
            statusIconColor = if (isLight) Color(0xFF10141C) else Color(0xFFF8FAFF),
            glassFillTop = if (isLight) Color(0x52FFFFFF) else Color(0x2EFFFFFF),
            glassFillBottom = if (isLight) Color(0x28F2F6FC) else Color(0x14FFFFFF),
            glowRimTop = Color.White.copy(alpha = if (isLight) 0.90f else 0.72f),
            glowRimMid = Color.White.copy(alpha = if (isLight) 0.45f else 0.28f),
            glowRimBottom = Color.White.copy(alpha = if (isLight) 0.28f else 0.14f),
        )
    }
}

@Composable
fun rememberOriginAdaptiveColors(
    wallpaperIdx: Int,
    wallpaperVersion: Int,
): OriginAdaptiveColors {
    val context = LocalContext.current
    var adaptive by remember(wallpaperIdx) { mutableStateOf(OriginAdaptiveColors.forPreset(wallpaperIdx)) }

    LaunchedEffect(wallpaperIdx, wallpaperVersion) {
        adaptive = if (wallpaperIdx == 6) {
            withContext(Dispatchers.IO) {
                extractFromCustomWallpaper(context) ?: OriginAdaptiveColors.forPreset(6)
            }
        } else {
            OriginAdaptiveColors.forPreset(wallpaperIdx)
        }
    }
    return adaptive
}

private fun extractFromCustomWallpaper(ctx: Context): OriginAdaptiveColors? {
    val bmp = CustomImageStore.loadWallpaperBitmap(ctx) ?: return null
    return extractAdaptiveColorsFromBitmap(bmp)
}

/**
 * Lightweight downsampled luminance & dominant-hue extractor for adaptive status bar & glow tints.
 */
fun extractAdaptiveColorsFromBitmap(bmp: Bitmap): OriginAdaptiveColors {
    val sampleW = 24
    val sampleH = 24
    val scaled = try {
        Bitmap.createScaledBitmap(bmp, sampleW, sampleH, true)
    } catch (_: Throwable) {
        return OriginAdaptiveColors.forPreset(9)
    }

    var topLumSum = 0.0
    var topCount = 0
    var rSum = 0.0
    var gSum = 0.0
    var bSum = 0.0
    var satWeight = 0.0
    val hsv = FloatArray(3)

    for (y in 0 until sampleH) {
        for (x in 0 until sampleW) {
            val px = scaled.getPixel(x, y)
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            if (y < sampleH / 4) {
                topLumSum += lum
                topCount++
            }
            AndroidColor.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1].toDouble()
            val valBright = hsv[2].toDouble()
            val weight = (sat * 1.4 + 0.1) * (valBright + 0.15)
            rSum += r * weight
            gSum += g * weight
            bSum += b * weight
            satWeight += weight
        }
    }

    if (scaled !== bmp) {
        try {
            scaled.recycle()
        } catch (_: Throwable) {
        }
    }

    val topLum = if (topCount > 0) topLumSum / topCount else 0.2
    // Wallpaper layer in launcher adds a subtle dark scrim, so require a higher threshold to flip to dark icons
    val isLightTop = topLum > 0.72

    val avgR = if (satWeight > 0) (rSum / satWeight).roundToInt().coerceIn(0, 255) else 100
    val avgG = if (satWeight > 0) (gSum / satWeight).roundToInt().coerceIn(0, 255) else 220
    val avgB = if (satWeight > 0) (bSum / satWeight).roundToInt().coerceIn(0, 255) else 255

    AndroidColor.RGBToHSV(avgR, avgG, avgB, hsv)
    val accentHue = hsv[0]
    val accentSat = hsv[1].coerceIn(0.42f, 0.85f)
    val accentVal = hsv[2].coerceIn(0.82f, 1.0f)
    val accentInt = AndroidColor.HSVToColor(floatArrayOf(accentHue, accentSat, accentVal))
    val secondaryHue = (accentHue + 46f) % 360f
    val secondaryInt = AndroidColor.HSVToColor(floatArrayOf(secondaryHue, (accentSat * 0.9f).coerceIn(0.38f, 0.82f), 0.96f))

    return OriginAdaptiveColors.buildFromColors(
        accent = Color(accentInt),
        secondary = Color(secondaryInt),
        isLight = isLightTop,
    )
}

/**
 * Dynamic Translucent Material card with layered inner glow and specular rim (OriginOS 7 style).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OriginGlowCard(
    adaptive: OriginAdaptiveColors,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 12.dp,
    glowStrength: Float = 1f,
    enablePressSpring: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enablePressSpring && pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "originGlowCardScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        adaptive.glassFillTop,
                        Color(0x1CFFFFFF),
                        adaptive.glassFillBottom,
                    ),
                ),
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        adaptive.glowRimTop,
                        adaptive.glowRimMid,
                        adaptive.glowRimBottom,
                    ),
                ),
                shape = shape,
            )
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = onClick ?: {},
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // Subtle optical glass refraction sheen along the upper pane
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.14f * glowStrength).coerceIn(0f, 0.24f)),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.42f,
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * OriginOS 7 transparent floating clock widget (no opaque box, luminous typography + date/weather pill).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OriginOsClockWidget(
    nowMs: Long,
    adaptive: OriginAdaptiveColors,
    weatherSnap: WeatherRepository.DualWeatherSnapshot?,
    onOpenLockScreen: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEEE, d MMMM", Locale.forLanguageTag("id-ID")) }
    val timeStr = timeFmt.format(Date(nowMs))
    val dateStr = dateFmt.format(Date(nowMs)).replaceFirstChar { it.uppercaseChar() }
    val weatherLine = weatherSnap?.indonesia?.let { w ->
        "${w.tempC.roundToInt()}° · ${w.cityName}"
    } ?: "Cuaca live"

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "originClockScale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onOpenLockScreen,
                onLongClick = onLongClick,
            )
            .testTag("launcher_widget_origin_clock")
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = timeStr,
                style = TextStyle(
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.5).sp,
                    color = Color(0xF8FFFFFF),
                    shadow = Shadow(
                        color = Color(0x52000000),
                        offset = Offset(0f, 3f),
                        blurRadius = 18f,
                    ),
                ),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(4.dp))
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
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = "Cuaca",
                    tint = Color(0xF2FFFFFF),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "$dateStr · $weatherLine",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xF2FFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Layar Kunci",
                    tint = Color(0xC2FFFFFF),
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}
