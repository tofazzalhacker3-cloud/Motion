package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MotionXDarkScheme = darkColorScheme(
    primary = StudioGold,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF3E2C00),
    onPrimaryContainer = Color(0xFFFFE08A),
    secondary = StudioPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E1A6B),
    onSecondaryContainer = Color(0xFFE3D7FF),
    tertiary = StudioTeal,
    onTertiary = Color(0xFF002119),
    tertiaryContainer = Color(0xFF004738),
    onTertiaryContainer = Color(0xFF8CFFE1),
    background = MidnightBg,
    onBackground = Color.White,
    surface = MidnightSurface,
    onSurface = Color.White,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = StudioMuted,
    surfaceContainerLowest = Color(0xFF070B1C),
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightCard,
    surfaceContainerHigh = MidnightCardElevated,
    surfaceContainerHighest = Color(0xFF253277),
    outline = MidnightBorder,
    outlineVariant = Color(0x14FFFFFF),
    error = StudioCoral,
    onError = Color.White
)

private val MotionXLightScheme = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = StudioPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF022C22),
    background = DaylightBg,
    onBackground = DaylightText,
    surface = DaylightSurface,
    onSurface = DaylightText,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = DaylightMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = DaylightCard,
    surfaceContainer = DaylightSurface,
    surfaceContainerHigh = DaylightCardElevated,
    surfaceContainerHighest = Color(0xFFD9E0FF),
    outline = DaylightBorder,
    outlineVariant = Color(0x14141A3D),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val MotionXShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
