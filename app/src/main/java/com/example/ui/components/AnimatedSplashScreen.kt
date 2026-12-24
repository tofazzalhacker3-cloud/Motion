package com.example.ui.components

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
import com.example.ui.theme.CarbonBg
import com.example.ui.theme.CarbonHairline
import com.example.ui.theme.CarbonInk
import com.example.ui.theme.CarbonInkMuted
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceHigh
import com.example.ui.theme.CarbonSurfaceRaised
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VermilionDark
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

// Authentic MotionX logo mark palette (transparent no-background vector assembly)
private val LogoGoldLight = Color(0xFFFFDE73)
private val LogoGoldMid = Color(0xFFEDA334)
private val LogoGoldDeep = Color(0xFFB66812)
private val LogoGoldRim = Color(0xFFFFF2B8)
private val LogoCyan = Color(0xFF1CE4FF)
private val LogoBlue = Color(0xFF2B88FF)
private val LogoViolet = Color(0xFF7B4DFF)
private val LogoIndigo = Color(0xFF4D2EC7)

/**
 * Multi-act animated splash screen for MotionX Studio:
 *  Act 1 (0.00-0.18): Drafting grid, viewfinder crop brackets & Bezier motion curve draw in
 *  Act 2 (0.12-0.40): Film-sprocket viewport snaps in, 2D mascot waves, editing markers arrive
 *  Act 3 (0.20-0.48): Timeline clips, voiceover waveform & vermilion playhead scrub across
 *  Act 4 (0.45-0.57): Elements converge cleanly to center registration point & clear the stage
 *  Act 5 (0.55-1.00): REAL MotionX vector logo assembles part-by-part with NO background box:
 *      1) Play triangle wireframe draws & metallic gold bevel fills
 *      2) Back infinity ribbon loop threads behind the triangle tip & lower edge
 *      3) Front crescent-tail ribbon wave surges over the triangle face (true 3D weave)
 *      4) Four hollow L-shaped viewfinder brackets snap inward diagonally & lock
 *      5) Specular light gleam sweeps across the bare floating logo + MotionX STUDIO masthead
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

    // Act 5 part-by-part no-background logo assembly timeline
    val finaleVisible = t >= 0.54f
    val triStrokeProg = easeInOutCubic(seg(t, 0.56f, 0.66f))
    val triFillProg = easeOutCubic(seg(t, 0.61f, 0.72f))
    val triScale = 0.88f + 0.12f * easeOutBack(seg(t, 0.56f, 0.72f))
    val backRibbonProg = easeInOutCubic(seg(t, 0.66f, 0.78f))
    val frontRibbonProg = easeInOutCubic(seg(t, 0.62f, 0.82f))
    val bracketsProg = easeOutBack(seg(t, 0.71f, 0.85f))
    val bracketsStrokeProg = easeOutCubic(seg(t, 0.71f, 0.81f))
    val lockTickPulse = seg(t, 0.83f, 0.91f)
    val specularSweep = seg(t, 0.83f, 0.97f)
    val brandTitleIn = easeOutCubic(seg(t, 0.79f, 0.91f))
    val ruleExpand = easeOutCubic(seg(t, 0.82f, 0.93f))
    val footerIn = easeOutCubic(seg(t, 0.86f, 0.96f))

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
        // 1. Matte Drafting Grid & Keyframe Registration Marks
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawStudioGridAndMarks(ambientPhase, t, handoffPulse)
        }

        // 2. Top Timecode & Skip Control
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

        // 3. Acts 1–4: Part-by-Part 2D Animation & Motion Graphics Desk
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
                    SplashStageTag("KINETIC", active = t >= 0.28f)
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

        // 4. Crisp Aperture Registration Ring at handoff into the bare vector logo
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

        // 5. Act 5 Finale: Bare Floating MotionX Vector Logo (NO BACKGROUND!) assembled part-by-part
        if (finaleVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 100% transparent floating vector logo mark — zero card, zero circle, zero square BG
                Canvas(
                    modifier = Modifier
                        .size(204.dp)
                        .testTag("splash_vector_logo_nobg")
                        .graphicsLayer {
                            // Subtle living micro-float once fully assembled
                            val settled = seg(t, 0.86f, 1.0f)
                            translationY = sin(ambientPhase * 1.4f) * 3.dp.toPx() * settled
                        }
                ) {
                    drawMotionXLogoPartByPart(
                        triStrokeProg = triStrokeProg,
                        triFillProg = triFillProg,
                        triScale = triScale,
                        backRibbonProg = backRibbonProg,
                        frontRibbonProg = frontRibbonProg,
                        bracketsProg = bracketsProg,
                        bracketsStrokeProg = bracketsStrokeProg,
                        lockTickPulse = lockTickPulse,
                        specularSweep = specularSweep
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Editorial wordmark + hairline rule
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandTitleIn
                        translationY = (1f - brandTitleIn) * 16f
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Motion",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = CarbonInk
                        )
                        Text(
                            text = "X",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = VermilionDark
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

                    // Hairline rule expanding symmetrically from center
                    Box(
                        modifier = Modifier
                            .width((180.dp * ruleExpand).coerceAtLeast(1.dp))
                            .height(1.dp)
                            .background(CarbonHairline)
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "2D Animation & Kinetic Motion Desk",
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

/**
 * Renders the authentic MotionX app logo directly onto the transparent canvas (NO background box)
 * in exact Z-depth order, animating every single geometric part into place:
 *   Z0: Subtle precision lock ticks when brackets snap in
 *   Z1: Back ribbon loop (passing cleanly behind the play triangle tip & bottom edge)
 *   Z2: Rounded golden Play Triangle (wireframe contour -> metallic bevel wipe -> contact shadow)
 *   Z3: Front kinetic ribbon wave & crescent tapered swoosh tail (sweeping OVER triangle center)
 *   Z4: Four hollow L-shaped viewfinder corner brackets sliding diagonally into lock
 *   Z5: Crisp diagonal specular finish gleam clipped strictly to the logo silhouette
 */
internal fun DrawScope.drawMotionXLogoPartByPart(
    triStrokeProg: Float,
    triFillProg: Float,
    triScale: Float,
    backRibbonProg: Float,
    frontRibbonProg: Float,
    bracketsProg: Float,
    bracketsStrokeProg: Float,
    lockTickPulse: Float,
    specularSweep: Float
) {
    val s = size.minDimension / 100f
    fun pt(x: Float, y: Float) = Offset(x * s, y * s)

    // 1. Center Rounded Play Triangle Path (exact proportions from MotionX icon)
    val trianglePath = Path().apply {
        moveTo(35.5f * s, 26.8f * s)
        // Upper sloped edge down to right rounded apex
        lineTo(68.8f * s, 45.8f * s)
        quadraticTo(74.8f * s, 49.4f * s, 68.8f * s, 53.1f * s)
        // Lower sloped edge back to bottom-left corner
        lineTo(35.5f * s, 72.4f * s)
        quadraticTo(29.8f * s, 75.6f * s, 29.8f * s, 69.0f * s)
        // Left vertical edge back to top-left corner
        lineTo(29.8f * s, 30.2f * s)
        quadraticTo(29.8f * s, 23.6f * s, 35.5f * s, 26.8f * s)
        close()
    }

    // 2. Back Infinity Ribbon Loop (tucks behind right tip and returns underneath bottom triangle edge)
    val backRibbonPath = Path().apply {
        moveTo(76.0f * s, 33.8f * s)
        cubicTo(
            86.2f * s, 43.2f * s,
            85.2f * s, 62.0f * s,
            71.4f * s, 68.4f * s
        )
        cubicTo(
            62.0f * s, 72.8f * s,
            50.2f * s, 69.6f * s,
            45.6f * s, 61.6f * s
        )
    }

    // 3. Front Sweeping Ribbon Wave (crescent swoosh tail on left surging diagonally OVER triangle center to upper-right arch)
    val frontSpinePath = Path().apply {
        moveTo(22.2f * s, 68.6f * s)
        cubicTo(
            14.2f * s, 60.8f * s,
            17.2f * s, 48.2f * s,
            26.6f * s, 48.4f * s
        )
        cubicTo(
            39.0f * s, 48.8f * s,
            47.4f * s, 40.6f * s,
            54.6f * s, 34.4f * s
        )
        cubicTo(
            61.8f * s, 28.2f * s,
            70.4f * s, 28.8f * s,
            76.6f * s, 34.4f * s
        )
    }

    // Sculpted closed outer silhouette for the crescent flame-wave tail + front arch
    val frontBodyPath = Path().apply {
        // Tail lower tip curling upward into left crest
        moveTo(24.0f * s, 71.2f * s)
        cubicTo(
            14.2f * s, 66.2f * s,
            11.2f * s, 54.0f * s,
            18.4f * s, 46.8f * s
        )
        cubicTo(
            23.6f * s, 41.6f * s,
            28.8f * s, 41.2f * s,
            32.6f * s, 42.4f * s
        )
        // Upper leading edge surging over triangle center & up-right arch
        cubicTo(
            38.2f * s, 41.6f * s,
            44.2f * s, 36.2f * s,
            51.4f * s, 30.2f * s
        )
        cubicTo(
            60.2f * s, 22.8f * s,
            72.8f * s, 24.4f * s,
            79.6f * s, 32.8f * s
        )
        // Inner right handoff edge dropping into Z1 back loop
        cubicTo(
            75.8f * s, 35.8f * s,
            73.2f * s, 36.8f * s,
            71.4f * s, 35.6f * s
        )
        // Inner lower curve wrapping back across the triangle face
        cubicTo(
            66.2f * s, 32.0f * s,
            60.8f * s, 33.4f * s,
            55.0f * s, 38.4f * s
        )
        cubicTo(
            47.2f * s, 45.2f * s,
            39.2f * s, 53.2f * s,
            28.0f * s, 54.8f * s
        )
        // Signature sleek crescent inner cut on the swoosh tail
        cubicTo(
            22.4f * s, 55.6f * s,
            19.8f * s, 63.0f * s,
            24.0f * s, 71.2f * s
        )
        close()
    }

    // -------------------------------------------------------------------------
    // Z-LAYER 1: BACK INFINITY RIBBON LOOP (behind the golden play triangle)
    // -------------------------------------------------------------------------
    if (backRibbonProg > 0.01f) {
        val pm = PathMeasure().apply { setPath(backRibbonPath, false) }
        val segPath = Path()
        pm.getSegment(0f, pm.length * backRibbonProg, segPath, true)

        val backOuterBrush = Brush.linearGradient(
            colors = listOf(LogoCyan, LogoBlue, LogoViolet),
            start = pt(82f, 36f),
            end = pt(46f, 68f)
        )
        val backInnerBrush = Brush.linearGradient(
            colors = listOf(LogoIndigo, LogoViolet, LogoBlue),
            start = pt(80f, 44f),
            end = pt(48f, 66f)
        )
        // Outer sculpted cyan/blue loop edge
        drawPath(
            path = segPath,
            brush = backOuterBrush,
            style = Stroke(width = 8.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Inner deep indigo-violet bevel core
        drawPath(
            path = segPath,
            brush = backInnerBrush,
            style = Stroke(width = 4.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Crisp bright rim highlight tracing the outside curve
        drawPath(
            path = segPath,
            color = LogoCyan.copy(alpha = 0.85f),
            style = Stroke(width = 1.15f * s, cap = StrokeCap.Round)
        )
    }

    // -------------------------------------------------------------------------
    // Z-LAYER 2: CENTER GOLDEN PLAY TRIANGLE (wireframe draw -> bevel wipe -> contact shadow)
    // -------------------------------------------------------------------------
    if (triStrokeProg > 0.01f) {
        scale(scale = triScale, pivot = pt(46f, 49.5f)) {
            // Fill wipe left-to-right once contour starts completing
            if (triFillProg > 0.01f) {
                clipRect(
                    left = 26f * s,
                    top = 20f * s,
                    right = (26f + 52f * triFillProg) * s,
                    bottom = 80f * s
                ) {
                    drawPath(
                        path = trianglePath,
                        brush = Brush.linearGradient(
                            colors = listOf(LogoGoldLight, LogoGoldMid, LogoGoldDeep),
                            start = pt(30f, 26f),
                            end = pt(72f, 70f)
                        )
                    )
                    // Subtle metallic edge highlight along top-left
                    drawPath(
                        path = trianglePath,
                        brush = Brush.linearGradient(
                            colors = listOf(LogoGoldRim.copy(alpha = 0.72f), Color.Transparent, LogoGoldDeep.copy(alpha = 0.55f)),
                            start = pt(30f, 26f),
                            end = pt(72f, 70f)
                        ),
                        style = Stroke(width = 1.35f * s, join = StrokeJoin.Round)
                    )
                }
            }

            // Crisp animated wireframe contour tracing clockwise first, settling cleanly into edge rim
            val triPm = PathMeasure().apply { setPath(trianglePath, false) }
            val triSeg = Path()
            triPm.getSegment(0f, triPm.length * triStrokeProg, triSeg, true)
            val outlineAlpha = (1f - triFillProg * 0.72f).coerceIn(0.28f, 1f)
            drawPath(
                path = triSeg,
                color = LogoGoldLight.copy(alpha = outlineAlpha),
                style = Stroke(width = (1.6f - 0.5f * triFillProg) * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Subtle dark contact shadow painted right onto the golden triangle under the front ribbon weave
            if (frontRibbonProg > 0.16f) {
                clipPath(trianglePath) {
                    val shadowProg = seg(frontRibbonProg, 0.16f, 0.74f)
                    val sPm = PathMeasure().apply { setPath(frontSpinePath, false) }
                    val sSeg = Path()
                    sPm.getSegment(0f, sPm.length * shadowProg, sSeg, true)
                    translate(left = 0.8f * s, top = 2.6f * s) {
                        drawPath(
                            path = sSeg,
                            color = Color.Black.copy(alpha = 0.42f * shadowProg),
                            style = Stroke(width = 9.2f * s, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Z-LAYER 3: FRONT KINETIC RIBBON WAVE + CRESCENT SWOOSH TAIL (over the triangle)
    // -------------------------------------------------------------------------
    if (frontRibbonProg > 0.01f) {
        val clipRight = (10f + 76f * frontRibbonProg) * s
        clipRect(left = 0f, top = 0f, right = clipRight, bottom = size.height) {
            // Primary violet-to-cyan sculptural body
            drawPath(
                path = frontBodyPath,
                brush = Brush.linearGradient(
                    colors = listOf(LogoViolet, LogoBlue, LogoCyan, LogoBlue, LogoViolet),
                    start = pt(16f, 64f),
                    end = pt(79f, 32f)
                )
            )
            // Lower deep-violet bevel facet
            clipPath(frontBodyPath) {
                translate(left = 0f, top = 2.8f * s) {
                    drawPath(
                        path = frontSpinePath,
                        brush = Brush.linearGradient(
                            colors = listOf(LogoIndigo.copy(alpha = 0.88f), LogoViolet.copy(alpha = 0.82f), LogoIndigo.copy(alpha = 0.75f)),
                            start = pt(18f, 62f),
                            end = pt(76f, 34f)
                        ),
                        style = Stroke(width = 4.6f * s, cap = StrokeCap.Round)
                    )
                }
                // Bright electric cyan upper wave crest
                translate(left = -0.4f * s, top = -1.6f * s) {
                    drawPath(
                        path = frontSpinePath,
                        brush = Brush.linearGradient(
                            colors = listOf(LogoCyan, Color(0xFF6EF2FF), LogoCyan),
                            start = pt(18f, 52f),
                            end = pt(75f, 30f)
                        ),
                        style = Stroke(width = 2.8f * s, cap = StrokeCap.Round)
                    )
                }
            }
            // Razor-sharp translucent ice-white rim along spine for ultra-clean finish
            drawPath(
                path = frontSpinePath,
                color = Color.White.copy(alpha = 0.48f),
                style = Stroke(width = 0.85f * s, cap = StrokeCap.Round)
            )
        }

        // Moving crisp sparkle point right on the wave leading edge while assembling
        if (frontRibbonProg in 0.04f..0.96f) {
            val spm = PathMeasure().apply { setPath(frontSpinePath, false) }
            val tipPos = spm.getPosition(spm.length * frontRibbonProg)
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 1.9f * s,
                center = tipPos
            )
            drawCircle(
                color = LogoCyan.copy(alpha = 0.45f),
                radius = 4.2f * s,
                center = tipPos
            )
        }
    }

    // -------------------------------------------------------------------------
    // Z-LAYER 4: FOUR HOLLOW L-SHAPED VIEWFINDER CORNER BRACKETS
    // -------------------------------------------------------------------------
    if (bracketsStrokeProg > 0.01f) {
        val slideOffset = (1f - bracketsProg) * 14f * s
        val armLen = 19.5f * s
        val barThick = 3.6f * s
        val pad = 12f * s
        val end = 88f * s
        val bracketAlpha = bracketsStrokeProg.coerceIn(0f, 1f)

        // Top-Left (Cyan)
        drawHollowBracket(
            corner = Offset(pad - slideOffset, pad - slideOffset),
            dirX = 1f, dirY = 1f,
            armLen = armLen, thick = barThick, strokeW = 1.05f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoCyan, LogoBlue),
                Offset(pad, pad), Offset(pad + armLen, pad + armLen)
            ),
            alpha = bracketAlpha
        )
        // Top-Right (Cyan -> Violet)
        drawHollowBracket(
            corner = Offset(end + slideOffset, pad - slideOffset),
            dirX = -1f, dirY = 1f,
            armLen = armLen, thick = barThick, strokeW = 1.05f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoCyan, LogoViolet),
                Offset(end - armLen, pad), Offset(end, pad + armLen)
            ),
            alpha = bracketAlpha
        )
        // Bottom-Left (Violet -> Cyan)
        drawHollowBracket(
            corner = Offset(pad - slideOffset, end + slideOffset),
            dirX = 1f, dirY = -1f,
            armLen = armLen, thick = barThick, strokeW = 1.05f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoViolet, LogoCyan),
                Offset(pad, end - armLen), Offset(pad + armLen, end)
            ),
            alpha = bracketAlpha
        )
        // Bottom-Right (Blue -> Violet)
        drawHollowBracket(
            corner = Offset(end + slideOffset, end + slideOffset),
            dirX = -1f, dirY = -1f,
            armLen = armLen, thick = barThick, strokeW = 1.05f * s,
            borderBrush = Brush.linearGradient(
                listOf(LogoBlue, LogoViolet),
                Offset(end - armLen, end - armLen), Offset(end, end)
            ),
            alpha = bracketAlpha
        )

        // Precision lock tick burst right as all 4 corners snap home
        if (lockTickPulse in 0.01f..0.99f) {
            val tickAlpha = (1f - lockTickPulse).pow(1.4f) * 0.85f
            val push = lockTickPulse * 6f * s
            val len = 4.2f * s
            val tStroke = 1.2f * s
            drawLine(LogoCyan.copy(tickAlpha), Offset(pad - push, pad - push), Offset(pad - push - len, pad - push - len), tStroke, StrokeCap.Round)
            drawLine(LogoViolet.copy(tickAlpha), Offset(end + push, pad - push), Offset(end + push + len, pad - push - len), tStroke, StrokeCap.Round)
            drawLine(LogoViolet.copy(tickAlpha), Offset(pad - push, end + push), Offset(pad - push - len, end + push + len), tStroke, StrokeCap.Round)
            drawLine(LogoCyan.copy(tickAlpha), Offset(end + push, end + push), Offset(end + push + len, end + push + len), tStroke, StrokeCap.Round)
        }
    }

    // -------------------------------------------------------------------------
    // Z-LAYER 5: CRISP DIAGONAL SPECULAR FINISH GLEAM (clipped strictly to logo silhouette)
    // -------------------------------------------------------------------------
    if (specularSweep in 0.01f..0.99f) {
        val sx = (10f + 85f * specularSweep) * s
        val sheenBrush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent),
            start = Offset(sx - 9f * s, 18f * s),
            end = Offset(sx + 9f * s, 78f * s)
        )
        clipPath(trianglePath) {
            drawRect(brush = sheenBrush)
        }
        clipPath(frontBodyPath) {
            drawRect(brush = sheenBrush)
        }
    }
}

/**
 * Draws one crisp hollow L-shaped viewfinder corner bracket matching the real MotionX app logo.
 */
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
    // Subtle dark translucent inner channel so the bracket pops crisp on dark matte carbon without any heavy card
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

    // Precision drafting grid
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

    // Minimalist keyframe diamonds that fade cleanly out as the vector logo takes the stage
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

    // Part 1: Camera Viewfinder Corner Brackets snap in sharply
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

    // Part 2: Matte Film Frame Viewport with crisp sprocket perforations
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

    // Part 3: Bezier Motion Curve draws left-to-right with crisp keyframes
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

    // Part 4: 2D Cartoon Character pops onto stage with bounce + wave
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

    // Part 5: Editing-desk markers converging to center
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
