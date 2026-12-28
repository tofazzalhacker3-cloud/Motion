package com.studio.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.studio.app.ui.theme.VermilionDark
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private fun seg(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start).coerceAtLeast(0.001f)).coerceIn(0f, 1f)

private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)

private fun easeInCubic(x: Float): Float = x * x * x

private fun easeInOutCubic(x: Float): Float =
    if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f

private fun easeOutBack(x: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val v = x - 1f
    return (1f + c3 * v * v * v + c1 * v * v).coerceIn(0f, 1.12f)
}

private val LogoCelBlueTop = Color(0xFF3A5EE6)
private val LogoCelBlueBottom = Color(0xFF1F3BB0)
private val LogoCelPaperTop = Color(0xFFF7F4EE)
private val LogoCelPaperBottom = Color(0xFFE7E1D4)
private val LogoInk = Color(0xFF161616)
private val LogoVermilionTop = Color(0xFFFF6145)
private val LogoVermilionBottom = Color(0xFFD93B21)

/**
 * Multi-act animated splash screen for 2D Studio:
 *  Act 1 (0.00-0.18): Drafting grid, viewfinder crop brackets & Bezier curve draw in
 *  Act 2 (0.12-0.40): Film-sprocket viewport snaps in, 2D character waves, editing markers arrive
 *  Act 3 (0.20-0.48): Timeline clips, voiceover waveform & vermilion playhead scrub across
 *  Act 4 (0.44-0.56): Elements converge cleanly to center registration point & clear the stage
 *  Act 5 (0.54-1.00): 2D Studio cel emblem assembles part-by-part (back cel -> front cel -> "2" stroke -> keyframe diamond) + masthead
 */
@Composable
fun AnimatedMotionXSplash(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val exitAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "splash_exit_alpha"
    )
    val exitScale by animateFloatAsState(
        targetValue = if (visible) 1f else 1.03f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "splash_exit_scale"
    )
    if (exitAlpha <= 0.01f && !visible) return

    val master = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        master.snapTo(0f)
        master.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 4200, easing = LinearEasing)
        )
    }

    val infinite = rememberInfiniteTransition(label = "splash_ambient")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "ambient_phase"
    )

    val t = master.value
    val converge = easeInCubic(seg(t, 0.45f, 0.57f))
    val preRevealAlpha = (1f - seg(t, 0.50f, 0.58f)).coerceIn(0f, 1f)
    val handoffPulse = seg(t, 0.52f, 0.66f)
    val timelineFill = easeOutCubic(seg(t, 0.20f, 0.47f))

    val finaleVisible = t >= 0.54f
    val bracketsProg = easeOutBack(seg(t, 0.55f, 0.65f))
    val bracketsStrokeProg = easeOutCubic(seg(t, 0.55f, 0.64f))
    val celBackProg = easeOutBack(seg(t, 0.57f, 0.69f))
    val celFrontStrokeProg = easeInOutCubic(seg(t, 0.62f, 0.74f))
    val celFrontFillProg = easeOutCubic(seg(t, 0.68f, 0.78f))
    val numeralProg = easeInOutCubic(seg(t, 0.73f, 0.87f))
    val diamondProg = easeOutBack(seg(t, 0.83f, 0.92f))
    val lockTickPulse = seg(t, 0.85f, 0.94f)
    val specularSweep = seg(t, 0.88f, 0.98f)
    val brandTitleIn = easeOutCubic(seg(t, 0.80f, 0.91f))
    val ruleExpand = easeOutCubic(seg(t, 0.83f, 0.93f))
    val footerIn = easeOutCubic(seg(t, 0.87f, 0.96f))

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
            .background(CarbonBg)
            .clickable(interactionSource = interaction, indication = null, onClick = onDismiss)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioGridAndMarks(ambientPhase, t, handoffPulse)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(VermilionDark)
                )
                Text(
                    text = "TC ${formatTimecode(t * 4.2f)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = CarbonInkMuted
                )
            }
            Text(
                text = "SKIP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 1.2.sp
                ),
                color = CarbonInkMuted.copy(alpha = 0.85f * easeOutCubic(seg(t, 0.06f, 0.16f)))
            )
        }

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
                        rotationZ = converge * 6f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(258.dp)
                        .graphicsLayer {
                            translationY = converge * 38f
                        }
                ) {
                    drawPartByPartStage(t = t / 0.82f, phase = ambientPhase, converge = converge)
                }

                Spacer(Modifier.height(16.dp))

                val pillBarIn = easeOutCubic(seg(t, 0.18f, 0.32f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        alpha = pillBarIn
                        translationY = (1f - pillBarIn) * 14f - converge * 32f
                    }
                ) {
                    SplashStageTag("2D SCENE", active = t >= 0.20f)
                    SplashStageTag("RIG + MOOD", active = t >= 0.28f)
                    SplashStageTag("VOICE + SFX", active = t >= 0.36f)
                }

                Spacer(Modifier.height(22.dp))

                val tlIn = easeOutCubic(seg(t, 0.18f, 0.30f))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(58.dp)
                        .graphicsLayer {
                            alpha = tlIn
                            translationY = (1f - tlIn) * 20f - converge * 100f
                            scaleX = (1f - 0.42f * converge).coerceAtLeast(0.4f)
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(CarbonSurface)
                ) {
                    drawMiniTimelineIntro(progress = timelineFill, phase = ambientPhase, reveal = tlIn)
                }
            }
        }

        if (handoffPulse in 0.01f..0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.44f
                val maxR = minOf(size.width, size.height) * 0.36f
                val ringR = maxR * easeOutCubic(handoffPulse)
                val ringAlpha = (1f - handoffPulse).pow(1.6f)
                drawCircle(
                    color = CarbonInk.copy(alpha = ringAlpha * 0.30f),
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = VermilionDark.copy(alpha = ringAlpha * 0.65f),
                    radius = ringR * 0.72f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.dp.toPx() * (1f - handoffPulse)).coerceAtLeast(0.8f))
                )
            }
        }

        if (finaleVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(204.dp)
                        .testTag("splash_vector_logo_nobg")
                        .graphicsLayer {
                            val settled = seg(t, 0.86f, 1.0f)
                            translationY = sin(ambientPhase * 1.4f) * 3.dp.toPx() * settled
                        }
                ) {
                    drawTwoDStudioLogoPartByPart(
                        celBackProg = celBackProg,
                        celFrontStrokeProg = celFrontStrokeProg,
                        celFrontFillProg = celFrontFillProg,
                        numeralProg = numeralProg,
                        diamondProg = diamondProg,
                        bracketsProg = bracketsProg,
                        bracketsStrokeProg = bracketsStrokeProg,
                        lockTickPulse = lockTickPulse,
                        specularSweep = specularSweep
                    )
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandTitleIn
                        translationY = (1f - brandTitleIn) * 16f
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "2D ",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = VermilionDark
                        )
                        Text(
                            text = "Studio",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = CarbonInk
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = VermilionDark
                        ) {
                            Text(
                                text = "STUDIO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .width((180.dp * ruleExpand).coerceAtLeast(1.dp))
                            .height(1.dp)
                            .background(CarbonHairline)
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "2D Cartoon Animation Studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarbonInkMuted
                    )
                }

                Spacer(Modifier.height(34.dp))

                Text(
                    text = "Developer: Tofazzal Hossain",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 0.6.sp
                    ),
                    color = CarbonInkMuted.copy(alpha = 0.80f),
                    modifier = Modifier.graphicsLayer {
                        alpha = footerIn
                        translationY = (1f - footerIn) * 10f
                    }
                )
            }
        }
    }
}

internal fun DrawScope.drawTwoDStudioLogoPartByPart(
    celBackProg: Float,
    celFrontStrokeProg: Float,
    celFrontFillProg: Float,
    numeralProg: Float,
    diamondProg: Float,
    bracketsProg: Float,
    bracketsStrokeProg: Float,
    lockTickPulse: Float,
    specularSweep: Float
) {
    val s = size.minDimension / 100f
    fun pt(x: Float, y: Float) = Offset(x * s, y * s)

    // Mapped cleanly from ic_launcher_foreground.xml (108x108) into 0..100 vector stage:
    // scale = 1.36 around pivot (54, 54) -> centered at (50, 50)
    fun mapX(x: Float) = ((x - 54f) * 1.36f + 50f) * s
    fun mapY(y: Float) = ((y - 54f) * 1.36f + 50f) * s

    val backCelPath = Path().apply {
        val l = mapX(27f)
        val t = mapY(29f)
        val r = mapX(79f)
        val b = mapY(79f)
        val rad = 5.4f * s
        moveTo(l + rad, t)
        lineTo(r - rad, t)
        quadraticTo(r, t, r, t + rad)
        lineTo(r, b - rad)
        quadraticTo(r, b, r - rad, b)
        lineTo(l + rad, b)
        quadraticTo(l, b, l, b - rad)
        lineTo(l, t + rad)
        quadraticTo(l, t, l + rad, t)
        close()
    }

    val frontCelPath = Path().apply {
        val l = mapX(28f)
        val t = mapY(30f)
        val r = mapX(80f)
        val b = mapY(78f)
        val rad = 5.4f * s
        moveTo(l + rad, t)
        lineTo(r - rad, t)
        quadraticTo(r, t, r, t + rad)
        lineTo(r, b - rad)
        quadraticTo(r, b, r - rad, b)
        lineTo(l + rad, b)
        quadraticTo(l, b, l, b - rad)
        lineTo(l, t + rad)
        quadraticTo(l, t, l + rad, t)
        close()
    }

    val numeralTwoPath = Path().apply {
        moveTo(mapX(41.5f), mapY(47.5f))
        cubicTo(
            mapX(41.5f), mapY(40.5f),
            mapX(47.5f), mapY(38.5f),
            mapX(52.8f), mapY(38.5f)
        )
        cubicTo(
            mapX(59.2f), mapY(38.5f),
            mapX(62.8f), mapY(42.2f),
            mapX(62.8f), mapY(46.8f)
        )
        cubicTo(
            mapX(62.8f), mapY(52.8f),
            mapX(54.0f), mapY(57.4f),
            mapX(41.2f), mapY(68.2f)
        )
        lineTo(mapX(62.5f), mapY(68.2f))
    }

    val celCenter = pt(50f, 50f)

    // 1. Corner viewfinder registration brackets (matching studio carbon + vermilion palette)
    if (bracketsStrokeProg > 0.01f) {
        val slideOffset = (1f - bracketsProg) * 11f * s
        val armLen = 15.5f * s
        val barThick = 2.6f * s
        val pad = 7.5f * s
        val end = 92.5f * s
        val bracketAlpha = bracketsStrokeProg.coerceIn(0f, 1f)

        drawHollowBracket(
            corner = Offset(pad - slideOffset, pad - slideOffset),
            dirX = 1f, dirY = 1f,
            armLen = armLen, thick = barThick, strokeW = 1.0f * s,
            borderBrush = Brush.linearGradient(
                listOf(VermilionDark, LogoCelBlueTop),
                Offset(pad, pad), Offset(pad + armLen, pad + armLen)
            ),
            alpha = bracketAlpha
        )
        drawHollowBracket(
            corner = Offset(end + slideOffset, pad - slideOffset),
            dirX = -1f, dirY = 1f,
            armLen = armLen, thick = barThick, strokeW = 1.0f * s,
            borderBrush = Brush.linearGradient(
                listOf(CarbonInk.copy(alpha = 0.78f), LogoCelBlueTop),
                Offset(end - armLen, pad), Offset(end, pad + armLen)
            ),
            alpha = bracketAlpha
        )
        drawHollowBracket(
            corner = Offset(pad - slideOffset, end + slideOffset),
            dirX = 1f, dirY = -1f,
            armLen = armLen, thick = barThick, strokeW = 1.0f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoCelBlueTop, CarbonInk.copy(alpha = 0.78f)),
                Offset(pad, end - armLen), Offset(pad + armLen, end)
            ),
            alpha = bracketAlpha
        )
        drawHollowBracket(
            corner = Offset(end + slideOffset, end + slideOffset),
            dirX = -1f, dirY = -1f,
            armLen = armLen, thick = barThick, strokeW = 1.0f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoVermilionTop, VermilionDark),
                Offset(end - armLen, end - armLen), Offset(end, end)
            ),
            alpha = bracketAlpha
        )
    }

    // 2. Back Cobalt Animation Cel (rotates smoothly to -8 degrees)
    if (celBackProg > 0.01f) {
        val backScale = (0.72f + 0.28f * celBackProg).coerceIn(0.1f, 1.08f)
        val backAngle = -8f * celBackProg.coerceIn(0f, 1.1f)
        val backAlpha = celBackProg.coerceIn(0f, 1f)

        rotate(degrees = backAngle, pivot = celCenter) {
            scale(scale = backScale, pivot = celCenter) {
                translate(left = 0f, top = 2.6f * s) {
                    drawPath(
                        path = backCelPath,
                        color = Color.Black.copy(alpha = 0.36f * backAlpha)
                    )
                }
                drawPath(
                    path = backCelPath,
                    brush = Brush.linearGradient(
                        colors = listOf(LogoCelBlueTop, LogoCelBlueBottom),
                        start = pt(16f, 16f),
                        end = pt(82f, 84f)
                    ),
                    alpha = backAlpha
                )
                drawPath(
                    path = backCelPath,
                    color = Color.White.copy(alpha = 0.22f * backAlpha),
                    style = Stroke(width = 1.15f * s, join = StrokeJoin.Round)
                )
            }
        }
    }

    // 3. Front Paper-Cream Animation Cel (perimeter sketches first, then paper fill & peg-bar holes sweep in)
    if (celFrontStrokeProg > 0.01f) {
        if (celFrontFillProg > 0.01f) {
            // Subtle shadow over cobalt back cel
            translate(left = 1.2f * s, top = 2.2f * s) {
                drawPath(
                    path = frontCelPath,
                    color = Color.Black.copy(alpha = 0.28f * celFrontFillProg)
                )
            }
            val fillBottom = mapY(30f) + (mapY(78f) - mapY(30f) + 4f * s) * celFrontFillProg
            clipRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = fillBottom
            ) {
                drawPath(
                    path = frontCelPath,
                    brush = Brush.linearGradient(
                        colors = listOf(LogoCelPaperTop, LogoCelPaperBottom),
                        start = pt(20f, 18f),
                        end = pt(84f, 82f)
                    )
                )
                // Animator cel registration peg-bar holes along top margin
                val holeY = mapY(34.2f)
                val holeXs = listOf(mapX(44f), mapX(54f), mapX(64f))
                holeXs.forEachIndexed { idx, hx ->
                    val hReveal = ((celFrontFillProg * 1.4f) - idx * 0.14f).coerceIn(0f, 1f)
                    if (hReveal > 0.05f) {
                        val rx = (if (idx == 1) 2.3f else 1.7f) * s * hReveal
                        val ry = 1.35f * s * hReveal
                        drawOval(
                            color = LogoInk.copy(alpha = 0.18f * hReveal),
                            topLeft = Offset(hx - rx, holeY - ry),
                            size = Size(rx * 2f, ry * 2f)
                        )
                        drawOval(
                            color = LogoInk.copy(alpha = 0.38f * hReveal),
                            topLeft = Offset(hx - rx, holeY - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 0.75f * s)
                        )
                    }
                }
                // Faint animation ground-rule guideline
                drawLine(
                    color = LogoCelBlueTop.copy(alpha = 0.14f * celFrontFillProg),
                    start = Offset(mapX(33f), mapY(68.2f)),
                    end = Offset(mapX(74f), mapY(68.2f)),
                    strokeWidth = 0.9f * s,
                    cap = StrokeCap.Round
                )
            }
        }

        // Perimeter ink outline draws via PathMeasure
        val celPm = PathMeasure().apply { setPath(frontCelPath, false) }
        val celSeg = Path()
        celPm.getSegment(0f, celPm.length * celFrontStrokeProg.coerceIn(0f, 1f), celSeg, true)
        drawPath(
            path = celSeg,
            color = LogoInk,
            style = Stroke(width = 3.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        if (celFrontStrokeProg in 0.04f..0.95f) {
            val nibPos = celPm.getPosition(celPm.length * celFrontStrokeProg)
            drawCircle(VermilionDark.copy(alpha = 0.45f), radius = 3.8f * s, center = nibPos)
            drawCircle(Color.White, radius = 1.6f * s, center = nibPos)
        }
    }

    // 4. Bold Geometric "2" Stroke draws along Bezier curve with live pen spark
    if (numeralProg > 0.01f) {
        val numPm = PathMeasure().apply { setPath(numeralTwoPath, false) }
        val numSeg = Path()
        numPm.getSegment(0f, numPm.length * numeralProg.coerceIn(0f, 1f), numSeg, true)

        drawPath(
            path = numSeg,
            color = LogoInk,
            style = Stroke(width = 7.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Subtle crisp bevel highlight inside the stroke
        drawPath(
            path = numSeg,
            color = Color.White.copy(alpha = 0.12f),
            style = Stroke(width = 1.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (numeralProg in 0.03f..0.97f) {
            val penTip = numPm.getPosition(numPm.length * numeralProg)
            drawCircle(VermilionDark.copy(alpha = 0.45f), radius = 5.2f * s, center = penTip)
            drawCircle(VermilionDark, radius = 2.6f * s, center = penTip)
            drawCircle(Color.White, radius = 1.2f * s, center = penTip)
        }
    }

    // 5. 45-degree Vermilion Keyframe Diamond snaps at baseline right + pulse ring
    if (diamondProg > 0.01f) {
        val dCenter = Offset(mapX(69.5f), mapY(68.2f))
        val dScale = diamondProg.coerceIn(0.01f, 1.15f)
        val dAngle = 45f * diamondProg.coerceIn(0f, 1f)
        val half = 5.05f * s

        rotate(degrees = dAngle, pivot = dCenter) {
            scale(scale = dScale, pivot = dCenter) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(LogoVermilionTop, LogoVermilionBottom),
                        start = Offset(dCenter.x - half, dCenter.y - half),
                        end = Offset(dCenter.x + half, dCenter.y + half)
                    ),
                    topLeft = Offset(dCenter.x - half, dCenter.y - half),
                    size = Size(half * 2f, half * 2f),
                    cornerRadius = CornerRadius(1.1f * s, 1.1f * s)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(dCenter.x - half, dCenter.y - half),
                    size = Size(half * 2f, half * 2f),
                    cornerRadius = CornerRadius(1.1f * s, 1.1f * s),
                    style = Stroke(width = 0.8f * s)
                )
            }
        }

        if (lockTickPulse in 0.01f..0.99f) {
            val tickAlpha = (1f - lockTickPulse).pow(1.4f) * 0.85f
            drawCircle(
                color = VermilionDark.copy(alpha = tickAlpha),
                radius = (5.5f + 9.5f * lockTickPulse) * s,
                center = dCenter,
                style = Stroke(width = 1.4f * s)
            )
            val pad = 7.5f * s
            val end = 92.5f * s
            val push = lockTickPulse * 4.5f * s
            val len = 3.4f * s
            val tStroke = 1.1f * s
            drawLine(VermilionDark.copy(tickAlpha), Offset(pad - push, pad - push), Offset(pad - push - len, pad - push - len), tStroke, StrokeCap.Round)
            drawLine(LogoCelBlueTop.copy(tickAlpha), Offset(end + push, pad - push), Offset(end + push + len, pad - push - len), tStroke, StrokeCap.Round)
            drawLine(LogoCelBlueTop.copy(tickAlpha), Offset(pad - push, end + push), Offset(pad - push - len, end + push + len), tStroke, StrokeCap.Round)
            drawLine(VermilionDark.copy(tickAlpha), Offset(end + push, end + push), Offset(end + push + len, end + push + len), tStroke, StrokeCap.Round)
        }
    }

    // 6. Specular Studio Sheen sweep across the finished cel stack
    if (specularSweep in 0.01f..0.99f && celFrontFillProg > 0.5f) {
        val sx = (8f + 86f * specularSweep) * s
        val sheenBrush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.36f), Color.Transparent),
            start = Offset(sx - 10f * s, 12f * s),
            end = Offset(sx + 10f * s, 88f * s)
        )
        clipPath(frontCelPath) {
            drawRect(brush = sheenBrush)
        }
    }
}

private fun DrawScope.drawHollowBracket(
    corner: Offset,
    dirX: Float,
    dirY: Float,
    armLen: Float,
    thick: Float,
    strokeW: Float,
    borderBrush: Brush,
    alpha: Float
) {
    val cx = corner.x
    val cy = corner.y
    val p = Path().apply {
        moveTo(cx, cy)
        lineTo(cx + dirX * armLen, cy)
        lineTo(cx + dirX * armLen, cy + dirY * thick)
        lineTo(cx + dirX * thick, cy + dirY * thick)
        lineTo(cx + dirX * thick, cy + dirY * armLen)
        lineTo(cx, cy + dirY * armLen)
        close()
    }
    drawPath(path = p, brush = borderBrush, alpha = 0.16f * alpha)
    drawPath(
        path = p,
        brush = borderBrush,
        alpha = alpha,
        style = Stroke(width = strokeW, join = StrokeJoin.Round)
    )
}

@Composable
private fun SplashStageTag(
    label: String,
    active: Boolean
) {
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.35f,
        animationSpec = tween(200),
        label = "splash_tag_alpha"
    )
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (active) CarbonSurfaceRaised else CarbonSurface,
        border = BorderStroke(1.dp, if (active) VermilionDark else CarbonHairline),
        modifier = Modifier.graphicsLayer { this.alpha = alpha }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.8.sp
            ),
            color = if (active) CarbonInk else CarbonInkMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun DrawScope.drawStudioGridAndMarks(
    phase: Float,
    t: Float,
    handoffPulse: Float
) {
    val w = size.width
    val h = size.height
    val gridAlpha = (easeOutCubic(seg(t, 0f, 0.14f)) * (1f - handoffPulse * 0.45f)).coerceIn(0f, 1f)

    val step = (w / 9f).coerceAtLeast(48f)
    val lineCol = CarbonInk.copy(alpha = 0.04f * gridAlpha)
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

    val markFade = (1f - seg(t, 0.50f, 0.62f)).coerceIn(0f, 1f)
    if (markFade > 0.01f) {
        val convergePull = easeInCubic(seg(t, 0.44f, 0.56f))
        val seeds = listOf(
            Triple(0.14f, 0.22f, true),
            Triple(0.86f, 0.20f, false),
            Triple(0.12f, 0.58f, false),
            Triple(0.88f, 0.62f, true),
            Triple(0.24f, 0.84f, true),
            Triple(0.76f, 0.85f, false)
        )
        seeds.forEachIndexed { idx, (fx, fy, isAccent) ->
            val bx = w * fx + sin(phase * 1.1f + idx * 1.9f) * 8f
            val by = h * fy + cos(phase * 0.9f + idx * 1.5f) * 9f
            val cx = bx + (w * 0.5f - bx) * convergePull * 0.55f
            val cy = by + (h * 0.46f - by) * convergePull * 0.55f
            val alpha = easeOutCubic(seg(t, 0.03f * idx, 0.12f + 0.03f * idx)) * 0.55f * markFade
            val col = if (isAccent) VermilionDark else CarbonInkMuted
            drawDiamondShape(Offset(cx, cy), 5.5.dp.toPx(), col.copy(alpha = alpha), strokeOnly = idx % 2 == 0)
        }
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

    val bracketIn = easeOutCubic(seg(t, 0.02f, 0.18f))
    val bracketSpread = (1f - bracketIn) * 32f - converge * 28f
    val cardW = unit * 0.64f
    val cardH = unit * 0.64f
    val cl = cx - cardW * 0.5f
    val ct = cy - cardH * 0.5f
    val cr = cl + cardW
    val cb = ct + cardH
    val bl = unit * 0.11f
    val bColor = CarbonInk.copy(alpha = 0.72f * bracketIn)
    val bAccent = VermilionDark.copy(alpha = bracketIn)
    val bStroke = 2.dp.toPx()

    drawLine(bAccent, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread + bl, ct - 12f - bracketSpread), bStroke)
    drawLine(bAccent, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread + bl), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread - bl, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread + bl), bStroke)
    drawLine(bColor, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread - bl), Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), bStroke)
    drawLine(bColor, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), Offset(cl - 12f - bracketSpread + bl, cb + 12f + bracketSpread), bStroke)
    drawLine(bAccent, Offset(cr + 12f + bracketSpread - bl, cb + 12f + bracketSpread), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), bStroke)
    drawLine(bAccent, Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread - bl), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), bStroke)

    val stagePop = easeOutBack(seg(t, 0.10f, 0.27f))
    if (stagePop > 0.01f) {
        scale(scale = stagePop, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = CarbonSurface,
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            )
            drawRoundRect(
                color = CarbonHairline,
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                style = Stroke(1.2.dp.toPx())
            )
            for (i in 0..3) {
                val hy = ct + cardH * (0.18f + i * 0.21f)
                drawRoundRect(CarbonInk.copy(alpha = 0.18f), Offset(cl + 9f, hy - 4f), Size(6.dp.toPx(), 4.dp.toPx()), CornerRadius(1.dp.toPx(), 1.dp.toPx()))
                drawRoundRect(CarbonInk.copy(alpha = 0.18f), Offset(cr - 9f - 6.dp.toPx(), hy - 4f), Size(6.dp.toPx(), 4.dp.toPx()), CornerRadius(1.dp.toPx(), 1.dp.toPx()))
            }
        }
    }

    val curveFrac = easeOutCubic(seg(t, 0.14f, 0.38f))
    if (curveFrac > 0.01f) {
        val p0 = Offset(cl + cardW * 0.16f, ct + cardH * 0.72f)
        val c1 = Offset(cl + cardW * 0.36f, ct + cardH * 0.18f)
        val c2 = Offset(cl + cardW * 0.64f, ct + cardH * 0.78f)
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
            color = VermilionDark.copy(alpha = 0.9f),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), -phase * 12f),
                cap = StrokeCap.Round
            )
        )
        if (curveFrac > 0.08f) drawDiamondShape(p0, 5.dp.toPx(), CarbonInk, false)
        if (curveFrac > 0.50f) drawDiamondShape(Offset((c1.x + c2.x) * 0.5f, (c1.y + c2.y) * 0.5f), 5.dp.toPx(), VermilionDark, false)
        if (curveFrac > 0.92f) drawDiamondShape(p3, 5.dp.toPx(), CarbonInk, false)
    }

    val charPop = easeOutBack(seg(t, 0.22f, 0.38f))
    if (charPop > 0.01f) {
        val groundY = ct + cardH * 0.84f
        val bounce = abs(sin(phase * 2.2f)) * unit * 0.032f
        val squash = 1f - 0.05f * (1f - abs(sin(phase * 2.2f)))
        val stretch = 1f / squash
        val charX = cx
        val charBottomY = groundY - bounce

        drawOval(
            color = Color.Black.copy(alpha = 0.45f * charPop.coerceIn(0f, 1f)),
            topLeft = Offset(charX - unit * 0.11f * charPop, groundY - 4f),
            size = Size(unit * 0.22f * charPop, 10f)
        )

        translate(left = charX, top = charBottomY) {
            scale(scale = charPop, pivot = Offset.Zero) {
                val bodyH = unit * 0.155f * stretch
                val bodyW = unit * 0.112f * squash
                val bodyTop = -bodyH - unit * 0.035f
                val legSwing = sin(phase * 4.2f) * 5f
                drawLine(CarbonInkMuted, Offset(-bodyW * 0.24f, -unit * 0.04f), Offset(-bodyW * 0.28f - legSwing, 0f), 8f, StrokeCap.Round)
                drawLine(CarbonInkMuted, Offset(bodyW * 0.24f, -unit * 0.04f), Offset(bodyW * 0.28f + legSwing, 0f), 8f, StrokeCap.Round)
                drawRoundRect(
                    color = VermilionDark,
                    topLeft = Offset(-bodyW * 0.5f, bodyTop),
                    size = Size(bodyW, bodyH * 0.72f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val waveAngle = -28f + sin(phase * 5.2f) * 24f
                rotate(degrees = waveAngle, pivot = Offset(bodyW * 0.44f, bodyTop + 12f)) {
                    drawLine(VermilionDark, Offset(bodyW * 0.44f, bodyTop + 12f), Offset(bodyW * 0.90f, bodyTop - 16f), 8f, StrokeCap.Round)
                    drawCircle(Color(0xFFE7C29F), radius = 7f, center = Offset(bodyW * 0.92f, bodyTop - 18f))
                }
                drawLine(VermilionDark.copy(alpha = 0.85f), Offset(-bodyW * 0.44f, bodyTop + 12f), Offset(-bodyW * 0.76f, bodyTop + 32f), 8f, StrokeCap.Round)
                val headR = unit * 0.088f
                val headCy = bodyTop - headR * 0.85f
                drawCircle(Color(0xFFE7C29F), radius = headR, center = Offset(0f, headCy))
                drawArc(
                    color = Color(0xFF1E1B18),
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = true,
                    topLeft = Offset(-headR * 1.03f, headCy - headR * 1.05f),
                    size = Size(headR * 2.06f, headR * 1.55f)
                )
                val blink = sin(phase * 1.6f) > 0.96f
                if (blink) {
                    drawLine(Color(0xFF1E1B18), Offset(-headR * 0.44f, headCy + 1f), Offset(-headR * 0.16f, headCy + 1f), 3f, StrokeCap.Round)
                    drawLine(Color(0xFF1E1B18), Offset(headR * 0.16f, headCy + 1f), Offset(headR * 0.44f, headCy + 1f), 3f, StrokeCap.Round)
                } else {
                    drawCircle(Color(0xFF1E1B18), 3.6f, Offset(-headR * 0.30f, headCy + 1f))
                    drawCircle(Color(0xFF1E1B18), 3.6f, Offset(headR * 0.30f, headCy + 1f))
                }
                drawArc(
                    color = Color(0xFF7A3F20),
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(-headR * 0.32f, headCy + headR * 0.08f),
                    size = Size(headR * 0.64f, headR * 0.46f),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }
        }
    }

    val clapIn = easeOutBack(seg(t, 0.30f, 0.45f))
    if (clapIn > 0.01f) {
        val bx = cl - 10f + (cx - (cl - 10f)) * converge
        val by = ct + 10f + sin(phase * 1.5f) * 4f + (cy - (ct + 10f)) * converge
        translate(bx, by) {
            scale(clapIn) {
                rotate(-10f + sin(phase * 2f) * 4f) {
                    drawRoundRect(CarbonSurfaceHigh, Offset(-21f, -14f), Size(42f, 28f), CornerRadius(5f, 5f))
                    drawRoundRect(CarbonHairline, Offset(-21f, -14f), Size(42f, 28f), CornerRadius(5f, 5f), style = Stroke(1.5f))
                    val tri = Path().apply { moveTo(-5f, -5f); lineTo(9f, 1f); lineTo(-5f, 7f); close() }
                    drawPath(tri, CarbonInk)
                    rotate(-12f - abs(sin(phase * 2.4f)) * 10f, pivot = Offset(-21f, -14f)) {
                        drawRoundRect(VermilionDark, Offset(-21f, -22f), Size(42f, 8f), CornerRadius(3f, 3f))
                    }
                }
            }
        }
    }

    val ccIn = easeOutBack(seg(t, 0.36f, 0.50f))
    if (ccIn > 0.01f) {
        val bx = cr - 14f + (cx - (cr - 14f)) * converge
        val by = ct - 18f + sin(phase * 2f + 1f) * 4f + (cy - (ct - 18f)) * converge
        translate(bx, by) {
            scale(ccIn) {
                drawRoundRect(CarbonSurfaceRaised, Offset(-21f, -11f), Size(42f, 22f), CornerRadius(5f, 5f))
                drawRoundRect(VermilionDark, Offset(-21f, -11f), Size(42f, 22f), CornerRadius(5f, 5f), style = Stroke(1.6f))
                drawLine(CarbonInk, Offset(-12f, -3f), Offset(12f, -3f), 2.4f, StrokeCap.Round)
                drawLine(VermilionDark, Offset(-8f, 3f), Offset(8f, 3f), 2.4f, StrokeCap.Round)
            }
        }
    }

    val playIn = easeOutBack(seg(t, 0.42f, 0.55f))
    if (playIn > 0.01f) {
        val bx = cr + 8f + (cx - (cr + 8f)) * converge
        val by = cb - 14f + cos(phase * 1.7f) * 4f + (cy - (cb - 14f)) * converge
        translate(bx, by) {
            scale(playIn) {
                drawCircle(VermilionDark, radius = 19f, center = Offset.Zero)
                val pTri = Path().apply { moveTo(-5f, -7f); lineTo(8f, 0f); lineTo(-5f, 7f); close() }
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
    val padX = 14.dp.toPx()
    val trackW = (w - padX * 2f).coerceAtLeast(40f)

    drawRoundRect(
        color = CarbonHairline,
        topLeft = Offset(1f, 1f),
        size = Size(w - 2f, h - 2f),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        style = Stroke(1.dp.toPx())
    )

    val track1Y = h * 0.22f
    val clipH = h * 0.25f
    val clips = listOf(
        Triple(0f, 0.34f, VermilionDark),
        Triple(0.36f, 0.30f, CarbonSurfaceHigh),
        Triple(0.68f, 0.32f, CarbonInkMuted)
    )
    clips.forEachIndexed { idx, (startFrac, lenFrac, color) ->
        val clipReveal = ((reveal * 1.5f) - idx * 0.2f).coerceIn(0f, 1f)
        val cx = padX + trackW * startFrac
        val cw = trackW * lenFrac * clipReveal
        val active = progress >= startFrac
        if (cw > 2f) {
            drawRoundRect(
                color = color.copy(alpha = if (active) 0.92f else 0.32f),
                topLeft = Offset(cx, track1Y),
                size = Size(cw, clipH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }

    val waveY = h * 0.72f
    val barCount = 34
    val slotW = trackW / barCount
    for (i in 0 until barCount) {
        val frac = i.toFloat() / barCount.toFloat()
        val amp = 0.24f + 0.76f * abs(sin(phase * 2.2f + i * 0.55f))
        val bh = (amp * h * 0.26f * reveal).coerceAtLeast(3f)
        val col = if (frac <= progress) VermilionDark else CarbonInk.copy(alpha = 0.24f)
        drawRoundRect(
            color = col,
            topLeft = Offset(padX + i * slotW + 1.5f, waveY - bh * 0.5f),
            size = Size((slotW - 3f).coerceAtLeast(2f), bh),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )
    }

    val headX = padX + trackW * progress.coerceIn(0f, 1f)
    drawLine(CarbonInk, Offset(headX, 4f), Offset(headX, h - 4f), 1.8.dp.toPx(), StrokeCap.Round)
    drawDiamondShape(Offset(headX, 6.dp.toPx()), 4.dp.toPx(), VermilionDark, strokeOnly = false)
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
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
    } else {
        drawPath(path, color)
    }
}
