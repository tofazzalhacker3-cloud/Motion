package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.MotionXCatalog
import com.example.engine.render.AnimalsVehiclesRenderer
import com.example.engine.render.BackgroundRenderer
import com.example.engine.render.CharacterRenderer
import com.example.engine.render.MotionGraphicsRenderer
import com.example.engine.render.RenderPrimitives
import com.example.engine.render.TextMotionRenderer
import com.example.model.*
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure native Android Canvas renderer facade for BOTH 2D Cartoon Animation and Kinetic Text Motion.
 * Used identically for 60fps Jetpack Compose preview AND Hardware-Accelerated MP4 Export.
 */
object MotionXRenderer {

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
            VideoMode.TEXT_MOTION -> TextMotionRenderer.drawFrame(
                canvas, width.toFloat(), height.toFloat(), project, timeSec
            )
        }
    }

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
            RenderPrimitives.fillRect(canvas, 0f, 0f, w, h, Color.rgb(11, 16, 38))
            RenderPrimitives.drawCenteredWrappedText(
                canvas, "Add or generate scenes to preview", w * 0.5f, h * 0.5f, w * 0.8f, min(w, h) * 0.042f, Color.WHITE
            )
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
        val dur = sc.durationSec.coerceAtLeast(0.5f)
        val progress = (localT / dur).coerceIn(0f, 1f)
        val activeTimeOfDay = if (project.timeOfDay != TimeOfDay.DAY) project.timeOfDay else sc.timeOfDay

        // Camera Shot + Movement Transform
        val baseZoom = sc.cameraShot.zoomMultiplier
        val zoomDelta = when (sc.cameraMove) {
            CameraMove.ZOOM_IN -> 0.10f * progress
            CameraMove.ZOOM_OUT -> -0.09f * progress
            CameraMove.STILL -> 0f
            else -> 0.04f * sin(progress * Math.PI).toFloat()
        }
        val camScale = (baseZoom + zoomDelta).coerceIn(0.86f, 1.65f)
        val panX = when (sc.cameraMove) {
            CameraMove.PAN -> (progress - 0.5f) * w * 0.06f
            CameraMove.TRACKING -> sin(progress * Math.PI).toFloat() * w * 0.03f
            else -> 0f
        }

        canvas.save()
        canvas.translate(w * 0.5f + panX, h * 0.55f)
        canvas.scale(camScale, camScale)
        canvas.translate(-w * 0.5f, -h * 0.55f)

        // 1. Background Environment
        BackgroundRenderer.drawBackground(canvas, w, h, sc.bgId, activeTimeOfDay, timeSec, project.artLook)

        val groundY = h * 0.72f
        val unit = min(w, h)

        // 2. Vehicles & Animals
        AnimalsVehiclesRenderer.drawVehicles(canvas, w, groundY, unit, sc.vehicles, timeSec)
        AnimalsVehiclesRenderer.drawAnimals(canvas, w, groundY, unit, sc.animals, timeSec)

        // 3. Articulated Characters
        val charMap = (customCharacters + MotionXCatalog.characters).associateBy { it.id }
        val sortedActors = sc.actors.sortedBy { it.y }
        var speakerX = w * 0.5f
        var speakerColor = Color.rgb(37, 99, 235)
        for (actor in sortedActors) {
            val rig = charMap[actor.id] ?: MotionXCatalog.findCharacterByNameOrId(actor.name.ifBlank { actor.id })
            val isSpeaking = !sc.isTitleCard && (
                actor.action == CharacterAction.TALK ||
                    actor.name.equals(sc.speaker, ignoreCase = true) ||
                    rig.name.equals(sc.speaker, ignoreCase = true)
                )
            val actorX = w * actor.x.coerceIn(0.10f, 0.90f)
            val actorGroundY = groundY * actor.y.coerceIn(0.75f, 1.08f)
            val charH = unit * 0.50f
            val resolvedSpec = if (actor.danceStyle != null) actor else actor.copy(danceStyle = sc.danceStyle)
            if (isSpeaking) {
                speakerX = actorX
                speakerColor = rig.shirtColor.toArgb()
            }
            CharacterRenderer.drawCharacter(
                canvas = canvas,
                rig = rig,
                spec = resolvedSpec,
                stageX = actorX,
                groundY = actorGroundY,
                charHeight = charH,
                timeSec = timeSec,
                localT = localT,
                isSpeaking = isSpeaking,
                audioAmp = audioAmplitude,
                artLook = project.artLook
            )
        }

        // Rain overlay inside camera space
        if (activeTimeOfDay == TimeOfDay.RAIN || sc.bgId == "storm") {
            MotionGraphicsRenderer.drawRain(canvas, w, h, timeSec)
        }
        canvas.restore()

        // 4. Camera Filter Effects
        MotionGraphicsRenderer.drawCameraEffect(canvas, w, h, sc.cameraEffect)

        // 5. Title Card / Chapter Badge / HUD Overlays
        when {
            sc.isTitleCard -> MotionGraphicsRenderer.drawTitleCardOverlay(canvas, w, h, sc.text, progress)
            sc.chapter.isNotBlank() -> MotionGraphicsRenderer.drawChapterBadge(canvas, w, h, sc.chapter)
            else -> {
                MotionGraphicsRenderer.drawTopPills(canvas, w, h, sc)

                if (sc.bigCallout.isNotBlank()) {
                    MotionGraphicsRenderer.drawBigCallout(canvas, w, h, sc.bigCallout, sc.bigCalloutColor.toInt(), progress)
                }

                sc.motionGraphic?.let { mg ->
                    MotionGraphicsRenderer.drawMotionGraphicCard(canvas, w, h, mg, localT, dur)
                }

                val isDialogueSpeaker = !sc.speaker.equals("Narrator", true) && sc.speaker.isNotBlank()
                if (isDialogueSpeaker && sc.showSpeechBubble) {
                    MotionGraphicsRenderer.drawSpeechBubble(
                        canvas, w, h, sc.speaker, speakerColor, sc.text, speakerX, progress
                    )
                }

                if (project.subtitleEnabled && sc.text.isNotBlank() && (!isDialogueSpeaker || !sc.showSpeechBubble)) {
                    MotionGraphicsRenderer.drawSubtitle(canvas, w, h, sc.text, sc.speaker, project.subtitleStyle, progress)
                }
            }
        }
    }
}
