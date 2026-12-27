package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import com.example.data.MotionXCatalog
import com.example.engine.render.AnimalsVehiclesRenderer
import com.example.engine.render.BackgroundRenderer
import com.example.engine.render.BanglaFolkStyle
import com.example.engine.render.BanglaRuralScenePainter
import com.example.engine.render.CharacterRenderer
import com.example.engine.render.MotionGraphicsRenderer
import com.example.engine.render.RenderPrimitives
import com.example.engine.render.SkeletalRig2D
import com.example.engine.render.SpeechSyncHelper
import com.example.engine.render.TextMotionRenderer
import com.example.model.*
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure native Android Canvas renderer facade for BOTH 2D Cartoon Animation and Kinetic Text Motion.
 * Used identically for 60fps Jetpack Compose preview AND Hardware-Accelerated MP4 Export.
 */
object MotionXRenderer {

    private var dissolveBitmap: Bitmap? = null
    private var dissolveCanvas: Canvas? = null
    private val dissolvePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val transitionLock = Any()

    fun clearCaches() {
        synchronized(transitionLock) {
            dissolveBitmap?.recycle()
            dissolveBitmap = null
            dissolveCanvas = null
        }
    }

    fun sceneIndexAtTime(project: ProjectDocument, timeSec: Float): Int {
        val safeT = SkeletalRig2D.sanitizeTime(timeSec)
        val durations = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map { it.durationSec }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map { it.durationSec }
        }
        if (durations.isEmpty()) return 0
        var cursor = 0f
        for (i in durations.indices) {
            cursor += durations[i].coerceAtLeast(0.5f)
            if (safeT < cursor) return i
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
            sum += durations[i].coerceAtLeast(0.5f)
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
        audioAmplitude: Float = -1f,
        debugRig: Boolean = false
    ) {
        if (width <= 0 || height <= 0) return
        val safeT = SkeletalRig2D.sanitizeTime(timeSec)
        when (project.mode) {
            VideoMode.CARTOON_2D -> drawCartoonFrame(
                canvas, width.toFloat(), height.toFloat(), project, safeT, customCharacters, audioAmplitude, debugRig
            )
            VideoMode.TEXT_MOTION -> TextMotionRenderer.drawFrame(
                canvas, width.toFloat(), height.toFloat(), project, safeT
            )
        }
    }

    private fun resolveEffectiveTransition(sc: CartoonScene, artLook: ArtLook): SceneTransition {
        if (sc.transition != SceneTransition.AUTO) return sc.transition
        if (artLook != ArtLook.BANGLA_FOLK) return SceneTransition.HARD_CUT
        return when (sc.template) {
            SceneTemplateKind.YEAR_COUNTER, SceneTemplateKind.END_CARD -> SceneTransition.DIP_TO_BLACK
            SceneTemplateKind.DOCUMENT_CLOSEUP, SceneTemplateKind.SILHOUETTE_MYSTERY -> SceneTransition.HARD_CUT
            else -> SceneTransition.CROSS_DISSOLVE
        }
    }

    private fun drawCartoonFrame(
        canvas: Canvas,
        w: Float,
        h: Float,
        project: ProjectDocument,
        timeSec: Float,
        customCharacters: List<CharacterRig>,
        audioAmplitude: Float,
        debugRig: Boolean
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
        val prevScene = if (activeIdx > 0) scenes[activeIdx - 1] else null
        val prevSameBg = if (prevScene != null && prevScene.bgId == sc.bgId) prevScene else null
        val nextScene = if (activeIdx < scenes.lastIndex) scenes[activeIdx + 1] else null
        val dur = sc.durationSec.coerceAtLeast(0.5f)

        val enterTransition = if (prevScene != null) resolveEffectiveTransition(sc, project.artLook) else SceneTransition.HARD_CUT
        val exitTransition = if (nextScene != null) resolveEffectiveTransition(nextScene, project.artLook) else SceneTransition.HARD_CUT

        // Render incoming scene cleanly
        drawCartoonSceneLayer(
            canvas = canvas,
            w = w,
            h = h,
            project = project,
            sc = sc,
            prevSameBgScene = prevSameBg,
            timeSec = timeSec,
            localT = localT,
            dur = dur,
            customCharacters = customCharacters,
            audioAmplitude = audioAmplitude,
            debugRig = debugRig
        )

        // Real Cross-Dissolve reusing a single cached offscreen Bitmap/Canvas (no per-frame allocation)
        if (prevScene != null && enterTransition == SceneTransition.CROSS_DISSOLVE && localT < BanglaFolkStyle.CROSS_DISSOLVE_SEC) {
            val alphaFrac = 1f - RenderPrimitives.easeInOut(localT / BanglaFolkStyle.CROSS_DISSOLVE_SEC)
            if (alphaFrac > 0.01f) {
                val bw = w.toInt().coerceAtLeast(1)
                val bh = h.toInt().coerceAtLeast(1)
                synchronized(transitionLock) {
                    if (dissolveBitmap == null || dissolveBitmap?.width != bw || dissolveBitmap?.height != bh) {
                        dissolveBitmap?.recycle()
                        dissolveBitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                        dissolveCanvas = Canvas(dissolveBitmap!!)
                    }
                    val offBmp = dissolveBitmap
                    val offCanvas = dissolveCanvas
                    if (offBmp != null && offCanvas != null) {
                        offBmp.eraseColor(Color.TRANSPARENT)
                        val prevDur = prevScene.durationSec.coerceAtLeast(0.5f)
                        drawCartoonSceneLayer(
                            canvas = offCanvas,
                            w = w,
                            h = h,
                            project = project,
                            sc = prevScene,
                            prevSameBgScene = null,
                            timeSec = (timeSec - 0.04f).coerceAtLeast(0f),
                            localT = prevDur,
                            dur = prevDur,
                            customCharacters = customCharacters,
                            audioAmplitude = 0f,
                            debugRig = false
                        )
                        dissolvePaint.alpha = (alphaFrac * 255).toInt().coerceIn(0, 255)
                        canvas.drawBitmap(offBmp, 0f, 0f, dissolvePaint)
                        dissolvePaint.alpha = 255
                    }
                }
            }
        }

        // Dip-to-Black overlay (fade out into black before dip scene, hold briefly, fade in)
        val fadeSec = BanglaFolkStyle.DIP_TO_BLACK_FADE_SEC
        val holdSec = BanglaFolkStyle.DIP_TO_BLACK_HOLD_SEC
        var dipAlpha = 0f
        if (enterTransition == SceneTransition.DIP_TO_BLACK) {
            dipAlpha = when {
                localT < holdSec * 0.5f -> 1f
                localT < holdSec * 0.5f + fadeSec -> 1f - RenderPrimitives.easeInOut((localT - holdSec * 0.5f) / fadeSec)
                else -> 0f
            }
        }
        if (exitTransition == SceneTransition.DIP_TO_BLACK) {
            val remaining = dur - localT
            val outAlpha = when {
                remaining < holdSec * 0.5f -> 1f
                remaining < holdSec * 0.5f + fadeSec -> 1f - RenderPrimitives.easeInOut((remaining - holdSec * 0.5f) / fadeSec)
                else -> 0f
            }
            if (outAlpha > dipAlpha) dipAlpha = outAlpha
        }
        if (dipAlpha > 0.005f) {
            RenderPrimitives.fillRect(
                canvas, 0f, 0f, w, h,
                RenderPrimitives.withAlpha(BanglaFolkStyle.DIP_BLACK, dipAlpha)
            )
        }
    }

    private fun drawCartoonSceneLayer(
        canvas: Canvas,
        w: Float,
        h: Float,
        project: ProjectDocument,
        sc: CartoonScene,
        prevSameBgScene: CartoonScene?,
        timeSec: Float,
        localT: Float,
        dur: Float,
        customCharacters: List<CharacterRig>,
        audioAmplitude: Float,
        debugRig: Boolean
    ) {
        val progress = (localT / dur).coerceIn(0f, 1f)
        val isFolk = project.artLook == ArtLook.BANGLA_FOLK
        val activeTimeOfDay = if (project.timeOfDay != TimeOfDay.DAY) project.timeOfDay else sc.timeOfDay

        // Full-frame specialized templates (document, overhead prop, mystery silhouette, starry end-card)
        when (sc.template) {
            SceneTemplateKind.DOCUMENT_CLOSEUP -> {
                MotionGraphicsRenderer.drawDocumentCloseup(
                    canvas, w, h, sc.documentTitle, sc.documentBody.ifBlank { sc.text }, progress
                )
                drawFolkBadgeIfNeeded(canvas, w, h, sc, isFolk)
                return
            }
            SceneTemplateKind.OVERHEAD_PROP -> {
                MotionGraphicsRenderer.drawOverheadPlateProp(
                    canvas, w, h, sc.props, sc.text, progress
                )
                drawFolkBadgeIfNeeded(canvas, w, h, sc, isFolk)
                return
            }
            SceneTemplateKind.SILHOUETTE_MYSTERY -> {
                MotionGraphicsRenderer.drawSilhouetteMystery(canvas, w, h, timeSec, sc.text)
                drawFolkBadgeIfNeeded(canvas, w, h, sc, isFolk)
                return
            }
            SceneTemplateKind.END_CARD -> {
                MotionGraphicsRenderer.drawEndCardOutro(
                    canvas, w, h, sc.endCardQuote.ifBlank { sc.text }, sc.endCardCta, timeSec
                )
                return
            }
            else -> Unit
        }

        // Resolve template-driven background & time-of-day overrides
        val resolvedBgId = when (sc.template) {
            SceneTemplateKind.RIVER_GHAT -> "river_ghat"
            SceneTemplateKind.INTERIOR_LAMP -> if (sc.bgId in setOf("interior_blue", "home", "living_room", "bedroom")) sc.bgId else "home"
            SceneTemplateKind.STORM_RAIN -> "courtyard"
            else -> sc.bgId
        }
        val resolvedTod = when {
            sc.template == SceneTemplateKind.STORM_RAIN -> TimeOfDay.RAIN
            sc.template == SceneTemplateKind.INTERIOR_LAMP && activeTimeOfDay == TimeOfDay.DAY -> TimeOfDay.NIGHT
            else -> activeTimeOfDay
        }

        // Camera Shot + Movement Transform (calm push-in 1.0 -> 1.08 in Bangla Rural mode, no jitter)
        val baseZoom = if (isFolk && sc.cameraShot == CameraShot.AUTO) 1.0f else sc.cameraShot.zoomMultiplier
        val zoomDelta = when {
            sc.cameraMove == CameraMove.ZOOM_IN -> if (isFolk) 0.08f * progress else 0.10f * progress
            sc.cameraMove == CameraMove.ZOOM_OUT -> -0.08f * progress
            sc.cameraMove == CameraMove.STILL -> 0f
            isFolk -> 0.06f * progress
            else -> 0.04f * sin(progress * Math.PI).toFloat()
        }
        val camScale = (baseZoom + zoomDelta).coerceIn(0.86f, 1.65f)
        val panX = when (sc.cameraMove) {
            CameraMove.PAN -> (progress - 0.5f) * w * 0.06f
            CameraMove.TRACKING -> sin(progress * Math.PI).toFloat() * w * 0.03f
            else -> 0f
        }

        val groundY = if (isFolk) BanglaFolkStyle.footlineY(h) else h * 0.72f
        val propGroundY = if (isFolk) BanglaFolkStyle.horizonY(h) + h * 0.11f else groundY
        val unit = min(w, h)
        val charH = if (isFolk) h * 0.46f else unit * 0.50f

        // Compute continuous world parallax locomotion synced strictly to active RUN / WALK stride
        val charMap = (customCharacters + MotionXCatalog.characters).associateBy { it.id }
        val sortedActors = sc.actors.sortedBy { it.y }
        val movingLead = sortedActors.firstOrNull { it.action == CharacterAction.RUN }
            ?: sortedActors.firstOrNull { it.action == CharacterAction.WALK }
        val isRunningScene = movingLead?.action == CharacterAction.RUN
        val isWalkingScene = movingLead?.action == CharacterAction.WALK
        val moveDir = if (movingLead?.facingLeft == true) -1f else 1f
        val speedRigPerSec = when {
            isRunningScene -> 280f
            isWalkingScene -> 120f
            else -> 0f
        }
        val leadRigForScale = movingLead?.let { charMap[it.id] ?: MotionXCatalog.findCharacterByNameOrId(it.name.ifBlank { it.id }) }
        val leadScalePx = if (movingLead != null && leadRigForScale != null) {
            (charH / 430f) * leadRigForScale.scaleFactor * movingLead.scale
        } else {
            (charH / 430f)
        }
        val worldScrollX = if (speedRigPerSec > 0f) timeSec * speedRigPerSec * leadScalePx * moveDir else 0f
        val runCameraBounceY = if (isRunningScene) sin(timeSec * 14.5f) * 3.5f else 0f

        canvas.save()
        canvas.translate(w * 0.5f + panX, h * 0.55f + runCameraBounceY)
        canvas.scale(camScale, camScale)
        canvas.translate(-w * 0.5f, -h * 0.55f)

        // 1. Background Environment (with continuous parallax scrolling!)
        if (sc.template == SceneTemplateKind.SPLIT_SCREEN) {
            val midX = w * 0.5f
            canvas.save()
            canvas.clipRect(0f, 0f, midX, h)
            BackgroundRenderer.drawBackground(canvas, w, h, resolvedBgId, resolvedTod, timeSec, project.artLook, scrollX = worldScrollX)
            canvas.restore()

            val rightBg = sc.splitRightBgId.ifBlank { if (resolvedBgId == "home") "interior_blue" else "courtyard" }
            val rightTod = if (resolvedTod == TimeOfDay.NIGHT) TimeOfDay.SUNSET else TimeOfDay.NIGHT
            canvas.save()
            canvas.clipRect(midX, 0f, w, h)
            BackgroundRenderer.drawBackground(canvas, w, h, rightBg, rightTod, timeSec, project.artLook, scrollX = worldScrollX)
            canvas.restore()
            RenderPrimitives.drawLine(canvas, midX, 0f, midX, h, Color.WHITE, 4f)
        } else {
            BackgroundRenderer.drawBackground(canvas, w, h, resolvedBgId, resolvedTod, timeSec, project.artLook, scrollX = worldScrollX)
        }

        // 1b. Asset-Pack Props on ground line
        if (sc.props.isNotEmpty()) {
            BanglaRuralScenePainter.drawSceneProps(canvas, w, h, propGroundY, sc.props, timeSec)
        }

        // 2. Vehicles & Animals
        AnimalsVehiclesRenderer.drawVehicles(canvas, w, groundY, unit, sc.vehicles, timeSec)
        AnimalsVehiclesRenderer.drawAnimals(canvas, w, groundY, unit, sc.animals, timeSec)

        // 3. Articulated Characters (with smooth cross-scene interpolation & distance-synced IK walk/run!)
        val prevActorMap = prevSameBgScene?.actors?.associateBy { it.id }.orEmpty()

        var speakingActorX = w * 0.5f
        var speakingActorColor = Color.rgb(0x1D, 0x28, 0x42)
        var foundSpeakerActor = false

        for (actor in sortedActors) {
            val rig = charMap[actor.id] ?: MotionXCatalog.findCharacterByNameOrId(actor.name.ifBlank { actor.id })
            val isSpeaking = !sc.isTitleCard && (
                actor.action == CharacterAction.TALK ||
                    actor.name.equals(sc.speaker, ignoreCase = true) ||
                    rig.name.equals(sc.speaker, ignoreCase = true)
                )
            val prevActor = prevActorMap[actor.id]
            val interp = SkeletalRig2D.interpolateActorState(
                prevActor = prevActor,
                currActor = actor,
                localT = localT,
                transitionWindowSec = 0.52f
            )
            val actorX = w * interp.x.coerceIn(0.10f, 0.90f)
            val actorGroundY = groundY * interp.y.coerceIn(0.75f, 1.06f)
            val actorScalePx = (charH / 430f) * rig.scaleFactor * interp.scale

            if (isSpeaking && !foundSpeakerActor) {
                speakingActorX = actorX
                speakingActorColor = rig.shirtColor.toArgb()
                foundSpeakerActor = true
            }

            // Ensure paired RUN/WALK actors always travel in the SAME direction (never running face-to-face)
            val effectiveFacingLeft = if (
                (actor.action == CharacterAction.RUN || actor.action == CharacterAction.WALK) && movingLead != null
            ) {
                movingLead.facingLeft
            } else {
                interp.facingLeft
            }

            // Sync stride distance directly to continuous treadmill scroll for active locomotion
            val travelRigUnits = if (actor.action == CharacterAction.RUN || actor.action == CharacterAction.WALK) {
                abs(worldScrollX) / actorScalePx.coerceAtLeast(0.05f)
            } else {
                Float.NaN
            }

            // Trailing ground dust puffs behind heels during RUN / WALK
            if (actor.action == CharacterAction.RUN || actor.action == CharacterAction.WALK) {
                val puffDir = if (effectiveFacingLeft) 1f else -1f
                val puffCount = if (actor.action == CharacterAction.RUN) 3 else 2
                val puffSpeed = if (actor.action == CharacterAction.RUN) 3.4f else 1.9f
                val puffCol = if (resolvedTod == TimeOfDay.NIGHT) Color.rgb(168, 178, 192) else Color.rgb(226, 212, 186)
                for (p in 0 until puffCount) {
                    val phase = ((timeSec * puffSpeed + p / puffCount.toFloat() + actor.x) % 1f)
                    val px = actorX + puffDir * (14f + phase * (if (actor.action == CharacterAction.RUN) 68f else 36f))
                    val py = actorGroundY - 6f - phase * (if (actor.action == CharacterAction.RUN) 24f else 12f)
                    val pr = (if (actor.action == CharacterAction.RUN) 12f else 7.5f) * (0.45f + phase * 0.7f)
                    val alpha = ((1f - phase) * (if (actor.action == CharacterAction.RUN) 130f else 80f)).toInt().coerceIn(0, 255)
                    RenderPrimitives.drawCirc(canvas, px, py, pr, RenderPrimitives.withAlpha(puffCol, alpha / 255f))
                }
            }

            val resolvedSpec = actor.copy(
                x = interp.x,
                y = interp.y,
                scale = interp.scale,
                facingLeft = effectiveFacingLeft,
                danceStyle = actor.danceStyle ?: sc.danceStyle
            )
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
                artLook = project.artLook,
                prevAction = prevActor?.action,
                travelDistanceRigUnits = travelRigUnits,
                debugRig = debugRig
            )
        }

        // Dynamic speed lines when running so sprint energy reads immediately
        if (isRunningScene) {
            val lineCol = if (resolvedTod == TimeOfDay.NIGHT) Color.argb(85, 226, 232, 240) else Color.argb(95, 255, 253, 245)
            for (s in 0..5) {
                val speed = 640f + (s % 3) * 140f
                val span = w + 180f
                val rawPos = ((timeSec * speed + s * 173f) % span + span) % span
                val sx = if (moveDir > 0f) w + 90f - rawPos else rawPos - 90f
                val sy = h * (0.34f + (s * 0.068f))
                val len = 54f + (s % 3) * 28f
                RenderPrimitives.drawLine(canvas, sx, sy, sx + len, sy, lineCol, 2.2f)
            }
        }

        // Rain & Flood overlay inside camera space
        val isStormy = resolvedTod == TimeOfDay.RAIN || resolvedBgId == "storm" || sc.template == SceneTemplateKind.STORM_RAIN
        if (isStormy) {
            if (isFolk) {
                val showFlood = sc.props.any { "flood" in it.lowercase() || "বন্যা" in it } ||
                    sc.sfxTags.any { "flood" in it.lowercase() || "বন্যা" in it }
                BanglaRuralScenePainter.drawStormRainAndFlood(canvas, w, h, timeSec, showFlood)
            } else {
                MotionGraphicsRenderer.drawRain(canvas, w, h, timeSec)
            }
        }
        canvas.restore()

        // 4. Camera Filter Effects
        MotionGraphicsRenderer.drawCameraEffect(canvas, w, h, sc.cameraEffect)

        // 5. Scene Template Overlays (Year Counter / Thought Cloud)
        if (sc.template == SceneTemplateKind.YEAR_COUNTER) {
            MotionGraphicsRenderer.drawKineticYearCounter(
                canvas, w, h, sc.yearFrom, sc.yearTo, sc.text, progress
            )
            drawFolkBadgeIfNeeded(canvas, w, h, sc, isFolk)
            return
        }

        if (sc.template == SceneTemplateKind.THOUGHT_CLOUD) {
            MotionGraphicsRenderer.drawThoughtCloudFlashback(
                canvas, w, h, sc.thoughtText.ifBlank { sc.text }, localT
            )
        }

        // 6. Title Card / Chapter Badge / Speech Bubble / HUD Overlays
        when {
            sc.isTitleCard -> MotionGraphicsRenderer.drawTitleCardOverlay(canvas, w, h, sc.text, progress)
            sc.chapter.isNotBlank() && !isFolk -> MotionGraphicsRenderer.drawChapterBadge(canvas, w, h, sc.chapter)
            else -> {
                if (sc.bigCallout.isNotBlank()) {
                    MotionGraphicsRenderer.drawBigCallout(canvas, w, h, sc.bigCallout, sc.bigCalloutColor.toInt(), progress)
                }

                // Show floating speech bubble only when bottom subtitles are turned off (prevents duplicate popups over scene art)
                if (isFolk && !project.subtitleEnabled && sc.showSpeechBubble && sc.text.isNotBlank() && !sc.speaker.equals("Narrator", ignoreCase = true)) {
                    val speechProgress = SpeechSyncHelper.computeSpeechProgress(
                        localT, dur, sc.speechStartSec, sc.speechEndSec
                    )
                    MotionGraphicsRenderer.drawSpeechBubble(
                        canvas = canvas,
                        w = w,
                        h = h,
                        speaker = sc.speaker,
                        speakerColor = speakingActorColor,
                        text = sc.text,
                        speakerScreenX = speakingActorX,
                        progress = speechProgress,
                        isFolk = true,
                        localT = localT
                    )
                }

                sc.motionGraphic?.let { mg ->
                    MotionGraphicsRenderer.drawMotionGraphicCard(canvas, w, h, mg, localT, dur)
                }

                if (project.subtitleEnabled && sc.text.isNotBlank()) {
                    val speechProgress = SpeechSyncHelper.computeSpeechProgress(
                        localT, dur, sc.speechStartSec, sc.speechEndSec
                    )
                    MotionGraphicsRenderer.drawSubtitle(canvas, w, h, sc.text, sc.speaker, project.subtitleStyle, speechProgress)
                }
            }
        }

        // Persistent bottom-left chapter/part badge for Bangla Rural Story look
        drawFolkBadgeIfNeeded(canvas, w, h, sc, isFolk)
    }

    private fun drawFolkBadgeIfNeeded(
        canvas: Canvas,
        w: Float,
        h: Float,
        sc: CartoonScene,
        isFolk: Boolean
    ) {
        if (isFolk && sc.chapter.isNotBlank()) {
            MotionGraphicsRenderer.drawFolkChapterBadge(canvas, w, h, sc.chapter)
        }
    }
}
