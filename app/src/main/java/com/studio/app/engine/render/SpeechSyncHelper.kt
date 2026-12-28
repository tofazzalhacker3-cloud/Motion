package com.studio.app.engine.render

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Shared speech-window & punctuation-weighted CC timing math.
 * Used identically by MotionGraphicsRenderer, MotionXRenderer, and unit tests
 * so Compose Live Preview and Hardware MP4 Export stay locked to the audio waveform.
 */
object SpeechSyncHelper {

    fun computeSpeechProgress(
        localT: Float,
        durationSec: Float,
        speechStartSec: Float,
        speechEndSec: Float
    ): Float {
        val dur = durationSec.coerceAtLeast(0.1f)
        return if (speechStartSec >= 0f && speechEndSec > speechStartSec + 0.08f) {
            val start = speechStartSec.coerceIn(0f, dur)
            val end = speechEndSec.coerceIn(start + 0.08f, dur)
            ((localT - start) / (end - start)).coerceIn(0f, 1f)
        } else {
            (localT / dur).coerceIn(0f, 1f)
        }
    }

    fun computeWordWeights(words: List<String>): FloatArray {
        if (words.isEmpty()) return FloatArray(0)
        val out = FloatArray(words.size)
        for (i in words.indices) {
            val raw = words[i]
            var baseChars = 0f
            var hasBangla = false
            for (ch in raw) {
                when {
                    ch in '\u0980'..'\u09FF' -> {
                        hasBangla = true
                        val isCombining = ch in '\u09BC'..'\u09CD' || ch == '\u09D7' || ch in '\u0981'..'\u0983'
                        baseChars += if (isCombining) 0.42f else 1.0f
                    }
                    ch.isLetterOrDigit() -> baseChars += 1.0f
                }
            }
            val lenFactor = if (hasBangla) {
                max(1.0f, baseChars.pow(0.76f) * 1.18f)
            } else {
                max(0.85f, baseChars.pow(0.72f))
            }
            val pauseBonus = when {
                raw.endsWith("...") || raw.endsWith("…") -> 2.15f
                raw.endsWith("।") || raw.endsWith(".") || raw.endsWith("?") || raw.endsWith("!") -> 1.75f
                raw.endsWith(";") || raw.endsWith(":") || raw.endsWith("—") || raw.endsWith("–") -> 1.10f
                raw.endsWith(",") -> 0.78f
                else -> 0f
            }
            val effectivePause = if (i == words.lastIndex) pauseBonus * 0.25f else pauseBonus
            out[i] = (lenFactor + effectivePause).coerceAtLeast(0.75f)
        }
        return out
    }

    fun resolveActiveWord(words: List<String>, speechProgress: Float): Pair<Int, Float> {
        if (words.isEmpty()) return 0 to 0f
        if (words.size == 1) return 0 to speechProgress.coerceIn(0f, 1f)
        val weights = computeWordWeights(words)
        val totalW = weights.sum().coerceAtLeast(0.01f)
        val targetW = speechProgress.coerceIn(0f, 0.9999f) * totalW
        var acc = 0f
        for (i in words.indices) {
            val w = weights[i]
            if (targetW < acc + w || i == words.lastIndex) {
                val frac = ((targetW - acc) / w.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                return i to frac
            }
            acc += w
        }
        return words.lastIndex to 1f
    }

    fun resolvePhraseWindow(words: List<String>, activeIdx: Int, maxWords: Int = 8): IntRange {
        if (words.size <= maxWords) return 0..words.lastIndex
        val chunks = mutableListOf<IntRange>()
        var start = 0
        while (start < words.size) {
            var end = min(words.lastIndex, start + maxWords - 1)
            if (end < words.lastIndex) {
                val minBreak = start + (maxWords / 2).coerceAtLeast(2)
                var bestBreak = -1
                for (k in end downTo minBreak) {
                    val w = words[k]
                    if (w.endsWith("।") || w.endsWith(".") || w.endsWith("?") || w.endsWith("!") ||
                        w.endsWith(",") || w.endsWith(";") || w.endsWith(":") || w.endsWith("—")
                    ) {
                        bestBreak = k
                        break
                    }
                }
                if (bestBreak >= 0) end = bestBreak
            }
            chunks.add(start..end)
            start = end + 1
        }
        return chunks.firstOrNull { activeIdx in it } ?: chunks.last()
    }
}
