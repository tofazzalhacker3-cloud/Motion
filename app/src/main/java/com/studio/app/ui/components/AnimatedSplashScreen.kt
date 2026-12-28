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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studio.app.R
import com.studio.app.ui.theme.JetBrainsMonoFamily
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
    return (1f + c3 * v * v * v + c1 * v * v).coerceIn(0f, 1.08f)
}

// Strict monochrome studio identity: pure black (#0A0A0A) on crisp off-white (#FAFAFA)
internal val LogoBlack = Color(0xFF0A0A0A)
internal val LogoWhite = Color(0xFFFFFFFF)
internal val LogoOffWhite = Color(0xFFFAFAFA)
internal val LogoPaperMuted = Color(0xFFF2F2F0)
internal val LogoHairline = Color(0xFFE0E0DC)
internal val LogoMutedInk = Color(0xFF525252)

/**
 * Minimal monochrome animated splash screen:
 *  Act 1 (0.00-0.46): Crisp drafting frame, viewfinder crop brackets, registration marks & timeline scrub
 *  Act 2 (0.44-0.55): Elements converge cleanly to center registration point
 *  Act 3 (0.53-1.00): Black-on-white logo assembles part-by-part (brackets -> back cel -> front cel -> "2" stroke -> diamond)
 *                     followed by dynamic app_name from strings.xml and developer credit.
 */
@Composable
fun AnimatedMotionXSplash(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val exitAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "splash_exit_alpha"
    )
    if (exitAlpha <= 0.01f && !visible) return

    val appName = stringResource(R.string.app_name)

    val master = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        master.snapTo(0f)
        master.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1250, easing = LinearEasing)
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
    val converge = easeInCubic(seg(t, 0.44f, 0.56f))
    val preRevealAlpha = (1f - seg(t, 0.48f, 0.56f)).coerceIn(0f, 1f)
    val timelineFill = easeOutCubic(seg(t, 0.16f, 0.45f))

    val finaleVisible = t >= 0.52f
    val bracketsProg = easeOutBack(seg(t, 0.53f, 0.64f))
    val bracketsStrokeProg = easeOutCubic(seg(t, 0.53f, 0.62f))
    val celBackProg = easeOutBack(seg(t, 0.56f, 0.68f))
    val celFrontStrokeProg = easeInOutCubic(seg(t, 0.61f, 0.74f))
    val celFrontFillProg = easeOutCubic(seg(t, 0.67f, 0.77f))
    val numeralProg = easeInOutCubic(seg(t, 0.72f, 0.87f))
    val diamondProg = easeOutBack(seg(t, 0.82f, 0.92f))
    val lockTickPulse = seg(t, 0.85f, 0.95f)
    val brandTitleIn = easeOutCubic(seg(t, 0.78f, 0.90f))
    val ruleExpand = easeOutCubic(seg(t, 0.82f, 0.92f))
    val footerIn = easeOutCubic(seg(t, 0.86f, 0.96f))

    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("animated_splash_screen")
            .graphicsLayer { alpha = exitAlpha }
            .background(LogoOffWhite)
            .clickable(interactionSource = interaction, indication = null, onClick = onDismiss)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioGridAndMarks(t = t)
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
                        .background(LogoBlack)
                )
                Text(
                    text = "TC ${formatTimecode(t * 1.25f)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = LogoMutedInk
                )
            }
            Text(
                text = "SKIP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 1.2.sp
                ),
                color = LogoMutedInk.copy(alpha = 0.85f * easeOutCubic(seg(t, 0.05f, 0.15f)))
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
                        val cScale = 1f - 0.50f * converge
                        scaleX = cScale
                        scaleY = cScale
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(236.dp)
                        .graphicsLayer {
                            translationY = converge * 28f
                        }
                ) {
                    drawPartByPartStage(t = t / 0.72f, phase = ambientPhase, converge = converge)
                }

                Spacer(Modifier.height(18.dp))

                val pillBarIn = easeOutCubic(seg(t, 0.16f, 0.30f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        alpha = pillBarIn
                        translationY = (1f - pillBarIn) * 12f - converge * 24f
                    }
                ) {
                    SplashStageTag("2D SCENE", active = t >= 0.18f)
                    SplashStageTag("RIG + INK", active = t >= 0.26f)
                    SplashStageTag("VOICE SYNC", active = t >= 0.34f)
                }

                Spacer(Modifier.height(22.dp))

                val tlIn = easeOutCubic(seg(t, 0.16f, 0.28f))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 340.dp)
                        .height(54.dp)
                        .graphicsLayer {
                            alpha = tlIn
                            translationY = (1f - tlIn) * 16f - converge * 72f
                        }
                        .clip(RoundedCornerShape(6.dp))
                        .background(LogoWhite)
                ) {
                    drawMiniTimelineIntro(progress = timelineFill, phase = ambientPhase, reveal = tlIn)
                }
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
                        .size(196.dp)
                        .testTag("splash_vector_logo_nobg")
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
                        specularSweep = 0f
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandTitleIn
                        translationY = (1f - brandTitleIn) * 14f
                    }
                ) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp
                        ),
                        color = LogoBlack
                    )

                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .width((148.dp * ruleExpand).coerceAtLeast(1.dp))
                            .height(1.5.dp)
                            .background(LogoBlack)
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "2D Cartoon Animation Studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LogoMutedInk
                    )
                }

                Spacer(Modifier.height(34.dp))

                Text(
                    text = "Developer: Tofazzal Hossain",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 0.6.sp
                    ),
                    color = LogoMutedInk,
                    modifier = Modifier.graphicsLayer {
                        alpha = footerIn
                        translationY = (1f - footerIn) * 8f
                    }
                )
            }
        }
    }
}

/**
 * Clean, flat, monochrome 2D Studio emblem assembled part by part:
 *  1. Corner registration crop brackets slide in
 *  2. Solid black (#0A0A0A) back cel rotates smoothly to -8 degrees
 *  3. Front white (#FFFFFF) cel perimeter sketches via PathMeasure, then fills with peg holes
 *  4. Bold geometric numeral "2" strokes in #0A0A0A
 *  5. 45-degree black keyframe diamond snaps into place with a clean hairline pulse
 * Zero blue, zero gradients, zero glow.
 */
internal fun DrawScope.drawTwoDStudioLogoPartByPart(
    celBackProg: Float,
    celFrontStrokeProg: Float,
    celFrontFillProg: Float,
    numeralProg: Float,
    diamondProg: Float,
    bracketsProg: Float,
    bracketsStrokeProg: Float,
    lockTickPulse: Float,
    @Suppress("UNUSED_PARAMETER") specularSweep: Float = 0f
) {
    val s = size.minDimension / 100f
    fun pt(x: Float, y: Float) = Offset(x * s, y * s)

    // Mapped cleanly from ic_launcher_foreground.xml (108x108) into 0..100 vector stage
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

    // 1. Minimal solid black viewfinder registration brackets
    if (bracketsStrokeProg > 0.01f) {
        val slideOffset = (1f - bracketsProg) * 10f * s
        val armLen = 14.5f * s
        val barThick = 2.4f * s
        val pad = 7.5f * s
        val end = 92.5f * s
        val bracketAlpha = bracketsStrokeProg.coerceIn(0f, 1f)

        drawFlatBracket(Offset(pad - slideOffset, pad - slideOffset), 1f, 1f, armLen, barThick, bracketAlpha)
        drawFlatBracket(Offset(end + slideOffset, pad - slideOffset), -1f, 1f, armLen, barThick, bracketAlpha)
        drawFlatBracket(Offset(pad - slideOffset, end + slideOffset), 1f, -1f, armLen, barThick, bracketAlpha)
        drawFlatBracket(Offset(end + slideOffset, end + slideOffset), -1f, -1f, armLen, barThick, bracketAlpha)
    }

    // 2. Back Solid Black Animation Cel (rotates smoothly to -8 degrees)
    if (celBackProg > 0.01f) {
        val backScale = (0.76f + 0.24f * celBackProg).coerceIn(0.1f, 1.06f)
        val backAngle = -8f * celBackProg.coerceIn(0f, 1.08f)
        val backAlpha = celBackProg.coerceIn(0f, 1f)

        rotate(degrees = backAngle, pivot = celCenter) {
            scale(scale = backScale, pivot = celCenter) {
                drawPath(
                    path = backCelPath,
                    color = LogoBlack,
                    alpha = backAlpha
                )
            }
        }
    }

    // 3. Front Crisp White Animation Cel (outline draws first, then flat white fill & peg holes)
    if (celFrontStrokeProg > 0.01f) {
        if (celFrontFillProg > 0.01f) {
            val fillBottom = mapY(30f) + (mapY(78f) - mapY(30f) + 4f * s) * celFrontFillProg
            clipRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = fillBottom
            ) {
                drawPath(
                    path = frontCelPath,
                    color = LogoWhite
                )
                // Animator cel registration peg-bar holes
                val holeY = mapY(34.2f)
                val holeXs = listOf(mapX(44f), mapX(54f), mapX(64f))
                holeXs.forEachIndexed { idx, hx ->
                    val hReveal = ((celFrontFillProg * 1.4f) - idx * 0.14f).coerceIn(0f, 1f)
                    if (hReveal > 0.05f) {
                        val rx = (if (idx == 1) 2.3f else 1.7f) * s * hReveal
                        val ry = 1.35f * s * hReveal
                        drawOval(
                            color = LogoBlack.copy(alpha = 0.22f * hReveal),
                            topLeft = Offset(hx - rx, holeY - ry),
                            size = Size(rx * 2f, ry * 2f)
                        )
                        drawOval(
                            color = LogoBlack.copy(alpha = 0.72f * hReveal),
                            topLeft = Offset(hx - rx, holeY - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 0.85f * s)
                        )
                    }
                }
                // Crisp baseline animation guide rule
                drawLine(
                    color = LogoBlack.copy(alpha = 0.14f * celFrontFillProg),
                    start = Offset(mapX(33f), mapY(68.2f)),
                    end = Offset(mapX(74f), mapY(68.2f)),
                    strokeWidth = 0.9f * s,
                    cap = StrokeCap.Round
                )
            }
        }

        val celPm = PathMeasure().apply { setPath(frontCelPath, false) }
        val celSeg = Path()
        celPm.getSegment(0f, celPm.length * celFrontStrokeProg.coerceIn(0f, 1f), celSeg, true)
        drawPath(
            path = celSeg,
            color = LogoBlack,
            style = Stroke(width = 3.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 4. Bold Geometric "2" Stroke draws cleanly along Bezier curve in solid #0A0A0A
    if (numeralProg > 0.01f) {
        val numPm = PathMeasure().apply { setPath(numeralTwoPath, false) }
        val numSeg = Path()
        numPm.getSegment(0f, numPm.length * numeralProg.coerceIn(0f, 1f), numSeg, true)

        drawPath(
            path = numSeg,
            color = LogoBlack,
            style = Stroke(width = 7.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 5. 45-degree Solid Black Keyframe Diamond snaps cleanly at baseline right
    if (diamondProg > 0.01f) {
        val dCenter = Offset(mapX(69.5f), mapY(68.2f))
        val dScale = diamondProg.coerceIn(0.01f, 1.10f)
        val dAngle = 45f * diamondProg.coerceIn(0f, 1f)
        val half = 5.0f * s

        rotate(degrees = dAngle, pivot = dCenter) {
            scale(scale = dScale, pivot = dCenter) {
                drawRoundRect(
                    color = LogoBlack,
                    topLeft = Offset(dCenter.x - half, dCenter.y - half),
                    size = Size(half * 2f, half * 2f),
                    cornerRadius = CornerRadius(1.0f * s, 1.0f * s)
                )
            }
        }

        if (lockTickPulse in 0.01f..0.99f) {
            val tickAlpha = (1f - lockTickPulse).pow(1.5f) * 0.55f
            drawCircle(
                color = LogoBlack.copy(alpha = tickAlpha),
                radius = (5.5f + 8.5f * lockTickPulse) * s,
                center = dCenter,
                style = Stroke(width = 1.2f * s)
            )
        }
    }
}

private fun DrawScope.drawFlatBracket(
    corner: Offset,
    dirX: Float,
    dirY: Float,
    armLen: Float,
    thick: Float,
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
    drawPath(path = p, color = LogoBlack.copy(alpha = alpha))
}

@Composable
private fun SplashStageTag(
    label: String,
    active: Boolean
) {
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.40f,
        animationSpec = tween(180),
        label = "splash_tag_alpha"
    )
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (active) LogoBlack else LogoWhite,
        border = BorderStroke(1.dp, if (active) LogoBlack else LogoHairline),
        modifier = Modifier.graphicsLayer { this.alpha = alpha }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.8.sp
            ),
            color = if (active) LogoWhite else LogoMutedInk,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun DrawScope.drawStudioGridAndMarks(t: Float) {
    val w = size.width
    val h = size.height
    val gridAlpha = easeOutCubic(seg(t, 0f, 0.14f))

    val step = (w / 9f).coerceAtLeast(48f)
    val lineCol = LogoBlack.copy(alpha = 0.045f * gridAlpha)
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
    val bracketSpread = (1f - bracketIn) * 28f - converge * 24f
    val cardW = unit * 0.64f
    val cardH = unit * 0.64f
    val cl = cx - cardW * 0.5f
    val ct = cy - cardH * 0.5f
    val cr = cl + cardW
    val cb = ct + cardH
    val bl = unit * 0.10f
    val bColor = LogoBlack.copy(alpha = bracketIn)
    val bStroke = 2.dp.toPx()

    drawLine(bColor, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread + bl, ct - 12f - bracketSpread), bStroke)
    drawLine(bColor, Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread), Offset(cl - 12f - bracketSpread, ct - 12f - bracketSpread + bl), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread - bl, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread), Offset(cr + 12f + bracketSpread, ct - 12f - bracketSpread + bl), bStroke)
    drawLine(bColor, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread - bl), Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), bStroke)
    drawLine(bColor, Offset(cl - 12f - bracketSpread, cb + 12f + bracketSpread), Offset(cl - 12f - bracketSpread + bl, cb + 12f + bracketSpread), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread - bl, cb + 12f + bracketSpread), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), bStroke)
    drawLine(bColor, Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread - bl), Offset(cr + 12f + bracketSpread, cb + 12f + bracketSpread), bStroke)

    val stagePop = easeOutBack(seg(t, 0.10f, 0.27f))
    if (stagePop > 0.01f) {
        scale(scale = stagePop, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = LogoWhite,
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            drawRoundRect(
                color = LogoBlack,
                topLeft = Offset(cl, ct),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(1.6.dp.toPx())
            )
            for (i in 0..3) {
                val hy = ct + cardH * (0.18f + i * 0.21f)
                drawRoundRect(LogoBlack.copy(alpha = 0.14f), Offset(cl + 9f, hy - 4f), Size(6.dp.toPx(), 4.dp.toPx()), CornerRadius(1.dp.toPx(), 1.dp.toPx()))
                drawRoundRect(LogoBlack.copy(alpha = 0.14f), Offset(cr - 9f - 6.dp.toPx(), hy - 4f), Size(6.dp.toPx(), 4.dp.toPx()), CornerRadius(1.dp.toPx(), 1.dp.toPx()))
            }
        }
    }

    val curveFrac = easeOutCubic(seg(t, 0.14f, 0.38f))
    if (curveFrac > 0.01f) {
        val p0 = Offset(cl + cardW * 0.18f, ct + cardH * 0.72f)
        val c1 = Offset(cl + cardW * 0.38f, ct + cardH * 0.18f)
        val c2 = Offset(cl + cardW * 0.62f, ct + cardH * 0.78f)
        val p3 = Offset(cl + cardW * 0.82f, ct + cardH * 0.28f)
        val fullPath = Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
        }
        val pm = PathMeasure().apply { setPath(fullPath, false) }
        val segPath = Path()
        pm.getSegment(0f, pm.length * curveFrac, segPath, true)
        drawPath(
            path = segPath,
            color = LogoBlack.copy(alpha = 0.85f),
            style = Stroke(
                width = 1.8.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), -phase * 12f),
                cap = StrokeCap.Round
            )
        )
        if (curveFrac > 0.08f) drawDiamondShape(p0, 4.5.dp.toPx(), LogoBlack, false)
        if (curveFrac > 0.50f) drawDiamondShape(Offset((c1.x + c2.x) * 0.5f, (c1.y + c2.y) * 0.5f), 4.5.dp.toPx(), LogoBlack, true)
        if (curveFrac > 0.92f) drawDiamondShape(p3, 4.5.dp.toPx(), LogoBlack, false)
    }

    val charPop = easeOutBack(seg(t, 0.22f, 0.38f))
    if (charPop > 0.01f) {
        val groundY = ct + cardH * 0.84f
        val bounce = abs(sin(phase * 2.2f)) * unit * 0.028f
        val charBottomY = groundY - bounce

        drawOval(
            color = LogoBlack.copy(alpha = 0.14f * charPop.coerceIn(0f, 1f)),
            topLeft = Offset(cx - unit * 0.10f * charPop, groundY - 3f),
            size = Size(unit * 0.20f * charPop, 8f)
        )

        translate(left = cx, top = charBottomY) {
            scale(scale = charPop, pivot = Offset.Zero) {
                val bodyH = unit * 0.15f
                val bodyW = unit * 0.108f
                val bodyTop = -bodyH - unit * 0.035f
                val legSwing = sin(phase * 4.2f) * 5f
                drawLine(LogoBlack, Offset(-bodyW * 0.24f, -unit * 0.04f), Offset(-bodyW * 0.28f - legSwing, 0f), 7f, StrokeCap.Round)
                drawLine(LogoBlack, Offset(bodyW * 0.24f, -unit * 0.04f), Offset(bodyW * 0.28f + legSwing, 0f), 7f, StrokeCap.Round)
                drawRoundRect(
                    color = LogoBlack,
                    topLeft = Offset(-bodyW * 0.5f, bodyTop),
                    size = Size(bodyW, bodyH * 0.72f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val waveAngle = -26f + sin(phase * 5.2f) * 22f
                rotate(degrees = waveAngle, pivot = Offset(bodyW * 0.44f, bodyTop + 11f)) {
                    drawLine(LogoBlack, Offset(bodyW * 0.44f, bodyTop + 11f), Offset(bodyW * 0.90f, bodyTop - 16f), 7f, StrokeCap.Round)
                    drawCircle(LogoWhite, radius = 6.5f, center = Offset(bodyW * 0.92f, bodyTop - 18f))
                    drawCircle(LogoBlack, radius = 6.5f, center = Offset(bodyW * 0.92f, bodyTop - 18f), style = Stroke(2f))
                }
                drawLine(LogoBlack, Offset(-bodyW * 0.44f, bodyTop + 11f), Offset(-bodyW * 0.74f, bodyTop + 30f), 7f, StrokeCap.Round)
                val headR = unit * 0.084f
                val headCy = bodyTop - headR * 0.85f
                drawCircle(LogoWhite, radius = headR, center = Offset(0f, headCy))
                drawCircle(LogoBlack, radius = headR, center = Offset(0f, headCy), style = Stroke(2.4f))
                drawArc(
                    color = LogoBlack,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = true,
                    topLeft = Offset(-headR * 1.02f, headCy - headR * 1.02f),
                    size = Size(headR * 2.04f, headR * 1.48f)
                )
                drawCircle(LogoBlack, 3.2f, Offset(-headR * 0.30f, headCy + 2f))
                drawCircle(LogoBlack, 3.2f, Offset(headR * 0.30f, headCy + 2f))
                drawArc(
                    color = LogoBlack,
                    startAngle = 22f,
                    sweepAngle = 136f,
                    useCenter = false,
                    topLeft = Offset(-headR * 0.30f, headCy + headR * 0.10f),
                    size = Size(headR * 0.60f, headR * 0.42f),
                    style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                )
            }
        }
    }

    val clapIn = easeOutBack(seg(t, 0.30f, 0.45f))
    if (clapIn > 0.01f) {
        val bx = cl - 10f + (cx - (cl - 10f)) * converge
        val by = ct + 10f + sin(phase * 1.5f) * 3f + (cy - (ct + 10f)) * converge
        translate(bx, by) {
            scale(clapIn) {
                rotate(-8f + sin(phase * 2f) * 3f) {
                    drawRoundRect(LogoWhite, Offset(-20f, -13f), Size(40f, 26f), CornerRadius(4f, 4f))
                    drawRoundRect(LogoBlack, Offset(-20f, -13f), Size(40f, 26f), CornerRadius(4f, 4f), style = Stroke(1.8f))
                    val tri = Path().apply { moveTo(-4f, -5f); lineTo(8f, 0f); lineTo(-4f, 5f); close() }
                    drawPath(tri, LogoBlack)
                    rotate(-10f - abs(sin(phase * 2.4f)) * 8f, pivot = Offset(-20f, -13f)) {
                        drawRoundRect(LogoBlack, Offset(-20f, -20f), Size(40f, 7f), CornerRadius(2f, 2f))
                    }
                }
            }
        }
    }

    val playIn = easeOutBack(seg(t, 0.40f, 0.55f))
    if (playIn > 0.01f) {
        val bx = cr + 8f + (cx - (cr + 8f)) * converge
        val by = cb - 14f + cos(phase * 1.7f) * 3f + (cy - (cb - 14f)) * converge
        translate(bx, by) {
            scale(playIn) {
                drawCircle(LogoBlack, radius = 17f, center = Offset.Zero)
                val pTri = Path().apply { moveTo(-4f, -6f); lineTo(7f, 0f); lineTo(-4f, 6f); close() }
                drawPath(pTri, LogoWhite)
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
        color = LogoHairline,
        topLeft = Offset(1f, 1f),
        size = Size(w - 2f, h - 2f),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(1.dp.toPx())
    )

    val track1Y = h * 0.22f
    val clipH = h * 0.25f
    val clips = listOf(
        Triple(0f, 0.34f, LogoBlack),
        Triple(0.36f, 0.30f, Color(0xFF404040)),
        Triple(0.68f, 0.32f, Color(0xFF737373))
    )
    clips.forEachIndexed { idx, (startFrac, lenFrac, color) ->
        val clipReveal = ((reveal * 1.5f) - idx * 0.2f).coerceIn(0f, 1f)
        val cx = padX + trackW * startFrac
        val cw = trackW * lenFrac * clipReveal
        val active = progress >= startFrac
        if (cw > 2f) {
            drawRoundRect(
                color = color.copy(alpha = if (active) 1f else 0.24f),
                topLeft = Offset(cx, track1Y),
                size = Size(cw, clipH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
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
        val col = if (frac <= progress) LogoBlack else LogoBlack.copy(alpha = 0.18f)
        drawRoundRect(
            color = col,
            topLeft = Offset(padX + i * slotW + 1.5f, waveY - bh * 0.5f),
            size = Size((slotW - 3f).coerceAtLeast(2f), bh),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )
    }

    val headX = padX + trackW * progress.coerceIn(0f, 1f)
    drawLine(LogoBlack, Offset(headX, 4f), Offset(headX, h - 4f), 1.8.dp.toPx(), StrokeCap.Round)
    drawDiamondShape(Offset(headX, 6.dp.toPx()), 4.dp.toPx(), LogoBlack, strokeOnly = false)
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
        drawPath(path, color, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
    } else {
        drawPath(path, color)
    }
}
