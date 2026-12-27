package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawGradient3Rect
import com.example.engine.render.RenderPrimitives.drawGradientRect
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawPoly
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.fillRect
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.TimeOfDay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Authentic flat-vector Bangladeshi rural story environments & Asset-Pack props.
 * Strictly honors uniform #1D1916 outlines (~4px at 1080p), flat cel fills, Day/Sunset/Night/Storm shifts,
 * horizon at ~68%, and clean foreground stage space for characters.
 */
internal object BanglaRuralScenePainter {

    fun drawEnvironment(
        canvas: Canvas,
        w: Float,
        h: Float,
        bgId: String,
        tod: TimeOfDay,
        t: Float
    ) {
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        val horizonY = BanglaFolkStyle.horizonY(h)
        when (bgId) {
            "wood_desk" -> drawWoodDeskTopDown(canvas, w, h, ow)
            "interior_blue" -> drawInteriorRoom(canvas, w, h, horizonY, ow, BanglaFolkStyle.INTERIOR_WALL_BLUE, isSadBlue = true, tod = tod, t = t)
            "home", "living_room", "bedroom", "veranda", "kitchen", "storeroom" ->
                drawInteriorRoom(canvas, w, h, horizonY, ow, BanglaFolkStyle.INTERIOR_WALL_WARM, isSadBlue = false, tod = tod, t = t)
            "river_ghat", "river" -> drawRiverGhat(canvas, w, h, horizonY, ow, tod, t)
            "tea_stall" -> drawTeaStall(canvas, w, h, horizonY, ow, tod, t)
            "stage" -> drawStageHall(canvas, w, h, horizonY, ow, t)
            else -> drawCourtyard(canvas, w, h, horizonY, ow, tod, bgId == "storm", t)
        }
    }

    private fun drawSky(canvas: Canvas, w: Float, h: Float, bottomY: Float, tod: TimeOfDay, isStorm: Boolean, t: Float) {
        val storm = tod == TimeOfDay.RAIN || isStorm
        val night = tod == TimeOfDay.NIGHT
        when {
            storm -> drawGradientRect(canvas, 0f, 0f, w, bottomY, BanglaFolkStyle.SKY_STORM_TOP, BanglaFolkStyle.SKY_STORM_BOTTOM)
            night -> drawGradientRect(canvas, 0f, 0f, w, bottomY, BanglaFolkStyle.SKY_NIGHT_TOP, BanglaFolkStyle.SKY_NIGHT_BOTTOM)
            tod == TimeOfDay.SUNSET -> drawGradient3Rect(canvas, 0f, 0f, w, bottomY, BanglaFolkStyle.SKY_SUNSET_TOP, BanglaFolkStyle.SKY_SUNSET_MID, BanglaFolkStyle.SKY_SUNSET_BOTTOM)
            tod == TimeOfDay.DAWN -> drawGradient3Rect(canvas, 0f, 0f, w, bottomY, Color.rgb(0x7B, 0x92, 0xBA), Color.rgb(0xD8, 0xB8, 0xB0), Color.rgb(0xFA, 0xE6, 0xC8))
            else -> drawGradientRect(canvas, 0f, 0f, w, bottomY, BanglaFolkStyle.SKY_DAY_TOP, BanglaFolkStyle.SKY_DAY_BOTTOM)
        }

        if (night && !storm) {
            for (i in 0..24) {
                val sx = ((i * 193 + 31) % 980) / 1000f * w + w * 0.01f
                val sy = ((i * 127 + 19) % 420) / 1000f * h + h * 0.02f
                val tw = 0.50f + 0.50f * sin(t * 2.1f + i * 1.3f)
                drawCirc(canvas, sx, sy, 1.5f + (i % 3) * 0.9f, Color.argb((tw * 235).toInt(), 255, 250, 224))
            }
            val mx = w * 0.78f
            val my = h * 0.16f
            val mr = min(w, h) * 0.055f
            drawCirc(canvas, mx, my, mr, Color.rgb(252, 245, 200))
            drawCirc(canvas, mx + mr * 0.34f, my - mr * 0.12f, mr * 0.86f, BanglaFolkStyle.SKY_NIGHT_TOP)
        } else if (storm) {
            val cloudCol = Color.rgb(0x28, 0x33, 0x42)
            for (c in 0..3) {
                val cx = ((w * (0.14f + c * 0.25f) + t * (10f + c * 2f)) % (w * 1.3f)) - w * 0.15f
                val cy = h * (0.10f + (c % 2) * 0.07f)
                val cw = min(w, h) * (0.19f + (c % 2) * 0.04f)
                drawEll(canvas, cx, cy, cw, cw * 0.30f, cloudCol)
            }
        } else {
            // Sun
            val sx = w * 0.77f
            val sy = if (tod == TimeOfDay.SUNSET) h * 0.42f else h * 0.18f
            val sr = min(w, h) * (if (tod == TimeOfDay.SUNSET) 0.092f else 0.062f)
            val sunCol = if (tod == TimeOfDay.SUNSET) Color.rgb(0xFB, 0xDA, 0x92) else Color.rgb(0xFD, 0xE6, 0x8A)
            drawCirc(canvas, sx, sy, sr, sunCol)

            // Flat drifting white clouds
            val cloudCol = if (tod == TimeOfDay.SUNSET) Color.argb(175, 252, 224, 210) else Color.argb(235, 255, 255, 255)
            for (c in 0..2) {
                val cx = ((w * (0.16f + c * 0.30f) + t * (6f + c * 2f)) % (w * 1.25f)) - w * 0.12f
                val cy = h * (0.14f + (c % 2) * 0.08f)
                val cw = min(w, h) * (0.13f + (c % 2) * 0.03f)
                drawEll(canvas, cx, cy, cw, cw * 0.34f, cloudCol)
                drawCirc(canvas, cx - cw * 0.35f, cy - cw * 0.10f, cw * 0.25f, cloudCol)
                drawCirc(canvas, cx + cw * 0.20f, cy - cw * 0.14f, cw * 0.30f, cloudCol)
            }
            // Subtle distant tiny V-birds
            val bxBase = ((t * 18f) % (w + 180f)) - 90f
            for (b in 0..1) {
                val bx = bxBase - b * 28f
                val by = h * 0.22f + b * 14f + sin(t * 5f + b) * 2.5f
                drawLine(canvas, bx - 7f, by - 3f, bx, by, BanglaFolkStyle.OUTLINE_SOFT, 1.8f)
                drawLine(canvas, bx, by, bx + 7f, by - 3f, BanglaFolkStyle.OUTLINE_SOFT, 1.8f)
            }
        }
    }

    private fun drawCourtyard(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        ow: Float,
        tod: TimeOfDay,
        isStormBg: Boolean,
        t: Float
    ) {
        val storm = tod == TimeOfDay.RAIN || isStormBg
        val night = tod == TimeOfDay.NIGHT
        drawSky(canvas, w, h, horizonY + h * 0.04f, tod, isStormBg, t)

        // Layer 1: Far flat horizon hills / tree-line silhouette
        val hillCol = BanglaFolkStyle.grassColorFor(tod, isStormBg)
        val hill = Path().apply {
            moveTo(0f, horizonY + 8f)
            lineTo(0f, horizonY - h * 0.07f)
            quadTo(w * 0.25f, horizonY - h * 0.13f, w * 0.50f, horizonY - h * 0.06f)
            quadTo(w * 0.78f, horizonY - h * 0.01f, w, horizonY - h * 0.08f)
            lineTo(w, horizonY + 8f)
            close()
        }
        fillPaint.color = hillCol
        canvas.drawPath(hill, fillPaint)

        // Layer 2: Bamboo fence across rear horizon
        val fenceH = h * 0.085f
        val fenceY = horizonY - fenceH * 0.72f
        val fenceCol = if (night || storm) RenderPrimitives.shadeColor(BanglaFolkStyle.WOOD_FENCE, -0.25f) else BanglaFolkStyle.WOOD_FENCE
        drawLine(canvas, 0f, fenceY + fenceH * 0.26f, w, fenceY + fenceH * 0.26f, fenceCol, ow * 1.1f)
        drawLine(canvas, 0f, fenceY + fenceH * 0.68f, w, fenceY + fenceH * 0.68f, fenceCol, ow * 1.1f)
        var fx = 8f
        while (fx < w) {
            drawRR(canvas, fx, fenceY, (w * 0.010f).coerceAtLeast(5f), fenceH, 2f, fenceCol, BanglaFolkStyle.OUTLINE, ow * 0.55f)
            fx += (w * 0.042f).coerceAtLeast(20f)
        }

        // Layer 3: Flat earthy mud courtyard ground
        val groundCol = BanglaFolkStyle.groundColorFor(tod, isStormBg)
        fillRect(canvas, 0f, horizonY, w, h - horizonY, groundCol)
        drawLine(canvas, 0f, horizonY, w, horizonY, BanglaFolkStyle.OUTLINE, ow)

        // Layer 2b: Corrugated tin-roof bamboo house (left-center)
        val winGlow = night || storm
        drawTinRoofBambooHouse(canvas, w * 0.07f, horizonY + h * 0.02f, w * 0.43f, h * 0.36f, ow, winGlow, tod, isStormBg)

        // Layer 2c: Mango tree + tall coconut palm (right)
        drawMangoTree(canvas, w * 0.80f, horizonY + h * 0.02f, h * 0.46f, ow, tod, isStormBg, if (storm) t * 2.2f else t, if (storm) 14f else 0f)
        drawCoconutPalm(canvas, w * 0.92f, horizonY + h * 0.03f, h * 0.52f, ow, tod, isStormBg, if (storm) t * 2.2f else t, if (storm) 16f else 0f)

        // Subtle warm window spill on ground at night/storm
        if (winGlow) {
            drawEll(canvas, w * 0.20f, horizonY + h * 0.035f, w * 0.08f, h * 0.025f, withAlpha(BanglaFolkStyle.LANTERN_GLOW, 0.20f))
        }
    }

    private fun drawTinRoofBambooHouse(
        canvas: Canvas,
        x: Float,
        groundY: Float,
        w: Float,
        h: Float,
        ow: Float,
        warmWindowGlow: Boolean,
        tod: TimeOfDay,
        isStorm: Boolean
    ) {
        val dim = if (tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN || isStorm) -0.18f else 0f
        val wallCol = RenderPrimitives.shadeColor(BanglaFolkStyle.BAMBOO_WALL, dim)
        val roofCol = RenderPrimitives.shadeColor(BanglaFolkStyle.TIN_ROOF, dim)
        val roofDark = RenderPrimitives.shadeColor(BanglaFolkStyle.TIN_ROOF_DARK, dim)
        val wallTop = groundY - h * 0.64f

        // Plinth foundation
        drawRR(canvas, x - w * 0.03f, groundY - h * 0.08f, w * 1.06f, h * 0.08f, 3f, RenderPrimitives.shadeColor(BanglaFolkStyle.GROUND_DAY, dim - 0.12f), BanglaFolkStyle.OUTLINE, ow)

        // Bamboo-slat vertical wall
        drawRR(canvas, x, wallTop, w, h * 0.56f, 2f, wallCol, BanglaFolkStyle.OUTLINE, ow)
        var sx = x + w * 0.08f
        while (sx < x + w - 8f) {
            drawLine(canvas, sx, wallTop + 2f, sx, groundY - h * 0.08f, withAlpha(BanglaFolkStyle.OUTLINE_SOFT, 0.35f), ow * 0.4f)
            sx += w * 0.08f
        }

        // Slanted corrugated tin roof
        val roofPts = floatArrayOf(
            x - w * 0.09f, wallTop + h * 0.04f,
            x + w * 0.06f, groundY - h,
            x + w * 0.94f, groundY - h,
            x + w * 1.09f, wallTop + h * 0.04f
        )
        drawPoly(canvas, roofPts, roofCol, BanglaFolkStyle.OUTLINE, ow)
        // Corrugated vertical ribs
        for (i in 1..9) {
            val f = i / 10f
            val tx = x + w * 0.06f + (w * 0.88f) * f
            val bx = x - w * 0.09f + (w * 1.18f) * f
            drawLine(canvas, tx, groundY - h + 2f, bx, wallTop + h * 0.04f - 2f, roofDark, ow * 0.5f)
        }

        // Wooden door
        drawRR(canvas, x + w * 0.44f, groundY - h * 0.48f, w * 0.21f, h * 0.40f, 3f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow)
        drawCirc(canvas, x + w * 0.61f, groundY - h * 0.27f, ow * 1.2f, BanglaFolkStyle.SAREE_GOLD_TRIM)

        // Barred square windows
        val winCol = if (warmWindowGlow) BanglaFolkStyle.LANTERN_GLOW else BanglaFolkStyle.SKY_DAY_TOP
        for (wxFrac in listOf(0.13f, 0.72f)) {
            val wx = x + w * wxFrac
            val wy = wallTop + h * 0.14f
            val ww = w * 0.17f
            val wh = h * 0.21f
            drawRR(canvas, wx, wy, ww, wh, 2f, winCol, BanglaFolkStyle.OUTLINE, ow)
            drawLine(canvas, wx + ww * 0.5f, wy, wx + ww * 0.5f, wy + wh, BanglaFolkStyle.OUTLINE, ow * 0.65f)
            drawLine(canvas, wx, wy + wh * 0.5f, wx + ww, wy + wh * 0.5f, BanglaFolkStyle.OUTLINE, ow * 0.65f)
        }
    }

    private fun drawMangoTree(
        canvas: Canvas,
        x: Float,
        groundY: Float,
        h: Float,
        ow: Float,
        tod: TimeOfDay,
        isStorm: Boolean,
        t: Float,
        windBend: Float
    ) {
        val dim = if (tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN || isStorm) -0.22f else 0f
        val sway = windBend + sin(t * 1.4f) * 3.5f
        val trunkCol = RenderPrimitives.shadeColor(BanglaFolkStyle.TREE_TRUNK, dim)
        val leafCol = RenderPrimitives.shadeColor(BanglaFolkStyle.TREE_CANOPY, dim)

        val trunk = Path().apply {
            moveTo(x - h * 0.045f, groundY)
            quadTo(x - h * 0.03f, groundY - h * 0.28f, x + sway * 0.4f - h * 0.025f, groundY - h * 0.50f)
            lineTo(x + sway * 0.4f + h * 0.025f, groundY - h * 0.50f)
            quadTo(x + h * 0.03f, groundY - h * 0.28f, x + h * 0.045f, groundY)
            close()
        }
        fillPaint.color = trunkCol
        canvas.drawPath(trunk, fillPaint)
        strokePaint.color = BanglaFolkStyle.OUTLINE
        strokePaint.strokeWidth = ow
        canvas.drawPath(trunk, strokePaint)

        val cx = x + sway
        val cy = groundY - h * 0.68f
        val r = h * 0.23f
        drawCirc(canvas, cx - r * 0.68f, cy + r * 0.22f, r * 0.68f, leafCol, BanglaFolkStyle.OUTLINE, ow)
        drawCirc(canvas, cx + r * 0.68f, cy + r * 0.22f, r * 0.68f, leafCol, BanglaFolkStyle.OUTLINE, ow)
        drawCirc(canvas, cx, cy - r * 0.14f, r * 0.88f, leafCol, BanglaFolkStyle.OUTLINE, ow)

        // Flat yellow-orange mangoes
        val mangoCol = RenderPrimitives.shadeColor(BanglaFolkStyle.MANGO_YELLOW, dim * 0.6f)
        drawEll(canvas, cx - r * 0.45f, cy + r * 0.16f, 5.5f, 7f, mangoCol, BanglaFolkStyle.OUTLINE, ow * 0.55f)
        drawEll(canvas, cx + r * 0.34f, cy - r * 0.08f, 5.5f, 7f, mangoCol, BanglaFolkStyle.OUTLINE, ow * 0.55f)
        drawEll(canvas, cx - r * 0.05f, cy + r * 0.34f, 5.5f, 7f, mangoCol, BanglaFolkStyle.OUTLINE, ow * 0.55f)
    }

    private fun drawCoconutPalm(
        canvas: Canvas,
        x: Float,
        groundY: Float,
        h: Float,
        ow: Float,
        tod: TimeOfDay,
        isStorm: Boolean,
        t: Float,
        windBend: Float
    ) {
        val dim = if (tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN || isStorm) -0.22f else 0f
        val topX = x - h * 0.06f + windBend + sin(t * 1.5f) * 4.5f
        val topY = groundY - h
        val trunkCol = RenderPrimitives.shadeColor(BanglaFolkStyle.TREE_TRUNK, dim)
        val leafCol = RenderPrimitives.shadeColor(BanglaFolkStyle.GRASS_DARK, dim * 0.7f)
        drawLine(canvas, x, groundY, topX, topY, trunkCol, (h * 0.045f).coerceAtLeast(8f))
        drawLine(canvas, x - h * 0.02f, groundY, topX - h * 0.015f, topY, BanglaFolkStyle.OUTLINE, ow * 0.7f)
        for (a in 0..4) {
            val ang = -155f + a * 38f + sin(t * 1.8f + a) * 4f
            drawEll(
                canvas,
                topX + cos(ang * PI / 180.0).toFloat() * h * 0.14f,
                topY + sin(ang * PI / 180.0).toFloat() * h * 0.09f,
                h * 0.15f, h * 0.032f,
                leafCol, BanglaFolkStyle.OUTLINE, ow * 0.65f, ang
            )
        }
    }

    private fun drawRiverGhat(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        ow: Float,
        tod: TimeOfDay,
        t: Float
    ) {
        val riverTop = h * 0.46f
        val riverBot = h * 0.70f
        drawSky(canvas, w, h, riverTop + 4f, tod, tod == TimeOfDay.RAIN, t)

        // Far green bank + small hut + palms
        val bankCol = BanglaFolkStyle.grassColorFor(tod, tod == TimeOfDay.RAIN)
        fillRect(canvas, 0f, riverTop - h * 0.045f, w, h * 0.055f, bankCol)
        drawTinRoofBambooHouse(canvas, w * 0.58f, riverTop - h * 0.02f, w * 0.18f, h * 0.16f, ow * 0.85f, tod == TimeOfDay.NIGHT, tod, tod == TimeOfDay.RAIN)
        drawCoconutPalm(canvas, w * 0.22f, riverTop - h * 0.02f, h * 0.24f, ow * 0.75f, tod, tod == TimeOfDay.RAIN, t, 0f)
        drawCoconutPalm(canvas, w * 0.84f, riverTop - h * 0.02f, h * 0.26f, ow * 0.75f, tod, tod == TimeOfDay.RAIN, t + 1f, 0f)

        // Calm horizontal flat river
        val riverCol = BanglaFolkStyle.riverColorFor(tod, tod == TimeOfDay.RAIN)
        fillRect(canvas, 0f, riverTop, w, riverBot - riverTop, riverCol)
        drawLine(canvas, 0f, riverTop, w, riverTop, BanglaFolkStyle.OUTLINE, ow * 0.85f)
        for (i in 0..7) {
            val rx = ((w * i / 7f + t * 14f) % (w + 90f)) - 45f
            val ry = riverTop + (i % 3 + 0.5f) * (riverBot - riverTop) * 0.28f
            drawLine(canvas, rx, ry, rx + w * 0.06f, ry, withAlpha(Color.WHITE, 0.35f), ow * 0.7f)
        }

        // Gently crossing wooden country boat (dingi nauka)
        val bx = ((t * w * 0.045f) % (w * 1.25f)) - w * 0.12f
        val by = riverTop + (riverBot - riverTop) * 0.56f + sin(t * 2.1f) * 3f
        drawWoodenBoat(canvas, bx, by, min(w, h) * 0.28f, ow)

        // Warm sandy mud foreground strip
        fillRect(canvas, 0f, riverBot, w, h - riverBot, BanglaFolkStyle.groundColorFor(tod, tod == TimeOfDay.RAIN))
        drawLine(canvas, 0f, riverBot, w, riverBot, BanglaFolkStyle.OUTLINE, ow)

        // Stepped stone/brick ghat stairs (left & right)
        val stepCol = BanglaFolkStyle.GHAT_STONE
        for (s in 0..3) {
            val sy = riverBot - h * 0.03f * s
            drawRR(canvas, 0f, sy, w * (0.20f - s * 0.03f), h * 0.032f, 2f, stepCol, BanglaFolkStyle.OUTLINE, ow * 0.8f)
            val rw = w * (0.20f - s * 0.03f)
            drawRR(canvas, w - rw, sy, rw, h * 0.032f, 2f, stepCol, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        }
        @Suppress("UNUSED_VARIABLE") val unusedH = horizonY
    }

    private fun drawInteriorRoom(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        ow: Float,
        wallColor: Int,
        isSadBlue: Boolean,
        tod: TimeOfDay,
        t: Float
    ) {
        val floorY = h * 0.71f
        fillRect(canvas, 0f, 0f, w, floorY, wallColor)
        // Subtle vertical bamboo/wood plank seams
        var wx = w * 0.10f
        while (wx < w) {
            drawLine(canvas, wx, 0f, wx, floorY, withAlpha(BanglaFolkStyle.OUTLINE, 0.14f), ow * 0.5f)
            wx += w * 0.10f
        }

        // Wooden plank floor
        fillRect(canvas, 0f, floorY, w, h - floorY, BanglaFolkStyle.FLOOR_WOOD)
        drawLine(canvas, 0f, floorY, w, floorY, BanglaFolkStyle.OUTLINE, ow)
        var fy = floorY + h * 0.09f
        while (fy < h) {
            drawLine(canvas, 0f, fy, w, fy, BanglaFolkStyle.FLOOR_WOOD_SEAM, ow * 0.65f)
            fy += h * 0.09f
        }

        // Closed wooden door (left)
        val dx = w * 0.08f
        val dw = w * 0.17f
        val dy = h * 0.24f
        drawRR(canvas, dx, dy, dw, floorY - dy, 3f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow)
        if (isSadBlue) {
            // Brass padlock
            drawRR(canvas, dx + dw * 0.72f, dy + (floorY - dy) * 0.52f, 16f, 18f, 3f, BanglaFolkStyle.SAREE_GOLD_TRIM, BanglaFolkStyle.OUTLINE, ow * 0.6f)
        } else {
            drawCirc(canvas, dx + dw * 0.80f, dy + (floorY - dy) * 0.54f, ow * 1.2f, BanglaFolkStyle.SAREE_GOLD_TRIM)
        }

        // Open barred window (right) showing night moon or bright day sky
        val winX = w * 0.66f
        val winY = h * 0.18f
        val winW = w * 0.22f
        val winH = h * 0.27f
        val nightWin = isSadBlue || tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN
        drawRR(canvas, winX, winY, winW, winH, 3f, if (nightWin) BanglaFolkStyle.SKY_NIGHT_TOP else BanglaFolkStyle.SKY_DAY_TOP, BanglaFolkStyle.OUTLINE, ow)
        if (nightWin) {
            drawCirc(canvas, winX + winW * 0.68f, winY + winH * 0.32f, min(winW, winH) * 0.18f, Color.rgb(252, 245, 200))
            drawCirc(canvas, winX + winW * 0.75f, winY + winH * 0.28f, min(winW, winH) * 0.15f, BanglaFolkStyle.SKY_NIGHT_TOP)
        }
        for (i in 1..2) {
            drawLine(canvas, winX + winW * i / 3f, winY, winX + winW * i / 3f, winY + winH, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        }
        drawLine(canvas, winX, winY + winH * 0.5f, winX + winW, winY + winH * 0.5f, BanglaFolkStyle.OUTLINE, ow * 0.8f)

        // Small wooden wall shelf with tiny ceramic jars
        if (!isSadBlue) {
            val sx = w * 0.34f
            val sy = h * 0.32f
            drawRR(canvas, sx, sy, w * 0.22f, h * 0.022f, 2f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow * 0.8f)
            for (j in 0..2) {
                drawRR(canvas, sx + w * (0.03f + j * 0.065f), sy - h * 0.065f, w * 0.042f, h * 0.065f, 6f, if (j == 1) BanglaFolkStyle.KALASH_CLAY else BanglaFolkStyle.SAREE_GOLD_TRIM, BanglaFolkStyle.OUTLINE, ow * 0.7f)
            }
        } else {
            // Single hanging bare dim bulb cord
            drawLine(canvas, w * 0.50f, 0f, w * 0.50f, h * 0.19f, BanglaFolkStyle.OUTLINE, ow * 0.8f)
            drawCirc(canvas, w * 0.50f, h * 0.20f, min(w, h) * 0.022f, BanglaFolkStyle.LANTERN_GLOW, BanglaFolkStyle.OUTLINE, ow * 0.7f)
            drawLanternGlow(canvas, w * 0.50f, h * 0.20f, min(w, h) * 0.22f, t)
        }

        // Subtle warm hurricane lantern glow when night inside warm room
        if (!isSadBlue && (tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN)) {
            drawHurricaneLantern(canvas, w * 0.52f, floorY, min(w, h) * 0.11f, ow, t, withGlow = true)
        }
        @Suppress("UNUSED_VARIABLE") val unused = horizonY
    }

    private fun drawTeaStall(canvas: Canvas, w: Float, h: Float, horizonY: Float, ow: Float, tod: TimeOfDay, t: Float) {
        drawSky(canvas, w, h, horizonY, tod, tod == TimeOfDay.RAIN, t)
        fillRect(canvas, 0f, horizonY - h * 0.06f, w, h * 0.08f, BanglaFolkStyle.riverColorFor(tod))
        fillRect(canvas, 0f, horizonY, w, h - horizonY, BanglaFolkStyle.groundColorFor(tod))
        drawLine(canvas, 0f, horizonY, w, horizonY, BanglaFolkStyle.OUTLINE, ow)

        val sx = w * 0.14f
        val sw = w * 0.72f
        val sy = h * 0.24f
        val sh = horizonY - sy
        drawRR(canvas, sx, sy, sw, sh, 3f, BanglaFolkStyle.BAMBOO_WALL, BanglaFolkStyle.OUTLINE, ow)
        // Slanted corrugated tin roof
        drawPoly(canvas, floatArrayOf(sx - w * 0.06f, sy + h * 0.05f, sx + w * 0.02f, sy - h * 0.08f, sx + sw - w * 0.02f, sy - h * 0.08f, sx + sw + w * 0.06f, sy + h * 0.05f), BanglaFolkStyle.TIN_ROOF, BanglaFolkStyle.OUTLINE, ow)
        // Signboard blank frame
        drawRR(canvas, w * 0.30f, sy + h * 0.07f, w * 0.40f, h * 0.09f, 4f, Color.rgb(0xFF, 0xFA, 0xEE), BanglaFolkStyle.OUTLINE, ow)
        drawTextAligned(canvas, "চা দোকান", w * 0.50f, sy + h * 0.132f, min(w, h) * 0.036f, BanglaFolkStyle.OUTLINE, customTypeface = RenderPrimitives.getBanglaDocumentTypeface(true))
        // Serving counter & colorful glass jars
        for (j in 0..4) {
            val jx = sx + sw * (0.14f + j * 0.16f)
            val jc = listOf(BanglaFolkStyle.MANGO_YELLOW, BanglaFolkStyle.GAMCHA_RED, BanglaFolkStyle.GRASS_DAY, BanglaFolkStyle.RIVER_BLUE, BanglaFolkStyle.SAREE_GOLD_TRIM)[j]
            drawRR(canvas, jx, horizonY - h * 0.19f, sw * 0.07f, h * 0.08f, 5f, jc, BanglaFolkStyle.OUTLINE, ow * 0.7f)
        }
        drawRR(canvas, sx, horizonY - h * 0.11f, sw, h * 0.11f, 3f, BanglaFolkStyle.FLOOR_WOOD, BanglaFolkStyle.OUTLINE, ow)
    }

    private fun drawStageHall(canvas: Canvas, w: Float, h: Float, horizonY: Float, ow: Float, t: Float) {
        fillRect(canvas, 0f, 0f, w, h, Color.rgb(0x3D, 0x33, 0x4A))
        val stageY = h * 0.66f
        fillRect(canvas, 0f, stageY, w, h - stageY, BanglaFolkStyle.FLOOR_WOOD)
        drawLine(canvas, 0f, stageY, w, stageY, BanglaFolkStyle.OUTLINE, ow)

        // Blank cream banner centered above stage
        drawRR(canvas, w * 0.24f, h * 0.16f, w * 0.52f, h * 0.12f, 6f, BanglaFolkStyle.ENVELOPE_CREAM, BanglaFolkStyle.OUTLINE, ow)

        // Festive flat triangular bunting flags
        val flagCols = listOf(BanglaFolkStyle.GAMCHA_RED, BanglaFolkStyle.MANGO_YELLOW, BanglaFolkStyle.RIVER_BLUE, BanglaFolkStyle.GRASS_DAY)
        val count = 10
        val fw = w / count
        for (i in 0 until count) {
            val fx = i * fw
            val sway = sin(t * 2.5f + i * 0.7f) * 3f
            drawPoly(canvas, floatArrayOf(fx, h * 0.05f, fx + fw, h * 0.05f, fx + fw * 0.5f + sway, h * 0.13f), flagCols[i % flagCols.size], BanglaFolkStyle.OUTLINE, ow * 0.65f)
        }

        // Red draped curtains left & right
        drawPoly(canvas, floatArrayOf(0f, 0f, w * 0.16f, 0f, w * 0.09f, stageY, 0f, stageY), BanglaFolkStyle.GAMCHA_RED, BanglaFolkStyle.OUTLINE, ow)
        drawPoly(canvas, floatArrayOf(w, 0f, w * 0.84f, 0f, w * 0.91f, stageY, w, stageY), BanglaFolkStyle.GAMCHA_RED, BanglaFolkStyle.OUTLINE, ow)
        @Suppress("UNUSED_VARIABLE") val unused = horizonY
    }

    fun drawWoodDeskTopDown(canvas: Canvas, w: Float, h: Float, ow: Float) {
        val groundY = h * 0.72f
        // Warm study wall backdrop (replaces plain blank brown planks)
        drawGradientRect(canvas, 0f, 0f, w, groundY, Color.rgb(58, 44, 34), Color.rgb(92, 68, 48))
        // Vertical timber wall paneling
        var px = w * 0.12f
        while (px < w) {
            drawLine(canvas, px, 0f, px, groundY, Color.argb(46, 28, 18, 12), 2.2f)
            px += w * 0.12f
        }
        // Dark wainscoting strip
        drawRR(canvas, 0f, groundY - h * 0.18f, w, h * 0.18f, 0f, Color.rgb(62, 42, 28), BanglaFolkStyle.OUTLINE, ow * 0.6f)

        // Inset arched night study window with soft moon & curtains
        val wx = w * 0.15f
        val wy = h * 0.17f
        val ww = w * 0.26f
        val wh = h * 0.22f
        drawRR(canvas, wx - 6f, wy - 6f, ww + 12f, wh + 12f, 8f, Color.rgb(74, 48, 30), BanglaFolkStyle.OUTLINE, ow * 0.75f)
        drawGradientRect(canvas, wx, wy, wx + ww, wy + wh, Color.rgb(16, 26, 56), Color.rgb(34, 52, 92))
        drawCirc(canvas, wx + ww * 0.70f, wy + wh * 0.28f, min(ww, wh) * 0.16f, Color.rgb(254, 249, 195))
        drawCirc(canvas, wx + ww * 0.70f + min(ww, wh) * 0.06f, wy + wh * 0.26f, min(ww, wh) * 0.14f, Color.rgb(18, 30, 62))
        drawLine(canvas, wx + ww * 0.5f, wy, wx + ww * 0.5f, wy + wh, Color.rgb(74, 48, 30), 3.5f)
        drawLine(canvas, wx, wy + wh * 0.5f, wx + ww, wy + wh * 0.5f, Color.rgb(74, 48, 30), 3.5f)

        // Wall bookshelf on right side
        val sx = w * 0.56f
        val sy = h * 0.20f
        val sw = w * 0.30f
        val sh = h * 0.26f
        drawRR(canvas, sx, sy, sw, sh, 5f, Color.rgb(68, 44, 26), BanglaFolkStyle.OUTLINE, ow * 0.7f)
        for (r in 0..1) {
            val ry = sy + (r + 1) * (sh * 0.48f)
            drawLine(canvas, sx + 4f, ry, sx + sw - 4f, ry, BanglaFolkStyle.OUTLINE, 2.5f)
            for (b in 0..4) {
                val col = listOf(Color.rgb(148, 56, 44), Color.rgb(42, 76, 114), Color.rgb(52, 108, 72), Color.rgb(172, 128, 48))[b % 4]
                drawRR(canvas, sx + 10f + b * (sw * 0.17f), ry - sh * 0.36f, sw * 0.12f, sh * 0.34f, 2f, col, BanglaFolkStyle.OUTLINE, 1.4f)
            }
        }

        // Foreground rich wooden desk floor/table plane with fine plank grain & open ledger
        drawGradientRect(canvas, 0f, groundY, w, h, BanglaFolkStyle.FLOOR_WOOD, Color.rgb(92, 62, 36))
        drawLine(canvas, 0f, groundY, w, groundY, BanglaFolkStyle.OUTLINE, ow)
        var y = groundY + h * 0.06f
        while (y < h) {
            drawLine(canvas, 0f, y, w, y, withAlpha(BanglaFolkStyle.FLOOR_WOOD_SEAM, 0.55f), 2.2f)
            y += h * 0.065f
        }
        // Soft radial warm desk lamp glow (zero hard circular edge)
        val glowCx = w * 0.50f
        val glowCy = h * 0.44f
        val glowR = min(w, h) * 0.42f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                glowCx, glowCy, glowR,
                intArrayOf(Color.argb(46, 253, 224, 138), Color.argb(18, 253, 224, 138), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(glowCx, glowCy, glowR, glowPaint)
    }

    /**
     * Draws isolated Asset-Pack props requested in `scene.props`.
     */
    fun drawSceneProps(canvas: Canvas, w: Float, h: Float, groundY: Float, props: List<String>, t: Float) {
        if (props.isEmpty()) return
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        val unit = min(w, h)
        props.take(4).forEachIndexed { idx, raw ->
            val key = raw.trim().lowercase()
            val px = w * (listOf(0.14f, 0.86f, 0.24f, 0.76f).getOrElse(idx) { 0.5f })
            when {
                "kalash" in key || "pot" in key || "কলসি" in raw -> drawClayKalash(canvas, px, groundY, unit * 0.11f, ow)
                "lantern" in key || "lamp" in key || "লণ্ঠন" in raw -> drawHurricaneLantern(canvas, px, groundY, unit * 0.12f, ow, t, withGlow = true)
                "trunk" in key || "box" in key || "ট্রাঙ্ক" in raw -> drawTinTrunk(canvas, px, groundY, unit * 0.16f, ow)
                "boat" in key || "nauka" in key || "নৌকা" in raw -> drawWoodenBoat(canvas, px, groundY - unit * 0.02f, unit * 0.26f, ow)
                "mat" in key || "pati" in key || "পাটি" in raw -> drawFloorMatPati(canvas, w * 0.5f, groundY + unit * 0.02f, unit * 0.42f, unit * 0.06f, ow)
                "table" in key || "chowki" in key || "চৌকি" in raw -> drawLowWoodenTable(canvas, px, groundY, unit * 0.22f, ow)
                "bag" in key || "ব্যাগ" in raw -> drawTravelBag(canvas, px, groundY, unit * 0.12f, ow)
                "bed" in key || "khat" in key || "খাট" in raw -> drawWoodenBedCot(canvas, w * 0.72f, groundY, unit * 0.34f, ow)
                "envelope" in key || "letter" in key || "চিঠি" in raw || "খাম" in raw -> drawEnvelopeProp(canvas, px, groundY - unit * 0.05f, unit * 0.11f, ow)
            }
        }
    }

    fun drawClayKalash(canvas: Canvas, cx: Float, groundY: Float, sz: Float, ow: Float) {
        drawEll(canvas, cx, groundY - sz * 0.42f, sz * 0.42f, sz * 0.42f, BanglaFolkStyle.KALASH_CLAY, BanglaFolkStyle.OUTLINE, ow)
        drawRR(canvas, cx - sz * 0.18f, groundY - sz * 0.94f, sz * 0.36f, sz * 0.22f, 4f, BanglaFolkStyle.KALASH_CLAY, BanglaFolkStyle.OUTLINE, ow)
        drawEll(canvas, cx, groundY - sz * 0.96f, sz * 0.25f, sz * 0.07f, BanglaFolkStyle.KALASH_CLAY, BanglaFolkStyle.OUTLINE, ow)
    }

    fun drawHurricaneLantern(canvas: Canvas, cx: Float, groundY: Float, sz: Float, ow: Float, t: Float, withGlow: Boolean) {
        val flameY = groundY - sz * 0.46f
        if (withGlow) drawLanternGlow(canvas, cx, flameY, sz * 1.95f, t)
        drawRR(canvas, cx - sz * 0.28f, groundY - sz * 0.20f, sz * 0.56f, sz * 0.20f, 6f, BanglaFolkStyle.TIN_ROOF_DARK, BanglaFolkStyle.OUTLINE, ow)
        drawRR(canvas, cx - sz * 0.22f, groundY - sz * 0.72f, sz * 0.44f, sz * 0.52f, 10f, withAlpha(BanglaFolkStyle.LANTERN_GLOW, 0.52f), BanglaFolkStyle.OUTLINE, ow)
        drawEll(canvas, cx, flameY, sz * 0.09f, sz * 0.15f, BanglaFolkStyle.LANTERN_GLOW)
        drawRR(canvas, cx - sz * 0.26f, groundY - sz * 0.84f, sz * 0.52f, sz * 0.12f, 4f, BanglaFolkStyle.TIN_ROOF_DARK, BanglaFolkStyle.OUTLINE, ow)
    }

    fun drawLanternGlow(canvas: Canvas, cx: Float, cy: Float, radius: Float, t: Float) {
        val pulse = 0.25f + (0.42f - 0.25f) * (0.5f + 0.5f * sin(t * (2f * PI.toFloat() / 3.2f)))
        fillPaint.shader = RadialGradient(
            cx, cy, radius.coerceAtLeast(10f),
            intArrayOf(withAlpha(BanglaFolkStyle.LANTERN_GLOW, pulse), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, fillPaint)
        fillPaint.shader = null
    }

    fun drawTinTrunk(canvas: Canvas, cx: Float, groundY: Float, w: Float, ow: Float) {
        val h = w * 0.56f
        drawRR(canvas, cx - w * 0.5f, groundY - h, w, h, 4f, BanglaFolkStyle.TRUNK_SLATE_BLUE, BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx - w * 0.5f, groundY - h * 0.72f, cx + w * 0.5f, groundY - h * 0.72f, BanglaFolkStyle.OUTLINE, ow * 0.75f)
        drawRR(canvas, cx - w * 0.08f, groundY - h * 0.80f, w * 0.16f, h * 0.18f, 2f, BanglaFolkStyle.SAREE_GOLD_TRIM, BanglaFolkStyle.OUTLINE, ow * 0.65f)
        drawCirc(canvas, cx, groundY - h * 0.36f, w * 0.08f, BanglaFolkStyle.GAMCHA_RED)
    }

    fun drawWoodenBoat(canvas: Canvas, cx: Float, cy: Float, w: Float, ow: Float) {
        val pts = floatArrayOf(
            cx - w * 0.52f, cy - w * 0.08f,
            cx + w * 0.52f, cy - w * 0.08f,
            cx + w * 0.32f, cy + w * 0.11f,
            cx - w * 0.32f, cy + w * 0.11f
        )
        drawPoly(canvas, pts, BanglaFolkStyle.BOAT_WOOD, BanglaFolkStyle.OUTLINE, ow)
        drawRR(canvas, cx - w * 0.19f, cy - w * 0.21f, w * 0.38f, w * 0.13f, 8f, BanglaFolkStyle.BAMBOO_WALL, BanglaFolkStyle.OUTLINE, ow * 0.8f)
    }

    fun drawFloorMatPati(canvas: Canvas, cx: Float, groundY: Float, w: Float, h: Float, ow: Float) {
        drawRR(canvas, cx - w * 0.5f, groundY - h * 0.5f, w, h, 3f, BanglaFolkStyle.MAT_STRAW, BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx - w * 0.48f, groundY - h * 0.12f, cx + w * 0.48f, groundY - h * 0.12f, BanglaFolkStyle.WOOD_FENCE, ow * 0.5f)
        drawLine(canvas, cx - w * 0.48f, groundY + h * 0.18f, cx + w * 0.48f, groundY + h * 0.18f, BanglaFolkStyle.WOOD_FENCE, ow * 0.5f)
    }

    fun drawLowWoodenTable(canvas: Canvas, cx: Float, groundY: Float, w: Float, ow: Float) {
        val topY = groundY - w * 0.36f
        drawRR(canvas, cx - w * 0.44f, topY + w * 0.08f, w * 0.08f, w * 0.28f, 2f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow * 0.75f)
        drawRR(canvas, cx + w * 0.36f, topY + w * 0.08f, w * 0.08f, w * 0.28f, 2f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow * 0.75f)
        drawRR(canvas, cx - w * 0.50f, topY, w, w * 0.12f, 3f, BanglaFolkStyle.FLOOR_WOOD, BanglaFolkStyle.OUTLINE, ow)
    }

    fun drawTravelBag(canvas: Canvas, cx: Float, groundY: Float, sz: Float, ow: Float) {
        drawRR(canvas, cx - sz * 0.5f, groundY - sz * 0.62f, sz, sz * 0.62f, 8f, Color.rgb(0x49, 0x5B, 0x70), BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx - sz * 0.22f, groundY - sz * 0.62f, cx - sz * 0.14f, groundY - sz * 0.80f, BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx + sz * 0.22f, groundY - sz * 0.62f, cx + sz * 0.14f, groundY - sz * 0.80f, BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx - sz * 0.14f, groundY - sz * 0.80f, cx + sz * 0.14f, groundY - sz * 0.80f, BanglaFolkStyle.OUTLINE, ow)
    }

    fun drawWoodenBedCot(canvas: Canvas, cx: Float, groundY: Float, w: Float, ow: Float) {
        val h = w * 0.34f
        drawRR(canvas, cx - w * 0.48f, groundY - h * 0.62f, w * 0.96f, h * 0.36f, 6f, Color.rgb(0x6D, 0x7E, 0xA8), BanglaFolkStyle.OUTLINE, ow)
        drawRR(canvas, cx - w * 0.46f, groundY - h * 0.92f, w * 0.22f, h * 0.30f, 8f, Color.WHITE, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        drawRR(canvas, cx - w * 0.50f, groundY - h * 0.28f, w * 0.06f, h * 0.28f, 2f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow)
        drawRR(canvas, cx + w * 0.44f, groundY - h * 0.28f, w * 0.06f, h * 0.28f, 2f, BanglaFolkStyle.FLOOR_WOOD_SEAM, BanglaFolkStyle.OUTLINE, ow)
    }

    fun drawEnvelopeProp(canvas: Canvas, cx: Float, cy: Float, w: Float, ow: Float) {
        val h = w * 0.66f
        drawRR(canvas, cx - w * 0.5f, cy - h * 0.5f, w, h, 3f, BanglaFolkStyle.ENVELOPE_CREAM, BanglaFolkStyle.OUTLINE, ow)
        drawLine(canvas, cx - w * 0.5f, cy - h * 0.5f, cx, cy + h * 0.08f, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        drawLine(canvas, cx + w * 0.5f, cy - h * 0.5f, cx, cy + h * 0.08f, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        drawCirc(canvas, cx, cy + h * 0.08f, w * 0.08f, BanglaFolkStyle.HIGHLIGHT_RED, BanglaFolkStyle.OUTLINE, ow * 0.6f)
    }

    /**
     * 3-layer diagonal monsoon rain streaks (56 crisp lines) + optional rising translucent flood wave band.
     */
    fun drawStormRainAndFlood(canvas: Canvas, w: Float, h: Float, t: Float, showFlood: Boolean = false) {
        for (layer in 0..2) {
            val alpha = when (layer) {
                0 -> 68
                1 -> 96
                else -> 122
            }
            val speedY = 520f + layer * 145f
            val speedX = 140f + layer * 42f
            val strokeW = 1.4f + layer * 0.4f
            strokePaint.color = Color.argb(alpha, 215, 236, 250)
            strokePaint.strokeWidth = strokeW
            for (i in 0..18) {
                val x = ((i * 97f + layer * 41f + (w - ((t * speedX) % (w + 120f)))) % (w + 120f)) - 60f
                val y = ((i * 149f + layer * 53f + t * speedY) % (h + 120f)) - 60f
                canvas.drawLine(x, y, x - 9f - layer * 2f, y + 24f + layer * 5f, strokePaint)
            }
        }
        if (showFlood) {
            val waveTop = h * 0.80f + sin(t * 1.4f) * 6f
            val floodPath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, waveTop)
                quadTo(w * 0.25f, waveTop - 14f + sin(t * 2.2f) * 6f, w * 0.50f, waveTop)
                quadTo(w * 0.75f, waveTop + 14f - sin(t * 2.2f) * 6f, w, waveTop - 4f)
                lineTo(w, h)
                close()
            }
            fillPaint.color = Color.argb(128, 0x34, 0x59, 0x73)
            canvas.drawPath(floodPath, fillPaint)
            strokePaint.color = Color.argb(165, 215, 236, 250)
            strokePaint.strokeWidth = 2.5f
            canvas.drawPath(floodPath, strokePaint)
        }
    }
}
