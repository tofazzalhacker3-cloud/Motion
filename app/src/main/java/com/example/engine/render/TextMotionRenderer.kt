package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import com.example.engine.render.RenderPrimitives.drawCenteredWrappedText
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawGradientRect
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawPoly
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.easeOutCubic
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.textPaint
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Full Kotlin Kinetic Text Motion Renderer matching HTML modes:
 * - Golden Stick (`roots`, `skate`, `bridge`, `ladder`)
 * - Neon Retro (dual spotlights + glowing text + cyan underline)
 * - Yellow Karaoke (top animated icon + yellow pop box + word-by-word yellow pill highlight)
 * - Structured Explainer Blocks (`PROBLEM`, `SOLUTION`, `BOOK`, `GRID`, `LIST`, `STEPS`, `TOGGLE`, `STATS`, `QUESTION`, `BARS`, `CTA`, `HOOK`).
 */
internal object TextMotionRenderer {

    fun drawFrame(canvas: Canvas, w: Float, h: Float, project: ProjectDocument, timeSec: Float) {
        val scenes = project.textMotionScenes
        if (scenes.isEmpty()) {
            fillPaint.color = Color.rgb(11, 16, 38)
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            drawCenteredWrappedText(canvas, "Write or load a Text Motion script", w * 0.5f, h * 0.5f, w * 0.8f, min(w, h) * 0.042f, Color.WHITE)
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
        val theme = project.textMotionTheme
        val accentArgb = theme.accent.toArgb()
        val unit = min(w, h)

        // Theme Stage Background
        when (theme) {
            TextMotionTheme.GOLD_STICK -> drawGoldBackground(canvas, w, h)
            TextMotionTheme.NEON_RETRO -> drawNeonBackground(canvas, w, h, timeSec)
            else -> {
                drawGradientRect(canvas, 0f, 0f, w, h, theme.bgTop.toArgb(), theme.bgBottom.toArgb())
                strokePaint.color = Color.argb(26, 255, 255, 255)
                strokePaint.strokeWidth = 1.5f
                val step = unit * 0.12f
                var gx = 0f
                while (gx < w) {
                    canvas.drawLine(gx, 0f, gx, h, strokePaint)
                    gx += step
                }
            }
        }

        val enterScale = 0.90f + 0.10f * easeOutCubic(min(1f, progress * 3.5f))
        canvas.save()
        canvas.translate(w * 0.5f, h * 0.46f)
        canvas.scale(enterScale, enterScale)
        canvas.translate(-w * 0.5f, -h * 0.46f)

        if (sc.label.isNotBlank()) {
            textPaint.textSize = unit * 0.030f
            val lw = min(w * 0.8f, textPaint.measureText(sc.label) + 42f)
            val ly = h * 0.11f
            val lh = unit * 0.062f
            drawRR(canvas, (w - lw) / 2f, ly, lw, lh, 24f, Color.argb(45, 255, 255, 255), accentArgb, 2.5f)
            drawTextAligned(canvas, sc.label, w * 0.5f, ly + lh * 0.68f, unit * 0.028f, accentArgb)
        }

        when {
            theme == TextMotionTheme.GOLD_STICK || sc.type == TextMotionBlockType.STICK ->
                drawGoldStickMetaphor(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
            theme == TextMotionTheme.NEON_RETRO && sc.type in setOf(TextMotionBlockType.HOOK, TextMotionBlockType.YELLOW_BOX, TextMotionBlockType.QUESTION) ->
                drawNeonHeadline(canvas, w, h, unit, sc, progress, timeSec)
            theme == TextMotionTheme.YELLOW_KARAOKE && sc.type in setOf(TextMotionBlockType.HOOK, TextMotionBlockType.YELLOW_BOX) ->
                drawYellowPopWord(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
            else -> drawStandardBlock(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
        }

        canvas.restore()

        if (project.subtitleEnabled && sc.subtitle.isNotBlank()) {
            if (theme == TextMotionTheme.YELLOW_KARAOKE || sc.type == TextMotionBlockType.STICK) {
                drawWordKaraokeCaption(canvas, w, h, unit, sc.subtitle, progress)
            } else {
                MotionGraphicsRenderer.drawSubtitle(canvas, w, h, sc.subtitle, "", SubtitleStyle.KARAOKE, progress)
            }
        }
    }

    private fun drawGoldBackground(canvas: Canvas, w: Float, h: Float) {
        fillPaint.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.68f,
            Color.rgb(26, 20, 5), Color.rgb(5, 5, 7),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null
    }

    private fun drawNeonBackground(canvas: Canvas, w: Float, h: Float, t: Float) {
        drawGradientRect(canvas, 0f, 0f, w, h, Color.rgb(42, 10, 77), Color.rgb(7, 3, 15))
        // Dual radial stage spotlights
        val shift = sin(t * 1.4f) * w * 0.08f
        fillPaint.shader = RadialGradient(w * 0.28f + shift, h * 0.22f, min(w, h) * 0.48f, Color.argb(65, 236, 72, 153), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = RadialGradient(w * 0.72f - shift, h * 0.72f, min(w, h) * 0.48f, Color.argb(60, 34, 211, 238), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null
    }

    private fun drawNeonHeadline(canvas: Canvas, w: Float, h: Float, unit: Float, sc: TextMotionScene, progress: Float, t: Float) {
        drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.42f, w * 0.84f, unit * 0.068f, Color.WHITE)
        val badge = sc.highlight.ifBlank { sc.label.ifBlank { "SPOTLIGHT" } }
        drawTextAligned(canvas, badge, w * 0.5f, h * 0.58f, unit * 0.056f, Color.rgb(255, 74, 216), shadowColor = Color.rgb(236, 72, 153), shadowRadius = 18f)
        // Curved cyan underline
        val uLen = w * 0.46f * easeOutCubic(min(1f, progress * 2.2f))
        strokePaint.color = Color.rgb(34, 211, 238)
        strokePaint.strokeWidth = 5f
        val path = Path().apply {
            moveTo(w * 0.5f - uLen * 0.5f, h * 0.64f)
            quadTo(w * 0.5f, h * 0.66f + sin(t * 3f) * 4f, w * 0.5f + uLen * 0.5f, h * 0.64f)
        }
        canvas.drawPath(path, strokePaint)
    }

    private fun drawYellowPopWord(canvas: Canvas, w: Float, h: Float, unit: Float, sc: TextMotionScene, progress: Float, t: Float, accent: Int) {
        // Animated floating icon badge
        val iconY = h * 0.24f + sin(t * 3f) * 6f
        drawCirc(canvas, w * 0.5f, iconY, unit * 0.068f, Color.argb(40, 255, 214, 10), accent, 3f)
        drawTextAligned(canvas, "⚡", w * 0.5f, iconY + unit * 0.022f, unit * 0.056f, accent)

        drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.43f, w * 0.86f, unit * 0.062f, Color.WHITE)
        val kw = sc.highlight.ifBlank { sc.title.split(" ").lastOrNull().orEmpty() }
        if (kw.isNotBlank()) {
            val pop = easeOutCubic(min(1f, progress * 2.8f))
            val hw = min(w * 0.82f, unit * 0.64f * pop.coerceAtLeast(0.4f))
            val hy = h * 0.56f
            drawRR(canvas, (w - hw) * 0.5f, hy, hw, unit * 0.11f, 18f, accent)
            drawTextAligned(canvas, kw, w * 0.5f, hy + unit * 0.072f, unit * 0.052f, Color.rgb(15, 23, 42))
        }
    }

    private fun drawWordKaraokeCaption(canvas: Canvas, w: Float, h: Float, unit: Float, text: String, progress: Float) {
        val words = text.trim().split(Regex("\\s+")).take(10)
        if (words.isEmpty()) return
        val activeIdx = (progress * words.size).toInt().coerceIn(0, words.lastIndex)
        val fontSize = unit * 0.032f
        textPaint.textSize = fontSize
        val totalW = words.sumOf { (textPaint.measureText(it) + 18f).toDouble() }.toFloat()
        val cy = h * 0.84f
        var wx = (w - min(w * 0.90f, totalW)) * 0.5f
        var rowY = cy
        for ((idx, word) in words.withIndex()) {
            val ww = textPaint.measureText(word) + 16f
            if (wx + ww > w * 0.94f) {
                wx = w * 0.08f
                rowY += fontSize * 1.45f
            }
            if (idx == activeIdx) {
                drawRR(canvas, wx - 4f, rowY - fontSize * 0.95f, ww, fontSize * 1.32f, 10f, Color.rgb(255, 214, 10))
                drawTextAligned(canvas, word, wx + 4f, rowY, fontSize, Color.rgb(15, 23, 42), Paint.Align.LEFT)
            } else {
                drawTextAligned(canvas, word, wx + 4f, rowY, fontSize, Color.argb(if (idx < activeIdx) 235 else 150, 255, 255, 255), Paint.Align.LEFT)
            }
            wx += ww
        }
    }

    /**
     * Golden Stick Figure visual metaphors matching HTML `drawGoldStick`:
     * - roots: Watering a growing deep-rooted golden tree vs falling shallow tree
     * - skate: Climbing / falling along glowing golden curve + crescent moon
     * - bridge: Stepping bravely over red gap onto glowing bridge
     * - ladder: Ascending golden ladder toward cratered moon
     */
    private fun drawGoldStickMetaphor(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        sc: TextMotionScene,
        progress: Float,
        t: Float,
        gold: Int
    ) {
        drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.22f, w * 0.86f, unit * 0.052f, gold)
        val hint = "${sc.iconHint} ${sc.title} ${sc.highlight}".lowercase()
        val ground = h * 0.64f
        val stH = unit * 0.17f

        when {
            "root" in hint || "tree" in hint || "plant" in hint || "water" in hint || "মূল" in hint || "গাছ" in hint -> {
                drawLine(canvas, w * 0.12f, ground, w * 0.88f, ground, gold, 4f)
                // Deep growing golden roots below ground
                val grow = easeOutCubic(progress)
                drawLine(canvas, w * 0.64f, ground, w * 0.64f, ground - stH * (0.4f + 0.8f * grow), gold, 6f)
                drawCirc(canvas, w * 0.64f, ground - stH * (0.5f + 0.8f * grow), stH * 0.35f * grow.coerceAtLeast(0.3f), Color.argb(90, 255, 198, 26), gold, 3f)
                drawLine(canvas, w * 0.64f, ground, w * 0.56f, ground + 34f * grow, withAlpha(gold, 0.7f), 3f)
                drawLine(canvas, w * 0.64f, ground, w * 0.72f, ground + 34f * grow, withAlpha(gold, 0.7f), 3f)
                drawGoldStickFigure(canvas, w * 0.34f, ground, stH, gold, armReach = 1f, walkPhase = t * 4f)
            }
            "skate" in hint || "fall" in hint || "hill" in hint || "slope" in hint -> {
                val path = Path().apply {
                    moveTo(w * 0.12f, ground - unit * 0.18f)
                    quadTo(w * 0.5f, ground + unit * 0.04f, w * 0.88f, ground - unit * 0.10f)
                }
                strokePaint.color = gold
                strokePaint.strokeWidth = 5f
                canvas.drawPath(path, strokePaint)
                val fx = w * (0.20f + 0.55f * progress)
                val fy = ground - unit * 0.14f + sin(progress * PI).toFloat() * unit * 0.12f
                drawGoldStickFigure(canvas, fx, fy, stH * 0.85f, gold, armReach = 0.8f, walkPhase = t * 8f)
                drawCirc(canvas, w * 0.82f, h * 0.34f, unit * 0.04f, Color.rgb(254, 240, 138))
            }
            "bridge" in hint || "gap" in hint || "step" in hint || "সেতু" in hint -> {
                drawLine(canvas, w * 0.10f, ground, w * 0.36f, ground, gold, 6f)
                drawLine(canvas, w * 0.64f, ground, w * 0.90f, ground, gold, 6f)
                // Glowing golden bridge plank spanning red gap
                val brProg = easeOutCubic(min(1f, progress * 1.6f))
                drawLine(canvas, w * 0.36f, ground, w * 0.36f + w * 0.28f * brProg, ground, Color.rgb(253, 224, 71), 8f)
                drawLine(canvas, w * 0.40f, ground + 26f, w * 0.60f, ground + 26f, Color.rgb(239, 68, 68), 4f)
                val walkX = w * (0.26f + 0.48f * progress)
                drawGoldStickFigure(canvas, walkX, ground, stH, gold, armReach = 0.5f, walkPhase = t * 6f)
            }
            "ladder" in hint || "moon" in hint || "climb" in hint || "সিঁড়ি" in hint -> {
                val lx = w * 0.44f
                drawLine(canvas, lx, ground, lx + 24f, h * 0.32f, gold, 5f)
                drawLine(canvas, lx + 42f, ground, lx + 66f, h * 0.32f, gold, 5f)
                for (r in 1..5) {
                    val f = r / 6f
                    val rx1 = lx + 24f * f
                    val ry = ground - (ground - h * 0.32f) * f
                    drawLine(canvas, rx1, ry, rx1 + 42f, ry, gold, 3.5f)
                }
                val climbY = ground - (ground - h * 0.38f) * easeOutCubic(progress)
                drawGoldStickFigure(canvas, lx + 20f + 24f * progress, climbY, stH * 0.85f, gold, armReach = 1.2f, walkPhase = t * 7f)
                drawCirc(canvas, w * 0.78f, h * 0.33f, unit * 0.052f, Color.rgb(254, 249, 195))
            }
            else -> {
                drawLine(canvas, w * 0.14f, ground, w * 0.86f, ground, gold, 5f)
                val walkX = w * (0.26f + 0.48f * progress)
                drawGoldStickFigure(canvas, walkX, ground, stH, gold, armReach = 0.7f, walkPhase = t * 6f)
            }
        }
    }

    private fun drawGoldStickFigure(canvas: Canvas, cx: Float, footY: Float, h: Float, gold: Int, armReach: Float, walkPhase: Float) {
        strokePaint.color = gold
        strokePaint.strokeWidth = 6f
        val headY = footY - h
        drawCirc(canvas, cx, headY, h * 0.15f, gold)
        canvas.drawLine(cx, headY + h * 0.15f, cx, footY - h * 0.38f, strokePaint)
        val leg = sin(walkPhase) * h * 0.16f
        canvas.drawLine(cx, footY - h * 0.38f, cx - leg, footY, strokePaint)
        canvas.drawLine(cx, footY - h * 0.38f, cx + leg, footY, strokePaint)
        canvas.drawLine(cx, footY - h * 0.68f, cx + 26f * armReach, footY - h * 0.56f, strokePaint)
        canvas.drawLine(cx, footY - h * 0.68f, cx - 22f, footY - h * 0.50f, strokePaint)
    }

    private fun drawStandardBlock(canvas: Canvas, w: Float, h: Float, unit: Float, sc: TextMotionScene, progress: Float, t: Float, accentArgb: Int) {
        when (sc.type) {
            TextMotionBlockType.PROBLEM, TextMotionBlockType.SOLUTION -> {
                val isProblem = sc.type == TextMotionBlockType.PROBLEM
                val badgeColor = if (isProblem) Color.rgb(239, 68, 68) else Color.rgb(16, 185, 129)
                val symbol = if (isProblem) "✕" else "✓"
                val top = h * 0.27f
                val cardH = h * 0.35f
                drawRR(canvas, w * 0.10f, top, w * 0.80f, cardH, 28f, Color.argb(215, 15, 23, 42), badgeColor, 5f)
                drawCirc(canvas, w * 0.5f, top + unit * 0.08f, unit * 0.055f, badgeColor)
                drawTextAligned(canvas, symbol, w * 0.5f, top + unit * 0.098f, unit * 0.055f, Color.WHITE)
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, top + cardH * 0.55f, w * 0.72f, unit * 0.054f, Color.WHITE)
                if (sc.highlight.isNotBlank()) {
                    drawCenteredWrappedText(canvas, sc.highlight, w * 0.5f, top + cardH - 36f, w * 0.72f, unit * 0.036f, badgeColor)
                }
            }
            TextMotionBlockType.LIST, TextMotionBlockType.STEPS, TextMotionBlockType.GRID -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.22f, w * 0.86f, unit * 0.054f, accentArgb)
                val items = sc.items.ifEmpty { listOf("Step One", "Step Two", "Step Three") }
                var iy = h * 0.33f
                items.take(4).forEachIndexed { idx, item ->
                    val reveal = ((progress * items.size) - idx * 0.45f).coerceIn(0f, 1f)
                    val alpha = (reveal * 255).toInt()
                    val rowH = unit * 0.09f
                    drawRR(canvas, w * 0.12f, iy, w * 0.76f, rowH, 18f, Color.argb((alpha * 0.85f).toInt(), 15, 23, 42), Color.argb(alpha, Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb)), 2.5f)
                    val prefix = if (sc.type == TextMotionBlockType.STEPS) "${idx + 1}. " else "• "
                    drawTextAligned(canvas, prefix + item, w * 0.12f + 22f, iy + rowH * 0.65f, unit * 0.035f, Color.argb(alpha, 255, 255, 255), Paint.Align.LEFT)
                    iy += unit * 0.112f
                }
            }
            TextMotionBlockType.BARS -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.22f, w * 0.86f, unit * 0.052f, Color.WHITE)
                val items = sc.items.ifEmpty { listOf("Retention 85", "Clarity 92") }
                var by = h * 0.35f
                items.take(4).forEachIndexed { idx, item ->
                    val numMatch = Regex("(\\d+)").find(item)?.groupValues?.get(1)?.toFloatOrNull() ?: (60f + idx * 15f)
                    val frac = (numMatch / 100f).coerceIn(0.15f, 1f) * min(1f, progress * 1.8f)
                    drawTextAligned(canvas, item, w * 0.12f, by, unit * 0.033f, Color.WHITE, Paint.Align.LEFT)
                    drawRR(canvas, w * 0.12f, by + 12f, w * 0.76f, 22f, 11f, Color.argb(60, 255, 255, 255))
                    drawRR(canvas, w * 0.12f, by + 12f, w * 0.76f * frac, 22f, 11f, accentArgb)
                    by += unit * 0.12f
                }
            }
            TextMotionBlockType.STATS -> {
                val stat = sc.highlight.ifBlank { "95%" }
                val statScale = easeOutCubic(min(1f, progress * 2.5f))
                drawTextAligned(canvas, stat, w * 0.5f, h * 0.38f, unit * 0.13f * statScale.coerceAtLeast(0.4f), accentArgb)
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.52f, w * 0.84f, unit * 0.052f, Color.WHITE)
            }
            TextMotionBlockType.TOGGLE -> {
                val parts = sc.title.split("/", "vs").map { it.trim() }.filter { it.isNotBlank() }
                val left = parts.getOrElse(0) { "Old Way" }
                val right = parts.getOrElse(1) { "New Way" }
                val on = progress > 0.45f
                drawRR(canvas, w * 0.16f, h * 0.42f, w * 0.68f, unit * 0.14f, 40f, Color.argb(200, 15, 23, 42), accentArgb, 3f)
                val knobX = if (on) w * 0.56f else w * 0.19f
                drawRR(canvas, knobX, h * 0.435f, w * 0.25f, unit * 0.11f, 34f, accentArgb)
                drawTextAligned(canvas, if (on) right else left, w * 0.5f, h * 0.35f, unit * 0.056f, Color.WHITE)
            }
            TextMotionBlockType.CTA -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.38f, w * 0.86f, unit * 0.062f, Color.WHITE)
                val badge = sc.highlight.ifBlank { "START" }
                val pulse = 1f + 0.05f * sin(t * 6f)
                val btnW = min(w * 0.65f, unit * 0.46f) * pulse
                val btnH = unit * 0.11f * pulse
                drawRR(canvas, (w - btnW) / 2f, h * 0.54f - btnH / 2f, btnW, btnH, 40f, accentArgb)
                drawTextAligned(canvas, badge, w * 0.5f, h * 0.54f + unit * 0.015f, unit * 0.044f, Color.rgb(15, 23, 42))
            }
            else -> {
                drawCenteredWrappedText(canvas, sc.title, w * 0.5f, h * 0.44f, w * 0.86f, unit * 0.066f, Color.WHITE)
                if (sc.highlight.isNotBlank()) {
                    textPaint.textSize = unit * 0.048f
                    val hw = min(w * 0.78f, textPaint.measureText(sc.highlight) + 56f)
                    val hy = h * 0.58f
                    val hh = unit * 0.10f
                    drawRR(canvas, (w - hw) / 2f, hy, hw, hh, 18f, accentArgb)
                    drawTextAligned(canvas, sc.highlight, w * 0.5f, hy + hh * 0.68f, unit * 0.046f, Color.rgb(15, 23, 42))
                }
            }
        }
    }
}
