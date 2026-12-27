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
import com.example.engine.render.RenderPrimitives.shadeColor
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
        progress: Float,
        isFolk: Boolean = false,
        localT: Float = -1f
    ) {
        if (text.isBlank()) return
        val unit = min(w, h)
        if (isFolk) {
            val ow = BanglaFolkStyle.outlineWidth(w, h)
            val fontSize = (unit * 0.036f).coerceIn(15f, 34f)
            val maxBubW = min(w * 0.56f, unit * 0.92f).coerceAtLeast(180f)
            val padX = (unit * 0.032f).coerceIn(16f, 32f)
            val padY = (unit * 0.022f).coerceIn(12f, 24f)
            val innerW = (maxBubW - padX * 2f).coerceAtLeast(120f)

            val prevTypeface = RenderPrimitives.textPaint.typeface
            RenderPrimitives.textPaint.typeface = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
            val lines = wrapLines(text.trim(), innerW, fontSize).take(4)
            val widest = lines.maxOfOrNull { RenderPrimitives.textPaint.measureText(it) } ?: innerW
            val lineH = fontSize * 1.32f
            val bubW = (widest + padX * 2f).coerceIn(unit * 0.24f, maxBubW)
            val bubH = (lines.size * lineH + padY * 1.8f).coerceAtLeast(unit * 0.095f)
            val bx = (speakerScreenX - bubW * 0.5f).coerceIn(w * 0.04f, w * 0.96f - bubW)
            val by = h * 0.095f

            val popT = if (localT >= 0f) {
                (localT / BanglaFolkStyle.SPEECH_BUBBLE_IN_SEC).coerceIn(0f, 1f)
            } else {
                (progress * 4.2f).coerceIn(0f, 1f)
            }
            val scale = 0.85f + 0.15f * easeOutCubic(popT)
            val pivotX = bx + bubW * 0.5f
            val pivotY = by + bubH

            canvas.save()
            canvas.translate(pivotX, pivotY)
            canvas.scale(scale, scale)
            canvas.translate(-pivotX, -pivotY)

            val cornerR = (unit * 0.038f).coerceIn(16f, 30f)
            // Pure white flat rounded pill with uniform charcoal outline (zero drop shadow)
            drawRR(canvas, bx, by, bubW, bubH, cornerR, BanglaFolkStyle.SPEECH_BUBBLE_BG, BanglaFolkStyle.OUTLINE, ow)

            // Clean triangular tail pointing at speaker
            val tipX = speakerScreenX.coerceIn(bx + cornerR + 10f, bx + bubW - cornerR - 10f)
            val tailH = (unit * 0.036f).coerceIn(12f, 24f)
            val tailHalfW = (unit * 0.022f).coerceIn(9f, 16f)
            val tail = Path().apply {
                moveTo(tipX - tailHalfW, by + bubH - ow * 0.8f)
                lineTo(tipX, by + bubH + tailH)
                lineTo(tipX + tailHalfW, by + bubH - ow * 0.8f)
                close()
            }
            fillPaint.color = BanglaFolkStyle.SPEECH_BUBBLE_BG
            canvas.drawPath(tail, fillPaint)
            drawLine(canvas, tipX - tailHalfW, by + bubH - ow * 0.25f, tipX, by + bubH + tailH, BanglaFolkStyle.OUTLINE, ow)
            drawLine(canvas, tipX + tailHalfW, by + bubH - ow * 0.25f, tipX, by + bubH + tailH, BanglaFolkStyle.OUTLINE, ow)

            val displayTf = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
            var ly = by + padY + fontSize * 0.78f
            for (ln in lines) {
                drawTextAligned(
                    canvas, ln, bx + bubW * 0.5f, ly, fontSize,
                    BanglaFolkStyle.SPEECH_BUBBLE_TEXT, Paint.Align.CENTER,
                    bold = true, customTypeface = displayTf
                )
                ly += lineH
            }
            RenderPrimitives.textPaint.typeface = prevTypeface
            canvas.restore()
            return
        }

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
        val isListKind = mg.kind in setOf(MotionPanelKind.RULES, MotionPanelKind.NOTEBOOK, MotionPanelKind.BILL, MotionPanelKind.AUTO) && !mg.isPhoneMockup
        val itemCount = when {
            mg.rows.isNotEmpty() -> mg.rows.take(3).size
            mg.checklist.isNotEmpty() -> mg.checklist.take(3).size
            else -> 2
        }
        val baseCardW = min(w * 0.42f, unit * 0.52f).coerceAtLeast(210f)
        val fullCardH = min(h * 0.34f, unit * 0.42f).coerceAtLeast(160f)
        val cardW = baseCardW
        val headH = min(46f, fullCardH * 0.24f)
        val cardH = if (isListKind) {
            (headH + 22f + itemCount * 30f + if (mg.moneyBadge.isNotBlank()) 28f else 8f).coerceAtMost(fullCardH)
        } else {
            fullCardH
        }
        val cx = w - cardW - w * 0.04f
        val cy = h * 0.045f + (1f - enter) * -24f
        val accentCol = mg.panelColorHex.toInt()

        canvas.save()
        canvas.translate(cx + cardW * 0.5f, cy + cardH * 0.5f)
        canvas.scale(0.88f + 0.12f * enter, 0.88f + 0.12f * enter)
        canvas.translate(-(cx + cardW * 0.5f), -(cy + cardH * 0.5f))

        if (mg.isPhoneMockup) {
            drawPhoneMockup(canvas, cx + cardW * 0.14f, cy, cardW * 0.78f, fullCardH * 1.05f, mg, accentCol, progress)
            canvas.restore()
            return
        }

        // Soft ambient shadow & crisp card base
        drawRR(canvas, cx + 2f, cy + 5f, cardW, cardH, 16f, Color.argb(65, 10, 15, 30))
        drawRR(canvas, cx, cy, cardW, cardH, 16f, Color.argb(246, 255, 253, 248), accentCol, 2.6f)

        // Header strip with clean flat bottom seam
        canvas.save()
        canvas.clipRect(cx, cy, cx + cardW, cy + headH)
        drawRR(canvas, cx, cy, cardW, headH + 16f, 16f, accentCol)
        canvas.restore()
        drawLine(canvas, cx + 2f, cy + headH, cx + cardW - 2f, cy + headH, shadeColor(accentCol, -0.18f), 1.5f)
        val title = mg.panelTitle.ifBlank { mg.headline }.ifBlank { "SUMMARY" }
        drawTextAligned(canvas, title.take(24), cx + cardW * 0.5f, cy + headH * 0.66f, min(unit * 0.024f, 17f), Color.WHITE)

        val bodyTop = cy + headH + 8f
        val bodyH = (cardH - headH - 14f).coerceAtLeast(48f)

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

        // Punctuation & Bangla/English syllable-weighted active word index synced tightly to speech window
        val (activeIdx, _) = SpeechSyncHelper.resolveActiveWord(words, progress)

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

    // -------------------------------------------------------------------------
    // Bangla Rural Story Skill Templates & Diegetic Overlays
    // -------------------------------------------------------------------------

    /**
     * Bottom-left persistent chapter/part badge (x=3%–18%, y=78%–88%).
     */
    fun drawFolkChapterBadge(canvas: Canvas, w: Float, h: Float, chapter: String) {
        val label = chapter.trim()
        if (label.isBlank()) return
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        val unit = min(w, h)
        val fontSize = (unit * 0.029f).coerceIn(13f, 26f)
        val tf = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
        val prevTf = textPaint.typeface
        textPaint.typeface = tf
        textPaint.textSize = fontSize
        val bw = (textPaint.measureText(label) + unit * 0.056f).coerceIn(w * 0.14f, w * 0.34f)
        val bh = (h * 0.092f).coerceIn(36f, 82f)
        val bx = w * 0.03f
        val by = h * 0.785f
        val radius = (unit * 0.018f).coerceIn(8f, 16f)
        drawRR(canvas, bx, by, bw, bh, radius, BanglaFolkStyle.CHAPTER_BADGE_BG, BanglaFolkStyle.CHAPTER_BADGE_BORDER, ow * 0.95f)
        drawTextAligned(canvas, label, bx + bw * 0.5f, by + bh * 0.62f, fontSize, Color.WHITE, Paint.Align.CENTER, true, customTypeface = tf)
        textPaint.typeface = prevTf
    }

    /**
     * White scalloped thought cloud at top-right (x=62%, y=30%) holding memory text or silhouette.
     */
    fun drawThoughtCloudFlashback(
        canvas: Canvas,
        w: Float,
        h: Float,
        thoughtText: String,
        localT: Float
    ) {
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        val unit = min(w, h)
        val enter = easeOutCubic((localT / 0.38f).coerceIn(0f, 1f))
        val cx = w * 0.67f
        val cy = h * 0.28f
        val rw = min(w * 0.25f, unit * 0.42f).coerceAtLeast(110f)
        val rh = (rw * 0.62f).coerceAtLeast(70f)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(0.84f + 0.16f * enter, 0.84f + 0.16f * enter)
        canvas.translate(-cx, -cy)

        // Trailing connector dots descending toward left speaker
        drawCirc(canvas, cx - rw * 0.76f, cy + rh * 0.82f, unit * 0.015f, Color.WHITE, BanglaFolkStyle.OUTLINE, ow * 0.85f)
        drawCirc(canvas, cx - rw * 0.56f, cy + rh * 0.58f, unit * 0.023f, Color.WHITE, BanglaFolkStyle.OUTLINE, ow * 0.85f)

        // Puffy outer outline circles first, then white interior fills for seamless cloud border
        val lobes = listOf(
            Triple(-0.56f, 0.06f, 0.36f),
            Triple(-0.28f, -0.32f, 0.40f),
            Triple(0.18f, -0.34f, 0.42f),
            Triple(0.56f, 0.02f, 0.38f),
            Triple(0.32f, 0.32f, 0.36f),
            Triple(-0.24f, 0.34f, 0.36f)
        )
        for ((ox, oy, rad) in lobes) {
            drawCirc(canvas, cx + ox * rw, cy + oy * rh, rad * min(rw, rh) * 1.15f + ow, BanglaFolkStyle.OUTLINE)
        }
        drawEll(canvas, cx, cy, rw * 0.68f + ow, rh * 0.54f + ow, BanglaFolkStyle.OUTLINE)
        for ((ox, oy, rad) in lobes) {
            drawCirc(canvas, cx + ox * rw, cy + oy * rh, rad * min(rw, rh) * 1.15f, Color.WHITE)
        }
        drawEll(canvas, cx, cy, rw * 0.68f, rh * 0.54f, Color.WHITE)

        val clean = thoughtText.trim()
        if (clean.isNotEmpty()) {
            val tf = RenderPrimitives.getBanglaBodyTypeface(bold = true)
            drawCenteredWrappedText(
                canvas, clean, cx, cy, rw * 1.15f, (unit * 0.028f).coerceIn(12f, 24f),
                BanglaFolkStyle.SPEECH_BUBBLE_TEXT, bold = true, lineMult = 1.18f, customTypeface = tf
            )
        } else {
            // Subtle warm sepia flashback silhouette inside the cloud when no text provided
            drawCirc(canvas, cx, cy - rh * 0.14f, rh * 0.16f, Color.rgb(0x8B, 0x7A, 0x6A))
            drawEll(canvas, cx, cy + rh * 0.22f, rh * 0.28f, rh * 0.20f, Color.rgb(0x8B, 0x7A, 0x6A))
        }
        canvas.restore()
    }

    /**
     * Full-frame Document / Deed Close-Up: wood desk planks, angled #DDE7D4 stamp paper (width=48%),
     * circular embossed seal border, serif Bengali title/body, and animated red highlight circle.
     */
    fun drawDocumentCloseup(
        canvas: Canvas,
        w: Float,
        h: Float,
        title: String,
        body: String,
        progress: Float
    ) {
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        BanglaRuralScenePainter.drawWoodDeskTopDown(canvas, w, h, ow)

        val paperW = (w * 0.48f).coerceIn(220f, 760f)
        val paperH = (h * 0.80f).coerceIn(260f, 900f)
        val px = w * 0.5f - paperW * 0.5f
        val py = h * 0.5f - paperH * 0.5f
        val enter = easeOutCubic((progress * 3.0f).coerceIn(0f, 1f))

        canvas.save()
        canvas.translate(w * 0.5f, h * 0.5f)
        canvas.rotate(-2.4f)
        canvas.scale(0.92f + 0.08f * enter, 0.92f + 0.08f * enter)
        canvas.translate(-w * 0.5f, -h * 0.5f)

        // Subtle paper shadow on desk
        drawRR(canvas, px + ow * 2.2f, py + ow * 2.6f, paperW, paperH, 6f, Color.argb(65, 29, 25, 22))
        // Sage stamp paper
        drawRR(canvas, px, py, paperW, paperH, 6f, BanglaFolkStyle.STAMP_PAPER_BG, BanglaFolkStyle.OUTLINE, ow)

        // Decorative stamp header bar & circular seal border
        val sealR = min(paperW, paperH) * 0.105f
        val sealCx = px + paperW * 0.5f
        val sealCy = py + sealR * 1.48f
        drawCirc(canvas, sealCx, sealCy, sealR, Color.rgb(0xC9, 0xD8, 0xBE), BanglaFolkStyle.STAMP_INK, ow * 0.85f)
        drawCirc(canvas, sealCx, sealCy, sealR * 0.78f, Color.TRANSPARENT, BanglaFolkStyle.STAMP_INK, ow * 0.5f)
        val docTfBold = RenderPrimitives.getBanglaDocumentTypeface(bold = true)
        val docTf = RenderPrimitives.getBanglaDocumentTypeface(bold = false)
        drawTextAligned(canvas, "দলিল", sealCx, sealCy + sealR * 0.28f, sealR * 0.62f, BanglaFolkStyle.STAMP_INK, customTypeface = docTfBold)

        val displayTitle = title.ifBlank { "জমির দলিল ও অঙ্গীকারনামা" }
        drawCenteredWrappedText(
            canvas, displayTitle, px + paperW * 0.5f, sealCy + sealR * 1.62f,
            paperW * 0.84f, (min(w, h) * 0.036f).coerceIn(15f, 30f),
            BanglaFolkStyle.STAMP_INK, bold = true, lineMult = 1.15f, customTypeface = docTfBold
        )

        // Divider line
        val divY = sealCy + sealR * 2.38f
        drawLine(canvas, px + paperW * 0.10f, divY, px + paperW * 0.90f, divY, BanglaFolkStyle.STAMP_INK, ow * 0.6f)

        val displayBody = body.ifBlank { "এই দলিল মূলে নিম্নবর্ণিত সম্পত্তি ও অধিকার সংরক্ষিত রহিল।" }
        val bodyY = divY + paperH * 0.18f
        drawCenteredWrappedText(
            canvas, displayBody, px + paperW * 0.5f, bodyY,
            paperW * 0.82f, (min(w, h) * 0.028f).coerceIn(12f, 24f),
            BanglaFolkStyle.STAMP_INK, bold = false, lineMult = 1.28f, customTypeface = docTf
        )

        // Ruled signature lines near bottom
        val lineStart = px + paperW * 0.12f
        val lineEnd = px + paperW * 0.88f
        for (i in 0..1) {
            val ly = py + paperH * (0.70f + i * 0.08f)
            drawLine(canvas, lineStart, ly, lineEnd, ly, Color.argb(120, 0x1B, 0x2E, 0x22), ow * 0.45f)
        }
        drawTextAligned(canvas, "স্বাক্ষর", px + paperW * 0.28f, py + paperH * 0.89f, min(w, h) * 0.022f, BanglaFolkStyle.STAMP_INK, customTypeface = docTf)
        drawTextAligned(canvas, "সিলমোহর", px + paperW * 0.72f, py + paperH * 0.89f, min(w, h) * 0.022f, BanglaFolkStyle.STAMP_INK, customTypeface = docTf)

        // Animated red hand-drawn circle highlight sweeping over key clause
        val sweep = ((progress - 0.12f) / 0.52f).coerceIn(0f, 1f) * 360f
        if (sweep > 5f) {
            val oval = RectF(
                px + paperW * 0.12f,
                bodyY - paperH * 0.095f,
                px + paperW * 0.88f,
                bodyY + paperH * 0.095f
            )
            strokePaint.color = BanglaFolkStyle.HIGHLIGHT_RED
            strokePaint.strokeWidth = (ow * 1.45f).coerceAtLeast(3.5f)
            canvas.drawArc(oval, -165f, sweep, false, strokePaint)
        }
        canvas.restore()
    }

    /**
     * Kinetic Time-Jump Counter: dimmed backdrop (alpha=0.65), giant bold #F5C642 Bengali numerals
     * interpolating yearFrom -> yearTo with crisp #1D1916 outline stroke.
     */
    fun drawKineticYearCounter(
        canvas: Canvas,
        w: Float,
        h: Float,
        yearFrom: String,
        yearTo: String,
        caption: String,
        progress: Float
    ) {
        fillPaint.color = Color.argb((0.65f * 255).toInt(), 0x0D, 0x0E, 0x12)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        val y0 = BanglaFolkStyle.parseFlexibleYear(yearFrom) ?: 2021
        val y1 = BanglaFolkStyle.parseFlexibleYear(yearTo) ?: (y0 + 4)
        val eased = easeOutCubic(((progress - 0.08f) / 0.68f).coerceIn(0f, 1f))
        val curYear = (y0 + (y1 - y0) * eased).toInt()
        val label = BanglaFolkStyle.toBengaliDigits(curYear.toString())

        val unit = min(w, h)
        val tf = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
        val fontSize = (unit * 0.25f).coerceIn(58f, 220f)
        val prevTf = textPaint.typeface
        textPaint.typeface = tf
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.CENTER

        val cy = h * 0.50f + fontSize * 0.30f
        // Outline stroke pass
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeWidth = (unit * 0.018f).coerceIn(5f, 16f)
        textPaint.strokeJoin = Paint.Join.ROUND
        textPaint.color = BanglaFolkStyle.OUTLINE
        canvas.drawText(label, w * 0.5f, cy, textPaint)

        // Bright golden fill pass
        textPaint.style = Paint.Style.FILL
        textPaint.color = BanglaFolkStyle.KINETIC_YEAR_YELLOW
        canvas.drawText(label, w * 0.5f, cy, textPaint)
        textPaint.typeface = prevTf

        // Subtitle / caption below year
        val cleanCap = caption.trim()
        if (cleanCap.isNotEmpty()) {
            drawCenteredWrappedText(
                canvas, cleanCap, w * 0.5f, h * 0.72f, w * 0.78f,
                (unit * 0.042f).coerceIn(16f, 36f), Color.WHITE,
                bold = true, customTypeface = RenderPrimitives.getBanglaBodyTypeface(bold = true)
            )
        }
    }

    /**
     * Overhead Prop Close-Up: wood planks + centered ceramic plate with hilsa fish & rice,
     * OR sealed cream envelope when props/text ask for envelope/letter.
     */
    fun drawOverheadPlateProp(
        canvas: Canvas,
        w: Float,
        h: Float,
        props: List<String>,
        textHint: String,
        progress: Float
    ) {
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        BanglaRuralScenePainter.drawWoodDeskTopDown(canvas, w, h, ow)

        val joined = (props.joinToString(" ") + " " + textHint).lowercase()
        val isEnvelope = "envelope" in joined || "letter" in joined || "চিঠি" in joined || "খাম" in joined
        val unit = min(w, h)
        val cx = w * 0.5f
        val cy = h * 0.50f
        val scale = 0.96f + 0.06f * easeOutCubic(progress)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-cx, -cy)

        if (isEnvelope) {
            BanglaRuralScenePainter.drawEnvelopeProp(canvas, cx, cy, unit * 0.56f, ow * 1.15f)
        } else {
            val r = unit * 0.30f
            // White ceramic plate with subtle rim
            drawCirc(canvas, cx, cy, r, Color.WHITE, BanglaFolkStyle.OUTLINE, ow * 1.15f)
            drawCirc(canvas, cx, cy, r * 0.80f, Color.rgb(0xF3, 0xF5, 0xF7), Color.rgb(0xB8, 0xC4, 0xD0), ow * 0.7f)
            // Steamed rice mound
            drawEll(canvas, cx - r * 0.16f, cy + r * 0.04f, r * 0.44f, r * 0.38f, Color.rgb(0xFA, 0xF8, 0xEE), BanglaFolkStyle.OUTLINE, ow * 0.7f)
            // Golden hilsa fish slice
            val fishPts = floatArrayOf(
                cx + r * 0.05f, cy - r * 0.18f,
                cx + r * 0.48f, cy - r * 0.02f,
                cx + r * 0.52f, cy + r * 0.28f,
                cx + r * 0.10f, cy + r * 0.24f
            )
            RenderPrimitives.drawPoly(canvas, fishPts, Color.rgb(0xD9, 0x8F, 0x3A), BanglaFolkStyle.OUTLINE, ow * 0.9f)
            drawEll(canvas, cx + r * 0.28f, cy + r * 0.08f, r * 0.12f, r * 0.09f, Color.rgb(0xF4, 0xC8, 0x7A))
            // Red chili & lemon wedge
            drawCirc(canvas, cx - r * 0.34f, cy - r * 0.26f, r * 0.11f, Color.rgb(0xD8, 0xDF, 0x5A), BanglaFolkStyle.OUTLINE, ow * 0.7f)
            drawEll(canvas, cx + r * 0.06f, cy + r * 0.40f, r * 0.16f, r * 0.05f, BanglaFolkStyle.HIGHLIGHT_RED, BanglaFolkStyle.OUTLINE, ow * 0.65f)
        }
        canvas.restore()
    }

    /**
     * Mystery Silhouette: dark purple starry sky, solid black figure with glowing yellow eyes + `?` on torso at x=68%.
     */
    fun drawSilhouetteMystery(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        textHint: String
    ) {
        val topCol = Color.rgb(0x18, 0x10, 0x2C)
        val botCol = Color.rgb(0x2E, 0x1E, 0x4E)
        RenderPrimitives.drawGradientRect(canvas, 0f, 0f, w, h, topCol, botCol)

        // Twinkling stars
        for (i in 0..32) {
            val sx = ((i * 197 + 19) % 980) / 1000f * w + w * 0.01f
            val sy = ((i * 131 + 29) % 680) / 1000f * h + h * 0.02f
            val tw = 0.45f + 0.55f * sin(t * 2.2f + i * 1.1f)
            drawCirc(canvas, sx, sy, 1.4f + (i % 3) * 0.8f, Color.argb((tw * 235).toInt(), 255, 248, 210))
        }

        val unit = min(w, h)
        val fx = w * 0.68f
        val groundY = h * 0.88f
        // Subtle purple-amber floor band
        RenderPrimitives.fillRect(canvas, 0f, groundY - unit * 0.04f, w, h - groundY + unit * 0.04f, Color.rgb(0x16, 0x0F, 0x26))

        // Backlight rim halo behind figure
        fillPaint.shader = RadialGradient(
            fx, groundY - unit * 0.34f, unit * 0.34f,
            intArrayOf(Color.argb(95, 0xF5, 0xC6, 0x42), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(fx, groundY - unit * 0.34f, unit * 0.34f, fillPaint)
        fillPaint.shader = null

        val silCol = Color.rgb(0x0B, 0x0A, 0x0F)
        // Legs + torso + shoulders + head
        drawRR(canvas, fx - unit * 0.095f, groundY - unit * 0.24f, unit * 0.075f, unit * 0.24f, 12f, silCol)
        drawRR(canvas, fx + unit * 0.020f, groundY - unit * 0.24f, unit * 0.075f, unit * 0.24f, 12f, silCol)
        drawRR(canvas, fx - unit * 0.145f, groundY - unit * 0.50f, unit * 0.29f, unit * 0.30f, 28f, silCol)
        drawCirc(canvas, fx, groundY - unit * 0.59f, unit * 0.12f, silCol)

        // Glowing yellow eyes
        val eyePulse = 0.82f + 0.18f * sin(t * 3.5f)
        val eyeCol = Color.argb((eyePulse * 255).toInt(), 0xF5, 0xC6, 0x42)
        drawEll(canvas, fx - unit * 0.042f, groundY - unit * 0.595f, unit * 0.020f, unit * 0.013f, eyeCol)
        drawEll(canvas, fx + unit * 0.042f, groundY - unit * 0.595f, unit * 0.020f, unit * 0.013f, eyeCol)

        // Bold `?` on torso
        drawTextAligned(
            canvas, "?", fx, groundY - unit * 0.30f, unit * 0.17f,
            BanglaFolkStyle.KINETIC_YEAR_YELLOW, Paint.Align.CENTER, bold = true,
            customTypeface = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
        )

        if (textHint.isNotBlank()) {
            drawCenteredWrappedText(
                canvas, textHint, w * 0.30f, h * 0.44f, w * 0.42f,
                (unit * 0.042f).coerceIn(16f, 34f), Color.WHITE,
                bold = true, customTypeface = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
            )
        }
    }

    /**
     * Starry Navy Outro / End-Card: #0D1A3D -> #23407A gradient, scrolling filmstrip at top (y=3%–18%),
     * portrait card + CTA question, smartphone call graphic, Subscribe + pulsing gold Bell icon, 2-line quote.
     */
    fun drawEndCardOutro(
        canvas: Canvas,
        w: Float,
        h: Float,
        quote: String,
        cta: String,
        t: Float
    ) {
        val ow = BanglaFolkStyle.outlineWidth(w, h)
        val unit = min(w, h)
        RenderPrimitives.drawGradientRect(
            canvas, 0f, 0f, w, h,
            BanglaFolkStyle.END_CARD_NAVY_TOP, BanglaFolkStyle.END_CARD_NAVY_BOTTOM
        )

        // Twinkling stars
        for (i in 0..38) {
            val sx = ((i * 211 + 17) % 980) / 1000f * w + w * 0.01f
            val sy = ((i * 157 + 19) % 920) / 1000f * h + h * 0.04f
            val tw = 0.40f + 0.60f * sin(t * 2.4f + i * 0.9f)
            drawCirc(canvas, sx, sy, 1.3f + (i % 3) * 0.85f, Color.argb((tw * 235).toInt(), 255, 250, 224))
        }

        // Scrolling horizontal filmstrip strip at top (y=3%–18%)
        val stripY = h * 0.03f
        val stripH = h * 0.15f
        RenderPrimitives.fillRect(canvas, 0f, stripY, w, stripH, Color.rgb(0x0B, 0x0E, 0x16))
        val cellW = stripH * 1.48f
        val scrollOffset = (t * unit * 0.09f) % cellW
        var fx = -scrollOffset
        var idx = 0
        while (fx < w + cellW) {
            // Sprocket holes top & bottom
            drawRR(canvas, fx + cellW * 0.15f, stripY + stripH * 0.07f, cellW * 0.16f, stripH * 0.08f, 2f, Color.WHITE)
            drawRR(canvas, fx + cellW * 0.65f, stripY + stripH * 0.07f, cellW * 0.16f, stripH * 0.08f, 2f, Color.WHITE)
            drawRR(canvas, fx + cellW * 0.15f, stripY + stripH * 0.85f, cellW * 0.16f, stripH * 0.08f, 2f, Color.WHITE)
            drawRR(canvas, fx + cellW * 0.65f, stripY + stripH * 0.85f, cellW * 0.16f, stripH * 0.08f, 2f, Color.WHITE)
            // Tiny filmstrip frame preview color chips
            val frameCol = when (idx % 4) {
                0 -> BanglaFolkStyle.SKY_DAY_TOP
                1 -> BanglaFolkStyle.SKY_SUNSET_MID
                2 -> BanglaFolkStyle.SKY_NIGHT_BOTTOM
                else -> BanglaFolkStyle.GROUND_DAY
            }
            drawRR(canvas, fx + 4f, stripY + stripH * 0.21f, cellW - 8f, stripH * 0.58f, 4f, frameCol)
            fx += cellW
            idx++
        }

        // Left portrait card + minimal silhouette
        val cardW = w * 0.18f
        val cardH = h * 0.28f
        val cardX = w * 0.09f
        val cardY = h * 0.26f
        drawRR(canvas, cardX, cardY, cardW, cardH, 14f, Color.rgb(0x1E, 0x32, 0x62), BanglaFolkStyle.CHAPTER_BADGE_BORDER, ow)
        drawCirc(canvas, cardX + cardW * 0.5f, cardY + cardH * 0.36f, min(cardW, cardH) * 0.18f, BanglaFolkStyle.SKIN_DEFAULT, BanglaFolkStyle.OUTLINE, ow * 0.7f)
        drawRR(canvas, cardX + cardW * 0.22f, cardY + cardH * 0.56f, cardW * 0.56f, cardH * 0.30f, 16f, Color.rgb(0x6B, 0x7D, 0x5C), BanglaFolkStyle.OUTLINE, ow * 0.7f)

        // Center CTA question
        val displayTf = RenderPrimitives.getBanglaDisplayTypeface(bold = true)
        val bodyTf = RenderPrimitives.getBanglaBodyTypeface(bold = true)
        val ctaLabel = cta.ifBlank { "এই গল্পটি আপনার কেমন লাগলো?" }
        drawCenteredWrappedText(
            canvas, ctaLabel, w * 0.50f, h * 0.38f, w * 0.42f,
            (unit * 0.044f).coerceIn(16f, 36f), Color.WHITE,
            bold = true, lineMult = 1.18f, customTypeface = displayTf
        )

        // Right smartphone call graphic
        val phW = w * 0.13f
        val phH = h * 0.28f
        val phX = w * 0.78f
        val phY = h * 0.26f
        drawRR(canvas, phX, phY, phW, phH, 18f, Color.rgb(0x11, 0x18, 0x27), Color.rgb(0x94, 0xA3, 0xB8), ow)
        drawRR(canvas, phX + 6f, phY + 12f, phW - 12f, phH - 24f, 12f, Color.rgb(0x1E, 0x29, 0x3B))
        drawCirc(canvas, phX + phW * 0.5f, phY + phH * 0.42f, min(phW, phH) * 0.19f, Color.rgb(0x22, 0xC5, 0x5E))
        drawCirc(canvas, phX + phW * 0.5f, phY + phH * 0.74f, min(phW, phH) * 0.14f, BanglaFolkStyle.HIGHLIGHT_RED)

        // Subscribe button + pulsing gold bell icon
        val btnW = min(w * 0.26f, unit * 0.46f).coerceAtLeast(130f)
        val btnH = (unit * 0.088f).coerceAtLeast(36f)
        val btnX = w * 0.50f - btnW * 0.58f
        val btnY = h * 0.57f
        drawRR(canvas, btnX, btnY, btnW, btnH, btnH * 0.5f, BanglaFolkStyle.SUBSCRIBE_BTN_GREY, Color.WHITE, ow * 0.8f)
        drawTextAligned(canvas, "সাবস্ক্রাইব করুন", btnX + btnW * 0.5f, btnY + btnH * 0.64f, btnH * 0.40f, Color.WHITE, customTypeface = displayTf)

        val bellPulse = 1f + 0.12f * sin(t * 5.2f)
        val bellCx = btnX + btnW + btnH * 0.85f
        val bellCy = btnY + btnH * 0.5f
        canvas.save()
        canvas.translate(bellCx, bellCy)
        canvas.scale(bellPulse, bellPulse)
        drawCirc(canvas, 0f, 0f, btnH * 0.52f, BanglaFolkStyle.SUBSCRIBE_BELL_GOLD, BanglaFolkStyle.OUTLINE, ow * 0.8f)
        // Simple bell dome
        drawEll(canvas, 0f, 1f, btnH * 0.22f, btnH * 0.24f, BanglaFolkStyle.OUTLINE)
        drawRR(canvas, -btnH * 0.27f, btnH * 0.12f, btnH * 0.54f, btnH * 0.08f, 3f, BanglaFolkStyle.OUTLINE)
        canvas.restore()

        // 2-line moral quote at bottom
        val quoteLabel = quote.ifBlank { "সম্পর্ক ভেঙে গেলেও ভালোবাসার স্মৃতি কখনো মরে না।\nপরবর্তী পর্ব দেখতে সাথেই থাকুন।" }
        drawCenteredWrappedText(
            canvas, quoteLabel, w * 0.50f, h * 0.80f, w * 0.82f,
            (unit * 0.036f).coerceIn(14f, 30f), BanglaFolkStyle.KINETIC_YEAR_YELLOW,
            bold = true, lineMult = 1.24f, customTypeface = bodyTf
        )
    }
}
