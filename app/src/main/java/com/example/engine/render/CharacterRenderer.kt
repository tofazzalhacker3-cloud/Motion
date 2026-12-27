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

    // Reusable scratch paths to avoid per-frame allocations during 30/60fps rendering & MP4 export
    private val limbFillPath = Path()
    private val limbOutPath = Path()
    private val limbShadePath = Path()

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
        outlineW: Float = 2.8f,
        addHighlight: Boolean = true
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val r1 = w1 * 0.5f
        val r2 = w2 * 0.5f

        limbFillPath.reset()
        limbFillPath.moveTo(x1 + nx * r1, y1 + ny * r1)
        limbFillPath.lineTo(x2 + nx * r2, y2 + ny * r2)
        limbFillPath.lineTo(x2 - nx * r2, y2 - ny * r2)
        limbFillPath.lineTo(x1 - nx * r1, y1 - ny * r1)
        limbFillPath.close()

        // Seamless two-pass capsule: full outer border first, then clean solid interior fill
        // so knees/elbows/shoulders never show broken black notch seams.
        val outPad = outlineW * 0.55f
        limbOutPath.reset()
        limbOutPath.moveTo(x1 + nx * (r1 + outPad), y1 + ny * (r1 + outPad))
        limbOutPath.lineTo(x2 + nx * (r2 + outPad), y2 + ny * (r2 + outPad))
        limbOutPath.lineTo(x2 - nx * (r2 + outPad), y2 - ny * (r2 + outPad))
        limbOutPath.lineTo(x1 - nx * (r1 + outPad), y1 - ny * (r1 + outPad))
        limbOutPath.close()

        fillPaint.color = outColor
        canvas.drawPath(limbOutPath, fillPaint)
        canvas.drawCircle(x1, y1, r1 + outPad, fillPaint)
        canvas.drawCircle(x2, y2, r2 + outPad, fillPaint)

        fillPaint.color = fillColor
        canvas.drawPath(limbFillPath, fillPaint)
        canvas.drawCircle(x1, y1, r1, fillPaint)
        canvas.drawCircle(x2, y2, r2, fillPaint)

        // Subtle anatomical depth shading on the trailing edge of each limb
        if (addHighlight) {
            limbShadePath.reset()
            limbShadePath.moveTo(x1 - nx * r1 * 0.25f, y1 - ny * r1 * 0.25f)
            limbShadePath.lineTo(x2 - nx * r2 * 0.25f, y2 - ny * r2 * 0.25f)
            limbShadePath.lineTo(x2 - nx * r2, y2 - ny * r2)
            limbShadePath.lineTo(x1 - nx * r1, y1 - ny * r1)
            limbShadePath.close()
            fillPaint.color = Color.argb(28, 12, 18, 28)
            canvas.drawPath(limbShadePath, fillPaint)
        }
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
        artLook: ArtLook,
        prevAction: CharacterAction? = null,
        travelDistanceRigUnits: Float = Float.NaN,
        debugRig: Boolean = false
    ) {
        val safeT = SkeletalRig2D.sanitizeTime(timeSec)
        val scale = (charHeight / 430f) * rig.scaleFactor * spec.scale
        val seed = rig.id.hashCode() and 0xFF
        val dance = spec.danceStyle ?: rig.defaultDanceStyle

        val currPose = SkeletalRig2D.computeActionPose(
            action = spec.action,
            emotion = spec.emotion,
            timeSec = safeT,
            isSpeaking = isSpeaking,
            danceStyle = dance,
            seed = seed,
            travelDistanceRigUnits = travelDistanceRigUnits
        )
        // Smooth action blending across scene cuts (eliminates pose popping/snapping!)
        val pose = if (prevAction != null && prevAction != spec.action && localT < 0.42f) {
            val prevPose = SkeletalRig2D.computeActionPose(
                action = prevAction,
                emotion = spec.emotion,
                timeSec = safeT,
                isSpeaking = false,
                danceStyle = dance,
                seed = seed,
                travelDistanceRigUnits = travelDistanceRigUnits
            )
            SkeletalRig2D.blendRigPose(prevPose, currPose, localT / 0.42f)
        } else {
            currPose
        }

        val isFolk = artLook == ArtLook.BANGLA_FOLK
        val build = rig.buildFactor * (if (rig.isChild) 0.78f else 1f)
        val isFemale = rig.isFemale
        val isElder = rig.isElder
        val skin = rig.skinColor.toArgb()
        val shirt = rig.shirtColor.toArgb()
        val pants = rig.pantsColor.toArgb()
        val secondary = rig.secondaryColor.toArgb()
        val hairCol = if (isElder && rig.hairColor == androidx.compose.ui.graphics.Color(0xFF17202B)) {
            if (isFolk) BanglaFolkStyle.HAIR_GREY else Color.rgb(188, 195, 204)
        } else {
            rig.hairColor.toArgb()
        }
        val shoeCol = rig.shoeColor.toArgb()
        val outCol = if (isFolk) BanglaFolkStyle.OUTLINE else outlineColor
        val outW = when {
            isFolk -> BanglaFolkStyle.CHAR_RIG_OUTLINE_W
            artLook == ArtLook.SKETCH -> 3.4f
            else -> 2.8f
        }
        val limbShade = !isFolk

        val torsoH = when {
            isFolk && rig.isChild -> 76f
            isFolk -> 94f
            rig.isChild -> 90f
            else -> 112f
        }

        // Solve complete parent-child FK/IK skeleton so limbs NEVER detach and knees NEVER bend backwards!
        val skel = SkeletalRig2D.solveSkeleton(pose, build, rig.isChild)
        val hipY = skel.hipCenter.y
        val shY = hipY - torsoH + (if (skel.plantedL || skel.plantedR) pose.bob.coerceIn(-7f, 5f) else pose.bob * 0.35f) + pose.shoulderDrop
        val hipL = Pt(skel.hipL.x, skel.hipL.y)
        val hipR = Pt(skel.hipR.x, skel.hipR.y)
        val knL = Pt(skel.kneeL.x, skel.kneeL.y)
        val ankL = Pt(skel.ankleL.x, skel.ankleL.y)
        val knR = Pt(skel.kneeR.x, skel.kneeR.y)
        val ankR = Pt(skel.ankleR.x, skel.ankleR.y)

        // Arm points in upper-body lean-pivot local space (matches canvas.rotate(lean, 0, hipY))
        val shL = Pt(-31f * build, shY)
        val shR = Pt(31f * build, shY)
        val armUpper = if (rig.isChild) 54f else 66f
        val armLower = if (rig.isChild) 50f else 60f
        val elbLv = SkeletalRig2D.fkJoint(SkeletalRig2D.Vec2(shL.x, shL.y), pose.armLUpper, armUpper)
        val handLv = SkeletalRig2D.fkJoint(elbLv, pose.armLUpper + pose.armLLower, armLower)
        val elbRv = SkeletalRig2D.fkJoint(SkeletalRig2D.Vec2(shR.x, shR.y), pose.armRUpper, armUpper)
        val handRv = SkeletalRig2D.fkJoint(elbRv, pose.armRUpper + pose.armRLower, armLower)
        val elbL = Pt(elbLv.x, elbLv.y)
        val handL = Pt(handLv.x, handLv.y)
        val elbR = Pt(elbRv.x, elbRv.y)
        val handR = Pt(handRv.x, handRv.y)

        // Ground shadows omitted in BANGLA_FOLK to match strict flat-cel storybook style ("ZERO drop shadows on characters")
        if (!isFolk) {
            val shScale = (1f - pose.airLift / 160f).coerceIn(0.45f, 1.05f)
            val shadowAlpha = if (artLook == ArtLook.FLAT) 48 else 86
            val shadowCxRig = (skel.ankleL.x + skel.ankleR.x) * 0.5f * (if (spec.facingLeft) -1f else 1f)
            drawEll(
                canvas = canvas,
                cx = stageX + shadowCxRig * scale,
                cy = groundY + 3f * scale,
                rx = 54f * build * scale * shScale,
                ry = 11f * scale * shScale,
                fillColor = Color.argb(shadowAlpha, 12, 18, 28)
            )
            if (skel.plantedL) {
                val fx = stageX + skel.ankleL.x * scale * (if (spec.facingLeft) -1f else 1f)
                drawEll(canvas, fx, groundY + 2f * scale, 18f * build * scale, 5f * scale, Color.argb(65, 10, 14, 24))
            }
            if (skel.plantedR) {
                val fx = stageX + skel.ankleR.x * scale * (if (spec.facingLeft) -1f else 1f)
                drawEll(canvas, fx, groundY + 2f * scale, 18f * build * scale, 5f * scale, Color.argb(65, 10, 14, 24))
            }
        }

        canvas.save()
        canvas.translate(stageX, groundY)
        canvas.scale(if (spec.facingLeft) -scale else scale, scale)

        // Optional Chair / Stool drawn behind character when sitting
        if (pose.sitChair) {
            val chairCol = Color.rgb(121, 85, 72)
            val seatY = hipY + 14f
            drawRR(canvas, -42f, seatY - 62f, 22f, 64f, 6f, shadeColor(chairCol, -0.08f), outCol, 2.5f)
            drawRR(canvas, -40f, seatY, 82f, 14f, 5f, chairCol, outCol, 2.5f)
            drawRR(canvas, -34f, seatY + 14f, 11f, (-seatY - 14f).coerceAtLeast(30f), 4f, shadeColor(chairCol, -0.12f), outCol, 2.2f)
            drawRR(canvas, 22f, seatY + 14f, 11f, (-seatY - 14f).coerceAtLeast(30f), 4f, shadeColor(chairCol, -0.12f), outCol, 2.2f)
        }

        val outfit = rig.outfitKind
        val isSkirtOutfit = outfit in setOf(OutfitKind.SAREE, OutfitKind.SALWAR, OutfitKind.FROCK, OutfitKind.DRESS)
        val isLungi = outfit == OutfitKind.LUNGI

        // 1. LEGS (solved in ground space OUTSIDE torso lean rotation so planted feet stay 100% locked!)
        val legUpperCol = when {
            isLungi -> skin
            isSkirtOutfit -> shadeColor(pants, -0.04f)
            else -> pants
        }
        val legLowerCol = when {
            isLungi || outfit == OutfitKind.FROCK || outfit == OutfitKind.DRESS -> skin
            else -> pants
        }

        // Back (Left) leg
        drawLimb(canvas, hipL.x, hipL.y, knL.x, knL.y, 29f * build, 23f * build, if (isFolk) legUpperCol else shadeColor(legUpperCol, -0.07f), outCol, outW, limbShade)
        drawLimb(canvas, knL.x, knL.y, ankL.x, ankL.y, 22f * build, 16f * build, if (isFolk) legLowerCol else shadeColor(legLowerCol, -0.06f), outCol, outW, limbShade)
        drawShoe(canvas, ankL, shoeCol, outCol, build, if (skel.plantedL) skel.footPitchL * 0.35f else (skel.legUpperL + skel.legLowerL) * 0.6f + skel.footPitchL, isFolk)

        // Front (Right) leg
        drawLimb(canvas, hipR.x, hipR.y, knR.x, knR.y, 29f * build, 23f * build, legUpperCol, outCol, outW, limbShade)
        drawLimb(canvas, knR.x, knR.y, ankR.x, ankR.y, 22f * build, 16f * build, legLowerCol, outCol, outW, limbShade)
        drawShoe(canvas, ankR, shoeCol, outCol, build, if (skel.plantedR) skel.footPitchR * 0.35f else (skel.legUpperR + skel.legLowerR) * 0.6f + skel.footPitchR, isFolk)

        // Anatomical pelvis / hip bridge so trousers & jeans join smoothly instead of looking like two sticks
        if (!isFolk && !isLungi && !isSkirtOutfit) {
            val pelvisTopY = hipY - 22f
            val pelvisW = 62f * build
            val pelvisH = 38f
            drawRR(canvas, -pelvisW * 0.5f, pelvisTopY, pelvisW, pelvisH, 16f, pants, outCol, outW * 0.9f)
            // Subtle crotch seam & pocket arcs for natural denim/trouser form
            drawLine(canvas, 0f, pelvisTopY + 12f, 0f, pelvisTopY + pelvisH - 2f, shadeColor(pants, -0.22f), 2.2f)
            drawLine(canvas, -pelvisW * 0.42f, pelvisTopY + 8f, -pelvisW * 0.22f, pelvisTopY + 20f, shadeColor(pants, -0.18f), 1.8f)
            drawLine(canvas, pelvisW * 0.42f, pelvisTopY + 8f, pelvisW * 0.22f, pelvisTopY + 20f, shadeColor(pants, -0.18f), 1.8f)
        }

        // Upper-body pivot: lean rotates ONLY torso/arms/neck/head around the pelvis (zero foot slip!)
        canvas.save()
        canvas.rotate((pose.lean * 180f / PI).toFloat(), 0f, hipY)

        // 2. BACK ARM (Left arm) — visibly emerging from left shoulder with ambient depth shading
        val backSleeveCol = if (isFolk) shirt else shadeColor(shirt, -0.11f)
        val backSkinCol = if (isFolk) skin else shadeColor(skin, -0.07f)
        val cuffLx = shL.x + (elbL.x - shL.x) * 0.62f
        val cuffLy = shL.y + (elbL.y - shL.y) * 0.62f
        val shSocketL = Pt(shL.x + 2f * build, shL.y + 6f * build)
        drawLimb(canvas, shSocketL.x, shSocketL.y, elbL.x, elbL.y, 21f * build, 18f * build, backSleeveCol, outCol, outW, limbShade)
        drawLimb(canvas, elbL.x, elbL.y, handL.x, handL.y, 17f * build, 13f * build, backSkinCol, outCol, outW, limbShade)
        if (!isFolk) {
            drawLimb(canvas, shSocketL.x, shSocketL.y, cuffLx, cuffLy, 22f * build, 19f * build, backSleeveCol, outCol, outW * 0.80f, addHighlight = false)
            drawCirc(canvas, shSocketL.x + 1f * build, shSocketL.y + 1f * build, 9.6f * build, backSleeveCol)
        }
        drawHand(canvas, elbL, handL, backSkinCol, outCol, outW * 0.82f, build, isFolk, isRight = false)

        // Dynamic fabric sway/spread tied to solved IK stride angles so skirts/lungis follow walking legs naturally
        val strideSpread = abs(skel.legUpperL - skel.legUpperR) * 44f
        val strideMid = (skel.legUpperL + skel.legUpperR) * 0.5f * 26f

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

        // 4. TORSO & UPPER OUTFIT (sculpted human silhouette in non-folk look)
        val topCol = if (outfit == OutfitKind.SAREE) (rig.blouseColor?.toArgb() ?: shadeColor(shirt, -0.12f)) else shirt
        val torsoW = (if (isFemale) 58f else 68f) * build
        val torsoRectX = -torsoW * 0.5f
        val torsoTop = shY - 8f
        val torsoDrawH = torsoH + 20f
        val torsoBot = torsoTop + torsoDrawH

        if (isFolk) {
            drawRR(canvas, torsoRectX, torsoTop, torsoW, torsoDrawH, 20f, topCol, outCol, outW)
            // Pattern overlay on shirt/tunic
            if (rig.pattern == ClothingPattern.STRIPES) {
                var sx = torsoRectX + 10f
                while (sx < -torsoRectX - 8f) {
                    drawLine(canvas, sx, torsoTop + 8f, sx, torsoDrawH + torsoTop - 10f, withAlpha(secondary, 0.45f), 3f)
                    sx += 11f
                }
            } else if (rig.pattern == ClothingPattern.CHECK) {
                drawWovenCheck(canvas, torsoRectX + 6f, torsoTop + 10f, torsoW - 12f, torsoDrawH - 22f, withAlpha(shadeColor(topCol, -0.2f), 0.5f), withAlpha(secondary, 0.3f))
            }
        } else {
            // Smooth Bézier anatomical torso: sloped shoulders, natural neck-to-shoulder curve, waist taper & hip flare
            val shW = (if (isFemale) 31f else 37f) * build
            val waistW = (if (isFemale) 22f else 29f) * build
            val hipHemW = (if (isFemale) 33f else 31f) * build
            val neckW = (if (isFemale) 11f else 13f) * build
            val waistY = torsoTop + torsoDrawH * 0.62f
            val torsoPath = Path().apply {
                moveTo(-neckW, torsoTop)
                quadTo(-shW * 0.72f, torsoTop + 2f, -shW, torsoTop + 18f)
                cubicTo(-shW, torsoTop + 42f, -waistW - 2f, waistY - 14f, -waistW, waistY)
                quadTo(-hipHemW * 0.94f, torsoBot - 16f, -hipHemW, torsoBot - 4f)
                quadTo(0f, torsoBot + 7f, hipHemW, torsoBot - 4f)
                quadTo(hipHemW * 0.94f, torsoBot - 16f, waistW, waistY)
                cubicTo(waistW + 2f, waistY - 14f, shW, torsoTop + 42f, shW, torsoTop + 18f)
                quadTo(shW * 0.72f, torsoTop + 2f, neckW, torsoTop)
                close()
            }
            fillPaint.color = topCol
            canvas.drawPath(torsoPath, fillPaint)

            // Clip patterns & soft 3D fabric shading cleanly inside the anatomical torso
            canvas.save()
            canvas.clipPath(torsoPath)
            if (rig.pattern == ClothingPattern.STRIPES) {
                var sx = -shW
                while (sx <= shW) {
                    drawLine(canvas, sx, torsoTop, sx, torsoBot + 8f, withAlpha(secondary, 0.42f), 2.8f)
                    sx += 11f
                }
            } else if (rig.pattern == ClothingPattern.CHECK) {
                drawWovenCheck(canvas, -shW, torsoTop, shW * 2f, torsoDrawH + 8f, withAlpha(shadeColor(topCol, -0.22f), 0.48f), withAlpha(secondary, 0.28f))
            }
            // Key-light left shoulder/chest highlight & soft right/under-chest fabric shadows
            drawRR(canvas, -shW, torsoTop, shW * 0.62f, torsoDrawH + 10f, 16f, Color.argb(28, 255, 255, 255))
            drawRR(canvas, shW * 0.34f, torsoTop, shW * 0.72f, torsoDrawH + 10f, 16f, Color.argb(34, 12, 18, 28))
            drawRR(canvas, -hipHemW, torsoBot - 14f, hipHemW * 2f, 22f, 6f, Color.argb(28, 12, 18, 28))
            if (isFemale && outfit != OutfitKind.COAT) {
                drawLine(canvas, -waistW + 2f, waistY - 10f, waistW - 2f, waistY - 10f, Color.argb(32, 12, 18, 28), 2.4f)
            }
            canvas.restore()

            strokePaint.color = outCol
            strokePaint.strokeWidth = outW
            canvas.drawPath(torsoPath, strokePaint)
        }

        // Leather belt & buckle across waist for men's shirts/trousers
        if (!isFolk && !isLungi && !isSkirtOutfit && outfit !in setOf(OutfitKind.COAT, OutfitKind.SUIT, OutfitKind.HOODIE, OutfitKind.APRONS)) {
            val beltW = 58f * build
            val beltY = torsoBot - 10f
            drawRR(canvas, -beltW * 0.5f, beltY, beltW, 10f, 3f, Color.rgb(68, 42, 26), outCol, 1.8f)
            drawRR(canvas, -8f, beltY - 1f, 16f, 12f, 2f, Color.rgb(212, 175, 86), outCol, 1.6f)
        }

        // Specific outfit layers:
        when (outfit) {
            OutfitKind.SAREE -> {
                // Graceful draped diagonal achol/pallu across left shoulder & torso
                val achol = Path().apply {
                    moveTo(-torsoW * 0.50f, torsoTop + 6f)
                    quadTo(-torsoW * 0.16f, torsoTop + 2f, -torsoW * 0.08f, torsoTop + 10f)
                    quadTo(torsoW * 0.30f, torsoTop + 56f, torsoW * 0.52f, hipY + 12f)
                    lineTo(torsoW * 0.06f, hipY + 12f)
                    quadTo(-torsoW * 0.16f, torsoTop + 66f, -torsoW * 0.50f, torsoTop + 24f)
                    close()
                }
                fillPaint.color = shirt
                canvas.drawPath(achol, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = 2.4f
                canvas.drawPath(achol, strokePaint)
                drawLine(canvas, -torsoW * 0.44f, torsoTop + 10f, torsoW * 0.12f, hipY + 10f, secondary, 5f)
                drawLine(canvas, -torsoW * 0.16f, torsoTop + 10f, torsoW * 0.44f, hipY + 10f, shadeColor(shirt, -0.18f), 2.0f)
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
                if (isFolk) {
                    drawPoly(canvas, floatArrayOf(-13f, torsoTop, 13f, torsoTop, 0f, torsoTop + 18f), Color.argb(230, 255, 255, 255), outCol, 1.8f)
                    drawLine(canvas, 0f, torsoTop + 18f, 0f, torsoBot - 12f, shadeColor(topCol, -0.14f), 2.2f)
                } else {
                    // Folded pointed shirt collar showing warm throat opening + button placket + subtle pocket
                    drawPoly(canvas, floatArrayOf(-11f, torsoTop, 11f, torsoTop, 0f, torsoTop + 20f), shadeColor(skin, -0.06f), outCol, 1.5f)
                    drawPoly(canvas, floatArrayOf(-13f, torsoTop - 2f, -20f, torsoTop + 12f, -3f, torsoTop + 16f), shadeColor(topCol, 0.08f), outCol, 1.8f)
                    drawPoly(canvas, floatArrayOf(13f, torsoTop - 2f, 20f, torsoTop + 12f, 3f, torsoTop + 16f), shadeColor(topCol, 0.08f), outCol, 1.8f)
                    drawLine(canvas, 0f, torsoTop + 20f, 0f, torsoBot - 10f, shadeColor(topCol, -0.18f), 2.0f)
                    for (bi in 0..2) {
                        drawCirc(canvas, 0f, torsoTop + 34f + bi * 22f, 2.2f, Color.argb(220, 245, 242, 236), outCol, 0.9f)
                    }
                    if (!isFemale) {
                        drawRR(canvas, 10f, torsoTop + 36f, 16f, 18f, 3f, shadeColor(topCol, -0.06f), shadeColor(topCol, -0.24f), 1.4f)
                    }
                }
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
            drawLine(canvas, torsoRectX + 6f, torsoTop + 14f, torsoRectX + 6f, torsoDrawH + torsoTop - 14f, Color.argb(90, 255, 255, 255), 4f)
        }

        // 5. NECK & HEAD (natural tapered neck seamlessly joining chin to collar)
        if (isFolk) {
            drawRR(canvas, -11f * build, shY - 24f, 22f * build, 26f, 8f, skin, outCol, outW * 0.9f)
        } else {
            val neckHalfTop = (if (isFemale) 10f else 12f) * build
            val neckHalfBot = (if (isFemale) 13f else 15.5f) * build
            val neckPath = Path().apply {
                moveTo(-neckHalfTop, shY - 26f)
                lineTo(neckHalfTop, shY - 26f)
                quadTo(neckHalfTop + 1f, shY - 6f, neckHalfBot, shY - 1f)
                quadTo(0f, shY + 8f, -neckHalfBot, shY - 1f)
                quadTo(-neckHalfTop - 1f, shY - 6f, -neckHalfTop, shY - 26f)
                close()
            }
            fillPaint.color = shadeColor(skin, -0.05f)
            canvas.drawPath(neckPath, fillPaint)
            // Soft warm chin cast shadow onto neck
            drawEll(canvas, 0f, shY - 17f, neckHalfTop * 1.15f, 7f, Color.argb(56, 62, 34, 24))
            drawLine(canvas, -neckHalfTop, shY - 24f, -neckHalfTop - 1f, shY - 4f, outCol, outW * 0.78f)
            drawLine(canvas, neckHalfTop, shY - 24f, neckHalfTop + 1f, shY - 4f, outCol, outW * 0.78f)
        }
        val headY = if (isFolk) shY - 76f else shY - 64f
        canvas.save()
        canvas.translate(0f, headY)
        canvas.rotate((pose.headTilt * 180f / PI).toFloat())
        drawHeadAndFace(canvas, rig, spec.emotion, spec.action, timeSec, isSpeaking, audioAmp, hairCol, skin, secondary, outCol, outW, isFolk)
        canvas.restore()

        // 6. FRONT ARM (Right arm) with tailored shoulder cap, sleeve cuff & sculpted 5-finger hand
        val cuffRx = shR.x + (elbR.x - shR.x) * 0.62f
        val cuffRy = shR.y + (elbR.y - shR.y) * 0.62f
        val shSocketR = Pt(shR.x - 2f * build, shR.y + 6f * build)
        drawLimb(canvas, shSocketR.x, shSocketR.y, elbR.x, elbR.y, 21f * build, 18f * build, shirt, outCol, outW, limbShade)
        drawLimb(canvas, elbR.x, elbR.y, handR.x, handR.y, 17f * build, 14f * build, skin, outCol, outW, limbShade)
        if (!isFolk) {
            // Smooth fitted sleeve cap sloping naturally from the anatomical shoulder (no bulky shoulder pad bump)
            drawLimb(canvas, shSocketR.x, shSocketR.y, cuffRx, cuffRy, 22f * build, 19f * build, shirt, outCol, outW * 0.82f, addHighlight = false)
            drawCirc(canvas, shSocketR.x - 1f * build, shSocketR.y + 1f * build, 9.6f * build, shirt)
        }
        drawHand(canvas, elbR, handR, skin, outCol, outW * 0.85f, build, isFolk, isRight = true)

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

        // Optional Debug Mode Overlay: draw bones (cyan), joints (yellow), IK targets (red), ground line (green)
        if (debugRig) {
            drawDebugSkeletonOverlay(canvas, skel)
        }

        canvas.restore() // stage scale/translate
    }

    private fun drawDebugSkeletonOverlay(canvas: Canvas, skel: SkeletalRig2D.Skeleton2D) {
        val boneColor = Color.argb(230, 0, 229, 255)
        val jointColor = Color.argb(245, 255, 234, 0)
        val ikColor = Color.argb(240, 255, 23, 68)
        val groundColor = Color.argb(220, 0, 230, 118)

        // Ground line
        drawLine(canvas, -110f, 0f, 110f, 0f, groundColor, 3f)

        // Bones
        fun bone(a: SkeletalRig2D.Vec2, b: SkeletalRig2D.Vec2) {
            drawLine(canvas, a.x, a.y, b.x, b.y, boneColor, 3.2f)
        }
        bone(skel.hipL, skel.hipR)
        bone(skel.hipCenter, skel.spineMid)
        bone(skel.spineMid, skel.shoulderCenter)
        bone(skel.shoulderCenter, skel.neck)
        bone(skel.neck, skel.headCenter)
        bone(skel.shoulderL, skel.shoulderR)
        bone(skel.hipL, skel.kneeL); bone(skel.kneeL, skel.ankleL)
        bone(skel.hipR, skel.kneeR); bone(skel.kneeR, skel.ankleR)
        bone(skel.shoulderL, skel.elbowL); bone(skel.elbowL, skel.handL)
        bone(skel.shoulderR, skel.elbowR); bone(skel.elbowR, skel.handR)

        // Joints
        listOf(
            skel.hipCenter, skel.hipL, skel.hipR, skel.kneeL, skel.kneeR,
            skel.ankleL, skel.ankleR, skel.spineMid, skel.shoulderCenter,
            skel.shoulderL, skel.shoulderR, skel.elbowL, skel.elbowR,
            skel.handL, skel.handR, skel.neck, skel.headCenter
        ).forEach { j ->
            drawCirc(canvas, j.x, j.y, 4.5f, jointColor, Color.BLACK, 1.4f)
        }

        // Planted foot markers (green ring) & IK targets (red cross)
        if (skel.plantedL) drawCirc(canvas, skel.ankleL.x, 0f, 7f, Color.TRANSPARENT, groundColor, 2.5f)
        if (skel.plantedR) drawCirc(canvas, skel.ankleR.x, 0f, 7f, Color.TRANSPARENT, groundColor, 2.5f)
        skel.ikTargetL?.let { t ->
            drawLine(canvas, t.x - 8f, t.y, t.x + 8f, t.y, ikColor, 2.5f)
            drawLine(canvas, t.x, t.y - 8f, t.x, t.y + 8f, ikColor, 2.5f)
        }
        skel.ikTargetR?.let { t ->
            drawLine(canvas, t.x - 8f, t.y, t.x + 8f, t.y, ikColor, 2.5f)
            drawLine(canvas, t.x, t.y - 8f, t.x, t.y + 8f, ikColor, 2.5f)
        }
    }

    private fun drawShoe(
        canvas: Canvas,
        ankle: Pt,
        shoeCol: Int,
        outCol: Int,
        build: Float,
        shinAngleRad: Float = 0f,
        isFolk: Boolean = false
    ) {
        val w = 38f * build
        val sx = ankle.x - 10f * build
        val sy = ankle.y - 2f
        val pitchDeg = ((-shinAngleRad * 180f / PI).toFloat() * 0.42f).coerceIn(-18f, 18f)
        canvas.save()
        canvas.rotate(pitchDeg, ankle.x, ankle.y + 4f)
        if (isFolk) {
            drawEll(canvas, ankle.x + 8f * build, ankle.y + 6f, w * 0.52f, 9f, shoeCol, outCol, BanglaFolkStyle.CHAR_RIG_OUTLINE_W * 0.9f)
        } else {
            // Shaped 3/4 forward-facing shoe with heel counter, curved instep & rounded toe box
            val shoePath = Path().apply {
                moveTo(sx, sy + 13f)
                quadTo(sx - 2f, sy + 2f, sx + 8f, sy + 1f)
                lineTo(sx + w * 0.42f, sy + 2f)
                quadTo(sx + w * 0.72f, sy + 2f, sx + w + 4f, sy + 9f)
                quadTo(sx + w + 5f, sy + 15f, sx + w, sy + 16f)
                lineTo(sx + 2f, sy + 16f)
                close()
            }
            fillPaint.color = shoeCol
            canvas.drawPath(shoePath, fillPaint)
            strokePaint.color = outCol
            strokePaint.strokeWidth = 2.0f
            canvas.drawPath(shoePath, strokePaint)
            // Crisp sole trim & subtle lace marks
            drawLine(canvas, sx + 2f, sy + 14.5f, sx + w + 1f, sy + 14.5f, Color.rgb(242, 244, 247), 3.6f)
            drawLine(canvas, sx + w * 0.36f, sy + 4.5f, sx + w * 0.44f, sy + 7.5f, Color.argb(200, 245, 245, 245), 1.6f)
            drawLine(canvas, sx + w * 0.50f, sy + 5.5f, sx + w * 0.56f, sy + 8.5f, Color.argb(200, 245, 245, 245), 1.6f)
        }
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

    private fun drawHand(
        canvas: Canvas,
        elbow: Pt,
        hand: Pt,
        skin: Int,
        outCol: Int,
        outW: Float,
        build: Float,
        isFolk: Boolean,
        isRight: Boolean
    ) {
        if (isFolk) {
            drawCirc(canvas, hand.x, hand.y, (if (isRight) 10f else 9.5f) * build, skin, outCol, outW)
            return
        }
        val dx = hand.x - elbow.x
        val dy = hand.y - elbow.y
        val angDeg = (kotlin.math.atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        canvas.save()
        canvas.translate(hand.x, hand.y)
        canvas.rotate(angDeg)
        val s = build
        // Anatomical palm + separated curved thumb + rounded fingers silhouette
        val handPath = Path().apply {
            moveTo(-4.5f * s, -5.2f * s)
            quadTo(2f * s, -7.8f * s, 9.5f * s, -6.2f * s)
            quadTo(14.8f * s, -4.6f * s, 14.5f * s, 0f)
            quadTo(14.6f * s, 4.8f * s, 9.2f * s, 6.4f * s)
            quadTo(2f * s, 7.6f * s, -4.5f * s, 5.2f * s)
            close()
        }
        fillPaint.color = skin
        canvas.drawPath(handPath, fillPaint)
        strokePaint.color = outCol
        strokePaint.strokeWidth = outW * 0.85f
        canvas.drawPath(handPath, strokePaint)
        // Subtle finger separation lines so hand reads unmistakably as human
        drawLine(canvas, 7.5f * s, -2.5f * s, 13.5f * s, -2.2f * s, shadeColor(skin, -0.24f), 1.3f)
        drawLine(canvas, 7.5f * s, 1.8f * s, 13.5f * s, 1.8f * s, shadeColor(skin, -0.24f), 1.3f)
        // Opposable thumb on inner edge
        val ty = if (isRight) -6.8f * s else 6.8f * s
        val tRot = if (isRight) -34f else 34f
        drawEll(canvas, 1.8f * s, ty, 5.6f * s, 3.1f * s, skin, outCol, outW * 0.78f, rotDeg = tRot)
        canvas.restore()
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
        outW: Float,
        isFolk: Boolean = false
    ) {
        // Proportional head: slightly smaller and sculpted jawline in non-folk look
        val headRx = if (isFolk) 64f else 48f
        val headRy = if (isFolk) 68f else 56f
        val resolvedHair = resolveHairStyle(rig)

        // Back hair layer for long / braid / ponytail / bun
        when (resolvedHair) {
            HairStyle.LONG -> {
                if (isFolk) {
                    drawRR(canvas, -60f, -34f, 120f, 108f, 36f, hairCol, outCol, outW)
                } else {
                    val backHair = Path().apply {
                        moveTo(-50f, -20f)
                        quadTo(-56f, 24f, -46f, 70f)
                        quadTo(0f, 84f, 46f, 70f)
                        quadTo(56f, 24f, 50f, -20f)
                        quadTo(0f, -64f, -50f, -20f)
                        close()
                    }
                    fillPaint.color = shadeColor(hairCol, -0.06f)
                    canvas.drawPath(backHair, fillPaint)
                    strokePaint.color = outCol
                    strokePaint.strokeWidth = outW
                    canvas.drawPath(backHair, strokePaint)
                }
            }
            HairStyle.BRAID -> {
                drawRR(canvas, -52f, -32f, 104f, 66f, 28f, hairCol, outCol, outW)
                drawEll(canvas, -40f, 46f, 10f, 19f, hairCol, outCol, 2.2f)
                drawEll(canvas, -42f, 74f, 8.5f, 15f, hairCol, outCol, 2.2f)
                drawCirc(canvas, -42f, 92f, 6.5f, secondary, outCol, 2f)
            }
            HairStyle.PONYTAIL -> {
                drawEll(canvas, -52f, -10f, 17f, 34f, hairCol, outCol, 2.4f, rotDeg = 18f)
                drawCirc(canvas, -42f, -28f, 7.5f, secondary, outCol, 2f)
            }
            HairStyle.BUN -> {
                drawCirc(canvas, -34f, -50f, 20f, hairCol, outCol, 2.4f)
                if (!isFolk) {
                    drawCirc(canvas, -38f, -54f, 6f, Color.argb(42, 255, 255, 255))
                }
            }
            else -> Unit
        }

        // Ears (3/4 subtle inner ear curve in non-folk look)
        val earL = shadeColor(skin, -0.07f)
        val earR = shadeColor(skin, -0.04f)
        drawEll(canvas, -headRx + 1f, 4f, if (isFolk) 9f else 7.5f, if (isFolk) 14f else 12f, earL, outCol, 2.0f)
        drawEll(canvas, headRx - 1f, 4f, if (isFolk) 9f else 8.2f, if (isFolk) 14f else 12.5f, earR, outCol, 2.0f)
        if (!isFolk) {
            drawLine(canvas, -headRx + 1f, -1f, -headRx + 3f, 8f, shadeColor(skin, -0.26f), 1.4f)
            drawLine(canvas, headRx - 1f, -1f, headRx - 3f, 8f, shadeColor(skin, -0.26f), 1.4f)
        }

        // Cranium — sculpted human jawline in non-folk look (not a flat geometric egg!)
        if (isFolk) {
            drawEll(canvas, 0f, 0f, headRx, headRy, skin, outCol, outW)
        } else {
            val headPath = Path().apply {
                moveTo(0f, -headRy)
                cubicTo(headRx * 0.76f, -headRy, headRx, -headRy * 0.42f, headRx * 0.96f, 2f)
                cubicTo(headRx * 0.90f, headRy * 0.56f, headRx * 0.44f, headRy * 0.96f, 0f, headRy)
                cubicTo(-headRx * 0.44f, headRy * 0.96f, -headRx * 0.90f, headRy * 0.56f, -headRx * 0.96f, 2f)
                cubicTo(-headRx, -headRy * 0.42f, -headRx * 0.76f, -headRy, 0f, -headRy)
                close()
            }
            fillPaint.color = skin
            canvas.drawPath(headPath, fillPaint)
            canvas.save()
            canvas.clipPath(headPath)
            // Soft warm jaw shading & subtle temple/forehead highlight
            drawEll(canvas, headRx * 0.34f, headRy * 0.52f, headRx * 0.72f, headRy * 0.44f, Color.argb(20, 92, 48, 32))
            drawEll(canvas, -14f, -24f, headRx * 0.36f, headRy * 0.22f, Color.argb(26, 255, 250, 240))
            canvas.restore()
            strokePaint.color = outCol
            strokePaint.strokeWidth = outW * 0.92f
            canvas.drawPath(headPath, strokePaint)
        }

        // Forehead / Top Hair — cubic Bezier midpoint reaches 0.75*ctrlY + 0.25*startY, so solve ctrlY exactly!
        val crownTop = -headRy - 5f
        when (resolvedHair) {
            HairStyle.BALD -> {
                drawEll(canvas, 16f, -headRy * 0.54f, 12f, 5.5f, Color.argb(95, 255, 255, 255), rotDeg = -18f)
            }
            HairStyle.CAP -> {
                val capStartY = -18f
                val capCtrlY = (crownTop - 2f - 0.25f * capStartY) / 0.75f
                val domePath = Path().apply {
                    moveTo(-headRx - 2f, capStartY)
                    cubicTo(-headRx - 2f, capCtrlY, headRx + 2f, capCtrlY, headRx + 2f, capStartY)
                    quadTo(0f, -29f, -headRx - 2f, capStartY)
                    close()
                }
                fillPaint.color = secondary
                canvas.drawPath(domePath, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW * 0.9f
                canvas.drawPath(domePath, strokePaint)
                // Center cap seam & crown button seated directly on peak
                val peakY = crownTop - 2f
                val seam = Path().apply {
                    moveTo(0f, peakY + 1f)
                    quadTo(4f, -headRy * 0.62f, 2f, -24f)
                }
                strokePaint.color = shadeColor(secondary, -0.22f)
                strokePaint.strokeWidth = 2.0f
                canvas.drawPath(seam, strokePaint)
                drawCirc(canvas, 0f, peakY, 3.8f, shadeColor(secondary, -0.18f), outCol, 1.4f)
                // Clean curved visor brim matching cap base
                val brimPath = Path().apply {
                    moveTo(-10f, -22f)
                    quadTo(headRx * 0.6f, -29f, headRx + 22f, -17f)
                    quadTo(headRx * 0.65f, -9f, -8f, -15f)
                    close()
                }
                fillPaint.color = shadeColor(secondary, -0.16f)
                canvas.drawPath(brimPath, fillPaint)
                strokePaint.color = outCol
                strokePaint.strokeWidth = 2.1f
                canvas.drawPath(brimPath, strokePaint)
            }
            HairStyle.SPIKY -> {
                // Full skull-hugging hair cap with layered organic crown spikes (no bald dome visible!)
                val spikePath = Path().apply {
                    moveTo(-headRx - 1f, -6f)
                    quadTo(-headRx - 3f, -headRy * 0.56f, -headRx * 0.86f, -headRy * 0.82f)
                    lineTo(-headRx * 0.62f, crownTop - 6f)
                    lineTo(-headRx * 0.34f, -headRy * 0.96f)
                    lineTo(-4f, crownTop - 10f)
                    lineTo(18f, -headRy * 0.98f)
                    lineTo(headRx * 0.56f, crownTop - 5f)
                    lineTo(headRx * 0.82f, -headRy * 0.80f)
                    quadTo(headRx + 4f, -headRy * 0.48f, headRx + 1f, -10f)
                    quadTo(headRx * 0.62f, -28f, 20f, -29f)
                    quadTo(2f, -20f, -16f, -28f)
                    quadTo(-headRx * 0.66f, -22f, -headRx - 1f, -6f)
                    close()
                }
                fillPaint.color = hairCol
                canvas.drawPath(spikePath, fillPaint)
                if (!isFolk) {
                    val sheen = Path().apply {
                        moveTo(-22f, -headRy * 0.72f)
                        quadTo(0f, -headRy * 0.88f, 22f, -headRy * 0.72f)
                    }
                    strokePaint.color = Color.argb(46, 255, 255, 255)
                    strokePaint.strokeWidth = 3.8f
                    canvas.drawPath(sheen, strokePaint)
                }
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW * 0.9f
                canvas.drawPath(spikePath, strokePaint)
            }
            HairStyle.CURLY -> {
                for (cx in -36..36 step 18) {
                    drawCirc(canvas, cx.toFloat(), -headRy * 0.76f + abs(cx) * 0.14f, 16f, hairCol, outCol, 2.2f)
                }
            }
            HairStyle.LONG, HairStyle.BRAID, HairStyle.PONYTAIL, HairStyle.BUN -> {
                val fStartY = -4f
                val fCtrlY = (crownTop - 2f - 0.25f * fStartY) / 0.75f
                val sweep = Path().apply {
                    moveTo(-headRx - 2f, fStartY)
                    cubicTo(-headRx - 4f, fCtrlY, headRx + 4f, fCtrlY, headRx + 2f, fStartY)
                    quadTo(headRx * 0.56f, -32f, 14f, -30f)
                    quadTo(-6f, -22f, -22f, -30f)
                    quadTo(-headRx * 0.72f, -24f, -headRx - 2f, fStartY)
                    close()
                }
                fillPaint.color = hairCol
                canvas.drawPath(sweep, fillPaint)
                if (!isFolk) {
                    val sheen = Path().apply {
                        moveTo(-24f, -headRy * 0.74f)
                        quadTo(0f, -headRy * 0.92f, 24f, -headRy * 0.74f)
                    }
                    strokePaint.color = Color.argb(48, 255, 255, 255)
                    strokePaint.strokeWidth = 4.0f
                    canvas.drawPath(sheen, strokePaint)
                }
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW * 0.9f
                canvas.drawPath(sweep, strokePaint)
            }
            HairStyle.SIDE, HairStyle.SHORT, HairStyle.AUTO -> {
                val mStartY = -10f
                val mCtrlY = (crownTop - 2f - 0.25f * mStartY) / 0.75f
                val hairTop = Path().apply {
                    moveTo(-headRx + 1f, -4f)
                    cubicTo(-headRx - 4f, mCtrlY, headRx + 4f, mCtrlY, headRx + 2f, -14f)
                    quadTo(headRx - 4f, -32f, 22f, -32f)
                    quadTo(6f, -24f, -8f, -32f)
                    quadTo(-26f, -26f, -headRx + 6f, -20f)
                    quadTo(-headRx + 3f, -10f, -headRx + 1f, -4f)
                    close()
                }
                fillPaint.color = hairCol
                canvas.drawPath(hairTop, fillPaint)
                if (!isFolk) {
                    // Sideburn tapers + layered crown wave sheen
                    drawLine(canvas, -headRx + 3f, -20f, -headRx + 5f, -1f, hairCol, 5.2f)
                    drawLine(canvas, headRx - 3f, -20f, headRx - 5f, -1f, hairCol, 5.2f)
                    val sheen = Path().apply {
                        moveTo(-24f, -headRy * 0.72f)
                        quadTo(0f, -headRy * 0.90f, 22f, -headRy * 0.72f)
                    }
                    strokePaint.color = Color.argb(48, 255, 255, 255)
                    strokePaint.strokeWidth = 4.0f
                    canvas.drawPath(sheen, strokePaint)
                }
                strokePaint.color = outCol
                strokePaint.strokeWidth = outW * 0.9f
                canvas.drawPath(hairTop, strokePaint)
            }
        }

        // Soft pink oval cheek blush for sympathetic / female / child / folk characters
        if (isFolk || emotion == CharacterEmotion.HAPPY || emotion == CharacterEmotion.EMOTIONAL || rig.isFemale) {
            val blushCol = if (isFolk) BanglaFolkStyle.CHEEK_BLUSH else Color.argb(46, 236, 98, 108)
            drawEll(canvas, if (isFolk) -34f else -28f, if (isFolk) 19f else 17f, if (isFolk) 13f else 10.5f, if (isFolk) 7f else 5.2f, blushCol)
            drawEll(canvas, if (isFolk) 34f else 28f, if (isFolk) 19f else 17f, if (isFolk) 13f else 10.5f, if (isFolk) 7f else 5.2f, blushCol)
        }

        // Eyes & Blink (smooth 0.18s blink every 2.8-4.5s)
        val blinkPeriod = 3.2f + (rig.id.hashCode() and 3) * 0.4f
        val blinkPhase = ((t + (rig.id.hashCode() and 7) * 0.45f) % blinkPeriod)
        val isBlinking = action == CharacterAction.SLEEP || blinkPhase > (blinkPeriod - 0.18f)
        val eyeY = if (isFolk) -2f else -4f
        val eyeLx = if (isFolk) -23f else -19f
        val eyeRx = if (isFolk) 23f else 19f
        val eyeRw = if (isFolk) 13.5f else 10.2f
        if (isBlinking) {
            drawLine(canvas, eyeLx - eyeRw * 0.85f, eyeY, eyeLx + eyeRw * 0.85f, eyeY + 1.5f, outCol, if (isFolk) 3.6f else 2.8f)
            drawLine(canvas, eyeRx - eyeRw * 0.85f, eyeY + 1.5f, eyeRx + eyeRw * 0.85f, eyeY, outCol, if (isFolk) 3.6f else 2.8f)
        } else {
            val eyeH = when (emotion) {
                CharacterEmotion.SURPRISE, CharacterEmotion.FEAR -> if (isFolk) 18.5f else 11.2f
                CharacterEmotion.SAD, CharacterEmotion.WORRIED -> if (isFolk) 13f else 7.4f
                else -> if (isFolk) 15.5f else 8.8f
            }
            val lookX = sin(t * 0.9f) * 1.5f
            if (isFolk) {
                drawEll(canvas, eyeLx, eyeY, eyeRw, eyeH, Color.WHITE, outCol, 3.0f)
                drawEll(canvas, eyeRx, eyeY, eyeRw, eyeH, Color.WHITE, outCol, 3.0f)
                val pupilCol = BanglaFolkStyle.OUTLINE
                drawCirc(canvas, eyeLx + 1.5f + lookX, eyeY + 0.5f, 6.5f, pupilCol)
                drawCirc(canvas, eyeRx + 1.5f + lookX, eyeY + 0.5f, 6.5f, pupilCol)
                drawCirc(canvas, eyeLx - 0.7f + lookX, eyeY - 2.6f, 2.4f, Color.WHITE)
                drawCirc(canvas, eyeRx - 0.7f + lookX, eyeY - 2.6f, 2.4f, Color.WHITE)
            } else {
                val irisCol = if (rig.isFemale) Color.rgb(66, 44, 34) else Color.rgb(52, 42, 36)
                listOf(eyeLx, eyeRx).forEach { ex ->
                    // Almond eye sclera with subtle top lid shadow
                    drawEll(canvas, ex, eyeY, eyeRw, eyeH, Color.rgb(252, 250, 247), shadeColor(skin, -0.25f), 1.6f)
                    drawEll(canvas, ex, eyeY - eyeH * 0.35f, eyeRw * 0.9f, eyeH * 0.42f, Color.argb(26, 30, 41, 59))
                    // Warm iris + dark pupil + crisp specular catchlights
                    val px = ex + 0.9f + lookX
                    val py = eyeY + 0.3f
                    val irisR = min(eyeH * 0.72f, 6.2f)
                    drawCirc(canvas, px, py, irisR, irisCol)
                    drawCirc(canvas, px, py, irisR * 0.54f, Color.rgb(16, 20, 28))
                    drawCirc(canvas, px - 1.8f, py - 1.9f, 1.9f, Color.WHITE)
                    drawCirc(canvas, px + 1.6f, py + 1.6f, 0.9f, Color.argb(175, 255, 255, 255))
                    // Clean expressive upper eyelid / lash arc
                    val lidPath = Path().apply {
                        moveTo(ex - eyeRw - 0.8f, eyeY + 0.5f)
                        quadTo(ex, eyeY - eyeH - 2.2f, ex + eyeRw + 0.8f, eyeY + 0.5f)
                    }
                    strokePaint.color = outCol
                    strokePaint.strokeWidth = if (rig.isFemale) 3.1f else 2.6f
                    canvas.drawPath(lidPath, strokePaint)
                }
            }
        }

        // Eyebrows (organic curved arcs for non-folk look)
        val browTilt = when (emotion) {
            CharacterEmotion.ANGRY -> 6.5f
            CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL -> -5.5f
            CharacterEmotion.SURPRISE, CharacterEmotion.EXCITED -> -3.5f
            else -> 0f
        }
        val browLift = if (emotion == CharacterEmotion.SURPRISE) -6.5f else if (isFolk) -4f else 0f
        if (isFolk) {
            drawLine(canvas, eyeLx - 12f, eyeY - 19f - browTilt + browLift, eyeLx + 11f, eyeY - 21f + browTilt + browLift, outCol, 3.4f)
            drawLine(canvas, eyeRx - 11f, eyeY - 21f + browTilt + browLift, eyeRx + 12f, eyeY - 19f - browTilt + browLift, outCol, 3.4f)
        } else {
            val browCol = shadeColor(hairCol, -0.05f)
            val lBrow = Path().apply {
                moveTo(eyeLx - 11f, eyeY - 15f - browTilt * 0.7f + browLift)
                quadTo(eyeLx, eyeY - 21f + browLift, eyeLx + 10.5f, eyeY - 16f + browTilt * 0.7f + browLift)
            }
            val rBrow = Path().apply {
                moveTo(eyeRx - 10.5f, eyeY - 16f + browTilt * 0.7f + browLift)
                quadTo(eyeRx, eyeY - 21f + browLift, eyeRx + 11f, eyeY - 15f - browTilt * 0.7f + browLift)
            }
            strokePaint.color = browCol
            strokePaint.strokeWidth = 3.0f
            canvas.drawPath(lBrow, strokePaint)
            canvas.drawPath(rBrow, strokePaint)
        }

        // Minimal dot/arc nose for folk style, soft sculpted nose curve for DEPTH
        if (isFolk) {
            drawLine(canvas, 0f, 8f, 3f, 15f, outCol, 2.4f)
        } else {
            val nosePath = Path().apply {
                moveTo(1f, 3f)
                quadTo(4.8f, 11.5f, 0f, 14.5f)
            }
            strokePaint.color = shadeColor(skin, -0.22f)
            strokePaint.strokeWidth = 2.0f
            canvas.drawPath(nosePath, strokePaint)
            drawEll(canvas, 0.5f, 15.8f, 4.2f, 2.0f, Color.argb(30, 88, 44, 30))
        }

        // Glasses
        if (rig.hasGlasses) {
            val frameCol = if (isFolk) BanglaFolkStyle.OUTLINE else Color.rgb(30, 41, 59)
            drawRR(canvas, eyeLx - eyeRw - 4f, eyeY - 13f, (eyeRw + 4f) * 2f, 26f, 8f, Color.argb(40, 186, 230, 253), frameCol, 2.8f)
            drawRR(canvas, eyeRx - eyeRw - 4f, eyeY - 13f, (eyeRw + 4f) * 2f, 26f, 8f, Color.argb(40, 186, 230, 253), frameCol, 2.8f)
            drawLine(canvas, eyeLx + eyeRw + 4f, eyeY - 2f, eyeRx - eyeRw - 4f, eyeY - 2f, frameCol, 2.6f)
        }

        // Animated blue teardrop streaks (1.1s fade loop during crying/sad/emotional beats)
        if (action == CharacterAction.CRY || emotion == CharacterEmotion.SAD || (isFolk && emotion == CharacterEmotion.EMOTIONAL)) {
            val p1 = (t / 1.1f) % 1f
            val p2 = ((t / 1.1f) + 0.52f) % 1f
            val col1 = withAlpha(if (isFolk) BanglaFolkStyle.TEAR_BLUE else Color.rgb(96, 165, 250), 1f - p1 * 0.85f)
            val col2 = withAlpha(if (isFolk) BanglaFolkStyle.TEAR_BLUE else Color.rgb(96, 165, 250), 1f - p2 * 0.85f)
            drawEll(canvas, eyeLx - 3f, eyeY + 14f + p1 * 34f, 4.0f, 6.2f, col1)
            drawEll(canvas, eyeRx + 3f, eyeY + 14f + p2 * 34f, 4.0f, 6.2f, col2)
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
            drawMouth(canvas, t, isSpeaking, audioAmp, emotion, action, outCol, isFolk)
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
        outCol: Int,
        isFolk: Boolean = false
    ) {
        val mouthY = if (isFolk) 33f else 30f
        val env = when {
            audioAmp >= 0f && isSpeaking -> audioAmp.coerceIn(0.15f, 1f)
            isSpeaking -> if (isFolk) (if (sin(t * 17f) > 0f) 0.72f else 0f) else abs(sin(t * 14.5f) * 0.65f + sin(t * 23f) * 0.35f).coerceIn(0.12f, 1f)
            action == CharacterAction.LAUGH -> abs(sin(t * 12f)).coerceIn(0.4f, 1f)
            else -> 0f
        }

        if (env > 0.16f) {
            if (isFolk) {
                val openH = 5f + env * 11f
                val openW = 12f + env * 6f
                drawEll(canvas, 0f, mouthY, openW, openH, Color.rgb(127, 29, 29), outCol, 2.4f)
            } else {
                // Natural proportioned talking mouth without oversized D-grin tooth bar
                val openH = 3.8f + env * 6.8f
                val openW = 9.5f + env * 4.5f
                drawEll(canvas, 0f, mouthY + 1f, openW, openH, Color.rgb(112, 34, 38), Color.rgb(74, 28, 28), 1.9f)
                if (env > 0.42f) {
                    drawRR(canvas, -openW * 0.56f, mouthY + 1f - openH + 1.2f, openW * 1.12f, 2.8f, 1.5f, Color.rgb(250, 248, 244))
                }
                drawEll(canvas, 0f, mouthY + 1f + openH * 0.44f, openW * 0.44f, openH * 0.30f, Color.rgb(208, 96, 114))
            }
        } else {
            val path = Path()
            when (emotion) {
                CharacterEmotion.HAPPY, CharacterEmotion.EXCITED -> {
                    path.moveTo(-12f, mouthY - 1f)
                    path.quadTo(0f, mouthY + (if (isFolk) 11f else 8f), 12f, mouthY - 1f)
                }
                CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL, CharacterEmotion.ANGRY -> {
                    path.moveTo(-10.5f, mouthY + 4f)
                    path.quadTo(0f, mouthY - 4f, 10.5f, mouthY + 4f)
                }
                CharacterEmotion.SURPRISE, CharacterEmotion.FEAR -> {
                    drawEll(canvas, 0f, mouthY + 1f, 5.8f, 6.6f, Color.rgb(112, 34, 38), outCol, 2.0f)
                    return
                }
                CharacterEmotion.NORMAL -> {
                    path.moveTo(-9.5f, mouthY)
                    path.quadTo(0f, mouthY + 2.5f, 9.5f, mouthY)
                }
            }
            strokePaint.color = if (isFolk) outCol else Color.rgb(88, 38, 34)
            strokePaint.strokeWidth = if (isFolk) 3f else 2.5f
            canvas.drawPath(path, strokePaint)
        }
    }
}
