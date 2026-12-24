package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Sleek professional video-studio slider with a thin 4.dp track line,
 * glowing active gradient fill (no awkward thumb gap), and a crisp circular thumb
 * that scales softly on drag/press while keeping a full 48.dp touch target.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    activeEndColor: Color = activeColor,
    inactiveColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val engaged = isPressed || isDragged

    val thumbDiameter by animateDpAsState(
        targetValue = if (engaged) 20.dp else 16.dp,
        animationSpec = spring(),
        label = "studio_slider_thumb_size"
    )
    val haloSize by animateDpAsState(
        targetValue = if (engaged) 34.dp else 26.dp,
        animationSpec = spring(),
        label = "studio_slider_halo_size"
    )

    val safeRange = if (valueRange.endInclusive > valueRange.start) valueRange else 0f..1f
    val coerced = value.coerceIn(safeRange.start, safeRange.endInclusive)
    val fraction = ((coerced - safeRange.start) / (safeRange.endInclusive - safeRange.start)).coerceIn(0f, 1f)

    Slider(
        value = coerced,
        onValueChange = onValueChange,
        valueRange = safeRange,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        modifier = modifier.height(40.dp),
        colors = SliderDefaults.colors(
            thumbColor = activeColor,
            activeTrackColor = activeColor,
            inactiveTrackColor = inactiveColor
        ),
        thumb = {
            Box(
                modifier = Modifier.size(34.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(haloSize)
                        .background(
                            color = activeColor.copy(alpha = if (engaged) 0.28f else 0.14f),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(thumbDiameter)
                        .shadow(elevation = if (engaged) 6.dp else 3.dp, shape = CircleShape)
                        .background(color = activeColor, shape = CircleShape)
                        .border(width = 2.dp, color = Color.White, shape = CircleShape)
                )
            }
        },
        track = {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            ) {
                val trackH = size.height
                val radius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                // Thin inactive track
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, trackH),
                    cornerRadius = radius
                )
                // Thin active glowing fill
                val activeW = (size.width * fraction).coerceIn(0f, size.width)
                if (activeW > 0f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(activeColor, activeEndColor)),
                        topLeft = Offset.Zero,
                        size = Size(activeW, trackH),
                        cornerRadius = radius
                    )
                }
            }
        }
    )
}
