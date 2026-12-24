package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.example.engine.render.RenderPrimitives.clamp01
import com.example.engine.render.RenderPrimitives.drawCenteredWrappedText
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawGradientRect
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.easeInOut
import com.example.engine.render.RenderPrimitives.easeOutCubic
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.lerpColor
import com.example.engine.render.RenderPrimitives.shadeColor
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.strokeRR
import com.example.engine.render.RenderPrimitives.textPaint
import com.example.engine.render.RenderPrimitives.withAlpha
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pro Apple-Keynote / After-Effects Kinetic Text Motion Renderer:
 * - Layered ambient stage (drifting grid, moving dual spotlights, diagonal shimmer beam, floating bokeh, top progress bar)
 * - Staggered per-word kinetic typography with spring overshoot (`easeOutBack`) & auto-highlighted keywords (English + Bangla)
 * - Count-up `STATS` radial meter & live count-up `BARS`
 * - Connected `STEPS` timeline, glassmorphic `LIST` cards, bento `GRID` tiles
 * - Dramatic `PROBLEM`/`SOLUTION`, editorial `BOOK`, pulsing `QUESTION`, spring-sliding `TOGGLE`, radar-wave `CTA`
 * - Upgraded `GOLD_STICK` metaphors with proper backward knee bends & twinkling celestial backdrop
 * - Synced bottom CC captions with word-by-word highlight
 */
internal object TextMotionRenderer {

    private fun easeOutBack(t: Float): Float {
        val x = clamp01(t)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val xm = x - 1f
        return 1f + c3 * xm * xm * xm + c1 * xm * xm
    }

    private fun isLightColor(argb: Int): Boolean {
        val luma = 0.299f * Color.red(argb) + 0.587f * Color.green(argb) + 0.114f * Color.blue(argb)
        return luma > 165f
    }

    private fun readableOn(bgArgb: Int): Int =
        if (isLightColor(bgArgb)) Color.rgb(12, 18, 30) else Color.WHITE

    fun drawFrame(canvas: Canvas, w: Float, h: Float, project: ProjectDocument, timeSec: Float) {
        val scenes = project.textMotionScenes
        if (scenes.isEmpty()) {
            fillPaint.color = Color.rgb(11, 16, 38)
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            drawCenteredWrappedText(canvas, "Write or load a Text Motion script", w * 0.5f, h * 0.5f, w * 0.8f, min(w, h) * 0.042f, Color.WHITE)
            return
        }

        val totalDur = scenes.sumOf { it.durationSec.coerceAtLeast(0.5f).toDouble() }.toFloat().coerceAtLeast(0.5f)
        val globalProgress = (timeSec / totalDur).coerceIn(0f, 1f)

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
        val isLightStage = isLightColor(theme.bgTop.toArgb()) && theme != TextMotionTheme.GOLD_STICK && theme != TextMotionTheme.NEON_RETRO

        // 1. Layered Ambient Stage Background
        when (theme) {
            TextMotionTheme.GOLD_STICK -> drawGoldBackground(canvas, w, h, timeSec, accentArgb)
            TextMotionTheme.NEON_RETRO -> drawNeonBackground(canvas, w, h, timeSec)
            else -> drawStudioBackground(canvas, w, h, unit, theme, timeSec, accentArgb, isLightStage)
        }

        // 2. Floating Bokeh Particles (subtle depth parallax)
        drawAmbientBokeh(canvas, w, h, unit, timeSec, accentArgb, isLightStage)

        // 3. Diagonal Light Sweep Beam
        drawLightSweep(canvas, w, h, progress, accentArgb, isLightStage)

        // 4. Scene Enter / Exit Motion Curve (Apple Keynote crisp settle)
        val enterEase = easeOutBack(min(1f, progress / 0.16f))
        val exitEase = if (progress > 0.90f && activeIdx < scenes.lastIndex) {
            1f - easeInOut((progress - 0.90f) / 0.10f)
        } else 1f
        val sceneScale = (0.93f + 0.07f * enterEase) * (0.97f + 0.03f * exitEase)
        val sceneOffsetY = (1f - easeOutCubic(min(1f, progress / 0.18f))) * unit * 0.038f -
            (1f - exitEase) * unit * 0.025f

        canvas.save()
        canvas.translate(w * 0.5f, h * 0.45f + sceneOffsetY)
        canvas.scale(sceneScale, sceneScale)
        canvas.translate(-w * 0.5f, -h * 0.45f)

        // Eyebrow label pill (with subtle top accent dot)
        if (sc.label.isNotBlank() && sc.type !in setOf(TextMotionBlockType.PROBLEM, TextMotionBlockType.SOLUTION)) {
            val lblPop = easeOutBack(min(1f, progress / 0.22f)).coerceIn(0.4f, 1.08f)
            val fontSize = (unit * 0.027f).coerceIn(11f, 22f)
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = fontSize
            val labelText = sc.label.uppercase()
            val lw = min(w * 0.80f, textPaint.measureText(labelText) + 54f)
            val ly = h * 0.095f
            val lh = (unit * 0.056f).coerceIn(28f, 48f)

            canvas.save()
            canvas.translate(w * 0.5f, ly + lh * 0.5f)
            canvas.scale(lblPop, lblPop)
            canvas.translate(-w * 0.5f, -(ly + lh * 0.5f))
            val pillBg = if (isLightStage) Color.argb(215, 255, 255, 255) else Color.argb(72, 255, 255, 255)
            drawRR(canvas, (w - lw) * 0.5f, ly, lw, lh, lh * 0.5f, pillBg, withAlpha(accentArgb, 0.85f), 2.2f)
            val dotX = (w - lw) * 0.5f + 18f
            val dotPulse = 1f + 0.22f * sin(timeSec * 5f)
            drawCirc(canvas, dotX, ly + lh * 0.5f, (unit * 0.009f).coerceAtLeast(4f) * dotPulse, accentArgb)
            drawTextAligned(canvas, labelText, w * 0.5f + 6f, ly + lh * 0.65f, fontSize, if (isLightStage) Color.rgb(15, 23, 42) else accentArgb)
            canvas.restore()
        }

        // Dispatch Block Renderer
        val primaryInk = if (isLightStage) Color.rgb(15, 23, 42) else Color.WHITE
        val cardSurface = if (isLightStage) Color.argb(232, 255, 255, 255) else Color.argb(196, 13, 20, 38)
        when {
            theme == TextMotionTheme.GOLD_STICK || sc.type == TextMotionBlockType.STICK ->
                drawGoldStickMetaphor(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
            theme == TextMotionTheme.NEON_RETRO && sc.type in setOf(TextMotionBlockType.HOOK, TextMotionBlockType.YELLOW_BOX, TextMotionBlockType.QUESTION) ->
                drawNeonHeadline(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
            theme == TextMotionTheme.YELLOW_KARAOKE && sc.type in setOf(TextMotionBlockType.HOOK, TextMotionBlockType.YELLOW_BOX) ->
                drawYellowPopWord(canvas, w, h, unit, sc, progress, timeSec, accentArgb)
            else -> drawStandardBlock(canvas, w, h, unit, sc, progress, timeSec, accentArgb, primaryInk, cardSurface, isLightStage)
        }

        canvas.restore()

        // 5. Crisp Thin Top Video Progress Bar + Scene Index Dot
        val barH = max(4f, unit * 0.007f)
        val barPadX = w * 0.06f
        val barY = h * 0.032f
        val barW = w - barPadX * 2f
        drawRR(canvas, barPadX, barY, barW, barH, barH * 0.5f, if (isLightStage) Color.argb(38, 15, 23, 42) else Color.argb(55, 255, 255, 255))
        val fillW = (barW * globalProgress).coerceAtLeast(barH)
        drawRR(canvas, barPadX, barY, fillW, barH, barH * 0.5f, accentArgb)
        drawCirc(canvas, barPadX + fillW, barY + barH * 0.5f, barH * 1.15f, Color.WHITE)
        drawCirc(canvas, barPadX + fillW, barY + barH * 0.5f, barH * 0.65f, accentArgb)

        // Subtle scene counter top-right
        drawTextAligned(
            canvas,
            "${activeIdx + 1}/${scenes.size}",
            w - barPadX,
            barY + barH + unit * 0.032f,
            (unit * 0.022f).coerceIn(10f, 18f),
            withAlpha(primaryInk, 0.52f),
            Paint.Align.RIGHT
        )

        // 6. Synced Bottom CC Captions locked to real speech window (zero drift across lead-in/trailing silence)
        if (project.subtitleEnabled && sc.subtitle.isNotBlank()) {
            val speechProgress = SpeechSyncHelper.computeSpeechProgress(localT, dur, sc.speechStartSec, sc.speechEndSec)
            if (theme == TextMotionTheme.YELLOW_KARAOKE || sc.type == TextMotionBlockType.STICK || project.subtitleStyle == SubtitleStyle.KARAOKE) {
                drawWordKaraokeCaption(canvas, w, h, unit, sc.subtitle, speechProgress, accentArgb, isLightStage)
            } else {
                MotionGraphicsRenderer.drawSubtitle(canvas, w, h, sc.subtitle, "", project.subtitleStyle, speechProgress)
            }
        }
    }

    // -------------------------------------------------------------------------
    // AMBIENT STAGES & POLISH EFFECTS
    // -------------------------------------------------------------------------

    private fun drawStudioBackground(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        theme: TextMotionTheme,
        t: Float,
        accent: Int,
        isLightStage: Boolean
    ) {
        drawGradientRect(canvas, 0f, 0f, w, h, theme.bgTop.toArgb(), theme.bgBottom.toArgb())

        // Dual drifting soft radial glow blobs
        val shiftX = sin(t * 0.55f) * w * 0.12f
        val shiftY = cos(t * 0.42f) * h * 0.06f
        val glowAlpha = if (isLightStage) 38 else 58
        fillPaint.shader = RadialGradient(
            w * 0.22f + shiftX, h * 0.20f + shiftY, unit * 0.72f,
            withAlpha(accent, glowAlpha / 255f), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = RadialGradient(
            w * 0.80f - shiftX, h * 0.78f - shiftY, unit * 0.65f,
            withAlpha(accent, (glowAlpha * 0.65f) / 255f), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // Subtle drifting studio grid lines
        val step = (unit * 0.105f).coerceAtLeast(36f)
        val driftX = (t * 14f) % step
        val driftY = (t * 9f) % step
        strokePaint.color = if (isLightStage) Color.argb(20, 15, 23, 42) else Color.argb(20, 255, 255, 255)
        strokePaint.strokeWidth = 1.2f
        var gx = -step + driftX
        while (gx < w + step) {
            canvas.drawLine(gx, 0f, gx, h, strokePaint)
            gx += step
        }
        var gy = -step + driftY
        while (gy < h + step) {
            canvas.drawLine(0f, gy, w, gy, strokePaint)
            gy += step
        }

        // Subtle vignette for depth
        if (!isLightStage) {
            fillPaint.shader = RadialGradient(
                w * 0.5f, h * 0.48f, max(w, h) * 0.72f,
                Color.TRANSPARENT, Color.argb(120, 0, 0, 0), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.shader = null
        }
    }

    private fun drawGoldBackground(canvas: Canvas, w: Float, h: Float, t: Float, gold: Int) {
        fillPaint.shader = RadialGradient(
            w * 0.5f, h * 0.44f, max(w, h) * 0.74f,
            Color.rgb(38, 28, 8), Color.rgb(4, 4, 7),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // Soft glowing horizon bloom
        fillPaint.shader = RadialGradient(
            w * 0.5f, h * 0.64f, w * 0.55f,
            withAlpha(gold, 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // Twinkling celestial starfield
        for (i in 0 until 24) {
            val sx = (((i * 97 + 19) % 100) / 100f) * w
            val sy = (((i * 61 + 11) % 62) / 100f) * h
            val tw = 0.25f + 0.75f * (0.5f + 0.5f * sin(t * (1.8f + (i % 5) * 0.4f) + i * 1.7f))
            val sr = (1.2f + (i % 3) * 0.9f) * (0.7f + tw * 0.5f)
            drawCirc(canvas, sx, sy, sr, withAlpha(Color.rgb(254, 240, 138), tw * 0.68f))
        }
    }

    private fun drawNeonBackground(canvas: Canvas, w: Float, h: Float, t: Float) {
        drawGradientRect(canvas, 0f, 0f, w, h, Color.rgb(38, 8, 72), Color.rgb(6, 3, 14))
        val shift = sin(t * 1.3f) * w * 0.11f
        fillPaint.shader = RadialGradient(
            w * 0.24f + shift, h * 0.22f, min(w, h) * 0.56f,
            Color.argb(85, 236, 72, 153), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = RadialGradient(
            w * 0.76f - shift, h * 0.74f, min(w, h) * 0.56f,
            Color.argb(78, 34, 211, 238), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        // Subtle retro scanlines
        strokePaint.color = Color.argb(14, 255, 255, 255)
        strokePaint.strokeWidth = 1f
        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, strokePaint)
            y += 14f
        }
    }

    private fun drawAmbientBokeh(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        t: Float,
        accent: Int,
        isLightStage: Boolean
    ) {
        for (i in 0 until 12) {
            val baseX = ((i * 73 + 29) % 100) / 100f
            val baseY = ((i * 41 + 17) % 100) / 100f
            val speed = 0.28f + (i % 4) * 0.12f
            val px = (baseX * w + sin(t * speed + i) * unit * 0.045f)
            val py = ((baseY - (t * (0.018f + (i % 3) * 0.008f))) % 1f).let { if (it < 0f) it + 1f else it } * h
            val r = unit * (0.010f + (i % 4) * 0.009f)
            val alpha = (if (isLightStage) 0.09f else 0.14f) * (0.65f + 0.35f * sin(t * 2.1f + i))
            drawCirc(canvas, px, py, r, withAlpha(if (i % 2 == 0) accent else Color.WHITE, alpha))
        }
    }

    private fun drawLightSweep(
        canvas: Canvas,
        w: Float,
        h: Float,
        progress: Float,
        accent: Int,
        isLightStage: Boolean
    ) {
        val sweepProg = clamp01(progress * 1.45f)
        if (sweepProg >= 0.99f) return
        val xCenter = -w * 0.35f + w * 1.70f * easeInOut(sweepProg)
        val beamW = w * 0.22f
        val beamCol = if (isLightStage) Color.argb(30, 255, 255, 255) else withAlpha(accent, 0.09f)
        fillPaint.shader = LinearGradient(
            xCenter - beamW, 0f, xCenter + beamW, h * 0.25f,
            intArrayOf(Color.TRANSPARENT, beamCol, Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        val path = Path().apply {
            moveTo(xCenter - beamW * 0.6f, 0f)
            lineTo(xCenter + beamW * 0.6f, 0f)
            lineTo(xCenter + beamW * 1.3f, h)
            lineTo(xCenter + beamW * 0.1f, h)
            close()
        }
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null
    }

    // -------------------------------------------------------------------------
    // STAGGERED PER-WORD KINETIC TYPOGRAPHY
    // -------------------------------------------------------------------------

    private fun drawKineticTitle(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        maxWidth: Float,
        fontSize: Float,
        color: Int,
        highlightText: String,
        accent: Int,
        progress: Float,
        staggerWindow: Float = 0.42f,
        maxLines: Int = 3
    ): Float {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return cy

        val hlTokens = highlightText.lowercase()
            .split(Regex("[^\\p{L}\\p{N}%$৳+]+"))
            .filter { it.length >= 2 }
            .toSet()

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.LEFT
        val spaceW = textPaint.measureText(" ")
        val lineH = fontSize * 1.28f

        data class WordChip(val word: String, val idx: Int, val width: Float, val isHl: Boolean)
        val lines = mutableListOf<MutableList<WordChip>>()
        var cur = mutableListOf<WordChip>()
        var curW = 0f

        words.forEachIndexed { idx, rawWord ->
            val ww = textPaint.measureText(rawWord)
            val norm = rawWord.lowercase().trim(',', '.', '!', '?', ':', ';', '"', '\'')
            val isHl = highlightText.isNotBlank() && (
                norm in hlTokens ||
                    (highlightText.length >= 3 && rawWord.contains(highlightText, ignoreCase = true))
                )
            val need = if (cur.isEmpty()) ww else curW + spaceW + ww
            if (cur.isNotEmpty() && need > maxWidth) {
                lines.add(cur)
                cur = mutableListOf(WordChip(rawWord, idx, ww, isHl))
                curW = ww
            } else {
                cur.add(WordChip(rawWord, idx, ww, isHl))
                curW = need
            }
        }
        if (cur.isNotEmpty()) lines.add(cur)
        val displayLines = lines.take(maxLines)
        val blockH = displayLines.size * lineH
        var rowY = cy - blockH * 0.5f + fontSize * 0.85f
        val totalWords = max(1, words.size)

        for (line in displayLines) {
            val lw = line.sumOf { it.width.toDouble() }.toFloat() + spaceW * max(0, line.size - 1)
            var wx = cx - lw * 0.5f
            for (chip in line) {
                val startAt = (chip.idx.toFloat() / totalWords) * staggerWindow
                val localP = clamp01((progress - startAt) / 0.18f)
                val spring = easeOutBack(localP)
                val slideY = (1f - easeOutCubic(localP)) * fontSize * 0.72f
                val alpha = (easeOutCubic(localP) * 255).toInt().coerceIn(0, 255)
                val wordCx = wx + chip.width * 0.5f
                val wordCy = rowY - fontSize * 0.30f + slideY

                if (alpha > 4) {
                    canvas.save()
                    val sc = (0.72f + 0.28f * spring).coerceAtLeast(0.55f)
                    canvas.translate(wordCx, wordCy)
                    canvas.scale(sc, sc)
                    canvas.translate(-wordCx, -wordCy)

                    if (chip.isHl) {
                        val padX = fontSize * 0.22f
                        val padY = fontSize * 0.14f
                        drawRR(
                            canvas,
                            wx - padX,
                            rowY - fontSize * 0.90f + slideY - padY * 0.3f,
                            chip.width + padX * 2f,
                            fontSize * 1.18f + padY,
                            fontSize * 0.26f,
                            withAlpha(accent, alpha / 255f)
                        )
                        drawTextAligned(
                            canvas,
                            chip.word,
                            wx,
                            rowY + slideY,
                            fontSize,
                            withAlpha(readableOn(accent), alpha / 255f),
                            Paint.Align.LEFT
                        )
                    } else {
                        drawTextAligned(
                            canvas,
                            chip.word,
                            wx,
                            rowY + slideY,
                            fontSize,
                            Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)),
                            Paint.Align.LEFT,
                            shadowColor = Color.argb((alpha * 0.30f).toInt(), 0, 0, 0),
                            shadowRadius = 8f
                        )
                    }
                    canvas.restore()
                }
                wx += chip.width + spaceW
            }
            rowY += lineH
        }
        return cy + blockH * 0.5f
    }

    // -------------------------------------------------------------------------
    // HERO HEADLINES (NEON RETRO & YELLOW KARAOKE)
    // -------------------------------------------------------------------------

    private fun drawNeonHeadline(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        sc: TextMotionScene,
        progress: Float,
        t: Float,
        accent: Int
    ) {
        val bottomY = drawKineticTitle(
            canvas = canvas,
            text = sc.title,
            cx = w * 0.5f,
            cy = h * 0.39f,
            maxWidth = w * 0.84f,
            fontSize = (unit * 0.066f).coerceIn(22f, 64f),
            color = Color.WHITE,
            highlightText = "",
            accent = accent,
            progress = progress
        )
        val badge = sc.highlight.ifBlank { sc.label.ifBlank { "SPOTLIGHT" } }
        val badgePop = easeOutBack(clamp01((progress - 0.16f) / 0.24f)).coerceIn(0.4f, 1.08f)
        val badgeY = max(h * 0.56f, bottomY + unit * 0.08f)
        canvas.save()
        canvas.translate(w * 0.5f, badgeY)
        canvas.scale(badgePop, badgePop)
        canvas.translate(-w * 0.5f, -badgeY)
        drawTextAligned(
            canvas,
            badge,
            w * 0.5f,
            badgeY,
            (unit * 0.056f).coerceIn(20f, 52f),
            Color.rgb(255, 86, 222),
            shadowColor = Color.rgb(236, 72, 153),
            shadowRadius = 22f
        )
        canvas.restore()

        // Glowing curved cyan laser underline
        val uLen = w * 0.52f * easeOutCubic(clamp01((progress - 0.18f) * 2.4f))
        strokePaint.color = Color.argb(90, 34, 211, 238)
        strokePaint.strokeWidth = 11f
        val path = Path().apply {
            moveTo(w * 0.5f - uLen * 0.5f, badgeY + unit * 0.048f)
            quadTo(w * 0.5f, badgeY + unit * 0.068f + sin(t * 3.5f) * 5f, w * 0.5f + uLen * 0.5f, badgeY + unit * 0.048f)
        }
        canvas.drawPath(path, strokePaint)
        strokePaint.color = Color.rgb(34, 211, 238)
        strokePaint.strokeWidth = 4.5f
        canvas.drawPath(path, strokePaint)
    }

    private fun drawYellowPopWord(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        sc: TextMotionScene,
        progress: Float,
        t: Float,
        accent: Int
    ) {
        // Animated floating glowing ring + lightning emblem
        val iconY = h * 0.24f + sin(t * 3.2f) * 6f
        val ringR = unit * 0.066f
        val pulseR = ringR * (1.16f + 0.14f * sin(t * 4.2f))
        drawCirc(canvas, w * 0.5f, iconY, pulseR, withAlpha(accent, 0.14f))
        drawCirc(canvas, w * 0.5f, iconY, ringR, Color.argb(46, 255, 214, 10), accent, 3.2f)
        drawTextAligned(canvas, "⚡", w * 0.5f, iconY + unit * 0.022f, unit * 0.056f, accent)

        val titleBottom = drawKineticTitle(
            canvas = canvas,
            text = sc.title,
            cx = w * 0.5f,
            cy = h * 0.42f,
            maxWidth = w * 0.86f,
            fontSize = (unit * 0.062f).coerceIn(20f, 58f),
            color = Color.WHITE,
            highlightText = "",
            accent = accent,
            progress = progress
        )

        val kw = sc.highlight.ifBlank { sc.title.split(" ").lastOrNull().orEmpty() }
        if (kw.isNotBlank()) {
            val pop = easeOutBack(clamp01((progress - 0.20f) / 0.24f))
            val kwSize = (unit * 0.050f).coerceIn(18f, 44f)
            textPaint.textSize = kwSize
            val hw = min(w * 0.84f, textPaint.measureText(kw) + unit * 0.11f)
            val hh = (unit * 0.105f).coerceIn(48f, 88f)
            val hy = max(h * 0.56f, titleBottom + unit * 0.04f)
            canvas.save()
            canvas.translate(w * 0.5f, hy + hh * 0.5f)
            canvas.scale(pop.coerceAtLeast(0.01f), pop.coerceAtLeast(0.01f))
            canvas.translate(-w * 0.5f, -(hy + hh * 0.5f))
            // Soft outer glow
            drawRR(canvas, (w - hw) * 0.5f - 6f, hy - 6f, hw + 12f, hh + 12f, 24f, withAlpha(accent, 0.26f))
            drawRR(canvas, (w - hw) * 0.5f, hy, hw, hh, 20f, accent)
            drawTextAligned(canvas, kw, w * 0.5f, hy + hh * 0.65f, kwSize, readableOn(accent))
            canvas.restore()
        }
    }

    // -------------------------------------------------------------------------
    // WORD KARAOKE CAPTION (SYNCED BOTTOM CC SAFE ZONE)
    // -------------------------------------------------------------------------

    private fun drawWordKaraokeCaption(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        text: String,
        progress: Float,
        accent: Int,
        isLightStage: Boolean
    ) {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return
        val (activeIdx, activeFrac) = SpeechSyncHelper.resolveActiveWord(words, progress)

        // Clause-aware sliding window that breaks cleanly on punctuation for natural reading
        val windowRange = SpeechSyncHelper.resolvePhraseWindow(words, activeIdx, maxWords = 8)
        val visible = words.subList(windowRange.first, windowRange.last + 1)
        val localActive = activeIdx - windowRange.first

        val fontSize = (unit * 0.032f).coerceIn(13f, 28f)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = fontSize
        val padH = 14f
        val maxLineW = w * 0.88f

        val lines = mutableListOf<MutableList<Pair<Int, String>>>()
        var curLine = mutableListOf<Pair<Int, String>>()
        var curW = 0f
        visible.forEachIndexed { i, word ->
            val ww = textPaint.measureText(word) + padH
            if (curLine.isNotEmpty() && curW + ww > maxLineW) {
                lines.add(curLine)
                curLine = mutableListOf(i to word)
                curW = ww
            } else {
                curLine.add(i to word)
                curW += ww
            }
        }
        if (curLine.isNotEmpty()) lines.add(curLine)

        val lineH = fontSize * 1.48f
        val totalBlockH = lines.size * lineH
        val baseCenterY = h * 0.855f
        val pillPadX = 20f
        val pillPadY = 12f
        val widestLine = lines.maxOf { ln -> ln.sumOf { (textPaint.measureText(it.second) + padH).toDouble() }.toFloat() }
        val boxW = min(w * 0.94f, widestLine + pillPadX * 2f)
        val boxH = totalBlockH + pillPadY * 2f
        val boxTop = baseCenterY - boxH * 0.5f

        drawRR(
            canvas,
            (w - boxW) * 0.5f,
            boxTop,
            boxW,
            boxH,
            20f,
            if (isLightStage) Color.argb(215, 15, 23, 42) else Color.argb(175, 6, 10, 22),
            Color.argb(50, 255, 255, 255),
            1.5f
        )

        var rowY = boxTop + pillPadY + fontSize * 0.95f
        for (line in lines) {
            val lw = line.sumOf { (textPaint.measureText(it.second) + padH).toDouble() }.toFloat()
            var wx = (w - lw) * 0.5f
            for ((idx, word) in line) {
                val ww = textPaint.measureText(word) + padH
                if (idx == localActive) {
                    val pop = 1.0f + 0.08f * sin(clamp01(activeFrac * 1.8f) * PI).toFloat()
                    canvas.save()
                    val wCx = wx + ww * 0.5f
                    val wCy = rowY - fontSize * 0.30f
                    canvas.translate(wCx, wCy)
                    canvas.scale(pop, pop)
                    canvas.translate(-wCx, -wCy)
                    drawRR(canvas, wx + 1f, rowY - fontSize * 0.92f, ww - 2f, fontSize * 1.26f, 10f, accent)
                    drawTextAligned(canvas, word, wx + ww * 0.5f, rowY, fontSize, readableOn(accent))
                    canvas.restore()
                } else {
                    drawTextAligned(
                        canvas,
                        word,
                        wx + ww * 0.5f,
                        rowY,
                        fontSize,
                        Color.argb(if (idx < localActive) 244 else 164, 255, 255, 255)
                    )
                }
                wx += ww
            }
            rowY += lineH
        }
    }

    // -------------------------------------------------------------------------
    // GOLDEN STICK METAPHORS (WITH PROPER BACKWARD KNEE BENDS)
    // -------------------------------------------------------------------------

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
        drawKineticTitle(
            canvas = canvas,
            text = sc.title,
            cx = w * 0.5f,
            cy = h * 0.22f,
            maxWidth = w * 0.86f,
            fontSize = (unit * 0.052f).coerceIn(19f, 48f),
            color = gold,
            highlightText = sc.highlight,
            accent = gold,
            progress = progress
        )
        val hint = "${sc.iconHint} ${sc.title} ${sc.highlight}".lowercase()
        val ground = h * 0.65f
        val stH = unit * 0.175f

        when {
            "root" in hint || "tree" in hint || "plant" in hint || "water" in hint || "মূল" in hint || "গাছ" in hint -> {
                drawLine(canvas, w * 0.10f, ground, w * 0.90f, ground, gold, 4.5f)
                val grow = easeOutCubic(progress)
                // Deep branching roots below ground
                drawLine(canvas, w * 0.64f, ground, w * 0.64f, ground + 22f * grow, withAlpha(gold, 0.8f), 4f)
                drawLine(canvas, w * 0.64f, ground + 6f * grow, w * 0.54f, ground + 44f * grow, withAlpha(gold, 0.65f), 3f)
                drawLine(canvas, w * 0.64f, ground + 6f * grow, w * 0.74f, ground + 44f * grow, withAlpha(gold, 0.65f), 3f)
                drawLine(canvas, w * 0.58f, ground + 24f * grow, w * 0.49f, ground + 56f * grow, withAlpha(gold, 0.48f), 2.2f)
                drawLine(canvas, w * 0.70f, ground + 24f * grow, w * 0.79f, ground + 56f * grow, withAlpha(gold, 0.48f), 2.2f)
                // Glowing golden canopy tree
                val trunkTop = ground - stH * (0.45f + 0.85f * grow)
                drawLine(canvas, w * 0.64f, ground, w * 0.64f, trunkTop, gold, 7f)
                val canopyR = stH * 0.36f * grow.coerceAtLeast(0.28f)
                drawCirc(canvas, w * 0.64f, trunkTop - canopyR * 0.2f, canopyR * 1.35f, withAlpha(gold, 0.18f))
                drawCirc(canvas, w * 0.64f, trunkTop - canopyR * 0.2f, canopyR, Color.argb(115, 255, 198, 26), gold, 3.2f)
                drawGoldStickFigure(canvas, w * 0.36f, ground, stH, gold, armReach = 1.05f, walkPhase = t * 3.8f)
            }
            "skate" in hint || "fall" in hint || "hill" in hint || "slope" in hint -> {
                val path = Path().apply {
                    moveTo(w * 0.10f, ground - unit * 0.18f)
                    quadTo(w * 0.50f, ground + unit * 0.04f, w * 0.90f, ground - unit * 0.10f)
                }
                strokePaint.color = withAlpha(gold, 0.26f)
                strokePaint.strokeWidth = 14f
                canvas.drawPath(path, strokePaint)
                strokePaint.color = gold
                strokePaint.strokeWidth = 5f
                canvas.drawPath(path, strokePaint)
                val fx = w * (0.20f + 0.56f * progress)
                val fy = ground - unit * 0.14f + sin(progress * PI).toFloat() * unit * 0.11f
                drawGoldStickFigure(canvas, fx, fy, stH * 0.85f, gold, armReach = 0.85f, walkPhase = t * 7.5f)
                drawGlowingMoon(canvas, w * 0.82f, h * 0.33f, unit * 0.045f, gold)
            }
            "bridge" in hint || "gap" in hint || "step" in hint || "সেতু" in hint -> {
                drawLine(canvas, w * 0.08f, ground, w * 0.35f, ground, gold, 6.5f)
                drawLine(canvas, w * 0.65f, ground, w * 0.92f, ground, gold, 6.5f)
                // Red chasm indicator
                drawLine(canvas, w * 0.38f, ground + 28f, w * 0.62f, ground + 28f, Color.rgb(239, 68, 68), 4.5f)
                val brProg = easeOutCubic(min(1f, progress * 1.6f))
                drawLine(canvas, w * 0.35f, ground, w * 0.35f + w * 0.30f * brProg, ground, withAlpha(Color.rgb(253, 224, 71), 0.35f), 16f)
                drawLine(canvas, w * 0.35f, ground, w * 0.35f + w * 0.30f * brProg, ground, Color.rgb(253, 224, 71), 7.5f)
                val walkX = w * (0.22f + 0.54f * progress)
                drawGoldStickFigure(canvas, walkX, ground, stH, gold, armReach = 0.55f, walkPhase = t * 6.2f)
            }
            "ladder" in hint || "moon" in hint || "climb" in hint || "সিঁড়ি" in hint -> {
                val lx = w * 0.42f
                val topY = h * 0.30f
                drawLine(canvas, lx, ground, lx + 24f, topY, gold, 5.5f)
                drawLine(canvas, lx + 44f, ground, lx + 68f, topY, gold, 5.5f)
                for (r in 1..6) {
                    val f = r / 7f
                    val rx1 = lx + 24f * f
                    val ry = ground - (ground - topY) * f
                    drawLine(canvas, rx1, ry, rx1 + 44f, ry, gold, 3.8f)
                }
                val climbY = ground - (ground - h * 0.39f) * easeOutCubic(progress)
                drawGoldStickFigure(canvas, lx + 22f + 22f * progress, climbY, stH * 0.85f, gold, armReach = 1.15f, walkPhase = t * 7.2f)
                drawGlowingMoon(canvas, w * 0.78f, h * 0.32f, unit * 0.056f, gold)
            }
            else -> {
                drawLine(canvas, w * 0.12f, ground, w * 0.88f, ground, withAlpha(gold, 0.25f), 14f)
                drawLine(canvas, w * 0.12f, ground, w * 0.88f, ground, gold, 5f)
                val walkX = w * (0.24f + 0.52f * progress)
                drawGoldStickFigure(canvas, walkX, ground, stH, gold, armReach = 0.7f, walkPhase = t * 6.2f)
            }
        }
    }

    private fun drawGlowingMoon(canvas: Canvas, cx: Float, cy: Float, r: Float, gold: Int) {
        drawCirc(canvas, cx, cy, r * 1.9f, withAlpha(gold, 0.15f))
        drawCirc(canvas, cx, cy, r * 1.35f, withAlpha(gold, 0.22f))
        drawCirc(canvas, cx, cy, r, Color.rgb(254, 249, 195))
        drawCirc(canvas, cx - r * 0.28f, cy - r * 0.16f, r * 0.18f, Color.argb(60, 180, 130, 40))
        drawCirc(canvas, cx + r * 0.25f, cy + r * 0.22f, r * 0.14f, Color.argb(45, 180, 130, 40))
    }

    /**
     * Golden stick figure with proper articulated knees bending BACKWARD (-X when facing right)
     * and natural counter-swinging elbows.
     */
    private fun drawGoldStickFigure(
        canvas: Canvas,
        cx: Float,
        footY: Float,
        h: Float,
        gold: Int,
        armReach: Float,
        walkPhase: Float
    ) {
        val sw = sin(walkPhase)
        val bob = abs(cos(walkPhase)) * h * 0.03f
        val hipY = footY - h * 0.44f - bob
        val shY = footY - h * 0.74f - bob
        val headY = footY - h * 0.90f - bob

        // Halo glow behind figure
        drawCirc(canvas, cx, (headY + footY) * 0.5f, h * 0.42f, withAlpha(gold, 0.12f))

        strokePaint.color = gold
        strokePaint.strokeWidth = max(4.5f, h * 0.048f)
        strokePaint.strokeCap = Paint.Cap.ROUND

        // Head & torso
        drawCirc(canvas, cx, headY, h * 0.12f, gold)
        canvas.drawLine(cx, headY + h * 0.12f, cx, hipY, strokePaint)

        // Articulated legs (thigh angle -> backward negative knee bend!)
        val thighLen = h * 0.23f
        val shinLen = h * 0.23f
        fun drawStickLeg(hipAngle: Float, kneeBend: Float) {
            val kx = cx + sin(hipAngle) * thighLen
            val ky = hipY + cos(hipAngle) * thighLen
            val fx = kx + sin(hipAngle + kneeBend) * shinLen
            val fy = ky + cos(hipAngle + kneeBend) * shinLen
            canvas.drawLine(cx, hipY, kx, ky, strokePaint)
            canvas.drawLine(kx, ky, fx, fy, strokePaint)
        }
        drawStickLeg(sw * 0.46f, -max(0f, -sw) * 0.62f - 0.04f)
        drawStickLeg(-sw * 0.46f, -max(0f, sw) * 0.62f - 0.04f)

        // Counter-swinging arms with forward elbow bend (+X)
        val uArm = h * 0.18f
        val fArm = h * 0.17f
        val a1 = -sw * 0.42f + armReach * 0.35f
        val e1x = cx + sin(a1) * uArm
        val e1y = shY + cos(a1) * uArm
        val h1x = e1x + sin(a1 + 0.48f) * fArm
        val h1y = e1y + cos(a1 + 0.48f) * fArm
        canvas.drawLine(cx, shY, e1x, e1y, strokePaint)
        canvas.drawLine(e1x, e1y, h1x, h1y, strokePaint)

        val a2 = sw * 0.42f - 0.12f
        val e2x = cx + sin(a2) * uArm
        val e2y = shY + cos(a2) * uArm
        val h2x = e2x + sin(a2 + 0.36f) * fArm
        val h2y = e2y + cos(a2 + 0.36f) * fArm
        canvas.drawLine(cx, shY, e2x, e2y, strokePaint)
        canvas.drawLine(e2x, e2y, h2x, h2y, strokePaint)
    }

    // -------------------------------------------------------------------------
    // STRUCTURED PRO KINETIC BLOCKS
    // -------------------------------------------------------------------------

    private fun drawStandardBlock(
        canvas: Canvas,
        w: Float,
        h: Float,
        unit: Float,
        sc: TextMotionScene,
        progress: Float,
        t: Float,
        accentArgb: Int,
        primaryInk: Int,
        cardSurface: Int,
        isLightStage: Boolean
    ) {
        when (sc.type) {
            TextMotionBlockType.PROBLEM, TextMotionBlockType.SOLUTION -> {
                val isProblem = sc.type == TextMotionBlockType.PROBLEM
                val badgeColor = if (isProblem) Color.rgb(239, 68, 68) else Color.rgb(16, 185, 129)
                val symbol = if (isProblem) "✕" else "✓"
                val tag = sc.label.ifBlank { if (isProblem) "THE PROBLEM" else "THE SOLUTION" }.uppercase()
                val top = h * 0.21f
                val cardH = h * 0.44f
                val cardW = w * 0.84f
                val cardX = (w - cardW) * 0.5f

                // Outer glowing halo + crisp bordered glass card
                drawRR(canvas, cardX - 8f, top - 8f, cardW + 16f, cardH + 16f, 36f, withAlpha(badgeColor, 0.20f))
                drawRR(canvas, cardX, top, cardW, cardH, 30f, cardSurface, withAlpha(badgeColor, 0.92f), 4f)
                // Top accent glow strip
                drawRR(canvas, cardX + cardW * 0.20f, top + 14f, cardW * 0.60f, 6f, 3f, badgeColor)

                // Pulsing emblem badge pop
                val badgePop = easeOutBack(clamp01((progress - 0.04f) / 0.22f))
                val emblemY = top + unit * 0.11f
                val emblemR = unit * 0.062f
                val haloR = emblemR * (1.28f + 0.12f * sin(t * 5f))
                canvas.save()
                canvas.translate(w * 0.5f, emblemY)
                canvas.scale(badgePop.coerceAtLeast(0.01f), badgePop.coerceAtLeast(0.01f))
                canvas.translate(-w * 0.5f, -emblemY)
                drawCirc(canvas, w * 0.5f, emblemY, haloR, withAlpha(badgeColor, 0.22f))
                drawCirc(canvas, w * 0.5f, emblemY, emblemR, badgeColor)
                drawTextAligned(canvas, symbol, w * 0.5f, emblemY + unit * 0.022f, unit * 0.056f, Color.WHITE)
                canvas.restore()

                drawTextAligned(canvas, tag, w * 0.5f, top + unit * 0.21f, (unit * 0.025f).coerceIn(11f, 20f), badgeColor)
                drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f,
                    cy = top + cardH * 0.64f,
                    maxWidth = cardW * 0.84f,
                    fontSize = (unit * 0.050f).coerceIn(18f, 44f),
                    color = primaryInk,
                    highlightText = "",
                    accent = badgeColor,
                    progress = progress,
                    staggerWindow = 0.34f
                )
                if (sc.highlight.isNotBlank()) {
                    val hp = easeOutBack(clamp01((progress - 0.28f) / 0.22f))
                    val fSize = (unit * 0.032f).coerceIn(13f, 26f)
                    textPaint.textSize = fSize
                    val bw = min(cardW * 0.82f, textPaint.measureText(sc.highlight) + 46f)
                    val bh = unit * 0.068f
                    val by = top + cardH - bh - unit * 0.036f
                    canvas.save()
                    canvas.translate(w * 0.5f, by + bh * 0.5f)
                    canvas.scale(hp.coerceAtLeast(0.01f), hp.coerceAtLeast(0.01f))
                    canvas.translate(-w * 0.5f, -(by + bh * 0.5f))
                    drawRR(canvas, (w - bw) * 0.5f, by, bw, bh, bh * 0.5f, withAlpha(badgeColor, 0.22f), badgeColor, 2f)
                    drawTextAligned(canvas, sc.highlight, w * 0.5f, by + bh * 0.66f, fSize, badgeColor)
                    canvas.restore()
                }
            }

            TextMotionBlockType.GRID -> {
                drawKineticTitle(canvas, sc.title, w * 0.5f, h * 0.21f, w * 0.86f, (unit * 0.050f).coerceIn(18f, 46f), accentArgb, "", accentArgb, progress, 0.28f, 2)
                val items = sc.items.ifEmpty { listOf("Fast", "Smart", "Clean", "Pro") }.take(4)
                val cols = if (items.size <= 1) 1 else 2
                val rows = (items.size + cols - 1) / cols
                val gap = unit * 0.028f
                val gridW = w * 0.84f
                val cellW = (gridW - gap * (cols - 1)) / cols
                val cellH = min(unit * 0.24f, (h * 0.42f - gap * (rows - 1)) / rows)
                val startX = (w - gridW) * 0.5f
                val startY = h * 0.30f

                items.forEachIndexed { idx, item ->
                    val r = idx / cols
                    val c = idx % cols
                    val cx = startX + c * (cellW + gap)
                    val cy = startY + r * (cellH + gap)
                    val localP = clamp01((progress - idx * 0.09f) / 0.24f)
                    val spring = easeOutBack(localP).coerceAtLeast(0.01f)
                    val alpha = (easeOutCubic(localP) * 255).toInt()
                    if (alpha > 4) {
                        canvas.save()
                        canvas.translate(cx + cellW * 0.5f, cy + cellH * 0.5f)
                        canvas.scale(spring, spring)
                        canvas.translate(-(cx + cellW * 0.5f), -(cy + cellH * 0.5f))
                        drawRR(
                            canvas, cx, cy, cellW, cellH, 24f,
                            withAlpha(cardSurface, alpha / 255f),
                            withAlpha(accentArgb, alpha * 0.72f / 255f),
                            2.5f
                        )
                        // Accent top badge bar
                        drawRR(canvas, cx + 18f, cy + 16f, unit * 0.07f, 6f, 3f, withAlpha(accentArgb, alpha / 255f))
                        drawTextAligned(canvas, "0${idx + 1}", cx + cellW - 18f, cy + 34f, (unit * 0.025f).coerceIn(11f, 20f), withAlpha(accentArgb, alpha * 0.85f / 255f), Paint.Align.RIGHT)
                        drawCenteredWrappedText(
                            canvas, item, cx + cellW * 0.5f, cy + cellH * 0.60f,
                            cellW - 28f, (unit * 0.036f).coerceIn(14f, 30f),
                            withAlpha(primaryInk, alpha / 255f),
                            bold = true
                        )
                        canvas.restore()
                    }
                }
            }

            TextMotionBlockType.LIST, TextMotionBlockType.STEPS -> {
                val isSteps = sc.type == TextMotionBlockType.STEPS
                drawKineticTitle(canvas, sc.title, w * 0.5f, h * 0.21f, w * 0.86f, (unit * 0.050f).coerceIn(18f, 46f), primaryInk, sc.highlight, accentArgb, progress, 0.28f, 2)
                val items = sc.items.ifEmpty { listOf("Step One", "Step Two", "Step Three") }.take(4)
                val rowH = (unit * 0.098f).coerceIn(48f, 84f)
                val rowGap = unit * 0.024f
                val cardW = w * 0.82f
                val cardX = (w - cardW) * 0.5f
                val startY = h * 0.305f
                val badgeCx = cardX + rowH * 0.52f

                // Connected vertical timeline line on STEPS
                if (isSteps && items.size > 1) {
                    val lineProg = easeOutCubic(clamp01((progress - 0.05f) / 0.55f))
                    val totalSpan = (items.size - 1) * (rowH + rowGap)
                    drawLine(
                        canvas,
                        badgeCx,
                        startY + rowH * 0.5f,
                        badgeCx,
                        startY + rowH * 0.5f + totalSpan * lineProg,
                        withAlpha(accentArgb, 0.55f),
                        4f
                    )
                }

                items.forEachIndexed { idx, item ->
                    val iy = startY + idx * (rowH + rowGap)
                    val localP = clamp01((progress - idx * 0.11f) / 0.22f)
                    val ease = easeOutCubic(localP)
                    val slideX = (1f - ease) * w * 0.10f
                    val alpha = (ease * 255).toInt()
                    if (alpha > 4) {
                        drawRR(
                            canvas, cardX + slideX, iy, cardW, rowH, 20f,
                            withAlpha(cardSurface, alpha / 255f),
                            withAlpha(accentArgb, alpha * 0.72f / 255f),
                            2.4f
                        )
                        val bR = rowH * 0.30f
                        drawCirc(canvas, badgeCx + slideX, iy + rowH * 0.5f, bR, withAlpha(accentArgb, alpha / 255f))
                        val badgeTxt = if (isSteps) "${idx + 1}" else "✓"
                        drawTextAligned(canvas, badgeTxt, badgeCx + slideX, iy + rowH * 0.5f + bR * 0.36f, bR * 1.15f, withAlpha(readableOn(accentArgb), alpha / 255f))
                        drawTextAligned(
                            canvas,
                            item,
                            badgeCx + bR + 18f + slideX,
                            iy + rowH * 0.62f,
                            (unit * 0.035f).coerceIn(13f, 30f),
                            withAlpha(primaryInk, alpha / 255f),
                            Paint.Align.LEFT
                        )
                    }
                }
            }

            TextMotionBlockType.BARS -> {
                drawKineticTitle(canvas, sc.title, w * 0.5f, h * 0.21f, w * 0.86f, (unit * 0.050f).coerceIn(18f, 46f), primaryInk, sc.highlight, accentArgb, progress, 0.25f, 2)
                val items = sc.items.ifEmpty { listOf("Speed 94%", "Clarity 98%", "Retention 89%") }.take(4)
                val barX = w * 0.10f
                val barW = w * 0.80f
                val trackH = (unit * 0.034f).coerceIn(16f, 32f)
                var by = h * 0.32f
                items.forEachIndexed { idx, item ->
                    val numMatch = Regex("(\\d+(?:\\.\\d+)?)").find(item)?.groupValues?.get(1)?.toFloatOrNull() ?: (62f + idx * 12f)
                    val targetPct = numMatch.coerceIn(5f, 100f)
                    val localP = easeOutCubic(clamp01((progress - idx * 0.09f) / 0.42f))
                    val displayPct = (targetPct * localP).roundToInt()
                    val cleanLabel = item.replace(Regex("\\s*\\d+(?:\\.\\d+)?%?\\s*$"), "").ifBlank { item }
                    val frac = (targetPct / 100f) * localP

                    drawTextAligned(canvas, cleanLabel, barX, by, (unit * 0.032f).coerceIn(13f, 26f), primaryInk, Paint.Align.LEFT)
                    drawTextAligned(canvas, "$displayPct%", barX + barW, by, (unit * 0.034f).coerceIn(14f, 28f), accentArgb, Paint.Align.RIGHT)
                    drawRR(canvas, barX, by + 12f, barW, trackH, trackH * 0.5f, if (isLightStage) Color.argb(32, 15, 23, 42) else Color.argb(56, 255, 255, 255))
                    val fillW = max(trackH, barW * frac)
                    if (localP > 0.02f) {
                        fillPaint.shader = LinearGradient(
                            barX, 0f, barX + fillW, 0f,
                            shadeColor(accentArgb, -0.14f), accentArgb, Shader.TileMode.CLAMP
                        )
                        canvas.drawRoundRect(RectF(barX, by + 12f, barX + fillW, by + 12f + trackH), trackH * 0.5f, trackH * 0.5f, fillPaint)
                        fillPaint.shader = null
                        // Glowing end cap dot
                        drawCirc(canvas, barX + fillW - trackH * 0.5f, by + 12f + trackH * 0.5f, trackH * 0.28f, Color.WHITE)
                    }
                    by += unit * 0.118f
                }
            }

            TextMotionBlockType.STATS -> {
                val rawStat = sc.highlight.ifBlank { "95%" }
                val countProg = easeOutCubic(clamp01(progress / 0.52f))
                val animatedStat = formatCountUp(rawStat, countProg)
                val ringCx = w * 0.5f
                val ringCy = h * 0.36f
                val ringR = (unit * 0.17f).coerceIn(72f, 150f)
                val pctMatch = Regex("(\\d+(?:\\.\\d+)?)").find(rawStat)?.groupValues?.get(1)?.toFloatOrNull() ?: 92f
                val sweep = (pctMatch.coerceIn(12f, 100f) / 100f) * 360f * countProg

                // Soft glowing halo + circular track + animated arc meter
                drawCirc(canvas, ringCx, ringCy, ringR * 1.18f, withAlpha(accentArgb, 0.12f))
                drawCirc(canvas, ringCx, ringCy, ringR * 0.94f, cardSurface)
                strokePaint.color = if (isLightStage) Color.argb(30, 15, 23, 42) else Color.argb(46, 255, 255, 255)
                strokePaint.strokeWidth = max(10f, unit * 0.022f)
                val arcRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
                canvas.drawArc(arcRect, -90f, 360f, false, strokePaint)
                strokePaint.color = accentArgb
                canvas.drawArc(arcRect, -90f, sweep, false, strokePaint)

                // Glowing tip dot traveling along arc
                val tipRad = Math.toRadians((-90f + sweep).toDouble())
                val tipX = ringCx + (cos(tipRad) * ringR).toFloat()
                val tipY = ringCy + (sin(tipRad) * ringR).toFloat()
                drawCirc(canvas, tipX, tipY, max(7f, unit * 0.016f), Color.WHITE)
                drawCirc(canvas, tipX, tipY, max(4f, unit * 0.009f), accentArgb)

                // Count-up stat number inside meter
                val statFont = (unit * 0.088f).coerceIn(28f, 76f)
                drawTextAligned(canvas, animatedStat, ringCx, ringCy + statFont * 0.34f, statFont, accentArgb)

                drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f,
                    cy = ringCy + ringR + unit * 0.11f,
                    maxWidth = w * 0.84f,
                    fontSize = (unit * 0.048f).coerceIn(18f, 44f),
                    color = primaryInk,
                    highlightText = "",
                    accent = accentArgb,
                    progress = progress,
                    staggerWindow = 0.34f
                )
            }

            TextMotionBlockType.BOOK -> {
                val cardW = w * 0.82f
                val cardH = h * 0.42f
                val cx = (w - cardW) * 0.5f
                val top = h * 0.23f
                val settleRot = (1f - easeOutCubic(min(1f, progress / 0.28f))) * -4.5f

                canvas.save()
                canvas.translate(w * 0.5f, top + cardH * 0.5f)
                canvas.rotate(settleRot)
                canvas.translate(-w * 0.5f, -(top + cardH * 0.5f))
                // Layered back-page shadow card
                drawRR(canvas, cx + 10f, top + 12f, cardW, cardH, 24f, withAlpha(accentArgb, 0.24f))
                drawRR(canvas, cx, top, cardW, cardH, 24f, cardSurface, withAlpha(accentArgb, 0.85f), 3f)
                // Book vertical spine strip
                drawRR(canvas, cx, top, 18f, cardH, 10f, accentArgb)
                // Opening decorative quote mark
                drawTextAligned(canvas, "“", cx + 52f, top + unit * 0.11f, unit * 0.14f, withAlpha(accentArgb, 0.55f))
                drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f + 10f,
                    cy = top + cardH * 0.48f,
                    maxWidth = cardW * 0.78f,
                    fontSize = (unit * 0.046f).coerceIn(17f, 42f),
                    color = primaryInk,
                    highlightText = "",
                    accent = accentArgb,
                    progress = progress,
                    staggerWindow = 0.38f,
                    maxLines = 4
                )
                if (sc.highlight.isNotBlank()) {
                    drawLine(canvas, w * 0.36f, top + cardH - unit * 0.085f, w * 0.64f, top + cardH - unit * 0.085f, withAlpha(accentArgb, 0.65f), 3f)
                    drawTextAligned(canvas, sc.highlight, w * 0.5f + 6f, top + cardH - unit * 0.040f, (unit * 0.030f).coerceIn(12f, 24f), accentArgb)
                }
                canvas.restore()
            }

            TextMotionBlockType.QUESTION -> {
                val emCy = h * 0.26f
                val emR = (unit * 0.072f).coerceIn(32f, 64f)
                val pulse = 1f + 0.08f * sin(t * 5f)
                drawCirc(canvas, w * 0.5f, emCy, emR * 1.48f * pulse, withAlpha(accentArgb, 0.13f))
                drawCirc(canvas, w * 0.5f, emCy, emR * 1.18f, withAlpha(accentArgb, 0.24f))
                drawCirc(canvas, w * 0.5f, emCy, emR, accentArgb)
                drawTextAligned(canvas, "?", w * 0.5f, emCy + emR * 0.38f, emR * 1.15f, readableOn(accentArgb))

                val bottomY = drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f,
                    cy = h * 0.47f,
                    maxWidth = w * 0.86f,
                    fontSize = (unit * 0.058f).coerceIn(20f, 54f),
                    color = primaryInk,
                    highlightText = sc.highlight,
                    accent = accentArgb,
                    progress = progress
                )
                if (sc.highlight.isNotBlank()) {
                    drawLine(
                        canvas,
                        w * 0.34f,
                        bottomY + unit * 0.04f,
                        w * 0.66f,
                        bottomY + unit * 0.04f,
                        withAlpha(accentArgb, 0.65f),
                        4f
                    )
                }
            }

            TextMotionBlockType.TOGGLE -> {
                val parts = sc.title.split("/", "vs", "|").map { it.trim() }.filter { it.isNotBlank() }
                val left = parts.getOrElse(0) { "Old Way" }
                val right = parts.getOrElse(1) { "New Way" }
                val slideFrac = easeInOut(clamp01((progress - 0.30f) / 0.26f))
                val isNew = slideFrac > 0.5f
                val activeCol = lerpColor(Color.rgb(239, 68, 68), accentArgb, slideFrac)

                // Dynamic state headline
                drawTextAligned(
                    canvas,
                    if (isNew) right else left,
                    w * 0.5f,
                    h * 0.30f,
                    (unit * 0.062f).coerceIn(22f, 54f),
                    activeCol
                )
                drawTextAligned(
                    canvas,
                    if (isNew) "UPGRADED ✓" else "BEFORE ✕",
                    w * 0.5f,
                    h * 0.355f,
                    (unit * 0.025f).coerceIn(11f, 20f),
                    withAlpha(primaryInk, 0.65f)
                )

                val trackW = w * 0.72f
                val trackH = (unit * 0.145f).coerceIn(66f, 126f)
                val trackX = (w - trackW) * 0.5f
                val trackY = h * 0.42f
                drawRR(canvas, trackX - 5f, trackY - 5f, trackW + 10f, trackH + 10f, (trackH + 10f) * 0.5f, withAlpha(activeCol, 0.18f))
                drawRR(canvas, trackX, trackY, trackW, trackH, trackH * 0.5f, cardSurface, activeCol, 3.5f)

                // Smooth spring-sliding thumb knob
                val pad = trackH * 0.11f
                val knobW = trackW * 0.48f - pad
                val knobH = trackH - pad * 2f
                val knobX = trackX + pad + (trackW - knobW - pad * 2f) * slideFrac
                drawRR(canvas, knobX, trackY + pad, knobW, knobH, knobH * 0.5f, activeCol)

                val lblSize = (unit * 0.032f).coerceIn(12f, 26f)
                drawTextAligned(canvas, left, trackX + trackW * 0.25f, trackY + trackH * 0.58f, lblSize, if (!isNew) Color.WHITE else withAlpha(primaryInk, 0.45f))
                drawTextAligned(canvas, right, trackX + trackW * 0.75f, trackY + trackH * 0.58f, lblSize, if (isNew) readableOn(accentArgb) else withAlpha(primaryInk, 0.45f))

                if (sc.highlight.isNotBlank()) {
                    drawCenteredWrappedText(canvas, sc.highlight, w * 0.5f, h * 0.64f, w * 0.80f, (unit * 0.036f).coerceIn(14f, 30f), primaryInk)
                }
            }

            TextMotionBlockType.CTA -> {
                drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f,
                    cy = h * 0.34f,
                    maxWidth = w * 0.86f,
                    fontSize = (unit * 0.060f).coerceIn(20f, 54f),
                    color = primaryInk,
                    highlightText = "",
                    accent = accentArgb,
                    progress = progress
                )
                val badge = sc.highlight.ifBlank { "GET STARTED" }
                val btnCy = h * 0.54f
                val pulse = 1f + 0.045f * sin(t * 6.2f)
                val fSize = (unit * 0.044f).coerceIn(16f, 38f)
                textPaint.textSize = fSize
                val baseW = min(w * 0.78f, max(unit * 0.48f, textPaint.measureText(badge) + unit * 0.14f))
                val btnW = baseW * pulse
                val btnH = (unit * 0.118f).coerceIn(54f, 100f) * pulse
                val btnX = (w - btnW) * 0.5f
                val btnY = btnCy - btnH * 0.5f

                // Expanding concentric radar waves
                for (wave in 0..1) {
                    val wp = (t * 0.9f + wave * 0.5f) % 1f
                    val exp = wp * unit * 0.08f
                    strokeRR(canvas, btnX - exp, btnY - exp * 0.65f, btnW + exp * 2f, btnH + exp * 1.3f, (btnH + exp) * 0.5f, withAlpha(accentArgb, (1f - wp) * 0.55f), 3.5f)
                }

                // Glowing button with diagonal shine sweep
                drawRR(canvas, btnX - 4f, btnY + 4f, btnW + 8f, btnH + 4f, btnH * 0.5f, withAlpha(accentArgb, 0.32f))
                drawRR(canvas, btnX, btnY, btnW, btnH, btnH * 0.5f, accentArgb)
                val shineP = (t * 0.7f) % 1.4f
                if (shineP < 1f) {
                    val sx = btnX + btnW * shineP
                    drawLine(canvas, sx - 12f, btnY + 6f, sx + 12f, btnY + btnH - 6f, Color.argb(110, 255, 255, 255), 14f)
                }
                drawTextAligned(canvas, "$badge  →", w * 0.5f, btnCy + fSize * 0.34f, fSize, readableOn(accentArgb))
            }

            else -> {
                // HOOK / YELLOW_BOX default Apple-Keynote punch slide
                val titleBottom = drawKineticTitle(
                    canvas = canvas,
                    text = sc.title,
                    cx = w * 0.5f,
                    cy = h * 0.42f,
                    maxWidth = w * 0.86f,
                    fontSize = (unit * 0.066f).coerceIn(22f, 62f),
                    color = primaryInk,
                    highlightText = sc.highlight,
                    accent = accentArgb,
                    progress = progress
                )
                // Clean animated underline accent bar
                val uW = w * 0.30f * easeOutCubic(clamp01((progress - 0.16f) * 2.4f))
                drawRR(canvas, (w - uW) * 0.5f, titleBottom + unit * 0.036f, uW, max(5f, unit * 0.009f), 5f, accentArgb)

                if (sc.highlight.isNotBlank() && !sc.title.contains(sc.highlight, ignoreCase = true)) {
                    val hp = easeOutBack(clamp01((progress - 0.24f) / 0.24f)).coerceAtLeast(0.01f)
                    val hf = (unit * 0.044f).coerceIn(16f, 40f)
                    textPaint.textSize = hf
                    val hw = min(w * 0.82f, textPaint.measureText(sc.highlight) + unit * 0.10f)
                    val hh = (unit * 0.095f).coerceIn(44f, 82f)
                    val hy = titleBottom + unit * 0.078f
                    canvas.save()
                    canvas.translate(w * 0.5f, hy + hh * 0.5f)
                    canvas.scale(hp, hp)
                    canvas.translate(-w * 0.5f, -(hy + hh * 0.5f))
                    drawRR(canvas, (w - hw) * 0.5f, hy, hw, hh, 20f, accentArgb)
                    drawTextAligned(canvas, sc.highlight, w * 0.5f, hy + hh * 0.65f, hf, readableOn(accentArgb))
                    canvas.restore()
                }
            }
        }
    }

    private fun formatCountUp(raw: String, p: Float): String {
        val m = Regex("^([^\\d]*)([\\d,]+(?:\\.\\d+)?)(.*)$").find(raw.trim()) ?: return raw
        val prefix = m.groupValues[1]
        val numStr = m.groupValues[2].replace(",", "")
        val suffix = m.groupValues[3]
        val target = numStr.toFloatOrNull() ?: return raw
        val hasDecimal = numStr.contains(".")
        val valNow = target * p
        val formatted = if (hasDecimal) {
            String.format("%.1f", valNow)
        } else {
            val rounded = valNow.roundToInt()
            if (m.groupValues[2].contains(",")) String.format("%,d", rounded) else rounded.toString()
        }
        return "$prefix$formatted$suffix"
    }
}
