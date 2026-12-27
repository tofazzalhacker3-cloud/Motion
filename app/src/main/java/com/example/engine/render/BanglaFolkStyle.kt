package com.example.engine.render

import android.graphics.Color
import com.example.model.TimeOfDay
import kotlin.math.min

/**
 * Exact design tokens & layout helpers from the Bangla Rural Emotional Story Cartoon skill.
 * Uniform charcoal-black outlines (~4px at 1080p), flat cel fills, atmospheric Day/Sunset/Night/Storm palettes.
 */
internal object BanglaFolkStyle {

    // Core outlines & ink
    val OUTLINE = Color.rgb(0x1D, 0x19, 0x16)       // #1D1916
    val OUTLINE_SOFT = Color.rgb(0x2E, 0x27, 0x23)  // #2E2723

    // Sky & atmosphere palettes
    val SKY_DAY_TOP = Color.rgb(0x9A, 0xD0, 0xEA)
    val SKY_DAY_BOTTOM = Color.rgb(0xE7, 0xF5, 0xFA)
    val SKY_SUNSET_TOP = Color.rgb(0x8B, 0x52, 0x96)
    val SKY_SUNSET_MID = Color.rgb(0xD4, 0x7E, 0x87)
    val SKY_SUNSET_BOTTOM = Color.rgb(0xF6, 0xBA, 0x75)
    val SKY_NIGHT_TOP = Color.rgb(0x14, 0x1D, 0x36)
    val SKY_NIGHT_BOTTOM = Color.rgb(0x2A, 0x36, 0x59)
    val SKY_STORM_TOP = Color.rgb(0x1C, 0x24, 0x30)
    val SKY_STORM_BOTTOM = Color.rgb(0x3B, 0x47, 0x56)

    // Rural environment & architecture
    val GROUND_DAY = Color.rgb(0xC4, 0xA6, 0x7A)
    val GROUND_SUNSET = Color.rgb(0xB8, 0x82, 0x62)
    val GROUND_NIGHT = Color.rgb(0x5E, 0x5B, 0x61)
    val GROUND_STORM = Color.rgb(0x6C, 0x6A, 0x6E)
    val GRASS_DAY = Color.rgb(0x79, 0xAF, 0x66)
    val GRASS_DARK = Color.rgb(0x4B, 0x6F, 0x46)
    val TREE_CANOPY = Color.rgb(0x55, 0x94, 0x49)
    val TREE_TRUNK = Color.rgb(0x75, 0x52, 0x36)
    val MANGO_YELLOW = Color.rgb(0xF0, 0xAE, 0x3E)
    val BAMBOO_WALL = Color.rgb(0xA8, 0x96, 0x7A)
    val TIN_ROOF = Color.rgb(0x84, 0x8A, 0x90)
    val TIN_ROOF_DARK = Color.rgb(0x63, 0x68, 0x6E)
    val WOOD_FENCE = Color.rgb(0x9E, 0x78, 0x52)
    val INTERIOR_WALL_WARM = Color.rgb(0xB5, 0x93, 0x69)
    val INTERIOR_WALL_BLUE = Color.rgb(0x5B, 0x73, 0x94)
    val INTERIOR_WALL_TEAL = Color.rgb(0xA9, 0xCF, 0xD4)
    val FLOOR_WOOD = Color.rgb(0x8F, 0x65, 0x3E)
    val FLOOR_WOOD_SEAM = Color.rgb(0x6E, 0x4E, 0x34)
    val RIVER_BLUE = Color.rgb(0x59, 0xA9, 0xCC)
    val RIVER_NIGHT = Color.rgb(0x34, 0x59, 0x73)
    val GHAT_STONE = Color.rgb(0xC7, 0xBA, 0xAB)
    val BOAT_WOOD = Color.rgb(0x8E, 0x63, 0x3C)

    // Props
    val KALASH_CLAY = Color.rgb(0x9A, 0x5C, 0x38)
    val LANTERN_GLOW = Color.rgb(0xF5, 0xC8, 0x52)
    val TRUNK_SLATE_BLUE = Color.rgb(0x5C, 0x8C, 0xA8)
    val MAT_STRAW = Color.rgb(0xC9, 0xAE, 0x74)
    val ENVELOPE_CREAM = Color.rgb(0xF2, 0xE6, 0xC9)

    // Character tones
    val SKIN_DEFAULT = Color.rgb(0xF3, 0xC9, 0xA3)
    val SKIN_WARM = Color.rgb(0xE8, 0xB9, 0x8F)
    val SKIN_ELDER = Color.rgb(0xE0, 0xBA, 0x96)
    val HAIR_BLACK = Color.rgb(0x1E, 0x1B, 0x18)
    val HAIR_GREY = Color.rgb(0xA0, 0xA0, 0xA4)
    val CHEEK_BLUSH = Color.argb(90, 0xE8, 0x8A, 0x8A) // rgba(232,138,138,0.35)
    val TEAR_BLUE = Color.rgb(0x5C, 0xC0, 0xF5)
    val GAMCHA_RED = Color.rgb(0xC9, 0x40, 0x39)
    val SAREE_GOLD_TRIM = Color.rgb(0xD9, 0xA9, 0x43)

    // UI, Overlays & End Card
    val SPEECH_BUBBLE_BG = Color.WHITE
    val SPEECH_BUBBLE_TEXT = Color.rgb(0x1E, 0x1B, 0x18)
    val STAMP_PAPER_BG = Color.rgb(0xDD, 0xE7, 0xD4)
    val STAMP_INK = Color.rgb(0x1B, 0x2E, 0x22)
    val HIGHLIGHT_RED = Color.rgb(0xD1, 0x34, 0x2F)
    val CHAPTER_BADGE_BG = Color.rgb(0x1D, 0x28, 0x42)
    val CHAPTER_BADGE_BORDER = Color.rgb(0xD9, 0xA9, 0x43)
    val KINETIC_YEAR_YELLOW = Color.rgb(0xF5, 0xC6, 0x42)
    val END_CARD_NAVY_TOP = Color.rgb(0x0D, 0x1A, 0x3D)
    val END_CARD_NAVY_BOTTOM = Color.rgb(0x23, 0x40, 0x7A)
    val SUBSCRIBE_BTN_GREY = Color.rgb(0x5A, 0x60, 0x6B)
    val SUBSCRIBE_BELL_GOLD = Color.rgb(0xF5, 0xB8, 0x2E)
    val DIP_BLACK = Color.rgb(0x0D, 0x0E, 0x12)

    // Timing constants (seconds)
    const val CROSS_DISSOLVE_SEC = 0.45f
    const val DIP_TO_BLACK_FADE_SEC = 0.48f
    const val DIP_TO_BLACK_HOLD_SEC = 0.16f
    const val SPEECH_BUBBLE_IN_SEC = 0.25f

    /**
     * Resolution-independent uniform outline width (~4px at 1080p, ~0.37% of frame height).
     */
    fun outlineWidth(frameW: Float, frameH: Float): Float {
        val ref = min(frameW, frameH).coerceAtLeast(160f)
        return (ref * 0.0038f).coerceIn(1.8f, 6.0f)
    }

    /**
     * Uniform outline width in normalized 430-unit character rig space.
     * Matches ~4px at 1080p when character fills ~44-50% of frame height.
     */
    const val CHAR_RIG_OUTLINE_W = 3.6f

    /**
     * Safe exterior horizon line (68% of frame height per skill spec).
     */
    fun horizonY(h: Float): Float = h * 0.68f

    /**
     * Safe character footline (84% of frame height per skill spec).
     */
    fun footlineY(h: Float): Float = h * 0.84f

    fun groundColorFor(tod: TimeOfDay, isStormBg: Boolean = false): Int = when {
        tod == TimeOfDay.RAIN || isStormBg -> GROUND_STORM
        tod == TimeOfDay.NIGHT -> GROUND_NIGHT
        tod == TimeOfDay.SUNSET -> GROUND_SUNSET
        else -> GROUND_DAY
    }

    fun grassColorFor(tod: TimeOfDay, isStormBg: Boolean = false): Int = when {
        tod == TimeOfDay.RAIN || isStormBg || tod == TimeOfDay.NIGHT -> GRASS_DARK
        else -> GRASS_DAY
    }

    fun riverColorFor(tod: TimeOfDay, isStormBg: Boolean = false): Int = when {
        tod == TimeOfDay.NIGHT || tod == TimeOfDay.RAIN || isStormBg -> RIVER_NIGHT
        tod == TimeOfDay.SUNSET -> RenderPrimitives.lerpColor(RIVER_BLUE, SKY_SUNSET_MID, 0.38f)
        else -> RIVER_BLUE
    }

    /**
     * Converts ASCII digits in a string to Bengali numerals (০১২৩৪৫৬৭৮৯) for authentic kinetic year counters.
     */
    fun toBengaliDigits(value: String): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder(value.length)
        for (ch in value) {
            if (ch in '0'..'9') sb.append(bn[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Parses either ASCII ("2021") or Bengali ("২০২১") year strings to Int, or null if non-numeric.
     */
    fun parseFlexibleYear(raw: String): Int? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val ascii = buildString(clean.length) {
            for (ch in clean) {
                when (ch) {
                    in '০'..'৯' -> append(('0' + (ch - '০')))
                    in '0'..'9' -> append(ch)
                }
            }
        }
        return ascii.toIntOrNull()
    }
}
