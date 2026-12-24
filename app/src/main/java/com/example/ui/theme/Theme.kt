package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Strict 4dp spacing & crisp instrument-motion tokens.
 */
object StudioSpace {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object StudioMotion {
    const val FAST_MS = 150
    const val STANDARD_MS = 220
    const val EMPHASIZED_MS = 280
    val CrispEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

private val MotionXDarkScheme = darkColorScheme(
    primary = VermilionDark,
    onPrimary = Color(0xFF140704),
    primaryContainer = VermilionDarkSoft,
    onPrimaryContainer = VermilionDarkContainerInk,
    secondary = CarbonInk,
    onSecondary = CarbonBg,
    secondaryContainer = CarbonSurfaceRaised,
    onSecondaryContainer = CarbonInk,
    tertiary = CarbonInkMuted,
    onTertiary = CarbonBg,
    tertiaryContainer = CarbonSurfaceHigh,
    onTertiaryContainer = CarbonInk,
    background = CarbonBg,
    onBackground = CarbonInk,
    surface = CarbonSurface,
    onSurface = CarbonInk,
    surfaceVariant = CarbonSurfaceRaised,
    onSurfaceVariant = CarbonInkMuted,
    surfaceContainerLowest = Color(0xFF0B0C0A),
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = CarbonSurface,
    surfaceContainerHigh = CarbonSurfaceRaised,
    surfaceContainerHighest = CarbonSurfaceHigh,
    outline = CarbonHairline,
    outlineVariant = CarbonHairlineSoft,
    error = ErrorDark,
    onError = Color(0xFF2B0A07)
)

private val MotionXLightScheme = lightColorScheme(
    primary = VermilionLight,
    onPrimary = Color.White,
    primaryContainer = VermilionLightSoft,
    onPrimaryContainer = VermilionLightContainerInk,
    secondary = PaperInk,
    onSecondary = PaperSurface,
    secondaryContainer = PaperSurfaceRaised,
    onSecondaryContainer = PaperInk,
    tertiary = PaperInkMuted,
    onTertiary = PaperSurface,
    tertiaryContainer = PaperSurfaceHigh,
    onTertiaryContainer = PaperInk,
    background = PaperBg,
    onBackground = PaperInk,
    surface = PaperSurface,
    onSurface = PaperInk,
    surfaceVariant = PaperSurfaceRaised,
    onSurfaceVariant = PaperInkMuted,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBg,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceRaised,
    surfaceContainerHighest = PaperSurfaceHigh,
    outline = PaperHairline,
    outlineVariant = PaperHairlineSoft,
    error = ErrorLight,
    onError = Color.White
)

/**
 * Instrument-crisp shape scale (not bubbly default Material 3 pills).
 */
val MotionXShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

@Composable
fun MotionXTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MotionXDarkScheme else MotionXLightScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = MotionXShapes,
        content = content
    )
}
