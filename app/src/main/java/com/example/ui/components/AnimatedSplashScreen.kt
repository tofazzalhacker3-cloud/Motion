package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioOrange
import com.example.ui.theme.StudioPink
import com.example.ui.theme.StudioPurple
import com.example.ui.theme.StudioTeal
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun seg(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start).coerceAtLeast(0.001f)).coerceIn(0f, 1f)

private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)

private fun easeInCubic(x: Float): Float = x * x * x

private fun easeOutBack(x: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val v = x - 1f
    return (1f + c3 * v * v * v + c1 * v * v).coerceIn(0f, 1.18f)
}

/**
 * Multi-act professional animated splash screen for MotionX Studio:
 *  Act 1 (0.00-0.22): Blueprint grid, viewfinder brackets & Bezier keyframe path draw in
 *  Act 2 (0.16-0.46): Film-sprocket stage snaps in, 2D mascot waves, clapper/CC/play badges fly in
 *  Act 3 (0.30-0.58): Timeline clips, pulsing voiceover waveform & playhead scrub across
 *  Act 4 (0.54-0.72): All elements converge smoothly into the center with a luminous energy burst
 *  Act 5 (0.67-1.00): Real App Launcher Logo bursts forth with shimmering halo + MotionX Studio title
 */
@Composable
fun AnimatedMotionXSplash(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val exitAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splash_exit_alpha"
    )
    val exitScale by animateFloatAsState(
        targetValue = if (visible) 1f else 1.06f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splash_exit_scale"
    )
    if (exitAlpha <= 0.01f && !visible) return

    // Single synchronized master timeline driving every part in exact sequence
    val master = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        master.snapTo(0f)
        master.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3650, easing = LinearEasing)
        )
    }

    val infinite = rememberInfiniteTransition(label = "splash_ambient")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "ambient_phase"
    )

    val t = master.value
    val converge = easeInCubic(seg(t, 0.56f, 0.72f))
    val preRevealAlpha = (1f - seg(t, 0.65f, 0.74f)).coerceIn(0f, 1f)
    val logoPop = easeOutBack(seg(t, 0.68f, 0.82f))
    val logoAlpha = easeOutCubic(seg(t, 0.67f, 0.76f))
    val brandTitleIn = easeOutCubic(seg(t, 0.75f, 0.88f))
    val footerIn = easeOutCubic(seg(t, 0.82f, 0.94f))
    val burstT = seg(t, 0.65f, 0.86f)
    val sheenProgress = seg(t, 0.78f, 0.98f)
    val timelineFill = easeOutCubic(seg(t, 0.28f, 0.57f))

    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("animated_splash_screen")
            .graphicsLayer {
                alpha = exitAlpha
                scaleX = exitScale
                scaleY = exitScale
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF281A6E), Color(0xFF10173A), MidnightBg),
                    radius = 1280f
                )
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onDismiss)
    ) {
        // 1. Background Studio Grid, Floating Bokeh & Viewfinder Brackets
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioGridAndAtmosphere(ambientPhase, t, burstT)
        }

        // 2. Top Skip Hint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = "Tap to skip",
                style = MaterialTheme.typography.labelSmall,
                color = StudioMuted.copy(alpha = 0.68f * easeOutCubic(seg(t, 0.08f, 0.22f)))
            )
        }

        // 3. Acts 1–4: Part-by-Part 2D Animation + Motion Graphics converging into center
        if (preRevealAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 32.dp)
                    .graphicsLayer {
                        alpha = preRevealAlpha
                        val cScale = 1f - 0.56f * converge
                        scaleX = cScale
                        scaleY = cScale
                        rotationZ = converge * 10f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Multi-part animated 2D stage canvas
                Canvas(
                    modifier = Modifier
                        .size(270.dp)
                        .graphicsLayer {
                            translationY = converge * 44f
                        }
                ) {
                    drawPartByPartStage(t = t, phase = ambientPhase, converge = converge)
                }

                Spacer(Modifier.height(14.dp))

                // Sequential capability pills (2D Cartoon • Motion FX • Voice Sync)
                val pillBarIn = easeOutCubic(seg(t, 0.26f, 0.42f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        alpha = pillBarIn
                        translationY = (1f - pillBarIn) * 18f - converge * 38f
                    }
                ) {
                    SplashStagePill("2D Cartoon", StudioGold, active = t >= 0.26f)
                    SplashStagePill("Motion FX", StudioCyan, active = t >= 0.36f)
                    SplashStagePill("Voice Sync", StudioTeal, active = t >= 0.46f)
                }

                Spacer(Modifier.height(24.dp))

                // Mini Timeline Scrubber with clips + voiceover waveform sliding in & pulling inward
                val tlIn = easeOutCubic(seg(t, 0.24f, 0.38f))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 380.dp)
                        .height(62.dp)
                        .graphicsLayer {
                            alpha = tlIn
                            translationY = (1f - tlIn) * 26f - converge * 120f
                            scaleX = (1f - 0.42f * converge).coerceAtLeast(0.4f)
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xB80A0F2A))
                ) {
                    drawMiniTimelineIntro(progress = timelineFill, phase = ambientPhase, reveal = tlIn)
                }
            }
        }

        // 4. Convergence Energy Ring Flash right at the handoff into the App Logo
        if (burstT in 0.01f..0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.46f
                val maxR = minOf(size.width, size.height) * 0.52f
                val ringR = maxR * easeOutCubic(burstT)
                val ringAlpha = (1f - burstT).pow(1.6f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            StudioGold.copy(alpha = 0.42f * ringAlpha),
                            StudioCyan.copy(alpha = 0.22f * ringAlpha),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = (ringR * 0.72f).coerceAtLeast(10f)
                    ),
                    radius = (ringR * 0.72f).coerceAtLeast(10f),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = StudioGold.copy(alpha = ringAlpha * 0.85f),
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (8f * (1f - burstT)).coerceAtLeast(1.5f))
                )
                drawCircle(
                    color = StudioCyan.copy(alpha = ringAlpha * 0.65f),
                    radius = ringR * 0.74f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (4f * (1f - burstT)).coerceAtLeast(1f))
                )
            }
        }

        // 5. Act 5 Finale: Actual App Launcher Logo + MotionX Studio Reveal
        if (logoAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(180.dp)
                ) {
                    // Rotating glowing halo ring around the real App Logo
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = logoAlpha }
                    ) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        val r = size.minDimension * 0.46f
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(StudioPurple.copy(alpha = 0.48f), StudioCyan.copy(alpha = 0.16f), Color.Transparent),
                                center = c,
                                radius = r * 1.15f
                            ),
                            radius = r * 1.15f,
                            center = c
                        )
                        rotate(degrees = (ambientPhase * 180f / PI).toFloat(), pivot = c) {
                            drawArc(
                                brush = Brush.sweepGradient(listOf(StudioGold, StudioCyan, StudioPurple, StudioPink, StudioGold)),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(c.x - r, c.y - r),
                                size = Size(r * 2f, r * 2f),
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // REAL App Launcher Icon Logo inside sleek rounded squircle with diagonal sheen
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .graphicsLayer {
                                alpha = logoAlpha
                                scaleX = logoPop
                                scaleY = logoPop
                            }
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color(0xFF0A0F28))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.motionx_launcher_fg_1798045929507),
                            contentDescription = "MotionX Studio App Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle light sheen sweep across the logo
                        if (sheenProgress in 0.01f..0.99f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val sx = -size.width * 0.5f + size.width * 2.0f * sheenProgress
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent),
                                        start = Offset(sx - 48f, 0f),
                                        end = Offset(sx + 48f, size.height)
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandTitleIn
                        translationY = (1f - brandTitleIn) * 26f
                        scaleX = 0.92f + 0.08f * brandTitleIn
                        scaleY = 0.92f + 0.08f * brandTitleIn
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Motion",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "X",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = StudioGold
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioPurple.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = "STUDIO",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "2D Cartoon & Motion Video Creator",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.3.sp
                        ),
                        color = StudioMuted
                    )
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    text = "Created by Tofazzal Hossain",
                    style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.5.sp),
                    color = StudioMuted.copy(alpha = 0.82f),
                    modifier = Modifier.graphicsLayer {
                        alpha = footerIn
                        translationY = (1f - footerIn) * 14f
                    }
                )
            }
        }
    }
}

@Composable
private fun SplashStagePill(
    label: String,
    accent: Color,
    active: Boolean
) {
    val glow by animateFloatAsState(
        targetValue = if (active) 1f else 0.25f,
        animationSpec = tween(220),
        label = "splash_pill_glow"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = if (active) 0.20f else 0.06f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (active) 0.85f else 0.24f)),
        modifier = Modifier.graphicsLayer {
            alpha = glow
            val s = if (active) 1f else 0.90f
            scaleX = s
            scaleY = s
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) Color.White else StudioMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private fun DrawScope.drawStudioGridAndAtmosphere(
    phase: Float,
    t: Float,
    burstT: Float
) {
    val w = size.width
    val h = size.height
    val gridAlpha = (easeOutCubic(seg(t, 0f, 0.16f)) * (1f - burstT * 0.45f)).coerceIn(0f, 1f)

    // Blueprint grid
    val step = (w / 10f).coerceAtLeast(48f)
    val lineCol = Color.White.copy(alpha = 0.042f * gridAlpha)
    var x = 0f
    while (x <= w) {
        drawLine(lineCol, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= h) {
        drawLine(lineCol, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        y += step
    }

    // Soft orbiting bokeh
    val orbs = listOf(
        Triple(0.18f, 0.24f, StudioPurple.copy(alpha = 0.22f) to 150f),
        Triple(0.84f, 0.28f, StudioGold.copy(alpha = 0.15f) to 115f),
        Triple(0.22f, 0.72f, StudioCyan.copy(alpha = 0.14f) to 125f),
        Triple(0.80f, 0.78f, StudioPink.copy(alpha = 0.14f) to 135f)
    )
    orbs.forEachIndexed { idx, (fx, fy, pair) ->
        val cx = w * fx + sin(phase + idx * 1.4f) * 18f
        val cy = h * fy + cos(phase * 0.8f + idx * 1.1f) * 14f
        drawCircle(
            brush = Brush.radialGradient(listOf(pair.first, Color.Transparent), Offset(cx, cy), pair.second),
            radius = pair.second,
            center = Offset(cx, cy)
        )
    }

    // Floating vector keyframe diamonds pulling briefly inward during convergence
    val convergePull = easeInCubic(seg(t, 0.56f, 0.72f)) * (1f - seg(t, 0.72f, 0.88f))
    val seeds = listOf(
        Triple(0.12f, 0.20f, StudioGold),
        Triple(0.88f, 0.18f, StudioCyan),
        Triple(0.10f, 0.56f, StudioTeal),
        Triple(0.90f, 0.62f, StudioOrange),
        Triple(0.22f, 0.84f, StudioPink),
        Triple(0.78f, 0.86f, StudioPurple)
    )
    seeds.forEachIndexed { idx, (fx, fy, col) ->
        val bx = w * fx + sin(phase * 1.2f + idx * 2.1f) * 10f
        val by = h * fy + cos(phase + idx * 1.7f) * 12f
        val cx = bx + (w * 0.5f - bx) * convergePull * 0.55f
        val cy = by + (h * 0.46f - by) * convergePull * 0.55f
        val alpha = easeOutCubic(seg(t, 0.04f * idx, 0.14f + 0.04f * idx)) * 0.72f
        drawDiamondShape(Offset(cx, cy), 8f, col.copy(alpha = alpha), strokeOnly = idx % 2 == 0)
    }
}

private fun DrawScope.drawPartByPartStage(
    t: Float,
    phase: Float,
    converge: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val unit = minOf(w, h)

    // Part 1: Camera Viewfinder Corner Brackets snap in from outside
    val bracketIn = easeOutCubic(seg(t, 0.02f, 0.18f))
    val bracketSpread = (1f - bracketIn) * 38f - converge * 30f
    val cardW = unit * 0.64f
    val cardH = unit * 0.64f
    val cl = cx - cardW * 0.5f
    val ct = cy - cardH * 0.5f
    val cr = cl + cardW
    val cb = ct + cardH
    val bl = unit * 0.11f
    val bColorL = StudioCyan.copy(alpha = bracketIn)
    val bColorR = StudioPurple.copy(alpha = bracketIn)
    // Top-left
    drawLine(bColorL, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread + bl, ct - 12f - bracketSpread), 5f, StrokeCap.Round)
    drawLine(bColorL, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread + bl), 5f, StrokeCap.Round)
    // Top-right
    drawLine(bColorR, Offset(cr + 12f + bracketSpread - bl, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), 5f, StrokeCap.Round)
    drawLine(bColorR, Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread + bl), 5f, StrokeCap.Round)
    // Bottom-left
    drawLine(bColorR, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread - bl), Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), 5f, StrokeCap.Round)
    drawLine(bColorR, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), Offset(cl - 12f - bracketSpread + bl, cb + 12f + bracketSpread), 5f, StrokeCap.Round)
    // Bottom-right
    drawLine(bColorL, Offset(cr + 12f + bracketSpread - bl, cb + 12f + bracketSpread), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), 5f, StrokeCap.Round)
    drawLine(bColorL, Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread - bl), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), 5f, StrokeCap.Round)

    // Part 2: Film Viewport Card scales cleanly in
    val stagePop = easeOutBack(seg(t, 0.10f, 0.27f))
    if (stagePop > 0.01f) {
        scale(scale = stagePop, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = StudioPurple.copy(alpha = 0.30f),
                topLeft = Offset(cl - 5f, ct - 5f),
                size = Size(cardW + 10f, cardH + 10f),
                cornerRadius = CornerRadius(34f, 34f)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF1F2B73), Color(0xFF3E267A), Color(0xFF151E48)),
                    startY = ct,
                    endY = ct + cardH
                ),
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(30f, 30f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(30f, 30f),
                style = Stroke(2f)
            )
            // Film sprocket holes
            for (i in 0..3) {
                val hy = ct + cardH * (0.18f + i * 0.21f)
                drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(cl + 8f, hy - 4f), Size(7f, 8f), CornerRadius(2f, 2f))
                drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(cr - 15f, hy - 4f), Size(7f, 8f), CornerRadius(2f, 2f))
            }
        }
    }

    // Part 3: Bezier Motion Curve draws progressively left-to-right with keyframes popping along it
    val curveFrac = easeOutCubic(seg(t, 0.14f, 0.38f))
    if (curveFrac > 0.01f) {
        val p0 = Offset(cl + cardW * 0.16f, ct + cardH * 0.72f)
        val c1 = Offset(cl + cardW * 0.36f, ct + cardH * 0.16f)
        val c2 = Offset(cl + cardW * 0.64f, ct + cardH * 0.80f)
        val p3 = Offset(cl + cardW * 0.84f, ct + cardH * 0.28f)
        val fullPath = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
        }
        val pm = PathMeasure().apply { setPath(fullPath, false) }
        val segPath = Path()
        pm.getSegment(0f, pm.length * curveFrac, segPath, true)
        drawPath(
            path = segPath,
            color = StudioGold.copy(alpha = 0.82f),
            style = Stroke(width = 3.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), -phase * 14f), cap = StrokeCap.Round)
        )
        if (curveFrac > 0.08f) drawDiamondShape(p0, 8f, StudioCyan, false)
        if (curveFrac > 0.50f) drawDiamondShape(Offset((c1.x + c2.x) * 0.5f, (c1.y + c2.y) * 0.5f), 8f, StudioGold, false)
        if (curveFrac > 0.92f) drawDiamondShape(p3, 8f, StudioPink, false)
    }

    // Part 4: 2D Cartoon Character pops onto stage with bounce + friendly wave
    val charPop = easeOutBack(seg(t, 0.22f, 0.38f))
    if (charPop > 0.01f) {
        val groundY = ct + cardH * 0.83f
        val bounce = abs(sin(phase * 2.2f)) * unit * 0.036f
        val squash = 1f - 0.06f * (1f - abs(sin(phase * 2.2f)))
        val stretch = 1f / squash
        val charX = cx - cardW * 0.01f
        val charBottomY = groundY - bounce

        drawOval(
            color = Color.Black.copy(alpha = 0.34f * charPop.coerceIn(0f, 1f)),
            topLeft = Offset(charX - unit * 0.11f * charPop, groundY - 5f),
            size = Size(unit * 0.22f * charPop, 12f)
        )

        translate(left = charX, top = charBottomY) {
            scale(scale = charPop, pivot = Offset.Zero) {
                val bodyH = unit * 0.155f * stretch
                val bodyW = unit * 0.112f * squash
                val bodyTop = -bodyH - unit * 0.035f
                val legSwing = sin(phase * 4.2f) * 5f
                drawLine(Color(0xFF93C5FD), Offset(-bodyW * 0.24f, -unit * 0.04f), Offset(-bodyW * 0.28f - legSwing, 0f), 8f, StrokeCap.Round)
                drawLine(Color(0xFF93C5FD), Offset(bodyW * 0.24f, -unit * 0.04f), Offset(bodyW * 0.28f + legSwing, 0f), 8f, StrokeCap.Round)
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(StudioGold, StudioOrange)),
                    topLeft = Offset(-bodyW * 0.5f, bodyTop),
                    size = Size(bodyW, bodyH * 0.72f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                val waveAngle = -28f + sin(phase * 5.2f) * 26f
                rotate(degrees = waveAngle, pivot = Offset(bodyW * 0.44f, bodyTop + 12f)) {
                    drawLine(StudioGold, Offset(bodyW * 0.44f, bodyTop + 12f), Offset(bodyW * 0.90f, bodyTop - 16f), 8f, StrokeCap.Round)
                    drawCircle(Color(0xFFFFD8B1), radius = 7f, center = Offset(bodyW * 0.92f, bodyTop - 18f))
                }
                drawLine(StudioOrange, Offset(-bodyW * 0.44f, bodyTop + 12f), Offset(-bodyW * 0.76f, bodyTop + 32f), 8f, StrokeCap.Round)
                val headR = unit * 0.088f
                val headCy = bodyTop - headR * 0.85f
                drawCircle(Color(0xFFFFD8B1), radius = headR, center = Offset(0f, headCy))
                drawArc(
                    color = Color(0xFF1E1B4B),
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = true,
                    topLeft = Offset(-headR * 1.03f, headCy - headR * 1.05f),
                    size = Size(headR * 2.06f, headR * 1.55f)
                )
                val blink = sin(phase * 1.6f) > 0.96f
                if (blink) {
                    drawLine(Color(0xFF1E1B4B), Offset(-headR * 0.44f, headCy + 1f), Offset(-headR * 0.16f, headCy + 1f), 3f, StrokeCap.Round)
                    drawLine(Color(0xFF1E1B4B), Offset(headR * 0.16f, headCy + 1f), Offset(headR * 0.44f, headCy + 1f), 3f, StrokeCap.Round)
                } else {
                    drawCircle(Color(0xFF1E1B4B), 3.8f, Offset(-headR * 0.30f, headCy + 1f))
                    drawCircle(Color(0xFF1E1B4B), 3.8f, Offset(headR * 0.30f, headCy + 1f))
                }
                drawArc(
                    color = Color(0xFFB45309),
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(-headR * 0.32f, headCy + headR * 0.08f),
                    size = Size(headR * 0.64f, headR * 0.46f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
        }
    }

    // Part 5: Orbiting Studio Badges fly in sequentially, then converge right onto center!
    val clapIn = easeOutBack(seg(t, 0.30f, 0.45f))
    if (clapIn > 0.01f) {
        val bx = cl - 14f + (cx - (cl - 14f)) * converge
        val by = ct + 10f + sin(phase * 1.5f) * 5f + (cy - (ct + 10f)) * converge
        translate(bx, by) {
            scale(clapIn) {
                rotate(-12f + sin(phase * 2f) * 5f) {
                    drawRoundRect(StudioPurple, Offset(-22f, -14f), Size(44f, 30f), CornerRadius(7f, 7f))
                    val tri = Path().apply { moveTo(-6f, -6f); lineTo(10f, 1f); lineTo(-6f, 8f); close() }
                    drawPath(tri, Color.White)
                    rotate(-12f - abs(sin(phase * 2.4f)) * 12f, pivot = Offset(-22f, -14f)) {
                        drawRoundRect(StudioGold, Offset(-22f, -23f), Size(44f, 9f), CornerRadius(3f, 3f))
                    }
                }
            }
        }
    }

    val ccIn = easeOutBack(seg(t, 0.36f, 0.50f))
    if (ccIn > 0.01f) {
        val bx = cr - 18f + (cx - (cr - 18f)) * converge
        val by = ct - 22f + sin(phase * 2f + 1f) * 5f + (cy - (ct - 22f)) * converge
        translate(bx, by) {
            scale(ccIn) {
                drawRoundRect(Color(0xEE111827), Offset(-21f, -11f), Size(42f, 22f), CornerRadius(6f, 6f))
                drawRoundRect(StudioGold, Offset(-21f, -11f), Size(42f, 22f), CornerRadius(6f, 6f), style = Stroke(1.8f))
                drawLine(Color.White, Offset(-13f, -3f), Offset(13f, -3f), 2.5f, StrokeCap.Round)
                drawLine(StudioGold, Offset(-9f, 3f), Offset(9f, 3f), 2.5f, StrokeCap.Round)
            }
        }
    }

    val playIn = easeOutBack(seg(t, 0.42f, 0.55f))
    if (playIn > 0.01f) {
        val bx = cr + 8f + (cx - (cr + 8f)) * converge
        val by = cb - 14f + cos(phase * 1.7f) * 5f + (cy - (cb - 14f)) * converge
        translate(bx, by) {
            scale(playIn) {
                drawCircle(StudioTeal, radius = 20f, center = Offset.Zero)
                drawCircle(Color.White.copy(alpha = 0.6f), radius = 20f, center = Offset.Zero, style = Stroke(2f))
                val pTri = Path().apply { moveTo(-5f, -8f); lineTo(9f, 0f); lineTo(-5f, 8f); close() }
                drawPath(pTri, Color.White)
            }
        }
    }
}

private fun DrawScope.drawMiniTimelineIntro(
    progress: Float,
    phase: Float,
    reveal: Float
) {
    val w = size.width
    val h = size.height
    val padX = 16f
    val trackW = (w - padX * 2f).coerceAtLeast(40f)

    drawRoundRect(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = Offset(1f, 1f),
        size = Size(w - 2f, h - 2f),
        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
        style = Stroke(1.2.dp.toPx())
    )

    val track1Y = h * 0.22f
    val clipH = h * 0.27f
    val clips = listOf(
        Triple(0f, 0.34f, listOf(StudioGold, StudioOrange)),
        Triple(0.36f, 0.30f, listOf(StudioPurple, StudioPink)),
        Triple(0.68f, 0.32f, listOf(StudioCyan, StudioTeal))
    )
    clips.forEachIndexed { idx, (startFrac, lenFrac, colors) ->
        val clipReveal = ((reveal * 1.5f) - idx * 0.2f).coerceIn(0f, 1f)
        val cx = padX + trackW * startFrac
        val cw = trackW * lenFrac * clipReveal
        val active = progress >= startFrac
        if (cw > 2f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(colors.map { it.copy(alpha = if (active) 0.94f else 0.30f) }),
                topLeft = Offset(cx, track1Y),
                size = Size(cw, clipH),
                cornerRadius = CornerRadius(7f, 7f)
            )
        }
    }

    val waveY = h * 0.72f
    val barCount = 32
    val slotW = trackW / barCount
    for (i in 0 until barCount) {
        val frac = i.toFloat() / barCount.toFloat()
        val amp = 0.26f + 0.74f * abs(sin(phase * 2.2f + i * 0.55f))
        val bh = (amp * h * 0.26f * reveal).coerceAtLeast(3f)
        val col = if (frac <= progress) StudioGold else Color.White.copy(alpha = 0.25f)
        drawRoundRect(
            color = col,
            topLeft = Offset(padX + i * slotW + 2f, waveY - bh * 0.5f),
            size = Size((slotW - 4f).coerceAtLeast(2.5f), bh),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }

    val headX = padX + trackW * progress.coerceIn(0f, 1f)
    drawLine(Color.White, Offset(headX, 5f), Offset(headX, h - 5f), 2.8f, StrokeCap.Round)
    drawDiamondShape(Offset(headX, 7f), 6f, StudioGold, strokeOnly = false)
}

private fun DrawScope.drawDiamondShape(
    center: Offset,
    radius: Float,
    color: Color,
    strokeOnly: Boolean
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    if (strokeOnly) {
        drawPath(path, color, style = Stroke(2.2f, join = StrokeJoin.Round))
    } else {
        drawPath(path, color)
    }
}
