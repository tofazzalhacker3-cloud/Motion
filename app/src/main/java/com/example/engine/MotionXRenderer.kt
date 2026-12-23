package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.example.data.MotionXCatalog
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure native Android Canvas renderer for BOTH 2D Cartoon Animation and Kinetic Text Motion.
 * Used identically for 60fps Jetpack Compose preview AND Hardware-Accelerated MP4 Export.
 */
object MotionXRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun sceneIndexAtTime(project: ProjectDocument, timeSec: Float): Int {
        val durations = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map { it.durationSec }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map { it.durationSec }
        }
        if (durations.isEmpty()) return 0
        var cursor = 0f
        for (i in durations.indices) {
            cursor += durations[i]
            if (timeSec < cursor) return i
        }
        return durations.lastIndex
    }

    fun sceneStartTime(project: ProjectDocument, index: Int): Float {
        val durations = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map { it.durationSec }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map { it.durationSec }
        }
        var sum = 0f
        for (i in 0 until index.coerceIn(0, durations.size)) {
            sum += durations[i]
        }
        return sum
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: ProjectDocument,
        timeSec: Float,
        customCharacters: List<CharacterRig> = emptyList(),
        audioAmplitude: Float = -1f
    ) {
        if (width <= 0 || height <= 0) return
        when (project.mode) {
            VideoMode.CARTOON_2D -> drawCartoonFrame(
                canvas, width.toFloat(), height.toFloat(), project, timeSec, customCharacters, audioAmplitude
            )
            VideoMode.TEXT_MOTION -> drawTextMotionFrame(
                canvas, width.toFloat(), height.toFloat(), project, timeSec
            )
        }
    }

    // =========================================================================
    // 1. 2D CARTOON ENGINE
    // =========================================================================

    private fun drawCartoonFrame(
        canvas: Canvas,
        w: Float,
        h: Float,
        project: ProjectDocument,
        timeSec: Float,
        customCharacters: List<CharacterRig>,
        audioAmplitude: Float
    ) {
        val scenes = project.cartoonScenes
        if (scenes.isEmpty()) {
            drawEmptyStage(canvas, w, h, "Create or load a story to preview")
            return
        }

        var cursor = 0f
        var activeIdx = scenes.lastIndex
        var localT = 0f
        for (i in scenes.indices) {
            val dur = scenes[i].durationSec.coerceAtLeast(0.5f)
            if (timeSec < cursor + dur || i == scenes.lastIndex) {
                activeIdx = i
                localT = (timeSec - cursor).coerceIn(0f, dur)
                break
            }
            cursor += dur
        }

        val sc = scenes[activeIdx]
        val progress = (localT / sc.durationSec.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
        val bg = MotionXCatalog.backgrounds.firstOrNull { it.id == sc.bgId } ?: MotionXCatalog.backgrounds.first()
        val tod = if (sc.timeOfDay != TimeOfDay.DAY) sc.timeOfDay else project.timeOfDay

        canvas.save()

        // Camera transformation
        val baseZoom = sc.cameraShot.zoomMultiplier
        val zoom = when (sc.cameraMove) {
            CameraMove.ZOOM_IN, CameraMove.AUTO -> baseZoom * (1.0f + 0.08f * progress)
            CameraMove.ZOOM_OUT -> baseZoom * (1.10f - 0.08f * progress)
            else -> baseZoom
        }
        val panX = when (sc.cameraMove) {
            CameraMove.PAN -> (progress - 0.5f) * w * 0.08f
            CameraMove.TRACKING -> sin(progress * PI).toFloat() * w * 0.04f
            else -> 0f
        }
        val focusX = if (sc.cameraShot == CameraShot.CLOSEUP && sc.actors.isNotEmpty()) {
            val speakerActor = sc.actors.firstOrNull { it.name.equals(sc.speaker, true) || it.action == CharacterAction.TALK }
                ?: sc.actors.first()
            w * speakerActor.x
        } else w * 0.5f
        val focusY = if (sc.cameraShot == CameraShot.CLOSEUP) h * 0.48f else h * 0.55f

        canvas.translate(focusX - panX, focusY)
        canvas.scale(zoom, zoom)
        canvas.translate(-focusX, -focusY)

        // Draw Background Scenery
        drawBackground(canvas, w, h, bg, tod, timeSec, project.artLook)

        val groundY = h * 0.78f

        // Draw Vehicles & Animals behind characters
        sc.vehicles.forEachIndexed { idx, v ->
            drawVehicle(canvas, w * (0.22f + idx * 0.45f), groundY, min(w, h) * 0.14f, v, timeSec)
        }
        sc.animals.forEachIndexed { idx, a ->
            drawAnimal(canvas, w * (0.76f - idx * 0.25f), groundY, min(w, h) * 0.08f, a, timeSec)
        }

        // Draw Characters
        val charHeight = min(w * 0.46f, h * 0.44f)
        val allRigs = customCharacters + MotionXCatalog.characters
        sc.actors.forEachIndexed { idx, actor ->
            val rig = allRigs.firstOrNull { it.id == actor.id }
                ?: MotionXCatalog.findCharacterByNameOrId(actor.name)
            val isSpeaking = !sc.isTitleCard && (
                actor.action == CharacterAction.TALK ||
                    actor.name.equals(sc.speaker, true)
                )
            val mouthOpen = if (isSpeaking) {
                if (audioAmplitude >= 0f) audioAmplitude.coerceIn(0.1f, 1f)
                else (0.35f + 0.55f * abs(sin((timeSec + idx * 0.3f) * 9.5f)))
            } else 0f

            val ax = when (actor.action) {
                CharacterAction.WALK -> (w * actor.x + sin(progress * PI).toFloat() * w * 0.06f)
                CharacterAction.RUN -> (w * actor.x + (progress - 0.5f) * w * 0.22f)
                else -> w * actor.x
            }.coerceIn(w * 0.10f, w * 0.90f)

            drawCharacterRig(
                canvas = canvas,
                cx = ax,
                groundY = groundY * actor.y,
                charH = charHeight * actor.scale,
                rig = rig,
                action = actor.action,
                emotion = actor.emotion,
                facingLeft = actor.facingLeft,
                mouthOpen = mouthOpen,
                timeSec = timeSec + idx * 0.9f,
                artLook = project.artLook
            )
        }

        // Rain particles if RAIN mood
        if (tod == TimeOfDay.RAIN) {
            drawRainOverlay(canvas, w, h, timeSec)
        }

        canvas.restore()

        // Camera effects (Sepia / Warm / Vignette)
        drawCameraEffect(canvas, w, h, sc.cameraEffect)

        // Motion Graphic Floating Panel (if present)
        sc.motionGraphic?.let { mg ->
            drawMotionGraphicOverlay(canvas, w, h, mg, progress)
        }

        // Title Card / Chapter Badge
        if (sc.isTitleCard) {
            drawTitleCardOverlay(canvas, w, h, sc.text, progress)
        } else if (sc.chapter.isNotBlank()) {
            drawChapterBadge(canvas, w, h, sc.chapter)
        }

        // Speaker & Emotion Pill (subtle top-left indicator)
        if (!sc.isTitleCard && sc.speaker.isNotBlank()) {
            drawTopSpeakerPill(canvas, w, h, sc.speaker, sc.emotion)
        }

        // Safe Subtitles
        if (project.subtitleEnabled && !sc.isTitleCard && sc.text.isNotBlank()) {
            drawSubtitle(canvas, w, h, sc.text, sc.speaker, project.subtitleStyle, progress)
        }
    }

    private fun drawBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        bg: BackgroundSpec,
        tod: TimeOfDay,
        timeSec: Float,
        artLook: ArtLook
    ) {
        val skyTop = when (tod) {
            TimeOfDay.NIGHT -> Color.rgb(10, 16, 44)
            TimeOfDay.SUNSET -> Color.rgb(234, 88, 12)
            TimeOfDay.DAWN -> Color.rgb(129, 140, 248)
            TimeOfDay.RAIN -> Color.rgb(51, 65, 85)
            TimeOfDay.DAY -> bg.skyTop.toArgb()
        }
        val skyBottom = when (tod) {
            TimeOfDay.NIGHT -> Color.rgb(30, 27, 75)
            TimeOfDay.SUNSET -> Color.rgb(253, 224, 71)
            TimeOfDay.DAWN -> Color.rgb(253, 186, 116)
            TimeOfDay.RAIN -> Color.rgb(100, 116, 139)
            TimeOfDay.DAY -> bg.skyBottom.toArgb()
        }

        fillPaint.shader = LinearGradient(0f, 0f, 0f, h * 0.78f, skyTop, skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        if (bg.isIndoor) {
            // Indoor walls + floor
            fillPaint.color = Color.argb(40, 0, 0, 0)
            canvas.drawRect(0f, h * 0.74f, w, h, fillPaint)
            fillPaint.color = bg.groundColor.toArgb()
            canvas.drawRect(0f, h * 0.76f, w, h, fillPaint)

            // Wall wainscoting & window
            fillPaint.color = Color.argb(55, 255, 255, 255)
            canvas.drawRoundRect(RectF(w * 0.12f, h * 0.16f, w * 0.36f, h * 0.42f), 14f, 14f, fillPaint)
            strokePaint.color = bg.accentColor.toArgb()
            strokePaint.strokeWidth = 6f
            canvas.drawRoundRect(RectF(w * 0.12f, h * 0.16f, w * 0.36f, h * 0.42f), 14f, 14f, strokePaint)
            canvas.drawLine(w * 0.24f, h * 0.16f, w * 0.24f, h * 0.42f, strokePaint)
            canvas.drawLine(w * 0.12f, h * 0.29f, w * 0.36f, h * 0.29f, strokePaint)

            if (bg.id == "classroom") {
                fillPaint.color = Color.rgb(20, 83, 45)
                canvas.drawRoundRect(RectF(w * 0.44f, h * 0.16f, w * 0.88f, h * 0.44f), 12f, 12f, fillPaint)
                strokePaint.color = Color.rgb(146, 64, 14)
                strokePaint.strokeWidth = 8f
                canvas.drawRoundRect(RectF(w * 0.44f, h * 0.16f, w * 0.88f, h * 0.44f), 12f, 12f, strokePaint)
            }
        } else {
            // Outdoor celestial body
            if (tod == TimeOfDay.NIGHT || bg.isNight) {
                fillPaint.color = Color.argb(180, 255, 255, 255)
                for (i in 0..18) {
                    val sx = ((i * 197 + 43) % 100) / 100f * w
                    val sy = ((i * 113 + 19) % 45) / 100f * h
                    val twinkle = 2f + 1.4f * sin(timeSec * 2.4f + i)
                    canvas.drawCircle(sx, sy, twinkle, fillPaint)
                }
                fillPaint.color = Color.rgb(254, 240, 138)
                canvas.drawCircle(w * 0.80f, h * 0.16f, min(w, h) * 0.06f, fillPaint)
            } else {
                fillPaint.color = Color.argb(210, 253, 224, 71)
                canvas.drawCircle(w * 0.82f, h * 0.16f, min(w, h) * 0.065f, fillPaint)
                // Drifting clouds
                fillPaint.color = Color.argb(175, 255, 255, 255)
                val drift = (timeSec * 14f) % (w * 1.4f) - w * 0.2f
                drawCloud(canvas, drift, h * 0.16f, min(w, h) * 0.08f)
                drawCloud(canvas, ((drift + w * 0.55f) % (w * 1.2f)), h * 0.24f, min(w, h) * 0.06f)
            }

            // Distant hills
            fillPaint.color = Color.argb(90, 15, 23, 42)
            val hill = Path().apply {
                moveTo(0f, h * 0.76f)
                quadTo(w * 0.25f, h * 0.54f, w * 0.55f, h * 0.70f)
                quadTo(w * 0.82f, h * 0.56f, w, h * 0.72f)
                lineTo(w, h * 0.80f)
                lineTo(0f, h * 0.80f)
                close()
            }
            canvas.drawPath(hill, fillPaint)

            // Context structure (School / Shop / Cottage / City skyline)
            when (bg.id) {
                "city_street", "station", "office" -> {
                    fillPaint.color = Color.rgb(51, 65, 85)
                    canvas.drawRect(w * 0.06f, h * 0.36f, w * 0.24f, h * 0.76f, fillPaint)
                    canvas.drawRect(w * 0.72f, h * 0.30f, w * 0.94f, h * 0.76f, fillPaint)
                    fillPaint.color = Color.rgb(253, 224, 71)
                    for (r in 0..3) {
                        canvas.drawRect(w * 0.10f, h * (0.42f + r * 0.07f), w * 0.14f, h * (0.46f + r * 0.07f), fillPaint)
                        canvas.drawRect(w * 0.78f, h * (0.36f + r * 0.08f), w * 0.84f, h * (0.41f + r * 0.08f), fillPaint)
                    }
                }
                "river", "bridge" -> {
                    fillPaint.color = Color.rgb(14, 116, 144)
                    canvas.drawRect(0f, h * 0.70f, w, h * 0.82f, fillPaint)
                    strokePaint.color = Color.argb(120, 224, 242, 254)
                    strokePaint.strokeWidth = 3f
                    val waveShift = sin(timeSec * 2.5f) * 14f
                    canvas.drawLine(w * 0.1f + waveShift, h * 0.74f, w * 0.35f + waveShift, h * 0.74f, strokePaint)
                    canvas.drawLine(w * 0.55f - waveShift, h * 0.77f, w * 0.85f - waveShift, h * 0.77f, strokePaint)
                }
                else -> {
                    // Cozy village cottage / school building + tree
                    fillPaint.color = Color.rgb(226, 232, 240)
                    canvas.drawRect(w * 0.08f, h * 0.52f, w * 0.34f, h * 0.76f, fillPaint)
                    val roof = Path().apply {
                        moveTo(w * 0.05f, h * 0.53f)
                        lineTo(w * 0.21f, h * 0.40f)
                        lineTo(w * 0.37f, h * 0.53f)
                        close()
                    }
                    fillPaint.color = bg.accentColor.toArgb()
                    canvas.drawPath(roof, fillPaint)
                    // Door
                    fillPaint.color = Color.rgb(120, 53, 15)
                    canvas.drawRect(w * 0.18f, h * 0.62f, w * 0.25f, h * 0.76f, fillPaint)
                    // Tree on right
                    fillPaint.color = Color.rgb(101, 67, 33)
                    canvas.drawRect(w * 0.83f, h * 0.54f, w * 0.87f, h * 0.77f, fillPaint)
                    fillPaint.color = Color.rgb(22, 163, 74)
                    canvas.drawCircle(w * 0.85f, h * 0.48f, min(w, h) * 0.10f, fillPaint)
                    canvas.drawCircle(w * 0.79f, h * 0.52f, min(w, h) * 0.07f, fillPaint)
                }
            }

            // Ground plane
            fillPaint.color = bg.groundColor.toArgb()
            canvas.drawRect(0f, h * 0.76f, w, h, fillPaint)
            fillPaint.color = Color.argb(35, 0, 0, 0)
            canvas.drawRect(0f, h * 0.76f, w, h * 0.775f, fillPaint)
        }

        if (artLook == ArtLook.SKETCH) {
            fillPaint.color = Color.argb(45, 250, 245, 235)
            canvas.drawRect(0f, 0f, w, h, fillPaint)
        }
    }

    private fun drawCloud(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r, fillPaint)
        canvas.drawCircle(cx - r * 0.8f, cy + r * 0.2f, r * 0.7f, fillPaint)
        canvas.drawCircle(cx + r * 0.8f, cy + r * 0.2f, r * 0.75f, fillPaint)
    }

    private fun drawCharacterRig(
        canvas: Canvas,
        cx: Float,
        groundY: Float,
        charH: Float,
        rig: CharacterRig,
        action: CharacterAction,
        emotion: CharacterEmotion,
        facingLeft: Boolean,
        mouthOpen: Float,
        timeSec: Float,
        artLook: ArtLook
    ) {
        val scaleMod = if (rig.isChild) 0.78f else 1.0f
        val h = charH * scaleMod
        val breath = sin(timeSec * 2.6f) * h * 0.01f
        val jumpOffset = when (action) {
            CharacterAction.LAUGH -> abs(sin(timeSec * 7f)) * h * 0.04f
            CharacterAction.RUN -> abs(sin(timeSec * 10f)) * h * 0.045f
            CharacterAction.WALK -> abs(sin(timeSec * 6f)) * h * 0.02f
            CharacterAction.SIT -> -h * 0.12f
            else -> 0f
        }

        canvas.save()
        canvas.translate(cx, groundY - jumpOffset)

        // Ground shadow
        fillPaint.color = Color.argb(65, 0, 0, 0)
        canvas.drawOval(RectF(-h * 0.18f, -h * 0.02f, h * 0.18f, h * 0.04f), fillPaint)

        if (facingLeft) canvas.scale(-1f, 1f)

        val headR = h * 0.145f
        val torsoH = h * 0.30f
        val torsoW = h * 0.22f
        val legH = h * 0.32f
        val hipY = -legH
        val shoulderY = hipY - torsoH + breath
        val headY = shoulderY - headR * 1.15f

        // Legs
        val stride = when (action) {
            CharacterAction.WALK -> sin(timeSec * 6f) * 26f
            CharacterAction.RUN -> sin(timeSec * 10f) * 42f
            else -> 0f
        }
        strokePaint.color = rig.pantsColor.toArgb()
        strokePaint.strokeWidth = h * 0.068f
        if (action == CharacterAction.SIT) {
            canvas.drawLine(-torsoW * 0.22f, hipY, torsoW * 0.35f, hipY + legH * 0.35f, strokePaint)
            canvas.drawLine(torsoW * 0.35f, hipY + legH * 0.35f, torsoW * 0.38f, 0f, strokePaint)
        } else {
            canvas.drawLine(-torsoW * 0.22f, hipY, -torsoW * 0.22f + stride, -h * 0.02f, strokePaint)
            canvas.drawLine(torsoW * 0.22f, hipY, torsoW * 0.22f - stride, -h * 0.02f, strokePaint)
        }

        // Shoes
        fillPaint.color = Color.rgb(30, 41, 59)
        canvas.drawOval(RectF(-torsoW * 0.32f + stride, -h * 0.04f, -torsoW * 0.04f + stride, 0f), fillPaint)
        canvas.drawOval(RectF(torsoW * 0.10f - stride, -h * 0.04f, torsoW * 0.38f - stride, 0f), fillPaint)

        // Torso / Outfit
        fillPaint.color = rig.shirtColor.toArgb()
        if (rig.outfitKind == OutfitKind.DRESS) {
            val dress = Path().apply {
                moveTo(-torsoW * 0.45f, shoulderY)
                lineTo(torsoW * 0.45f, shoulderY)
                lineTo(torsoW * 0.78f, hipY + legH * 0.35f)
                lineTo(-torsoW * 0.78f, hipY + legH * 0.35f)
                close()
            }
            canvas.drawPath(dress, fillPaint)
        } else {
            canvas.drawRoundRect(
                RectF(-torsoW * 0.52f, shoulderY, torsoW * 0.52f, hipY + h * 0.04f),
                18f, 18f, fillPaint
            )
        }

        if (artLook != ArtLook.FLAT) {
            strokePaint.color = Color.argb(60, 15, 23, 42)
            strokePaint.strokeWidth = 3f
            canvas.drawRoundRect(
                RectF(-torsoW * 0.52f, shoulderY, torsoW * 0.52f, hipY + h * 0.04f),
                18f, 18f, strokePaint
            )
        }

        // Arms
        val armWave = when (action) {
            CharacterAction.WAVE -> sin(timeSec * 8f) * 32f - 65f
            CharacterAction.TALK -> sin(timeSec * 5f) * 18f - 18f
            CharacterAction.POINT -> -50f
            CharacterAction.PRAY, CharacterAction.BEG -> -42f
            CharacterAction.CRY -> -55f
            else -> -stride * 0.6f
        }
        strokePaint.color = rig.skinColor.toArgb()
        strokePaint.strokeWidth = h * 0.052f
        // Back arm
        canvas.drawLine(-torsoW * 0.48f, shoulderY + h * 0.03f, -torsoW * 0.72f, shoulderY + h * 0.22f, strokePaint)
        // Active front arm
        val handX = torsoW * 0.75f + cos(armWave * PI / 180.0).toFloat() * h * 0.14f
        val handY = shoulderY + h * 0.12f + sin(armWave * PI / 180.0).toFloat() * h * 0.16f
        canvas.drawLine(torsoW * 0.48f, shoulderY + h * 0.03f, handX, handY, strokePaint)

        // Phone prop if talking on phone
        if (action == CharacterAction.PHONE) {
            fillPaint.color = Color.rgb(15, 23, 42)
            canvas.drawRoundRect(RectF(handX - 8f, handY - 16f, handX + 8f, handY + 4f), 4f, 4f, fillPaint)
        }

        // Neck & Head
        fillPaint.color = rig.skinColor.toArgb()
        canvas.drawRect(-headR * 0.24f, headY + headR * 0.6f, headR * 0.24f, shoulderY + 6f, fillPaint)
        canvas.drawCircle(0f, headY, headR, fillPaint)

        // Hair
        fillPaint.color = rig.hairColor.toArgb()
        val hairArc = RectF(-headR * 1.04f, headY - headR * 1.08f, headR * 1.04f, headY + headR * 0.6f)
        canvas.drawArc(hairArc, 185f, 170f, true, fillPaint)
        if (rig.isFemale) {
            canvas.drawRoundRect(
                RectF(-headR * 1.02f, headY - headR * 0.2f, -headR * 0.55f, headY + headR * 1.15f),
                12f, 12f, fillPaint
            )
        }

        if (rig.hasCap) {
            fillPaint.color = rig.shirtColor.toArgb()
            canvas.drawArc(
                RectF(-headR * 1.08f, headY - headR * 1.16f, headR * 1.08f, headY - headR * 0.1f),
                180f, 180f, true, fillPaint
            )
            canvas.drawRect(0f, headY - headR * 0.64f, headR * 1.35f, headY - headR * 0.45f, fillPaint)
        }

        // Eyes & Blink
        val blink = ((timeSec % 3.8f) > 3.65f)
        val eyeY = headY - headR * 0.08f
        val eyeX1 = headR * 0.12f
        val eyeX2 = headR * 0.54f
        if (blink || action == CharacterAction.SLEEP) {
            strokePaint.color = Color.rgb(30, 27, 75)
            strokePaint.strokeWidth = 3f
            canvas.drawLine(eyeX1 - 6f, eyeY, eyeX1 + 6f, eyeY, strokePaint)
            canvas.drawLine(eyeX2 - 6f, eyeY, eyeX2 + 6f, eyeY, strokePaint)
        } else {
            fillPaint.color = Color.WHITE
            val eyeSize = if (emotion == CharacterEmotion.SURPRISE || emotion == CharacterEmotion.FEAR) headR * 0.19f else headR * 0.15f
            canvas.drawCircle(eyeX1, eyeY, eyeSize, fillPaint)
            canvas.drawCircle(eyeX2, eyeY, eyeSize, fillPaint)
            fillPaint.color = Color.rgb(15, 23, 42)
            canvas.drawCircle(eyeX1 + 2f, eyeY, eyeSize * 0.55f, fillPaint)
            canvas.drawCircle(eyeX2 + 2f, eyeY, eyeSize * 0.55f, fillPaint)
        }

        // Eyebrows based on emotion
        strokePaint.color = rig.hairColor.toArgb()
        strokePaint.strokeWidth = 3.5f
        val browTilt = when (emotion) {
            CharacterEmotion.ANGRY -> 7f
            CharacterEmotion.SAD, CharacterEmotion.EMOTIONAL, CharacterEmotion.FEAR -> -6f
            else -> 0f
        }
        canvas.drawLine(eyeX1 - 8f, eyeY - headR * 0.24f - browTilt, eyeX1 + 8f, eyeY - headR * 0.24f + browTilt, strokePaint)
        canvas.drawLine(eyeX2 - 8f, eyeY - headR * 0.24f + browTilt, eyeX2 + 8f, eyeY - headR * 0.24f - browTilt, strokePaint)

        // Glasses
        if (rig.hasGlasses) {
            strokePaint.color = Color.rgb(51, 65, 85)
            strokePaint.strokeWidth = 2.8f
            canvas.drawCircle(eyeX1, eyeY, headR * 0.21f, strokePaint)
            canvas.drawCircle(eyeX2, eyeY, headR * 0.21f, strokePaint)
            canvas.drawLine(eyeX1 + headR * 0.21f, eyeY, eyeX2 - headR * 0.21f, eyeY, strokePaint)
        }

        // Tears if crying
        if (action == CharacterAction.CRY || emotion == CharacterEmotion.SAD) {
            fillPaint.color = Color.argb(190, 56, 189, 248)
            val tearDrop = (timeSec * 25f) % (headR * 0.5f)
            canvas.drawCircle(eyeX2, eyeY + headR * 0.22f + tearDrop, 3.5f, fillPaint)
        }

        // Mouth (Lip-sync + Emotion)
        val mouthY = headY + headR * 0.42f
        val mouthX = headR * 0.34f
        if (mouthOpen > 0.08f) {
            fillPaint.color = Color.rgb(127, 29, 29)
            val mh = headR * (0.08f + 0.16f * mouthOpen)
            canvas.drawOval(RectF(mouthX - headR * 0.16f, mouthY - mh, mouthX + headR * 0.16f, mouthY + mh), fillPaint)
        } else {
            strokePaint.color = Color.rgb(127, 29, 29)
            strokePaint.strokeWidth = 3.5f
            when (emotion) {
                CharacterEmotion.HAPPY, CharacterEmotion.EXCITED -> {
                    canvas.drawArc(RectF(mouthX - 10f, mouthY - 8f, mouthX + 10f, mouthY + 8f), 10f, 160f, false, strokePaint)
                }
                CharacterEmotion.SAD, CharacterEmotion.EMOTIONAL, CharacterEmotion.FEAR -> {
                    canvas.drawArc(RectF(mouthX - 9f, mouthY - 2f, mouthX + 9f, mouthY + 12f), 200f, 140f, false, strokePaint)
                }
                CharacterEmotion.SURPRISE -> {
                    canvas.drawCircle(mouthX, mouthY, 5f, strokePaint)
                }
                else -> {
                    canvas.drawLine(mouthX - 8f, mouthY, mouthX + 8f, mouthY, strokePaint)
                }
            }
        }

        canvas.restore()
    }

    private fun drawAnimal(canvas: Canvas, cx: Float, groundY: Float, size: Float, name: String, timeSec: Float) {
        val bob = abs(sin(timeSec * 4f)) * size * 0.1f
        canvas.save()
        canvas.translate(cx, groundY - bob)
        fillPaint.color = when {
            "cow" in name.lowercase() -> Color.rgb(241, 245, 249)
            "chicken" in name.lowercase() -> Color.rgb(245, 158, 11)
            "cat" in name.lowercase() -> Color.rgb(251, 146, 60)
            else -> Color.rgb(180, 83, 9)
        }
        canvas.drawOval(RectF(-size * 0.7f, -size * 0.9f, size * 0.7f, -size * 0.25f), fillPaint)
        canvas.drawCircle(size * 0.65f, -size * 0.85f, size * 0.32f, fillPaint)
        strokePaint.color = Color.rgb(51, 65, 85)
        strokePaint.strokeWidth = 4f
        canvas.drawLine(-size * 0.4f, -size * 0.3f, -size * 0.4f, 0f, strokePaint)
        canvas.drawLine(size * 0.4f, -size * 0.3f, size * 0.4f, 0f, strokePaint)
        canvas.restore()
    }

    private fun drawVehicle(canvas: Canvas, cx: Float, groundY: Float, size: Float, name: String, timeSec: Float) {
        canvas.save()
        canvas.translate(cx, groundY)
        fillPaint.color = Color.rgb(220, 38, 38)
        canvas.drawRoundRect(RectF(-size * 0.9f, -size * 0.85f, size * 0.9f, -size * 0.22f), 14f, 14f, fillPaint)
        fillPaint.color = Color.rgb(15, 23, 42)
        canvas.drawCircle(-size * 0.55f, -size * 0.2f, size * 0.22f, fillPaint)
        canvas.drawCircle(size * 0.55f, -size * 0.2f, size * 0.22f, fillPaint)
        canvas.restore()
    }

    private fun drawRainOverlay(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
        strokePaint.color = Color.argb(125, 186, 230, 253)
        strokePaint.strokeWidth = 2.4f
        for (i in 0..35) {
            val rx = ((i * 89 + 17) % 100) / 100f * w
            val ry = (((i * 67) / 100f + timeSec * 1.4f) % 1.0f) * h
            canvas.drawLine(rx, ry, rx - 8f, ry + 24f, strokePaint)
        }
    }

    private fun drawCameraEffect(canvas: Canvas, w: Float, h: Float, effect: CameraEffect) {
        when (effect) {
            CameraEffect.SEPIA -> {
                fillPaint.color = Color.argb(55, 180, 120, 40)
                canvas.drawRect(0f, 0f, w, h, fillPaint)
            }
            CameraEffect.WARM -> {
                fillPaint.color = Color.argb(32, 251, 146, 60)
                canvas.drawRect(0f, 0f, w, h, fillPaint)
            }
            CameraEffect.VIGNETTE, CameraEffect.DOF -> {
                strokePaint.color = Color.argb(90, 0, 0, 0)
                strokePaint.strokeWidth = min(w, h) * 0.08f
                canvas.drawRect(0f, 0f, w, h, strokePaint)
            }
            CameraEffect.NONE -> Unit
        }
    }

    private fun drawMotionGraphicOverlay(canvas: Canvas, w: Float, h: Float, mg: MotionGraphicCard, progress: Float) {
        val alpha = ((progress * 5f).coerceIn(0f, 1f) * 235).toInt()
        val cardW = w * 0.44f
        val left = w * 0.52f
        val top = h * 0.14f
        val rect = RectF(left, top, left + cardW, top + h * 0.28f)

        fillPaint.color = Color.argb(alpha, 15, 23, 42)
        canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
        strokePaint.color = Color.argb(alpha, 255, 183, 3)
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(rect, 18f, 18f, strokePaint)

        textPaint.color = Color.argb(alpha, 255, 183, 3)
        textPaint.textSize = min(w, h) * 0.032f
        textPaint.textAlign = Paint.Align.LEFT
        val header = mg.panelTitle.ifBlank { mg.headline }
        canvas.drawText(header.take(26), left + 18f, top + 36f, textPaint)

        if (mg.moneyBadge.isNotBlank()) {
            textPaint.color = Color.argb(alpha, 52, 211, 153)
            textPaint.textSize = min(w, h) * 0.042f
            canvas.drawText(mg.moneyBadge, left + 18f, top + 78f, textPaint)
        }

        var rowY = top + 112f
        textPaint.textSize = min(w, h) * 0.026f
        mg.rows.take(3).forEach { (sym, label, valStr) ->
            textPaint.color = Color.argb(alpha, 226, 232, 240)
            canvas.drawText("$sym $label: $valStr", left + 18f, rowY, textPaint)
            rowY += min(w, h) * 0.038f
        }

        if (mg.chartValues.isNotEmpty()) {
            val barBaseY = rect.bottom - 20f
            val maxBarH = rect.height() * 0.48f
            val barW = (cardW - 44f) / (mg.chartValues.size * 1.4f)
            mg.chartValues.forEachIndexed { idx, (lbl, v) ->
                val bx = left + 22f + idx * barW * 1.35f
                val bh = maxBarH * v.coerceIn(0.1f, 1f) * min(1f, progress * 2.2f)
                fillPaint.color = Color.argb(alpha, 56, 189, 248)
                canvas.drawRoundRect(RectF(bx, barBaseY - bh, bx + barW, barBaseY), 6f, 6f, fillPaint)
                textPaint.color = Color.argb(alpha, 203, 213, 225)
                textPaint.textSize = min(w, h) * 0.02f
                canvas.drawText(lbl, bx, barBaseY + 14f, textPaint)
            }
        }
    }

    private fun drawTitleCardOverlay(canvas: Canvas, w: Float, h: Float, title: String, progress: Float) {
        val alpha = (sin(min(1f, progress * 1.4f) * PI).toFloat().coerceIn(0.4f, 1f) * 255).toInt()
        fillPaint.color = Color.argb(170, 11, 16, 38)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        drawCenteredWrappedText(
            canvas, title, w * 0.5f, h * 0.48f, w * 0.84f,
            min(w, h) * 0.072f, Color.argb(alpha, 255, 183, 3)
        )
    }

    private fun drawChapterBadge(canvas: Canvas, w: Float, h: Float, chapter: String) {
        val pillW = min(w * 0.72f, chapter.length * min(w, h) * 0.025f + 56f)
        val rect = RectF((w - pillW) / 2f, h * 0.42f, (w + pillW) / 2f, h * 0.52f)
        fillPaint.color = Color.argb(225, 23, 31, 71)
        canvas.drawRoundRect(rect, 32f, 32f, fillPaint)
        strokePaint.color = Color.rgb(255, 183, 3)
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(rect, 32f, 32f, strokePaint)
        drawCenteredWrappedText(canvas, chapter, w * 0.5f, rect.centerY(), pillW - 32f, min(w, h) * 0.038f, Color.WHITE)
    }

    private fun drawTopSpeakerPill(canvas: Canvas, w: Float, h: Float, speaker: String, emotion: CharacterEmotion) {
        val label = "$speaker • ${emotion.label}"
        textPaint.textSize = min(w, h) * 0.026f
        val tw = textPaint.measureText(label)
        val pill = RectF(20f, 20f, min(w - 20f, 20f + tw + 34f), 20f + min(w, h) * 0.056f)
        fillPaint.color = Color.argb(170, 11, 16, 38)
        canvas.drawRoundRect(pill, 24f, 24f, fillPaint)
        textPaint.color = Color.rgb(255, 214, 10)
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(label, pill.left + 16f, pill.centerY() + textPaint.textSize * 0.35f, textPaint)
    }

    private fun drawSubtitle(
        canvas: Canvas,
        w: Float,
        h: Float,
        text: String,
        speaker: String,
        style: SubtitleStyle,
        progress: Float
    ) {
        val displayLine = if (speaker.isNotBlank() && !speaker.equals("Narrator", true)) {
            "$speaker: $text"
        } else text

        val boxW = w * 0.88f
        val fontSize = min(w, h) * 0.036f
        textPaint.textSize = fontSize
        textPaint.color = Color.WHITE
        val layout = StaticLayout.Builder.obtain(displayLine, 0, displayLine.length, textPaint, boxW.toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.1f)
            .build()

        val padX = 24f
        val padY = 14f
        val bottomMargin = h * 0.05f
        val rectTop = (h - bottomMargin - layout.height - padY * 2).coerceAtLeast(h * 0.62f)
        val rect = RectF((w - boxW) / 2f - padX, rectTop, (w + boxW) / 2f + padX, rectTop + layout.height + padY * 2)

        when (style) {
            SubtitleStyle.MINIMAL -> Unit
            SubtitleStyle.PILL -> {
                fillPaint.color = Color.argb(200, 17, 24, 39)
                canvas.drawRoundRect(rect, 36f, 36f, fillPaint)
            }
            SubtitleStyle.BOX -> {
                fillPaint.color = Color.argb(235, 0, 0, 0)
                canvas.drawRect(rect, fillPaint)
            }
            SubtitleStyle.CINEMATIC -> {
                fillPaint.color = Color.BLACK
                canvas.drawRect(0f, h - layout.height - bottomMargin - padY * 2, w, h, fillPaint)
            }
            SubtitleStyle.KARAOKE -> {
                fillPaint.color = Color.argb(215, 23, 31, 71)
                canvas.drawRoundRect(rect, 20f, 20f, fillPaint)
                strokePaint.color = Color.rgb(255, 183, 3)
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(rect, 20f, 20f, strokePaint)
            }
            SubtitleStyle.CLASSIC -> {
                fillPaint.color = Color.argb(190, 11, 16, 38)
                canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
            }
        }

        canvas.save()
        canvas.translate((w - boxW) / 2f, rectTop + padY)
        layout.draw(canvas)
        canvas.restore()

        if (style == SubtitleStyle.KARAOKE) {
            fillPaint.color = Color.rgb(255, 214, 10)
            canvas.drawRect(rect.left + 12f, rect.bottom - 5f, rect.left + 12f + (rect.width() - 24f) * progress, rect.bottom - 1f, fillPaint)
        }
    }

    // =========================================================================
    // 2. KINETIC TEXT MOTION ENGINE
    // =========================================================================

    private fun drawTextMotionFrame(
        canvas: Canvas,
        w: Float,
        h: Float,
        project: ProjectDocument,
        timeSec: Float
    ) {
        val scenes = project.textMotionScenes
        if (scenes.isEmpty()) {
            drawEmptyStage(canvas, w, h, "Write or load a Text Motion script")
            return
        }

        var cursor = 0f
        var activeIdx = scenes.lastIndex
        var localT = 0f
        for (i in scenes.indices) {
            val dur = scenes[i].durationSec.coerceAtLeast(0.5f)
            if (timeSec < cursor + dur || i == scenes.lastIndex) {
                activeIdx = i
                localT = (timeSec - cursor).coerceIn(0f, dur)
                break
            }
            cursor += dur
        }

        val sc = scenes[activeIdx]
        val progress = (localT / sc.durationSec.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
        val theme = project.textMotionTheme

        // Gradient Stage
        fillPaint.shader = LinearGradient(0f, 0f, w, h, theme.bgTop.toArgb(), theme.bgBottom.toArgb(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // Subtle atmospheric grid or glow
        strokePaint.color = Color.argb(28, 255, 255, 255)
        strokePaint.strokeWidth = 1.5f
        val step = min(w, h) * 0.12f
        var gx = 0f
        while (gx < w) {
            canvas.drawLine(gx, 0f, gx, h, strokePaint)
            gx += step
        }

        val enterScale = 0.90f + 0.10f * min(1f, progress * 3.5f)
        canvas.save()
        canvas.translate(w * 0.5f, h * 0.45f)
        canvas.scale(enterScale, enterScale)
        canvas.translate(-w * 0.5f, -h * 0.45f)

        val accentArgb = theme.accent.toArgb()
        val unit = min(w, h)

        // Optional Top Label Pill
        if (sc.label.isNotBlank()) {
            textPaint.textSize = unit * 0.030f
            val lw = textPaint.measureText(sc.label) + 42f
            val lRect = RectF((w - lw) / 2f, h * 0.14f, (w + lw) / 2f, h * 0.14f + unit * 0.064f)
            fillPaint.color = Color.argb(45, 255, 255, 255)
            canvas.drawRoundRect(lRect, 24f, 24f, fillPaint)
            strokePaint.color = accentArgb
            strokePaint.strokeWidth = 2.5f
            canvas.drawRoundRect(lRect, 24f, 24f, strokePaint)
            textPaint.color = accentArgb
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(sc.label, w * 0.5f, lRect.centerY() + textPaint.textSize * 0.35f, textPaint)
        }

        when (sc.type) {
            TextMotionBlockType.PROBLEM, TextMotionBlockType.SOLUTION -> {
                val isProblem = sc.type == TextMotionBlockType.PROBLEM
                val badgeColor = if (isProblem) Color.rgb(239, 68, 68) else Color.rgb(16, 185, 129)
                val symbol = if (isProblem) "✕" else "✓"
                val card = RectF(w * 0.10f, h * 0.28f, w * 0.90f, h * 0.62f)
                fillPaint.color = Color.argb(210, 15, 23, 42)
                canvas.drawRoundRect(card, 28f, 28f, fillPaint)
                strokePaint.color = badgeColor
                strokePaint.strokeWidth = 5f
                canvas.drawRoundRect(card, 28f, 28f, strokePaint)

                fillPaint.color = badgeColor
                canvas.drawCircle(w * 0.5f, card.top + unit * 0.08f, unit * 0.055f, fillPaint)
                textPaint.color = Color.WHITE
                textPaint.textSize = unit * 0.055f
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(symbol, w * 0.5f, card.top + unit * 0.098f, textPaint)

                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, card.centerY() + 20f, card.width() - 48f, unit * 0.056f, Color.WHITE)
                if (sc.highlight.isNotBlank()) {
                    drawCenteredWrappedText(canvas, sc.highlight, w * 0.5f, card.bottom - 38f, card.width() - 48f, unit * 0.036f, badgeColor)
                }
            }

            TextMotionBlockType.LIST, TextMotionBlockType.STEPS, TextMotionBlockType.GRID -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.23f, w * 0.86f, unit * 0.056f, accentArgb)
                val items = sc.items.ifEmpty { listOf("Step One", "Step Two", "Step Three") }
                var iy = h * 0.34f
                items.take(4).forEachIndexed { idx, item ->
                    val reveal = ((progress * items.size) - idx * 0.45f).coerceIn(0f, 1f)
                    val alpha = (reveal * 255).toInt()
                    val rowRect = RectF(w * 0.12f, iy, w * 0.88f, iy + unit * 0.09f)
                    fillPaint.color = Color.argb((alpha * 0.85f).toInt(), 15, 23, 42)
                    canvas.drawRoundRect(rowRect, 18f, 18f, fillPaint)
                    strokePaint.color = Color.argb(alpha, Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb))
                    strokePaint.strokeWidth = 2.5f
                    canvas.drawRoundRect(rowRect, 18f, 18f, strokePaint)

                    textPaint.color = Color.argb(alpha, 255, 255, 255)
                    textPaint.textSize = unit * 0.036f
                    textPaint.textAlign = Paint.Align.LEFT
                    val prefix = if (sc.type == TextMotionBlockType.STEPS) "${idx + 1}. " else "• "
                    canvas.drawText(prefix + item, rowRect.left + 24f, rowRect.centerY() + textPaint.textSize * 0.35f, textPaint)
                    iy += unit * 0.115f
                }
            }

            TextMotionBlockType.BARS -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.22f, w * 0.86f, unit * 0.052f, Color.WHITE)
                val items = sc.items.ifEmpty { listOf("Retention 85", "Clarity 92") }
                var by = h * 0.36f
                items.take(4).forEachIndexed { idx, item ->
                    val numMatch = Regex("(\\d+)").find(item)?.groupValues?.get(1)?.toFloatOrNull() ?: (60f + idx * 15f)
                    val frac = (numMatch / 100f).coerceIn(0.15f, 1f) * min(1f, progress * 1.8f)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = unit * 0.034f
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(item, w * 0.12f, by, textPaint)
                    fillPaint.color = Color.argb(60, 255, 255, 255)
                    canvas.drawRoundRect(RectF(w * 0.12f, by + 12f, w * 0.88f, by + 34f), 11f, 11f, fillPaint)
                    fillPaint.color = accentArgb
                    canvas.drawRoundRect(RectF(w * 0.12f, by + 12f, w * 0.12f + w * 0.76f * frac, by + 34f), 11f, 11f, fillPaint)
                    by += unit * 0.12f
                }
            }

            TextMotionBlockType.STICK -> {
                // Animated Golden Stick Figure scene
                val walkX = w * (0.28f + 0.44f * progress)
                val ground = h * 0.62f
                strokePaint.color = accentArgb
                strokePaint.strokeWidth = 6f
                canvas.drawLine(w * 0.14f, ground, w * 0.86f, ground, strokePaint)
                // Stick figure
                val stickH = unit * 0.22f
                canvas.drawCircle(walkX, ground - stickH, stickH * 0.16f, strokePaint)
                canvas.drawLine(walkX, ground - stickH * 0.84f, walkX, ground - stickH * 0.35f, strokePaint)
                val legSwing = sin(timeSec * 6f) * 18f
                canvas.drawLine(walkX, ground - stickH * 0.35f, walkX - legSwing, ground, strokePaint)
                canvas.drawLine(walkX, ground - stickH * 0.35f, walkX + legSwing, ground, strokePaint)
                canvas.drawLine(walkX, ground - stickH * 0.72f, walkX + 26f, ground - stickH * 0.56f, strokePaint)
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.26f, w * 0.84f, unit * 0.056f, Color.WHITE)
            }

            TextMotionBlockType.CTA -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.38f, w * 0.86f, unit * 0.062f, Color.WHITE)
                val badge = sc.highlight.ifBlank { "START" }
                val pulse = 1f + 0.05f * sin(timeSec * 6f)
                val btnW = min(w * 0.65f, unit * 0.46f) * pulse
                val btnH = unit * 0.11f * pulse
                val rect = RectF((w - btnW) / 2f, h * 0.54f - btnH / 2f, (w + btnW) / 2f, h * 0.54f + btnH / 2f)
                fillPaint.color = accentArgb
                canvas.drawRoundRect(rect, 40f, 40f, fillPaint)
                textPaint.color = Color.rgb(15, 23, 42)
                textPaint.textSize = unit * 0.044f
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(badge, w * 0.5f, rect.centerY() + textPaint.textSize * 0.35f, textPaint)
            }

            else -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.44f, w * 0.86f, unit * 0.068f, Color.WHITE)
                if (sc.highlight.isNotBlank()) {
                    val hw = min(w * 0.78f, textPaint.measureText(sc.highlight) + 56f)
                    val hRect = RectF((w - hw) / 2f, h * 0.58f, (w + hw) / 2f, h * 0.58f + unit * 0.10f)
                    fillPaint.color = accentArgb
                    canvas.drawRoundRect(hRect, 18f, 18f, fillPaint)
                    textPaint.color = Color.rgb(15, 23, 42)
                    textPaint.textSize = unit * 0.048f
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(sc.highlight, w * 0.5f, hRect.centerY() + textPaint.textSize * 0.35f, textPaint)
                }
            }
        }

        canvas.restore()

        if (project.subtitleEnabled && sc.subtitle.isNotBlank()) {
            drawSubtitle(canvas, w, h, sc.subtitle, "", SubtitleStyle.KARAOKE, progress)
        }
    }

    private fun drawCenteredWrappedText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        maxWidth: Float,
        fontSize: Float,
        color: Int
    ) {
        if (text.isBlank()) return
        textPaint.color = color
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.LEFT
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, maxWidth.toInt().coerceAtLeast(60))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.12f)
            .build()
        canvas.save()
        canvas.translate(cx - maxWidth / 2f, cy - layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawEmptyStage(canvas: Canvas, w: Float, h: Float, msg: String) {
        fillPaint.color = Color.rgb(11, 16, 38)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        drawCenteredWrappedText(canvas, msg, w * 0.5f, h * 0.5f, w * 0.8f, min(w, h) * 0.042f, Color.WHITE)
    }
}
