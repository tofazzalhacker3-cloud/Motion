package com.studio.app.ui.components

import android.animation.ValueAnimator
import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studio.app.ui.theme.CarbonBg
import com.studio.app.ui.theme.CarbonHairline
import com.studio.app.ui.theme.CarbonInk
import com.studio.app.ui.theme.CarbonInkMuted
import com.studio.app.ui.theme.CarbonSurface
import com.studio.app.ui.theme.CarbonSurfaceHigh
import com.studio.app.ui.theme.CarbonSurfaceRaised
import com.studio.app.ui.theme.JetBrainsMonoFamily
import com.studio.app.ui.theme.MotionXTheme
import com.studio.app.ui.theme.StudioSpace
import com.studio.app.ui.theme.VermilionDark
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun heroEaseOutCubic(x: Float): Float = 1f - (1f - x.coerceIn(0f, 1f)).pow(3)

private fun heroEaseInOutCubic(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return if (c < 0.5f) 4f * c * c * c else 1f - (-2f * c + 2f).pow(3) / 2f
}

private fun heroEaseOutBack(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val v = c - 1f
    return (1f + c3 * v * v * v + c1 * v * v).coerceIn(0f, 1.12f)
}

private fun heroSeg(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start).coerceAtLeast(0.001f)).coerceIn(0f, 1f)

/**
 * Zero-lag looping 9-second 2D Studio promo reel hero banner:
 *  Act 1 (0.00–0.28): Live 2D cartoon walk & speech scene (character walk, cloud, bird, speech bubble)
 *  Act 2 (0.28–0.56): Dual-actor 2D dialogue, camera pan & expressive skeletal motion
 *  Act 3 (0.56–0.74): Voice waveform + auto-attached SFX clip markers snapping in sync
 *  Act 4 (0.74–1.00): Vector studio emblem assembling part-by-part paired with the 2D STUDIO wordmark
 */
@Composable
fun StudioHeroBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }
    val progress: Float
    if (animEnabled) {
        val transition = rememberInfiniteTransition(label = "hero_promo_loop")
        val animVal by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hero_promo_progress"
        )
        progress = animVal
    } else {
        progress = 0.92f
    }

    val actIndex = when {
        progress < 0.28f -> 0
        progress < 0.56f -> 1
        progress < 0.74f -> 2
        else -> 3
    }
    val actLabel = when (actIndex) {
        0 -> "01 / 2D CARTOON"
        1 -> "02 / CHARACTER RIGS"
        2 -> "03 / VOICE + AUTO SFX"
        else -> "04 / 2D STUDIO"
    }

    val monitorBg = CarbonBg
    val monitorSurface = CarbonSurface
    val divider = CarbonHairline
    val ink = CarbonInk
    val inkMuted = CarbonInkMuted
    val accent = VermilionDark
    val birdPath = remember { Path() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("home_animated_hero"),
        shape = MaterialTheme.shapes.large,
        color = monitorBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Minimal OLED Monitor Telemetry Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(monitorSurface)
                    .padding(horizontal = StudioSpace.sm, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val blinkOn = ((progress * 18f).toInt() % 2 == 0)
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (blinkOn) accent else accent.copy(alpha = 0.35f))
                    )
                    Text(
                        text = actLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            letterSpacing = 0.7.sp
                        ),
                        color = if (actIndex == 3) ink else inkMuted
                    )
                }
                Text(
                    text = "TC ${formatTimecode(progress * 9.0f)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp
                    ),
                    color = ink
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(divider)
            )

            // 2. Main Promo Reel Viewport (142dp crisp widescreen frame)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .background(monitorBg)
            ) {
                when (actIndex) {
                    0 -> {
                        val lt = progress / 0.28f
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawPromo2DScene(lt = lt, birdPath = birdPath)
                            drawViewfinderMarks(ink.copy(alpha = 0.35f))
                        }
                        PromoCornerCaption(
                            title = "2D Stories",
                            subtitle = "Walk cycles · Expressions · Lip-sync",
                            alpha = heroEaseOutCubic(heroSeg(lt, 0.04f, 0.22f)) * (1f - heroSeg(lt, 0.86f, 1.0f)),
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                    }

                    1 -> {
                        val lt = (progress - 0.28f) / 0.28f
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawPromoDialogueRigScene(lt = lt)
                            drawViewfinderMarks(ink.copy(alpha = 0.35f))
                        }
                        PromoCornerCaption(
                            title = "2D Animation",
                            subtitle = "Rigged Cast · Camera · Subtitles",
                            alpha = heroEaseOutCubic(heroSeg(lt, 0.04f, 0.22f)) * (1f - heroSeg(lt, 0.86f, 1.0f)),
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                    }

                    2 -> {
                        val lt = (progress - 0.56f) / 0.18f
                        val fadeInOut = heroEaseOutCubic(heroSeg(lt, 0.0f, 0.18f)) * (1f - heroSeg(lt, 0.84f, 1.0f))
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawPromoAudioSfxScene(lt = lt)
                            drawViewfinderMarks(ink.copy(alpha = 0.35f))
                        }
                        PromoCornerCaption(
                            title = "Voice + Auto SFX",
                            subtitle = "Rain · Birds · Call · Foley",
                            alpha = fadeInOut,
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp, start = 14.dp, end = 14.dp)
                                .graphicsLayer { alpha = fadeInOut },
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val tags = listOf("RAIN", "BIRDS", "CALL", "STEPS", "BELL")
                            tags.forEachIndexed { idx, tag ->
                                val show = heroEaseOutBack(heroSeg(lt, 0.10f + idx * 0.11f, 0.28f + idx * 0.11f))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (idx == 3 || idx == 0) accent.copy(alpha = 0.18f) else monitorSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (show > 0.5f && idx == ((lt * tags.size).toInt().coerceIn(0, tags.lastIndex))) accent else divider
                                    ),
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = show.coerceAtLeast(0.01f)
                                        scaleY = show.coerceAtLeast(0.01f)
                                    }
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = ink,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        val lt = (progress - 0.74f) / 0.26f
                        val brackets = heroEaseOutBack(heroSeg(lt, 0.02f, 0.26f))
                        val bracketsStroke = heroEaseOutCubic(heroSeg(lt, 0.02f, 0.22f))
                        val celBack = heroEaseOutBack(heroSeg(lt, 0.05f, 0.30f))
                        val celFrontStroke = heroEaseInOutCubic(heroSeg(lt, 0.14f, 0.40f))
                        val celFrontFill = heroEaseOutCubic(heroSeg(lt, 0.24f, 0.48f))
                        val numeral = heroEaseInOutCubic(heroSeg(lt, 0.34f, 0.64f))
                        val diamond = heroEaseOutBack(heroSeg(lt, 0.54f, 0.74f))
                        val lockPulse = heroSeg(lt, 0.62f, 0.82f)
                        val specular = heroSeg(lt, 0.66f, 0.92f)
                        val textIn = heroEaseOutCubic(heroSeg(lt, 0.38f, 0.66f))
                        val ruleIn = heroEaseOutCubic(heroSeg(lt, 0.48f, 0.74f))
                        val endFade = 1f - heroSeg(lt, 0.92f, 1.0f)

                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawPromoIntroBackdropGrid(alpha = (1f - heroSeg(lt, 0.90f, 1.0f)) * 0.9f)
                            drawViewfinderMarks(ink.copy(alpha = 0.35f * endFade))
                        }

                        Row(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(horizontal = StudioSpace.md)
                                .graphicsLayer { alpha = endFade },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(104.dp)
                                    .testTag("hero_vector_logo_nobg")
                            ) {
                                drawTwoDStudioLogoPartByPart(
                                    celBackProg = celBack,
                                    celFrontStrokeProg = celFrontStroke,
                                    celFrontFillProg = celFrontFill,
                                    numeralProg = numeral,
                                    diamondProg = diamond,
                                    bracketsProg = brackets,
                                    bracketsStrokeProg = bracketsStroke,
                                    lockTickPulse = lockPulse,
                                    specularSweep = specular
                                )
                            }

                            Spacer(Modifier.width(StudioSpace.sm))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.graphicsLayer {
                                    alpha = textIn
                                    translationX = (1f - textIn) * 14f
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "2D ",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.6).sp
                                        ),
                                        color = accent
                                    )
                                    Text(
                                        text = "Studio",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.6).sp
                                        ),
                                        color = ink
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width((124.dp * ruleIn).coerceAtLeast(1.dp))
                                        .height(1.dp)
                                        .background(divider)
                                )
                                Text(
                                    text = "2D CARTOON · SFX · MP4",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 1.0.sp
                                    ),
                                    color = accent
                                )
                                Text(
                                    text = "Your mobile 2D animation desk",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = inkMuted
                                )
                            }
                        }
                    }
                }
            }

            // 3. Synchronized 4-Act Promo Timeline Strip + Vermilion Playhead
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(monitorSurface)
            ) {
                drawHeroTimelineBar(progress = progress)
            }

            // 4. Clean Footer Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(monitorBg)
                    .padding(horizontal = StudioSpace.md, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Create 2D animated videos",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ink
                    )
                    Text(
                        text = "Exports straight to Movies/2DStudio",
                        style = MaterialTheme.typography.bodySmall,
                        color = inkMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = accent
                ) {
                    Text(
                        text = "MP4",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PromoCornerCaption(
    title: String,
    subtitle: String,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = CarbonInk
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.5.sp
            ),
            color = CarbonInkMuted
        )
    }
}

private fun DrawScope.drawViewfinderMarks(color: Color) {
    val m = 8.dp.toPx()
    val l = 7.dp.toPx()
    val st = 1.2.dp.toPx()
    drawLine(color, Offset(size.width - m, m), Offset(size.width - m - l, m), st)
    drawLine(color, Offset(size.width - m, m), Offset(size.width - m, m + l), st)
    drawLine(color, Offset(m, size.height - m), Offset(m + l, size.height - m), st)
    drawLine(color, Offset(m, size.height - m), Offset(m, size.height - m - l), st)
}

private fun DrawScope.drawPromoIntroBackdropGrid(alpha: Float) {
    val step = 28.dp.toPx()
    val col = CarbonInk.copy(alpha = 0.035f * alpha)
    var x = 0f
    while (x <= size.width) {
        drawLine(col, Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(col, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

private fun DrawScope.drawPromo2DScene(lt: Float, birdPath: Path) {
    val w = size.width
    val h = size.height
    val rad = (lt * 2f * PI).toFloat()
    val horizonY = h * 0.72f
    val sceneFade = 1f - heroSeg(lt, 0.88f, 1.0f)

    drawRect(Color(0xFF1C201A), Offset.Zero, size)

    drawCircle(Color(0xFFE7DFCB).copy(alpha = 0.16f * sceneFade), h * 0.20f, Offset(w * 0.82f, h * 0.28f))
    drawCircle(Color(0xFFF3ECDA).copy(alpha = sceneFade), h * 0.10f, Offset(w * 0.82f, h * 0.28f))

    val cloud1X = (w * 0.12f + lt * w * 0.55f)
    drawRoundRect(Color(0xFFEDEAE0).copy(alpha = 0.20f * sceneFade), Offset(cloud1X, h * 0.22f), Size(46.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
    val cloud2X = (w * 0.56f + lt * w * 0.30f) % (w + 60f) - 30f
    drawRoundRect(Color(0xFFEDEAE0).copy(alpha = 0.14f * sceneFade), Offset(cloud2X, h * 0.38f), Size(32.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))

    for (i in 0..1) {
        val bx = w * (0.48f + i * 0.08f) + lt * w * 0.16f
        val by = h * (0.28f + i * 0.08f) + cos(rad * 2f + i) * 3.dp.toPx()
        val flap = sin(rad * 6f + i * 1.4f) * 4.dp.toPx()
        birdPath.reset()
        birdPath.moveTo(bx - 7.dp.toPx(), by - flap * 0.45f)
        birdPath.quadraticTo(bx - 3.dp.toPx(), by - 3.dp.toPx(), bx, by)
        birdPath.quadraticTo(bx + 3.dp.toPx(), by - 3.dp.toPx(), bx + 7.dp.toPx(), by - flap * 0.45f)
        drawPath(birdPath, CarbonInk.copy(alpha = 0.65f * sceneFade), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
    }

    drawOval(Color(0xFF282E25), Offset(-w * 0.08f, horizonY - 26.dp.toPx()), Size(w * 0.58f, 52.dp.toPx()))
    drawOval(Color(0xFF22261F), Offset(w * 0.38f, horizonY - 18.dp.toPx()), Size(w * 0.72f, 44.dp.toPx()))
    drawRect(Color(0xFF30342B), Offset(0f, horizonY), Size(w, h - horizonY))
    drawLine(CarbonInk.copy(alpha = 0.14f), Offset(0f, horizonY), Offset(w, horizonY), 1.dp.toPx())

    val treeX = w * 0.76f
    drawLine(Color(0xFF4F4639), Offset(treeX, horizonY + 2.dp.toPx()), Offset(treeX, horizonY - 30.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
    drawCircle(Color(0xFF3A4435), 14.dp.toPx(), Offset(treeX, horizonY - 34.dp.toPx()))

    val charX = w * 0.16f + lt * w * 0.48f
    val stride = rad * 4.5f
    val stepA = sin(stride)
    val stepB = -stepA
    val bob = abs(cos(stride)) * 2.5.dp.toPx()
    val footBaseY = horizonY + 13.dp.toPx()
    val hipY = footBaseY - 18.dp.toPx() - bob
    val shoulderY = hipY - 20.dp.toPx()
    val headR = 9.dp.toPx()
    val headCy = shoulderY - headR - 1.dp.toPx()

    drawOval(Color.Black.copy(alpha = 0.38f * sceneFade), Offset(charX - 12.dp.toPx(), footBaseY - 2.5.dp.toPx()), Size(24.dp.toPx(), 5.dp.toPx()))
    drawLine(Color(0xFF8B887D), Offset(charX, hipY), Offset(charX + stepB * 9.dp.toPx(), footBaseY - (if (stepB > 0f) stepB * 3.dp.toPx() else 0f)), 3.6.dp.toPx(), StrokeCap.Round)
    drawLine(Color(0xFFC8C4B6), Offset(charX, hipY), Offset(charX + stepA * 9.dp.toPx(), footBaseY - (if (stepA > 0f) stepA * 3.dp.toPx() else 0f)), 3.6.dp.toPx(), StrokeCap.Round)
    drawLine(VermilionDark.copy(alpha = 0.72f), Offset(charX, shoulderY + 3.dp.toPx()), Offset(charX - stepA * 8.dp.toPx(), hipY), 3.2.dp.toPx(), StrokeCap.Round)
    drawRoundRect(VermilionDark.copy(alpha = sceneFade), Offset(charX - 7.dp.toPx(), shoulderY), Size(14.dp.toPx(), 21.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
    drawLine(Color(0xFFF57154), Offset(charX, shoulderY + 3.dp.toPx()), Offset(charX + stepA * 8.dp.toPx(), hipY), 3.2.dp.toPx(), StrokeCap.Round)
    drawCircle(Color(0xFFE7C29F), headR, Offset(charX, headCy))
    drawArc(Color(0xFF1A1816), 190f, 165f, true, Offset(charX - headR * 1.04f, headCy - headR * 1.05f), Size(headR * 2.08f, headR * 1.45f))
    val blink = sin(rad * 2.0f) > 0.94f
    val eyeX = charX + headR * 0.34f
    if (blink) {
        drawLine(Color(0xFF1A1816), Offset(eyeX - 1.6.dp.toPx(), headCy), Offset(eyeX + 1.6.dp.toPx(), headCy), 1.3.dp.toPx(), StrokeCap.Round)
    } else {
        drawCircle(Color(0xFF1A1816), 1.5.dp.toPx(), Offset(eyeX, headCy))
    }

    val bubble = heroEaseOutCubic(heroSeg(lt, 0.24f, 0.36f)) * (1f - heroSeg(lt, 0.72f, 0.84f))
    if (bubble > 0.02f) {
        val bw = 54.dp.toPx() * (0.85f + 0.15f * bubble)
        val bh = 18.dp.toPx() * (0.85f + 0.15f * bubble)
        val bl = (charX + 10.dp.toPx()).coerceAtMost(w - bw - 12.dp.toPx())
        val bt = headCy - 20.dp.toPx()
        drawRoundRect(CarbonInk.copy(alpha = 0.94f * bubble), Offset(bl, bt), Size(bw, bh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
        drawLine(CarbonBg.copy(alpha = 0.72f * bubble), Offset(bl + 8.dp.toPx(), bt + 6.dp.toPx()), Offset(bl + bw - 10.dp.toPx(), bt + 6.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
        drawLine(VermilionDark.copy(alpha = bubble), Offset(bl + 8.dp.toPx(), bt + 12.dp.toPx()), Offset(bl + bw * 0.62f, bt + 12.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.drawPromoDialogueRigScene(lt: Float) {
    val w = size.width
    val h = size.height
    drawPromoIntroBackdropGrid(alpha = 0.9f)
    val fadeOut = 1f - heroSeg(lt, 0.88f, 1.0f)
    val enter = heroEaseOutCubic(heroSeg(lt, 0.04f, 0.24f))
    val horizonY = h * 0.76f
    val rad = (lt * 2f * PI).toFloat()

    // Indoor stage backdrop & warm lantern glow
    drawRect(Color(0xFF1A1D24).copy(alpha = fadeOut), Offset(0f, 0f), Size(w, horizonY))
    drawCircle(Color(0xFFF6C25E).copy(alpha = 0.14f * fadeOut), 44.dp.toPx(), Offset(w * 0.72f, h * 0.24f))
    drawCircle(Color(0xFFFBE18C).copy(alpha = 0.9f * fadeOut), 6.dp.toPx(), Offset(w * 0.72f, h * 0.24f))
    drawRect(Color(0xFF28241F).copy(alpha = fadeOut), Offset(0f, horizonY), Size(w, h - horizonY))
    drawLine(CarbonHairline.copy(alpha = fadeOut), Offset(0f, horizonY), Offset(w, horizonY), 1.dp.toPx())

    // Two expressive 2D characters facing each other with skeletal arm gestures
    val leftX = w * 0.36f - (1f - enter) * 18.dp.toPx()
    val rightX = w * 0.72f + (1f - enter) * 18.dp.toPx()
    val footY = horizonY + 10.dp.toPx()
    val gesture = sin(rad * 3.5f) * 6.dp.toPx()

    // Left speaker
    drawOval(Color.Black.copy(alpha = 0.35f * fadeOut), Offset(leftX - 11.dp.toPx(), footY - 2.dp.toPx()), Size(22.dp.toPx(), 4.dp.toPx()))
    drawLine(Color(0xFF8892A2).copy(alpha = fadeOut), Offset(leftX - 3.dp.toPx(), footY - 17.dp.toPx()), Offset(leftX - 4.dp.toPx(), footY), 3.4.dp.toPx(), StrokeCap.Round)
    drawLine(Color(0xFFAAB4C4).copy(alpha = fadeOut), Offset(leftX + 3.dp.toPx(), footY - 17.dp.toPx()), Offset(leftX + 4.dp.toPx(), footY), 3.4.dp.toPx(), StrokeCap.Round)
    drawRoundRect(VermilionDark.copy(alpha = fadeOut), Offset(leftX - 6.5.dp.toPx(), footY - 37.dp.toPx()), Size(13.dp.toPx(), 20.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
    drawLine(Color(0xFFF57154).copy(alpha = fadeOut), Offset(leftX + 5.dp.toPx(), footY - 33.dp.toPx()), Offset(leftX + 16.dp.toPx(), footY - 27.dp.toPx() + gesture), 3.dp.toPx(), StrokeCap.Round)
    drawCircle(Color(0xFFE7C29F).copy(alpha = fadeOut), 8.5.dp.toPx(), Offset(leftX, footY - 46.dp.toPx()))

    // Right listener
    drawOval(Color.Black.copy(alpha = 0.35f * fadeOut), Offset(rightX - 11.dp.toPx(), footY - 2.dp.toPx()), Size(22.dp.toPx(), 4.dp.toPx()))
    drawLine(Color(0xFF7B6E8C).copy(alpha = fadeOut), Offset(rightX - 3.dp.toPx(), footY - 17.dp.toPx()), Offset(rightX - 4.dp.toPx(), footY), 3.4.dp.toPx(), StrokeCap.Round)
    drawLine(Color(0xFF9F8EB5).copy(alpha = fadeOut), Offset(rightX + 3.dp.toPx(), footY - 17.dp.toPx()), Offset(rightX + 4.dp.toPx(), footY), 3.4.dp.toPx(), StrokeCap.Round)
    drawRoundRect(Color(0xFF3E63DD).copy(alpha = fadeOut), Offset(rightX - 6.5.dp.toPx(), footY - 37.dp.toPx()), Size(13.dp.toPx(), 20.dp.toPx()), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
    drawLine(Color(0xFF6B8AFF).copy(alpha = fadeOut), Offset(rightX - 5.dp.toPx(), footY - 33.dp.toPx()), Offset(rightX - 14.dp.toPx(), footY - 24.dp.toPx() - gesture * 0.5f), 3.dp.toPx(), StrokeCap.Round)
    drawCircle(Color(0xFFE7C29F).copy(alpha = fadeOut), 8.5.dp.toPx(), Offset(rightX, footY - 46.dp.toPx()))

    // Live dialogue bubble + CC subtitle pill
    val bubblePop = heroEaseOutBack(heroSeg(lt, 0.22f, 0.42f)) * fadeOut
    if (bubblePop > 0.05f) {
        val bw = 64.dp.toPx()
        val bh = 18.dp.toPx()
        val bx = leftX + 8.dp.toPx()
        val by = footY - 68.dp.toPx()
        drawRoundRect(CarbonInk.copy(alpha = 0.92f * bubblePop), Offset(bx, by), Size(bw, bh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
        drawLine(CarbonBg.copy(alpha = 0.72f * bubblePop), Offset(bx + 8.dp.toPx(), by + 6.dp.toPx()), Offset(bx + bw - 10.dp.toPx(), by + 6.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
        drawLine(VermilionDark.copy(alpha = bubblePop), Offset(bx + 8.dp.toPx(), by + 12.dp.toPx()), Offset(bx + bw * 0.6f, by + 12.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.drawPromoAudioSfxScene(lt: Float) {
    val w = size.width
    val h = size.height
    drawPromoIntroBackdropGrid(alpha = 0.8f)
    val fade = 1f - heroSeg(lt, 0.86f, 1.0f)
    val padX = 16.dp.toPx()
    val trackW = (w - padX * 2f).coerceAtLeast(40f)
    val waveY = h * 0.56f
    val bars = 42
    val slot = trackW / bars

    for (i in 0 until bars) {
        val frac = i.toFloat() / bars.toFloat()
        val env = 0.18f + 0.82f * abs(sin(i * 0.52f + lt * 4.5f)) * abs(cos(i * 0.19f))
        val bh = (env * h * 0.36f * fade).coerceAtLeast(2.dp.toPx())
        val active = frac <= lt
        drawRoundRect(
            color = if (active) VermilionDark.copy(alpha = fade) else CarbonInk.copy(alpha = 0.22f * fade),
            topLeft = Offset(padX + i * slot + 1.dp.toPx(), waveY - bh * 0.5f),
            size = Size((slot - 2.5.dp.toPx()).coerceAtLeast(1.8.dp.toPx()), bh),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )
    }

    val headX = padX + trackW * lt.coerceIn(0f, 1f)
    drawLine(CarbonInk.copy(alpha = fade), Offset(headX, h * 0.34f), Offset(headX, h * 0.78f), 1.5.dp.toPx())
    drawCircle(VermilionDark.copy(alpha = fade), 3.dp.toPx(), Offset(headX, h * 0.34f))
}

private fun DrawScope.drawHeroTimelineBar(progress: Float) {
    val w = size.width
    val h = size.height
    val padX = 12.dp.toPx()
    val trackW = (w - padX * 2f).coerceAtLeast(40f)

    drawLine(CarbonHairline, Offset(0f, 0f), Offset(w, 0f), 1.dp.toPx())
    drawLine(CarbonHairline, Offset(0f, h), Offset(w, h), 1.dp.toPx())

    val clipY = 5.dp.toPx()
    val clipH = 8.dp.toPx()
    val clips = listOf(
        0.00f to 0.27f,
        0.28f to 0.27f,
        0.56f to 0.17f,
        0.74f to 0.26f
    )
    clips.forEachIndexed { idx, (startF, lenF) ->
        val cx = padX + trackW * startF
        val cw = trackW * lenF
        val active = progress >= startF && progress < startF + lenF + 0.01f
        drawRoundRect(
            color = when {
                active -> VermilionDark
                idx % 2 == 0 -> CarbonSurfaceHigh
                else -> CarbonSurfaceRaised
            },
            topLeft = Offset(cx, clipY),
            size = Size(cw, clipH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }

    val waveY = h - 10.dp.toPx()
    val bars = 46
    val slot = trackW / bars
    for (i in 0 until bars) {
        val frac = i.toFloat() / bars.toFloat()
        val env = 0.22f + 0.78f * abs(sin(i * 0.62f + progress * 4f * PI.toFloat()))
        val bh = (env * 10.dp.toPx()).coerceAtLeast(2.dp.toPx())
        drawRoundRect(
            color = if (frac <= progress) VermilionDark.copy(alpha = 0.9f) else CarbonInk.copy(alpha = 0.18f),
            topLeft = Offset(padX + i * slot + 0.5.dp.toPx(), waveY - bh * 0.5f),
            size = Size((slot - 1.5.dp.toPx()).coerceAtLeast(1.5.dp.toPx()), bh),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
    }

    val headX = padX + trackW * progress.coerceIn(0f, 1f)
    drawLine(CarbonInk, Offset(headX, 1.dp.toPx()), Offset(headX, h - 1.dp.toPx()), 1.6.dp.toPx())
    drawCircle(VermilionDark, 3.dp.toPx(), Offset(headX, 3.dp.toPx()))
}

@Preview(name = "Hero Promo Light", showBackground = true)
@Preview(name = "Hero Promo Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun StudioHeroBannerPreview() {
    MotionXTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(16.dp)
        ) {
            StudioHeroBanner(onClick = {})
        }
    }
}
