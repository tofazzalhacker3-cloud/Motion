package com.example.engine.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal object RenderPrimitives {

    val outlineColor: Int = Color.rgb(38, 50, 56) // #263238

    @Volatile private var displayTypeface: Typeface? = null
    @Volatile private var bodyTypeface: Typeface? = null
    @Volatile private var documentTypeface: Typeface? = null
    @Volatile private var fontsInitialized: Boolean = false

    /**
     * Loads bundled Bengali storytelling fonts (`Hind Siliguri`, `Noto Sans Bengali`, `Noto Serif Bengali`).
     * Safe to call repeatedly; gracefully falls back to system typefaces in JVM tests.
     */
    fun initFonts(context: Context) {
        if (fontsInitialized) return
        fontsInitialized = true
        runCatching { displayTypeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) }
        runCatching { bodyTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) }
        runCatching { documentTypeface = ResourcesCompat.getFont(context, R.font.noto_serif_bengali) }
    }

    fun getBanglaDisplayTypeface(bold: Boolean = true): Typeface {
        val base = displayTypeface ?: bodyTypeface ?: Typeface.SANS_SERIF
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun getBanglaBodyTypeface(bold: Boolean = false): Typeface {
        val base = bodyTypeface ?: displayTypeface ?: Typeface.SANS_SERIF
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun getBanglaDocumentTypeface(bold: Boolean = false): Typeface {
        val base = documentTypeface ?: Typeface.SERIF
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    val fillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val strokePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val textPaint: TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

    fun easeOutCubic(t: Float): Float {
        val x = clamp01(t)
        val inv = 1f - x
        return 1f - inv * inv * inv
    }

    fun easeInOut(t: Float): Float {
        val x = clamp01(t)
        return 0.5f - 0.5f * cos(x * PI.toFloat())
    }

    /**
     * Port of HTML `mxShade(col, amt)` — darkens (negative) or brightens (positive) RGB channels.
     * Supports both fractional (-0.5..0.5 -> scaled by 255) and 0..255 offsets if magnitude > 1.
     */
    fun shadeColor(argb: Int, amt: Float): Int {
        val delta = if (kotlin.math.abs(amt) <= 1.2f) (amt * 255f).roundToInt() else amt.roundToInt()
        val a = Color.alpha(argb)
        val r = (Color.red(argb) + delta).coerceIn(0, 255)
        val g = (Color.green(argb) + delta).coerceIn(0, 255)
        val b = (Color.blue(argb) + delta).coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    fun withAlpha(argb: Int, alphaFrac: Float): Int {
        val a = (Color.alpha(argb) * clamp01(alphaFrac)).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val f = clamp01(t)
        val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * f).roundToInt()
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).roundToInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).roundToInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).roundToInt()
        return Color.argb(a, r, g, b)
    }

    fun drawGradientRect(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        topColor: Int,
        bottomColor: Int,
        horizontal: Boolean = false
    ) {
        fillPaint.shader = if (horizontal) {
            LinearGradient(left, top, right, top, topColor, bottomColor, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(left, top, left, bottom, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(left, top, right, bottom, fillPaint)
        fillPaint.shader = null
    }

    fun drawGradient3Rect(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        topColor: Int,
        midColor: Int,
        bottomColor: Int
    ) {
        fillPaint.shader = LinearGradient(
            left, top, left, bottom,
            intArrayOf(topColor, midColor, bottomColor),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(left, top, right, bottom, fillPaint)
        fillPaint.shader = null
    }

    fun fillRect(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        fillPaint.color = color
        canvas.drawRect(x, y, x + w, y + h, fillPaint)
    }

    fun drawRR(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
        fillColor: Int,
        strokeColor: Int? = null,
        strokeWidth: Float = 2.5f
    ) {
        val rect = RectF(x, y, x + w, y + h)
        fillPaint.color = fillColor
        canvas.drawRoundRect(rect, r, r, fillPaint)
        if (strokeColor != null && strokeWidth > 0f) {
            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth
            canvas.drawRoundRect(rect, r, r, strokePaint)
        }
    }

    fun strokeRR(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, r: Float, strokeColor: Int, strokeWidth: Float) {
        strokePaint.color = strokeColor
        strokePaint.strokeWidth = strokeWidth
        canvas.drawRoundRect(RectF(x, y, x + w, y + h), r, r, strokePaint)
    }

    fun drawCirc(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        fillColor: Int,
        strokeColor: Int? = null,
        strokeWidth: Float = 2.5f
    ) {
        fillPaint.color = fillColor
        canvas.drawCircle(cx, cy, r, fillPaint)
        if (strokeColor != null && strokeWidth > 0f) {
            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth
            canvas.drawCircle(cx, cy, r, strokePaint)
        }
    }

    fun drawEll(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        fillColor: Int,
        strokeColor: Int? = null,
        strokeWidth: Float = 2.5f,
        rotDeg: Float = 0f
    ) {
        val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
        if (rotDeg != 0f) {
            canvas.save()
            canvas.rotate(rotDeg, cx, cy)
        }
        fillPaint.color = fillColor
        canvas.drawOval(rect, fillPaint)
        if (strokeColor != null && strokeWidth > 0f) {
            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth
            canvas.drawOval(rect, strokePaint)
        }
        if (rotDeg != 0f) canvas.restore()
    }

    fun drawLine(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        strokePaint.color = color
        strokePaint.strokeWidth = width
        canvas.drawLine(x1, y1, x2, y2, strokePaint)
    }

    fun drawPoly(
        canvas: Canvas,
        pts: FloatArray,
        fillColor: Int,
        strokeColor: Int? = null,
        strokeWidth: Float = 2.5f
    ) {
        if (pts.size < 6) return
        val path = Path()
        path.moveTo(pts[0], pts[1])
        var i = 2
        while (i + 1 < pts.size) {
            path.lineTo(pts[i], pts[i + 1])
            i += 2
        }
        path.close()
        fillPaint.color = fillColor
        canvas.drawPath(path, fillPaint)
        if (strokeColor != null && strokeWidth > 0f) {
            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth
            canvas.drawPath(path, strokePaint)
        }
    }

    fun drawTextAligned(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        align: Paint.Align = Paint.Align.CENTER,
        bold: Boolean = true,
        shadowColor: Int = Color.TRANSPARENT,
        shadowRadius: Float = 0f,
        customTypeface: Typeface? = null
    ) {
        if (text.isBlank()) return
        textPaint.typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textPaint.textSize = size
        textPaint.color = color
        textPaint.textAlign = align
        if (shadowRadius > 0f && shadowColor != Color.TRANSPARENT) {
            textPaint.setShadowLayer(shadowRadius, 0f, 0f, shadowColor)
        } else {
            textPaint.clearShadowLayer()
        }
        canvas.drawText(text, x, y, textPaint)
        textPaint.clearShadowLayer()
    }

    fun drawCenteredWrappedText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        maxWidth: Float,
        fontSize: Float,
        color: Int,
        bold: Boolean = true,
        lineMult: Float = 1.12f,
        customTypeface: Typeface? = null
    ) {
        if (text.isBlank()) return
        textPaint.typeface = customTypeface ?: Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textPaint.color = color
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.LEFT
        val safeW = maxWidth.toInt().coerceAtLeast(60)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, safeW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, lineMult)
            .build()
        canvas.save()
        canvas.translate(cx - safeW / 2f, cy - layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
    }

    fun wrapLines(text: String, maxWidth: Float, fontSize: Float): List<String> {
        if (text.isBlank()) return emptyList()
        textPaint.textSize = fontSize
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            val test = if (current.isEmpty()) w else "${current} $w"
            if (textPaint.measureText(test) <= maxWidth || current.isEmpty()) {
                current = StringBuilder(test)
            } else {
                lines.add(current.toString())
                current = StringBuilder(w)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    fun sinPulse(t: Float, speed: Float, minVal: Float = 0f, maxVal: Float = 1f): Float {
        val norm = 0.5f + 0.5f * sin(t * speed)
        return minVal + (maxVal - minVal) * norm
    }
}
