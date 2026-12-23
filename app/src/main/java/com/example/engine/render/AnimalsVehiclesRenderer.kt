package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawPoly
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.outlineColor
import com.example.engine.render.RenderPrimitives.shadeColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders animated Animals (cow, goat, cat, dog, rabbit, tiger, lion, elephant, monkey, horse,
 * chicken, duck, owl, sparrow, pigeon, peacock, parrot, heron, crow, fish, butterfly, cockroach)
 * and Vehicles (bicycle, rickshaw, bus, truck, car, boat, train, ambulance).
 */
internal object AnimalsVehiclesRenderer {

    fun drawAnimals(canvas: Canvas, w: Float, groundY: Float, unit: Float, animals: List<String>, t: Float) {
        animals.forEachIndexed { idx, raw ->
            val key = raw.trim().lowercase()
            val x = w * (if (idx % 2 == 0) 0.17f else 0.83f)
            val y = groundY + unit * 0.025f
            when {
                "cow" in key || "calf" in key -> drawQuad(canvas, x, y, unit * 0.13f, Color.rgb(248, 250, 252), spotted = true, hasHorns = true, t = t)
                "goat" in key -> drawQuad(canvas, x, y, unit * 0.10f, Color.rgb(214, 211, 209), spotted = false, hasHorns = true, t = t)
                "horse" in key -> drawQuad(canvas, x, y, unit * 0.14f, Color.rgb(146, 64, 14), spotted = false, hasHorns = false, t = t)
                "tiger" in key -> drawQuad(canvas, x, y, unit * 0.12f, Color.rgb(249, 115, 22), spotted = true, hasHorns = false, t = t)
                "lion" in key -> drawQuad(canvas, x, y, unit * 0.12f, Color.rgb(234, 179, 8), spotted = false, hasHorns = false, hasMane = true, t = t)
                "cat" in key || "kitten" in key -> drawQuad(canvas, x, y, unit * 0.075f, Color.rgb(251, 146, 60), spotted = false, hasHorns = false, t = t)
                "dog" in key || "puppy" in key -> drawQuad(canvas, x, y, unit * 0.088f, Color.rgb(180, 120, 72), spotted = false, hasHorns = false, t = t)
                "rabbit" in key -> drawQuad(canvas, x, y, unit * 0.072f, Color.WHITE, spotted = false, hasHorns = false, longEars = true, t = t)
                "cockroach" in key -> drawCockroach(canvas, x, y, unit * 0.055f, t)
                "butterfly" in key || "bee" in key -> drawButterfly(canvas, x, groundY - unit * 0.24f, unit * 0.045f, t)
                "fish" in key -> drawFish(canvas, x, groundY - unit * 0.04f, unit * 0.07f, t)
                "chicken" in key || "hen" in key || "rooster" in key -> drawBird(canvas, x, y, unit * 0.072f, Color.rgb(245, 158, 11), isGroundPeck = true, t = t)
                "duck" in key -> drawBird(canvas, x, y, unit * 0.078f, Color.WHITE, isGroundPeck = true, t = t)
                "owl" in key -> drawBird(canvas, x, groundY - unit * 0.30f, unit * 0.072f, Color.rgb(146, 64, 14), isGroundPeck = false, t = t)
                "parrot" in key -> drawBird(canvas, x, groundY - unit * 0.28f, unit * 0.072f, Color.rgb(34, 197, 94), isGroundPeck = false, t = t)
                else -> drawBird(canvas, x, groundY - unit * 0.28f, unit * 0.068f, Color.rgb(100, 116, 139), isGroundPeck = false, t = t)
            }
        }
    }

    fun drawVehicles(canvas: Canvas, w: Float, groundY: Float, unit: Float, vehicles: List<String>, t: Float) {
        vehicles.forEachIndexed { idx, raw ->
            val key = raw.trim().lowercase()
            val x = w * (if (idx % 2 == 0) 0.22f else 0.78f)
            when {
                "rickshaw" in key -> drawRickshaw(canvas, x, groundY, unit * 0.22f, t)
                "bicycle" in key || "bike" in key -> drawBicycle(canvas, x, groundY, unit * 0.18f, t)
                "ambulance" in key -> drawVanOrBus(canvas, x, groundY, unit * 0.28f, Color.WHITE, Color.rgb(220, 38, 38), "AMBULANCE", hasBeacon = true, t = t)
                "bus" in key -> drawVanOrBus(canvas, x, groundY, unit * 0.32f, Color.rgb(234, 179, 8), Color.rgb(30, 64, 175), "EXPRESS", hasBeacon = false, t = t)
                "truck" in key -> drawVanOrBus(canvas, x, groundY, unit * 0.30f, Color.rgb(22, 163, 74), Color.rgb(250, 204, 21), "CARGO", hasBeacon = false, t = t)
                "boat" in key -> drawBoat(canvas, x, groundY, unit * 0.22f, t)
                else -> drawCar(canvas, x, groundY, unit * 0.23f, Color.rgb(59, 130, 246), t)
            }
        }
    }

    private fun drawQuad(
        canvas: Canvas,
        cx: Float,
        groundY: Float,
        sz: Float,
        bodyCol: Int,
        spotted: Boolean,
        hasHorns: Boolean,
        hasMane: Boolean = false,
        longEars: Boolean = false,
        t: Float
    ) {
        val bob = abs(sin(t * 4.5f)) * 3f
        val bodyY = groundY - sz * 0.55f - bob
        val legSwing = sin(t * 4.5f) * sz * 0.08f
        // Legs
        drawLine(canvas, cx - sz * 0.32f, bodyY, cx - sz * 0.32f + legSwing, groundY, shadeColor(bodyCol, -0.14f), sz * 0.11f)
        drawLine(canvas, cx + sz * 0.32f, bodyY, cx + sz * 0.32f - legSwing, groundY, shadeColor(bodyCol, -0.14f), sz * 0.11f)
        // Tail wag
        val tailAng = sin(t * 7f) * 14f
        drawLine(canvas, cx - sz * 0.55f, bodyY, cx - sz * 0.72f, bodyY - sz * 0.12f + tailAng * 0.4f, outlineColor, 3f)
        // Body
        drawEll(canvas, cx, bodyY, sz * 0.58f, sz * 0.34f, bodyCol, outlineColor, 2.5f)
        if (spotted) {
            drawCirc(canvas, cx - sz * 0.15f, bodyY - sz * 0.05f, sz * 0.12f, Color.rgb(30, 41, 59))
            drawCirc(canvas, cx + sz * 0.20f, bodyY + sz * 0.06f, sz * 0.10f, Color.rgb(30, 41, 59))
        }
        // Head
        val hx = cx + sz * 0.55f
        val hy = bodyY - sz * 0.22f
        if (hasMane) drawCirc(canvas, hx, hy, sz * 0.32f, Color.rgb(146, 64, 14), outlineColor, 2.2f)
        if (longEars) {
            drawEll(canvas, hx - sz * 0.06f, hy - sz * 0.34f, sz * 0.07f, sz * 0.22f, bodyCol, outlineColor, 2f)
            drawEll(canvas, hx + sz * 0.08f, hy - sz * 0.34f, sz * 0.07f, sz * 0.22f, bodyCol, outlineColor, 2f)
        }
        drawCirc(canvas, hx, hy, sz * 0.24f, bodyCol, outlineColor, 2.4f)
        if (hasHorns) {
            drawLine(canvas, hx - sz * 0.08f, hy - sz * 0.22f, hx - sz * 0.16f, hy - sz * 0.38f, Color.rgb(254, 243, 199), 3.5f)
            drawLine(canvas, hx + sz * 0.08f, hy - sz * 0.22f, hx + sz * 0.16f, hy - sz * 0.38f, Color.rgb(254, 243, 199), 3.5f)
        }
        drawCirc(canvas, hx + sz * 0.09f, hy - sz * 0.04f, 3.2f, outlineColor)
    }

    private fun drawBird(canvas: Canvas, cx: Float, y: Float, sz: Float, col: Int, isGroundPeck: Boolean, t: Float) {
        if (isGroundPeck) {
            val peck = max(0f, sin(t * 5f)) * 14f
            drawEll(canvas, cx, y - sz * 0.42f, sz * 0.42f, sz * 0.28f, col, outlineColor, 2.2f)
            drawLine(canvas, cx - sz * 0.1f, y - sz * 0.18f, cx - sz * 0.1f, y, Color.rgb(217, 119, 6), 3f)
            drawLine(canvas, cx + sz * 0.1f, y - sz * 0.18f, cx + sz * 0.1f, y, Color.rgb(217, 119, 6), 3f)
            val hx = cx + sz * 0.35f + peck * 0.4f
            val hy = y - sz * 0.65f + peck
            drawCirc(canvas, hx, hy, sz * 0.20f, col, outlineColor, 2f)
            drawPoly(canvas, floatArrayOf(hx + sz * 0.18f, hy - 3f, hx + sz * 0.36f, hy, hx + sz * 0.18f, hy + 4f), Color.rgb(245, 158, 11))
        } else {
            val fy = y + sin(t * 4.2f) * 14f
            val flap = sin(t * 14f) * sz * 0.4f
            drawEll(canvas, cx, fy, sz * 0.35f, sz * 0.20f, col, outlineColor, 2f)
            drawPoly(canvas, floatArrayOf(cx - 4f, fy, cx - sz * 0.55f, fy - flap, cx + 6f, fy), shadeColor(col, 0.12f), outlineColor, 1.8f)
            drawCirc(canvas, cx + sz * 0.28f, fy - 4f, sz * 0.14f, col, outlineColor, 1.8f)
        }
    }

    private fun drawFish(canvas: Canvas, cx: Float, y: Float, sz: Float, t: Float) {
        val sx = cx + sin(t * 2f) * 18f
        val sy = y + cos(t * 3.5f) * 6f
        drawEll(canvas, sx, sy, sz * 0.55f, sz * 0.28f, Color.rgb(249, 115, 22), outlineColor, 2f)
        drawPoly(canvas, floatArrayOf(sx - sz * 0.5f, sy, sx - sz * 0.85f, sy - sz * 0.24f, sx - sz * 0.85f, sy + sz * 0.24f), Color.rgb(234, 88, 12), outlineColor, 2f)
        drawCirc(canvas, sx + sz * 0.32f, sy - 3f, 3f, Color.WHITE)
    }

    private fun drawButterfly(canvas: Canvas, cx: Float, y: Float, sz: Float, t: Float) {
        val bx = cx + sin(t * 2.4f) * 28f
        val by = y + cos(t * 4.1f) * 14f
        val flap = abs(sin(t * 14f))
        drawEll(canvas, bx - sz * 0.4f, by - sz * 0.2f, sz * 0.45f * flap.coerceAtLeast(0.3f), sz * 0.55f, Color.rgb(244, 114, 182), outlineColor, 1.6f)
        drawEll(canvas, bx + sz * 0.4f, by - sz * 0.2f, sz * 0.45f * flap.coerceAtLeast(0.3f), sz * 0.55f, Color.rgb(250, 204, 21), outlineColor, 1.6f)
    }

    private fun drawCockroach(canvas: Canvas, cx: Float, y: Float, sz: Float, t: Float) {
        val rx = cx + sin(t * 6f) * 24f
        drawEll(canvas, rx, y - sz * 0.2f, sz * 0.45f, sz * 0.24f, Color.rgb(92, 46, 20), outlineColor, 2f)
        drawLine(canvas, rx + sz * 0.4f, y - sz * 0.25f, rx + sz * 0.7f, y - sz * 0.5f, outlineColor, 1.8f)
        drawLine(canvas, rx + sz * 0.4f, y - sz * 0.15f, rx + sz * 0.7f, y - sz * 0.05f, outlineColor, 1.8f)
    }

    private fun drawBicycle(canvas: Canvas, cx: Float, groundY: Float, w: Float, t: Float) {
        val r = w * 0.24f
        drawWheel(canvas, cx - w * 0.34f, groundY - r, r, t)
        drawWheel(canvas, cx + w * 0.34f, groundY - r, r, t)
        drawLine(canvas, cx - w * 0.34f, groundY - r, cx, groundY - r * 1.4f, Color.rgb(220, 38, 38), 4f)
        drawLine(canvas, cx, groundY - r * 1.4f, cx + w * 0.34f, groundY - r, Color.rgb(220, 38, 38), 4f)
        drawLine(canvas, cx + w * 0.34f, groundY - r, cx + w * 0.24f, groundY - r * 2.1f, outlineColor, 3.5f)
    }

    private fun drawRickshaw(canvas: Canvas, cx: Float, groundY: Float, w: Float, t: Float) {
        val r = w * 0.22f
        drawWheel(canvas, cx - w * 0.34f, groundY - r, r, t)
        drawWheel(canvas, cx + w * 0.34f, groundY - r, r, t)
        // Hood & seat (Bangladeshi Cycle Rickshaw!)
        drawRR(canvas, cx - w * 0.44f, groundY - r * 2.6f, w * 0.48f, r * 1.55f, 12f, Color.rgb(236, 72, 153), outlineColor, 2.5f)
        drawRR(canvas, cx - w * 0.42f, groundY - r * 1.35f, w * 0.44f, r * 0.55f, 6f, Color.rgb(22, 163, 74), outlineColor, 2.2f)
        drawLine(canvas, cx, groundY - r * 1.0f, cx + w * 0.34f, groundY - r, Color.rgb(250, 204, 21), 4f)
    }

    private fun drawCar(canvas: Canvas, cx: Float, groundY: Float, w: Float, col: Int, t: Float) {
        val r = w * 0.14f
        drawRR(canvas, cx - w * 0.48f, groundY - w * 0.26f, w * 0.96f, w * 0.20f, 10f, col, outlineColor, 2.6f)
        drawRR(canvas, cx - w * 0.26f, groundY - w * 0.42f, w * 0.52f, w * 0.18f, 10f, shadeColor(col, 0.1f), outlineColor, 2.4f)
        drawRR(canvas, cx - w * 0.20f, groundY - w * 0.39f, w * 0.40f, w * 0.12f, 4f, Color.rgb(186, 230, 253))
        drawWheel(canvas, cx - w * 0.28f, groundY - r, r, t)
        drawWheel(canvas, cx + w * 0.28f, groundY - r, r, t)
    }

    private fun drawVanOrBus(canvas: Canvas, cx: Float, groundY: Float, w: Float, col: Int, accent: Int, label: String, hasBeacon: Boolean, t: Float) {
        val r = w * 0.12f
        val h = w * 0.42f
        drawRR(canvas, cx - w * 0.5f, groundY - h - r * 0.4f, w, h, 10f, col, outlineColor, 2.6f)
        drawRR(canvas, cx - w * 0.48f, groundY - h * 0.52f - r * 0.4f, w * 0.96f, h * 0.14f, 3f, accent)
        drawRR(canvas, cx - w * 0.42f, groundY - h * 0.85f - r * 0.4f, w * 0.78f, h * 0.28f, 4f, Color.rgb(186, 230, 253), outlineColor, 2f)
        drawTextAligned(canvas, label, cx, groundY - h * 0.22f - r * 0.4f, min(w * 0.08f, 16f), Color.rgb(15, 23, 42))
        if (hasBeacon) {
            val flash = sin(t * 14f) > 0f
            drawCirc(canvas, cx, groundY - h - r * 0.45f, 7f, if (flash) Color.rgb(239, 68, 68) else Color.rgb(127, 29, 29))
        }
        drawWheel(canvas, cx - w * 0.30f, groundY - r, r, t)
        drawWheel(canvas, cx + w * 0.30f, groundY - r, r, t)
    }

    private fun drawBoat(canvas: Canvas, cx: Float, groundY: Float, w: Float, t: Float) {
        val rock = sin(t * 2.2f) * 3f
        val y = groundY - w * 0.06f + rock
        drawPoly(canvas, floatArrayOf(cx - w * 0.5f, y - w * 0.14f, cx + w * 0.5f, y - w * 0.14f, cx + w * 0.32f, y + w * 0.08f, cx - w * 0.32f, y + w * 0.08f), Color.rgb(120, 53, 15), outlineColor, 2.5f)
        drawRR(canvas, cx - w * 0.20f, y - w * 0.28f, w * 0.40f, w * 0.16f, 10f, Color.rgb(217, 179, 130), outlineColor, 2f)
    }

    private fun drawWheel(canvas: Canvas, cx: Float, cy: Float, r: Float, t: Float) {
        drawCirc(canvas, cx, cy, r, Color.rgb(30, 41, 59), outlineColor, 2.2f)
        drawCirc(canvas, cx, cy, r * 0.55f, Color.rgb(203, 213, 225))
        val ang = t * 4f
        drawLine(canvas, cx - cos(ang) * r * 0.5f, cy - sin(ang) * r * 0.5f, cx + cos(ang) * r * 0.5f, cy + sin(ang) * r * 0.5f, outlineColor, 2f)
    }
}
