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

    fun drawBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        bgId: String,
        timeOfDay: TimeOfDay,
        timeSec: Float,
        artLook: ArtLook
    ) {
        val spec = MotionXCatalog.backgrounds.firstOrNull { it.id == bgId } ?: MotionXCatalog.backgrounds[0]
        val groundY = h * 0.72f
        val horizonY = h * 0.56f

        if (!spec.isIndoor) {
            drawSkyAndCelestials(canvas, w, h, horizonY, spec, timeOfDay, timeSec)
            drawGroundBase(canvas, w, h, groundY, horizonY, spec, timeOfDay)
        } else {
            drawIndoorShell(canvas, w, h, groundY, spec, timeOfDay, timeSec)
        }

        drawSceneDetails(canvas, w, h, groundY, horizonY, spec.id, timeOfDay, timeSec, artLook)

        // Foreground tufted grass accents for rural/outdoor nature scenes
        if (!spec.isIndoor && spec.id !in setOf("city_street", "night_road", "river", "pond", "station", "stage", "bridge")) {
            drawGrassTufts(canvas, w, groundY, h, timeSec, spec.id == "storm")
        }
    }

    private fun drawSkyAndCelestials(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        spec: BackgroundSpec,
        tod: TimeOfDay,
        t: Float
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
            // Twinkling stars
            for (i in 0..22) {
                val sx = ((i * 197 + 43) % 1000) / 1000f * w
                val sy = ((i * 131 + 29) % 450) / 1000f * h
                val tw = 0.45f + 0.55f * sin(t * 2.5f + i)
                drawCirc(canvas, sx, sy, 1.8f + (i % 3), Color.argb((tw * 230).toInt(), 255, 250, 220))
            }
            // Crescent Moon + soft glow
            val mx = w * 0.80f
            val my = h * 0.16f
            val mr = min(w, h) * 0.055f
            drawCirc(canvas, mx, my, mr * 1.9f, Color.argb(38, 254, 249, 195))
            drawCirc(canvas, mx, my, mr, Color.rgb(254, 249, 195))
            drawCirc(canvas, mx + mr * 0.36f, my - mr * 0.14f, mr * 0.88f, topCol)
        } else {
            val isStorm = tod == TimeOfDay.RAIN || spec.id == "storm"
            if (!isStorm) {
                val sunX = w * 0.78f
                val sunY = if (tod == TimeOfDay.SUNSET) h * 0.34f else h * 0.17f
                val sr = min(w, h) * 0.062f
                val sunCol = if (tod == TimeOfDay.SUNSET) Color.rgb(251, 146, 60) else Color.rgb(253, 224, 71)
                drawCirc(canvas, sunX, sunY, sr * 1.8f, withAlpha(sunCol, 0.25f))
                drawCirc(canvas, sunX, sunY, sr, sunCol)
            }
            // Drifting Clouds
            val cloudCol = if (isStorm) Color.argb(210, 84, 110, 122) else Color.argb(215, 255, 255, 255)
            for (c in 0..3) {
                val cx = ((w * (0.15f + c * 0.26f) + t * (8f + c * 3f)) % (w * 1.25f)) - w * 0.12f
                val cy = h * (0.12f + (c % 2) * 0.08f)
                val cw = min(w, h) * (0.11f + (c % 2) * 0.03f)
                drawEll(canvas, cx, cy, cw, cw * 0.38f, cloudCol)
                drawCirc(canvas, cx - cw * 0.35f, cy - cw * 0.10f, cw * 0.28f, cloudCol)
                drawCirc(canvas, cx + cw * 0.18f, cy - cw * 0.16f, cw * 0.34f, cloudCol)
            }
            // Subtle distant flying V-birds
            val bxBase = ((t * 24f) % (w + 160f)) - 80f
            for (b in 0..2) {
                val bx = bxBase - b * 24f
                val by = h * 0.23f + b * 10f + sin(t * 6f + b) * 3f
                drawLine(canvas, bx - 7f, by - 4f, bx, by, Color.rgb(51, 65, 85), 2f)
                drawLine(canvas, bx, by, bx + 7f, by - 4f, Color.rgb(51, 65, 85), 2f)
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
        tod: TimeOfDay
    ) {
        val isNight = spec.isNight || tod == TimeOfDay.NIGHT
        val hillCol = when {
            isNight -> Color.rgb(22, 42, 48)
            tod == TimeOfDay.SUNSET -> Color.rgb(87, 83, 78)
            else -> shadeColor(spec.groundColor.toArgb(), -0.16f)
        }
        // Soft distant rolling hills
        val hillPath = Path().apply {
            moveTo(0f, groundY + 12f)
            lineTo(0f, horizonY + h * 0.05f)
            quadTo(w * 0.25f, horizonY - h * 0.03f, w * 0.52f, horizonY + h * 0.05f)
            quadTo(w * 0.78f, horizonY + h * 0.11f, w, horizonY + h * 0.02f)
            lineTo(w, groundY + 12f)
            close()
        }
        fillPaint.color = withAlpha(hillCol, 0.85f)
        canvas.drawPath(hillPath, fillPaint)

        val gCol = if (isNight) shadeColor(spec.groundColor.toArgb(), -0.35f) else spec.groundColor.toArgb()
        drawGradientRect(canvas, 0f, groundY - h * 0.04f, w, h, shadeColor(gCol, 0.06f), shadeColor(gCol, -0.12f))
        // Walkable footpath / stage line
        fillRect(canvas, 0f, groundY + h * 0.04f, w, h * 0.24f, shadeColor(gCol, -0.06f))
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

        // Wall wainscoting & baseboard
        val wainscot = shadeColor(wallBot, -0.12f)
        fillRect(canvas, 0f, groundY - h * 0.13f, w, h * 0.13f, wainscot)
        drawLine(canvas, 0f, groundY - h * 0.13f, w, groundY - h * 0.13f, shadeColor(wainscot, -0.14f), 3f)

        // Floor planks / tiles
        val floorCol = spec.groundColor.toArgb()
        drawGradientRect(canvas, 0f, groundY, w, h, shadeColor(floorCol, 0.06f), shadeColor(floorCol, -0.14f))
        drawLine(canvas, 0f, groundY, w, groundY, outlineColor, 3f)
        val stepX = w * 0.14f
        var fx = stepX
        while (fx < w) {
            drawLine(canvas, fx, groundY, fx - 24f, h, withAlpha(outlineColor, 0.16f), 2f)
            fx += stepX
        }

        // Ceiling strip + warm pendant lamp if dark/evening
        fillRect(canvas, 0f, 0f, w, h * 0.045f, shadeColor(wallTop, -0.16f))
        val isDim = tod == TimeOfDay.NIGHT || spec.id in setOf("bedroom", "storeroom", "kitchen")
        if (isDim) {
            drawCirc(canvas, w * 0.5f, h * 0.12f, min(w, h) * 0.22f, Color.argb(38, 253, 224, 71))
        }
        // Subtle window in interior
        if (spec.id in setOf("home", "living_room", "bedroom", "classroom", "office", "hospital", "kitchen")) {
            val wx = w * 0.10f
            val wy = h * 0.14f
            val ww = w * 0.19f
            val wh = h * 0.24f
            val skyInWin = if (tod == TimeOfDay.NIGHT || spec.id == "bedroom") Color.rgb(15, 23, 52) else Color.rgb(125, 211, 252)
            drawRR(canvas, wx, wy, ww, wh, 6f, skyInWin, outlineColor, 3.5f)
            if (tod == TimeOfDay.NIGHT || spec.id == "bedroom") {
                drawCirc(canvas, wx + ww * 0.72f, wy + wh * 0.30f, min(ww, wh) * 0.14f, Color.rgb(254, 249, 195))
            } else {
                drawCirc(canvas, wx + ww * 0.28f + sin(t * 0.4f) * 4f, wy + wh * 0.35f, min(ww, wh) * 0.14f, Color.argb(180, 255, 255, 255))
            }
            drawLine(canvas, wx + ww * 0.5f, wy, wx + ww * 0.5f, wy + wh, outlineColor, 3f)
            drawLine(canvas, wx, wy + wh * 0.5f, wx + ww, wy + wh * 0.5f, outlineColor, 3f)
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
        artLook: ArtLook
    ) {
        when (bgId) {
            "courtyard", "motherhouse" -> {
                val mainTint = if (bgId == "motherhouse") Color.rgb(255, 243, 224) else Color.rgb(254, 249, 231)
                drawVillageTinHouse(canvas, w * 0.08f, groundY, w * 0.44f, h * 0.32f, mainTint, Color.rgb(194, 65, 12))
                drawVillageTinHouse(canvas, w * 0.55f, groundY - 4f, w * 0.28f, h * 0.23f, Color.rgb(236, 253, 245), Color.rgb(55, 65, 81))
                // Bamboo fence & haystack
                drawBambooFence(canvas, w * 0.04f, groundY - 2f, w * 0.92f, h * 0.075f)
                drawHaystack(canvas, w * 0.87f, groundY + 4f, min(w, h) * 0.085f)
                drawPalmTree(canvas, w * 0.91f, groundY, h * 0.42f, t)
            }
            "village" -> {
                drawVillageTinHouse(canvas, w * 0.14f, groundY - 6f, w * 0.32f, h * 0.24f, Color.rgb(254, 240, 138), Color.rgb(180, 83, 9))
                drawVillageTinHouse(canvas, w * 0.58f, groundY - 4f, w * 0.26f, h * 0.20f, Color.rgb(224, 242, 254), Color.rgb(100, 116, 139))
                drawPalmTree(canvas, w * 0.08f, groundY, h * 0.44f, t)
                drawLeafyTree(canvas, w * 0.88f, groundY, h * 0.36f, t, Color.rgb(34, 197, 94))
            }
            "orchard" -> {
                drawLeafyTree(canvas, w * 0.16f, groundY, h * 0.42f, t, Color.rgb(22, 163, 74), withMangoes = true)
                drawLeafyTree(canvas, w * 0.50f, groundY - 8f, h * 0.38f, t + 1f, Color.rgb(21, 128, 61), withMangoes = true)
                drawLeafyTree(canvas, w * 0.84f, groundY, h * 0.44f, t + 2f, Color.rgb(22, 163, 74), withMangoes = true)
            }
            "bamboo" -> {
                for (i in 0..8) {
                    val bx = w * (0.06f + i * 0.11f)
                    val sway = sin(t * 2.1f + i) * 6f
                    drawBambooStalk(canvas, bx, groundY + 10f, h * 0.58f, sway)
                }
            }
            "storm" -> {
                drawVillageTinHouse(canvas, w * 0.12f, groundY, w * 0.32f, h * 0.25f, Color.rgb(203, 213, 225), Color.rgb(51, 65, 85))
                drawLeafyTree(canvas, w * 0.82f, groundY, h * 0.40f, t * 2.4f, Color.rgb(30, 82, 58), windBend = 18f)
                // Wind streaks & flying leaves
                for (i in 0..5) {
                    val lx = ((t * 140f + i * 160f) % (w + 60f)) - 30f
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
                drawAwningStall(canvas, w * 0.06f, groundY, w * 0.38f, h * 0.34f, Color.rgb(220, 38, 38), Color.rgb(254, 240, 138), "FRESH")
                drawAwningStall(canvas, w * 0.56f, groundY, w * 0.38f, h * 0.34f, Color.rgb(22, 163, 74), Color.rgb(255, 255, 255), "BAZAAR")
                // Hanging lanterns / festoons
                drawLine(canvas, 0f, h * 0.18f, w, h * 0.22f, outlineColor, 2f)
                for (i in 1..6) {
                    val fx = w * i / 7f
                    drawCirc(canvas, fx, h * 0.20f + sin(i.toFloat()) * 4f, 6f, if (i % 2 == 0) Color.rgb(250, 204, 21) else Color.rgb(244, 63, 94))
                }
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
                for (i in 0..5) {
                    drawLeafyTree(canvas, w * (0.08f + i * 0.17f), groundY + (i % 2) * 8f, h * (0.38f + (i % 2) * 0.08f), t + i, if (i % 2 == 0) Color.rgb(21, 128, 61) else Color.rgb(20, 83, 45))
                }
            }
            "city_street" -> {
                drawSkyscraperRow(canvas, w, groundY, h, tod == TimeOfDay.NIGHT)
                fillRect(canvas, 0f, groundY - h * 0.02f, w, h * 0.14f, Color.rgb(51, 65, 85))
                // Road dashes
                var dx = 18f
                while (dx < w) {
                    drawRR(canvas, dx, groundY + h * 0.045f, 44f, 6f, 3f, Color.rgb(250, 204, 21))
                    dx += 84f
                }
            }
            "night_road" -> {
                drawSkyscraperRow(canvas, w, groundY, h, isNight = true)
                fillRect(canvas, 0f, groundY - h * 0.02f, w, h * 0.14f, Color.rgb(30, 41, 59))
                // Glowing streetlights
                for (i in 0..2) {
                    val lx = w * (0.18f + i * 0.32f)
                    drawLine(canvas, lx, groundY, lx, h * 0.28f, Color.rgb(71, 85, 105), 5f)
                    drawCirc(canvas, lx + 10f, h * 0.28f, min(w, h) * 0.09f, Color.argb(46, 253, 224, 71))
                    drawCirc(canvas, lx + 10f, h * 0.28f, 8f, Color.rgb(254, 240, 138))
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
                drawInstitutionBuilding(canvas, w * 0.16f, groundY, w * 0.68f, h * 0.44f, Color.rgb(241, 245, 249), Color.rgb(30, 64, 175), "BANK")
                for (i in 0..3) {
                    val px = w * (0.24f + i * 0.16f)
                    drawRR(canvas, px, h * 0.38f, w * 0.045f, groundY - h * 0.38f, 3f, Color.rgb(226, 232, 240), outlineColor, 2f)
                }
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
                // Wall frame / Nameplate + Spinning Ceiling Fan
                drawRR(canvas, w * 0.32f, h * 0.14f, w * 0.36f, h * 0.10f, 8f, Color.rgb(30, 41, 59), Color.rgb(250, 204, 21), 2.5f)
                drawTextAligned(canvas, badge, w * 0.5f, h * 0.20f, min(w, h) * 0.028f, Color.rgb(250, 204, 21))
                // Spinning fan
                val fanW = abs(cos(t * 9f)) * (w * 0.14f) + 12f
                drawLine(canvas, w * 0.5f, 0f, w * 0.5f, h * 0.08f, outlineColor, 4f)
                drawEll(canvas, w * 0.5f, h * 0.08f, fanW, 6f, Color.rgb(148, 163, 184), outlineColor, 2f)
                // Executive Desk
                drawRR(canvas, w * 0.26f, groundY - h * 0.13f, w * 0.48f, h * 0.13f, 6f, Color.rgb(120, 53, 15), outlineColor, 2.8f)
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
                // Sofa & framed wall picture
                drawRR(canvas, w * 0.42f, h * 0.14f, w * 0.22f, h * 0.14f, 6f, Color.rgb(254, 240, 138), Color.rgb(146, 64, 14), 3.5f)
                drawRR(canvas, w * 0.56f, groundY - h * 0.14f, w * 0.32f, h * 0.14f, 12f, Color.rgb(180, 83, 9), outlineColor, 2.6f)
            }
            "bedroom" -> {
                // Bed with pillow & blanket
                drawRR(canvas, w * 0.54f, groundY - h * 0.12f, w * 0.36f, h * 0.12f, 8f, Color.rgb(99, 102, 241), outlineColor, 2.6f)
                drawRR(canvas, w * 0.78f, groundY - h * 0.16f, w * 0.10f, h * 0.05f, 8f, Color.WHITE, outlineColor, 2f)
            }
            "kitchen", "storeroom" -> {
                // Clay stove / Pantry shelves & Pickle jars
                drawRR(canvas, w * 0.58f, h * 0.24f, w * 0.32f, h * 0.04f, 4f, Color.rgb(120, 53, 15), outlineColor, 2.2f)
                for (j in 0..3) {
                    val jx = w * (0.61f + j * 0.075f)
                    drawRR(canvas, jx, h * 0.16f, w * 0.05f, h * 0.08f, 6f, if (j % 2 == 0) Color.rgb(251, 191, 36) else Color.rgb(220, 38, 38), outlineColor, 2f)
                }
                drawRR(canvas, w * 0.14f, groundY - h * 0.10f, w * 0.22f, h * 0.10f, 8f, Color.rgb(180, 83, 9), outlineColor, 2.5f)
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
        drawRR(canvas, x, groundY - h * 0.84f, w, h * 0.84f, 6f, Color.rgb(254, 243, 199), outlineColor, 2.6f)
        val stripes = 6
        val sw = w / stripes
        for (i in 0 until stripes) {
            drawRR(canvas, x + i * sw, groundY - h, sw, h * 0.22f, 4f, if (i % 2 == 0) colA else colB, outlineColor, 2f)
        }
        drawRR(canvas, x + w * 0.18f, groundY - h * 0.68f, w * 0.64f, h * 0.14f, 6f, Color.rgb(30, 41, 59))
        drawTextAligned(canvas, sign, x + w * 0.5f, groundY - h * 0.59f, min(w, h) * 0.085f, Color.rgb(250, 204, 21))
        drawRR(canvas, x, groundY - h * 0.22f, w, h * 0.22f, 4f, Color.rgb(161, 98, 7), outlineColor, 2.4f)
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

    private fun drawBambooStalk(canvas: Canvas, x: Float, groundY: Float, h: Float, sway: Float) {
        drawLine(canvas, x, groundY, x + sway, groundY - h, Color.rgb(77, 124, 15), 8f)
        for (j in 1..4) {
            val y = groundY - h * j / 5f
            val sx = x + sway * j / 5f
            drawLine(canvas, sx - 6f, y, sx + 6f, y, Color.rgb(54, 83, 20), 2.5f)
            drawEll(canvas, sx + 14f, y - 6f, 12f, 4f, Color.rgb(101, 163, 13), rotDeg = -18f)
        }
    }

    private fun drawHaystack(canvas: Canvas, cx: Float, groundY: Float, r: Float) {
        drawEll(canvas, cx, groundY - r * 0.5f, r, r * 0.85f, Color.rgb(234, 179, 8), outlineColor, 2.4f)
        drawLine(canvas, cx, groundY - r * 1.4f, cx, groundY - r * 0.8f, Color.rgb(120, 53, 15), 4f)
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

    private fun drawSkyscraperRow(canvas: Canvas, w: Float, groundY: Float, h: Float, isNight: Boolean) {
        val col = if (isNight) Color.rgb(30, 41, 59) else Color.rgb(148, 163, 184)
        for (i in 0..5) {
            val bx = w * i / 6f + 6f
            val bw = w / 6f - 10f
            val bh = h * (0.24f + (i % 3) * 0.10f)
            drawRR(canvas, bx, groundY - bh, bw, bh, 4f, if (i % 2 == 0) col else shadeColor(col, -0.08f), outlineColor, 2f)
            val winCol = if (isNight) Color.rgb(253, 224, 71) else Color.rgb(224, 242, 254)
            for (r in 0..3) {
                for (c in 0..1) {
                    fillRect(canvas, bx + bw * (0.2f + c * 0.42f), groundY - bh + 18f + r * 26f, bw * 0.2f, 14f, winCol)
                }
            }
        }
    }

    private fun drawGrassTufts(canvas: Canvas, w: Float, groundY: Float, h: Float, t: Float, stormy: Boolean) {
        val speed = if (stormy) 6f else 2.2f
        val col = Color.rgb(34, 197, 94)
        for (i in 0..10) {
            val gx = w * (0.05f + i * 0.09f)
            val gy = groundY + (i % 3) * h * 0.025f + 6f
            val sw = sin(t * speed + i) * (if (stormy) 8f else 3f)
            drawLine(canvas, gx, gy, gx - 5f + sw, gy - 12f, col, 2.5f)
            drawLine(canvas, gx, gy, gx + 4f + sw, gy - 14f, col, 2.5f)
        }
    }
}
