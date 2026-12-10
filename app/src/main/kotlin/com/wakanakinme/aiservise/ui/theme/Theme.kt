package com.wakanakinme.aiservise.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Semantic monochrome palette tokens matching the geometric black/silver/white aesthetic. */
object WakanaPalette {
    val Black = Color(0xFF000000)
    val Panel = Color(0xFF111214)
    val PanelHi = Color(0xFF1B1C20)
    val Line = Color(0x33FFFFFF)
    val LineHi = Color(0x66FFFFFF)
    val White = Color(0xFFFFFFFF)
    val Silver = Color(0xFFC8CCD2)
    val Mist = Color(0xFF8D929B)
    val Dim = Color(0xFF4A4D54)
    val Warn = Color(0xFFE6B8B8)
    val HairBorderBright = Color(0xE6FFFFFF)
    val TrackDim = Color(0xFF282A2F)
}

private val WakanaDarkColorScheme = darkColorScheme(
    primary = WakanaPalette.White,
    onPrimary = WakanaPalette.Black,
    primaryContainer = WakanaPalette.PanelHi,
    onPrimaryContainer = WakanaPalette.White,
    secondary = WakanaPalette.Silver,
    onSecondary = WakanaPalette.Black,
    secondaryContainer = WakanaPalette.PanelHi,
    onSecondaryContainer = WakanaPalette.Silver,
    tertiary = WakanaPalette.Mist,
    onTertiary = WakanaPalette.Black,
    background = WakanaPalette.Black,
    onBackground = WakanaPalette.White,
    surface = WakanaPalette.Panel,
    onSurface = WakanaPalette.White,
    surfaceVariant = WakanaPalette.PanelHi,
    onSurfaceVariant = WakanaPalette.Silver,
    surfaceContainerLowest = WakanaPalette.Black,
    surfaceContainerLow = WakanaPalette.Panel,
    surfaceContainer = WakanaPalette.Panel,
    surfaceContainerHigh = WakanaPalette.PanelHi,
    surfaceContainerHighest = WakanaPalette.PanelHi,
    outline = WakanaPalette.Line,
    outlineVariant = WakanaPalette.LineHi,
    error = WakanaPalette.Warn,
    onError = WakanaPalette.Black,
)

private val WakanaTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = 0.2.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.9.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
    ),
)

private val WakanaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun WakanaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WakanaDarkColorScheme,
        typography = WakanaTypography,
        shapes = WakanaShapes,
        content = content,
    )
}
