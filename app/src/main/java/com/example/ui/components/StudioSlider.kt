package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StudioMotion

/**
 * Precision editing-desk scrubber: hairline 2.dp track, single vermilion accent fill,
 * crisp circular ring thumb (zero glow, zero gradient), full 48.dp interactive hit target.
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
    inactiveColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val engaged = isPressed || isDragged

    val thumbDiameter by animateDpAsState(
        targetValue = if (engaged) 18.dp else 14.dp,
        animationSpec = tween(durationMillis = StudioMotion.FAST_MS, easing = StudioMotion.CrispEasing),
        label = "studio_slider_thumb_size"
    )
    val surfaceColor = MaterialTheme.colorScheme.surface

    val safeRange = if (valueRange.endInclusive > valueRange.start) valueRange else 0f..1f
    val coerced = value.coerceIn(safeRange.start, safeRange.endInclusive)
    val fraction = ((coerced - safeRange.start) / (safeRange.endInclusive - safeRange.start)).coerceIn(0f, 1f)

    val resolvedActive = if (enabled) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

    Slider(
        value = coerced,
        onValueChange = onValueChange,
        valueRange = safeRange,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interactionSource,
        modifier = modifier.height(48.dp),
        colors = SliderDefaults.colors(
            thumbColor = resolvedActive,
            activeTrackColor = resolvedActive,
            inactiveTrackColor = inactiveColor
        ),
        thumb = {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(thumbDiameter)
                        .background(color = resolvedActive, shape = CircleShape)
                        .border(width = 2.dp, color = surfaceColor, shape = CircleShape)
                )
            }
        },
        track = {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            ) {
                val midY = size.height * 0.5f
                drawLine(
                    color = inactiveColor,
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round
                )
                val activeW = (size.width * fraction).coerceIn(0f, size.width)
                if (activeW > 0f) {
                    drawLine(
                        color = resolvedActive,
                        start = Offset(0f, midY),
                        end = Offset(activeW, midY),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    )
}
