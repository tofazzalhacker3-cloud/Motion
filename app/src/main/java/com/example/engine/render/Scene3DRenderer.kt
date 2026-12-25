package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import com.example.data.MotionXCatalog
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.shadeColor
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure native Android Canvas 3D-shaded animation renderer (`VideoMode.ANIMATION_3D`).
 *
 * Uses true 3D perspective camera projection `(x, y, z) -> (sx, sy, scale)`, Z-sorted Painter's
 * algorithm, directional sunlight shading with cylindrical limb highlights, specular rims,
 * skewed elliptical ground cast shadows, and smooth articulated motion (walk, run, stand,
 * hand gestures, face movement, eye blinks, lip-sync) matching the MotionX 3D reference video.
 */
object Scene3DRenderer {

    private data class Vec3(val x: Float, val y: Float, val z: Float)
    private data class ProjPt(val sx: Float, val sy: Float, val scale: Float, val zCam: Float)

    private class Camera3D(
        val w: Float,
        val h: Float,
        val camX: Float,
        val camY: Float,
        val camZ: Float,
        val fov: Float,
        val horizonY: Float
    ) {
        fun project(x: Float, y: Float, z: Float): ProjPt {
            val dz = (z - camZ).coerceAtLeast(0.45f)
            val s = fov / dz
            val sx = w * 0.5f + (x - camX) * s
            val sy = horizonY - (y - camY) * s
            return ProjPt(sx, sy, s, dz)
        }
    }

    private enum class EnvKind {
        VILLAGE, CITY, BEDROOM, LIVING_ROOM, MOSQUE, GRAVEYARD, OFFICE, PARK_SUNSET
    }

    private fun resolveEnvKind(bgId: String, timeOfDay: TimeOfDay): EnvKind {
        val id = bgId.lowercase()
        return when {
            "grave" in id || "cemet" in id || "ghost" in id || "haunt" in id || "tomb" in id -> EnvKind.GRAVEYARD
            "mosque" in id || "masjid" in id || "eid" in id || "prayer" in id -> EnvKind.MOSQUE
            "office" in id || "bank" in id || "clinic" in id || "court" in id || "counter" in id -> EnvKind.OFFICE
            "bed" in id || "sleep" in id -> EnvKind.BEDROOM
            "living" in id || "room" in id || "indoor" in id || "kitchen" in id || "tea" in id || "class" in id -> EnvKind.LIVING_ROOM
            "city" in id || "street" in id || "market" in id || "shop" in id || "school" in id || "hospital" in id || "station" in id -> EnvKind.CITY
            "park" in id || "sunset" in id || "evening" in id || "beach" in id || "river" in id || "bridge" in id || timeOfDay == TimeOfDay.SUNSET -> EnvKind.PARK_SUNSET
            else -> EnvKind.VILLAGE
        }
    }

    private fun sunVector(timeOfDay: TimeOfDay, env: EnvKind): Pair<Float, Float> = when {
        env == EnvKind.GRAVEYARD || timeOfDay == TimeOfDay.NIGHT -> -0.55f to 0.22f
        env == EnvKind.PARK_SUNSET || timeOfDay == TimeOfDay.SUNSET -> 0.85f to 0.28f
        else -> 0.62f to 0.18f // skewed shadow opposite sun
    }

    fun drawFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: ProjectDocument,
        timeSec: Float,
        customCharacters: List<CharacterRig> = emptyList(),
        audioAmplitude: Float = -1f
    ) {
        val scenes = project.cartoonScenes
        if (scenes.isEmpty()) {
            fillRect(canvas, 0f, 0f, width, height, Color.rgb(18, 24, 38))
            RenderPrimitives.drawCenteredWrappedText(
                canvas, "Add or build a 3D JSON script to preview", width * 0.5f, height * 0.5f,
                width * 0.8f, min(width, height) * 0.042f, Color.WHITE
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
        val activeTod = if (project.timeOfDay != TimeOfDay.DAY) project.timeOfDay else sc.timeOfDay
        val env = resolveEnvKind(sc.bgId, activeTod)

        // Smooth 3D cinematic camera rig
        val shotBaseZ = when (sc.cameraShot) {
            CameraShot.CLOSEUP -> -4.1f
            CameraShot.MEDIUM -> -5.5f
            CameraShot.WIDE -> -7.6f
            else -> -6.4f
        }
        val moveDz = when (sc.cameraMove) {
            CameraMove.ZOOM_IN -> 1.15f * progress
            CameraMove.ZOOM_OUT -> -1.0f * progress
            CameraMove.STILL -> 0f
            else -> sin(progress * PI).toFloat() * 0.45f
        }
        val camPanX = when (sc.cameraMove) {
            CameraMove.PAN -> (progress - 0.5f) * 1.4f
            CameraMove.TRACKING -> sin(progress * PI).toFloat() * 0.65f
            else -> sin(timeSec * 0.45f) * 0.14f
        }
        val camY = when (sc.cameraShot) {
            CameraShot.CLOSEUP -> 1.38f
            CameraShot.MEDIUM -> 1.48f
            else -> 1.72f
        }
        val horizonRatio = when (env) {
            EnvKind.BEDROOM, EnvKind.LIVING_ROOM, EnvKind.OFFICE -> 0.48f
            else -> 0.46f
        }
        val fov = min(width, height) * 0.92f
        val cam = Camera3D(width, height, camPanX, camY, shotBaseZ + moveDz, fov, height * horizonRatio)

        // 1. Sky / Room Envelope & Floor Ground Plane
        drawEnvironmentBackdrop(canvas, cam, env, activeTod, timeSec)

        // 2. Z-Sorted 3D World Drawables (Trees, Houses, Props, Furniture, Characters)
        val drawList = mutableListOf<Pair<Float, () -> Unit>>()
        queueEnvironmentProps(canvas, cam, env, activeTod, timeSec, drawList)

        val charMap = (customCharacters + MotionXCatalog.characters).associateBy { it.id }
        val shadowDir = sunVector(activeTod, env)
        val isNight = activeTod == TimeOfDay.NIGHT || env == EnvKind.GRAVEYARD

        for ((actorIdx, actor) in sc.actors.withIndex()) {
            val rig = charMap[actor.id] ?: MotionXCatalog.findCharacterByNameOrId(actor.name.ifBlank { actor.id })
            val isSpeaking = !sc.isTitleCard && (
                actor.action == CharacterAction.TALK ||
                    actor.name.equals(sc.speaker, ignoreCase = true) ||
                    rig.name.equals(sc.speaker, ignoreCase = true)
                )

            // Map normalized actor (x, y) into true 3D world coords
            val baseX = (actor.x - 0.5f) * 5.6f
            val baseZ = ((actor.y - 0.85f) * 5.5f).coerceIn(-1.4f, 4.2f)
            // Gentle linear walk/run glide across ground when actor is moving
            val travelOffset = when (actor.action) {
                CharacterAction.WALK -> (if (actor.facingLeft) -1f else 1f) * (progress - 0.5f) * 1.45f
                CharacterAction.RUN -> (if (actor.facingLeft) -1f else 1f) * (progress - 0.5f) * 2.5f
                else -> 0f
            }
            val worldX = (baseX + travelOffset).coerceIn(-3.6f, 3.6f)
            val worldZ = baseZ + actorIdx * 0.02f
            val resolvedSpec = if (actor.danceStyle != null) actor else actor.copy(danceStyle = sc.danceStyle)

            drawList.add(worldZ to {
                draw3DCharacter(
                    canvas = canvas,
                    cam = cam,
                    rig = rig,
                    spec = resolvedSpec,
                    worldX = worldX,
                    worldZ = worldZ,
                    timeSec = timeSec,
                    isSpeaking = isSpeaking,
                    audioAmp = audioAmplitude,
                    shadowDir = shadowDir,
                    isNight = isNight
                )
            })
        }

        // Back-to-front painter's sort (farther Z drawn first)
        drawList.sortByDescending { it.first }
        drawList.forEach { it.second() }

        // Rain / Atmospheric haze overlay
        if (activeTod == TimeOfDay.RAIN || sc.bgId.contains("storm", ignoreCase = true)) {
            MotionGraphicsRenderer.drawRain(canvas, width, height, timeSec)
        }
        if (isNight) {
            fillRect(canvas, 0f, 0f, width, height, Color.argb(38, 12, 20, 48))
        }

        // Camera effect filter (vignette, warm glow, fade)
        MotionGraphicsRenderer.drawCameraEffect(canvas, width, height, sc.cameraEffect)

        // 3. Title Card / Chapter / Clean Reference-Style Rounded Pill Subtitle Bar
        when {
            sc.isTitleCard -> MotionGraphicsRenderer.drawTitleCardOverlay(canvas, width, height, sc.text, progress)
            sc.chapter.isNotBlank() -> MotionGraphicsRenderer.drawChapterBadge(canvas, width, height, sc.chapter)
            else -> {
                if (sc.bigCallout.isNotBlank()) {
                    MotionGraphicsRenderer.drawBigCallout(canvas, width, height, sc.bigCallout, sc.bigCalloutColor.toInt(), progress)
                }
                if (project.subtitleEnabled && sc.text.isNotBlank()) {
                    val speechProgress = SpeechSyncHelper.computeSpeechProgress(
                        localT, dur, sc.speechStartSec, sc.speechEndSec
                    )
                    drawReferencePillSubtitle(canvas, width, height, sc.speaker, sc.text, speechProgress)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // ENVIRONMENTS (3D Perspective Ground + Skies + Houses + Trees + Furniture)
    // -------------------------------------------------------------------------

    private fun drawEnvironmentBackdrop(
        canvas: Canvas,
        cam: Camera3D,
        env: EnvKind,
        tod: TimeOfDay,
        t: Float
    ) {
        val w = cam.w
        val h = cam.h
        val hy = cam.horizonY

        when (env) {
            EnvKind.BEDROOM, EnvKind.LIVING_ROOM, EnvKind.OFFICE -> {
                // Perspective 3D room envelope (ceiling, back wall, side walls, tiled/wood floor)
                val wallTop = when (env) {
                    EnvKind.OFFICE -> Color.rgb(228, 234, 240)
                    EnvKind.BEDROOM -> Color.rgb(241, 229, 212)
                    else -> Color.rgb(244, 235, 220)
                }
                val wallBot = shadeColor(wallTop, -0.09f)
                val sideWall = shadeColor(wallTop, -0.16f)
                val floorCol = when (env) {
                    EnvKind.OFFICE -> Color.rgb(206, 212, 218)
                    else -> Color.rgb(176, 128, 86)
                }

                // Back wall quad in 3D space (z = 8.5f)
                val bTL = cam.project(-6.5f, 4.4f, 8.5f)
                val bTR = cam.project(6.5f, 4.4f, 8.5f)
                val bBR = cam.project(6.5f, 0f, 8.5f)
                val bBL = cam.project(-6.5f, 0f, 8.5f)

                // Ceiling
                drawQuad(canvas, 0f, 0f, w, 0f, bTR.sx, bTR.sy, bTL.sx, bTL.sy, shadeColor(wallTop, 0.05f))
                // Back wall with vertical soft shading
                fillPaint.shader = LinearGradient(0f, bTL.sy, 0f, bBL.sy, wallTop, wallBot, Shader.TileMode.CLAMP)
                drawQuad(canvas, bTL.sx, bTL.sy, bTR.sx, bTR.sy, bBR.sx, bBR.sy, bBL.sx, bBL.sy, wallTop)
                fillPaint.shader = null
                // Left & right walls
                drawQuad(canvas, 0f, 0f, bTL.sx, bTL.sy, bBL.sx, bBL.sy, 0f, h, sideWall)
                drawQuad(canvas, bTR.sx, bTR.sy, w, 0f, w, h, bBR.sx, bBR.sy, shadeColor(sideWall, -0.04f))
                // Floor with perspective lines
                fillPaint.shader = LinearGradient(0f, bBL.sy, 0f, h, shadeColor(floorCol, -0.06f), shadeColor(floorCol, 0.08f), Shader.TileMode.CLAMP)
                drawQuad(canvas, bBL.sx, bBL.sy, bBR.sx, bBR.sy, w, h, 0f, h, floorCol)
                fillPaint.shader = null

                // Perspective plank / tile grid lines
                val lineCol = withAlpha(shadeColor(floorCol, -0.35f), 0.32f)
                for (i in -6..6) {
                    val p0 = cam.project(i * 1.1f, 0f, 8.5f)
                    val p1 = cam.project(i * 1.1f, 0f, -2.5f)
                    strokeLine(canvas, p0.sx, p0.sy, p1.sx, p1.sy, lineCol, 1.8f)
                }
                for (zStep in 0..8) {
                    val z = zStep * 1.1f
                    val p0 = cam.project(-7.5f, 0f, z)
                    val p1 = cam.project(7.5f, 0f, z)
                    strokeLine(canvas, p0.sx, p0.sy, p1.sx, p1.sy, lineCol, 1.4f)
                }
                // Baseboard molding
                strokeLine(canvas, bBL.sx, bBL.sy, bBR.sx, bBR.sy, shadeColor(wallBot, -0.32f), 5f)
                // Sunlit window on back wall
                if (env != EnvKind.OFFICE) {
                    val wTL = cam.project(-2.0f, 3.2f, 8.4f)
                    val wBR = cam.project(0.2f, 1.55f, 8.4f)
                    fillRect(canvas, wTL.sx, wTL.sy, wBR.sx - wTL.sx, wBR.sy - wTL.sy, Color.rgb(174, 224, 250))
                    strokeRect(canvas, wTL.sx, wTL.sy, wBR.sx - wTL.sx, wBR.sy - wTL.sy, Color.rgb(122, 86, 56), 5f)
                    strokeLine(canvas, (wTL.sx + wBR.sx) * 0.5f, wTL.sy, (wTL.sx + wBR.sx) * 0.5f, wBR.sy, Color.rgb(122, 86, 56), 3.5f)
                    strokeLine(canvas, wTL.sx, (wTL.sy + wBR.sy) * 0.5f, wBR.sx, (wTL.sy + wBR.sy) * 0.5f, Color.rgb(122, 86, 56), 3.5f)
                } else {
                    // Office wall clock
                    val clk = cam.project(0f, 3.05f, 8.4f)
                    val r = (clk.scale * 0.42f).coerceIn(14f, 44f)
                    fillCircle(canvas, clk.sx, clk.sy, r, Color.WHITE)
                    strokeCircle(canvas, clk.sx, clk.sy, r, Color.rgb(55, 65, 81), 3f)
                    strokeLine(canvas, clk.sx, clk.sy, clk.sx + r * 0.45f, clk.sy - r * 0.2f, Color.rgb(31, 41, 55), 2.5f)
                    strokeLine(canvas, clk.sx, clk.sy, clk.sx, clk.sy - r * 0.6f, Color.rgb(31, 41, 55), 2f)
                }
            }
            else -> {
                // Exterior sky gradient
                val (skyTop, skyBot) = when {
                    env == EnvKind.GRAVEYARD || tod == TimeOfDay.NIGHT ->
                        Color.rgb(12, 22, 48) to Color.rgb(36, 54, 92)
                    env == EnvKind.PARK_SUNSET || tod == TimeOfDay.SUNSET ->
                        Color.rgb(54, 62, 118) to Color.rgb(252, 168, 96)
                    env == EnvKind.MOSQUE ->
                        Color.rgb(66, 136, 214) to Color.rgb(212, 232, 248)
                    else ->
                        Color.rgb(72, 152, 228) to Color.rgb(208, 236, 252)
                }
                fillPaint.shader = LinearGradient(0f, 0f, 0f, hy + 20f, skyTop, skyBot, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, hy + 24f, fillPaint)
                fillPaint.shader = null

                // Celestial body (sun or crescent moon + stars)
                if (env == EnvKind.GRAVEYARD || tod == TimeOfDay.NIGHT) {
                    val mx = w * 0.78f
                    val my = h * 0.16f
                    val mr = min(w, h) * 0.055f
                    fillCircle(canvas, mx, my, mr * 2.1f, Color.argb(40, 224, 242, 254))
                    fillCircle(canvas, mx, my, mr, Color.rgb(241, 245, 249))
                    fillCircle(canvas, mx - mr * 0.34f, my - mr * 0.12f, mr * 0.85f, skyTop)
                    for (i in 0 until 24) {
                        val sx = ((i * 73) % 97) / 97f * w
                        val sy = ((i * 41) % 38) / 100f * h + 8f
                        val alpha = (130 + sin(t * 2f + i) * 70).toInt().coerceIn(50, 230)
                        fillCircle(canvas, sx, sy, if (i % 4 == 0) 2.6f else 1.7f, Color.argb(alpha, 255, 255, 255))
                    }
                } else {
                    val sunX = if (env == EnvKind.PARK_SUNSET) w * 0.50f else w * 0.78f
                    val sunY = if (env == EnvKind.PARK_SUNSET) hy - min(w, h) * 0.04f else h * 0.15f
                    val sunR = if (env == EnvKind.PARK_SUNSET) min(w, h) * 0.11f else min(w, h) * 0.058f
                    fillPaint.shader = RadialGradient(
                        sunX, sunY, sunR * 3.2f,
                        intArrayOf(Color.argb(170, 255, 241, 184), Color.argb(55, 255, 196, 108), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(sunX, sunY, sunR * 3.2f, fillPaint)
                    fillPaint.shader = null
                    fillCircle(canvas, sunX, sunY, sunR, Color.rgb(255, 248, 214))
                }

                // Soft volumetric drifting clouds
                val cloudCol = if (env == EnvKind.GRAVEYARD || tod == TimeOfDay.NIGHT) {
                    Color.argb(65, 148, 163, 184)
                } else if (env == EnvKind.PARK_SUNSET || tod == TimeOfDay.SUNSET) {
                    Color.argb(180, 255, 214, 170)
                } else {
                    Color.argb(215, 255, 255, 255)
                }
                for (c in 0..3) {
                    val cx = ((c * w * 0.34f + t * (8f + c * 2f)) % (w + 180f)) - 90f
                    val cy = h * (0.12f + (c % 2) * 0.09f)
                    val s = min(w, h) * (0.045f + (c % 3) * 0.01f)
                    fillOval(canvas, cx, cy, s * 1.6f, s * 0.65f, cloudCol)
                    fillOval(canvas, cx - s * 0.7f, cy + s * 0.12f, s * 1.1f, s * 0.5f, shadeColor(cloudCol, -0.04f))
                    fillOval(canvas, cx + s * 0.75f, cy + s * 0.1f, s * 1.0f, s * 0.48f, cloudCol)
                }

                // Distant rolling hills for depth parallax
                val hillCol = when {
                    env == EnvKind.GRAVEYARD || tod == TimeOfDay.NIGHT -> Color.rgb(24, 38, 48)
                    env == EnvKind.PARK_SUNSET || tod == TimeOfDay.SUNSET -> Color.rgb(86, 68, 72)
                    else -> Color.rgb(108, 168, 110)
                }
                val hillPath = Path().apply {
                    moveTo(0f, hy + 6f)
                    var px = 0f
                    while (px <= w + 40f) {
                        val yy = hy - abs(sin((px / w) * 3.14f + 0.6f)) * h * 0.065f - sin((px / w) * 7f) * h * 0.015f
                        lineTo(px, yy)
                        px += w / 16f
                    }
                    lineTo(w, hy + 18f)
                    lineTo(0f, hy + 18f)
                    close()
                }
                fillPaint.color = hillCol
                canvas.drawPath(hillPath, fillPaint)

                // Ground plane
                val (gFar, gNear) = when (env) {
                    EnvKind.CITY -> Color.rgb(112, 118, 126) to Color.rgb(74, 80, 88)
                    EnvKind.GRAVEYARD -> Color.rgb(34, 58, 42) to Color.rgb(22, 42, 30)
                    EnvKind.PARK_SUNSET -> Color.rgb(92, 122, 62) to Color.rgb(58, 92, 46)
                    else -> Color.rgb(106, 174, 78) to Color.rgb(68, 134, 54)
                }
                fillPaint.shader = LinearGradient(0f, hy, 0f, h, gFar, gNear, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, hy, w, h, fillPaint)
                fillPaint.shader = null

                // Perspective receding path / road
                if (env == EnvKind.CITY) {
                    val rFL = cam.project(-2.9f, 0f, 18f)
                    val rFR = cam.project(2.9f, 0f, 18f)
                    val rNR = cam.project(2.9f, 0f, -2f)
                    val rNL = cam.project(-2.9f, 0f, -2f)
                    drawQuad(canvas, rFL.sx, rFL.sy, rFR.sx, rFR.sy, rNR.sx, rNR.sy, rNL.sx, rNL.sy, Color.rgb(64, 68, 74))
                    // Sidewalks
                    val sL1 = cam.project(-4.8f, 0f, 18f); val sL2 = cam.project(-4.8f, 0f, -2f)
                    drawQuad(canvas, sL1.sx, sL1.sy, rFL.sx, rFL.sy, rNL.sx, rNL.sy, sL2.sx, sL2.sy, Color.rgb(198, 202, 206))
                    val sR1 = cam.project(4.8f, 0f, 18f); val sR2 = cam.project(4.8f, 0f, -2f)
                    drawQuad(canvas, rFR.sx, rFR.sy, sR1.sx, sR1.sy, sR2.sx, sR2.sy, rNR.sx, rNR.sy, Color.rgb(198, 202, 206))
                    // Dashed white lane line
                    for (z in 0..16 step 2) {
                        val p0 = cam.project(0f, 0f, z.toFloat())
                        val p1 = cam.project(0f, 0f, z + 0.9f)
                        strokeLine(canvas, p0.sx, p0.sy, p1.sx, p1.sy, Color.argb(215, 248, 250, 252), (p0.scale * 0.08f).coerceIn(2f, 8f))
                    }
                } else {
                    val pathCol = when (env) {
                        EnvKind.GRAVEYARD -> Color.rgb(88, 78, 66)
                        EnvKind.PARK_SUNSET -> Color.rgb(186, 152, 112)
                        else -> Color.rgb(212, 178, 132)
                    }
                    val pFL = cam.project(-1.55f, 0f, 18f)
                    val pFR = cam.project(1.55f, 0f, 18f)
                    val pNR = cam.project(1.9f, 0f, -2f)
                    val pNL = cam.project(-1.9f, 0f, -2f)
                    drawQuad(canvas, pFL.sx, pFL.sy, pFR.sx, pFR.sy, pNR.sx, pNR.sy, pNL.sx, pNL.sy, pathCol)
                    // Soft sunlit center highlight along dirt path
                    val hFL = cam.project(-0.6f, 0f, 18f); val hFR = cam.project(0.6f, 0f, 18f)
                    val hNR = cam.project(0.8f, 0f, -2f); val hNL = cam.project(-0.8f, 0f, -2f)
                    drawQuad(canvas, hFL.sx, hFL.sy, hFR.sx, hFR.sy, hNR.sx, hNR.sy, hNL.sx, hNL.sy, withAlpha(shadeColor(pathCol, 0.16f), 0.55f))
                }
            }
        }
    }

    private fun queueEnvironmentProps(
        canvas: Canvas,
        cam: Camera3D,
        env: EnvKind,
        tod: TimeOfDay,
        t: Float,
        list: MutableList<Pair<Float, () -> Unit>>
    ) {
        val sh = sunVector(tod, env)
        when (env) {
            EnvKind.VILLAGE -> {
                list.add(10.5f to { draw3DHouse(canvas, cam, -4.4f, 10.5f, 3.2f, 2.3f, Color.rgb(242, 232, 208), Color.rgb(52, 118, 178), sh) })
                list.add(11.8f to { draw3DHouse(canvas, cam, 4.1f, 11.8f, 3.4f, 2.4f, Color.rgb(245, 224, 198), Color.rgb(186, 78, 56), sh) })
                list.add(9.2f to { draw3DTree(canvas, cam, -6.4f, 9.2f, 3.8f, Color.rgb(56, 134, 52), sh, t, 1) })
                list.add(9.8f to { draw3DTree(canvas, cam, 6.2f, 9.8f, 4.0f, Color.rgb(48, 122, 46), sh, t, 2) })
                list.add(7.2f to { draw3DTree(canvas, cam, -4.8f, 7.2f, 3.2f, Color.rgb(72, 152, 58), sh, t, 3) })
                list.add(6.6f to { draw3DFence(canvas, cam, -4.2f, -1.9f, 6.6f) })
                list.add(6.4f to { draw3DFence(canvas, cam, 2.1f, 4.6f, 6.4f) })
                list.add(5.1f to { draw3DTubeWell(canvas, cam, 3.1f, 5.1f) })
                // Scattered village flowers
                for (i in 0..8) {
                    val fx = if (i % 2 == 0) -2.6f - (i * 0.25f) else 2.4f + (i * 0.2f)
                    val fz = 1.6f + (i % 4) * 1.1f
                    list.add(fz to {
                        val p = cam.project(fx, 0f, fz)
                        val r = (p.scale * 0.08f).coerceIn(2.5f, 9f)
                        fillCircle(canvas, p.sx, p.sy, r, if (i % 3 == 0) Color.rgb(250, 204, 21) else Color.rgb(244, 114, 182))
                        fillCircle(canvas, p.sx, p.sy, r * 0.4f, Color.WHITE)
                    })
                }
            }
            EnvKind.CITY -> {
                list.add(12f to { draw3DBuilding(canvas, cam, -5.8f, 12f, 3.2f, 6.2f, Color.rgb(218, 226, 236), Color.rgb(220, 76, 62)) })
                list.add(10f to { draw3DBuilding(canvas, cam, -5.4f, 10f, 3.0f, 4.8f, Color.rgb(238, 226, 208), Color.rgb(42, 134, 168)) })
                list.add(11.5f to { draw3DBuilding(canvas, cam, 5.6f, 11.5f, 3.4f, 5.8f, Color.rgb(226, 232, 240), Color.rgb(46, 152, 98)) })
                list.add(9.2f to { draw3DBuilding(canvas, cam, 5.3f, 9.2f, 2.8f, 4.2f, Color.rgb(246, 222, 204), Color.rgb(186, 112, 48)) })
                list.add(6.4f to { draw3DLampPost(canvas, cam, -3.5f, 6.4f, tod == TimeOfDay.NIGHT) })
                list.add(6.4f to { draw3DLampPost(canvas, cam, 3.5f, 6.4f, tod == TimeOfDay.NIGHT) })
            }
            EnvKind.BEDROOM -> {
                list.add(5.6f to { draw3DBed(canvas, cam, -2.5f, 5.6f) })
                list.add(6.2f to { draw3DWardrobe(canvas, cam, 3.0f, 6.2f) })
                list.add(3.2f to { draw3DRug(canvas, cam, 0f, 3.2f, 2.5f, 1.1f, Color.rgb(168, 72, 62)) })
            }
            EnvKind.LIVING_ROOM -> {
                list.add(5.8f to { draw3DSofa(canvas, cam, -1.8f, 5.8f, Color.rgb(88, 118, 146)) })
                list.add(5.9f to { draw3DWallTv(canvas, cam, 2.4f, 5.9f) })
                list.add(3.4f to { draw3DRug(canvas, cam, 0f, 3.4f, 2.8f, 1.2f, Color.rgb(142, 92, 64)) })
                list.add(4.0f to { draw3DCoffeeTable(canvas, cam, -1.5f, 4.0f) })
            }
            EnvKind.OFFICE -> {
                list.add(4.4f to { draw3DOfficeCounter(canvas, cam, 0f, 4.4f) })
                list.add(6.6f to { draw3DWardrobe(canvas, cam, -3.8f, 6.6f, Color.rgb(104, 116, 130)) })
                list.add(6.6f to { draw3DWardrobe(canvas, cam, 3.8f, 6.6f, Color.rgb(104, 116, 130)) })
            }
            EnvKind.MOSQUE -> {
                list.add(11.5f to { draw3DMosque(canvas, cam, 0f, 11.5f) })
                list.add(8.2f to { draw3DTree(canvas, cam, -5.2f, 8.2f, 3.9f, Color.rgb(42, 112, 54), sh, t, 4) })
                list.add(8.5f to { draw3DTree(canvas, cam, 5.1f, 8.5f, 3.9f, Color.rgb(42, 112, 54), sh, t, 5) })
            }
            EnvKind.GRAVEYARD -> {
                list.add(12f to { draw3DMosque(canvas, cam, -3.4f, 12f, isNight = true) })
                list.add(7.2f to { draw3DTree(canvas, cam, 5.0f, 7.2f, 4.2f, Color.rgb(28, 56, 38), sh, t, 6) })
                list.add(6.6f to { draw3DTree(canvas, cam, -6.0f, 6.6f, 3.8f, Color.rgb(24, 48, 34), sh, t, 7) })
                list.add(5.0f to { draw3DGraveStone(canvas, cam, -2.5f, 5.0f) })
                list.add(5.4f to { draw3DGraveStone(canvas, cam, 2.2f, 5.4f) })
                list.add(3.6f to { draw3DGraveStone(canvas, cam, 3.2f, 3.6f) })
            }
            EnvKind.PARK_SUNSET -> {
                list.add(8.5f to { draw3DTree(canvas, cam, -5.2f, 8.5f, 3.9f, Color.rgb(58, 96, 44), sh, t, 8) })
                list.add(8.8f to { draw3DTree(canvas, cam, 5.0f, 8.8f, 3.7f, Color.rgb(66, 102, 46), sh, t, 9) })
                list.add(5.5f to { draw3DBench(canvas, cam, -2.8f, 5.5f) })
                list.add(5.5f to { draw3DBench(canvas, cam, 2.8f, 5.5f) })
                list.add(6.2f to { draw3DLampPost(canvas, cam, -4.1f, 6.2f, true) })
                list.add(6.2f to { draw3DLampPost(canvas, cam, 4.1f, 6.2f, true) })
            }
        }
    }

    private fun draw3DHouse(
        canvas: Canvas, cam: Camera3D, x: Float, z: Float, w: Float, h: Float,
        wallCol: Int, roofCol: Int, sh: Pair<Float, Float>
    ) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        val hw = w * 0.5f * s
        val hh = h * s
        val sideW = hw * 0.42f
        val roofPeak = hh * 0.58f

        // Ground cast shadow
        fillOval(canvas, b.sx + sh.first * hh * 0.5f, b.sy + 4f, hw * 1.25f, hh * 0.14f, Color.argb(65, 18, 28, 16))
        // Front wall
        fillRect(canvas, b.sx - hw, b.sy - hh, hw * 2f, hh, wallCol)
        // Side shaded wall (3D perspective face)
        val sideSign = if (x < 0f) 1f else -1f
        val fx = b.sx + sideSign * hw
        drawQuad(canvas, fx, b.sy - hh, fx + sideSign * sideW, b.sy - hh * 0.88f, fx + sideSign * sideW, b.sy - hh * 0.04f, fx, b.sy, shadeColor(wallCol, -0.18f))
        // Pitched roof
        val rPath = Path().apply {
            moveTo(b.sx - hw * 1.12f, b.sy - hh + 4f)
            lineTo(b.sx, b.sy - hh - roofPeak)
            lineTo(b.sx + hw * 1.12f, b.sy - hh + 4f)
            close()
        }
        fillPaint.color = roofCol
        canvas.drawPath(rPath, fillPaint)
        val rSide = Path().apply {
            moveTo(b.sx, b.sy - hh - roofPeak)
            lineTo(fx + sideSign * sideW * 1.08f, b.sy - hh * 0.86f)
            lineTo(fx, b.sy - hh + 4f)
            close()
        }
        fillPaint.color = shadeColor(roofCol, -0.22f)
        canvas.drawPath(rSide, fillPaint)
        // Wooden door & shuttered window
        val dw = hw * 0.36f
        val dh = hh * 0.52f
        fillRect(canvas, b.sx - dw * 0.5f, b.sy - dh, dw, dh, Color.rgb(118, 72, 42))
        val ww = hw * 0.32f
        val wh = hh * 0.28f
        fillRect(canvas, b.sx - hw * 0.72f, b.sy - hh * 0.65f, ww, wh, Color.rgb(164, 212, 240))
        strokeRect(canvas, b.sx - hw * 0.72f, b.sy - hh * 0.65f, ww, wh, Color.rgb(108, 70, 42), 2.5f)
    }

    private fun draw3DTree(
        canvas: Canvas, cam: Camera3D, x: Float, z: Float, height: Float,
        foliageCol: Int, sh: Pair<Float, Float>, t: Float, seed: Int
    ) {
        val base = cam.project(x, 0f, z)
        val s = base.scale
        val trunkH = height * 0.48f * s
        val trunkW = (0.28f * s).coerceIn(5f, 40f)
        val canopyR = height * 0.32f * s
        val sway = sin(t * 1.4f + seed) * canopyR * 0.045f

        // Ground cast shadow
        fillOval(canvas, base.sx + sh.first * trunkH * 0.85f, base.sy + 3f, canopyR * 1.15f, canopyR * 0.28f, Color.argb(68, 14, 24, 14))
        // Shaded trunk cylinder
        fillPaint.shader = LinearGradient(
            base.sx - trunkW * 0.5f, 0f, base.sx + trunkW * 0.5f, 0f,
            Color.rgb(138, 94, 58), Color.rgb(86, 56, 34), Shader.TileMode.CLAMP
        )
        canvas.drawRect(base.sx - trunkW * 0.5f, base.sy - trunkH, base.sx + trunkW * 0.5f, base.sy, fillPaint)
        fillPaint.shader = null
        // Multi-sphere volumetric shaded foliage crown
        val cy = base.sy - trunkH - canopyR * 0.45f
        val puffs = listOf(
            Triple(-0.55f, 0.16f, 0.76f),
            Triple(0.58f, 0.12f, 0.74f),
            Triple(0f, -0.35f, 0.85f),
            Triple(-0.22f, -0.10f, 0.72f),
            Triple(0.24f, -0.08f, 0.70f)
        )
        for ((ox, oy, rr) in puffs) {
            val px = base.sx + ox * canopyR + sway
            val py = cy + oy * canopyR
            val rad = rr * canopyR
            fillPaint.shader = RadialGradient(
                px - rad * 0.3f, py - rad * 0.3f, rad * 1.35f,
                intArrayOf(shadeColor(foliageCol, 0.24f), foliageCol, shadeColor(foliageCol, -0.28f)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(px, py, rad, fillPaint)
            fillPaint.shader = null
        }
    }

    private fun draw3DFence(canvas: Canvas, cam: Camera3D, x0: Float, x1: Float, z: Float) {
        val col = Color.rgb(152, 108, 66)
        val p0 = cam.project(x0, 0.55f, z); val p1 = cam.project(x1, 0.55f, z)
        val p2 = cam.project(x0, 0.28f, z); val p3 = cam.project(x1, 0.28f, z)
        strokeLine(canvas, p0.sx, p0.sy, p1.sx, p1.sy, col, (p0.scale * 0.08f).coerceIn(2.5f, 8f))
        strokeLine(canvas, p2.sx, p2.sy, p3.sx, p3.sy, shadeColor(col, -0.12f), (p0.scale * 0.08f).coerceIn(2.5f, 8f))
        val posts = 4
        for (i in 0..posts) {
            val px = x0 + (x1 - x0) * (i / posts.toFloat())
            val pb = cam.project(px, 0f, z)
            val pt = cam.project(px, 0.72f, z)
            strokeLine(canvas, pb.sx, pb.sy, pt.sx, pt.sy, shadeColor(col, -0.18f), (pb.scale * 0.09f).coerceIn(3f, 9f))
        }
    }

    private fun draw3DTubeWell(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        fillOval(canvas, b.sx, b.sy, s * 0.55f, s * 0.16f, Color.rgb(176, 182, 186))
        fillRect(canvas, b.sx - s * 0.09f, b.sy - s * 0.85f, s * 0.18f, s * 0.85f, Color.rgb(66, 118, 86))
        strokeLine(canvas, b.sx, b.sy - s * 0.72f, b.sx - s * 0.34f, b.sy - s * 0.42f, Color.rgb(42, 74, 54), (s * 0.06f).coerceIn(2f, 7f))
        fillCircle(canvas, b.sx, b.sy - s * 0.86f, (s * 0.11f).coerceIn(4f, 14f), Color.rgb(52, 92, 68))
    }

    private fun draw3DBuilding(
        canvas: Canvas, cam: Camera3D, x: Float, z: Float, w: Float, h: Float,
        col: Int, awningCol: Int
    ) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        val hw = w * 0.5f * s
        val hh = h * s
        fillRect(canvas, b.sx - hw, b.sy - hh, hw * 2f, hh, col)
        fillRect(canvas, b.sx + (if (x < 0f) hw else -hw - hw * 0.25f), b.sy - hh, hw * 0.25f, hh, shadeColor(col, -0.18f))
        // Windows grid
        val cols = 3
        val rows = 4
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val wx = b.sx - hw * 0.76f + c * (hw * 0.56f)
                val wy = b.sy - hh * 0.88f + r * (hh * 0.18f)
                fillRect(canvas, wx, wy, hw * 0.32f, hh * 0.11f, Color.rgb(122, 168, 204))
            }
        }
        // Shop awning
        fillRect(canvas, b.sx - hw * 0.92f, b.sy - hh * 0.24f, hw * 1.84f, hh * 0.06f, awningCol)
    }

    private fun draw3DLampPost(canvas: Canvas, cam: Camera3D, x: Float, z: Float, lit: Boolean) {
        val b = cam.project(x, 0f, z)
        val top = cam.project(x, 3.0f, z)
        strokeLine(canvas, b.sx, b.sy, top.sx, top.sy, Color.rgb(44, 52, 62), (b.scale * 0.09f).coerceIn(3f, 10f))
        val r = (top.scale * 0.18f).coerceIn(4f, 16f)
        if (lit) {
            fillCircle(canvas, top.sx, top.sy, r * 2.8f, Color.argb(65, 255, 212, 112))
        }
        fillCircle(canvas, top.sx, top.sy, r, if (lit) Color.rgb(255, 240, 174) else Color.rgb(220, 228, 236))
    }

    private fun draw3DRug(canvas: Canvas, cam: Camera3D, x: Float, z: Float, rx: Float, rz: Float, col: Int) {
        val p = cam.project(x, 0f, z)
        fillOval(canvas, p.sx, p.sy, rx * p.scale, rz * p.scale * 0.42f, col)
        fillOval(canvas, p.sx, p.sy, rx * p.scale * 0.82f, rz * p.scale * 0.32f, shadeColor(col, 0.14f))
    }

    private fun draw3DBed(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val p = cam.project(x, 0f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 1.25f, p.sy - s * 0.65f, s * 2.5f, s * 0.65f, Color.rgb(122, 78, 48))
        fillRect(canvas, p.sx - s * 1.18f, p.sy - s * 0.92f, s * 2.36f, s * 0.38f, Color.rgb(232, 238, 246))
        fillRect(canvas, p.sx - s * 1.18f, p.sy - s * 0.92f, s * 1.35f, s * 0.38f, Color.rgb(78, 128, 168))
        fillOval(canvas, p.sx + s * 0.72f, p.sy - s * 0.95f, s * 0.36f, s * 0.16f, Color.WHITE)
    }

    private fun draw3DWardrobe(canvas: Canvas, cam: Camera3D, x: Float, z: Float, col: Int = Color.rgb(138, 92, 56)) {
        val p = cam.project(x, 0f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 0.75f, p.sy - s * 2.4f, s * 1.5f, s * 2.4f, col)
        strokeLine(canvas, p.sx, p.sy - s * 2.3f, p.sx, p.sy - s * 0.1f, shadeColor(col, -0.3f), 3f)
        fillCircle(canvas, p.sx - s * 0.12f, p.sy - s * 1.2f, (s * 0.05f).coerceIn(2f, 6f), Color.rgb(220, 196, 118))
        fillCircle(canvas, p.sx + s * 0.12f, p.sy - s * 1.2f, (s * 0.05f).coerceIn(2f, 6f), Color.rgb(220, 196, 118))
    }

    private fun draw3DSofa(canvas: Canvas, cam: Camera3D, x: Float, z: Float, col: Int) {
        val p = cam.project(x, 0f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 1.35f, p.sy - s * 1.05f, s * 2.7f, s * 0.7f, shadeColor(col, -0.14f))
        fillRect(canvas, p.sx - s * 1.35f, p.sy - s * 0.56f, s * 2.7f, s * 0.42f, col)
        fillRect(canvas, p.sx - s * 1.5f, p.sy - s * 0.78f, s * 0.25f, s * 0.78f, shadeColor(col, -0.22f))
        fillRect(canvas, p.sx + s * 1.25f, p.sy - s * 0.78f, s * 0.25f, s * 0.78f, shadeColor(col, -0.22f))
    }

    private fun draw3DWallTv(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val p = cam.project(x, 1.55f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 1.0f, p.sy - s * 0.58f, s * 2.0f, s * 1.15f, Color.rgb(20, 24, 32))
        fillRect(canvas, p.sx - s * 0.9f, p.sy - s * 0.48f, s * 1.8f, s * 0.95f, Color.rgb(42, 68, 92))
    }

    private fun draw3DCoffeeTable(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val p = cam.project(x, 0f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 0.85f, p.sy - s * 0.48f, s * 1.7f, s * 0.14f, Color.rgb(142, 96, 58))
        fillRect(canvas, p.sx - s * 0.72f, p.sy - s * 0.34f, s * 0.12f, s * 0.34f, Color.rgb(98, 66, 40))
        fillRect(canvas, p.sx + s * 0.6f, p.sy - s * 0.34f, s * 0.12f, s * 0.34f, Color.rgb(98, 66, 40))
    }

    private fun draw3DOfficeCounter(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val p = cam.project(x, 0f, z)
        val s = p.scale
        fillRect(canvas, p.sx - s * 3.2f, p.sy - s * 1.05f, s * 6.4f, s * 1.05f, Color.rgb(236, 240, 244))
        fillRect(canvas, p.sx - s * 3.25f, p.sy - s * 1.14f, s * 6.5f, s * 0.12f, Color.rgb(74, 86, 102))
        // Tinted glass divider panels
        fillRect(canvas, p.sx - s * 2.8f, p.sy - s * 1.95f, s * 5.6f, s * 0.82f, Color.argb(90, 148, 198, 224))
        strokeRect(canvas, p.sx - s * 2.8f, p.sy - s * 1.95f, s * 5.6f, s * 0.82f, Color.rgb(100, 116, 139), 2.5f)
        for (dx in listOf(-1.6f, 0f, 1.6f)) {
            fillRect(canvas, p.sx + (dx - 0.35f) * s, p.sy - s * 1.55f, s * 0.7f, s * 0.45f, Color.rgb(34, 42, 54))
        }
    }

    private fun draw3DMosque(canvas: Canvas, cam: Camera3D, x: Float, z: Float, isNight: Boolean = false) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        val wall = if (isNight) Color.rgb(186, 198, 208) else Color.rgb(246, 244, 238)
        val dome = if (isNight) Color.rgb(24, 98, 66) else Color.rgb(34, 142, 86)
        fillRect(canvas, b.sx - s * 2.6f, b.sy - s * 2.2f, s * 5.2f, s * 2.2f, wall)
        // Side minarets
        for (side in listOf(-2.9f, 2.9f)) {
            val mx = b.sx + side * s
            fillRect(canvas, mx - s * 0.28f, b.sy - s * 4.2f, s * 0.56f, s * 4.2f, shadeColor(wall, -0.06f))
            fillCircle(canvas, mx, b.sy - s * 4.25f, s * 0.30f, dome)
        }
        // Main shaded emerald dome
        fillPaint.shader = RadialGradient(
            b.sx - s * 0.45f, b.sy - s * 3.1f, s * 1.9f,
            intArrayOf(shadeColor(dome, 0.25f), dome, shadeColor(dome, -0.26f)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(b.sx, b.sy - s * 2.25f, s * 1.45f, fillPaint)
        fillPaint.shader = null
        // Arched entrance
        fillRect(canvas, b.sx - s * 0.52f, b.sy - s * 1.3f, s * 1.04f, s * 1.3f, Color.rgb(34, 52, 48))
        fillCircle(canvas, b.sx, b.sy - s * 1.3f, s * 0.52f, Color.rgb(34, 52, 48))
    }

    private fun draw3DGraveStone(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        fillOval(canvas, b.sx, b.sy, s * 0.65f, s * 0.18f, Color.rgb(52, 48, 42))
        fillRect(canvas, b.sx - s * 0.24f, b.sy - s * 0.72f, s * 0.48f, s * 0.72f, Color.rgb(122, 128, 134))
        fillCircle(canvas, b.sx, b.sy - s * 0.72f, s * 0.24f, Color.rgb(138, 144, 150))
    }

    private fun draw3DBench(canvas: Canvas, cam: Camera3D, x: Float, z: Float) {
        val b = cam.project(x, 0f, z)
        val s = b.scale
        fillRect(canvas, b.sx - s * 0.9f, b.sy - s * 0.65f, s * 1.8f, s * 0.22f, Color.rgb(138, 86, 48))
        fillRect(canvas, b.sx - s * 0.9f, b.sy - s * 0.36f, s * 1.8f, s * 0.14f, Color.rgb(118, 72, 38))
        fillRect(canvas, b.sx - s * 0.78f, b.sy - s * 0.34f, s * 0.1f, s * 0.34f, Color.rgb(44, 48, 54))
        fillRect(canvas, b.sx + s * 0.68f, b.sy - s * 0.34f, s * 0.1f, s * 0.34f, Color.rgb(44, 48, 54))
    }

    // -------------------------------------------------------------------------
    // 3D-SHADED ARTICULATED CHARACTERS (Cast Shadows, Volumetric Limbs, Face)
    // -------------------------------------------------------------------------

    private data class Pose3D(
        val legL: Pair<Float, Float>,
        val legR: Pair<Float, Float>,
        val armL: Pair<Float, Float>,
        val armR: Pair<Float, Float>,
        val torsoBob: Float = 0f,
        val leanRad: Float = 0f,
        val headTiltRad: Float = 0f,
        val airLift: Float = 0f
    )

    private fun joint(px: Float, py: Float, a: Float, len: Float): Pair<Float, Float> =
        (px + sin(a) * len) to (py + cos(a) * len)

    private fun compute3DPose(
        action: CharacterAction,
        emotion: CharacterEmotion,
        t: Float,
        isSpeaking: Boolean,
        seed: Int
    ): Pose3D {
        val br = sin(t * 2.1f + seed) * 2.2f
        val g = if (isSpeaking) sin(t * 6.8f) * 0.26f else 0f
        return when (action) {
            CharacterAction.WALK -> {
                val ph = t * 6.4f + seed * 0.3f
                val sw = sin(ph)
                val cs = cos(ph)
                Pose3D(
                    legL = (sw * 0.44f) to (-max(0f, cs) * 0.56f - max(0f, -sw) * 0.12f - 0.03f),
                    legR = (-sw * 0.44f) to (-max(0f, -cs) * 0.56f - max(0f, sw) * 0.12f - 0.03f),
                    armL = (-sw * 0.42f + g * 0.4f) to (0.30f + max(0f, -sw) * 0.24f),
                    armR = (sw * 0.42f - g * 0.4f) to (0.30f + max(0f, sw) * 0.24f),
                    torsoBob = -abs(cs) * 3.8f,
                    leanRad = 0.06f
                )
            }
            CharacterAction.RUN -> {
                val ph = t * 10.6f + seed * 0.3f
                val sw = sin(ph)
                val cs = cos(ph)
                Pose3D(
                    legL = (sw * 0.72f) to (-max(0f, cs) * 0.88f - max(0f, -sw) * 0.28f - 0.08f),
                    legR = (-sw * 0.72f) to (-max(0f, -cs) * 0.88f - max(0f, sw) * 0.28f - 0.08f),
                    armL = (-sw * 0.82f) to 1.08f,
                    armR = (sw * 0.82f) to 1.08f,
                    torsoBob = -abs(cs) * 5.2f,
                    leanRad = 0.15f,
                    airLift = max(0f, abs(sw) - 0.38f) * 18f
                )
            }
            CharacterAction.CRY -> {
                val sob = sin(t * 7f)
                Pose3D(
                    legL = 0.04f to -0.02f, legR = -0.04f to -0.01f,
                    armL = (0.62f + sob * 0.05f) to 1.62f,
                    armR = (0.56f - sob * 0.05f) to 1.68f,
                    torsoBob = abs(sob) * 3f,
                    leanRad = 0.09f,
                    headTiltRad = 0.14f
                )
            }
            CharacterAction.POINT -> Pose3D(
                legL = 0.05f to -0.02f, legR = -0.05f to -0.01f,
                armL = 0.08f to 0.24f,
                armR = (1.42f + g * 0.16f) to 0.10f,
                torsoBob = br, leanRad = 0.05f
            )
            CharacterAction.WAVE -> Pose3D(
                legL = 0.04f to -0.02f, legR = -0.04f to -0.01f,
                armL = 0.08f to 0.20f,
                armR = 2.18f to (sin(t * 9.5f) * 0.55f),
                torsoBob = br, headTiltRad = -0.05f
            )
            CharacterAction.SIT -> Pose3D(
                legL = 1.45f to -1.42f, legR = 1.38f to -1.38f,
                armL = (0.35f + g) to 0.72f, armR = (0.28f - g) to 0.68f,
                torsoBob = br * 0.5f
            )
            CharacterAction.JUMP -> {
                val jf = abs(sin(t * 5.2f))
                Pose3D(
                    legL = (0.22f * jf) to (-0.36f * jf),
                    legR = (-0.12f * jf) to (-0.32f * jf),
                    armL = (2.0f * jf + 0.15f) to 0.3f,
                    armR = (1.85f * jf + 0.15f) to 0.3f,
                    airLift = jf * 42f
                )
            }
            CharacterAction.PRAY -> Pose3D(
                legL = 0.04f to -0.02f, legR = -0.04f to -0.01f,
                armL = 0.55f to 1.32f, armR = 0.52f to 1.35f,
                torsoBob = br * 0.5f, headTiltRad = 0.09f
            )
            CharacterAction.TALK -> Pose3D(
                legL = 0.04f to -0.02f, legR = -0.04f to -0.01f,
                armL = (0.18f + abs(g) * 0.65f) to (0.58f + g * 0.7f),
                armR = (0.26f + abs(g) * 0.75f) to (0.72f - g * 0.8f),
                torsoBob = br * 0.6f, headTiltRad = sin(t * 3.4f) * 0.05f
            )
            else -> Pose3D(
                legL = 0.04f to -0.02f, legR = -0.04f to -0.01f,
                armL = (0.09f + abs(g) * 0.3f) to (0.22f + abs(g) * 0.35f),
                armR = (0.06f + abs(g) * 0.3f) to (0.20f + abs(g) * 0.35f),
                torsoBob = br * 0.7f,
                headTiltRad = if (emotion == CharacterEmotion.SAD) 0.10f else sin(t * 1.4f + seed) * 0.025f
            )
        }
    }

    private fun draw3DCharacter(
        canvas: Canvas,
        cam: Camera3D,
        rig: CharacterRig,
        spec: ActorSpec,
        worldX: Float,
        worldZ: Float,
        timeSec: Float,
        isSpeaking: Boolean,
        audioAmp: Float,
        shadowDir: Pair<Float, Float>,
        isNight: Boolean
    ) {
        val anchor = cam.project(worldX, 0f, worldZ)
        val charWorldH = (if (rig.isChild) 1.48f else 1.88f) * rig.scaleFactor * spec.scale
        val pxH = charWorldH * anchor.scale
        val scale = pxH / 410f
        if (scale < 0.08f) return

        val pose = compute3DPose(spec.action, spec.emotion, timeSec, isSpeaking, rig.id.hashCode() and 0xFF)
        val build = rig.buildFactor * (if (rig.isChild) 0.82f else 1f)
        val skin = rig.skinColor.toArgb()
        val shirt = rig.shirtColor.toArgb()
        val pants = rig.pantsColor.toArgb()
        val secondary = rig.secondaryColor.toArgb()
        val shoe = rig.shoeColor.toArgb()
        val hair = if (rig.isElder && rig.hairColor == androidx.compose.ui.graphics.Color(0xFF17202B)) {
            Color.rgb(198, 204, 212)
        } else rig.hairColor.toArgb()

        val upperLeg = if (rig.isChild) 74f else 90f
        val lowerLeg = if (rig.isChild) 68f else 88f
        val hipY = -182f
        val torsoH = if (rig.isChild) 86f else 106f

        val hipL = -15f * build to hipY
        val hipR = 15f * build to hipY
        val knL = joint(hipL.first, hipL.second, pose.legL.first, upperLeg)
        val ankL = joint(knL.first, knL.second, pose.legL.first + pose.legL.second, lowerLeg)
        val knR = joint(hipR.first, hipR.second, pose.legR.first, upperLeg)
        val ankR = joint(knR.first, knR.second, pose.legR.first + pose.legR.second, lowerLeg)

        // Exact grounding IK — legs never float or sink regardless of torso lean!
        val lowestAnkY = max(ankL.second, ankR.second) + 14f
        val rootY = -lowestAnkY - pose.airLift

        // Realistic cast ground shadow skewed by sun angle
        val shFade = (1f - pose.airLift / 160f).coerceIn(0.4f, 1f)
        val shLen = pxH * 0.44f * shFade
        fillOval(
            canvas,
            anchor.sx + shadowDir.first * shLen * 0.52f,
            anchor.sy + 4f * scale,
            shLen * 0.72f,
            (16f * scale * shFade).coerceAtLeast(4f),
            Color.argb(if (isNight) 90 else 72, 10, 16, 24)
        )
        // Dark contact occlusion directly beneath feet
        fillOval(
            canvas, anchor.sx, anchor.sy + 2f * scale,
            34f * build * scale * shFade, (9f * scale * shFade).coerceAtLeast(3f),
            Color.argb(95, 8, 12, 18)
        )

        canvas.save()
        canvas.translate(anchor.sx, anchor.sy)
        canvas.scale(if (spec.facingLeft) -scale else scale, scale)
        canvas.translate(0f, rootY)

        val outfit = rig.outfitKind
        val isLungi = outfit == OutfitKind.LUNGI
        val isSaree = outfit == OutfitKind.SAREE

        // 1. LEGS (always grounded, shaded 3D capsules)
        val legCol = if (isLungi) skin else pants
        draw3DCapsule(canvas, hipL.first, hipL.second, knL.first, knL.second, 27f * build, 22f * build, shadeColor(legCol, -0.10f))
        draw3DCapsule(canvas, knL.first, knL.second, ankL.first, ankL.second, 21f * build, 16f * build, shadeColor(legCol, -0.08f))
        draw3DShoe(canvas, ankL.first, ankL.second, shoe, build)

        draw3DCapsule(canvas, hipR.first, hipR.second, knR.first, knR.second, 27f * build, 22f * build, legCol)
        draw3DCapsule(canvas, knR.first, knR.second, ankR.first, ankR.second, 21f * build, 16f * build, legCol)
        draw3DShoe(canvas, ankR.first, ankR.second, shoe, build)

        // Swaying lower garment (lungi / saree)
        val stride = abs(pose.legL.first - pose.legR.first) * 38f
        if (isLungi || isSaree) {
            val gCol = if (isLungi) (rig.lungiColor?.toArgb() ?: pants) else shirt
            val path = Path().apply {
                moveTo(-30f * build, hipY - 6f)
                lineTo(30f * build, hipY - 6f)
                lineTo(34f * build + stride, hipY + 132f)
                lineTo(-34f * build - stride, hipY + 132f)
                close()
            }
            fillPaint.shader = LinearGradient(
                -34f * build, 0f, 34f * build, 0f,
                shadeColor(gCol, 0.14f), shadeColor(gCol, -0.22f), Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, fillPaint)
            fillPaint.shader = null
            if (isSaree) {
                strokeLine(canvas, -34f * build - stride, hipY + 124f, 34f * build + stride, hipY + 124f, secondary, 7f)
            }
        }

        // 2. UPPER BODY PIVOT (applies lean ONLY above hips -> zero foot sliding!)
        canvas.save()
        canvas.rotate((pose.leanRad * 180f / PI).toFloat(), 0f, hipY)

        val shY = hipY - torsoH + pose.torsoBob
        val shL = -30f * build to shY
        val shR = 30f * build to shY
        val armUpper = if (rig.isChild) 58f else 74f
        val armLower = if (rig.isChild) 54f else 68f

        val elbL = joint(shL.first, shL.second, pose.armL.first, armUpper)
        val handL = joint(elbL.first, elbL.second, pose.armL.first + pose.armL.second, armLower)
        val elbR = joint(shR.first, shR.second, pose.armR.first, armUpper)
        val handR = joint(elbR.first, elbR.second, pose.armR.first + pose.armR.second, armLower)

        // Back arm
        draw3DCapsule(canvas, shL.first, shL.second, elbL.first, elbL.second, 23f * build, 19f * build, shadeColor(shirt, -0.10f))
        draw3DCapsule(canvas, elbL.first, elbL.second, handL.first, handL.second, 18f * build, 14f * build, shadeColor(skin, -0.06f))
        draw3DSphere(canvas, handL.first, handL.second, 9.5f * build, shadeColor(skin, -0.04f))

        // Volumetric 3D Torso
        val tw = (if (rig.isFemale) 56f else 66f) * build
        val rect = RectF(-tw * 0.5f, shY - 8f, tw * 0.5f, hipY + 12f)
        fillPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.top,
            shadeColor(shirt, 0.22f), shadeColor(shirt, -0.24f), Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, 22f, 22f, fillPaint)
        fillPaint.shader = null
        // Specular rim highlight on sunlit shoulder edge
        strokeLine(canvas, rect.left + 8f, rect.top + 14f, rect.left + 8f, rect.bottom - 14f, Color.argb(65, 255, 255, 255), 5f)
        if (isSaree) {
            val dr = Path().apply {
                moveTo(-tw * 0.48f, rect.top + 4f); lineTo(-tw * 0.08f, rect.top + 4f)
                lineTo(tw * 0.48f, hipY + 10f); lineTo(tw * 0.1f, hipY + 10f); close()
            }
            fillPaint.color = shadeColor(shirt, 0.08f)
            canvas.drawPath(dr, fillPaint)
            strokeLine(canvas, -tw * 0.44f, rect.top + 6f, tw * 0.16f, hipY + 8f, secondary, 5f)
        }

        // Neck (shaded cylinder)
        fillRect(canvas, -11f * build, shY - 26f, 22f * build, 28f, shadeColor(skin, -0.10f))

        // 3D Sculpted Head & Face
        canvas.save()
        canvas.translate(0f, shY - 62f)
        canvas.rotate((pose.headTiltRad * 180f / PI).toFloat())
        draw3DHead(canvas, rig, spec.emotion, spec.action, timeSec, isSpeaking, audioAmp, skin, hair, secondary)
        canvas.restore()

        // Front arm
        draw3DCapsule(canvas, shR.first, shR.second, elbR.first, elbR.second, 23f * build, 19f * build, shirt)
        draw3DCapsule(canvas, elbR.first, elbR.second, handR.first, handR.second, 18f * build, 14f * build, skin)
        draw3DSphere(canvas, handR.first, handR.second, 9.5f * build, skin)

        canvas.restore() // end upper body lean pivot
        canvas.restore() // end character transform
    }

    private fun draw3DCapsule(
        canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float,
        w1: Float, w2: Float, baseCol: Int
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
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
        // 3-stop cylindrical shading across limb width
        fillPaint.shader = LinearGradient(
            x1 - nx * r1, y1 - ny * r1, x1 + nx * r1, y1 + ny * r1,
            intArrayOf(shadeColor(baseCol, -0.26f), baseCol, shadeColor(baseCol, 0.24f)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        canvas.drawCircle(x1, y1, r1, fillPaint)
        canvas.drawCircle(x2, y2, r2, fillPaint)
        fillPaint.shader = null
    }

    private fun draw3DSphere(canvas: Canvas, cx: Float, cy: Float, r: Float, col: Int) {
        fillPaint.shader = RadialGradient(
            cx - r * 0.35f, cy - r * 0.35f, r * 1.35f,
            intArrayOf(shadeColor(col, 0.26f), col, shadeColor(col, -0.26f)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null
    }

    private fun draw3DShoe(canvas: Canvas, x: Float, y: Float, col: Int, build: Float) {
        val r = RectF(x - 10f * build, y - 2f, x + 26f * build, y + 14f)
        fillPaint.color = shadeColor(col, -0.10f)
        canvas.drawRoundRect(r, 8f, 8f, fillPaint)
        fillRect(canvas, r.left + 2f, r.bottom - 4f, r.width() - 4f, 4f, Color.rgb(236, 240, 244))
    }

    private fun draw3DHead(
        canvas: Canvas,
        rig: CharacterRig,
        emotion: CharacterEmotion,
        action: CharacterAction,
        t: Float,
        isSpeaking: Boolean,
        audioAmp: Float,
        skin: Int,
        hair: Int,
        secondary: Int
    ) {
        // Back hair/hijab silhouette
        if (rig.isFemale) {
            fillOval(canvas, -6f, 4f, 58f, 64f, shadeColor(if (rig.outfitKind == OutfitKind.SAREE) secondary else hair, -0.12f))
        }
        // Ears
        draw3DSphere(canvas, -50f, 4f, 10f, shadeColor(skin, -0.12f))
        draw3DSphere(canvas, 50f, 4f, 10f, shadeColor(skin, -0.12f))
        // Sculpted 3D cranium
        fillPaint.shader = RadialGradient(
            -18f, -20f, 78f,
            intArrayOf(shadeColor(skin, 0.22f), skin, shadeColor(skin, -0.22f)),
            floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawOval(RectF(-50f, -56f, 50f, 56f), fillPaint)
        fillPaint.shader = null
        // Subtle nose bridge highlight + shadow
        fillOval(canvas, 2f, 8f, 7f, 10f, shadeColor(skin, -0.12f))
        fillCircle(canvas, 0f, 6f, 3.5f, Color.argb(65, 255, 255, 255))

        // Hair cap or prayer cap
        if (rig.hasCap) {
            val capPath = Path().apply {
                addArc(RectF(-50f, -64f, 50f, -6f), 180f, 180f); close()
            }
            fillPaint.color = Color.WHITE
            canvas.drawPath(capPath, fillPaint)
            strokeLine(canvas, -49f, -35f, 49f, -35f, Color.rgb(203, 213, 225), 3f)
        } else {
            val hPath = Path().apply {
                moveTo(-51f, -14f)
                quadTo(-50f, -66f, 0f, -66f)
                quadTo(50f, -66f, 51f, -14f)
                quadTo(20f, -38f, -16f, -36f)
                quadTo(-38f, -34f, -51f, -14f)
                close()
            }
            fillPaint.shader = LinearGradient(-50f, -66f, 50f, -14f, shadeColor(hair, 0.20f), shadeColor(hair, -0.20f), Shader.TileMode.CLAMP)
            canvas.drawPath(hPath, fillPaint)
            fillPaint.shader = null
        }

        // Blinks + expressive eyes
        val blink = action == CharacterAction.SLEEP || (((t + (rig.id.hashCode() and 7) * 0.41f) % 3.4f) > 3.24f)
        val eyeY = -5f
        val lookX = sin(t * 0.85f) * 2.0f
        if (blink) {
            strokeLine(canvas, -26f, eyeY, -10f, eyeY + 1.5f, Color.rgb(24, 24, 28), 3.4f)
            strokeLine(canvas, 10f, eyeY + 1.5f, 26f, eyeY, Color.rgb(24, 24, 28), 3.4f)
        } else {
            val eh = if (emotion == CharacterEmotion.SURPRISE || emotion == CharacterEmotion.FEAR) 13f else 10.5f
            fillOval(canvas, -18f, eyeY, 9.5f, eh, Color.WHITE)
            fillOval(canvas, 18f, eyeY, 9.5f, eh, Color.WHITE)
            fillCircle(canvas, -17f + lookX, eyeY, 5.5f, Color.rgb(18, 22, 28))
            fillCircle(canvas, 19f + lookX, eyeY, 5.5f, Color.rgb(18, 22, 28))
            fillCircle(canvas, -15.5f + lookX, eyeY - 2f, 2.2f, Color.WHITE)
            fillCircle(canvas, 20.5f + lookX, eyeY - 2f, 2.2f, Color.WHITE)
        }
        // Eyebrows
        val tilt = when (emotion) {
            CharacterEmotion.ANGRY -> 6f
            CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL -> -6f
            else -> 0f
        }
        strokeLine(canvas, -28f, eyeY - 17f - tilt, -8f, eyeY - 18f + tilt, hair, 3.8f)
        strokeLine(canvas, 8f, eyeY - 18f + tilt, 28f, eyeY - 17f - tilt, hair, 3.8f)

        // Beard
        if (rig.hasBeard) {
            val bp = Path().apply {
                moveTo(-40f, 18f); quadTo(0f, 64f, 40f, 18f)
                quadTo(22f, 42f, 0f, 42f); quadTo(-22f, 42f, -40f, 18f); close()
            }
            fillPaint.color = hair
            canvas.drawPath(bp, fillPaint)
        }

        // Tears
        if (action == CharacterAction.CRY || emotion == CharacterEmotion.SAD) {
            val drop = (t * 26f) % 24f
            fillCircle(canvas, -20f, eyeY + 12f + drop, 3.5f, Color.rgb(96, 165, 250))
            fillCircle(canvas, 20f, eyeY + 12f + ((drop + 12f) % 24f), 3.5f, Color.rgb(96, 165, 250))
        }

        // Talking mouth lip-sync
        val mouthY = 29f
        val env = when {
            audioAmp >= 0f && isSpeaking -> audioAmp.coerceIn(0.14f, 1f)
            isSpeaking -> abs(sin(t * 14f) * 0.65f + sin(t * 22f) * 0.35f).coerceIn(0.12f, 1f)
            else -> 0f
        }
        if (env > 0.16f) {
            val mh = 4.5f + env * 10f
            val mw = 11f + env * 6f
            fillOval(canvas, 0f, mouthY, mw, mh, Color.rgb(112, 26, 28))
            fillRect(canvas, -mw * 0.6f, mouthY - mh + 1f, mw * 1.2f, 4f, Color.WHITE)
            fillOval(canvas, 0f, mouthY + mh * 0.45f, mw * 0.52f, mh * 0.35f, Color.rgb(240, 108, 152))
        } else {
            val p = Path()
            if (emotion == CharacterEmotion.HAPPY || emotion == CharacterEmotion.EXCITED) {
                p.moveTo(-13f, mouthY - 2f); p.quadTo(0f, mouthY + 10f, 13f, mouthY - 2f)
            } else if (emotion == CharacterEmotion.SAD || emotion == CharacterEmotion.WORRIED || emotion == CharacterEmotion.ANGRY) {
                p.moveTo(-11f, mouthY + 5f); p.quadTo(0f, mouthY - 4f, 11f, mouthY + 5f)
            } else {
                p.moveTo(-10f, mouthY); p.quadTo(0f, mouthY + 3f, 10f, mouthY)
            }
            strokePaint.color = Color.rgb(66, 28, 28)
            strokePaint.strokeWidth = 3f
            canvas.drawPath(p, strokePaint)
        }
    }

    /**
     * Clean rounded-pill subtitle bar matching the 3D reference video:
     * dark translucent pill, warm amber speaker label, crisp bold dialogue text.
     */
    private fun drawReferencePillSubtitle(
        canvas: Canvas,
        w: Float,
        h: Float,
        speaker: String,
        text: String,
        speechProgress: Float
    ) {
        val padH = w * 0.06f
        val maxTextW = w - padH * 2f - 36f
        val textSize = (min(w, h) * 0.040f).coerceIn(15f, 30f)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val lines = wrapText(text, tp, maxTextW).take(2)
        val hasSpeaker = speaker.isNotBlank() && !speaker.equals("Narrator", ignoreCase = true)
        val lineH = textSize * 1.28f
        val pillH = lines.size * lineH + (if (hasSpeaker) textSize * 1.15f else 0f) + 28f
        val pillW = min(w * 0.90f, max(maxTextW * 0.55f, lines.maxOf { tp.measureText(it) } + 56f))
        val pillTop = h - pillH - h * 0.045f
        val pillLeft = (w - pillW) * 0.5f

        val rect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        fillPaint.color = Color.argb(205, 16, 18, 24)
        canvas.drawRoundRect(rect, 24f, 24f, fillPaint)
        strokePaint.color = Color.argb(55, 255, 255, 255)
        strokePaint.strokeWidth = 1.6f
        canvas.drawRoundRect(rect, 24f, 24f, strokePaint)

        var cy = pillTop + 18f
        if (hasSpeaker) {
            val spPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 182, 66)
                this.textSize = textSize * 0.78f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(speaker.uppercase(), w * 0.5f, cy + spPaint.textSize * 0.85f, spPaint)
            cy += textSize * 1.05f
        }
        lines.forEach { ln ->
            canvas.drawText(ln, w * 0.5f, cy + textSize * 0.92f, tp)
            cy += lineH
        }
        // Subtle speech progress accent underline
        val progW = (pillW - 44f) * speechProgress.coerceIn(0f, 1f)
        if (progW > 2f) {
            fillRect(canvas, pillLeft + 22f, rect.bottom - 5f, progW, 3f, Color.rgb(245, 182, 66))
        }
    }

    private fun wrapText(text: String, paint: Paint, maxW: Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        var cur = words[0]
        for (i in 1 until words.size) {
            val cand = "$cur ${words[i]}"
            if (paint.measureText(cand) <= maxW) {
                cur = cand
            } else {
                out.add(cur)
                cur = words[i]
            }
        }
        out.add(cur)
        return out
    }

    // Fast Canvas primitives local to 3D renderer
    private fun fillRect(c: Canvas, x: Float, y: Float, w: Float, h: Float, col: Int) {
        fillPaint.color = col; c.drawRect(x, y, x + w, y + h, fillPaint)
    }

    private fun strokeRect(c: Canvas, x: Float, y: Float, w: Float, h: Float, col: Int, sw: Float) {
        strokePaint.color = col; strokePaint.strokeWidth = sw; c.drawRect(x, y, x + w, y + h, strokePaint)
    }

    private fun fillCircle(c: Canvas, cx: Float, cy: Float, r: Float, col: Int) {
        fillPaint.color = col; c.drawCircle(cx, cy, r, fillPaint)
    }

    private fun strokeCircle(c: Canvas, cx: Float, cy: Float, r: Float, col: Int, sw: Float) {
        strokePaint.color = col; strokePaint.strokeWidth = sw; c.drawCircle(cx, cy, r, strokePaint)
    }

    private fun fillOval(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, col: Int) {
        fillPaint.color = col; c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), fillPaint)
    }

    private fun strokeLine(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, col: Int, sw: Float) {
        strokePaint.color = col; strokePaint.strokeWidth = sw; strokePaint.strokeCap = Paint.Cap.ROUND
        c.drawLine(x0, y0, x1, y1, strokePaint)
    }

    private fun drawQuad(
        c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float,
        x2: Float, y2: Float, x3: Float, y3: Float, col: Int
    ) {
        val p = Path().apply { moveTo(x0, y0); lineTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close() }
        fillPaint.color = col
        c.drawPath(p, fillPaint)
    }
}
