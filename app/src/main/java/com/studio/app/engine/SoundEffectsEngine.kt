package com.studio.app.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.studio.app.model.*
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure native procedural Sound Effects (SFX) & Foley engine for 2D Cartoon Animation.
 * - Zero external audio assets, ZERO background music — SFX, ambience beds, and transition sounds only.
 * - Smooth RMS voice-ducking mixer keeps SFX crisp underneath Bangla/English voiceover.
 */
enum class SfxTag(
    val id: String,
    val label: String,
    val category: String,
    val isAmbient: Boolean,
    val defaultGain: Float,
    val previewDurSec: Float
) {
    // 2D Cartoon Ambient Beds
    RAIN("rain", "Rain", "Ambience", true, 0.34f, 1.8f),
    THUNDER("thunder", "Thunder", "Weather", false, 0.62f, 1.8f),
    BIRDS("birds", "Birds", "Ambience", true, 0.30f, 1.8f),
    WIND("wind", "Wind", "Ambience", true, 0.28f, 1.8f),
    RIVER("river", "River Water", "Ambience", true, 0.30f, 1.8f),
    TRAFFIC("traffic", "Traffic", "Ambience", true, 0.24f, 1.8f),
    CRICKETS("crickets", "Crickets", "Ambience", true, 0.24f, 1.8f),
    FIRE("fire", "Fire Crackle", "Ambience", true, 0.28f, 1.8f),

    // 2D Cartoon Action & Foley SFX
    PHONE_RING("phone_ring", "Phone Call", "Foley", false, 0.44f, 1.5f),
    DOOR_KNOCK("door_knock", "Door Knock", "Foley", false, 0.56f, 0.9f),
    DOOR_OPEN("door_open", "Door Open", "Foley", false, 0.40f, 0.8f),
    FOOTSTEPS("footsteps", "Footsteps", "Foley", false, 0.34f, 0.95f),
    CLAP("clap", "Clap", "Foley", false, 0.46f, 0.8f),
    HORN("horn", "Horn", "Foley", false, 0.42f, 0.7f),
    SPLASH("splash", "Splash", "Foley", false, 0.48f, 0.85f),
    DOG_BARK("dog_bark", "Dog Bark", "Animal", false, 0.44f, 0.85f),
    COW_MOO("cow_moo", "Cow Moo", "Animal", false, 0.42f, 1.25f),
    ROOSTER("rooster", "Rooster", "Animal", false, 0.40f, 1.35f),
    BELL("bell", "Bell", "Foley", false, 0.44f, 1.1f),
    COINS("coins", "Coins / Cash", "Foley", false, 0.42f, 0.9f),
    ALERT("alert", "Shock Alert", "Reaction", false, 0.46f, 0.65f),
    SUCCESS("success", "Happy Chime", "Reaction", false, 0.40f, 0.75f),
    SAD_CHIME("sad_chime", "Sad Sigh", "Reaction", false, 0.36f, 0.95f),
    PUNCH("punch", "Action Hit", "Action", false, 0.54f, 0.45f),
    WRITE("write", "Writing Pen", "Foley", false, 0.32f, 0.9f),
    CAMERA("camera", "Shutter Click", "Foley", false, 0.44f, 0.42f),

    // Scene Transition & Title Stings
    WHOOSH("whoosh", "Whoosh", "Transition", false, 0.46f, 0.48f),
    WHOOSH_DEEP("whoosh_deep", "Deep Swoosh", "Transition", false, 0.50f, 0.65f),
    DING("ding", "Reveal Ding", "Transition", false, 0.42f, 0.75f);

    companion object {
        fun fromId(raw: String?): SfxTag? {
            val s = raw?.trim()?.lowercase()?.removePrefix("-") ?: return null
            return entries.firstOrNull { it.id == s } ?: when {
                "rain" in s || "বৃষ্টি" in s -> RAIN
                "thunder" in s || "বজ্র" in s -> THUNDER
                "bird" in s || "পাখি" in s -> BIRDS
                "wind" in s || "storm" in s || "ঝড়" in s || "বাতাস" in s -> WIND
                "river" in s || "water" in s || "নদী" in s -> RIVER
                "traffic" in s || "road" in s || "city" in s -> TRAFFIC
                "cricket" in s || "night" in s -> CRICKETS
                "fire" in s || "আগুন" in s -> FIRE
                "phone" in s || "call" in s || "ring" in s || "কল" in s || "ফোন" in s -> PHONE_RING
                "knock" in s || "দরজা" in s -> DOOR_KNOCK
                "door" in s -> DOOR_OPEN
                "foot" in s || "walk" in s || "run" in s -> FOOTSTEPS
                "clap" in s || "applause" in s -> CLAP
                "horn" in s || "honk" in s -> HORN
                "splash" in s -> SPLASH
                "dog" in s || "bark" in s || "কুকুর" in s -> DOG_BARK
                "cow" in s || "moo" in s || "গরু" in s -> COW_MOO
                "rooster" in s || "cock" in s || "মোরগ" in s -> ROOSTER
                "bell" in s || "ঘণ্টা" in s -> BELL
                "coin" in s || "money" in s || "cash" in s || "টাকা" in s -> COINS
                "alert" in s || "shock" in s -> ALERT
                "success" in s || "win" in s -> SUCCESS
                "sad" in s || "cry" in s -> SAD_CHIME
                "punch" in s || "hit" in s || "slap" in s -> PUNCH
                "write" in s || "pen" in s || "book" in s -> WRITE
                "camera" in s || "photo" in s || "shutter" in s -> CAMERA
                "deep" in s && ("whoosh" in s || "swoosh" in s) -> WHOOSH_DEEP
                "whoosh" in s || "swoosh" in s || "swipe" in s -> WHOOSH
                "ding" in s || "chime" in s -> DING
                else -> null
            }
        }
    }
}

object SoundEffectsEngine {
    const val SAMPLE_RATE = AudioStudioEngine.SAMPLE_RATE

    private var activePreviewTrack: AudioTrack? = null

    private fun isWordCharUnicode(c: Char): Boolean =
        c.isLetterOrDigit() || Character.getType(c) in setOf(
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt()
        )

    private fun containsAny(text: String, vararg keys: String): Boolean =
        keys.any { key ->
            if (' ' !in key && key.length <= 5) {
                var searchFrom = 0
                var matched = false
                while (searchFrom <= text.length - key.length) {
                    val idx = text.indexOf(key, searchFrom, ignoreCase = true)
                    if (idx < 0) break
                    val beforeOk = idx == 0 || !isWordCharUnicode(text[idx - 1])
                    val afterIdx = idx + key.length
                    val afterOk = afterIdx >= text.length || !isWordCharUnicode(text[afterIdx])
                    if (beforeOk && afterOk) {
                        matched = true
                        break
                    }
                    searchFrom = idx + 1
                }
                matched
            } else {
                text.contains(key, ignoreCase = true)
            }
        }

    fun detectCartoonSceneSfx(
        scene: CartoonScene,
        projectTimeOfDay: TimeOfDay = TimeOfDay.DAY
    ): List<SfxTag> {
        val result = LinkedHashSet<SfxTag>()
        val tod = if (projectTimeOfDay != TimeOfDay.DAY) projectTimeOfDay else scene.timeOfDay
        val bg = scene.bgId.lowercase()
        val combined = "${scene.text} ${scene.voiceText} ${scene.locationLabel} ${scene.bigCallout} ${scene.timeLabel} ${scene.props.joinToString(" ")}"
        val low = combined.lowercase()

        if (tod == TimeOfDay.RAIN || "storm" in bg || "rain" in bg ||
            containsAny(combined, "rain", "raining", "monsoon", "drizzle", "বৃষ্টি", "বাদল", "ঝুম বৃষ্টি", "বর্ষা")
        ) {
            result.add(SfxTag.RAIN)
        }
        if ("storm" in bg || containsAny(combined, "thunder", "lightning", "storm", "বজ্র", "বাজ", "ঝড়", "তুফান")) {
            result.add(SfxTag.THUNDER)
            result.add(SfxTag.WIND)
        }
        if (tod == TimeOfDay.NIGHT && "rain" !in result.map { it.id } &&
            !containsAny(bg, "room", "office", "studio", "kitchen", "shop", "hospital", "school", "bank", "court", "stage")
        ) {
            result.add(SfxTag.CRICKETS)
        }
        if (containsAny(combined, "cricket", "ঝিঁঝিঁ", "ঝিঁঝি")) {
            result.add(SfxTag.CRICKETS)
        }

        val isOutdoorNature = bg in setOf("village", "village_road", "courtyard", "farm", "field", "paddy", "forest", "jungle", "garden", "park", "hill", "mountain", "mango", "orchard", "playground", "meadow", "pond", "river", "riverbank", "lake", "beach")
        val isMorningOrDay = tod in setOf(TimeOfDay.DAWN, TimeOfDay.DAY, TimeOfDay.SUNSET)
        if ((isOutdoorNature && isMorningOrDay && !result.contains(SfxTag.RAIN)) ||
            containsAny(combined, "bird", "birds", "sparrow", "crow", "cuckoo", "পাখি", "কোকিল", "কাক") ||
            (isMorningOrDay && containsAny(combined, "morning", "ভোর", "সকাল"))
        ) {
            result.add(SfxTag.BIRDS)
        }
        if (bg in setOf("river", "riverbank", "pond", "lake", "beach", "ghat", "bridge", "boat", "canal", "river_ghat") ||
            containsAny(combined, "river", "lake", "pond", "stream", "wave", "ocean", "boat", "নদী", "পুকুর", "খাল", "সমুদ্র", "নৌকা", "ঘাট", "স্রোত")
        ) {
            result.add(SfxTag.RIVER)
        }
        if (bg in setOf("city", "city_street", "street", "road", "night_road", "highway", "station", "bus_stand", "traffic", "town") ||
            containsAny(combined, "traffic", "highway", "busy road", "জ্যাম")
        ) {
            result.add(SfxTag.TRAFFIC)
        }
        if (bg in setOf("market", "haat") && !result.contains(SfxTag.RAIN) && isMorningOrDay) {
            result.add(SfxTag.BIRDS)
        }
        if (bg in setOf("forest", "mountain", "hill", "desert", "field", "beach", "rooftop") && !result.contains(SfxTag.RAIN) &&
            containsAny(combined, "wind", "breeze", "cold", "storm", "বাতাস", "হাওয়া", "হাওয়া", "ঝোড়ো")
        ) {
            result.add(SfxTag.WIND)
        }
        if (containsAny(combined, "fire", "flame", "bonfire", "campfire", "burning", "kitchen stove", "আগুন", "চুলা", "ধোঁয়া", "ধোঁয়া")) {
            result.add(SfxTag.FIRE)
        }

        val animalText = "${scene.animals.joinToString(" ")} $low"
        if (containsAny(animalText, "dog", "puppy", "bark", "কুকুর", "ঘেউ")) result.add(SfxTag.DOG_BARK)
        if (containsAny(animalText, "cow", "bull", "calf", "moo", "গরু", "বাছুর", "হাম্বা")) result.add(SfxTag.COW_MOO)
        if (containsAny(animalText, "rooster", "cock", "hen", "chicken", "মোরগ", "কুক্কুড়ু", "মুরগি")) result.add(SfxTag.ROOSTER)
        if (containsAny(animalText, "bird", "crow", "duck", "parrot", "পাখি", "হাঁস", "টিয়া")) result.add(SfxTag.BIRDS)

        val vehicleText = "${scene.vehicles.joinToString(" ")} $low"
        if (containsAny(vehicleText, "bus", "car", "truck", "auto", "cng", "van", "taxi", "train", "horn", "honk", "গাড়ি", "গাড়ি", "বাস", "ট্রাক", "হর্ন")) {
            result.add(SfxTag.HORN)
        }
        if (containsAny(vehicleText, "bicycle", "bike", "rickshaw", "রিকশা", "সাইকেল")) {
            result.add(SfxTag.BELL)
        }

        if (containsAny(combined, "call", "calling", "phone", "mobile", "ring", "ringing", "dial", "কল", "ফোন", "মোবাইল", "রিং", "মিসড কল")) {
            result.add(SfxTag.PHONE_RING)
        }
        if (containsAny(combined, "knock", "knocking", "ঠক ঠক", "কড়া নাড়", "দরজায়", "দরজায়")) {
            result.add(SfxTag.DOOR_KNOCK)
        } else if (containsAny(combined, "open door", "door open", "entered", "দরজা খুল", "ভেতরে এল")) {
            result.add(SfxTag.DOOR_OPEN)
        }
        if (containsAny(combined, "splash", "jump in water", "fell in water", "raindrop", "পানিতে", "ঝাঁপ", "ভিজ")) {
            result.add(SfxTag.SPLASH)
        }
        if (containsAny(combined, "clap", "applause", "cheer", "bravo", "হাততালি", "তালি")) {
            result.add(SfxTag.CLAP)
        }
        if (containsAny(combined, "school bell", "bell", "alarm", "ঘণ্টা", "ঘন্টা", "অ্যালার্ম")) {
            result.add(SfxTag.BELL)
        }
        if (containsAny(combined, "money", "taka", "dollar", "coin", "cash", "salary", "profit", "income", "save", "saved", "৳", "$", "টাকা", "পয়সা", "পয়সা", "লাভ", "আয়", "আয়", "সঞ্চয়", "সঞ্চয়", "বেতন", "দোকান") ||
            scene.motionGraphic?.moneyBadge?.isNotBlank() == true ||
            scene.motionGraphic?.kind == MotionPanelKind.MONEY
        ) {
            result.add(SfxTag.COINS)
        }
        if (containsAny(combined, "write", "wrote", "notebook", "diary", "ledger", "record", "pen", "exam", "homework", "খাতা", "লিখ", "কলম", "হিসাব", "পরীক্ষা") ||
            scene.motionGraphic?.kind == MotionPanelKind.NOTEBOOK
        ) {
            result.add(SfxTag.WRITE)
        }
        if (containsAny(combined, "camera", "photo", "selfie", "picture", "snap", "screenshot", "ছবি", "ক্যামেরা", "ফটো", "স্ক্রিনশট")) {
            result.add(SfxTag.CAMERA)
        }

        val actions = scene.actors.map { it.action }
        if (actions.any { it == CharacterAction.WALK || it == CharacterAction.RUN }) {
            result.add(SfxTag.FOOTSTEPS)
        }
        if (actions.any { it == CharacterAction.PHONE }) {
            result.add(SfxTag.PHONE_RING)
        }
        if (actions.any { it == CharacterAction.COUNT }) {
            result.add(SfxTag.COINS)
        }
        if (actions.any { it == CharacterAction.WRITE }) {
            result.add(SfxTag.WRITE)
        }
        if (actions.any { it == CharacterAction.SHOCK }) {
            result.add(SfxTag.ALERT)
        }
        if (actions.any { it == CharacterAction.FIGHT } ||
            containsAny(combined, "punch", "slap", "hit", "fight", "crash", "fell", "মার", "থাপ্পড়", "ধাক্কা", "পড়ে গেল")
        ) {
            result.add(SfxTag.PUNCH)
        }
        if (actions.any { it == CharacterAction.CLAP }) {
            result.add(SfxTag.CLAP)
        }

        if (scene.isTitleCard) {
            result.clear()
            result.add(SfxTag.WHOOSH_DEEP)
            result.add(SfxTag.DING)
            return result.toList()
        }
        when (scene.emotion) {
            CharacterEmotion.SURPRISE, CharacterEmotion.FEAR -> result.add(SfxTag.ALERT)
            CharacterEmotion.HAPPY, CharacterEmotion.EXCITED -> {
                if (scene.bigCallout.isNotBlank()) result.add(SfxTag.SUCCESS)
            }
            CharacterEmotion.SAD, CharacterEmotion.WORRIED, CharacterEmotion.EMOTIONAL -> {
                if (result.none { !it.isAmbient }) result.add(SfxTag.SAD_CHIME)
            }
            else -> Unit
        }

        if (result.none { !it.isAmbient }) {
            result.add(SfxTag.WHOOSH)
        }

        val ambients = result.filter { it.isAmbient }.take(2)
        val oneShots = result.filter { !it.isAmbient }.take(3)
        return ambients + oneShots
    }

    fun resolveEffectiveTags(
        autoDetected: List<SfxTag>,
        manualOverrides: List<String>,
        autoSfx: Boolean
    ): List<SfxTag> {
        val removed = manualOverrides
            .filter { it.startsWith("-") }
            .mapNotNull { SfxTag.fromId(it.removePrefix("-")) }
            .toSet()
        val added = manualOverrides
            .filter { !it.startsWith("-") }
            .mapNotNull { SfxTag.fromId(it) }
        val base = if (autoSfx) autoDetected else emptyList()
        return (base + added).distinct().filter { it !in removed }
    }

    fun effectiveSfxForCartoonScene(scene: CartoonScene, project: ProjectDocument): List<SfxTag> {
        if (!project.sfxEnabled) return emptyList()
        return resolveEffectiveTags(
            autoDetected = detectCartoonSceneSfx(scene, project.timeOfDay),
            manualOverrides = scene.sfxTags,
            autoSfx = project.autoSfx
        )
    }

    fun attachAutoSfx(project: ProjectDocument): ProjectDocument {
        if (!project.autoSfx) return project
        return project.copy(
            cartoonScenes = project.cartoonScenes.map { sc ->
                if (sc.sfxTags.isNotEmpty()) sc
                else sc.copy(sfxTags = detectCartoonSceneSfx(sc, project.timeOfDay).map { it.id })
            }
        )
    }

    fun renderSingleSfxPcm(
        tag: SfxTag,
        durationSec: Float = tag.previewDurSec,
        seed: Int = 42
    ): ShortArray {
        val dur = durationSec.coerceIn(0.12f, 20f)
        val n = (dur * SAMPLE_RATE).roundToInt().coerceAtLeast(1024)
        val buf = FloatArray(n)
        val rng = Random(seed + tag.ordinal * 997)

        when (tag) {
            SfxTag.RAIN -> synthesizeRain(buf, rng)
            SfxTag.THUNDER -> synthesizeThunder(buf, rng)
            SfxTag.BIRDS -> synthesizeBirds(buf, rng)
            SfxTag.WIND -> synthesizeWind(buf, rng)
            SfxTag.RIVER -> synthesizeRiver(buf, rng)
            SfxTag.TRAFFIC -> synthesizeTraffic(buf, rng)
            SfxTag.CRICKETS -> synthesizeCrickets(buf, rng)
            SfxTag.FIRE -> synthesizeFire(buf, rng)
            SfxTag.PHONE_RING -> synthesizePhoneRing(buf)
            SfxTag.DOOR_KNOCK -> synthesizeDoorKnock(buf, rng)
            SfxTag.DOOR_OPEN -> synthesizeDoorOpen(buf, rng)
            SfxTag.FOOTSTEPS -> synthesizeFootsteps(buf, rng, stepIntervalSec = 0.40f)
            SfxTag.CLAP -> synthesizeClap(buf, rng)
            SfxTag.HORN -> synthesizeHorn(buf)
            SfxTag.SPLASH -> synthesizeSplash(buf, rng)
            SfxTag.DOG_BARK -> synthesizeDogBark(buf, rng)
            SfxTag.COW_MOO -> synthesizeCowMoo(buf)
            SfxTag.ROOSTER -> synthesizeRooster(buf)
            SfxTag.BELL -> synthesizeBell(buf)
            SfxTag.COINS -> synthesizeCoins(buf, rng)
            SfxTag.ALERT -> synthesizeAlert(buf)
            SfxTag.SUCCESS -> synthesizeSuccess(buf)
            SfxTag.SAD_CHIME -> synthesizeSadChime(buf)
            SfxTag.PUNCH -> synthesizePunch(buf, rng)
            SfxTag.WRITE -> synthesizeWrite(buf, rng)
            SfxTag.CAMERA -> synthesizeCamera(buf, rng)
            SfxTag.WHOOSH -> synthesizeWhoosh(buf, rng, deep = false)
            SfxTag.WHOOSH_DEEP -> synthesizeWhoosh(buf, rng, deep = true)
            SfxTag.DING -> synthesizeDing(buf)
        }

        val out = ShortArray(n)
        for (i in 0 until n) {
            val s = tanh(buf[i].toDouble() * 1.15).toFloat()
            out[i] = (s * 30000f).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun nextNoise(rng: Random): Float = rng.nextFloat() * 2f - 1f

    private fun synthesizeRain(buf: FloatArray, rng: Random) {
        var lp = 0f
        var hp = 0f
        var prev = 0f
        var dropletPhase = 0f
        var dropletFreq = 2600f
        var dropletEnv = 0f
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val n = nextNoise(rng)
            lp += 0.24f * (n - lp)
            hp = 0.86f * (hp + lp - prev)
            prev = lp
            var s = hp * 0.52f + lp * 0.16f
            if (rng.nextFloat() < 0.0009f && dropletEnv < 0.02f) {
                dropletEnv = 0.18f + rng.nextFloat() * 0.24f
                dropletFreq = 1800f + rng.nextFloat() * 2800f
                dropletPhase = 0f
            }
            if (dropletEnv > 0.002f) {
                dropletPhase += (2.0 * PI * dropletFreq / sr).toFloat()
                s += sin(dropletPhase) * dropletEnv
                dropletEnv *= 0.9965f
                dropletFreq *= 1.00025f
            }
            buf[i] = s
        }
    }

    private fun synthesizeThunder(buf: FloatArray, rng: Random) {
        var lp1 = 0f
        var lp2 = 0f
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val n = nextNoise(rng)
            val crack = if (t < 0.22f) exp(-t * 16f) * 0.72f * n else 0f
            val swell = (1f - exp(-t * 9f)) * exp(-t * 1.15f)
            val mod = 0.65f + 0.35f * sin(t * 7.5f + sin(t * 13f))
            lp1 += 0.026f * (n - lp1)
            lp2 += 0.015f * (lp1 - lp2)
            buf[i] = crack * 0.45f + lp2 * 2.8f * swell * mod
        }
    }

    private fun synthesizeBirds(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val totalSec = buf.size / sr
        var cursor = 0.06f
        while (cursor < totalSec - 0.18f) {
            val chirps = 2 + rng.nextInt(3)
            val baseF = 2400f + rng.nextFloat() * 1900f
            for (c in 0 until chirps) {
                val chirpDur = 0.065f + rng.nextFloat() * 0.075f
                val startIdx = (cursor * sr).roundToInt()
                val len = (chirpDur * sr).roundToInt()
                var ph = 0.0
                for (k in 0 until len) {
                    val idx = startIdx + k
                    if (idx >= buf.size) break
                    val p = k.toFloat() / len
                    val env = sin(p * PI).toFloat().let { it * it }
                    val f = baseF * (1f + 0.42f * sin(p * PI * 1.15).toFloat() + 0.08f * sin(p * 34f))
                    ph += 2.0 * PI * f / sr
                    buf[idx] += (sin(ph) * 0.38 * env).toFloat()
                }
                cursor += chirpDur + 0.035f + rng.nextFloat() * 0.055f
            }
            cursor += 0.28f + rng.nextFloat() * 0.65f
        }
    }

    private fun synthesizeWind(buf: FloatArray, rng: Random) {
        var lp = 0f
        var prev = 0f
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val n = nextNoise(rng)
            val cutoff = 0.045f + 0.055f * (0.5f + 0.5f * sin(t * 1.1f))
            lp += cutoff * (n - lp)
            val gust = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * 0.85f + 0.7f))
            buf[i] = (lp * 1.45f - prev * 0.35f) * gust
            prev = lp
        }
    }

    private fun synthesizeRiver(buf: FloatArray, rng: Random) {
        var lp = 0f
        var lp2 = 0f
        var bubbleEnv = 0f
        var bubbleF = 650f
        var bubblePh = 0f
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val n = nextNoise(rng)
            lp += (0.09f + 0.05f * sin(t * 2.3f)) * (n - lp)
            lp2 += 0.03f * (lp - lp2)
            var s = (lp - lp2 * 0.5f) * 1.35f
            if (rng.nextFloat() < 0.00045f && bubbleEnv < 0.02f) {
                bubbleEnv = 0.14f + rng.nextFloat() * 0.14f
                bubbleF = 420f + rng.nextFloat() * 580f
                bubblePh = 0f
            }
            if (bubbleEnv > 0.002f) {
                bubblePh += (2.0 * PI * bubbleF / sr).toFloat()
                s += sin(bubblePh) * bubbleEnv
                bubbleF *= 1.0008f
                bubbleEnv *= 0.996f
            }
            buf[i] = s
        }
    }

    private fun synthesizeTraffic(buf: FloatArray, rng: Random) {
        var lp = 0f
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val n = nextNoise(rng)
            lp += 0.032f * (n - lp)
            val swell = 0.55f + 0.45f * sin(t * 1.4f + sin(t * 0.5f))
            val rumble = sin(2.0 * PI * 68.0 * t).toFloat() * 0.08f
            buf[i] = (lp * 1.85f + rumble) * swell
        }
    }

    private fun synthesizeCrickets(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val f1 = 4150f + rng.nextFloat() * 250f
        val f2 = 4320f + rng.nextFloat() * 200f
        for (i in buf.indices) {
            val t = i / sr
            val cycle = t % 0.72f
            val env = if (cycle < 0.34f) {
                val pulse = ((cycle * 28f) % 1f)
                sin(pulse * PI).toFloat().coerceAtLeast(0f) * sin((cycle / 0.34f) * PI).toFloat()
            } else 0f
            val sig = 0.6f * sin(2.0 * PI * f1 * t).toFloat() + 0.4f * sin(2.0 * PI * f2 * t).toFloat()
            buf[i] = sig * env * 0.42f
        }
    }

    private fun synthesizeFire(buf: FloatArray, rng: Random) {
        var lp = 0f
        var crackEnv = 0f
        for (i in buf.indices) {
            val n = nextNoise(rng)
            lp += 0.045f * (n - lp)
            if (rng.nextFloat() < 0.0008f) {
                crackEnv = 0.35f + rng.nextFloat() * 0.55f
            }
            val crack = if (crackEnv > 0.01f) {
                crackEnv *= 0.965f
                n * crackEnv
            } else 0f
            buf[i] = lp * 1.25f + crack
        }
    }

    private fun synthesizePhoneRing(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val mod = t % 1.4f
            val on = (mod in 0.02f..0.44f) || (mod in 0.54f..0.96f)
            if (on) {
                val ringWarble = 0.78f + 0.22f * sin(2.0 * PI * 20.0 * t).toFloat()
                val tone = sin(2.0 * PI * 440.0 * t).toFloat() + sin(2.0 * PI * 480.0 * t).toFloat()
                buf[i] = tone * 0.30f * ringWarble
            }
        }
    }

    private fun synthesizeDoorKnock(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val hits = floatArrayOf(0.05f, 0.30f, 0.54f)
        for (hit in hits) {
            val s0 = (hit * sr).roundToInt()
            val len = (0.14f * sr).roundToInt()
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val env = exp(-t * 36f)
                val body = sin(2.0 * PI * (135f - t * 220f).coerceAtLeast(65f) * t).toFloat()
                val wood = sin(2.0 * PI * 320f * t).toFloat() * 0.35f + nextNoise(rng) * exp(-t * 85f) * 0.4f
                buf[idx] += (body * 0.85f + wood) * env * 0.85f
            }
        }
    }

    private fun synthesizeDoorOpen(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        var ph = 0.0
        for (i in buf.indices) {
            val t = i / sr
            val click = if (t < 0.06f) nextNoise(rng) * exp(-t * 110f) * 0.65f else 0f
            val creak = if (t in 0.12f..0.68f) {
                val p = (t - 0.12f) / 0.56f
                val env = sin(p * PI).toFloat()
                val f = 260f + 160f * sin(p * 11f)
                ph += 2.0 * PI * f / sr
                (sin(ph) * 0.6 + sin(ph * 2.03) * 0.4).toFloat() * env * 0.24f
            } else 0f
            buf[i] = click + creak
        }
    }

    private fun synthesizeFootsteps(buf: FloatArray, rng: Random, stepIntervalSec: Float) {
        val sr = SAMPLE_RATE.toFloat()
        var t0 = 0.06f
        var stepIdx = 0
        val total = buf.size / sr
        var lp = 0f
        while (t0 < total - 0.08f) {
            val s0 = (t0 * sr).roundToInt()
            val len = (0.11f * sr).roundToInt()
            val pitch = if (stepIdx % 2 == 0) 98f else 112f
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val n = nextNoise(rng)
                lp += 0.22f * (n - lp)
                val thud = sin(2.0 * PI * pitch * t).toFloat() * exp(-t * 42f) * 0.55f
                val grit = lp * exp(-t * 58f) * 0.65f
                buf[idx] += thud + grit
            }
            t0 += stepIntervalSec
            stepIdx++
        }
    }

    private fun synthesizeClap(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val hits = floatArrayOf(0.03f, 0.25f, 0.46f)
        for (h in hits) {
            val s0 = (h * sr).roundToInt()
            val len = (0.12f * sr).roundToInt()
            var prev = 0f
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val n = nextNoise(rng)
                val hp = n - prev * 0.72f
                prev = n
                val env = (if (t < 0.015f) 1f else 0.55f) * exp(-t * 46f)
                buf[idx] += hp * env * 0.62f
            }
        }
    }

    private fun synthesizeHorn(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val env = when {
                t < 0.03f -> t / 0.03f
                t < 0.22f -> 1f
                t < 0.29f -> 0f
                t < 0.55f -> exp(-(t - 0.29f) * 3.8f)
                else -> 0f
            }
            val f1 = 415f
            val f2 = 523f
            val s = (sin(2.0 * PI * f1 * t) * 0.45 +
                sin(2.0 * PI * f1 * 2 * t) * 0.22 +
                sin(2.0 * PI * f2 * t) * 0.42 +
                sin(2.0 * PI * f2 * 2 * t) * 0.18).toFloat()
            buf[i] = s * env * 0.45f
        }
    }

    private fun synthesizeSplash(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        var lp = 0f
        var ph = 0.0
        for (i in buf.indices) {
            val t = i / sr
            val n = nextNoise(rng)
            val cutoff = (0.45f - t * 0.35f).coerceIn(0.08f, 0.45f)
            lp += cutoff * (n - lp)
            val env = (1f - exp(-t * 48f)) * exp(-t * 5.2f)
            val f = 220f + 680f * exp(-t * 8f)
            ph += 2.0 * PI * f / sr
            buf[i] = (lp * 1.15f + sin(ph).toFloat() * 0.18f) * env
        }
    }

    private fun synthesizeDogBark(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val barks = floatArrayOf(0.04f, 0.36f)
        for (start in barks) {
            val s0 = (start * sr).roundToInt()
            val len = (0.20f * sr).roundToInt()
            var ph = 0.0
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val p = t / 0.20f
                val f = 310f + 220f * sin(p * PI).toFloat() - p * 120f
                ph += 2.0 * PI * f / sr
                val tone = sin(ph) * 0.6 + sin(ph * 2.0) * 0.3 + nextNoise(rng) * 0.25
                val env = sin(p * PI).toFloat().let { it * it }
                buf[idx] += tone.toFloat() * env * 0.68f
            }
        }
    }

    private fun synthesizeCowMoo(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        val total = buf.size / sr
        var ph = 0.0
        for (i in buf.indices) {
            val t = i / sr
            val p = (t / total).coerceIn(0f, 1f)
            val f = 112f + 34f * sin(p * PI).toFloat() + 3f * sin(t * 24f)
            ph += 2.0 * PI * f / sr
            val env = sin(p * PI).toFloat() * (1f - 0.15f * p)
            val wave = (sin(ph) * 0.55 + sin(ph * 2) * 0.28 + sin(ph * 3) * 0.15 + sin(ph * 4) * 0.08).toFloat()
            buf[i] = wave * env * 0.65f
        }
    }

    private fun synthesizeRooster(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        val segs = listOf(
            Triple(0.02f, 0.16f, 520f to 880f),
            Triple(0.20f, 0.18f, 640f to 1080f),
            Triple(0.42f, 0.68f, 1180f to 740f)
        )
        for ((sSec, dur, freqs) in segs) {
            val s0 = (sSec * sr).roundToInt()
            val len = (dur * sr).roundToInt()
            var ph = 0.0
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val p = k.toFloat() / len
                val f = freqs.first + (freqs.second - freqs.first) * p + 18f * sin(p * 38f)
                ph += 2.0 * PI * f / sr
                val env = sin(p * PI).toFloat()
                buf[idx] += (sin(ph) * 0.55 + sin(ph * 2) * 0.28 + sin(ph * 3) * 0.12).toFloat() * env * 0.55f
            }
        }
    }

    private fun synthesizeBell(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        val hits = floatArrayOf(0.02f, 0.34f)
        for (h in hits) {
            val s0 = (h * sr).roundToInt()
            for (k in 0 until (buf.size - s0).coerceAtMost((0.68f * sr).roundToInt())) {
                val t = k / sr
                val env = exp(-t * 5.8f)
                val s = sin(2.0 * PI * 1480.0 * t) * 0.5 +
                    sin(2.0 * PI * 2965.0 * t) * 0.28 +
                    sin(2.0 * PI * 4210.0 * t) * 0.15
                buf[s0 + k] += (s * env * 0.55).toFloat()
            }
        }
    }

    private fun synthesizeCoins(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val times = floatArrayOf(0.02f, 0.10f, 0.19f, 0.30f)
        for ((idxT, st) in times.withIndex()) {
            val s0 = (st * sr).roundToInt()
            val baseF = 2400f + idxT * 310f + rng.nextFloat() * 180f
            val len = (0.42f * sr).roundToInt()
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val env = exp(-t * 11.5f)
                val s = sin(2.0 * PI * baseF * t) * 0.52 +
                    sin(2.0 * PI * (baseF * 1.49) * t) * 0.32 +
                    sin(2.0 * PI * (baseF * 2.13) * t) * 0.18
                buf[idx] += (s * env * 0.48).toFloat()
            }
        }
    }

    private fun synthesizeAlert(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        var ph = 0.0
        for (i in buf.indices) {
            val t = i / sr
            val f = if (t < 0.14f) 880f - t * 900f else 1180f - (t - 0.14f) * 420f
            ph += 2.0 * PI * f.coerceAtLeast(320f) / sr
            val env = exp(-t * 6.2f)
            buf[i] = (sin(ph) * 0.65 + sin(ph * 1.5) * 0.25).toFloat() * env * 0.58f
        }
    }

    private fun synthesizeSuccess(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        val notes = listOf(0.0f to 587.33f, 0.11f to 880.0f, 0.22f to 1174.66f)
        for ((st, f) in notes) {
            val s0 = (st * sr).roundToInt()
            val len = (0.48f * sr).roundToInt()
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val env = (1f - exp(-t * 80f)) * exp(-t * 6.5f)
                buf[idx] += (sin(2.0 * PI * f * t) * 0.55 + sin(2.0 * PI * f * 2 * t) * 0.18).toFloat() * env * 0.48f
            }
        }
    }

    private fun synthesizeSadChime(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        val notes = listOf(0.0f to 440f, 0.24f to 349.23f)
        for ((st, f) in notes) {
            val s0 = (st * sr).roundToInt()
            val len = (0.58f * sr).roundToInt()
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val env = (1f - exp(-t * 24f)) * exp(-t * 4.2f)
                buf[idx] += sin(2.0 * PI * f * t).toFloat() * env * 0.42f
            }
        }
    }

    private fun synthesizePunch(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        var ph = 0.0
        for (i in buf.indices) {
            val t = i / sr
            val f = 155f * exp(-t * 16f) + 42f
            ph += 2.0 * PI * f / sr
            val thump = sin(ph).toFloat() * exp(-t * 13f) * 0.85f
            val slap = nextNoise(rng) * exp(-t * 48f) * 0.52f
            buf[i] = thump + slap
        }
    }

    private fun synthesizeWrite(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        var prev = 0f
        for (i in buf.indices) {
            val t = i / sr
            val stroke = (t % 0.22f)
            val env = if (stroke < 0.14f) sin((stroke / 0.14f) * PI).toFloat() else 0f
            val n = nextNoise(rng)
            val hp = n - prev * 0.82f
            prev = n
            buf[i] = hp * env * 0.36f
        }
    }

    private fun synthesizeCamera(buf: FloatArray, rng: Random) {
        val sr = SAMPLE_RATE.toFloat()
        val clicks = floatArrayOf(0.02f, 0.085f)
        for ((ci, st) in clicks.withIndex()) {
            val s0 = (st * sr).roundToInt()
            val len = (0.045f * sr).roundToInt()
            for (k in 0 until len) {
                val idx = s0 + k
                if (idx >= buf.size) break
                val t = k / sr
                val env = exp(-t * (if (ci == 0) 140f else 110f))
                buf[idx] += (nextNoise(rng) * 0.65f + sin(2.0 * PI * (if (ci == 0) 2100.0 else 1550.0) * t).toFloat() * 0.35f) * env
            }
        }
    }

    private fun synthesizeWhoosh(buf: FloatArray, rng: Random, deep: Boolean) {
        val sr = SAMPLE_RATE.toFloat()
        val total = buf.size / sr
        var lp = 0f
        var prev = 0f
        for (i in buf.indices) {
            val p = (i / sr) / total
            val env = sin(p * PI).toFloat().let { if (deep) it else it * it }
            val sweep = sin(p * PI).toFloat()
            val alpha = if (deep) (0.025f + 0.14f * sweep) else (0.06f + 0.32f * sweep)
            val n = nextNoise(rng)
            lp += alpha * (n - lp)
            val bp = lp - prev * (if (deep) 0.45f else 0.72f)
            prev = lp
            buf[i] = bp * env * (if (deep) 1.55f else 1.25f)
        }
    }

    private fun synthesizeDing(buf: FloatArray) {
        val sr = SAMPLE_RATE.toFloat()
        for (i in buf.indices) {
            val t = i / sr
            val env = (1f - exp(-t * 180f)) * exp(-t * 4.8f)
            val s = sin(2.0 * PI * 1318.5 * t) * 0.56 +
                sin(2.0 * PI * 2637.0 * t) * 0.22 +
                sin(2.0 * PI * 3951.0 * t) * 0.09
            buf[i] = (s * env * 0.58).toFloat()
        }
    }

    private fun addClip(
        mix: FloatArray,
        clip: ShortArray,
        startSample: Int,
        gain: Float,
        fadeInMs: Float = 8f,
        fadeOutMs: Float = 16f
    ) {
        if (clip.isEmpty() || gain <= 0.001f) return
        val fadeIn = ((fadeInMs / 1000f) * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
        val fadeOut = ((fadeOutMs / 1000f) * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
        val len = clip.size
        for (i in 0 until len) {
            val dst = startSample + i
            if (dst !in mix.indices) continue
            val fi = if (i < fadeIn) i.toFloat() / fadeIn else 1f
            val fo = if (i >= len - fadeOut) (len - i).toFloat() / fadeOut else 1f
            mix[dst] += (clip[i] / 32768f) * gain * fi * fo
        }
    }

    fun renderProjectSfxPcm(
        project: ProjectDocument,
        voicePcm: ShortArray? = null
    ): ShortArray {
        val totalSamples = TimelineSyncEngine.totalProjectSamples(project, SAMPLE_RATE)
            .coerceIn(1024L, Int.MAX_VALUE.toLong()).toInt()
        if (!project.sfxEnabled || project.sfxVolume <= 0.01f) {
            return ShortArray(totalSamples)
        }

        val out = ShortArray(totalSamples)
        val vol = project.sfxVolume.coerceIn(0f, 1.2f)
        val vp = voicePcm?.takeIf { it.isNotEmpty() }
        val offsetSamples = (project.audioOffsetSec * SAMPLE_RATE).roundToInt()
        val envWin = (0.05f * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
        val tl = project.timeline
        var duckSmooth = 0f

        var runningStart = 0
        project.cartoonScenes.forEachIndexed { idx, sc ->
            val span = if (tl != null && tl.isAudioMaster && idx < tl.sceneSpans.size && tl.sampleRate == SAMPLE_RATE) {
                tl.sceneSpans[idx]
            } else null

            val sceneStart = (span?.startSample?.toInt() ?: runningStart).coerceIn(0, totalSamples)
            val sceneEnd = (span?.endSample?.toInt() ?: (sceneStart + (sc.durationSec.coerceAtLeast(0.5f).toDouble() * SAMPLE_RATE).roundToInt()))
                .coerceIn(sceneStart, totalSamples)
            val sceneLen = (sceneEnd - sceneStart).coerceAtLeast(0)
            runningStart = sceneEnd
            if (sceneLen <= 0) return@forEachIndexed

            val dur = sceneLen.toFloat() / SAMPLE_RATE.toFloat()
            val tags = effectiveSfxForCartoonScene(sc, project)
            if (tags.isEmpty()) return@forEachIndexed

            val ambMix = FloatArray(sceneLen)
            val hitMix = FloatArray(sceneLen)
            val isRun = sc.actors.any { it.action == CharacterAction.RUN }
            for (tag in tags) {
                val g = tag.defaultGain * vol
                if (tag.isAmbient) {
                    val clip = renderSingleSfxPcm(tag, dur, seed = idx * 31 + 7)
                    addClip(ambMix, clip, 0, g, fadeInMs = 180f, fadeOutMs = 240f)
                } else {
                    when (tag) {
                        SfxTag.FOOTSTEPS -> {
                            val clipDur = min(dur, 4.2f)
                            val rng = Random(idx * 53 + 11)
                            val arr = FloatArray((clipDur * SAMPLE_RATE).roundToInt().coerceAtLeast(1024))
                            synthesizeFootsteps(arr, rng, if (isRun) 0.25f else 0.42f)
                            val sClip = ShortArray(arr.size) { (tanh(arr[it].toDouble()) * 30000).roundToInt().coerceIn(-32767, 32767).toShort() }
                            addClip(hitMix, sClip, 0, g, fadeInMs = 12f, fadeOutMs = 80f)
                        }
                        SfxTag.PHONE_RING -> {
                            val clip = renderSingleSfxPcm(tag, min(dur, 1.8f), seed = idx * 19)
                            addClip(hitMix, clip, (0.08f * SAMPLE_RATE).roundToInt(), g)
                        }
                        SfxTag.THUNDER -> {
                            val clip = renderSingleSfxPcm(tag, min(dur, 2.2f), seed = idx * 23)
                            addClip(hitMix, clip, (min(0.35f, dur * 0.18f) * SAMPLE_RATE).roundToInt(), g)
                        }
                        else -> {
                            val clip = renderSingleSfxPcm(tag, min(dur, tag.previewDurSec), seed = idx * 29)
                            val delaySec = when (tag) {
                                SfxTag.WHOOSH, SfxTag.WHOOSH_DEEP, SfxTag.ALERT -> 0.0f
                                SfxTag.DOOR_KNOCK -> 0.06f
                                SfxTag.SUCCESS, SfxTag.COINS -> min(0.24f, dur * 0.15f)
                                else -> min(0.10f, dur * 0.08f)
                            }
                            addClip(hitMix, clip, (delaySec * SAMPLE_RATE).roundToInt(), g)
                        }
                    }
                }
            }

            for (local in 0 until sceneLen) {
                val i = sceneStart + local
                if (vp != null && (i and 63) == 0) {
                    val src = i - offsetSamples
                    var sumSq = 0.0
                    var count = 0
                    val end = (src + envWin).coerceAtMost(vp.size)
                    val start = src.coerceAtLeast(0)
                    if (end > start) {
                        var k = start
                        while (k < end) {
                            val v = vp[k] / 32768.0
                            sumSq += v * v
                            count++
                            k += 4
                        }
                    }
                    val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
                    val targetDuck = if (rms > 0.025f) ((rms - 0.025f) * 14f).coerceIn(0f, 1f) else 0f
                    val coeff = if (targetDuck > duckSmooth) 0.30f else 0.06f
                    duckSmooth += (targetDuck - duckSmooth) * coeff
                }
                val ambGain = 1f - 0.66f * duckSmooth
                val hitGain = 1f - 0.34f * duckSmooth
                val mixed = ambMix[local] * ambGain + hitMix[local] * hitGain
                val limited = tanh(mixed.toDouble() * 1.1).toFloat()
                out[i] = (limited * 30500f).roundToInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    fun mixVoiceAndSfx(
        voicePcm: ShortArray?,
        sfxPcm: ShortArray?,
        totalSamples: Int,
        audioOffsetSec: Float = 0f
    ): ShortArray {
        val out = ShortArray(totalSamples.coerceAtLeast(1))
        val offsetSamples = (audioOffsetSec * SAMPLE_RATE).roundToInt()
        for (i in out.indices) {
            val vIdx = i - offsetSamples
            val v = if (voicePcm != null && vIdx in voicePcm.indices) voicePcm[vIdx] / 32768f else 0f
            val s = if (sfxPcm != null && i in sfxPcm.indices) sfxPcm[i] / 32768f else 0f
            val mixed = v + s
            val safe = if (abs(mixed) > 0.88f) tanh(mixed.toDouble()).toFloat() else mixed
            out[i] = (safe * 32000f).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int = SAMPLE_RATE) {
        val dataBytes = pcm.size.toLong() * 2L
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt((36L + dataBytes).toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataBytes.toInt())
        }
        java.io.BufferedOutputStream(FileOutputStream(file), 65_536).use { out ->
            out.write(header.array())
            val byteBuf = ByteArray(8192 * 2)
            var idx = 0
            while (idx < pcm.size) {
                val count = min(8192, pcm.size - idx)
                for (k in 0 until count) {
                    val s = pcm[idx + k].toInt()
                    byteBuf[k * 2] = (s and 0xFF).toByte()
                    byteBuf[k * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                }
                out.write(byteBuf, 0, count * 2)
                idx += count
            }
        }
    }

    fun hasActiveSfx(project: ProjectDocument): Boolean {
        if (!project.sfxEnabled || project.sfxVolume <= 0.01f) return false
        return project.cartoonScenes.any { effectiveSfxForCartoonScene(it, project).isNotEmpty() }
    }

    fun buildSfxCacheKey(project: ProjectDocument): String {
        val sceneSig = project.cartoonScenes.joinToString("|") {
            "${it.id}:${(it.durationSec * 100).roundToInt()}:${it.bgId}:${it.timeOfDay.name}:${it.emotion.name}:${it.animals.joinToString(",")}:${it.vehicles.joinToString(",")}:${it.actors.joinToString(",") { a -> a.action.name }}:${it.sfxTags.joinToString(",")}:${it.text.hashCode()}"
        }
        return "${project.sfxEnabled}|${project.autoSfx}|${(project.sfxVolume * 100).roundToInt()}|${project.audioPath.orEmpty()}|${(project.audioOffsetSec * 100).roundToInt()}|${project.timeOfDay.name}|$sceneSig".hashCode().toString()
    }

    fun playPreviewSfx(tag: SfxTag) {
        stopPreviewSfx()
        Thread {
            runCatching {
                val pcm = renderSingleSfxPcm(tag, tag.previewDurSec, seed = 77)
                val byteLen = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteLen)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(0.85f)
                activePreviewTrack = track
                track.play()
                val sleepMs = (tag.previewDurSec * 1000f).toLong() + 120L
                Thread.sleep(sleepMs)
                if (activePreviewTrack === track) {
                    activePreviewTrack = null
                    runCatching { track.stop(); track.release() }
                }
            }
        }.start()
    }

    fun stopPreviewSfx() {
        val t = activePreviewTrack
        activePreviewTrack = null
        if (t != null) {
            runCatching { t.stop(); t.release() }
        }
    }
}
