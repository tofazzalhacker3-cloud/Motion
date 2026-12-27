package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import com.example.data.MotionXCatalog
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawGradientRect
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawPoly
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.fillRect
import com.example.engine.render.RenderPrimitives.lerpColor
import com.example.engine.render.RenderPrimitives.outlineColor
import com.example.engine.render.RenderPrimitives.shadeColor
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.ArtLook
import com.example.model.BackgroundSpec
import com.example.model.TimeOfDay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated 2D Scene Environment Renderer supporting all 42 HTML-matched MotionX backgrounds,
 * dynamic TimeOfDay sky palettes, drifting clouds, flying birds, water ripples, swaying foliage,
 * and rich architectural & interior props.
 */
internal object BackgroundRenderer {

    private fun wrapMod(value: Float, span: Float): Float {
        if (span <= 0.001f) return 0f
        return ((value % span) + span) % span
    }

    fun drawBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        bgId: String,
        timeOfDay: TimeOfDay,
        timeSec: Float,
        artLook: ArtLook,
        scrollX: Float = 0f
    ) {
        if (bgId in setOf("river_ghat", "wood_desk", "interior_blue")) {
            BanglaRuralScenePainter.drawEnvironment(canvas, w, h, bgId, timeOfDay, timeSec)
            return
        }

        val spec = MotionXCatalog.backgrounds.firstOrNull { it.id == bgId } ?: MotionXCatalog.backgrounds[0]
        val groundY = h * 0.72f
        val horizonY = h * 0.56f
        val isNight = spec.isNight || timeOfDay == TimeOfDay.NIGHT

        if (!spec.isIndoor) {
            drawSkyAndCelestials(canvas, w, h, horizonY, spec, timeOfDay, timeSec, scrollX)
            drawGroundBase(canvas, w, h, groundY, horizonY, spec, timeOfDay, scrollX)
        } else {
            drawIndoorShell(canvas, w, h, groundY, spec, timeOfDay, timeSec)
        }

        drawSceneDetails(canvas, w, h, groundY, horizonY, spec.id, timeOfDay, timeSec, artLook, scrollX)

        // Foreground tufted grass accents & ground pebbles anchored to foot scroll speed
        if (!spec.isIndoor && spec.id !in setOf("city_street", "night_road", "river", "pond", "station", "stage", "bridge")) {
            drawGrassTufts(canvas, w, groundY, h, timeSec, spec.id == "storm", scrollX)
        }

        // Living ambient atmosphere (night mist + pulsing fireflies, or gentle sunlit pollen/leaves)
        if (!spec.isIndoor) {
            drawAmbientAtmosphere(canvas, w, h, groundY, horizonY, isNight, timeOfDay, timeSec, scrollX)
        }
    }

    private fun drawSkyAndCelestials(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        spec: BackgroundSpec,
        tod: TimeOfDay,
        t: Float,
        scrollX: Float = 0f
    ) {
        val isNight = spec.isNight || tod == TimeOfDay.NIGHT
        val (topCol, botCol) = when {
            isNight -> Color.rgb(10, 17, 42) to Color.rgb(26, 40, 82)
            tod == TimeOfDay.RAIN || spec.id == "storm" -> Color.rgb(55, 71, 79) to Color.rgb(120, 144, 156)
            tod == TimeOfDay.SUNSET -> Color.rgb(185, 58, 72) to Color.rgb(253, 186, 116)
            tod == TimeOfDay.DAWN -> Color.rgb(103, 132, 189) to Color.rgb(254, 215, 170)
            else -> spec.skyTop.toArgb() to spec.skyBottom.toArgb()
        }
        drawGradientRect(canvas, 0f, 0f, w, horizonY + h * 0.18f, topCol, botCol)

        if (isNight) {
            // Twinkling stars with ultra-subtle sky parallax
            for (i in 0..24) {
                val baseX = ((i * 197 + 43) % 1000) / 1000f * w
                val sx = wrapMod(baseX - scrollX * 0.03f, w)
                val sy = ((i * 131 + 29) % 450) / 1000f * h
                val tw = 0.42f + 0.58f * sin(t * 2.5f + i * 1.1f)
                drawCirc(canvas, sx, sy, 1.5f + (i % 3) * 0.9f, Color.argb((tw * 230).toInt(), 255, 250, 220))
            }
            // Crescent Moon + soft multi-ring atmospheric glow
            val mx = w * 0.80f
            val my = h * 0.16f
            val mr = min(w, h) * 0.055f
            drawCirc(canvas, mx, my, mr * 2.4f, Color.argb(14, 254, 249, 195))
            drawCirc(canvas, mx, my, mr * 1.75f, Color.argb(26, 254, 249, 195))
            drawCirc(canvas, mx, my, mr * 1.3f, Color.argb(40, 254, 249, 195))
            drawCirc(canvas, mx, my, mr, Color.rgb(254, 249, 195))
            drawCirc(canvas, mx + mr * 0.36f, my - mr * 0.14f, mr * 0.88f, topCol)
            // Soft drifting night clouds
            val nCloudCol = Color.argb(38, 120, 145, 196)
            for (c in 0..2) {
                val cx = wrapMod(w * (0.2f + c * 0.36f) + t * (9f + c * 2.5f) - scrollX * 0.06f, w * 1.35f) - w * 0.18f
                val cy = h * (0.14f + (c % 2) * 0.09f)
                val cw = min(w, h) * (0.16f + (c % 2) * 0.04f)
                drawEll(canvas, cx, cy, cw, cw * 0.25f, nCloudCol)
                drawEll(canvas, cx + cw * 0.32f, cy - cw * 0.07f, cw * 0.56f, cw * 0.20f, nCloudCol)
            }
        } else {
            val isStorm = tod == TimeOfDay.RAIN || spec.id == "storm"
            if (!isStorm) {
                val sunX = w * 0.78f
                val sunY = if (tod == TimeOfDay.SUNSET) h * 0.34f else h * 0.17f
                val sr = min(w, h) * 0.062f
                val sunCol = if (tod == TimeOfDay.SUNSET) Color.rgb(251, 146, 60) else Color.rgb(253, 224, 71)
                drawCirc(canvas, sunX, sunY, sr * 2.2f, withAlpha(sunCol, 0.10f))
                drawCirc(canvas, sunX, sunY, sr * 1.55f, withAlpha(sunCol, 0.22f))
                drawCirc(canvas, sunX, sunY, sr, sunCol)
            }
            // Soft layered atmospheric clouds drifting with wind + parallax
            val cloudCol = if (isStorm) Color.argb(200, 84, 110, 122) else Color.argb(205, 255, 253, 248)
            val cloudShade = if (isStorm) Color.argb(110, 62, 82, 94) else Color.argb(95, 210, 224, 240)
            for (c in 0..3) {
                val cx = wrapMod(w * (0.14f + c * 0.27f) + t * (10f + c * 3f) - scrollX * 0.08f, w * 1.28f) - w * 0.14f
                val cy = h * (0.11f + (c % 2) * 0.075f)
                val cw = min(w, h) * (0.12f + (c % 2) * 0.03f)
                drawEll(canvas, cx, cy + cw * 0.12f, cw * 0.96f, cw * 0.24f, cloudShade)
                drawEll(canvas, cx, cy, cw, cw * 0.34f, cloudCol)
                drawCirc(canvas, cx - cw * 0.34f, cy - cw * 0.10f, cw * 0.26f, cloudCol)
                drawCirc(canvas, cx + cw * 0.16f, cy - cw * 0.15f, cw * 0.33f, cloudCol)
            }
            // Subtle curved distant flying birds
            val bxBase = ((t * 22f) % (w + 180f)) - 90f
            for (b in 0..2) {
                val bx = bxBase - b * 28f
                val by = h * 0.20f + b * 12f + sin(t * 5.2f + b) * 2.8f
                val wing = Path().apply {
                    moveTo(bx - 8f, by - 3f)
                    quadTo(bx - 3f, by - 6f, bx, by)
                    quadTo(bx + 3f, by - 6f, bx + 8f, by - 3f)
                }
                strokePaint.color = Color.argb(145, 45, 60, 82)
                strokePaint.strokeWidth = 1.8f
                canvas.drawPath(wing, strokePaint)
            }
        }
    }

    private fun drawGroundBase(
        canvas: Canvas,
        w: Float,
        h: Float,
        groundY: Float,
        horizonY: Float,
        spec: BackgroundSpec,
        tod: TimeOfDay,
        scrollX: Float = 0f
    ) {
        val isNight = spec.isNight || tod == TimeOfDay.NIGHT
        val rawGround = spec.groundColor.toArgb()
        val naturalBase = when {
            isNight -> shadeColor(rawGround, -0.40f)
            tod == TimeOfDay.SUNSET -> lerpColor(rawGround, Color.rgb(122, 108, 68), 0.34f)
            else -> lerpColor(rawGround, Color.rgb(106, 134, 78), 0.42f)
        }
        val farHillCol = when {
            isNight -> Color.rgb(18, 32, 48)
            tod == TimeOfDay.SUNSET -> Color.rgb(112, 92, 82)
            else -> lerpColor(naturalBase, spec.skyBottom.toArgb(), 0.44f)
        }
        val nearHillCol = when {
            isNight -> Color.rgb(15, 29, 36)
            tod == TimeOfDay.SUNSET -> Color.rgb(88, 76, 66)
            else -> shadeColor(naturalBase, -0.14f)
        }

        // Far atmospheric rolling ridge (seamless parallax wave)
        val farOffset = wrapMod(scrollX * 0.16f, w)
        val farHill = Path().apply {
            moveTo(-w, groundY + 10f)
            for (tile in -1..1) {
                val ox = tile * w - farOffset
                lineTo(ox, horizonY - h * 0.01f)
                quadTo(ox + w * 0.25f, horizonY - h * 0.085f, ox + w * 0.50f, horizonY + h * 0.01f)
                quadTo(ox + w * 0.75f, horizonY + h * 0.055f, ox + w, horizonY - h * 0.01f)
            }
            lineTo(w * 2f, groundY + 10f)
            close()
        }
        fillPaint.color = withAlpha(farHillCol, 0.80f)
        canvas.drawPath(farHill, fillPaint)

        // Near soft rolling hills (faster parallax layer)
        val nearOffset = wrapMod(scrollX * 0.30f, w)
        val hillPath = Path().apply {
            moveTo(-w, groundY + 14f)
            for (tile in -1..1) {
                val ox = tile * w - nearOffset
                lineTo(ox, horizonY + h * 0.05f)
                quadTo(ox + w * 0.22f, horizonY - h * 0.015f, ox + w * 0.50f, horizonY + h * 0.06f)
                quadTo(ox + w * 0.78f, horizonY + h * 0.105f, ox + w, horizonY + h * 0.05f)
            }
            lineTo(w * 2f, groundY + 14f)
            close()
        }
        fillPaint.color = withAlpha(nearHillCol, 0.92f)
        canvas.drawPath(hillPath, fillPaint)

        // Subtle atmospheric horizon mist strip
        val hazeTop = withAlpha(if (isNight) Color.rgb(26, 40, 82) else Color.rgb(245, 248, 250), 0.26f)
        drawGradientRect(canvas, 0f, horizonY + h * 0.01f, w, groundY - h * 0.02f, hazeTop, Color.argb(0, 255, 255, 255))

        // Main meadow ground gradient
        drawGradientRect(canvas, 0f, groundY - h * 0.04f, w, h, shadeColor(naturalBase, 0.08f), shadeColor(naturalBase, -0.22f))

        // Warm compacted earth stage footpath where actors stand
        val dirtCol = if (isNight) Color.rgb(52, 48, 44) else Color.rgb(176, 152, 118)
        val pathTop = groundY - h * 0.018f
        val pathBot = groundY + h * 0.085f
        drawGradientRect(canvas, 0f, pathTop, w, pathBot, withAlpha(shadeColor(dirtCol, -0.10f), 0.65f), withAlpha(dirtCol, 0.88f))
        drawGradientRect(canvas, 0f, pathBot, w, h * 0.04f + pathBot, withAlpha(shadeColor(dirtCol, -0.16f), 0.55f), Color.argb(0, 0, 0, 0))

        // Ground pebbles & subtle earth texture streaks locked 1:1 to foot travel speed (scrollX)
        if (spec.id !in setOf("city_street", "night_road", "river", "pond")) {
            val pebbleCol = if (isNight) Color.argb(85, 110, 108, 100) else Color.argb(90, 112, 92, 68)
            val span = w + 120f
            for (i in 0..11) {
                val px = wrapMod(i * (span / 12f) - scrollX, span) - 60f
                val py = groundY + h * (0.010f + (i % 3) * 0.024f)
                val rx = 6f + (i % 3) * 4f
                drawEll(canvas, px, py, rx, 2.2f, pebbleCol)
            }
        }
    }

    private fun drawIndoorShell(
        canvas: Canvas,
        w: Float,
        h: Float,
        groundY: Float,
        spec: BackgroundSpec,
        tod: TimeOfDay,
        t: Float
    ) {
        val wallTop = spec.skyTop.toArgb()
        val wallBot = spec.skyBottom.toArgb()
        drawGradientRect(canvas, 0f, 0f, w, groundY, wallTop, wallBot)

        // Wall wainscoting, subtle vertical panels & baseboard molding
        val wainscot = shadeColor(wallBot, -0.10f)
        fillRect(canvas, 0f, groundY - h * 0.13f, w, h * 0.13f, wainscot)
        drawLine(canvas, 0f, groundY - h * 0.13f, w, groundY - h * 0.13f, shadeColor(wainscot, -0.16f), 3f)
        var px = w * 0.12f
        while (px < w) {
            drawLine(canvas, px, h * 0.048f, px, groundY - h * 0.13f, withAlpha(outlineColor, 0.06f), 1.6f)
            px += w * 0.12f
        }
        fillRect(canvas, 0f, groundY - h * 0.022f, w, h * 0.022f, shadeColor(wainscot, -0.18f))

        // Floor planks / tiles with subtle depth shading
        val floorCol = spec.groundColor.toArgb()
        drawGradientRect(canvas, 0f, groundY, w, h, shadeColor(floorCol, 0.05f), shadeColor(floorCol, -0.16f))
        drawLine(canvas, 0f, groundY, w, groundY, outlineColor, 3f)
        val stepX = w * 0.14f
        var fx = stepX
        while (fx < w) {
            drawLine(canvas, fx, groundY, fx - 24f, h, withAlpha(outlineColor, 0.14f), 2f)
            fx += stepX
        }

        // Ceiling crown molding + tasteful hanging pendant lamp on a cord
        fillRect(canvas, 0f, 0f, w, h * 0.045f, shadeColor(wallTop, -0.16f))
        drawLine(canvas, 0f, h * 0.045f, w, h * 0.045f, shadeColor(wallTop, -0.26f), 2.5f)
        val isDim = tod == TimeOfDay.NIGHT || spec.id in setOf("bedroom", "storeroom", "kitchen")
        if (spec.id !in setOf("office", "agrioffice", "court", "policestation", "classroom", "lab", "library")) {
            val lx = w * 0.50f
            val shadeY = h * 0.115f
            drawLine(canvas, lx, h * 0.045f, lx, shadeY, Color.rgb(55, 65, 81), 2.6f)
            if (isDim) {
                drawCirc(canvas, lx, shadeY + 26f, min(w, h) * 0.24f, Color.argb(18, 253, 224, 71))
                drawCirc(canvas, lx, shadeY + 22f, min(w, h) * 0.13f, Color.argb(36, 254, 240, 138))
            }
            drawPoly(
                canvas,
                floatArrayOf(lx - 14f, shadeY, lx + 14f, shadeY, lx + 30f, shadeY + 20f, lx - 30f, shadeY + 20f),
                Color.rgb(66, 74, 86), outlineColor, 2.0f
            )
            drawCirc(canvas, lx, shadeY + 21f, 6.5f, if (isDim) Color.rgb(254, 249, 195) else Color.rgb(226, 232, 240))
        }

        // Safely inset window with timber casing, sill, curtains & gentle atmospheric sky
        if (spec.id in setOf("home", "living_room", "bedroom", "classroom", "office", "hospital", "kitchen")) {
            val wx = w * 0.145f
            val wy = h * 0.185f
            val ww = w * 0.21f
            val wh = h * 0.21f
            val isWinNight = tod == TimeOfDay.NIGHT || spec.id == "bedroom"
            val skyInWin = if (isWinNight) Color.rgb(18, 28, 58) else Color.rgb(142, 206, 244)
            drawRR(canvas, wx - 5f, wy - 5f, ww + 10f, wh + 10f, 6f, Color.rgb(122, 82, 48), outlineColor, 2.4f)
            drawRR(canvas, wx, wy, ww, wh, 4f, skyInWin, outlineColor, 2.0f)
            if (isWinNight) {
                drawCirc(canvas, wx + ww * 0.72f, wy + wh * 0.28f, min(ww, wh) * 0.13f, Color.rgb(254, 249, 195))
                drawCirc(canvas, wx + ww * 0.28f, wy + wh * 0.24f, 2f, Color.argb(210, 255, 250, 224))
                drawCirc(canvas, wx + ww * 0.50f, wy + wh * 0.16f, 1.8f, Color.argb(190, 255, 250, 224))
            } else {
                drawCirc(canvas, wx + ww * 0.30f + sin(t * 0.4f) * 3f, wy + wh * 0.34f, min(ww, wh) * 0.13f, Color.argb(190, 255, 255, 255))
            }
            drawLine(canvas, wx + ww * 0.5f, wy, wx + ww * 0.5f, wy + wh, Color.rgb(122, 82, 48), 3.4f)
            drawLine(canvas, wx, wy + wh * 0.5f, wx + ww, wy + wh * 0.5f, Color.rgb(122, 82, 48), 3.4f)
            // Soft drapes framing left & right window edges
            val drapeCol = if (spec.id == "office") Color.rgb(100, 116, 139) else Color.rgb(146, 108, 92)
            drawRR(canvas, wx - 10f, wy - 8f, 18f, wh + 14f, 4f, drapeCol, outlineColor, 1.6f)
            drawRR(canvas, wx + ww - 8f, wy - 8f, 18f, wh + 14f, 4f, drapeCol, outlineColor, 1.6f)
            // Timber window sill
            drawRR(canvas, wx - 12f, wy + wh + 3f, ww + 24f, 10f, 3f, Color.rgb(108, 70, 38), outlineColor, 2.0f)
        }
    }

    private fun drawSceneDetails(
        canvas: Canvas,
        w: Float,
        h: Float,
        groundY: Float,
        horizonY: Float,
        bgId: String,
        tod: TimeOfDay,
        t: Float,
        artLook: ArtLook,
        scrollX: Float = 0f
    ) {
        val midSpan = w * 1.35f
        val midShift = scrollX * 0.55f
        when (bgId) {
            "courtyard", "motherhouse" -> {
                val mainTint = if (bgId == "motherhouse") Color.rgb(255, 243, 224) else Color.rgb(254, 249, 231)
                val hx1 = wrapMod(w * 0.08f - midShift * 0.65f, midSpan) - w * 0.16f
                val hx2 = wrapMod(w * 0.60f - midShift * 0.65f, midSpan) - w * 0.16f
                drawVillageTinHouse(canvas, hx1, groundY, w * 0.42f, h * 0.30f, mainTint, Color.rgb(194, 65, 12))
                drawVillageTinHouse(canvas, hx2, groundY - 4f, w * 0.27f, h * 0.22f, Color.rgb(236, 253, 245), Color.rgb(55, 65, 81))
                // Scrolling bamboo fence
                val fenceShift = wrapMod(scrollX * 0.85f, 26f)
                drawBambooFence(canvas, -fenceShift, groundY - 2f, w + 52f, h * 0.068f)
                val hayX = wrapMod(w * 0.86f - midShift, midSpan) - w * 0.12f
                drawHaystack(canvas, hayX, groundY + 4f, min(w, h) * 0.064f)
                val palmX = wrapMod(w * 0.92f - midShift * 0.78f, midSpan) - w * 0.12f
                drawPalmTree(canvas, palmX, groundY, h * 0.42f, t)
            }
            "village" -> {
                val vx1 = wrapMod(w * 0.14f - midShift * 0.65f, midSpan) - w * 0.15f
                val vx2 = wrapMod(w * 0.62f - midShift * 0.65f, midSpan) - w * 0.15f
                drawVillageTinHouse(canvas, vx1, groundY - 6f, w * 0.32f, h * 0.24f, Color.rgb(254, 240, 138), Color.rgb(180, 83, 9))
                drawVillageTinHouse(canvas, vx2, groundY - 4f, w * 0.26f, h * 0.20f, Color.rgb(224, 242, 254), Color.rgb(100, 116, 139))
                val px = wrapMod(w * 0.08f - midShift * 0.8f, midSpan) - w * 0.12f
                val tx = wrapMod(w * 0.88f - midShift * 0.8f, midSpan) - w * 0.12f
                drawPalmTree(canvas, px, groundY, h * 0.44f, t)
                drawLeafyTree(canvas, tx, groundY, h * 0.36f, t, Color.rgb(34, 150, 74))
            }
            "orchard" -> {
                for (i in 0..3) {
                    val tx = wrapMod(w * (0.14f + i * 0.32f) - midShift, midSpan) - w * 0.14f
                    drawLeafyTree(canvas, tx, groundY - (i % 2) * 8f, h * (0.39f + (i % 2) * 0.04f), t + i, if (i % 2 == 0) Color.rgb(22, 146, 68) else Color.rgb(21, 118, 56), withMangoes = true)
                }
            }
            "bamboo" -> {
                val isNight = tod == TimeOfDay.NIGHT
                // Layer 1: Distant deep atmospheric bamboo grove (soft, low contrast, slow parallax)
                val farCol = if (isNight) Color.rgb(22, 48, 38) else Color.rgb(74, 116, 68)
                val farLeaf = if (isNight) Color.rgb(30, 62, 46) else Color.rgb(92, 136, 72)
                val farSpan = w * 1.25f
                for (i in 0..9) {
                    val bx = wrapMod(i * (farSpan / 10f) - scrollX * 0.28f, farSpan) - w * 0.10f
                    val lean = sin(i * 1.9f) * 14f + sin(t * 1.4f + i * 0.7f) * 7f
                    drawBambooStalk(
                        canvas, bx, groundY + 4f,
                        h * (0.50f + (i % 3) * 0.09f),
                        lean, thickness = 4.6f, stalkCol = farCol, leafCol = farLeaf
                    )
                }
                // Layer 2: Organic curved midground bamboo clusters framing the path (not uniform jail bars!)
                val nearCol = if (isNight) Color.rgb(42, 78, 44) else Color.rgb(86, 128, 44)
                val nearLeaf = if (isNight) Color.rgb(54, 102, 52) else Color.rgb(108, 156, 48)
                val clusterFracs = listOf(0.05f, 0.11f, 0.30f, 0.74f, 0.80f, 0.96f)
                val nearSpan = w * 1.20f
                clusterFracs.forEachIndexed { idx, frac ->
                    val bx = wrapMod(frac * nearSpan - scrollX * 0.62f, nearSpan) - w * 0.08f
                    val bend = (if (idx % 2 == 0) 1f else -1f) * 16f + sin(t * 1.85f + idx * 1.3f) * 9f
                    drawBambooStalk(
                        canvas, bx, groundY + 8f,
                        h * (0.56f + (idx % 3) * 0.06f),
                        bend, thickness = 6.8f, stalkCol = nearCol, leafCol = nearLeaf
                    )
                }
            }
            "storm" -> {
                val hx = wrapMod(w * 0.14f - midShift * 0.55f, midSpan) - w * 0.14f
                val tx = wrapMod(w * 0.82f - midShift * 0.8f, midSpan) - w * 0.14f
                drawVillageTinHouse(canvas, hx, groundY, w * 0.32f, h * 0.25f, Color.rgb(203, 213, 225), Color.rgb(51, 65, 85))
                drawLeafyTree(canvas, tx, groundY, h * 0.40f, t * 2.4f, Color.rgb(30, 82, 58), windBend = 18f)
                for (i in 0..5) {
                    val lx = wrapMod(t * 160f + i * 160f - scrollX * 0.7f, w + 80f) - 40f
                    val ly = h * 0.22f + i * h * 0.08f + sin(t * 6f + i) * 12f
                    drawLine(canvas, lx, ly, lx + 44f, ly + 8f, Color.argb(110, 226, 232, 240), 2.5f)
                    drawEll(canvas, lx + 20f, ly + 12f, 6f, 3f, Color.rgb(22, 163, 74), rotDeg = t * 180f + i * 40f)
                }
            }
            "tea_stall" -> {
                drawAwningStall(canvas, w * 0.16f, groundY, w * 0.48f, h * 0.36f, Color.rgb(180, 83, 9), Color.rgb(251, 191, 36), "TEA STALL")
                // Samovar / Kettle + Steam + Tea Cups
                drawRR(canvas, w * 0.34f, groundY - h * 0.13f, w * 0.08f, h * 0.08f, 10f, Color.rgb(148, 163, 184), outlineColor, 2.5f)
                val sy = (t * 22f) % 24f
                drawLine(canvas, w * 0.38f, groundY - h * 0.14f - sy, w * 0.39f, groundY - h * 0.20f - sy, Color.argb(160, 255, 255, 255), 3f)
                // Wooden Bench
                drawRR(canvas, w * 0.68f, groundY - h * 0.06f, w * 0.22f, h * 0.025f, 4f, Color.rgb(120, 53, 15), outlineColor, 2f)
                drawRR(canvas, w * 0.70f, groundY - h * 0.035f, 8f, h * 0.035f, 2f, Color.rgb(92, 41, 12))
                drawRR(canvas, w * 0.86f, groundY - h * 0.035f, 8f, h * 0.035f, 2f, Color.rgb(92, 41, 12))
            }
            "market", "haat" -> {
                // Distant soft treeline framing the bazaar so stalls feel grounded in a living village
                val isNight = tod == TimeOfDay.NIGHT
                val farTreeCol = if (isNight) Color.rgb(24, 48, 36) else Color.rgb(84, 126, 76)
                for (tx in listOf(0.06f, 0.20f, 0.48f, 0.78f, 0.94f)) {
                    drawCirc(canvas, w * tx, horizonY + h * 0.035f, min(w, h) * 0.085f, withAlpha(farTreeCol, 0.75f))
                }
                // Warm timber poles anchoring a natural sagging festoon lantern string
                val poleL = w * 0.035f
                val poleR = w * 0.965f
                val poleTop = h * 0.28f
                val poleCol = Color.rgb(101, 67, 33)
                drawRR(canvas, poleL - 4f, poleTop, 9f, groundY - poleTop, 3f, poleCol, outlineColor, 1.8f)
                drawRR(canvas, poleR - 5f, poleTop, 9f, groundY - poleTop, 3f, poleCol, outlineColor, 1.8f)
                val sagY = poleTop + h * 0.065f
                val stringPath = Path().apply {
                    moveTo(poleL, poleTop + 10f)
                    quadTo(w * 0.5f, sagY + h * 0.035f, poleR, poleTop + 10f)
                }
                strokePaint.color = Color.rgb(66, 48, 34)
                strokePaint.strokeWidth = 2.4f
                canvas.drawPath(stringPath, strokePaint)
                for (i in 1..7) {
                    val u = i / 8f
                    val inv = 1f - u
                    val bx = inv * inv * poleL + 2f * inv * u * (w * 0.5f) + u * u * poleR
                    val by = inv * inv * (poleTop + 10f) + 2f * inv * u * (sagY + h * 0.035f) + u * u * (poleTop + 10f)
                    val flagCol = when (i % 3) {
                        0 -> Color.rgb(217, 70, 56)
                        1 -> Color.rgb(234, 179, 8)
                        else -> Color.rgb(34, 139, 84)
                    }
                    // Tiny cloth pennant triangle + soft glowing warm bulb
                    drawPoly(canvas, floatArrayOf(bx - 7f, by, bx + 7f, by, bx, by + 13f), flagCol, Color.rgb(60, 42, 28), 1.0f)
                    if (i % 2 == 1) {
                        drawCirc(canvas, bx, by + 2f, 3.2f, Color.rgb(254, 240, 138))
                    }
                }
                // Two recessed wooden bazaar stalls with signs clearly ABOVE head height so actors never clip text
                val stallH = h * 0.34f
                val stallY = groundY - h * 0.015f
                drawAwningStall(canvas, w * 0.055f, stallY, w * 0.42f, stallH, Color.rgb(185, 58, 46), Color.rgb(254, 246, 224), "PRODUCE")
                drawAwningStall(canvas, w * 0.525f, stallY, w * 0.42f, stallH, Color.rgb(28, 122, 74), Color.rgb(254, 246, 224), "MARKET")
                // Woven produce baskets tucked neatly on the ground edges beside counters
                drawProduceBasket(canvas, w * 0.11f, stallY + 2f, Color.rgb(245, 158, 11))
                drawProduceBasket(canvas, w * 0.89f, stallY + 2f, Color.rgb(74, 158, 66))
            }
            "shop", "grocery" -> {
                drawAwningStall(canvas, w * 0.14f, groundY, w * 0.72f, h * 0.42f, Color.rgb(180, 83, 9), Color.rgb(254, 215, 170), if (bgId == "grocery") "GROCERY" else "STORE")
                // Grain sacks + brass scale on counter
                drawEll(canvas, w * 0.24f, groundY - 14f, 22f, 20f, Color.rgb(217, 179, 130), outlineColor, 2.2f)
                drawEll(canvas, w * 0.30f, groundY - 12f, 20f, 18f, Color.rgb(198, 156, 109), outlineColor, 2.2f)
                // Brass balance scale on counter
                drawLine(canvas, w * 0.52f, groundY - h * 0.11f, w * 0.52f, groundY - h * 0.19f, Color.rgb(217, 119, 6), 3.5f)
                drawLine(canvas, w * 0.47f, groundY - h * 0.18f, w * 0.57f, groundY - h * 0.18f, Color.rgb(217, 119, 6), 3f)
            }
            "super" -> {
                // Supermarket shelves, Ice cream freezer & POS screen
                for (row in 0..2) {
                    val ry = h * (0.20f + row * 0.14f)
                    drawRR(canvas, w * 0.08f, ry, w * 0.52f, h * 0.10f, 4f, Color.rgb(241, 245, 249), outlineColor, 2.2f)
                    for (bx in 0..5) {
                        val boxCol = listOf(Color.rgb(239, 68, 68), Color.rgb(34, 197, 94), Color.rgb(59, 130, 246), Color.rgb(245, 158, 11))[bx % 4]
                        drawRR(canvas, w * 0.11f + bx * w * 0.075f, ry + h * 0.025f, w * 0.052f, h * 0.065f, 3f, boxCol, outlineColor, 1.5f)
                    }
                }
                // Ice cream freezer
                drawRR(canvas, w * 0.66f, groundY - h * 0.15f, w * 0.26f, h * 0.15f, 8f, Color.rgb(224, 242, 254), Color.rgb(14, 165, 233), 3f)
                drawTextAligned(canvas, "ICE CREAM", w * 0.79f, groundY - h * 0.07f, min(w, h) * 0.024f, Color.rgb(3, 105, 161))
            }
            "school" -> {
                drawInstitutionBuilding(canvas, w * 0.16f, groundY, w * 0.68f, h * 0.40f, Color.rgb(254, 243, 199), Color.rgb(185, 28, 28), "SCHOOL")
                drawLeafyTree(canvas, w * 0.08f, groundY, h * 0.34f, t, Color.rgb(34, 197, 94))
                drawLeafyTree(canvas, w * 0.92f, groundY, h * 0.34f, t + 1f, Color.rgb(34, 197, 94))
            }
            "classroom" -> {
                // Green chalkboard + clock + teacher desk
                drawRR(canvas, w * 0.24f, h * 0.14f, w * 0.52f, h * 0.28f, 8f, Color.rgb(20, 83, 45), Color.rgb(146, 64, 14), 6f)
                drawTextAligned(canvas, "A + B = LEARN", w * 0.5f, h * 0.29f, min(w, h) * 0.032f, Color.rgb(226, 232, 240))
                drawCirc(canvas, w * 0.85f, h * 0.20f, min(w, h) * 0.042f, Color.WHITE, outlineColor, 3f)
                drawLine(canvas, w * 0.85f, h * 0.20f, w * 0.85f, h * 0.17f, outlineColor, 2.5f)
                drawLine(canvas, w * 0.85f, h * 0.20f, w * 0.875f, h * 0.20f, Color.RED, 2f)
            }
            "library" -> {
                for (shelf in 0..1) {
                    val sx = if (shelf == 0) w * 0.06f else w * 0.62f
                    drawRR(canvas, sx, h * 0.14f, w * 0.32f, groundY - h * 0.14f, 6f, Color.rgb(120, 53, 15), outlineColor, 2.5f)
                    for (r in 0..3) {
                        val ry = h * (0.20f + r * 0.12f)
                        drawLine(canvas, sx + 4f, ry, sx + w * 0.32f - 4f, ry, outlineColor, 2.5f)
                        for (b in 0..6) {
                            val bCol = listOf(Color.rgb(239, 68, 68), Color.rgb(59, 130, 246), Color.rgb(16, 185, 129), Color.rgb(245, 158, 11))[b % 4]
                            drawRR(canvas, sx + 12f + b * w * 0.038f, ry - h * 0.09f, w * 0.03f, h * 0.088f, 2f, bCol, outlineColor, 1.5f)
                        }
                    }
                }
            }
            "lab" -> {
                // Science Lab bench + glowing flasks
                drawRR(canvas, w * 0.26f, groundY - h * 0.13f, w * 0.48f, h * 0.13f, 6f, Color.rgb(30, 41, 59), outlineColor, 2.5f)
                drawCirc(canvas, w * 0.38f, groundY - h * 0.16f, 16f, Color.argb(200, 34, 211, 238), Color.WHITE, 2f)
                drawRR(canvas, w * 0.48f, groundY - h * 0.21f, 14f, 34f, 4f, Color.argb(200, 74, 222, 128), Color.WHITE, 2f)
                drawCirc(canvas, w * 0.60f, groundY - h * 0.16f, 15f, Color.argb(200, 244, 114, 182), Color.WHITE, 2f)
            }
            "river", "pond" -> {
                val waterY = h * 0.57f
                drawGradientRect(canvas, 0f, waterY, w, h * 0.74f, Color.rgb(14, 165, 233), Color.rgb(3, 105, 161))
                for (i in 0..8) {
                    val wx = ((w * i / 8f + t * 24f) % (w + 60f)) - 30f
                    val wy = waterY + (i % 3) * h * 0.045f + 16f
                    drawLine(canvas, wx, wy, wx + 38f, wy, Color.argb(135, 224, 242, 254), 3f)
                }
                if (bgId == "river") {
                    // Bangladeshi sailboat
                    val bx = w * 0.70f + sin(t * 1.1f) * 26f
                    val by = waterY + h * 0.05f + cos(t * 2f) * 4f
                    drawPoly(canvas, floatArrayOf(bx - 52f, by, bx + 52f, by, bx + 32f, by + 20f, bx - 32f, by + 20f), Color.rgb(120, 53, 15), outlineColor, 2.2f)
                    drawLine(canvas, bx, by, bx, by - 58f, outlineColor, 3f)
                    drawPoly(canvas, floatArrayOf(bx + 2f, by - 54f, bx + 38f, by - 14f, bx + 2f, by - 8f), Color.rgb(254, 243, 199), outlineColor, 2f)
                } else {
                    // Lotus & Lily pads
                    for (i in 0..2) {
                        val lx = w * (0.24f + i * 0.25f)
                        val ly = waterY + h * 0.07f + (i % 2) * 18f
                        drawEll(canvas, lx, ly, 26f, 10f, Color.rgb(22, 163, 74), outlineColor, 2f)
                        drawCirc(canvas, lx, ly - 6f, 9f, Color.rgb(244, 114, 182), outlineColor, 1.8f)
                    }
                }
            }
            "bridge" -> {
                drawGradientRect(canvas, 0f, horizonY + h * 0.04f, w, groundY + 12f, Color.rgb(2, 132, 199), Color.rgb(3, 105, 161))
                // Steel arch & bridge deck
                drawRR(canvas, 0f, groundY - h * 0.06f, w, h * 0.08f, 0f, Color.rgb(100, 116, 139), outlineColor, 2.5f)
                val arch = Path().apply {
                    moveTo(w * 0.1f, groundY - h * 0.06f)
                    quadTo(w * 0.5f, h * 0.28f, w * 0.9f, groundY - h * 0.06f)
                }
                strokePaint.color = Color.rgb(71, 85, 105)
                strokePaint.strokeWidth = 7f
                canvas.drawPath(arch, strokePaint)
                for (i in 1..7) {
                    val sx = w * (0.15f + i * 0.09f)
                    drawLine(canvas, sx, groundY - h * 0.06f, sx, h * 0.44f, Color.rgb(148, 163, 184), 2.5f)
                }
            }
            "field", "farm" -> {
                // Swaying golden paddy stalks & optional red barn
                if (bgId == "farm") {
                    drawVillageTinHouse(canvas, w * 0.65f, groundY, w * 0.28f, h * 0.25f, Color.rgb(185, 28, 28), Color.rgb(127, 29, 29))
                }
                for (i in 0..24) {
                    val gx = w * (i / 24f)
                    val sw = sin(t * 2.5f + i * 0.6f) * 6f
                    drawLine(canvas, gx, groundY + 6f, gx + sw, groundY - h * 0.09f, Color.rgb(202, 138, 4), 3f)
                    drawEll(canvas, gx + sw, groundY - h * 0.095f, 4f, 9f, Color.rgb(250, 204, 21), rotDeg = sw * 2f)
                }
            }
            "forest" -> {
                val fSpan = w * 1.25f
                for (i in 0..5) {
                    val tx = wrapMod(w * (0.08f + i * 0.20f) - scrollX * 0.55f, fSpan) - w * 0.12f
                    drawLeafyTree(canvas, tx, groundY + (i % 2) * 8f, h * (0.38f + (i % 2) * 0.08f), t + i, if (i % 2 == 0) Color.rgb(21, 128, 61) else Color.rgb(20, 83, 45))
                }
            }
            "city_street" -> {
                drawSkyscraperRow(canvas, w, groundY, h, tod == TimeOfDay.NIGHT, scrollX * 0.32f)
                fillRect(canvas, 0f, groundY - h * 0.02f, w, h * 0.14f, Color.rgb(51, 65, 85))
                // Scrolling road dashes locked to character foot speed
                val dashStep = 84f
                val dashShift = wrapMod(scrollX, dashStep)
                var dx = -dashShift
                while (dx < w + dashStep) {
                    drawRR(canvas, dx, groundY + h * 0.045f, 44f, 6f, 3f, Color.rgb(250, 204, 21))
                    dx += dashStep
                }
            }
            "night_road" -> {
                drawSkyscraperRow(canvas, w, groundY, h, isNight = true, scrollX = scrollX * 0.32f)
                fillRect(canvas, 0f, groundY - h * 0.02f, w, h * 0.14f, Color.rgb(24, 34, 52))
                // Scrolling night road dashes locked to foot speed
                val dashStep = 84f
                val dashShift = wrapMod(scrollX, dashStep)
                var dx = -dashShift
                while (dx < w + dashStep) {
                    drawRR(canvas, dx, groundY + h * 0.048f, 40f, 5f, 2.5f, Color.argb(170, 250, 204, 21))
                    dx += dashStep
                }
                // Scrolling streetlights with soft multi-ring warm radial halos (no flat hard circles)
                val lampSpan = w * 1.25f
                for (i in 0..2) {
                    val lx = wrapMod(w * (0.16f + i * 0.42f) - scrollX * 0.78f, lampSpan) - w * 0.10f
                    val topY = h * 0.28f
                    drawLine(canvas, lx, groundY, lx, topY, Color.rgb(66, 80, 98), 5f)
                    drawLine(canvas, lx - 2f, topY, lx + 16f, topY, Color.rgb(86, 100, 120), 4f)
                    val bx = lx + 14f
                    val by = topY + 2f
                    val haloR = min(w, h) * 0.16f
                    val lampGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = android.graphics.RadialGradient(
                            bx, by, haloR,
                            intArrayOf(Color.argb(120, 254, 240, 138), Color.argb(40, 253, 224, 71), Color.TRANSPARENT),
                            floatArrayOf(0f, 0.45f, 1f),
                            android.graphics.Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawCircle(bx, by, haloR, lampGlow)
                    drawCirc(canvas, bx, by, 7f, Color.rgb(254, 249, 195))
                }
            }
            "station" -> {
                drawRR(canvas, w * 0.12f, h * 0.22f, w * 0.76f, groundY - h * 0.22f, 6f, Color.rgb(254, 243, 199), outlineColor, 3f)
                drawRR(canvas, w * 0.34f, h * 0.26f, w * 0.32f, h * 0.08f, 6f, Color.rgb(22, 163, 74), outlineColor, 2.5f)
                drawTextAligned(canvas, "STATION", w * 0.5f, h * 0.312f, min(w, h) * 0.028f, Color.WHITE)
                // Steel tracks
                drawLine(canvas, 0f, groundY + 14f, w, groundY + 14f, Color.rgb(71, 85, 105), 4f)
                drawLine(canvas, 0f, groundY + 28f, w, groundY + 28f, Color.rgb(71, 85, 105), 4f)
            }
            "hospital" -> {
                drawInstitutionBuilding(canvas, w * 0.16f, groundY, w * 0.68f, h * 0.44f, Color.WHITE, Color.rgb(220, 38, 38), "HOSPITAL")
                // Red Cross Emblem
                val cx = w * 0.5f
                val cy = h * 0.23f
                fillRect(canvas, cx - 18f, cy - 6f, 36f, 12f, Color.rgb(220, 38, 38))
                fillRect(canvas, cx - 6f, cy - 18f, 12f, 36f, Color.rgb(220, 38, 38))
            }
            "bank" -> {
                val bx = w * 0.11f
                val bw = w * 0.78f
                val baseH = h * 0.50f
                val wallTop = groundY - baseH * 0.70f
                val colTop = wallTop + baseH * 0.11f
                val stepTop = groundY - h * 0.032f
                val marble = Color.rgb(240, 244, 248)
                val marbleShade = Color.rgb(203, 213, 225)
                val navy = Color.rgb(26, 54, 118)
                val navyDark = Color.rgb(18, 36, 78)
                val gold = Color.rgb(218, 174, 68)

                // Stepped granite/marble plinth
                drawRR(canvas, bx - 12f, groundY - h * 0.016f, bw + 24f, h * 0.022f, 2f, marbleShade, outlineColor, 2.0f)
                drawRR(canvas, bx - 4f, stepTop, bw + 8f, h * 0.018f, 2f, marble, outlineColor, 2.0f)

                // Recessed shaded stone facade behind columns
                drawRR(canvas, bx, wallTop, bw, stepTop - wallTop, 3f, Color.rgb(220, 228, 236), outlineColor, 2.4f)
                drawGradientRect(canvas, bx + 4f, colTop, bx + bw - 4f, colTop + h * 0.06f, Color.argb(58, 15, 23, 42), Color.argb(0, 15, 23, 42))

                // Grand recessed arched doorway (center) & tall arched windows (sides)
                val doorW = bw * 0.22f
                val doorX = bx + (bw - doorW) * 0.5f
                val doorH = (stepTop - colTop) * 0.72f
                drawRR(canvas, doorX, stepTop - doorH, doorW, doorH, 26f, navyDark, outlineColor, 2.2f)
                drawLine(canvas, doorX + doorW * 0.5f, stepTop - doorH + 14f, doorX + doorW * 0.5f, stepTop, gold, 2.2f)
                for (side in listOf(0.16f, 0.73f)) {
                    val wx = bx + bw * side
                    val ww = bw * 0.11f
                    val wh = (stepTop - colTop) * 0.56f
                    drawRR(canvas, wx, colTop + (stepTop - colTop) * 0.14f, ww, wh, 14f, Color.rgb(125, 178, 220), outlineColor, 1.8f)
                }

                // Tasteful classical marble columns tucked BELOW the frieze — NEVER crossing the BANK sign!
                val colW = bw * 0.055f
                val colFracs = listOf(0.05f, 0.30f, 0.645f, 0.895f)
                colFracs.forEach { frac ->
                    val cx = bx + bw * frac
                    val ch = stepTop - colTop
                    drawRR(canvas, cx - 3f, colTop, colW + 6f, 10f, 2f, marble, outlineColor, 1.6f)
                    drawRR(canvas, cx, colTop + 10f, colW, ch - 18f, 2f, marble, outlineColor, 1.8f)
                    fillRect(canvas, cx + colW * 0.56f, colTop + 11f, colW * 0.40f, ch - 20f, Color.argb(45, 100, 116, 139))
                    drawRR(canvas, cx - 3f, stepTop - 8f, colW + 6f, 8f, 2f, marbleShade, outlineColor, 1.6f)
                }

                // Unobstructed Navy Frieze + Crisp Gold BANK Signboard ABOVE the columns
                val friezeH = baseH * 0.13f
                drawRR(canvas, bx - 10f, wallTop - 4f, bw + 20f, friezeH + 4f, 4f, navyDark, outlineColor, 2.4f)
                drawLine(canvas, bx - 10f, wallTop + friezeH, bx + bw + 10f, wallTop + friezeH, gold, 3.0f)
                drawTextAligned(canvas, "BANK", bx + bw * 0.5f, wallTop + friezeH * 0.68f, (friezeH * 0.68f).coerceIn(18f, 32f), gold)

                // Classical Pediment Triangle + Subtle Gold Crest
                val roofPeakY = groundY - baseH
                drawPoly(canvas, floatArrayOf(bx - 18f, wallTop - 4f, bx + bw * 0.5f, roofPeakY, bx + bw + 18f, wallTop - 4f), navy, outlineColor, 2.6f)
                val innerInset = 18f
                drawPoly(canvas, floatArrayOf(bx + innerInset, wallTop - 10f, bx + bw * 0.5f, roofPeakY + 14f, bx + bw - innerInset, wallTop - 10f), Color.rgb(34, 68, 138), gold, 1.6f)
                drawCirc(canvas, bx + bw * 0.5f, (wallTop + roofPeakY) * 0.5f + 4f, 11f, gold, outlineColor, 1.6f)
            }
            "mosque" -> {
                val mx = w * 0.5f
                // Twin Minarets & Main Dome
                drawRR(canvas, mx - w * 0.24f, h * 0.16f, w * 0.07f, groundY - h * 0.16f, 6f, Color.WHITE, outlineColor, 2.5f)
                drawRR(canvas, mx + w * 0.17f, h * 0.16f, w * 0.07f, groundY - h * 0.16f, 6f, Color.WHITE, outlineColor, 2.5f)
                drawEll(canvas, mx, h * 0.34f, w * 0.15f, h * 0.14f, Color.rgb(22, 163, 74), outlineColor, 2.8f)
                drawRR(canvas, mx - w * 0.18f, h * 0.36f, w * 0.36f, groundY - h * 0.36f, 6f, Color.WHITE, outlineColor, 2.8f)
                // Arch doorway
                drawRR(canvas, mx - w * 0.06f, groundY - h * 0.16f, w * 0.12f, h * 0.16f, 24f, Color.rgb(6, 78, 59), outlineColor, 2.5f)
            }
            "factory" -> {
                drawRR(canvas, w * 0.14f, h * 0.34f, w * 0.72f, groundY - h * 0.34f, 4f, Color.rgb(148, 163, 184), outlineColor, 2.8f)
                drawRR(canvas, w * 0.24f, h * 0.16f, w * 0.08f, h * 0.18f, 3f, Color.rgb(71, 85, 105), outlineColor, 2.5f)
                val puff = (t * 20f) % 40f
                drawCirc(canvas, w * 0.28f + puff * 0.5f, h * 0.14f - puff, 14f, Color.argb(140, 226, 232, 240))
            }
            "office", "agrioffice", "court", "policestation" -> {
                val badge = when (bgId) {
                    "agrioffice" -> "AGRI OFFICE"
                    "court" -> "HIGH COURT"
                    "policestation" -> "POLICE STATION"
                    else -> "OFFICE"
                }
                // Warm framed nameplate cleanly placed beside window
                drawRR(canvas, w * 0.44f, h * 0.21f, w * 0.42f, h * 0.075f, 6f, Color.rgb(30, 41, 59), Color.rgb(218, 174, 68), 2.4f)
                drawTextAligned(canvas, badge, w * 0.65f, h * 0.258f, min(w, h) * 0.025f, Color.rgb(250, 214, 102))
                // Bookshelf on right wall
                val shX = w * 0.56f
                val shTop = h * 0.34f
                val shW = w * 0.32f
                val shH = groundY - shTop - h * 0.02f
                drawRR(canvas, shX, shTop, shW, shH, 5f, Color.rgb(104, 64, 34), outlineColor, 2.2f)
                for (row in 0..2) {
                    val ry = shTop + (row + 1) * (shH / 3.4f)
                    drawLine(canvas, shX + 4f, ry, shX + shW - 4f, ry, outlineColor, 2.2f)
                    for (b in 0..4) {
                        val bCol = listOf(Color.rgb(185, 58, 46), Color.rgb(42, 92, 148), Color.rgb(46, 126, 86), Color.rgb(198, 142, 48))[b % 4]
                        drawRR(canvas, shX + 10f + b * (shW * 0.16f), ry - shH * 0.20f, shW * 0.11f, shH * 0.19f, 2f, bCol, outlineColor, 1.4f)
                    }
                }
                // Spinning ceiling fan
                val fanW = abs(cos(t * 9f)) * (w * 0.14f) + 12f
                drawLine(canvas, w * 0.5f, h * 0.045f, w * 0.5f, h * 0.105f, outlineColor, 3.6f)
                drawEll(canvas, w * 0.5f, h * 0.105f, fanW, 5.5f, Color.rgb(120, 134, 150), outlineColor, 1.8f)
                // Executive timber desk with brass drawer pulls
                val dkX = w * 0.20f
                val dkW = w * 0.60f
                val dkTop = groundY - h * 0.115f
                drawRR(canvas, dkX - 4f, dkTop - 6f, dkW + 8f, 10f, 3f, Color.rgb(142, 86, 42), outlineColor, 2.0f)
                drawRR(canvas, dkX, dkTop + 4f, dkW, h * 0.11f, 4f, Color.rgb(108, 62, 28), outlineColor, 2.2f)
                drawLine(canvas, dkX + dkW * 0.28f, dkTop + h * 0.045f, dkX + dkW * 0.36f, dkTop + h * 0.045f, Color.rgb(218, 174, 68), 3f)
                drawLine(canvas, dkX + dkW * 0.64f, dkTop + h * 0.045f, dkX + dkW * 0.72f, dkTop + h * 0.045f, Color.rgb(218, 174, 68), 3f)
            }
            "union" -> {
                drawInstitutionBuilding(canvas, w * 0.16f, groundY, w * 0.68f, h * 0.40f, Color.rgb(241, 245, 249), Color.rgb(22, 163, 74), "UNION PARISHAD")
                // Bangladesh Flag waving on pole
                val px = w * 0.12f
                drawLine(canvas, px, groundY, px, h * 0.16f, outlineColor, 4f)
                drawRR(canvas, px, h * 0.16f, w * 0.12f, h * 0.08f, 2f, Color.rgb(0, 106, 78), outlineColor, 2f)
                drawCirc(canvas, px + w * 0.055f, h * 0.20f, h * 0.024f, Color.rgb(244, 42, 65))
            }
            "stage" -> {
                // Festive Stage Canopy + Curtains + Spotlights
                drawPoly(canvas, floatArrayOf(0f, 0f, w * 0.18f, 0f, w * 0.10f, groundY, 0f, groundY), Color.rgb(185, 28, 28), outlineColor, 2.5f)
                drawPoly(canvas, floatArrayOf(w, 0f, w * 0.82f, 0f, w * 0.90f, groundY, w, groundY), Color.rgb(185, 28, 28), outlineColor, 2.5f)
                drawCirc(canvas, w * 0.5f, h * 0.38f, min(w, h) * 0.30f, Color.argb(40, 250, 204, 21))
            }
            "home", "living_room" -> {
                // Framed serene landscape painting centered neatly at eye level (no giant yellow block at ceiling!)
                val fx = w * 0.48f
                val fy = h * 0.22f
                val fw = w * 0.32f
                val fh = h * 0.145f
                drawRR(canvas, fx - 5f, fy - 5f, fw + 10f, fh + 10f, 5f, Color.rgb(96, 62, 34), outlineColor, 2.2f)
                drawGradientRect(canvas, fx, fy, fx + fw, fy + fh, Color.rgb(154, 198, 224), Color.rgb(232, 218, 186))
                drawCirc(canvas, fx + fw * 0.72f, fy + fh * 0.34f, min(fw, fh) * 0.16f, Color.rgb(252, 224, 146))
                drawPoly(canvas, floatArrayOf(fx, fy + fh, fx + fw * 0.30f, fy + fh * 0.50f, fx + fw * 0.62f, fy + fh), Color.rgb(96, 134, 92))
                drawPoly(canvas, floatArrayOf(fx + fw * 0.35f, fy + fh, fx + fw * 0.70f, fy + fh * 0.58f, fx + fw, fy + fh), Color.rgb(74, 112, 74))

                // Detailed cozy plush sofa with backrest, armrests, seat cushions & wooden legs
                val sx = w * 0.50f
                val sw = w * 0.40f
                val sofaBot = groundY - 4f
                val sofaSeatY = sofaBot - h * 0.068f
                val sofaBackTop = sofaSeatY - h * 0.088f
                val sofaCol = Color.rgb(152, 82, 54)
                val sofaDark = Color.rgb(118, 60, 38)
                val sofaHi = Color.rgb(178, 102, 68)
                // Short timber legs
                drawRR(canvas, sx + 12f, sofaBot - 6f, 10f, 10f, 2f, Color.rgb(78, 48, 26), outlineColor, 1.5f)
                drawRR(canvas, sx + sw - 22f, sofaBot - 6f, 10f, 10f, 2f, Color.rgb(78, 48, 26), outlineColor, 1.5f)
                // Plush backrest
                drawRR(canvas, sx + 8f, sofaBackTop, sw - 16f, sofaSeatY - sofaBackTop + 8f, 12f, sofaCol, outlineColor, 2.2f)
                drawLine(canvas, sx + sw * 0.5f, sofaBackTop + 6f, sx + sw * 0.5f, sofaSeatY, sofaDark, 1.8f)
                // Accent throw pillow
                drawRR(canvas, sx + sw * 0.16f, sofaBackTop + 14f, sw * 0.20f, h * 0.056f, 8f, Color.rgb(218, 184, 118), outlineColor, 1.6f)
                // Seat cushions & rolled armrests
                drawRR(canvas, sx + 12f, sofaSeatY, sw - 24f, sofaBot - sofaSeatY - 10f, 8f, sofaHi, outlineColor, 2.0f)
                drawRR(canvas, sx, sofaSeatY - h * 0.036f, 20f, sofaBot - sofaSeatY + h * 0.026f, 8f, sofaDark, outlineColor, 2.0f)
                drawRR(canvas, sx + sw - 20f, sofaSeatY - h * 0.036f, 20f, sofaBot - sofaSeatY + h * 0.026f, 8f, sofaDark, outlineColor, 2.0f)
                drawRR(canvas, sx + 6f, sofaBot - 14f, sw - 12f, 10f, 4f, sofaDark, outlineColor, 1.8f)
            }
            "bedroom" -> {
                // Headboard, pillows, folded blanket & nightstand lamp
                val bx = w * 0.50f
                val bw = w * 0.40f
                drawRR(canvas, bx + bw - 18f, groundY - h * 0.22f, 18f, h * 0.22f, 4f, Color.rgb(104, 64, 34), outlineColor, 2.2f)
                drawRR(canvas, bx, groundY - h * 0.11f, bw, h * 0.11f, 8f, Color.rgb(74, 96, 152), outlineColor, 2.2f)
                drawRR(canvas, bx, groundY - h * 0.11f, bw * 0.42f, h * 0.11f, 6f, Color.rgb(122, 146, 196), outlineColor, 1.8f)
                drawRR(canvas, bx + bw - 56f, groundY - h * 0.15f, 38f, h * 0.048f, 8f, Color.rgb(248, 246, 240), outlineColor, 1.8f)
                drawRR(canvas, bx - 44f, groundY - h * 0.085f, 34f, h * 0.085f, 4f, Color.rgb(120, 74, 42), outlineColor, 2.0f)
            }
            "kitchen", "storeroom" -> {
                // Wooden wall shelves with neatly shaded spice & pickle jars
                drawRR(canvas, w * 0.52f, h * 0.28f, w * 0.36f, h * 0.022f, 3f, Color.rgb(112, 68, 34), outlineColor, 2.0f)
                for (j in 0..3) {
                    val jx = w * (0.55f + j * 0.082f)
                    val jCol = if (j % 2 == 0) Color.rgb(218, 162, 54) else Color.rgb(184, 68, 52)
                    drawRR(canvas, jx, h * 0.21f, w * 0.052f, h * 0.070f, 6f, jCol, outlineColor, 1.8f)
                    drawRR(canvas, jx - 2f, h * 0.20f, w * 0.056f, h * 0.014f, 3f, Color.rgb(92, 58, 32), outlineColor, 1.4f)
                }
                drawRR(canvas, w * 0.14f, groundY - h * 0.105f, w * 0.26f, h * 0.105f, 6f, Color.rgb(152, 92, 52), outlineColor, 2.2f)
                drawRR(canvas, w * 0.12f, groundY - h * 0.112f, w * 0.30f, h * 0.016f, 3f, Color.rgb(206, 198, 186), outlineColor, 1.8f)
            }
            "veranda" -> {
                // Veranda Pillars & Potted Plants
                drawRR(canvas, w * 0.08f, 0f, w * 0.055f, groundY, 2f, Color.rgb(241, 245, 249), outlineColor, 2.5f)
                drawRR(canvas, w * 0.86f, 0f, w * 0.055f, groundY, 2f, Color.rgb(241, 245, 249), outlineColor, 2.5f)
                drawEll(canvas, w * 0.20f, groundY - 24f, 16f, 22f, Color.rgb(34, 197, 94), outlineColor, 2f)
            }
            "roof" -> {
                drawSkyscraperRow(canvas, w, groundY - h * 0.04f, h, tod == TimeOfDay.NIGHT)
                drawRR(canvas, 0f, groundY - h * 0.09f, w, h * 0.09f, 0f, Color.rgb(203, 213, 225), outlineColor, 2.5f)
            }
        }
    }

    private fun drawVillageTinHouse(canvas: Canvas, x: Float, groundY: Float, w: Float, h: Float, wallCol: Int, roofCol: Int) {
        val wallTop = groundY - h * 0.65f
        drawRR(canvas, x, wallTop, w, h * 0.65f, 4f, wallCol, outlineColor, 2.6f)
        // Corrugated Tin Roof
        val pts = floatArrayOf(
            x - w * 0.08f, wallTop + 4f,
            x + w * 0.5f, groundY - h,
            x + w * 1.08f, wallTop + 4f
        )
        drawPoly(canvas, pts, roofCol, outlineColor, 2.8f)
        // Door & Window
        drawRR(canvas, x + w * 0.36f, groundY - h * 0.45f, w * 0.26f, h * 0.45f, 4f, Color.rgb(120, 53, 15), outlineColor, 2.2f)
        drawRR(canvas, x + w * 0.12f, wallTop + h * 0.14f, w * 0.16f, h * 0.20f, 3f, Color.rgb(125, 211, 252), outlineColor, 2f)
    }

    private fun drawInstitutionBuilding(canvas: Canvas, x: Float, groundY: Float, w: Float, h: Float, wallCol: Int, roofCol: Int, title: String) {
        val wallTop = groundY - h * 0.72f
        drawRR(canvas, x, wallTop, w, h * 0.72f, 6f, wallCol, outlineColor, 2.8f)
        drawPoly(canvas, floatArrayOf(x - 16f, wallTop, x + w * 0.5f, groundY - h, x + w + 16f, wallTop), roofCol, outlineColor, 2.8f)
        drawRR(canvas, x + w * 0.26f, wallTop - 16f, w * 0.48f, h * 0.14f, 6f, Color.rgb(15, 23, 42), Color.WHITE, 2f)
        drawTextAligned(canvas, title, x + w * 0.5f, wallTop - 16f + h * 0.095f, min(w, h) * 0.085f, Color.WHITE)
        for (i in 0..3) {
            val wx = x + w * (0.10f + i * 0.23f)
            drawRR(canvas, wx, wallTop + h * 0.22f, w * 0.12f, h * 0.22f, 4f, Color.rgb(147, 197, 253), outlineColor, 2f)
        }
    }

    private fun drawAwningStall(canvas: Canvas, x: Float, groundY: Float, w: Float, h: Float, colA: Int, colB: Int, sign: String) {
        val topY = groundY - h
        val roofH = h * 0.19f
        val bodyTop = topY + roofH * 0.72f
        val bodyH = groundY - bodyTop

        // Recessed shaded interior back wall
        drawRR(canvas, x + 4f, bodyTop, w - 8f, bodyH, 5f, Color.rgb(224, 204, 172), outlineColor, 2.0f)
        // Interior depth shadow under awning
        drawGradientRect(canvas, x + 6f, bodyTop + 4f, x + w - 6f, bodyTop + bodyH * 0.34f, Color.argb(65, 58, 38, 22), Color.argb(0, 58, 38, 22))
        // Warm wooden stall pillars on left & right edges
        val postCol = Color.rgb(122, 74, 34)
        drawRR(canvas, x + 3f, bodyTop, 9f, bodyH, 2f, postCol, outlineColor, 1.6f)
        drawRR(canvas, x + w - 12f, bodyTop, 9f, bodyH, 2f, postCol, outlineColor, 1.6f)

        // Subtle interior wooden shelves with warm jar/crate silhouettes
        val shelfY = bodyTop + bodyH * 0.56f
        drawLine(canvas, x + 12f, shelfY, x + w - 12f, shelfY, Color.rgb(138, 92, 48), 3.2f)
        for (k in 0..2) {
            val bx = x + 18f + k * ((w - 42f) / 3f)
            val crateCol = when (k) {
                0 -> Color.rgb(198, 128, 72)
                1 -> Color.rgb(112, 152, 86)
                else -> Color.rgb(212, 166, 78)
            }
            drawRR(canvas, bx, shelfY - 14f, 18f, 14f, 3f, crateCol, Color.rgb(72, 48, 28), 1.2f)
        }

        // Front timber counter with shaded lip
        val counterH = h * 0.22f
        val counterTop = groundY - counterH
        drawRR(canvas, x - 2f, counterTop, w + 4f, counterH, 4f, Color.rgb(142, 92, 42), outlineColor, 2.0f)
        drawRR(canvas, x - 4f, counterTop - 5f, w + 8f, 11f, 4f, Color.rgb(168, 116, 62), outlineColor, 1.8f)

        // Overhead signboard mounted cleanly ABOVE the awning so characters never block or clip text
        val signH = (h * 0.12f).coerceIn(22f, 34f)
        val signW = w * 0.68f
        val signX = x + (w - signW) * 0.5f
        val signY = topY - signH * 0.85f
        drawLine(canvas, signX + 10f, signY + signH, signX + 10f, topY + 6f, postCol, 2.6f)
        drawLine(canvas, signX + signW - 10f, signY + signH, signX + signW - 10f, topY + 6f, postCol, 2.6f)
        drawRR(canvas, signX, signY, signW, signH, 6f, Color.rgb(34, 42, 52), Color.rgb(202, 168, 92), 1.8f)
        drawTextAligned(canvas, sign, signX + signW * 0.5f, signY + signH * 0.68f, (signH * 0.52f).coerceAtMost(16f), Color.rgb(252, 232, 174))

        // Striped scalloped fabric awning overhang
        val stripes = 6
        val sw = (w + 10f) / stripes
        for (i in 0 until stripes) {
            val sx = x - 5f + i * sw
            val col = if (i % 2 == 0) colA else colB
            drawRR(canvas, sx, topY, sw + 0.5f, roofH, 3f, col, outlineColor, 1.5f)
            drawCirc(canvas, sx + sw * 0.5f, topY + roofH, sw * 0.42f, col, outlineColor, 1.3f)
        }
    }

    private fun drawProduceBasket(canvas: Canvas, cx: Float, groundY: Float, fruitCol: Int) {
        drawEll(canvas, cx, groundY - 6f, 20f, 9f, Color.rgb(168, 122, 62), outlineColor, 1.6f)
        drawCirc(canvas, cx - 7f, groundY - 12f, 5.5f, fruitCol, outlineColor, 1.1f)
        drawCirc(canvas, cx + 6f, groundY - 12f, 5.5f, shadeColor(fruitCol, -0.08f), outlineColor, 1.1f)
        drawCirc(canvas, cx, groundY - 15f, 5.5f, shadeColor(fruitCol, 0.08f), outlineColor, 1.1f)
    }

    private fun drawBambooFence(canvas: Canvas, x: Float, groundY: Float, w: Float, h: Float) {
        drawLine(canvas, x, groundY - h * 0.7f, x + w, groundY - h * 0.7f, Color.rgb(180, 140, 68), 4f)
        drawLine(canvas, x, groundY - h * 0.3f, x + w, groundY - h * 0.3f, Color.rgb(180, 140, 68), 4f)
        var px = x
        while (px < x + w) {
            drawRR(canvas, px, groundY - h, 5f, h, 2f, Color.rgb(217, 179, 108), outlineColor, 1.4f)
            px += 26f
        }
    }

    private fun drawBambooStalk(
        canvas: Canvas,
        x: Float,
        groundY: Float,
        h: Float,
        sway: Float,
        thickness: Float = 6.5f,
        stalkCol: Int = Color.rgb(77, 124, 15),
        leafCol: Int = Color.rgb(101, 163, 13)
    ) {
        val midX = x + sway * 0.35f
        val topX = x + sway
        val topY = groundY - h
        val stalkPath = Path().apply {
            moveTo(x, groundY)
            quadTo(midX, groundY - h * 0.52f, topX, topY)
        }
        strokePaint.color = stalkCol
        strokePaint.strokeWidth = thickness
        canvas.drawPath(stalkPath, strokePaint)
        // Subtle sunlit highlight stripe along bamboo shaft
        strokePaint.color = shadeColor(stalkCol, 0.22f)
        strokePaint.strokeWidth = (thickness * 0.26f).coerceAtLeast(1.2f)
        val hiPath = Path().apply {
            moveTo(x - thickness * 0.18f, groundY)
            quadTo(midX - thickness * 0.18f, groundY - h * 0.52f, topX - thickness * 0.18f, topY)
        }
        canvas.drawPath(hiPath, strokePaint)

        val nodeCol = shadeColor(stalkCol, -0.30f)
        for (j in 1..4) {
            val u = j / 5f
            val inv = 1f - u
            val sx = inv * inv * x + 2f * inv * u * midX + u * u * topX
            val sy = inv * inv * groundY + 2f * inv * u * (groundY - h * 0.52f) + u * u * topY
            drawLine(canvas, sx - thickness * 0.72f, sy, sx + thickness * 0.72f, sy, nodeCol, 2.2f)
            // Graceful paired bamboo leaf sprays instead of stiff single ovals
            val dir = if (j % 2 == 0) 1f else -1f
            drawEll(canvas, sx + dir * 13f, sy - 4f, 12f, 3.2f, leafCol, rotDeg = dir * -22f)
            drawEll(canvas, sx + dir * 9f, sy + 2f, 9f, 2.6f, shadeColor(leafCol, -0.14f), rotDeg = dir * 14f)
        }
    }

    private fun drawHaystack(canvas: Canvas, cx: Float, groundY: Float, r: Float) {
        // Layered thatched golden-brown dome haystack tucked organically at stage edge
        val domeCol = Color.rgb(194, 148, 56)
        val shadeCol = Color.rgb(148, 108, 36)
        val hiCol = Color.rgb(222, 178, 82)
        drawEll(canvas, cx, groundY + 2f, r * 1.15f, r * 0.22f, Color.argb(55, 24, 24, 18))
        val path = Path().apply {
            moveTo(cx - r * 1.05f, groundY)
            quadTo(cx - r * 0.92f, groundY - r * 1.25f, cx, groundY - r * 1.48f)
            quadTo(cx + r * 0.92f, groundY - r * 1.25f, cx + r * 1.05f, groundY)
            close()
        }
        fillPaint.color = domeCol
        canvas.drawPath(path, fillPaint)
        strokePaint.color = outlineColor
        strokePaint.strokeWidth = 2.0f
        canvas.drawPath(path, strokePaint)
        // Curved straw rib layers
        for (i in -2..2) {
            val rx = cx + i * r * 0.30f
            drawLine(canvas, rx, groundY - 2f, cx + i * r * 0.08f, groundY - r * 1.32f, if (i < 0) shadeCol else hiCol, 2.0f)
        }
    }

    private fun drawPalmTree(canvas: Canvas, x: Float, groundY: Float, h: Float, t: Float) {
        val topX = x - 14f + sin(t * 1.4f) * 5f
        val topY = groundY - h
        val trunk = Path().apply {
            moveTo(x - 7f, groundY)
            quadTo(x - 10f, groundY - h * 0.5f, topX - 4f, topY)
            lineTo(topX + 4f, topY)
            quadTo(x + 2f, groundY - h * 0.5f, x + 7f, groundY)
            close()
        }
        fillPaint.color = Color.rgb(141, 110, 99)
        canvas.drawPath(trunk, fillPaint)
        for (a in 0..4) {
            val ang = -150f + a * 38f + sin(t * 2f + a) * 5f
            drawEll(canvas, topX + cos(ang * PI / 180).toFloat() * 34f, topY + sin(ang * PI / 180).toFloat() * 20f, 34f, 8f, Color.rgb(34, 197, 94), outlineColor, 1.8f, ang)
        }
    }

    private fun drawLeafyTree(canvas: Canvas, x: Float, groundY: Float, h: Float, t: Float, leafCol: Int, withMangoes: Boolean = false, windBend: Float = 0f) {
        val sway = windBend + sin(t * 1.6f) * 4f
        drawRR(canvas, x - 9f, groundY - h * 0.48f, 18f, h * 0.48f, 6f, Color.rgb(120, 53, 15), outlineColor, 2.4f)
        val cx = x + sway
        val cy = groundY - h * 0.66f
        val r = h * 0.25f
        drawCirc(canvas, cx - r * 0.6f, cy + r * 0.2f, r * 0.72f, shadeColor(leafCol, -0.06f), outlineColor, 2.2f)
        drawCirc(canvas, cx + r * 0.6f, cy + r * 0.2f, r * 0.72f, shadeColor(leafCol, -0.04f), outlineColor, 2.2f)
        drawCirc(canvas, cx, cy - r * 0.15f, r * 0.9f, leafCol, outlineColor, 2.4f)
        if (withMangoes) {
            drawCirc(canvas, cx - r * 0.4f, cy + r * 0.1f, 6f, Color.rgb(250, 204, 21), outlineColor, 1.4f)
            drawCirc(canvas, cx + r * 0.35f, cy - r * 0.1f, 6f, Color.rgb(251, 146, 60), outlineColor, 1.4f)
        }
    }

    private fun drawSkyscraperRow(canvas: Canvas, w: Float, groundY: Float, h: Float, isNight: Boolean, scrollX: Float = 0f) {
        val col = if (isNight) Color.rgb(26, 36, 54) else Color.rgb(148, 163, 184)
        val count = 7
        val span = w * 1.25f
        val bw = span / count - 8f
        for (i in 0 until count) {
            val bx = wrapMod(i * (span / count) - scrollX, span) - w * 0.12f
            val bh = h * (0.24f + (i % 3) * 0.10f)
            drawRR(canvas, bx, groundY - bh, bw, bh, 4f, if (i % 2 == 0) col else shadeColor(col, -0.08f), outlineColor, 2f)
            val winCol = if (isNight) Color.rgb(253, 224, 71) else Color.rgb(224, 242, 254)
            for (r in 0..3) {
                for (c in 0..1) {
                    if (isNight && (i + r + c) % 4 == 0) continue
                    fillRect(canvas, bx + bw * (0.2f + c * 0.42f), groundY - bh + 18f + r * 26f, bw * 0.2f, 14f, winCol)
                }
            }
        }
    }

    private fun drawGrassTufts(canvas: Canvas, w: Float, groundY: Float, h: Float, t: Float, stormy: Boolean, scrollX: Float = 0f) {
        val speed = if (stormy) 5.5f else 2.2f
        val col = Color.rgb(66, 108, 48)
        val hiCol = Color.rgb(92, 134, 62)
        val span = w + 100f
        for (idx in 0..7) {
            val gx = wrapMod(idx * (span / 8f) - scrollX, span) - 50f
            val gy = groundY + h * (0.092f + (idx % 2) * 0.025f)
            val sw = sin(t * speed + idx * 1.4f) * (if (stormy) 7f else 3.2f)
            drawEll(canvas, gx, gy + 2f, 16f, 3.5f, Color.argb(42, 24, 34, 18))
            val c = if (idx % 2 == 0) col else hiCol
            val bladePath = Path().apply {
                moveTo(gx - 2f, gy)
                quadTo(gx - 8f, gy - 9f, gx - 10f + sw, gy - 15f)
                moveTo(gx, gy)
                quadTo(gx + 1f, gy - 12f, gx + sw, gy - 20f)
                moveTo(gx + 2f, gy)
                quadTo(gx + 8f, gy - 8f, gx + 10f + sw, gy - 14f)
            }
            strokePaint.color = c
            strokePaint.strokeWidth = 2.4f
            canvas.drawPath(bladePath, strokePaint)
        }
    }

    private fun drawAmbientAtmosphere(
        canvas: Canvas,
        w: Float,
        h: Float,
        groundY: Float,
        horizonY: Float,
        isNight: Boolean,
        tod: TimeOfDay,
        t: Float,
        scrollX: Float
    ) {
        if (isNight) {
            // Soft rolling low mist wisps drifting across the horizon/ground
            for (m in 0..2) {
                val mx = wrapMod(w * (0.18f + m * 0.42f) + t * (18f + m * 5f) - scrollX * 0.42f, w * 1.6f) - w * 0.30f
                val my = groundY - h * (0.015f + (m % 2) * 0.035f)
                drawEll(canvas, mx, my, w * 0.34f, h * 0.038f, Color.argb(24, 198, 218, 232))
            }
            // Gently pulsing floating fireflies
            for (f in 0..7) {
                val fx = wrapMod(w * ((f * 137 % 100) / 100f) + sin(t * 0.9f + f * 1.7f) * 26f - scrollX * 0.55f, w + 40f) - 20f
                val fy = horizonY + h * ((f * 53 % 100) / 100f) * 0.24f + cos(t * 1.3f + f * 2.1f) * 16f
                val pulse = 0.25f + 0.75f * (0.5f + 0.5f * sin(t * 3.1f + f * 1.9f))
                drawCirc(canvas, fx, fy, 8.5f, Color.argb((pulse * 42).toInt(), 217, 249, 157))
                drawCirc(canvas, fx, fy, 2.6f, Color.argb((pulse * 225).toInt(), 254, 249, 195))
            }
        } else if (tod != TimeOfDay.RAIN) {
            // Subtle sunlit drifting dust motes / falling leaves for living daylight backgrounds
            for (p in 0..5) {
                val px = wrapMod(w * (p * 0.19f) + t * (16f + p * 3f) - scrollX * 0.45f, w + 60f) - 30f
                val py = h * (0.24f + (p % 3) * 0.14f) + sin(t * 1.6f + p * 1.4f) * 18f
                val col = if (tod == TimeOfDay.SUNSET) Color.argb(120, 254, 215, 170) else Color.argb(110, 255, 253, 240)
                drawCirc(canvas, px, py, 2.4f + (p % 2), col)
            }
        }
    }
}
