package com.example.engine.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import com.example.engine.render.RenderPrimitives.drawCenteredWrappedText
import com.example.engine.render.RenderPrimitives.drawCirc
import com.example.engine.render.RenderPrimitives.drawEll
import com.example.engine.render.RenderPrimitives.drawLine
import com.example.engine.render.RenderPrimitives.drawRR
import com.example.engine.render.RenderPrimitives.drawTextAligned
import com.example.engine.render.RenderPrimitives.easeOutCubic
import com.example.engine.render.RenderPrimitives.fillPaint
import com.example.engine.render.RenderPrimitives.outlineColor
import com.example.engine.render.RenderPrimitives.strokePaint
import com.example.engine.render.RenderPrimitives.strokeRR
import com.example.engine.render.RenderPrimitives.textPaint
import com.example.engine.render.RenderPrimitives.wrapLines
import com.example.model.*
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders HTML-parity 2D cartoon overlays:
 * - Floating comic speech bubbles pointed at speaking character (`mx2Bubble`)
 * - Animated Motion Graphic Cards (`NOTEBOOK`, `JAR`, `ENVELOPE`, `CHART`, `CALENDAR`, `BILL`, `MONEY`, `COMPARISON`, `RULES`)
 * - Smartphone Mockups (`isPhoneMockup`)
 * - Top Time/Location pills, Big Animated Callouts, Rain particles, Camera Effects, Title Cards, Chapter Badges, and Subtitles.
 */
internal object MotionGraphicsRenderer {

    fun drawSpeechBubble(
        canvas: Canvas,
        w: Float,
        h: Float,
        speaker: String,
        speakerColor: Int,
        text: String,
        speakerScreenX: Float,
        progress: Float
    ) {
        if (text.isBlank()) return
        val unit = min(w, h)
        val fontSize = (unit * 0.030f).coerceIn(13f, 26f)
        val maxBubW = min(w * 0.78f, unit * 0.86f)
        val innerW = (maxBubW - 34f).coerceAtLeast(120f)

        // Progressive word reveal
        val words = text.trim().split(Regex("\\s+"))
        val showCount = max(1, (words.size * easeOutCubic(min(1f, progress * 1.65f))).toInt().coerceAtLeast(min(words.size, 3)))
        val revealed = if (progress > 0.72f) text.trim() else words.take(showCount).joinToString(" ")

        val lines = wrapLines(revealed, innerW, fontSize).take(4)
        val lineH = fontSize * 1.32f
        val bubH = (lines.size * lineH + 34f).coerceAtLeast(unit * 0.095f)
        val bubW = maxBubW
        val bx = (speakerScreenX - bubW * 0.5f).coerceIn(w * 0.05f, w * 0.95f - bubW)
        val by = h * 0.135f

        val pop = easeOutCubic(min(1f, progress * 4.5f))
        canvas.save()
        canvas.translate(bx + bubW * 0.5f, by + bubH * 0.5f)
        canvas.scale(0.88f + 0.12f * pop, 0.88f + 0.12f * pop)
        canvas.translate(-(bx + bubW * 0.5f), -(by + bubH * 0.5f))

        // Drop shadow
        drawRR(canvas, bx + 4f, by + 6f, bubW, bubH, 22f, Color.argb(60, 15, 23, 42))
        // Bubble Card
        drawRR(canvas, bx, by, bubW, bubH, 22f, Color.argb(245, 255, 255, 255), speakerColor, 3.2f)

        // Tail pointer toward speaking actor
        val tipX = speakerScreenX.coerceIn(bx + 28f, bx + bubW - 28f)
        val tail = Path().apply {
            moveTo(tipX - 11f, by + bubH - 2f)
            lineTo(tipX, by + bubH + 18f)
            lineTo(tipX + 12f, by + bubH - 2f)
            close()
        }
        fillPaint.color = Color.argb(245, 255, 255, 255)
        canvas.drawPath(tail, fillPaint)
        drawLine(canvas, tipX - 11f, by + bubH, tipX, by + bubH + 18f, speakerColor, 3f)
        drawLine(canvas, tipX + 12f, by + bubH, tipX, by + bubH + 18f, speakerColor, 3f)

        // Speaker pill badge on top-left corner of bubble
        textPaint.textSize = fontSize * 0.80f
        val pillW = min(bubW * 0.6f, textPaint.measureText(speaker) + 26f)
        drawRR(canvas, bx + 14f, by - fontSize * 0.72f, pillW, fontSize * 1.25f, 12f, speakerColor, Color.WHITE, 2f)
        drawTextAligned(canvas, speaker, bx + 14f + pillW * 0.5f, by + fontSize * 0.16f, fontSize * 0.76f, Color.WHITE)

        // Dialogue lines
        var ly = by + 26f + fontSize * 0.7f
        for (ln in lines) {
            drawTextAligned(canvas, ln, bx + 18f, ly, fontSize, Color.rgb(15, 23, 42), Paint.Align.LEFT)
            ly += lineH
        }
        canvas.restore()
    }

    fun drawMotionGraphicCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        mg: MotionGraphicCard,
        localT: Float,
        dur: Float
    ) {
        val enter = easeOutCubic(min(1f, localT / 0.45f))
        val progress = (localT / max(0.5f, dur)).coerceIn(0f, 1f)
        val unit = min(w, h)
        val cardW = min(w * 0.42f, unit * 0.52f).coerceAtLeast(210f)
        val cardH = min(h * 0.36f, unit * 0.44f).coerceAtLeast(170f)
        val cx = w - cardW - w * 0.04f
        val cy = h * 0.045f + (1f - enter) * -28f
        val accentCol = mg.panelColorHex.toInt()

        canvas.save()
        canvas.translate(cx + cardW * 0.5f, cy + cardH * 0.5f)
        canvas.scale(0.85f + 0.15f * enter, 0.85f + 0.15f * enter)
        canvas.translate(-(cx + cardW * 0.5f), -(cy + cardH * 0.5f))

        if (mg.isPhoneMockup) {
            drawPhoneMockup(canvas, cx + cardW * 0.14f, cy, cardW * 0.78f, cardH * 1.05f, mg, accentCol, progress)
            canvas.restore()
            return
        }

        // Shadow & Card base
        drawRR(canvas, cx + 4f, cy + 7f, cardW, cardH, 18f, Color.argb(95, 10, 15, 30))
        drawRR(canvas, cx, cy, cardW, cardH, 18f, Color.argb(242, 255, 253, 245), accentCol, 3.2f)

        // Header strip
        val headH = cardH * 0.22f
        drawRR(canvas, cx, cy, cardW, headH, 18f, accentCol)
        val title = mg.panelTitle.ifBlank { mg.headline }.ifBlank { "SUMMARY" }
        drawTextAligned(canvas, title.take(24), cx + cardW * 0.5f, cy + headH * 0.65f, min(unit * 0.026f, 18f), Color.WHITE)

        val bodyTop = cy + headH + 10f
        val bodyH = cardH - headH - 18f

        when (mg.kind) {
            MotionPanelKind.JAR -> {
                // Glass Jar filling with golden coins
                val jw = cardW * 0.44f
                val jh = bodyH * 0.82f
                val jx = cx + (cardW - jw) * 0.5f
                val jy = bodyTop + 10f
                drawRR(canvas, jx + jw * 0.15f, jy - 8f, jw * 0.70f, 10f, 4f, Color.rgb(180, 83, 9), outlineColor, 2f)
                drawRR(canvas, jx, jy, jw, jh, 14f, Color.argb(120, 186, 230, 253), outlineColor, 2.6f)
                val coins = (progress * 8f).toInt().coerceIn(1, 8)
                for (c in 0 until coins) {
                    val colX = jx + 14f + (c % 3) * (jw * 0.26f)
                    val colY = jy + jh - 14f - (c / 3) * 16f
                    drawCirc(canvas, colX, colY, 9f, Color.rgb(250, 204, 21), Color.rgb(180, 83, 9), 2f)
                }
                if (mg.moneyBadge.isNotBlank()) {
                    drawTextAligned(canvas, mg.moneyBadge, cx + cardW * 0.5f, cy + cardH - 10f, min(unit * 0.028f, 18f), accentCol)
                }
            }
            MotionPanelKind.ENVELOPE -> {
                val labels = listOf("Needs", "Savings", "Growth")
                val cols = listOf(Color.rgb(59, 130, 246), Color.rgb(16, 185, 129), Color.rgb(245, 158, 11))
                val ew = cardW * 0.27f
                for (i in 0..2) {
                    val reveal = ((progress * 3f) - i * 0.35f).coerceIn(0f, 1f)
                    val ex = cx + cardW * (0.06f + i * 0.31f)
                    val ey = bodyTop + 18f + (1f - reveal) * 18f
                    drawRR(canvas, ex, ey, ew, bodyH * 0.56f, 6f, cols[i], outlineColor, 2f)
                    drawTextAligned(canvas, labels[i], ex + ew * 0.5f, ey + bodyH * 0.70f, min(unit * 0.020f, 13f), Color.rgb(30, 41, 59))
                }
            }
            MotionPanelKind.CALENDAR -> {
                val cols = 7
                val cell = min((cardW - 24f) / cols, (bodyH - 16f) / 4f) * 0.85f
                val filled = (progress * 28f).toInt().coerceIn(1, 28)
                for (d in 0 until 28) {
                    val r = d / cols
                    val c = d % cols
                    val dx = cx + 16f + c * ((cardW - 32f) / cols) + cell * 0.5f
                    val dy = bodyTop + 8f + r * ((bodyH - 12f) / 4f) + cell * 0.5f
                    val col = if (d < filled) Color.rgb(16, 185, 129) else Color.rgb(226, 232, 240)
                    drawCirc(canvas, dx, dy, cell * 0.44f, col)
                }
            }
            MotionPanelKind.CHART -> {
                val bars = mg.chartValues.ifEmpty { listOf("W1" to 0.35f, "W2" to 0.62f, "W3" to 0.88f) }
                val bw = (cardW - 36f) / bars.size
                bars.take(4).forEachIndexed { idx, (lbl, target) ->
                    val frac = target.coerceIn(0.15f, 1f) * min(1f, progress * 1.7f)
                    val bx = cx + 20f + idx * bw + bw * 0.15f
                    val bh = (bodyH - 28f) * frac
                    val by = cy + cardH - 24f - bh
                    drawRR(canvas, bx, by, bw * 0.70f, bh, 6f, accentCol, outlineColor, 1.8f)
                    drawTextAligned(canvas, lbl, bx + bw * 0.35f, cy + cardH - 8f, min(unit * 0.019f, 13f), Color.rgb(51, 65, 85))
                }
            }
            MotionPanelKind.COMPARISON -> {
                val mid = cx + cardW * 0.5f
                drawRR(canvas, cx + 10f, bodyTop + 4f, cardW * 0.42f, bodyH - 10f, 10f, Color.rgb(254, 226, 226), Color.rgb(220, 38, 38), 2f)
                drawRR(canvas, mid + 6f, bodyTop + 4f, cardW * 0.42f, bodyH - 10f, 10f, Color.rgb(220, 252, 231), Color.rgb(22, 163, 74), 2f)
                drawTextAligned(canvas, "✕", cx + cardW * 0.25f, bodyTop + bodyH * 0.45f, unit * 0.05f, Color.rgb(220, 38, 38))
                drawTextAligned(canvas, "✓", cx + cardW * 0.75f, bodyTop + bodyH * 0.45f, unit * 0.05f, Color.rgb(22, 163, 74))
                val r0 = mg.rows.firstOrNull()
                drawTextAligned(canvas, (r0?.first ?: "Before").take(11), cx + cardW * 0.25f, bodyTop + bodyH * 0.76f, min(unit * 0.020f, 13f), Color.rgb(127, 29, 29))
                drawTextAligned(canvas, (r0?.second ?: "After").take(11), cx + cardW * 0.75f, bodyTop + bodyH * 0.76f, min(unit * 0.020f, 13f), Color.rgb(20, 83, 45))
            }
            MotionPanelKind.MONEY -> {
                drawRR(canvas, cx + cardW * 0.14f, bodyTop + bodyH * 0.18f, cardW * 0.72f, bodyH * 0.56f, 10f, Color.rgb(22, 163, 74), outlineColor, 2.4f)
                drawCirc(canvas, cx + cardW * 0.5f, bodyTop + bodyH * 0.46f, bodyH * 0.16f, Color.rgb(187, 247, 208))
                val badge = mg.moneyBadge.ifBlank { mg.headline.ifBlank { "৳ 5,000" } }
                drawTextAligned(canvas, badge, cx + cardW * 0.5f, bodyTop + bodyH * 0.52f, min(unit * 0.032f, 20f), Color.rgb(20, 83, 45))
            }
            else -> {
                // NOTEBOOK / BILL / RULES / AUTO table
                if (mg.kind == MotionPanelKind.NOTEBOOK) {
                    for (r in 1..4) {
                        val ly = bodyTop + r * (bodyH * 0.20f)
                        drawLine(canvas, cx + 14f, ly, cx + cardW - 14f, ly, Color.rgb(191, 219, 254), 1.6f)
                    }
                }
                val items = if (mg.rows.isNotEmpty()) {
                    mg.rows.take(3).map { "${it.first}  ${it.second}".trim() }
                } else if (mg.checklist.isNotEmpty()) {
                    mg.checklist.take(3)
                } else {
                    listOf(mg.headline.ifBlank { "Verified" }, mg.moneyBadge.ifBlank { "On Track" })
                }
                var ry = bodyTop + 22f
                val stepY = (bodyH - 22f) / max(1, items.size)
                items.forEachIndexed { idx, line ->
                    val prefix = if (mg.kind == MotionPanelKind.RULES) "${idx + 1}. " else "• "
                    drawTextAligned(canvas, (prefix + line).take(26), cx + 14f, ry, min(unit * 0.023f, 15f), Color.rgb(15, 23, 42), Paint.Align.LEFT)
                    ry += stepY
                }
            }
        }

        // Money Badge pill floating on bottom-left if present
        if (mg.moneyBadge.isNotBlank() && mg.kind !in setOf(MotionPanelKind.JAR, MotionPanelKind.MONEY)) {
            drawRR(canvas, cx + 12f, cy + cardH - 26f, cardW * 0.52f, 22f, 11f, Color.rgb(22, 163, 74), Color.WHITE, 2f)
            drawTextAligned(canvas, mg.moneyBadge.take(16), cx + 12f + cardW * 0.26f, cy + cardH - 10f, 13f, Color.WHITE)
        }

        canvas.restore()
    }

    private fun drawPhoneMockup(
        canvas: Canvas,
        x: Float,
        y: Float,
        pw: Float,
        ph: Float,
        mg: MotionGraphicCard,
        accentCol: Int,
        progress: Float
    ) {
        drawRR(canvas, x, y, pw, ph, 22f, Color.rgb(15, 23, 42), Color.rgb(71, 85, 105), 3.5f)
        drawRR(canvas, x + 7f, y + 14f, pw - 14f, ph - 24f, 16f, Color.rgb(248, 250, 252))
        // Speaker notch
        drawRR(canvas, x + pw * 0.36f, y + 5f, pw * 0.28f, 5f, 3f, Color.rgb(51, 65, 85))
        drawRR(canvas, x + 7f, y + 14f, pw - 14f, ph * 0.16f, 12f, accentCol)
        drawTextAligned(canvas, mg.panelTitle.ifBlank { "LIVE" }.take(14), x + pw * 0.5f, y + 14f + ph * 0.11f, 13f, Color.WHITE)

        if (mg.phoneBigNumber.isNotBlank()) {
            val scale = 0.8f + 0.2f * easeOutCubic(min(1f, progress * 2f))
            drawTextAligned(canvas, mg.phoneBigNumber.take(12), x + pw * 0.5f, y + ph * 0.54f, min(pw * 0.24f * scale, 26f), accentCol)
        }
        val lines = mg.phoneLines.ifEmpty { listOf(mg.headline.ifBlank { "Message sent ✓" }) }
        var ly = y + ph * 0.36f
        lines.take(3).forEachIndexed { idx, txt ->
            val alignLeft = idx % 2 == 0
            val bx = if (alignLeft) x + 14f else x + pw * 0.22f
            drawRR(canvas, bx, ly, pw * 0.68f, 24f, 10f, if (alignLeft) Color.rgb(226, 232, 240) else Color.rgb(220, 252, 231))
            drawTextAligned(canvas, txt.take(16), bx + 8f, ly + 16f, 12f, Color.rgb(15, 23, 42), Paint.Align.LEFT)
            ly += 30f
        }
    }

    fun drawTopPills(canvas: Canvas, w: Float, h: Float, sc: CartoonScene) {
        val unit = min(w, h)
        val pillH = unit * 0.048f
        val fontSize = unit * 0.024f
        var rightCursor = 16f

        if (!sc.speaker.equals("Narrator", true) && sc.speaker.isNotBlank()) {
            val label = "${sc.speaker} • ${sc.emotion.label}"
            textPaint.textSize = fontSize
            val pw = textPaint.measureText(label) + 28f
            drawRR(canvas, rightCursor, 16f, pw, pillH, 20f, Color.argb(185, 11, 16, 38), Color.rgb(255, 183, 3), 2f)
            drawTextAligned(canvas, label, rightCursor + 14f, 16f + pillH * 0.66f, fontSize, Color.rgb(255, 214, 10), Paint.Align.LEFT)
            rightCursor += pw + 10f
        }

        val badgeText = listOf(sc.timeLabel, sc.locationLabel).filter { it.isNotBlank() }.joinToString(" • ")
        if (badgeText.isNotBlank()) {
            textPaint.textSize = fontSize
            val pw = min(w - rightCursor - 16f, textPaint.measureText(badgeText) + 26f)
            if (pw > 60f) {
                drawRR(canvas, rightCursor, 16f, pw, pillH, 20f, Color.argb(175, 15, 23, 42), Color.argb(120, 255, 255, 255), 1.5f)
                drawTextAligned(canvas, badgeText, rightCursor + 13f, 16f + pillH * 0.66f, fontSize, Color.WHITE, Paint.Align.LEFT)
            }
        }
    }

    fun drawBigCallout(canvas: Canvas, w: Float, h: Float, text: String, colArgb: Int, progress: Float) {
        if (text.isBlank()) return
        val pop = easeOutCubic(min(1f, progress * 3.2f))
        val unit = min(w, h)
        val bw = min(w * 0.72f, unit * 0.68f)
        val bh = unit * 0.12f
        val bx = (w - bw) * 0.5f
        val by = h * 0.08f + (1f - pop) * -28f
        drawRR(canvas, bx, by, bw, bh, 20f, colArgb, Color.rgb(253, 224, 71), 3f)
        drawTextAligned(canvas, text.take(24), w * 0.5f, by + bh * 0.65f, unit * 0.045f, Color.WHITE)
    }

    fun drawRain(canvas: Canvas, w: Float, h: Float, timeSec: Float) {
        strokePaint.color = Color.argb(135, 186, 230, 253)
        strokePaint.strokeWidth = 2.4f
        for (i in 0..42) {
            val x = ((i * 89 + timeSec * 190f) % (w + 60f)) - 30f
            val y = ((i * 137 + timeSec * 620f) % (h + 60f)) - 30f
            canvas.drawLine(x, y, x - 9f, y + 22f, strokePaint)
        }
    }

    fun drawCameraEffect(canvas: Canvas, w: Float, h: Float, effect: CameraEffect) {
        when (effect) {
            CameraEffect.NONE -> Unit
            CameraEffect.WARM -> {
                fillPaint.color = Color.argb(30, 255, 179, 71)
                canvas.drawRect(0f, 0f, w, h, fillPaint)
            }
            CameraEffect.SEPIA -> {
                fillPaint.color = Color.argb(58, 161, 98, 7)
                canvas.drawRect(0f, 0f, w, h, fillPaint)
            }
            CameraEffect.VIGNETTE, CameraEffect.DOF -> {
                val radius = max(w, h) * 0.72f
                fillPaint.shader = RadialGradient(
                    w * 0.5f, h * 0.5f, radius,
                    intArrayOf(Color.TRANSPARENT, Color.argb(if (effect == CameraEffect.VIGNETTE) 130 else 80, 5, 8, 20)),
                    floatArrayOf(0.55f, 1.0f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }
        }
    }

    fun drawTitleCardOverlay(canvas: Canvas, w: Float, h: Float, title: String, progress: Float) {
        val alpha = (sin(min(1f, progress * 1.4f) * PI).toFloat().coerceIn(0.45f, 1f) * 255).toInt()
        fillPaint.color = Color.argb(180, 11, 16, 38)
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        drawCenteredWrappedText(canvas, title, w * 0.5f, h * 0.48f, w * 0.84f, min(w, h) * 0.072f, Color.argb(alpha, 255, 183, 3))
    }

    fun drawChapterBadge(canvas: Canvas, w: Float, h: Float, chapter: String) {
        val pillW = min(w * 0.72f, chapter.length * min(w, h) * 0.025f + 56f)
        val rect = RectF((w - pillW) / 2f, h * 0.42f, (w + pillW) / 2f, h * 0.52f)
        drawRR(canvas, rect.left, rect.top, rect.width(), rect.height(), 32f, Color.argb(228, 23, 31, 71), Color.rgb(255, 183, 3), 3f)
        drawCenteredWrappedText(canvas, chapter, w * 0.5f, rect.centerY(), pillW - 32f, min(w, h) * 0.038f, Color.WHITE)
    }

    fun drawSubtitle(
        canvas: Canvas,
        w: Float,
        h: Float,
        text: String,
        speaker: String,
        style: SubtitleStyle,
        progress: Float
    ) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return
        val unit = min(w, h)
        val fontSize = (unit * 0.036f).coerceIn(14f, 34f)
        val maxTextW = (w * 0.86f).coerceAtLeast(140f)
        val words = cleanText.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return

        // Length-weighted active word index synced tightly to scene playback progress
        val weights = words.map { it.length.coerceAtLeast(2).toFloat() }
        val totalW = weights.sum().coerceAtLeast(1f)
        val targetW = progress.coerceIn(0f, 0.9999f) * totalW
        var acc = 0f
        var activeIdx = words.lastIndex
        for (i in words.indices) {
            acc += weights[i]
            if (targetW < acc) {
                activeIdx = i
                break
            }
        }

        // Bold crisp CC typeface with high readability on both English & Bangla scripts
        val oldTypeface = textPaint.typeface
        val oldShadow = textPaint.color
        textPaint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.LEFT

        // Greedy balanced wrapping preserving word indices for crisp per-word coloring
        val spaceW = textPaint.measureText(" ")
        data class IndexedWord(val index: Int, val text: String, val width: Float)
        val lines = mutableListOf<MutableList<IndexedWord>>()
        var curLine = mutableListOf<IndexedWord>()
        var curW = 0f
        words.forEachIndexed { idx, word ->
            val ww = textPaint.measureText(word)
            val needed = if (curLine.isEmpty()) ww else curW + spaceW + ww
            if (curLine.isNotEmpty() && needed > maxTextW) {
                lines.add(curLine)
                curLine = mutableListOf(IndexedWord(idx, word, ww))
                curW = ww
            } else {
                curLine.add(IndexedWord(idx, word, ww))
                curW = needed
            }
        }
        if (curLine.isNotEmpty()) lines.add(curLine)

        val visibleLines = if (lines.size <= 3) lines else {
            val activeLineIdx = lines.indexOfFirst { ln -> ln.any { it.index == activeIdx } }.coerceAtLeast(0)
            val start = (activeLineIdx - 1).coerceIn(0, lines.size - 3)
            lines.subList(start, start + 3)
        }

        val widestLine = visibleLines.maxOf { ln ->
            ln.sumOf { it.width.toDouble() }.toFloat() + spaceW * (ln.size - 1).coerceAtLeast(0)
        }
        val lineH = fontSize * 1.32f
        val textBlockH = visibleLines.size * lineH
        val padX = (unit * 0.036f).coerceIn(14f, 28f)
        val padY = (unit * 0.020f).coerceIn(9f, 18f)
        val bottomMargin = h * 0.052f

        val boxW = (widestLine + padX * 2f).coerceAtMost(w * 0.94f)
        val boxH = textBlockH + padY * 2f
        val boxLeft = (w - boxW) * 0.5f
        val boxTop = (h - bottomMargin - boxH).coerceAtLeast(h * 0.66f)
        val cornerR = if (style == SubtitleStyle.PILL) boxH * 0.45f else (unit * 0.026f).coerceIn(10f, 22f)

        // Subtle dark drop shadow behind CC container for separation on bright floors/walls
        when (style) {
            SubtitleStyle.MINIMAL -> Unit
            SubtitleStyle.BOX -> {
                drawRR(canvas, boxLeft + 2f, boxTop + 4f, boxW, boxH, 6f, Color.argb(95, 0, 0, 0))
                drawRR(canvas, boxLeft, boxTop, boxW, boxH, 6f, Color.argb(232, 8, 10, 14))
            }
            SubtitleStyle.CINEMATIC -> {
                fillPaint.shader = android.graphics.LinearGradient(
                    0f, boxTop - h * 0.045f, 0f, h,
                    intArrayOf(Color.TRANSPARENT, Color.argb(215, 0, 0, 0), Color.argb(242, 0, 0, 0)),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, boxTop - h * 0.045f, w, h, fillPaint)
                fillPaint.shader = null
            }
            SubtitleStyle.KARAOKE -> {
                drawRR(canvas, boxLeft + 2f, boxTop + 4f, boxW, boxH, cornerR, Color.argb(95, 0, 0, 0))
                drawRR(canvas, boxLeft, boxTop, boxW, boxH, cornerR, Color.argb(222, 14, 18, 30), Color.argb(210, 255, 214, 10), 2.2f)
            }
            SubtitleStyle.PILL -> {
                drawRR(canvas, boxLeft + 2f, boxTop + 4f, boxW, boxH, cornerR, Color.argb(90, 0, 0, 0))
                drawRR(canvas, boxLeft, boxTop, boxW, boxH, cornerR, Color.argb(210, 12, 15, 24), Color.argb(55, 255, 255, 255), 1.2f)
            }
            SubtitleStyle.CLASSIC -> {
                drawRR(canvas, boxLeft + 2f, boxTop + 4f, boxW, boxH, cornerR, Color.argb(90, 0, 0, 0))
                drawRR(canvas, boxLeft, boxTop, boxW, boxH, cornerR, Color.argb(206, 12, 14, 20), Color.argb(48, 255, 255, 255), 1.2f)
            }
        }

        val activeColor = Color.rgb(255, 214, 10)
        val spokenColor = Color.WHITE
        val upcomingColor = Color.argb(232, 235, 240, 248)
        val useWordHighlight = style == SubtitleStyle.KARAOKE || style == SubtitleStyle.CLASSIC || style == SubtitleStyle.PILL || style == SubtitleStyle.CINEMATIC

        if (style == SubtitleStyle.MINIMAL) {
            textPaint.setShadowLayer(6f, 0f, 2f, Color.argb(230, 0, 0, 0))
        } else {
            textPaint.setShadowLayer(2f, 0f, 1f, Color.argb(140, 0, 0, 0))
        }

        var baselineY = boxTop + padY + fontSize * 0.96f
        for (ln in visibleLines) {
            val lw = ln.sumOf { it.width.toDouble() }.toFloat() + spaceW * (ln.size - 1).coerceAtLeast(0)
            var x = (w - lw) * 0.5f
            for (iw in ln) {
                textPaint.color = when {
                    useWordHighlight && iw.index == activeIdx -> activeColor
                    useWordHighlight && iw.index < activeIdx -> spokenColor
                    useWordHighlight -> upcomingColor
                    else -> Color.WHITE
                }
                canvas.drawText(iw.text, x, baselineY, textPaint)
                x += iw.width + spaceW
            }
            baselineY += lineH
        }

        textPaint.clearShadowLayer()
        textPaint.typeface = oldTypeface
        textPaint.color = oldShadow

        if (style == SubtitleStyle.KARAOKE) {
            val barPad = 14f
            val barW = (boxW - barPad * 2f).coerceAtLeast(10f)
            drawRR(canvas, boxLeft + barPad, boxTop + boxH - 6f, barW, 3.5f, 2f, Color.argb(65, 255, 255, 255))
            drawRR(canvas, boxLeft + barPad, boxTop + boxH - 6f, barW * progress.coerceIn(0f, 1f), 3.5f, 2f, activeColor)
        }
    }
}
