package com.example.engine.render

import com.example.model.ActorSpec
import com.example.model.CharacterAction
import com.example.model.CharacterEmotion
import com.example.model.DanceStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure-Kotlin, JVM-testable 2D skeletal rigging, analytical 2-bone IK, shortest-angle interpolation,
 * distance-synced locomotion, and hierarchical forward-kinematics solver.
 *
 * Coordinate convention (character-local rig space, before stage flip & scale):
 *  - Origin (0, 0) is on the ground plane directly beneath the character root.
 *  - +X points forward (character facing right; mirrored via canvas.scale(-s, s) when facingLeft).
 *  - +Y points DOWN toward the ground; -Y points UP toward the sky.
 *  - Limb angles follow the vertical-down convention: 0 rad = straight down (0, +1),
 *    +angle swings FORWARD (+X), -angle swings BACKWARD (-X).
 */
object SkeletalRig2D {

    data class Vec2(val x: Float, val y: Float) {
        operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
        operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
        fun length(): Float = hypot(x.toDouble(), y.toDouble()).toFloat()
    }

    /**
     * Deterministic frame timestamp: always frameIndex / fps (never wall-clock time).
     */
    fun frameTimeSec(frameIndex: Int, fps: Int): Float {
        if (fps <= 0) return 0f
        return (frameIndex.coerceAtLeast(0).toFloat() / fps.toFloat())
    }

    fun sanitizeTime(timeSec: Float): Float =
        if (!timeSec.isFinite()) 0f else timeSec.coerceAtLeast(0f)

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun clamp01(t: Float): Float = t.coerceIn(0f, 1f)

    fun smoothStep(t: Float): Float {
        val u = clamp01(t)
        return u * u * (3f - 2f * u)
    }

    fun easeInOutCubic(t: Float): Float {
        val u = clamp01(t)
        return if (u < 0.5f) 4f * u * u * u else 1f - ((-2f * u + 2f) * (-2f * u + 2f) * (-2f * u + 2f)) / 2f
    }

    /** Wrap any angle in radians into (-PI, PI]. */
    fun normalizeAngleRad(angleRad: Float): Float {
        if (!angleRad.isFinite()) return 0f
        var a = angleRad % (2f * PI.toFloat())
        if (a <= -PI.toFloat()) a += 2f * PI.toFloat()
        if (a > PI.toFloat()) a -= 2f * PI.toFloat()
        return a
    }

    /** Interpolate along the shortest angular arc so limbs never spin 350 degrees across +-PI. */
    fun lerpAngle(fromRad: Float, toRad: Float, t: Float): Float {
        val u = clamp01(t)
        val delta = normalizeAngleRad(toRad - fromRad)
        return fromRad + delta * u
    }

    /**
     * Result of an analytical law-of-cosines 2-bone IK solve.
     * Exact bone lengths are preserved so limbs can NEVER detach or stretch unnaturally.
     */
    data class TwoBoneIkResult(
        val root: Vec2,
        val mid: Vec2,
        val end: Vec2,
        val upperAngleRad: Float,
        val lowerLocalAngleRad: Float,
        val clampedReach: Boolean
    )

    /**
     * Analytical 2-bone IK solver with anatomical joint-limit clamping.
     *
     * @param root Starting joint (hip or shoulder)
     * @param target Desired effector position (ankle or hand)
     * @param upperLen Upper segment length (thigh / upper arm)
     * @param lowerLen Lower segment length (shin / forearm)
     * @param bendSign +1 bends mid-joint toward +X relative to root->target chord (used for KNEES so knees bend forward and shins bend backward!);
     *                 -1 bends mid-joint toward -X relative to root->target chord (used for ELBOWS so elbows bend backward and forearms bend forward!).
     * @param minLocalBendRad Minimum magnitude of lower-joint bend (e.g. 0.02 rad prevents hyperextension lock).
     * @param maxLocalBendRad Maximum magnitude of lower-joint bend (e.g. 2.25 rad prevents impossible folding).
     */
    fun solveTwoBoneIK(
        root: Vec2,
        target: Vec2,
        upperLen: Float,
        lowerLen: Float,
        bendSign: Int = 1,
        minLocalBendRad: Float = 0.0f,
        maxLocalBendRad: Float = 2.40f
    ): TwoBoneIkResult {
        val l1 = upperLen.coerceAtLeast(1f)
        val l2 = lowerLen.coerceAtLeast(1f)
        val dx = target.x - root.x
        val dy = target.y - root.y
        val rawDist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        // Clamp strictly inside reachable annulus so acos never produces NaN and bones keep exact lengths
        val minReach = (abs(l1 - l2) + 0.5f).coerceAtLeast(1f)
        val maxReach = (l1 + l2 - 0.15f).coerceAtLeast(minReach)
        val dist = rawDist.coerceIn(minReach, maxReach)
        val clamped = rawDist < minReach - 0.01f || rawDist > maxReach + 0.01f

        val dirX: Float
        val dirY: Float
        if (rawDist > 0.001f) {
            dirX = dx / rawDist
            dirY = dy / rawDist
        } else {
            dirX = 0f
            dirY = 1f
        }

        // Base angle in vertical-down frame: 0 = (0, +1), +PI/2 = (+1, 0)
        val baseAngle = atan2(dirX.toDouble(), dirY.toDouble()).toFloat()

        val cosAlpha = ((l1 * l1 + dist * dist - l2 * l2) / (2f * l1 * dist)).toDouble().coerceIn(-1.0, 1.0)
        val alpha = acos(cosAlpha).toFloat()

        val cosBeta = ((l1 * l1 + l2 * l2 - dist * dist) / (2f * l1 * l2)).toDouble().coerceIn(-1.0, 1.0)
        // Interior angle at mid joint; exterior bend magnitude = PI - beta
        val interiorBendMag = (PI.toFloat() - acos(cosBeta).toFloat()).coerceIn(minLocalBendRad, maxLocalBendRad)

        val sign = if (bendSign >= 0) 1f else -1f
        // For knee (sign = +1): thigh tilts forward (+alpha), shin bends backward (-interiorBendMag)
        // For elbow (sign = -1): upper arm tilts backward (-alpha), forearm bends forward (+interiorBendMag)
        val upperAngle = baseAngle + sign * alpha
        val lowerLocal = -sign * interiorBendMag

        // Reconstruct mid and end purely via FK from solved angles so bone lengths are ALWAYS exact!
        val mid = Vec2(
            root.x + sin(upperAngle) * l1,
            root.y + cos(upperAngle) * l1
        )
        val lowerWorldAngle = upperAngle + lowerLocal
        val end = Vec2(
            mid.x + sin(lowerWorldAngle) * l2,
            mid.y + cos(lowerWorldAngle) * l2
        )

        return TwoBoneIkResult(
            root = root,
            mid = mid,
            end = end,
            upperAngleRad = upperAngle,
            lowerLocalAngleRad = lowerLocal,
            clampedReach = clamped
        )
    }

    /**
     * Exact FK joint position using vertical-down angle convention.
     */
    fun fkJoint(parent: Vec2, worldAngleRad: Float, len: Float): Vec2 =
        Vec2(parent.x + sin(worldAngleRad) * len, parent.y + cos(worldAngleRad) * len)

    /**
     * Distance-synced foot target output for walk & run cycles.
     * In stance phase, the foot slides backward in rig-local X at EXACTLY the travel rate
     * so its world-space position stays LOCKED on the ground (zero foot sliding!).
     */
    data class WalkCycleTargets(
        val footL: Vec2,
        val footR: Vec2,
        val footPitchL: Float,
        val footPitchR: Float,
        val phaseRad: Float,
        val hipBob: Float,
        val airLift: Float,
        val spineLean: Float,
        val armSwingL: Float,
        val armSwingR: Float,
        val elbowL: Float,
        val elbowR: Float
    )

    /**
     * Computes foot targets locked to travelled distance.
     *
     * @param distanceRigUnits Total horizontal distance travelled along the ground plane (in rig units).
     * @param strideLength One full step length (half-cycle = stance contact distance) in rig units.
     * @param isRun Whether to use running flight phase + higher knee drive.
     */
    fun computeDistanceSyncedWalkTargets(
        distanceRigUnits: Float,
        strideLength: Float = 56f,
        isRun: Boolean = false
    ): WalkCycleTargets {
        val safeStride = strideLength.coerceAtLeast(16f)
        // One full gait cycle = 2 steps (left stance + right stance)
        val cycleFrac = ((distanceRigUnits / (safeStride * 2f)) % 1f + 1f) % 1f
        val phaseRad = cycleFrac * 2f * PI.toFloat()

        fun legTarget(uRaw: Float): Triple<Float, Float, Float> {
            val u = (uRaw % 1f + 1f) % 1f
            val stanceFrac = if (isRun) 0.36f else 0.54f
            val liftH = if (isRun) 48f else 24f
            // Full cycle travels 2 * safeStride; during stanceFrac of the cycle the body moves
            // (2 * safeStride * stanceFrac). Sweeping the foot +/- (safeStride * stanceFrac)
            // locks its world-space speed to EXACTLY 1.0x ground speed (zero foot sliding!).
            val halfSpan = safeStride * stanceFrac
            return if (u < stanceFrac) {
                // STANCE: foot moves LINEARLY from +halfSpan to -halfSpan at exact ground speed (zero slip!)
                val p = u / stanceFrac
                val fx = lerp(halfSpan, -halfSpan, p)
                val fy = 0f
                // Subtle heel-strike (+pitch) to mid-stance (0) to toe-off (-pitch)
                val pitch = when {
                    p < 0.22f -> lerp(0.22f, 0f, p / 0.22f)
                    p > 0.72f -> lerp(0f, -0.32f, (p - 0.72f) / 0.28f)
                    else -> 0f
                }
                Triple(fx, fy, pitch)
            } else {
                // SWING: smooth cubic forward arc with lifted foot
                val p = (u - stanceFrac) / (1f - stanceFrac)
                val fx = lerp(-halfSpan, halfSpan, smoothStep(p))
                val fy = -sin(p * PI.toFloat()) * liftH
                val pitch = sin(p * PI.toFloat() - 0.35f) * 0.28f
                Triple(fx, fy, pitch)
            }
        }

        val (lx, ly, lPitch) = legTarget(cycleFrac)
        val (rx, ry, rPitch) = legTarget(cycleFrac + 0.5f)

        val bobWave = abs(sin(phaseRad))
        val hipBob = if (isRun) -bobWave * 11.5f else -bobWave * 5.0f
        val airLift = if (isRun) {
            // Double-float moments when neither foot is in stance
            val inFlightL = cycleFrac >= 0.36f && cycleFrac < 0.50f
            val inFlightR = cycleFrac >= 0.86f
            if (inFlightL || inFlightR) 16.5f * sin(((if (inFlightL) cycleFrac - 0.36f else cycleFrac - 0.86f) / 0.14f) * PI.toFloat()) else 0f
        } else 0f

        val sw = cos(phaseRad)
        val armAmp = if (isRun) 1.05f else 0.48f
        val spineLean = if (isRun) 0.22f + abs(sin(phaseRad)) * 0.04f else 0.065f + abs(sin(phaseRad)) * 0.018f

        return WalkCycleTargets(
            footL = Vec2(lx, ly),
            footR = Vec2(rx, ry),
            footPitchL = lPitch,
            footPitchR = rPitch,
            phaseRad = phaseRad,
            hipBob = hipBob,
            airLift = airLift,
            spineLean = spineLean,
            armSwingL = -sw * armAmp,
            armSwingR = sw * armAmp,
            elbowL = if (isRun) 1.24f + max(0f, -sw) * 0.32f else 0.28f + max(0f, -sw) * 0.28f,
            elbowR = if (isRun) 1.24f + max(0f, sw) * 0.32f else 0.28f + max(0f, sw) * 0.28f
        )
    }

    /**
     * Unified animated pose parameters interpolated smoothly across action changes & scene cuts.
     */
    data class RigPose(
        val legLUpper: Float = 0.04f,
        val legLLower: Float = -0.02f,
        val legRUpper: Float = -0.04f,
        val legRLower: Float = -0.02f,
        val armLUpper: Float = 0.10f,
        val armLLower: Float = 0.22f,
        val armRUpper: Float = 0.07f,
        val armRLower: Float = 0.20f,
        val bob: Float = 0f,
        val lean: Float = 0f,
        val headTilt: Float = 0f,
        val hipShiftY: Float = 0f,
        val airLift: Float = 0f,
        val shoulderDrop: Float = 0f,
        val footPitchL: Float = 0f,
        val footPitchR: Float = 0f,
        val useLegIk: Boolean = false,
        val ikTargetL: Vec2 = Vec2(-12f, -15f),
        val ikTargetR: Vec2 = Vec2(12f, -15f),
        val holdPhone: Boolean = false,
        val holdNotebook: Boolean = false,
        val holdPlate: Boolean = false,
        val holdCup: Boolean = false,
        val holdCrate: Boolean = false,
        val holdCash: Boolean = false,
        val holdGift: Boolean = false,
        val sitChair: Boolean = false,
        val fightStrike: Int = -1
    )

    /**
     * Smoothly blends two RigPoses using shortest-angle interpolation on every joint rotation
     * and linear interpolation on IK targets, bob, lean, and air lift.
     */
    fun blendRigPose(from: RigPose, to: RigPose, rawT: Float): RigPose {
        val t = easeInOutCubic(rawT)
        if (t <= 0.001f) return from
        if (t >= 0.999f) return to
        return to.copy(
            legLUpper = lerpAngle(from.legLUpper, to.legLUpper, t),
            legLLower = lerpAngle(from.legLLower, to.legLLower, t),
            legRUpper = lerpAngle(from.legRUpper, to.legRUpper, t),
            legRLower = lerpAngle(from.legRLower, to.legRLower, t),
            armLUpper = lerpAngle(from.armLUpper, to.armLUpper, t),
            armLLower = lerpAngle(from.armLLower, to.armLLower, t),
            armRUpper = lerpAngle(from.armRUpper, to.armRUpper, t),
            armRLower = lerpAngle(from.armRLower, to.armRLower, t),
            bob = lerp(from.bob, to.bob, t),
            lean = lerpAngle(from.lean, to.lean, t),
            headTilt = lerpAngle(from.headTilt, to.headTilt, t),
            hipShiftY = lerp(from.hipShiftY, to.hipShiftY, t),
            airLift = lerp(from.airLift, to.airLift, t),
            shoulderDrop = lerp(from.shoulderDrop, to.shoulderDrop, t),
            footPitchL = lerpAngle(from.footPitchL, to.footPitchL, t),
            footPitchR = lerpAngle(from.footPitchR, to.footPitchR, t),
            ikTargetL = Vec2(lerp(from.ikTargetL.x, to.ikTargetL.x, t), lerp(from.ikTargetL.y, to.ikTargetL.y, t)),
            ikTargetR = Vec2(lerp(from.ikTargetR.x, to.ikTargetR.x, t), lerp(from.ikTargetR.y, to.ikTargetR.y, t)),
            // Prefer IK smoothly if either side uses IK
            useLegIk = from.useLegIk || to.useLegIk
        )
    }

    /**
     * Smoothly interpolates actor transform (position, scale, facing flip) between previous scene
     * and current scene to eliminate teleporting/jumping across scene boundaries.
     */
    data class InterpolatedActor(
        val x: Float,
        val y: Float,
        val scale: Float,
        val facingLeft: Boolean,
        val action: CharacterAction,
        val emotion: CharacterEmotion,
        val distanceTravelledNormalized: Float
    )

    fun interpolateActorState(
        prevActor: ActorSpec?,
        currActor: ActorSpec,
        localT: Float,
        transitionWindowSec: Float = 0.45f
    ): InterpolatedActor {
        if (prevActor == null || transitionWindowSec <= 0.01f) {
            return InterpolatedActor(
                x = currActor.x,
                y = currActor.y,
                scale = currActor.scale,
                facingLeft = currActor.facingLeft,
                action = currActor.action,
                emotion = currActor.emotion,
                distanceTravelledNormalized = 0f
            )
        }
        val u = easeInOutCubic((localT / transitionWindowSec).coerceIn(0f, 1f))
        val ix = lerp(prevActor.x, currActor.x, u)
        val iy = lerp(prevActor.y, currActor.y, u)
        val iscale = lerp(prevActor.scale, currActor.scale, u)
        val travelNorm = abs(ix - prevActor.x)
        // Flip facing direction cleanly at midpoint so character doesn't strobe
        val facing = if (u < 0.5f) prevActor.facingLeft else currActor.facingLeft
        return InterpolatedActor(
            x = ix,
            y = iy,
            scale = iscale,
            facingLeft = facing,
            action = currActor.action,
            emotion = currActor.emotion,
            distanceTravelledNormalized = travelNorm
        )
    }

    /**
     * Fully solved hierarchical skeleton positions in rig-local coordinates.
     * Used by BOTH CharacterRenderer drawing AND debug bone/joint/IK overlay drawing.
     */
    data class Skeleton2D(
        val hipCenter: Vec2,
        val hipL: Vec2,
        val hipR: Vec2,
        val kneeL: Vec2,
        val kneeR: Vec2,
        val ankleL: Vec2,
        val ankleR: Vec2,
        val spineMid: Vec2,
        val shoulderCenter: Vec2,
        val shoulderL: Vec2,
        val shoulderR: Vec2,
        val elbowL: Vec2,
        val elbowR: Vec2,
        val handL: Vec2,
        val handR: Vec2,
        val neck: Vec2,
        val headCenter: Vec2,
        val ikTargetL: Vec2?,
        val ikTargetR: Vec2?,
        val plantedL: Boolean,
        val plantedR: Boolean,
        val footPitchL: Float,
        val footPitchR: Float,
        val legUpperL: Float,
        val legUpperR: Float,
        val legLowerL: Float,
        val legLowerR: Float,
        val groundYLocal: Float = 0f
    )

    /**
     * Solves the complete parent-child skeletal hierarchy:
     * Root -> Pelvis/Hip -> Legs (2-bone IK with knee bend limits when walking/running/standing)
     * Root -> Pelvis/Hip -> Spine Lean -> Chest/Shoulders -> Neck -> Head
     * Chest/Shoulders -> Shoulder -> Upper Arm -> Elbow -> Forearm -> Hand
     *
     * Every child joint is computed strictly from its parent transform, making limb detachment
     * mathematically impossible.
     */
    fun solveSkeleton(
        pose: RigPose,
        build: Float,
        isChild: Boolean
    ): Skeleton2D {
        val thighLen = if (isChild) 78f else 96f
        val shinLen = if (isChild) 72f else 94f
        val torsoH = if (isChild) 90f else 112f
        val upperArmLen = if (isChild) 54f else 66f
        val lowerArmLen = if (isChild) 50f else 60f
        val shoeSoleOffset = 15f
        val baseHipY = if (isChild) -162f else -205f
        val hipHalfW = 15f * build
        val shHalfW = 31f * build

        // First resolve pelvis & leg joints
        val legHipL: Vec2
        val legHipR: Vec2
        val knL: Vec2
        val knR: Vec2
        val ankL: Vec2
        val ankR: Vec2
        val hipCenterY: Float
        val legUpL: Float
        val legLowL: Float
        val legUpR: Float
        val legLowR: Float
        var ikOutL: Vec2? = null
        var ikOutR: Vec2? = null

        if (pose.useLegIk) {
            // Position pelvis cleanly above ground, lowered subtly for stride reach
            val strideHalf = abs(pose.ikTargetL.x - pose.ikTargetR.x) * 0.5f
            val legReach = (thighLen + shinLen) - 4f
            val minSafeHipDrop = (strideHalf * strideHalf) / (2f * legReach)
            hipCenterY = (baseHipY + minSafeHipDrop * 0.9f + pose.hipShiftY + pose.bob * 0.45f - pose.airLift)
                .coerceAtMost(-70f)
            legHipL = Vec2(-hipHalfW, hipCenterY)
            legHipR = Vec2(hipHalfW, hipCenterY)

            // bendSign = +1 forces knees to bend FORWARD (+X), shins backward (-X) — NEVER backwards!
            val targetL = Vec2(pose.ikTargetL.x, pose.ikTargetL.y - shoeSoleOffset - pose.airLift)
            val targetR = Vec2(pose.ikTargetR.x, pose.ikTargetR.y - shoeSoleOffset - pose.airLift)
            val ikL = solveTwoBoneIK(legHipL, targetL, thighLen, shinLen, bendSign = 1, minLocalBendRad = 0.03f, maxLocalBendRad = 2.15f)
            val ikR = solveTwoBoneIK(legHipR, targetR, thighLen, shinLen, bendSign = 1, minLocalBendRad = 0.03f, maxLocalBendRad = 2.15f)

            knL = ikL.mid
            ankL = ikL.end
            knR = ikR.mid
            ankR = ikR.end
            legUpL = ikL.upperAngleRad
            legLowL = ikL.lowerLocalAngleRad
            legUpR = ikR.upperAngleRad
            legLowR = ikR.lowerLocalAngleRad
            ikOutL = targetL
            ikOutR = targetR
        } else {
            // FK legs grounded so lowest shoe sole touches y = 0 (minus airLift)
            val tmpHipL = Vec2(-hipHalfW, baseHipY)
            val tmpHipR = Vec2(hipHalfW, baseHipY)
            val tmpKnL = fkJoint(tmpHipL, pose.legLUpper, thighLen)
            val tmpAnkL = fkJoint(tmpKnL, pose.legLUpper + pose.legLLower, shinLen)
            val tmpKnR = fkJoint(tmpHipR, pose.legRUpper, thighLen)
            val tmpAnkR = fkJoint(tmpKnR, pose.legRUpper + pose.legRLower, shinLen)
            val lowestFoot = max(tmpAnkL.y, tmpAnkR.y) + shoeSoleOffset
            val gShift = if (pose.airLift > 0.5f) (-lowestFoot - pose.airLift) else (-lowestFoot)
            val rootShiftY = if (pose.airLift > 0.5f) gShift + pose.bob else gShift

            hipCenterY = baseHipY + rootShiftY
            legHipL = Vec2(-hipHalfW, hipCenterY)
            legHipR = Vec2(hipHalfW, hipCenterY)
            knL = fkJoint(legHipL, pose.legLUpper, thighLen)
            ankL = fkJoint(knL, pose.legLUpper + pose.legLLower, shinLen)
            knR = fkJoint(legHipR, pose.legRUpper, thighLen)
            ankR = fkJoint(knR, pose.legRUpper + pose.legRLower, shinLen)
            legUpL = pose.legLUpper
            legLowL = pose.legLLower
            legUpR = pose.legRUpper
            legLowR = pose.legRLower
        }

        val lowestAnkY = max(ankL.y, ankR.y)
        val grounded = pose.airLift <= 0.5f
        val plantedL = grounded && (lowestAnkY - ankL.y) < 5.5f
        val plantedR = grounded && (lowestAnkY - ankR.y) < 5.5f

        // Hierarchical upper-body FK rotated around hipCenter by pose.lean
        val hipCenter = Vec2(0f, hipCenterY)
        val cosLean = cos(pose.lean)
        val sinLean = sin(pose.lean)
        fun rotateAboutHip(localX: Float, localY: Float): Vec2 = Vec2(
            hipCenter.x + localX * cosLean - localY * sinLean,
            hipCenter.y + localX * sinLean + localY * cosLean
        )

        val breathY = if (grounded && !pose.useLegIk) pose.bob.coerceIn(-7f, 5f) else pose.bob * 0.35f
        val shLocalY = -torsoH + breathY + pose.shoulderDrop
        val spineMid = rotateAboutHip(0f, shLocalY * 0.5f)
        val shoulderCenter = rotateAboutHip(0f, shLocalY)
        val shoulderL = rotateAboutHip(-shHalfW, shLocalY)
        val shoulderR = rotateAboutHip(shHalfW, shLocalY)

        // Arms inherit spine lean!
        val armLWorldUpper = pose.lean + pose.armLUpper
        val armLWorldLower = armLWorldUpper + pose.armLLower
        val elbowL = fkJoint(shoulderL, armLWorldUpper, upperArmLen)
        val handL = fkJoint(elbowL, armLWorldLower, lowerArmLen)

        val armRWorldUpper = pose.lean + pose.armRUpper
        val armRWorldLower = armRWorldUpper + pose.armRLower
        val elbowR = fkJoint(shoulderR, armRWorldUpper, upperArmLen)
        val handR = fkJoint(elbowR, armRWorldLower, lowerArmLen)

        val neck = rotateAboutHip(0f, shLocalY - 14f)
        val headCenter = rotateAboutHip(0f, shLocalY - 64f)

        return Skeleton2D(
            hipCenter = hipCenter,
            hipL = legHipL,
            hipR = legHipR,
            kneeL = knL,
            kneeR = knR,
            ankleL = ankL,
            ankleR = ankR,
            spineMid = spineMid,
            shoulderCenter = shoulderCenter,
            shoulderL = shoulderL,
            shoulderR = shoulderR,
            elbowL = elbowL,
            elbowR = elbowR,
            handL = handL,
            handR = handR,
            neck = neck,
            headCenter = headCenter,
            ikTargetL = ikOutL,
            ikTargetR = ikOutR,
            plantedL = plantedL,
            plantedR = plantedR,
            footPitchL = pose.footPitchL,
            footPitchR = pose.footPitchR,
            legUpperL = legUpL,
            legUpperR = legUpR,
            legLowerL = legLowL,
            legLowerR = legLowR,
            groundYLocal = 0f
        )
    }

    /**
     * Resolves an action pose with optional distance-synced walk/run IK.
     */
    fun computeActionPose(
        action: CharacterAction,
        emotion: CharacterEmotion,
        timeSec: Float,
        isSpeaking: Boolean,
        danceStyle: DanceStyle,
        seed: Int,
        travelDistanceRigUnits: Float = Float.NaN
    ): RigPose {
        val t = sanitizeTime(timeSec)
        val br = sin(t * 2.2f + seed) * 2.2f
        val gesture = if (isSpeaking) sin(t * 6.5f) * 0.30f else 0f

        return when (action) {
            CharacterAction.DANCE -> resolveDancePose(danceStyle, t, seed)
            CharacterAction.WALK -> {
                val strideLen = 60f
                // If explicit distance travelled is provided, lock feet strictly to it;
                // otherwise advance smoothly at natural walk speed (120 rig units/sec).
                val dist = if (travelDistanceRigUnits.isFinite()) travelDistanceRigUnits else t * 120f
                val w = computeDistanceSyncedWalkTargets(dist, strideLen, isRun = false)
                RigPose(
                    useLegIk = true,
                    ikTargetL = w.footL,
                    ikTargetR = w.footR,
                    footPitchL = w.footPitchL,
                    footPitchR = w.footPitchR,
                    armLUpper = w.armSwingL + abs(gesture) * 0.22f,
                    armLLower = w.elbowL + abs(gesture) * 0.24f,
                    armRUpper = w.armSwingR + abs(gesture) * 0.22f,
                    armRLower = w.elbowR + abs(gesture) * 0.24f,
                    bob = w.hipBob,
                    lean = w.spineLean,
                    headTilt = -0.02f + sin(w.phaseRad) * 0.025f
                )
            }
            CharacterAction.RUN -> {
                val strideLen = 96f
                val dist = if (travelDistanceRigUnits.isFinite()) travelDistanceRigUnits else t * 280f
                val r = computeDistanceSyncedWalkTargets(dist, strideLen, isRun = true)
                RigPose(
                    useLegIk = true,
                    ikTargetL = r.footL,
                    ikTargetR = r.footR,
                    footPitchL = r.footPitchL,
                    footPitchR = r.footPitchR,
                    armLUpper = r.armSwingL,
                    armLLower = r.elbowL,
                    armRUpper = r.armSwingR,
                    armRLower = r.elbowR,
                    bob = r.hipBob,
                    lean = r.spineLean,
                    airLift = r.airLift,
                    headTilt = -0.09f + sin(r.phaseRad) * 0.03f
                )
            }
            CharacterAction.JUMP -> {
                val jf = abs(sin(t * 5.2f))
                RigPose(
                    legLUpper = 0.22f * jf, legLLower = -0.42f * jf - 0.04f,
                    legRUpper = -0.10f * jf, legRLower = -0.36f * jf - 0.04f,
                    armLUpper = 1.95f * jf + 0.22f, armLLower = 0.28f,
                    armRUpper = 1.75f * jf + 0.18f, armRLower = 0.32f,
                    bob = -jf * 6f, airLift = jf * 44f
                )
            }
            CharacterAction.SIT -> RigPose(
                legLUpper = 1.48f, legLLower = -1.45f,
                legRUpper = 1.42f, legRLower = -1.42f,
                armLUpper = 0.28f, armLLower = 0.78f + abs(gesture) * 0.14f,
                armRUpper = 0.24f + abs(gesture) * 0.16f, armRLower = 0.82f + gesture * 0.22f,
                bob = br * 0.5f, sitChair = true
            )
            CharacterAction.EAT -> RigPose(
                legLUpper = 1.45f, legLLower = -1.42f,
                legRUpper = 1.40f, legRLower = -1.40f,
                armLUpper = 0.34f, armLLower = 0.90f,
                armRUpper = 0.48f + sin(t * 5.2f) * 0.12f, armRLower = 1.48f + sin(t * 5.2f) * 0.20f,
                bob = br * 0.5f, holdPlate = true, sitChair = true
            )
            CharacterAction.DRINK -> {
                val sip = sin(t * 2.8f) * 0.5f + 0.5f
                RigPose(
                    armLUpper = -0.22f, armLLower = 0.08f,
                    armRUpper = 0.44f + sip * 0.26f, armRLower = 1.18f + sip * 0.44f,
                    bob = br, headTilt = -sip * 0.08f, holdCup = true
                )
            }
            CharacterAction.WRITE -> RigPose(
                legLUpper = 1.45f, legLLower = -1.45f,
                legRUpper = 1.40f, legRLower = -1.40f,
                armLUpper = 0.38f, armLLower = 0.98f,
                armRUpper = 0.44f + sin(t * 8f) * 0.05f, armRLower = 1.06f + cos(t * 9f) * 0.07f,
                bob = br * 0.5f, lean = 0.06f, headTilt = 0.08f, holdNotebook = true, sitChair = true
            )
            CharacterAction.LAUGH -> {
                val shk = sin(t * 14f)
                RigPose(
                    legLUpper = 0.06f, legLLower = -0.02f,
                    legRUpper = -0.06f, legRLower = -0.01f,
                    armLUpper = -0.24f + shk * 0.04f, armLLower = 0.36f,
                    armRUpper = 0.26f - shk * 0.04f, armRLower = 0.58f + shk * 0.10f,
                    bob = shk * 3.5f, lean = -0.05f, headTilt = -0.09f + shk * 0.03f
                )
            }
            CharacterAction.CRY -> {
                val sob = sin(t * 7f)
                RigPose(
                    legLUpper = 0.04f, legLLower = -0.02f,
                    legRUpper = -0.04f, legRLower = -0.01f,
                    // Symmetrical hands lifted up to wipe eyes/cheeks with elbows clearly outside torso
                    armLUpper = -2.18f - sob * 0.04f, armLLower = -2.30f,
                    armRUpper = 2.18f + sob * 0.04f, armRLower = 2.30f,
                    bob = abs(sob) * 2.5f, lean = 0.06f, headTilt = 0.09f
                )
            }
            CharacterAction.THINK -> RigPose(
                armLUpper = -0.20f, armLLower = 0.08f,
                armRUpper = 1.72f, armRLower = 3.05f,
                bob = br, headTilt = 0.07f
            )
            CharacterAction.POINT -> RigPose(
                armLUpper = -0.22f, armLLower = 0.08f,
                armRUpper = 0.54f + gesture * 0.08f, armRLower = 0.62f,
                bob = br, lean = 0.03f, headTilt = -0.02f
            )
            CharacterAction.WAVE -> {
                val wv = sin(t * 8.5f)
                RigPose(
                    armLUpper = -0.22f, armLLower = 0.08f,
                    armRUpper = 0.86f, armRLower = 2.02f + wv * 0.24f,
                    bob = br, headTilt = -0.05f
                )
            }
            CharacterAction.CLAP -> {
                val cl = abs(sin(t * 11f))
                RigPose(
                    armLUpper = -0.52f - cl * 0.08f, armLLower = 1.98f + cl * 0.14f,
                    armRUpper = 0.52f + cl * 0.08f, armRLower = -1.98f - cl * 0.14f,
                    bob = -cl * 3.5f
                )
            }
            CharacterAction.SHOCK -> RigPose(
                legLUpper = 0.10f, legLLower = -0.06f,
                legRUpper = -0.10f, legRLower = -0.06f,
                // Both arms lifted cleanly outward beside each side of the head
                armLUpper = -1.78f, armLLower = -1.18f,
                armRUpper = 1.78f, armRLower = 1.18f,
                bob = -5f, lean = -0.04f, headTilt = -0.05f
            )
            CharacterAction.COUNT -> {
                val fl = sin(t * 8.5f)
                RigPose(
                    armLUpper = -0.44f, armLLower = 1.70f,
                    armRUpper = 0.48f + fl * 0.10f, armRLower = -1.72f - fl * 0.12f,
                    bob = br, headTilt = 0.06f, holdCash = true
                )
            }
            CharacterAction.HIPS -> RigPose(
                legLUpper = 0.08f, legLLower = -0.02f,
                legRUpper = -0.08f, legRLower = -0.01f,
                // Confident symmetrical akimbo stance resting on left & right hips
                armLUpper = -0.78f, armLLower = 1.42f,
                armRUpper = 0.78f, armRLower = -1.42f,
                bob = br
            )
            CharacterAction.CROSSED -> RigPose(
                armLUpper = -0.48f, armLLower = 1.95f,
                armRUpper = 0.48f, armRLower = -1.95f,
                bob = br
            )
            CharacterAction.KNEEL, CharacterAction.BEG -> RigPose(
                legLUpper = 1.15f, legLLower = -2.15f,
                legRUpper = 1.15f, legRLower = -2.15f,
                armLUpper = -0.50f - sin(t * 5f) * 0.04f, armLLower = 1.92f,
                armRUpper = 0.50f + sin(t * 5f) * 0.04f, armRLower = -1.92f,
                bob = sin(t * 5f) * 3f, lean = 0.10f, headTilt = 0.10f
            )
            CharacterAction.CLIMB -> {
                val cl = sin(t * 6.5f)
                RigPose(
                    legLUpper = 0.45f + cl * 0.35f, legLLower = -0.65f - cl * 0.3f,
                    legRUpper = 0.45f - cl * 0.35f, legRLower = -0.65f + cl * 0.3f,
                    armLUpper = -1.85f + cl * 0.35f, armLLower = -0.4f,
                    armRUpper = 1.85f - cl * 0.35f, armRLower = 0.4f,
                    bob = cl * 6f, airLift = 8f
                )
            }
            CharacterAction.PRAY -> RigPose(
                // Palms pressed cleanly together at sternum with elbows out
                armLUpper = -0.58f, armLLower = 2.06f,
                armRUpper = 0.58f, armRLower = -2.06f,
                bob = br * 0.6f, headTilt = 0.08f
            )
            CharacterAction.BLESS -> RigPose(
                armLUpper = -0.28f, armLLower = 0.24f,
                armRUpper = 0.74f, armRLower = 0.62f,
                bob = br, headTilt = -0.04f
            )
            CharacterAction.HUG -> RigPose(
                armLUpper = 0.68f, armLLower = 0.62f,
                armRUpper = 0.64f, armRLower = 0.64f,
                bob = br, lean = 0.05f
            )
            CharacterAction.HANDSHAKE, CharacterAction.GIVE -> RigPose(
                armLUpper = -0.28f, armLLower = 0.24f,
                armRUpper = 0.62f + sin(t * 6.5f) * 0.05f, armRLower = 0.56f + sin(t * 6.5f) * 0.05f,
                bob = br, lean = 0.03f, holdGift = (action == CharacterAction.GIVE)
            )
            CharacterAction.CROUCH -> RigPose(
                legLUpper = 0.85f, legLLower = -1.35f,
                legRUpper = 0.85f, legRLower = -1.35f,
                armLUpper = 0.35f, armLLower = 0.45f,
                armRUpper = 0.30f, armRLower = 0.48f,
                bob = br, lean = 0.14f
            )
            CharacterAction.PHONE -> RigPose(
                armLUpper = -0.28f, armLLower = 0.24f,
                armRUpper = 0.56f, armRLower = 1.72f,
                bob = br, headTilt = 0.06f, holdPhone = true
            )
            CharacterAction.CARRY -> RigPose(
                armLUpper = 0.65f, armLLower = 0.85f,
                armRUpper = 0.62f, armRLower = 0.88f,
                bob = br, lean = -0.03f, holdCrate = true
            )
            CharacterAction.WORK -> {
                val wk = sin(t * 6.5f)
                RigPose(
                    armLUpper = 0.55f + wk * 0.26f, armLLower = 0.92f + wk * 0.18f,
                    armRUpper = 0.52f - wk * 0.26f, armRLower = 0.95f - wk * 0.18f,
                    bob = abs(wk) * 3.5f, lean = 0.06f
                )
            }
            CharacterAction.SLEEP -> RigPose(
                legLUpper = 0.02f, legLLower = -0.02f,
                legRUpper = -0.02f, legRLower = -0.02f,
                armLUpper = 0.10f, armLLower = 0.15f,
                armRUpper = -0.10f, armRLower = 0.15f,
                bob = sin(t * 1.4f) * 3.5f, headTilt = 0.24f
            )
            CharacterAction.FIGHT -> {
                val ph = ((t * 2.2f).toInt() % 4)
                val sw = sin(t * 11f)
                when (ph) {
                    0 -> RigPose(
                        legLUpper = 0.24f, legLLower = -0.22f,
                        legRUpper = -0.28f, legRLower = -0.18f,
                        armLUpper = 0.45f, armLLower = 1.10f,
                        armRUpper = 1.60f + sw * 0.2f, armRLower = 0.12f,
                        bob = -6f, lean = 0.12f, fightStrike = 0
                    )
                    1 -> RigPose(
                        legLUpper = 0.16f, legLLower = -0.22f,
                        legRUpper = -0.16f, legRLower = -0.18f,
                        armLUpper = 0.72f, armLLower = 1.50f,
                        armRUpper = 0.72f, armRLower = 1.50f,
                        bob = 4f, lean = -0.08f, fightStrike = 1
                    )
                    2 -> RigPose(
                        legLUpper = 0.12f, legLLower = -0.10f,
                        legRUpper = 1.25f + sw * 0.15f, legRLower = -0.22f,
                        armLUpper = -0.60f, armLLower = 0.80f,
                        armRUpper = 0.85f, armRLower = 0.80f,
                        bob = -10f, lean = -0.12f, airLift = 8f, fightStrike = 2
                    )
                    else -> RigPose(
                        legLUpper = 0.28f, legLLower = -0.35f,
                        legRUpper = -0.22f, legRLower = -0.28f,
                        armLUpper = 0.65f, armLLower = 1.25f,
                        armRUpper = 0.65f, armRLower = 1.25f,
                        bob = 12f, lean = 0.14f, fightStrike = 3
                    )
                }
            }
            CharacterAction.TALK -> RigPose(
                legLUpper = 0.04f, legLLower = -0.02f,
                legRUpper = -0.04f, legRLower = -0.01f,
                // Back arm hangs relaxed beside the body (never twisted behind shoulder blade)
                armLUpper = -0.22f - sin(t * 2.1f + seed) * 0.03f,
                armLLower = 0.08f + abs(gesture) * 0.06f,
                // Front arm makes gentle, natural chest-height conversational gestures
                armRUpper = 0.22f + sin(t * 3.8f + seed) * 0.07f,
                armRLower = 0.52f + sin(t * 4.4f - 0.5f) * 0.18f,
                bob = br * 0.55f - abs(gesture) * 1.2f,
                headTilt = sin(t * 3.6f) * 0.035f
            )
            CharacterAction.IDLE -> RigPose(
                legLUpper = 0.04f, legLLower = -0.02f,
                legRUpper = -0.04f, legRLower = -0.01f,
                // Relaxed natural arms hanging cleanly beside hips
                armLUpper = -0.20f - sin(t * 1.6f + seed) * 0.025f,
                armLLower = 0.06f + abs(sin(t * 1.6f + seed)) * 0.04f,
                armRUpper = 0.18f + sin(t * 1.6f + seed) * 0.025f,
                armRLower = 0.10f + abs(sin(t * 1.6f + seed)) * 0.04f,
                bob = br * 0.70f,
                headTilt = if (emotion == CharacterEmotion.SAD) 0.09f else sin(t * 1.4f + seed) * 0.02f
            )
        }
    }

    private fun resolveDancePose(style: DanceStyle, t: Float, seed: Int): RigPose {
        val bt = t * 6.8f + seed * 0.55f
        val beat = sin(bt)
        val beat2 = cos(bt * 2f)
        return when (style) {
            DanceStyle.HIPHOP -> RigPose(
                legLUpper = 0.18f + beat * 0.15f, legLLower = -0.30f + beat2 * 0.18f,
                legRUpper = -0.18f - beat * 0.15f, legRLower = -0.10f - beat2 * 0.18f,
                armLUpper = 0.65f + beat2 * 0.45f, armLLower = 1.1f + beat * 0.35f,
                armRUpper = -0.55f - beat2 * 0.45f, armRLower = 0.95f - beat * 0.35f,
                bob = abs(beat2) * -10f, lean = beat * 0.10f, headTilt = beat2 * 0.08f
            )
            DanceStyle.CLASSICAL -> RigPose(
                legLUpper = 0.25f, legLLower = -0.42f,
                legRUpper = -0.25f, legRLower = -0.15f,
                armLUpper = 1.15f + beat * 0.2f, armLLower = 0.95f + beat2 * 0.25f,
                armRUpper = -0.75f - beat * 0.25f, armRLower = 1.35f - beat2 * 0.2f,
                bob = abs(beat) * -7f, lean = sin(bt * 0.5f) * 0.08f, headTilt = beat * 0.10f
            )
            DanceStyle.FOLK -> RigPose(
                legLUpper = 0.28f * beat, legLLower = -0.25f - abs(beat) * 0.25f,
                legRUpper = -0.28f * beat, legRLower = -0.15f - abs(beat) * 0.2f,
                armLUpper = 1.65f + beat * 0.35f, armLLower = 0.55f,
                armRUpper = -1.65f + beat * 0.35f, armRLower = 0.55f,
                bob = -abs(beat) * 14f, lean = beat * 0.08f, headTilt = -beat * 0.09f, airLift = abs(beat) * 8f
            )
            DanceStyle.SALSA -> RigPose(
                legLUpper = 0.16f * beat, legLLower = -abs(0.12f * beat2),
                legRUpper = -0.22f * beat, legRLower = -abs(0.18f * beat2),
                armLUpper = 0.72f + beat2 * 0.25f, armLLower = 1.05f,
                armRUpper = -0.95f + beat * 0.25f, armRLower = 0.62f,
                bob = sin(bt * 2f) * -6f, lean = beat * 0.14f, headTilt = -beat * 0.06f
            )
            DanceStyle.BREAK -> RigPose(
                legLUpper = 0.45f + beat * 0.3f, legLLower = -0.55f + beat2 * 0.25f,
                legRUpper = -0.55f - beat * 0.2f, legRLower = -0.32f - beat2 * 0.25f,
                armLUpper = 1.35f * beat, armLLower = 0.65f * abs(beat2),
                armRUpper = -1.35f * beat, armRLower = 0.65f * abs(beat2),
                bob = -14f + beat2 * 10f, lean = beat * 0.16f, headTilt = beat * 0.12f, airLift = max(0f, beat2) * 12f
            )
            DanceStyle.ROBOT -> {
                val snap = (kotlin.math.floor(bt * 1.1f) % 4f).toInt()
                val (u, l) = when (snap) {
                    0 -> 1.2f to 1.3f
                    1 -> 0.5f to 1.1f
                    2 -> 1.5f to 0.2f
                    else -> 0.3f to 1.4f
                }
                RigPose(
                    legLUpper = 0.06f, legLLower = -0.04f,
                    legRUpper = -0.06f, legRLower = -0.04f,
                    armLUpper = u, armLLower = l,
                    armRUpper = -u, armRLower = l * 0.8f,
                    bob = if (snap % 2 == 0) -3f else 0f,
                    headTilt = if (snap == 1) 0.10f else if (snap == 3) -0.10f else 0f
                )
            }
            DanceStyle.BELLY -> RigPose(
                legLUpper = 0.10f, legLLower = -0.12f,
                legRUpper = -0.10f, legRLower = -0.12f,
                armLUpper = 1.35f + sin(bt) * 0.35f, armLLower = 0.55f + abs(cos(bt) * 0.3f),
                armRUpper = -1.35f + cos(bt) * 0.35f, armRLower = 0.55f + abs(sin(bt) * 0.3f),
                bob = sin(bt * 2f) * -6f, lean = sin(bt) * 0.12f, headTilt = sin(bt) * 0.07f
            )
            DanceStyle.FREESTYLE -> RigPose(
                legLUpper = 0.16f * beat, legLLower = -0.22f * max(0f, -beat),
                legRUpper = -0.16f * beat, legRLower = -0.22f * max(0f, beat),
                armLUpper = 0.95f + beat * 0.45f, armLLower = 0.65f + beat2 * 0.35f,
                armRUpper = -0.95f + beat * 0.45f, armRLower = 0.65f + beat2 * 0.35f,
                bob = -abs(beat) * 10f, lean = beat * 0.09f, headTilt = -beat * 0.07f, airLift = abs(beat) * 5f
            )
        }
    }
}
