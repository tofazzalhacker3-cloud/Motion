package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawPoly
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.outlineColor
import com.example.engine.render.RenderPrimitives.shadeColor
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.strokeRR
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Full Kotlin Canvas 2D port of HTML `mxDrawCharacter` + `mxDancePose` + 4-phase fight + grounding IK.
 * Normalized 430-unit rig frame with dynamic limb joints, planted-foot grounding, woven lungi/saree/vest/coat/apron,
 * 10 hairstyles, facial props (glasses, mask, beard, stethoscope), blinks, tears, Zzz, and syllable lip-sync.
 */
internal object CharacterRenderer {

    private data class Pt(val x: Float, val y: Float)

    private fun joint(px: Float, py: Float, angleRad: Float, len: Float): Pt =
        Pt(px + sin(angleRad) * len, py + cos(angleRad) * len)

    private fun drawLimb(
        canvas: Canvas,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        w1: Float,
        w2: Float,
        fillColor: Int,
        outColor: Int,
        outlineW: Float = 2.8f
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val r1 = w1 * 0.5f
        val r2 = w2 * 0.5f

        val path = Path().apply {
            moveTo(x1 + nx * r1, y1 + ny * r1)
            lineTo(x2 + nx * r2, y2 + ny * r2)
            lineTo(x2 - nx * r2, y2 - ny * r2)
            lineTo(x1 - nx * r1, y1 - ny * r1)
            close()
        }
        // Seamless two-pass capsule: full outer border first, then clean solid interior fill
        // so knees/elbows/shoulders never show broken black notch seams.
        val outPad = outlineW * 0.55f
        val outPath = Path().apply {
            moveTo(x1 + nx * (r1 + outPad), y1 + ny * (r1 + outPad))
            lineTo(x2 + nx * (r2 + outPad), y2 + ny * (r2 + outPad))
            lineTo(x2 - nx * (r2 + outPad), y2 - ny * (r2 + outPad))
            lineTo(x1 - nx * (r1 + outPad), y1 - ny * (r1 + outPad))
            close()
        }
        fillPaint.color = outColor
        canvas.drawPath(outPath, fillPaint)
        canvas.drawCircle(x1, y1, r1 + outPad, fillPaint)
        canvas.drawCircle(x2, y2, r2 + outPad, fillPaint)

        fillPaint.color = fillColor
        canvas.drawPath(path, fillPaint)
        canvas.drawCircle(x1, y1, r1, fillPaint)
        canvas.drawCircle(x2, y2, r2, fillPaint)
    }

    private data class PoseRig(
        var legL: Pair<Float, Float> = 0.04f to -0.02f,
        var legR: Pair<Float, Float> = -0.04f to 0.02f,
        var armL: Pair<Float, Float> = 0.14f to -0.18f,
        var armR: Pair<Float, Float> = -0.14f to 0.18f,
        var bob: Float = 0f,
        var lean: Float = 0f,
        var headTilt: Float = 0f,
        var airLift: Float = 0f,
        var holdPhone: Boolean = false,
        var holdNotebook: Boolean = false,
        var holdPlate: Boolean = false,
        var holdCup: Boolean = false,
        var holdCrate: Boolean = false,
        var holdCash: Boolean = false,
        var holdGift: Boolean = false,
        var sitChair: Boolean = false,
        var fightStrike: Int = -1
    )

    private fun resolveDancePose(style: DanceStyle, t: Float, seed: Int): PoseRig {
        val bt = t * 6.8f + seed * 0.55f
        val beat = sin(bt)
        val beat2 = cos(bt * 2f)
        return when (style) {
            DanceStyle.HIPHOP -> PoseRig(
                legL = (0.18f + beat * 0.15f) to (-0.30f + beat2 * 0.18f),
                legR = (-0.18f - beat * 0.15f) to (-0.10f - beat2 * 0.18f),
                armL = (0.65f + beat2 * 0.45f) to (1.1f + beat * 0.35f),
                armR = (-0.55f - beat2 * 0.45f) to (0.95f - beat * 0.35f),
                bob = abs(beat2) * -10f,
                lean = beat * 0.10f,
                headTilt = beat2 * 0.08f
            )
            DanceStyle.CLASSICAL -> PoseRig(
                legL = 0.25f to -0.42f,
                legR = -0.25f to 0.42f,
                armL = (1.15f + beat * 0.2f) to (-0.95f + beat2 * 0.25f),
                armR = (-0.75f - beat * 0.25f) to (1.35f - beat2 * 0.2f),
                bob = abs(beat) * -7f,
                lean = sin(bt * 0.5f) * 0.08f,
                headTilt = beat * 0.10f
            )
            DanceStyle.FOLK -> PoseRig(
                legL = (0.28f * beat) to (-0.25f - abs(beat) * 0.25f),
                legR = (-0.28f * beat) to (0.15f + abs(beat) * 0.2f),
                armL = (1.65f + beat * 0.35f) to 0.55f,
                armR = (-1.65f + beat * 0.35f) to -0.55f,
                bob = -abs(beat) * 14f,
                lean = beat * 0.08f,
                headTilt = -beat * 0.09f,
                airLift = abs(beat) * 8f
            )
            DanceStyle.SALSA -> PoseRig(
                legL = (0.16f * beat) to (-0.12f * beat2),
                legR = (-0.22f * beat) to (0.18f * beat2),
                armL = (0.72f + beat2 * 0.25f) to 1.05f,
                armR = (-0.95f + beat * 0.25f) to 0.62f,
                bob = sin(bt * 2f) * -6f,
                lean = beat * 0.14f,
                headTilt = -beat * 0.06f
            )
            DanceStyle.BREAK -> PoseRig(
                legL = (0.45f + beat * 0.3f) to (-0.55f + beat2 * 0.25f),
                legR = (-0.55f - beat * 0.2f) to (0.42f - beat2 * 0.25f),
                armL = (1.35f * beat) to (0.65f * beat2),
                armR = (-1.35f * beat) to (-0.65f * beat2),
                bob = -14f + beat2 * 10f,
                lean = beat * 0.16f,
                headTilt = beat * 0.12f,
                airLift = max(0f, beat2) * 12f
            )
            DanceStyle.ROBOT -> {
                val snap = (kotlin.math.floor(bt * 1.1f) % 4f)
                val p = when (snap.toInt()) {
                    0 -> 1.2f to 1.3f
                    1 -> 0.5f to -1.1f
                    2 -> 1.5f to 0.2f
                    else -> 0.3f to 1.4f
                }
                PoseRig(
                    legL = 0.06f to -0.04f,
                    legR = -0.06f to 0.04f,
                    armL = p.first to p.second,
                    armR = -p.first to -p.second * 0.8f,
                    bob = if (snap.toInt() % 2 == 0) -3f else 0f,
                    headTilt = if (snap.toInt() == 1) 0.10f else if (snap.toInt() == 3) -0.10f else 0f
                )
            }
            DanceStyle.BELLY -> PoseRig(
                legL = 0.10f to -0.12f,
                legR = -0.10f to 0.12f,
                armL = (1.35f + sin(bt) * 0.35f) to (0.55f + cos(bt) * 0.3f),
                armR = (-1.35f + cos(bt) * 0.35f) to (-0.55f - sin(bt) * 0.3f),
                bob = sin(bt * 2f) * -6f,
                lean = sin(bt) * 0.12f,
                headTilt = sin(bt) * 0.07f
            )
            DanceStyle.FREESTYLE -> PoseRig(
                legL = (0.16f * beat) to (-0.22f * max(0f, -beat)),
                legR = (-0.16f * beat) to (0.22f * max(0f, beat)),
                armL = (0.95f + beat * 0.45f) to (0.65f + beat2 * 0.35f),
                armR = (-0.95f + beat * 0.45f) to (-0.65f + beat2 * 0.35f),
                bob = -abs(beat) * 10f,
                lean = beat * 0.09f,
                headTilt = -beat * 0.07f,
                airLift = abs(beat) * 5f
            )
        }
    }

    private fun computePose(
        action: CharacterAction,
        emotion: CharacterEmotion,
        t: Float,
        isSpeaking: Boolean,
        danceStyle: DanceStyle,
        seed: Int
    ): PoseRig {
        val br = sin(t * 2.2f + seed) * 2.2f
        val gesture = if (isSpeaking) sin(t * 6.5f) * 0.30f else 0f

        val pose = when (action) {
            CharacterAction.DANCE -> resolveDancePose(danceStyle, t, seed)
            CharacterAction.WALK -> {
                val phase = t * 6.2f
                val sw = sin(phase)
                val cs = cos(phase)
                val passL = max(0f, cs)
                val passR = max(0f, -cs)
                // Negative knee bends keep knees bending backward anatomically (-X when facing right)
                val knL = -passL * 0.56f - max(0f, -sw) * 0.14f - 0.03f
                val knR = -passR * 0.56f - max(0f, sw) * 0.14f - 0.03f
                PoseRig(
                    legL = (sw * 0.44f) to knL,
                    legR = (-sw * 0.44f) to knR,
                    armL = (-sw * 0.40f + abs(gesture) * 0.25f) to (0.28f + max(0f, -sw) * 0.24f + abs(gesture) * 0.28f),
                    armR = (sw * 0.40f + abs(gesture) * 0.25f) to (0.28f + max(0f, sw) * 0.24f + abs(gesture) * 0.28f),
                    bob = -abs(cs) * 4.0f,
                    lean = 0.05f
                )
            }
            CharacterAction.RUN -> {
                val phase = t * 10.5f
                val sw = sin(phase)
                val cs = cos(phase)
                val passL = max(0f, cs)
                val passR = max(0f, -cs)
                PoseRig(
                    legL = (sw * 0.72f) to (-passL * 0.86f - max(0f, -sw) * 0.30f - 0.09f),
                    legR = (-sw * 0.72f) to (-passR * 0.86f - max(0f, sw) * 0.30f - 0.09f),
                    armL = (-sw * 0.80f) to 1.05f,
                    armR = (sw * 0.80f) to 1.05f,
                    bob = -abs(cs) * 5.2f,
                    lean = 0.15f,
                    airLift = max(0f, abs(sw) - 0.38f) * 18f
                )
            }
            CharacterAction.JUMP -> {
                val jf = abs(sin(t * 5.2f))
                PoseRig(
                    legL = (0.20f * jf) to (-0.38f * jf - 0.04f),
                    legR = (-0.12f * jf) to (-0.34f * jf - 0.04f),
                    armL = (1.95f * jf + 0.22f) to 0.28f,
                    armR = (1.75f * jf + 0.18f) to 0.32f,
                    bob = -jf * 6f,
                    airLift = jf * 44f
                )
            }
            CharacterAction.SIT -> PoseRig(
                legL = 1.48f to -1.45f,
                legR = 1.42f to -1.42f,
                armL = (0.32f + abs(gesture) * 0.35f) to (0.82f + gesture * 0.45f),
                armR = (0.24f + abs(gesture) * 0.30f) to (0.68f - gesture * 0.45f),
                bob = br * 0.5f,
                sitChair = true
            )
            CharacterAction.EAT -> PoseRig(
                legL = 1.45f to -1.42f,
                legR = 1.40f to -1.40f,
                armL = 0.38f to 0.92f,
                armR = (0.58f + sin(t * 5.2f) * 0.18f) to (1.42f + sin(t * 5.2f) * 0.25f),
                bob = br * 0.5f,
                holdPlate = true,
                sitChair = true
            )
            CharacterAction.DRINK -> {
                val sip = (sin(t * 2.8f) * 0.5f + 0.5f)
                PoseRig(
                    legL = 0.04f to -0.02f,
                    legR = -0.04f to -0.01f,
                    armL = 0.08f to 0.18f,
                    armR = (0.48f + sip * 0.32f) to (1.18f + sip * 0.52f),
                    bob = br,
                    headTilt = -sip * 0.08f,
                    holdCup = true
                )
            }
            CharacterAction.WRITE -> PoseRig(
                legL = 1.45f to -1.45f,
                legR = 1.40f to -1.40f,
                armL = 0.44f to 1.02f,
                armR = (0.48f + sin(t * 8f) * 0.06f) to (1.08f + cos(t * 9f) * 0.08f),
                bob = br * 0.5f,
                lean = 0.06f,
                headTilt = 0.08f,
                holdNotebook = true,
                sitChair = true
            )
            CharacterAction.LAUGH -> {
                val shk = sin(t * 14f)
                PoseRig(
                    legL = 0.06f to -0.02f,
                    legR = -0.06f to -0.01f,
                    armL = (0.30f + shk * 0.06f) to 1.05f,
                    armR = (0.24f - shk * 0.06f) to 1.12f,
                    bob = shk * 3.5f,
                    lean = -0.06f,
                    headTilt = -0.10f + shk * 0.03f
                )
            }
            CharacterAction.CRY -> {
                val sob = sin(t * 7f)
                PoseRig(
                    legL = 0.04f to -0.02f,
                    legR = -0.04f to -0.01f,
                    armL = (0.60f + sob * 0.04f) to 1.66f,
                    armR = (0.54f - sob * 0.04f) to 1.72f,
                    bob = abs(sob) * 3f,
                    lean = 0.08f,
                    headTilt = 0.12f
                )
            }
            CharacterAction.THINK -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = 0.24f to 1.18f,
                armR = 0.46f to 1.68f,
                bob = br,
                headTilt = 0.08f
            )
            CharacterAction.POINT -> PoseRig(
                legL = 0.05f to -0.02f,
                legR = -0.05f to -0.01f,
                armL = 0.08f to 0.24f,
                armR = (1.42f + gesture * 0.15f) to 0.10f,
                bob = br,
                lean = 0.04f
            )
            CharacterAction.WAVE -> {
                val wv = sin(t * 9.5f)
                PoseRig(
                    legL = 0.04f to -0.02f,
                    legR = -0.04f to -0.01f,
                    armL = 0.08f to 0.20f,
                    armR = 2.22f to (wv * 0.55f),
                    bob = br,
                    headTilt = -0.05f
                )
            }
            CharacterAction.CLAP -> {
                val cl = abs(sin(t * 11f))
                PoseRig(
                    legL = 0.04f to -0.02f,
                    legR = -0.04f to -0.01f,
                    armL = (0.44f + cl * 0.14f) to (1.12f - cl * 0.16f),
                    armR = (0.38f + cl * 0.14f) to (1.18f - cl * 0.16f),
                    bob = -cl * 3.5f
                )
            }
            CharacterAction.SHOCK -> PoseRig(
                legL = 0.14f to -0.06f,
                legR = -0.14f to 0.06f,
                armL = 1.65f to -0.75f,
                armR = -1.65f to 0.75f,
                bob = -6f,
                lean = -0.08f,
                headTilt = -0.08f
            )
            CharacterAction.COUNT -> {
                val fl = sin(t * 8.5f)
                PoseRig(
                    legL = 0.04f to -0.02f,
                    legR = -0.04f to -0.01f,
                    armL = 0.44f to 1.05f,
                    armR = (0.48f + fl * 0.14f) to (1.14f + fl * 0.18f),
                    bob = br,
                    headTilt = 0.06f,
                    holdCash = true
                )
            }
            CharacterAction.HIPS -> PoseRig(
                legL = 0.08f to -0.02f,
                legR = -0.08f to -0.01f,
                armL = -0.52f to 1.15f,
                armR = 0.52f to -1.15f,
                bob = br
            )
            CharacterAction.CROSSED -> PoseRig(
                legL = 0.05f to -0.02f,
                legR = -0.05f to -0.01f,
                armL = 0.44f to 1.25f,
                armR = 0.36f to 1.32f,
                bob = br
            )
            CharacterAction.KNEEL, CharacterAction.BEG -> PoseRig(
                legL = 1.15f to -2.15f,
                legR = 1.15f to -2.15f,
                armL = (0.50f + sin(t * 5f) * 0.06f) to 1.32f,
                armR = (0.46f - sin(t * 5f) * 0.06f) to 1.36f,
                bob = sin(t * 5f) * 3f,
                lean = 0.10f,
                headTilt = 0.10f
            )
            CharacterAction.CLIMB -> {
                val cl = sin(t * 6.5f)
                PoseRig(
                    legL = (0.45f + cl * 0.35f) to (-0.65f - cl * 0.3f),
                    legR = (0.45f - cl * 0.35f) to (-0.65f + cl * 0.3f),
                    armL = (1.85f + cl * 0.45f) to 0.4f,
                    armR = (1.85f - cl * 0.45f) to 0.4f,
                    bob = cl * 6f,
                    airLift = 8f
                )
            }
            CharacterAction.PRAY -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = 0.56f to 1.34f,
                armR = 0.52f to 1.38f,
                bob = br * 0.6f,
                headTilt = 0.08f
            )
            CharacterAction.BLESS -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = 0.12f to 0.22f,
                armR = 1.25f to 0.32f,
                bob = br,
                headTilt = -0.04f
            )
            CharacterAction.HUG -> PoseRig(
                legL = 0.05f to -0.02f,
                legR = -0.05f to -0.01f,
                armL = 0.92f to 0.45f,
                armR = 0.88f to 0.48f,
                bob = br,
                lean = 0.06f
            )
            CharacterAction.HANDSHAKE, CharacterAction.GIVE -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = 0.12f to 0.22f,
                armR = (0.98f + sin(t * 7f) * 0.07f) to (0.28f + sin(t * 7f) * 0.08f),
                bob = br,
                lean = 0.04f,
                holdGift = (action == CharacterAction.GIVE)
            )
            CharacterAction.CROUCH -> PoseRig(
                legL = 0.85f to -1.35f,
                legR = 0.85f to -1.35f,
                armL = 0.35f to 0.45f,
                armR = 0.30f to 0.48f,
                bob = br,
                lean = 0.14f
            )
            CharacterAction.PHONE -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = 0.12f to 0.22f,
                armR = 0.62f to 1.72f,
                bob = br,
                headTilt = 0.06f,
                holdPhone = true
            )
            CharacterAction.CARRY -> PoseRig(
                legL = 0.05f to -0.02f,
                legR = -0.05f to -0.01f,
                armL = 0.65f to 0.85f,
                armR = 0.62f to 0.88f,
                bob = br,
                lean = -0.03f,
                holdCrate = true
            )
            CharacterAction.WORK -> {
                val wk = sin(t * 6.5f)
                PoseRig(
                    legL = 0.06f to -0.02f,
                    legR = -0.06f to -0.01f,
                    armL = (0.55f + wk * 0.26f) to (0.92f + wk * 0.18f),
                    armR = (0.52f - wk * 0.26f) to (0.95f - wk * 0.18f),
                    bob = abs(wk) * 3.5f,
                    lean = 0.06f
                )
            }
            CharacterAction.SLEEP -> PoseRig(
                legL = 0.02f to -0.02f,
                legR = -0.02f to 0.02f,
                armL = 0.10f to -0.15f,
                armR = -0.10f to 0.15f,
                bob = sin(t * 1.4f) * 3.5f,
                headTilt = 0.24f
            )
            CharacterAction.FIGHT -> {
                val ph = ((t * 2.2f).toInt() % 4)
                val sw = sin(t * 11f)
                when (ph) {
                    0 -> PoseRig(
                        legL = 0.22f to -0.15f,
                        legR = -0.28f to 0.25f,
                        armL = 0.45f to -1.10f,
                        armR = (-1.65f - sw * 0.2f) to 0.10f,
                        bob = -6f,
                        lean = 0.12f,
                        fightStrike = 0
                    )
                    1 -> PoseRig(
                        legL = 0.16f to -0.22f,
                        legR = -0.16f to 0.18f,
                        armL = 0.72f to -1.55f,
                        armR = -0.72f to 1.55f,
                        bob = 4f,
                        lean = -0.08f,
                        fightStrike = 1
                    )
                    2 -> PoseRig(
                        legL = 0.12f to -0.10f,
                        legR = (-1.25f - sw * 0.15f) to 0.25f,
                        armL = 0.85f to -0.80f,
                        armR = -0.85f to 0.80f,
                        bob = -10f,
                        lean = -0.12f,
                        airLift = 8f,
                        fightStrike = 2
                    )
                    else -> PoseRig(
                        legL = 0.28f to -0.35f,
                        legR = -0.22f to 0.28f,
                        armL = 0.65f to -1.25f,
                        armR = -0.65f to 1.25f,
                        bob = 12f,
                        lean = 0.14f,
                        fightStrike = 3
                    )
                }
            }
            CharacterAction.TALK -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = (0.18f + abs(gesture) * 0.55f) to (0.52f + gesture * 0.65f),
                armR = (0.24f + abs(gesture) * 0.65f) to (0.64f - gesture * 0.72f),
                bob = br * 0.6f - abs(gesture) * 1.8f,
                headTilt = sin(t * 3.8f) * 0.05f
            )
            CharacterAction.IDLE -> PoseRig(
                legL = 0.04f to -0.02f,
                legR = -0.04f to -0.01f,
                armL = (0.09f + abs(gesture) * 0.28f) to (0.22f + abs(gesture) * 0.35f),
                armR = (0.06f + abs(gesture) * 0.28f) to (0.20f + abs(gesture) * 0.35f),
                bob = br * 0.75f,
                headTilt = if (emotion == CharacterEmotion.SAD) 0.09f else sin(t * 1.4f + seed) * 0.02f
            )
        }
        return pose
    }

    fun drawCharacter(
        canvas: Canvas,
        rig: CharacterRig,
        spec: ActorSpec,
        stageX: Float,
        groundY: Float,
        charHeight: Float,
        timeSec: Float,
        localT: Float,
        isSpeaking: Boolean,
        audioAmp: Float,
        artLook: ArtLook
    ) {
        val scale = (charHeight / 430f) * rig.scaleFactor * spec.scale
        val pose = computePose(
            action = spec.action,
            emotion = spec.emotion,
            t = timeSec,
            isSpeaking = isSpeaking,
            danceStyle = spec.danceStyle ?: rig.defaultDanceStyle,
            seed = rig.id.hashCode() and 0xFF
        )

        val build = rig.buildFactor * (if (rig.isChild) 0.78f else 1f)
        val isFemale = rig.isFemale
        val isElder = rig.isElder
        val skin = rig.skinColor.toArgb()
        val shirt = rig.shirtColor.toArgb()
        val pants = rig.pantsColor.toArgb()
        val secondary = rig.secondaryColor.toArgb()
        val hairCol = if (isElder && rig.hairColor == androidx.compose.ui.graphics.Color(0xFF17202B)) {
            Color.rgb(188, 195, 204)
        } else {
            rig.hairColor.toArgb()
        }
        val shoeCol = rig.shoeColor.toArgb()
        val outCol = outlineColor
        val outW = if (artLook == ArtLook.SKETCH) 3.4f else 2.8f

        val upperLen = if (rig.isChild) 78f else 96f
        val lowerLen = if (rig.isChild) 72f else 94f
        val baseHipY = if (rig.isChild) -162f else -205f
        val torsoH = if (rig.isChild) 90f else 112f

        // Compute ankle Y before torso shift so feet plant crisply on groundY (Grounding IK!)
        fun ankleOf(side: Int, angles: Pair<Float, Float>): Pt {
            val hX = side * 15f * build
            val kn = joint(hX, baseHipY, angles.first, upperLen)
            return joint(kn.x, kn.y, angles.first + angles.second, lowerLen)
        }
        val ankLPre = ankleOf(-1, pose.legL)
        val ankRPre = ankleOf(1, pose.legR)
        val shoeBot = max(ankLPre.y, ankRPre.y) + 15f
        val gShift = if (pose.airLift > 0.5f) {
            (2f - shoeBot) - pose.airLift
        } else {
            2f - shoeBot
        }

        val shScale = (1f - pose.airLift / 160f).coerceIn(0.45f, 1.05f)
        // Ground contact shadow
        drawEll(
            canvas = canvas,
            cx = stageX,
            cy = groundY + 3f * scale,
            rx = 52f * build * scale * shScale,
            ry = 11f * scale * shScale,
            fillColor = Color.argb(if (artLook == ArtLook.FLAT) 48 else 82, 12, 18, 28)
        )

        canvas.save()
        canvas.translate(stageX, groundY)
        canvas.scale(if (spec.facingLeft) -scale else scale, scale)

        // Optional Chair / Stool drawn behind character when sitting
        if (pose.sitChair) {
            val chairCol = Color.rgb(121, 85, 72)
            val seatY = baseHipY + gShift + 14f
            drawRR(canvas, -42f, seatY - 62f, 22f, 64f, 6f, shadeColor(chairCol, -0.08f), outCol, 2.5f) // back rest
            drawRR(canvas, -40f, seatY, 82f, 14f, 5f, chairCol, outCol, 2.5f) // seat
            drawRR(canvas, -34f, seatY + 14f, 11f, (-seatY - 14f).coerceAtLeast(30f), 4f, shadeColor(chairCol, -0.12f), outCol, 2.2f)
            drawRR(canvas, 22f, seatY + 14f, 11f, (-seatY - 14f).coerceAtLeast(30f), 4f, shadeColor(chairCol, -0.12f), outCol, 2.2f)
        }

        val isGrounded = pose.airLift <= 0.5f
        val rootY = if (isGrounded) gShift else gShift + pose.bob
        val torsoBreathY = if (isGrounded) pose.bob.coerceIn(-7f, 5f) else 0f

        canvas.save()
        canvas.translate(0f, rootY)

        val hipY = baseHipY
        val shY = hipY - torsoH + torsoBreathY
        val hipL = Pt(-15f * build, hipY)
        val hipR = Pt(15f * build, hipY)
        val knL = joint(hipL.x, hipL.y, pose.legL.first, upperLen)
        val ankL = joint(knL.x, knL.y, pose.legL.first + pose.legL.second, lowerLen)
        val knR = joint(hipR.x, hipR.y, pose.legR.first, upperLen)
        val ankR = joint(knR.x, knR.y, pose.legR.first + pose.legR.second, lowerLen)

        val shL = Pt(-31f * build, shY)
        val shR = Pt(31f * build, shY)
        val armUpper = if (rig.isChild) 62f else 78f
        val armLower = if (rig.isChild) 56f else 72f
        val elbL = joint(shL.x, shL.y, pose.armL.first, armUpper)
        val handL = joint(elbL.x, elbL.y, pose.armL.first + pose.armL.second, armLower)
        val elbR = joint(shR.x, shR.y, pose.armR.first, armUpper)
        val handR = joint(elbR.x, elbR.y, pose.armR.first + pose.armR.second, armLower)

        val outfit = rig.outfitKind
        val isSkirtOutfit = outfit in setOf(OutfitKind.SAREE, OutfitKind.SALWAR, OutfitKind.FROCK, OutfitKind.DRESS)
        val isLungi = outfit == OutfitKind.LUNGI

        // 1. LEGS (drawn OUTSIDE torso lean rotation so planted feet stay 100% locked to groundY!)
        val legUpperCol = when {
            isLungi -> skin
            isSkirtOutfit -> shadeColor(pants, -0.04f)
            else -> pants
        }
        val legLowerCol = when {
            isLungi || outfit == OutfitKind.FROCK || outfit == OutfitKind.DRESS -> skin
            else -> pants
        }
        val lowestAnkY = max(ankL.y, ankR.y)
        val lPlanted = (lowestAnkY - ankL.y) < 5f && isGrounded
        val rPlanted = (lowestAnkY - ankR.y) < 5f && isGrounded

        // Left leg
        drawLimb(canvas, hipL.x, hipL.y, knL.x, knL.y, 28f * build, 23f * build, shadeColor(legUpperCol, -0.06f), outCol, outW)
        drawLimb(canvas, knL.x, knL.y, ankL.x, ankL.y, 22f * build, 17f * build, shadeColor(legLowerCol, -0.05f), outCol, outW)
        drawShoe(canvas, ankL, shoeCol, outCol, build, if (lPlanted) 0f else pose.legL.first + pose.legL.second)

        // Right leg
        drawLimb(canvas, hipR.x, hipR.y, knR.x, knR.y, 28f * build, 23f * build, legUpperCol, outCol, outW)
        drawLimb(canvas, knR.x, knR.y, ankR.x, ankR.y, 22f * build, 17f * build, legLowerCol, outCol, outW)
        drawShoe(canvas, ankR, shoeCol, outCol, build, if (rPlanted) 0f else pose.legR.first + pose.legR.second)

        // Upper-body pivot: lean rotates ONLY torso/arms/neck/head around the hips (zero foot slip!)
        canvas.save()
        canvas.rotate((pose.lean * 180f / PI).toFloat(), 0f, hipY)

        // 2. BACK ARM (Left arm)
        val sleeveCol = shadeColor(shirt, -0.04f)
        drawLimb(canvas, shL.x, shL.y, elbL.x, elbL.y, 24f * build, 20f * build, sleeveCol, outCol, outW)
        drawLimb(canvas, elbL.x, elbL.y, handL.x, handL.y, 19f * build, 15f * build, skin, outCol, outW)
        drawCirc(canvas, handL.x, handL.y, 10f * build, skin, outCol, 2.2f)

        // Dynamic fabric sway/spread tied to stride leg angles so skirts/lungis follow walking legs naturally
        val strideSpread = abs(pose.legL.first - pose.legR.first) * 44f
        val strideMid = (pose.legL.first + pose.legR.first) * 0.5f * 26f

        // 3. LOWER GARMENTS (Lungi, Saree Skirt, Frock, Salwar Pleats)
        when {
            isLungi -> {
                val lungiCol = (rig.lungiColor?.toArgb() ?: pants)
                val lx = -32f * build
                val lw = 64f * build
                val lh = 138f
                val swayExtra = strideSpread * 0.65f
                val lungiPath = Path().apply {
                    moveTo(lx, hipY - 8f)
                    lineTo(lx + lw, hipY - 8f)
                    lineTo(lx + lw + swayExtra + strideMid, hipY - 8f + lh)
                    lineTo(lx - swayExtra + strideMid, hipY - 8f + lh)
                    close()
                }
                fillPaint.color = lungiCol
                canvas.drawPath(lungiPath, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW
                canvas.drawPath(lungiPath, strokePaint)
                // Woven Check Pattern clipped cleanly inside swaying lungi path
                canvas.save()
                canvas.clipPath(lungiPath)
                drawWovenCheck(canvas, lx - swayExtra - abs(strideMid) - 8f, hipY, lw + swayExtra * 2f + abs(strideMid) * 2f + 16f, lh, shadeColor(lungiCol, -0.18f), secondary)
                canvas.restore()
                drawRR(canvas, lx - 2f, hipY - 12f, lw + 4f, 16f, 6f, shadeColor(lungiCol, -0.14f), outCol, 2.2f)
            }
            outfit == OutfitKind.SAREE -> {
                val skirtW = 34f * build
                val swayExtra = strideSpread * 0.75f
                val skirtPath = Path().apply {
                    moveTo(-skirtW, hipY - 6f)
                    lineTo(skirtW, hipY - 6f)
                    lineTo(skirtW + 12f + swayExtra + strideMid, hipY + 158f)
                    lineTo(-skirtW - 10f - swayExtra + strideMid, hipY + 158f)
                    close()
                }
                fillPaint.color = shirt
                canvas.drawPath(skirtPath, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW
                canvas.drawPath(skirtPath, strokePaint)
                // Saree gold border & pleats follow hem sway
                drawLine(canvas, -skirtW - 8f - swayExtra + strideMid, hipY + 148f, skirtW + 10f + swayExtra + strideMid, hipY + 148f, secondary, 7f)
                drawLine(canvas, -8f, hipY + 8f, -12f + strideMid * 0.8f, hipY + 145f, shadeColor(shirt, -0.18f), 2.5f)
                drawLine(canvas, 6f, hipY + 8f, 4f + strideMid * 0.8f, hipY + 145f, shadeColor(shirt, -0.18f), 2.5f)
            }
            outfit == OutfitKind.FROCK || outfit == OutfitKind.DRESS -> {
                val skirtW = 28f * build
                val skirtH = if (outfit == OutfitKind.FROCK) 92f else 128f
                val swayExtra = strideSpread * 0.80f
                val path = Path().apply {
                    moveTo(-skirtW, hipY - 4f)
                    lineTo(skirtW, hipY - 4f)
                    lineTo(skirtW + 22f + swayExtra + strideMid, hipY + skirtH)
                    lineTo(-skirtW - 22f - swayExtra + strideMid, hipY + skirtH)
                    close()
                }
                fillPaint.color = shirt
                canvas.drawPath(path, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW
                canvas.drawPath(path, strokePaint)
                if (rig.pattern == ClothingPattern.DOTS) {
                    for (dx in -28..28 step 18) {
                        for (dy in 24..skirtH.toInt() - 18 step 24) {
                            drawCirc(canvas, dx.toFloat() + strideMid * (dy / skirtH), hipY + dy, 4.5f, withAlpha(secondary, 0.85f))
                        }
                    }
                }
                drawRR(canvas, -skirtW - 2f, hipY - 8f, skirtW * 2f + 4f, 12f, 5f, secondary, outCol, 2f)
            }
        }

        // 4. TORSO & UPPER OUTFIT
        val topCol = if (outfit == OutfitKind.SAREE) (rig.blouseColor?.toArgb() ?: shadeColor(shirt, -0.12f)) else shirt
        val torsoW = (if (isFemale) 58f else 68f) * build
        val torsoRectX = -torsoW * 0.5f
        val torsoTop = shY - 8f
        val torsoDrawH = torsoH + 20f
        drawRR(canvas, torsoRectX, torsoTop, torsoW, torsoDrawH, 20f, topCol, outCol, outW)

        // Pattern overlay on shirt/tunic
        if (rig.pattern == ClothingPattern.STRIPES) {
            var sx = torsoRectX + 10f
            while (sx < -torsoRectX - 8f) {
                drawLine(canvas, sx, torsoTop + 8f, sx, torsoTop + torsoDrawH - 10f, withAlpha(secondary, 0.45f), 3f)
                sx += 11f
            }
        } else if (rig.pattern == ClothingPattern.CHECK) {
            drawWovenCheck(canvas, torsoRectX + 6f, torsoTop + 10f, torsoW - 12f, torsoDrawH - 22f, withAlpha(shadeColor(topCol, -0.2f), 0.5f), withAlpha(secondary, 0.3f))
        }

        // Specific outfit layers:
        when (outfit) {
            OutfitKind.SAREE -> {
                // Diagonal achol drape across shoulder
                val achol = Path().apply {
                    moveTo(-torsoW * 0.48f, torsoTop + 4f)
                    lineTo(-torsoW * 0.12f, torsoTop + 4f)
                    lineTo(torsoW * 0.48f, hipY + 12f)
                    lineTo(torsoW * 0.10f, hipY + 12f)
                    close()
                }
                fillPaint.color = shirt
                canvas.drawPath(achol, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = 2.4f
                canvas.drawPath(achol, strokePaint)
                drawLine(canvas, -torsoW * 0.44f, torsoTop + 8f, torsoW * 0.16f, hipY + 10f, secondary, 5f)
            }
            OutfitKind.SALWAR -> {
                // Dupatta scarf draped on neck & chest
                drawRR(canvas, -torsoW * 0.48f, torsoTop + 6f, 18f, torsoDrawH + 30f, 8f, secondary, outCol, 2f)
                drawRR(canvas, torsoW * 0.28f, torsoTop + 6f, 16f, torsoDrawH + 18f, 8f, secondary, outCol, 2f)
            }
            OutfitKind.VEST -> {
                val vestCol = rig.vestColor?.toArgb() ?: Color.rgb(33, 33, 33)
                drawRR(canvas, torsoRectX + 2f, torsoTop + 4f, torsoW * 0.42f, torsoDrawH - 6f, 8f, vestCol, outCol, 2.2f)
                drawRR(canvas, 3f, torsoTop + 4f, torsoW * 0.42f, torsoDrawH - 6f, 8f, vestCol, outCol, 2.2f)
                for (by in 24..80 step 22) {
                    drawCirc(canvas, -5f, torsoTop + by, 3.2f, secondary)
                }
            }
            OutfitKind.COAT, OutfitKind.SUIT -> {
                // Inner shirt + crisp lapels + buttons
                drawPoly(canvas, floatArrayOf(-12f, torsoTop, 12f, torsoTop, 0f, torsoTop + 44f), Color.WHITE, outCol, 2f)
                drawPoly(canvas, floatArrayOf(-14f, torsoTop, -24f, torsoTop + 26f, -4f, torsoTop + 52f), shadeColor(topCol, -0.08f), outCol, 2f)
                drawPoly(canvas, floatArrayOf(14f, torsoTop, 24f, torsoTop + 26f, 4f, torsoTop + 52f), shadeColor(topCol, -0.08f), outCol, 2f)
                if (rig.hasTie || outfit == OutfitKind.SUIT) {
                    drawPoly(canvas, floatArrayOf(-4f, torsoTop + 6f, 4f, torsoTop + 6f, 7f, torsoTop + 56f, 0f, torsoTop + 68f, -7f, torsoTop + 56f), secondary, outCol, 1.8f)
                }
                if (outfit == OutfitKind.COAT) {
                    drawRR(canvas, torsoRectX + 8f, torsoTop + 58f, 18f, 20f, 3f, Color.WHITE, outCol, 1.8f)
                }
            }
            OutfitKind.APRONS -> {
                val apronCol = secondary
                drawRR(canvas, torsoRectX + 8f, torsoTop + 22f, torsoW - 16f, torsoDrawH + 14f, 8f, apronCol, outCol, 2.4f)
                drawRR(canvas, -14f, torsoTop + 68f, 28f, 20f, 4f, shadeColor(apronCol, -0.08f), outCol, 1.8f)
            }
            OutfitKind.UNIFORM -> {
                drawPoly(canvas, floatArrayOf(-14f, torsoTop, 14f, torsoTop, 0f, torsoTop + 22f), Color.WHITE, outCol, 2f)
                drawPoly(canvas, floatArrayOf(-4f, torsoTop + 12f, 4f, torsoTop + 12f, 6f, torsoTop + 54f, 0f, torsoTop + 64f, -6f, torsoTop + 54f), secondary, outCol, 1.8f)
            }
            OutfitKind.HOODIE -> {
                drawRR(canvas, -22f, torsoTop - 4f, 44f, 18f, 9f, shadeColor(topCol, -0.1f), outCol, 2.2f)
                drawLine(canvas, -7f, torsoTop + 12f, -9f, torsoTop + 38f, Color.WHITE, 2.5f)
                drawLine(canvas, 7f, torsoTop + 12f, 9f, torsoTop + 38f, Color.WHITE, 2.5f)
            }
            else -> {
                // Collar + front placket + pocket
                drawPoly(canvas, floatArrayOf(-13f, torsoTop, 13f, torsoTop, 0f, torsoTop + 18f), Color.argb(230, 255, 255, 255), outCol, 1.8f)
                drawLine(canvas, 0f, torsoTop + 18f, 0f, torsoTop + torsoDrawH - 12f, shadeColor(topCol, -0.14f), 2.2f)
                if (rig.hasTie) {
                    drawPoly(canvas, floatArrayOf(-4f, torsoTop + 6f, 4f, torsoTop + 6f, 6f, torsoTop + 54f, 0f, torsoTop + 64f, -6f, torsoTop + 54f), secondary, outCol, 1.8f)
                }
            }
        }

        // Stethoscope (doctor / nurse)
        if (rig.hasStethoscope) {
            strokePaint.color = Color.rgb(38, 50, 56)
            strokePaint.strokeWidth = 4.5f
            val stPath = Path().apply {
                moveTo(-16f, torsoTop + 4f)
                quadTo(-20f, torsoTop + 44f, 0f, torsoTop + 48f)
                quadTo(20f, torsoTop + 44f, 16f, torsoTop + 4f)
            }
            canvas.drawPath(stPath, strokePaint)
            drawLine(canvas, 0f, torsoTop + 48f, 12f, torsoTop + 68f, Color.rgb(55, 71, 79), 3.8f)
            drawCirc(canvas, 14f, torsoTop + 71f, 7f, Color.rgb(176, 190, 197), outCol, 2f)
        }

        // Semi-3D Rim light on torso
        if (artLook == ArtLook.SEMI_3D) {
            drawLine(canvas, torsoRectX + 6f, torsoTop + 14f, torsoRectX + 6f, torsoTop + torsoDrawH - 14f, Color.argb(90, 255, 255, 255), 4f)
        }

        // 5. NECK & HEAD
        drawRR(canvas, -11f * build, shY - 24f, 22f * build, 26f, 8f, shadeColor(skin, -0.06f), outCol, 2.5f)
        val headY = shY - 64f
        canvas.save()
        canvas.translate(0f, headY)
        canvas.rotate((pose.headTilt * 180f / PI).toFloat())
        drawHeadAndFace(canvas, rig, spec.emotion, spec.action, timeSec, isSpeaking, audioAmp, hairCol, skin, secondary, outCol, outW)
        canvas.restore()

        // 6. FRONT ARM (Right arm) & ACTION HAND PROPS
        drawLimb(canvas, shR.x, shR.y, elbR.x, elbR.y, 24f * build, 20f * build, shirt, outCol, outW)
        drawLimb(canvas, elbR.x, elbR.y, handR.x, handR.y, 19f * build, 15f * build, skin, outCol, outW)
        drawCirc(canvas, handR.x, handR.y, 10f * build, skin, outCol, 2.2f)

        // Held items attached to hands
        when {
            pose.holdPhone -> {
                drawRR(canvas, handR.x - 8f, handR.y - 22f, 16f, 28f, 4f, Color.rgb(30, 41, 59), outCol, 2.2f)
                drawRR(canvas, handR.x - 6f, handR.y - 19f, 12f, 20f, 2f, Color.rgb(96, 165, 250))
            }
            pose.holdNotebook -> {
                val nx = (handL.x + handR.x) * 0.5f - 22f
                val ny = (handL.y + handR.y) * 0.5f - 10f
                drawRR(canvas, nx, ny, 44f, 32f, 4f, Color.rgb(255, 253, 231), outCol, 2.4f)
                drawLine(canvas, nx + 22f, ny + 2f, nx + 22f, ny + 30f, Color.rgb(180, 83, 9), 2.5f)
            }
            pose.holdPlate -> {
                drawEll(canvas, handL.x + 10f, handL.y + 4f, 24f, 8f, Color.WHITE, outCol, 2.2f)
                drawEll(canvas, handL.x + 10f, handL.y + 2f, 14f, 4f, Color.rgb(245, 158, 11))
            }
            pose.holdCup -> {
                drawRR(canvas, handR.x - 9f, handR.y - 14f, 18f, 20f, 4f, Color.WHITE, outCol, 2.2f)
                // Steam wisps
                val steamY = (timeSec * 24f) % 18f
                drawLine(canvas, handR.x - 3f, handR.y - 16f - steamY, handR.x + 2f, handR.y - 28f - steamY, Color.argb(140, 255, 255, 255), 2.5f)
            }
            pose.holdCrate -> {
                val cx = (handL.x + handR.x) * 0.5f - 28f
                val cy = (handL.y + handR.y) * 0.5f - 22f
                drawRR(canvas, cx, cy, 56f, 42f, 6f, Color.rgb(161, 102, 47), outCol, 2.8f)
                drawLine(canvas, cx + 4f, cy + 21f, cx + 52f, cy + 21f, shadeColor(Color.rgb(161, 102, 47), -0.18f), 3f)
            }
            pose.holdCash -> {
                drawRR(canvas, handL.x - 6f, handL.y - 14f, 28f, 16f, 3f, Color.rgb(34, 197, 94), outCol, 2f)
                drawRR(canvas, handR.x - 18f, handR.y - 16f, 28f, 16f, 3f, Color.rgb(74, 222, 128), outCol, 2f)
            }
            pose.holdGift -> {
                drawRR(canvas, handR.x - 14f, handR.y - 14f, 28f, 22f, 4f, Color.rgb(254, 240, 138), outCol, 2.2f)
                drawLine(canvas, handR.x - 12f, handR.y - 12f, handR.x, handR.y - 2f, Color.rgb(220, 38, 38), 2.4f)
                drawLine(canvas, handR.x + 12f, handR.y - 12f, handR.x, handR.y - 2f, Color.rgb(220, 38, 38), 2.4f)
            }
        }

        // Action FX overlays (Fight impact, Shock starburst, Sleep Zzz, Bless halo)
        if (pose.fightStrike == 0 || pose.fightStrike == 2) {
            val ix = if (pose.fightStrike == 0) handR.x + 14f else ankR.x + 14f
            val iy = if (pose.fightStrike == 0) handR.y else ankR.y
            drawCirc(canvas, ix, iy, 16f, Color.argb(200, 251, 191, 36), Color.rgb(239, 68, 68), 3f)
        }
        if (spec.action == CharacterAction.SHOCK) {
            RenderPrimitives.drawTextAligned(canvas, "!", 0f, headY - 82f, 38f, Color.rgb(239, 68, 68), Paint.Align.CENTER, bold = true)
        }
        if (spec.action == CharacterAction.SLEEP) {
            val zOff = (timeSec * 18f) % 28f
            RenderPrimitives.drawTextAligned(canvas, "Z", 36f, headY - 56f - zOff, 24f, Color.rgb(147, 197, 253))
            RenderPrimitives.drawTextAligned(canvas, "z", 54f, headY - 76f - zOff, 18f, Color.rgb(191, 219, 254))
        }
        if (spec.action == CharacterAction.BLESS) {
            drawCirc(canvas, handR.x, handR.y, 22f, Color.argb(85, 253, 224, 71))
        }

        canvas.restore() // upper-body lean pivot
        canvas.restore() // root translation
        canvas.restore() // stage scale/translate
    }

    private fun drawShoe(
        canvas: Canvas,
        ankle: Pt,
        shoeCol: Int,
        outCol: Int,
        build: Float,
        shinAngleRad: Float = 0f
    ) {
        val w = 38f * build
        val sx = ankle.x - 10f * build
        val sy = ankle.y - 2f
        // Pitch shoe subtly with shin swing angle so heel-strike & toe-off look grounded and lifelike
        val pitchDeg = ((-shinAngleRad * 180f / PI).toFloat() * 0.42f).coerceIn(-18f, 18f)
        canvas.save()
        canvas.rotate(pitchDeg, ankle.x, ankle.y + 4f)
        drawRR(canvas, sx, sy, w, 17f, 8f, shoeCol, outCol, 2.4f)
        // White shoe sole
        drawRR(canvas, sx + 1f, sy + 12f, w - 2f, 5f, 3f, Color.rgb(241, 245, 249))
        canvas.restore()
    }

    private fun drawWovenCheck(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, darkCol: Int, lightCol: Int) {
        var cx = x + 8f
        while (cx < x + w - 4f) {
            drawLine(canvas, cx, y, cx, y + h, darkCol, 2.2f)
            cx += 13f
        }
        var cy = y + 10f
        while (cy < y + h - 4f) {
            drawLine(canvas, x, cy, x + w, cy, withAlpha(lightCol, 0.32f), 2.2f)
            cy += 16f
        }
    }

    private fun drawHeadAndFace(
        canvas: Canvas,
        rig: CharacterRig,
        emotion: CharacterEmotion,
        action: CharacterAction,
        t: Float,
        isSpeaking: Boolean,
        audioAmp: Float,
        hairCol: Int,
        skin: Int,
        secondary: Int,
        outCol: Int,
        outW: Float
    ) {
        val headRx = 54f
        val headRy = 60f
        val resolvedHair = resolveHairStyle(rig)

        // Back hair layer for long / braid / ponytail
        when (resolvedHair) {
            HairStyle.LONG -> {
                drawRR(canvas, -60f, -34f, 120f, 108f, 36f, hairCol, outCol, outW)
            }
            HairStyle.BRAID -> {
                drawRR(canvas, -58f, -32f, 116f, 68f, 30f, hairCol, outCol, outW)
                // Side braid + bow
                drawEll(canvas, -42f, 48f, 11f, 20f, hairCol, outCol, 2.2f)
                drawEll(canvas, -44f, 76f, 9f, 16f, hairCol, outCol, 2.2f)
                drawCirc(canvas, -44f, 94f, 7f, secondary, outCol, 2f)
            }
            HairStyle.PONYTAIL -> {
                drawEll(canvas, -58f, -12f, 18f, 36f, hairCol, outCol, 2.4f, rotDeg = 18f)
                drawCirc(canvas, -46f, -30f, 8f, secondary, outCol, 2f)
            }
            HairStyle.BUN -> {
                drawCirc(canvas, -36f, -54f, 22f, hairCol, outCol, 2.4f)
            }
            else -> Unit
        }

        // Ears
        drawEll(canvas, -headRx + 2f, 4f, 9f, 14f, shadeColor(skin, -0.06f), outCol, 2.2f)
        drawEll(canvas, headRx - 2f, 4f, 9f, 14f, shadeColor(skin, -0.06f), outCol, 2.2f)

        // Cranium
        drawEll(canvas, 0f, 0f, headRx, headRy, skin, outCol, outW)

        // Forehead / Top Hair
        when (resolvedHair) {
            HairStyle.BALD -> {
                drawEll(canvas, 18f, -38f, 14f, 6f, Color.argb(95, 255, 255, 255), rotDeg = -18f)
            }
            HairStyle.CAP -> {
                drawEll(canvas, 0f, -34f, headRx + 2f, 28f, secondary, outCol, outW)
                drawRR(canvas, -6f, -24f, 76f, 13f, 6f, shadeColor(secondary, -0.14f), outCol, 2.4f)
            }
            HairStyle.SPIKY -> {
                val spikes = floatArrayOf(
                    -54f, -20f, -58f, -52f, -30f, -66f, -10f, -58f, 6f, -72f, 26f, -58f, 48f, -62f, 54f, -22f,
                    22f, -38f, -16f, -36f
                )
                drawPoly(canvas, spikes, hairCol, outCol, outW)
            }
            HairStyle.CURLY -> {
                for (cx in -42..42 step 20) {
                    drawCirc(canvas, cx.toFloat(), -48f + abs(cx) * 0.14f, 16f, hairCol, outCol, 2.2f)
                }
            }
            HairStyle.LONG, HairStyle.BRAID, HairStyle.PONYTAIL, HairStyle.BUN -> {
                drawEll(canvas, -14f, -44f, 40f, 22f, hairCol, outCol, 2.4f, rotDeg = -12f)
                drawEll(canvas, 20f, -44f, 34f, 20f, hairCol, outCol, 2.4f, rotDeg = 14f)
            }
            HairStyle.SIDE, HairStyle.SHORT, HairStyle.AUTO -> {
                val hairTop = Path().apply {
                    moveTo(-headRx, -16f)
                    quadTo(-headRx + 4f, -68f, 0f, -68f)
                    quadTo(headRx - 4f, -68f, headRx, -18f)
                    quadTo(26f, -40f, -14f, -36f)
                    quadTo(-38f, -34f, -headRx, -16f)
                    close()
                }
                fillPaint.color = hairCol
                canvas.drawPath(hairTop, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW
                canvas.drawPath(hairTop, strokePaint)
            }
        }

        // Bindi / Blush subtle cheek warmth on happy/female characters
        if (emotion == CharacterEmotion.HAPPY || emotion == CharacterEmotion.EMOTIONAL || rig.isFemale) {
            drawEll(canvas, -28f, 18f, 10f, 5.5f, Color.argb(65, 244, 63, 94))
            drawEll(canvas, 28f, 18f, 10f, 5.5f, Color.argb(65, 244, 63, 94))
        }

        // Eyes & Blink
        val blinkPhase = ((t + (rig.id.hashCode() and 7) * 0.45f) % 3.6f)
        val isBlinking = action == CharacterAction.SLEEP || blinkPhase > 3.44f
        val eyeY = -4f
        val eyeLx = -19f
        val eyeRx = 19f
        if (isBlinking) {
            drawLine(canvas, eyeLx - 9f, eyeY, eyeLx + 9f, eyeY + 2f, outCol, 3.2f)
            drawLine(canvas, eyeRx - 9f, eyeY + 2f, eyeRx + 9f, eyeY, outCol, 3.2f)
        } else {
            val eyeH = when (emotion) {
                CharacterEmotion.SURPRISE, CharacterEmotion.FEAR -> 14f
                CharacterEmotion.SAD, CharacterEmotion.WORRIED -> 9f
                else -> 11.5f
            }
            drawEll(canvas, eyeLx, eyeY, 9.5f, eyeH, Color.WHITE, outCol, 2.2f)
            drawEll(canvas, eyeRx, eyeY, 9.5f, eyeH, Color.WHITE, outCol, 2.2f)
            val lookX = sin(t * 0.9f) * 1.8f
            drawCirc(canvas, eyeLx + 1.5f + lookX, eyeY, 5.5f, Color.rgb(17, 24, 39))
            drawCirc(canvas, eyeRx + 1.5f + lookX, eyeY, 5.5f, Color.rgb(17, 24, 39))
            // Eye catchlights
            drawCirc(canvas, eyeLx + 3.2f + lookX, eyeY - 2f, 2.1f, Color.WHITE)
            drawCirc(canvas, eyeRx + 3.2f + lookX, eyeY - 2f, 2.1f, Color.WHITE)
        }

        // Eyebrows
        val browTilt = when (emotion) {
            CharacterEmotion.ANGRY -> 7f
            CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL -> -6f
            CharacterEmotion.SURPRISE, CharacterEmotion.EXCITED -> -4f
            else -> 0f
        }
        val browLift = if (emotion == CharacterEmotion.SURPRISE) -6f else 0f
        drawLine(canvas, eyeLx - 11f, eyeY - 17f - browTilt + browLift, eyeLx + 10f, eyeY - 19f + browTilt + browLift, outCol, 3.4f)
        drawLine(canvas, eyeRx - 10f, eyeY - 19f + browTilt + browLift, eyeRx + 11f, eyeY - 17f - browTilt + browLift, outCol, 3.4f)

        // Nose
        drawLine(canvas, 2f, 2f, 6f, 13f, shadeColor(skin, -0.18f), 2.4f)
        drawLine(canvas, 6f, 13f, -1f, 15f, shadeColor(skin, -0.18f), 2.4f)

        // Glasses
        if (rig.hasGlasses) {
            val frameCol = Color.rgb(30, 41, 59)
            drawRR(canvas, eyeLx - 14f, eyeY - 12f, 28f, 22f, 6f, Color.argb(40, 186, 230, 253), frameCol, 2.8f)
            drawRR(canvas, eyeRx - 14f, eyeY - 12f, 28f, 22f, 6f, Color.argb(40, 186, 230, 253), frameCol, 2.8f)
            drawLine(canvas, eyeLx + 14f, eyeY - 2f, eyeRx - 14f, eyeY - 2f, frameCol, 2.6f)
        }

        // Tears when crying or deeply emotional
        if (action == CharacterAction.CRY || emotion == CharacterEmotion.SAD) {
            val tearDrop = (t * 28f) % 24f
            drawCirc(canvas, eyeLx - 2f, eyeY + 12f + tearDrop, 3.5f, Color.rgb(96, 165, 250))
            drawCirc(canvas, eyeRx + 2f, eyeY + 12f + ((tearDrop + 12f) % 24f), 3.5f, Color.rgb(96, 165, 250))
        }

        // Moustache / Beard
        if (rig.hasBeard) {
            val beardPath = Path().apply {
                moveTo(-42f, 18f)
                quadTo(0f, 66f, 42f, 18f)
                quadTo(26f, 44f, 0f, 44f)
                quadTo(-26f, 44f, -42f, 18f)
                close()
            }
            fillPaint.color = hairCol
            canvas.drawPath(beardPath, fillPaint)
            strokePaint.color = outCol
            strokePaint.strokeWidth = 2.2f
            canvas.drawPath(beardPath, strokePaint)
        }
        if (rig.hasMoustache) {
            drawEll(canvas, -9f, 22f, 12f, 5f, hairCol, outCol, 1.8f, rotDeg = -10f)
            drawEll(canvas, 9f, 22f, 12f, 5f, hairCol, outCol, 1.8f, rotDeg = 10f)
        }

        // Mouth or Medical Mask
        if (rig.hasMask) {
            drawRR(canvas, -28f, 12f, 56f, 32f, 10f, Color.rgb(186, 230, 253), outCol, 2.2f)
            drawLine(canvas, -28f, 20f, -50f, 10f, Color.WHITE, 2f)
            drawLine(canvas, 28f, 20f, 50f, 10f, Color.WHITE, 2f)
        } else {
            drawMouth(canvas, t, isSpeaking, audioAmp, emotion, action, outCol)
        }
    }

    private fun resolveHairStyle(rig: CharacterRig): HairStyle {
        if (rig.hasCap) return HairStyle.CAP
        if (rig.hairStyle != HairStyle.AUTO) return rig.hairStyle
        return when {
            rig.isElder && !rig.isFemale -> HairStyle.SHORT
            rig.isElder && rig.isFemale -> HairStyle.BUN
            rig.isFemale && rig.isChild -> HairStyle.BRAID
            rig.isFemale -> HairStyle.LONG
            else -> HairStyle.SIDE
        }
    }

    private fun drawMouth(
        canvas: Canvas,
        t: Float,
        isSpeaking: Boolean,
        audioAmp: Float,
        emotion: CharacterEmotion,
        action: CharacterAction,
        outCol: Int
    ) {
        val mouthY = 30f
        val env = when {
            audioAmp >= 0f && isSpeaking -> audioAmp.coerceIn(0.15f, 1f)
            isSpeaking -> abs(sin(t * 14.5f) * 0.65f + sin(t * 23f) * 0.35f).coerceIn(0.12f, 1f)
            action == CharacterAction.LAUGH -> abs(sin(t * 12f)).coerceIn(0.4f, 1f)
            else -> 0f
        }

        if (env > 0.16f) {
            val openH = 5f + env * 11f
            val openW = 12f + env * 6f
            drawEll(canvas, 0f, mouthY, openW, openH, Color.rgb(127, 29, 29), outCol, 2.2f)
            // Teeth top
            drawRR(canvas, -openW * 0.65f, mouthY - openH + 1f, openW * 1.3f, 4.5f, 2f, Color.WHITE)
            // Tongue bottom
            drawEll(canvas, 0f, mouthY + openH * 0.48f, openW * 0.55f, openH * 0.38f, Color.rgb(244, 114, 182))
        } else {
            val path = Path()
            when (emotion) {
                CharacterEmotion.HAPPY, CharacterEmotion.EXCITED -> {
                    path.moveTo(-14f, mouthY - 2f)
                    path.quadTo(0f, mouthY + 11f, 14f, mouthY - 2f)
                }
                CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL, CharacterEmotion.ANGRY -> {
                    path.moveTo(-12f, mouthY + 5f)
                    path.quadTo(0f, mouthY - 5f, 12f, mouthY + 5f)
                }
                CharacterEmotion.SURPRISE, CharacterEmotion.FEAR -> {
                    drawEll(canvas, 0f, mouthY + 1f, 7f, 8f, Color.rgb(127, 29, 29), outCol, 2.2f)
                    return
                }
                CharacterEmotion.NORMAL -> {
                    path.moveTo(-11f, mouthY)
                    path.quadTo(0f, mouthY + 3f, 11f, mouthY)
                }
            }
            strokePaint.color = outCol
            strokePaint.strokeWidth = 3f
            canvas.drawPath(path, strokePaint)
        }
    }
}
