package com.studio.app.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class AspectRatio(
    val label: String,
    val subtitle: String,
    val widthPx: Int,
    val heightPx: Int
) {
    RATIO_9_16("9:16", "Reels / Shorts", 720, 1280),
    RATIO_16_9("16:9", "YouTube / Wide", 1280, 720),
    RATIO_1_1("1:1", "Square Post", 720, 720),
    RATIO_4_5("4:5", "Portrait Feed", 720, 900),
    RATIO_21_9("21:9", "CinemaScope", 1280, 548);

    val ratioFloat: Float get() = widthPx.toFloat() / heightPx.toFloat()

    companion object {
        fun fromString(raw: String?): AspectRatio {
            val clean = raw?.trim()?.lowercase() ?: return RATIO_9_16
            return when {
                "16:9" in clean || "youtube" in clean || "wide" in clean -> RATIO_16_9
                "1:1" in clean || "square" in clean -> RATIO_1_1
                "4:5" in clean || "feed" in clean -> RATIO_4_5
                "21:9" in clean || "cinema" in clean -> RATIO_21_9
                else -> RATIO_9_16
            }
        }
    }
}

enum class CartesiaVoiceCategory(val id: String, val label: String, val hint: String) {
    BOY("boy", "Boy", "Child / Kid male voice"),
    GIRL("girl", "Girl", "Girl / Woman / Mother voice"),
    YOUNG("young", "Young", "Young man / Narrator voice"),
    OLD("old", "Old", "Elder / Grandfather / Father voice"),
    GHOST("ghost", "Ghost", "Horror / Spirit / Demon eerie voice");

    companion object {
        fun fromId(raw: String?): CartesiaVoiceCategory =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: YOUNG
    }
}

enum class CharacterEmotion(
    val id: String,
    val label: String,
    val voiceCue: String,
    val speechRateFactor: Float,
    val pitchFactor: Float,
    val pauseAfterMs: Long
) {
    NORMAL("normal", "Calm", "calm, steady", 0.84f, 0.98f, 320L),
    HAPPY("happy", "Happy", "warm, cheerful", 0.88f, 1.06f, 260L),
    SAD("sad", "Sad", "sad, slow, gentle", 0.72f, 0.90f, 520L),
    ANGRY("angry", "Angry", "firm, intense", 0.88f, 0.86f, 280L),
    FEAR("fear", "Fearful", "tense, hushed, slow", 0.75f, 0.92f, 460L),
    SURPRISE("surprise", "Surprised", "expressive, lifted", 0.87f, 1.12f, 340L),
    WORRIED("worried", "Worried", "anxious, slower", 0.76f, 0.94f, 440L),
    EXCITED("excited", "Excited", "bright, energetic", 0.92f, 1.09f, 220L),
    EMOTIONAL("emotional", "Emotional", "deeply emotional, slower", 0.70f, 0.91f, 560L);

    companion object {
        fun fromString(raw: String?): CharacterEmotion {
            val orig = raw?.trim() ?: return NORMAL
            val s = orig.lowercase()
            return when {
                "emo" in s || "touch" in s || "tear" in s || "আবেগ" in orig || "মায়া" in orig || "মায়া" in orig || "ত্যাগ" in orig -> EMOTIONAL
                "sad" in s || "cry" in s || "grief" in s || "sorrow" in s || "দুঃখ" in orig || "কান্না" in orig || "কষ্ট" in orig || "বিষাদ" in orig -> SAD
                "happy" in s || "joy" in s || "smile" in s || "laugh" in s || "খুশি" in orig || "আনন্দ" in orig || "হাসি" in orig -> HAPPY
                "ang" in s || "mad" in s || "furious" in s || "রাগ" in orig || "ক্ষোভ" in orig -> ANGRY
                "fear" in s || "scare" in s || "afraid" in s || "ghost" in s || "ভয়" in orig || "ভয়" in orig || "আতঙ্ক" in orig -> FEAR
                "surp" in s || "shock" in s || "amaze" in s || "অবাক" in orig || "বিস্ময়" in orig || "বিস্ময়" in orig -> SURPRISE
                "worr" in s || "nerv" in s || "anx" in s || "চিন্তা" in orig || "দুশ্চিন্তা" in orig || "উদ্বেগ" in orig -> WORRIED
                "excite" in s || "thrill" in s || "উৎসাহ" in orig || "উচ্ছ্বাস" in orig || "দারুণ" in orig -> EXCITED
                else -> NORMAL
            }
        }
    }
}

enum class DanceStyle(val id: String, val label: String) {
    FREESTYLE("freestyle", "Freestyle"),
    HIPHOP("hiphop", "Hip-Hop"),
    CLASSICAL("classical", "Classical"),
    FOLK("folk", "Folk"),
    SALSA("salsa", "Salsa"),
    BREAK("break", "Breakdance"),
    ROBOT("robot", "Robot"),
    BELLY("belly", "Wave");

    companion object {
        fun fromString(raw: String?): DanceStyle? {
            val orig = raw?.trim().orEmpty()
            val s = orig.lowercase()
            if (s.isBlank()) return null
            return entries.firstOrNull { it.id == s } ?: when {
                "hip" in s || "হিপহপ" in orig -> HIPHOP
                "class" in s || "mudra" in s || "শাস্ত্রীয়" in orig || "মুদ্রা" in orig || "কথক" in orig -> CLASSICAL
                "folk" in s || "লোকনাচ" in orig || "বাউল" in orig -> FOLK
                "salsa" in s || "সালসা" in orig -> SALSA
                "break" in s || "ব্রেক" in orig -> BREAK
                "robot" in s || "রোবট" in orig -> ROBOT
                "belly" in s || "বেলি" in orig || "নাগিন" in orig -> BELLY
                "free" in s || "ফ্রিস্টাইল" in orig -> FREESTYLE
                else -> null
            }
        }
    }
}

enum class CharacterAction(val id: String, val label: String) {
    IDLE("idle", "Stand"),
    TALK("talk", "Speak"),
    WALK("walk", "Walk"),
    RUN("run", "Run"),
    SIT("sit", "Sit"),
    LAUGH("laugh", "Laugh"),
    CRY("cry", "Cry"),
    THINK("think", "Think"),
    POINT("point", "Point"),
    WAVE("wave", "Wave"),
    WORK("work", "Work"),
    CARRY("carry", "Carry"),
    PHONE("phone", "Phone"),
    WRITE("write", "Write"),
    EAT("eat", "Eat"),
    DRINK("drink", "Drink"),
    SLEEP("sleep", "Sleep"),
    PRAY("pray", "Pray"),
    BEG("beg", "Plead"),
    FIGHT("fight", "Action"),
    DANCE("dance", "Dance"),
    CLAP("clap", "Clap"),
    SHOCK("shock", "Shock"),
    COUNT("count", "Count Cash"),
    HIPS("hips", "Hands on Hips"),
    CROSSED("crossed", "Arms Crossed"),
    KNEEL("kneel", "Kneel"),
    CLIMB("climb", "Climb"),
    BLESS("bless", "Bless"),
    HUG("hug", "Hug"),
    HANDSHAKE("handshake", "Handshake"),
    JUMP("jump", "Jump"),
    GIVE("give", "Offer"),
    CROUCH("crouch", "Crouch");

    companion object {
        fun fromString(raw: String?): CharacterAction {
            val orig = raw?.trim() ?: return IDLE
            val s = orig.lowercase()
            return entries.firstOrNull { it.id == s } ?: when {
                "dance" in s || "নাচ" in orig || "ড্যান্স" in orig -> DANCE
                "clap" in s || "হাততালি" in orig || "তালি" in orig -> CLAP
                "shock" in s || "চমকে" in orig || "আঁতকে" in orig -> SHOCK
                "count" in s || "গুন" in orig -> COUNT
                "hips" in s || "কোমরে হাত" in orig -> HIPS
                "cross" in s || "হাত বাঁধ" in orig -> CROSSED
                "kneel" in s || "হাঁটু" in orig -> KNEEL
                "climb" in s || "বেয়ে" in orig || "গাছে চড়" in orig -> CLIMB
                "bless" in s || "মাথায় হাত" in orig || "আশীর্বাদ" in orig -> BLESS
                "hug" in s || "জড়িয়ে" in orig || "কোলাকুলি" in orig -> HUG
                "shake" in s || "হ্যান্ডশেক" in orig || "করমর্দন" in orig -> HANDSHAKE
                "jump" in s || "লাফ" in orig -> JUMP
                "give" in s || "offer" in s || "দেওয়া" in orig -> GIVE
                "crouch" in s || "squat" in s || "উবু" in orig -> CROUCH
                "drink" in s || "sip" in s || "tea" in s || "পান" in orig || "চা খা" in orig -> DRINK
                "talk" in s || "speak" in s || "say" in s || "কথা" in orig || "বলা" in orig -> TALK
                "walk" in s || "step" in s || "stroll" in s || "হাঁটা" in orig || "হাঁট" in orig -> WALK
                "run" in s || "sprint" in s || "chase" in s || "দৌড়" in orig || "দৌড়" in orig -> RUN
                "sit" in s || "chair" in s || "bench" in s || "বসা" in orig || "বসে" in orig -> SIT
                "laugh" in s || "smile" in s || "chuckle" in s || "হাসি" in orig || "হাস" in orig -> LAUGH
                "cry" in s || "weep" in s || "sob" in s || "কান্না" in orig || "কাঁদ" in orig -> CRY
                "think" in s || "ponder" in s || "ভাবা" in orig || "চিন্তা" in orig -> THINK
                "point" in s || "show" in s || "দেখা" in orig || "ইশারা" in orig -> POINT
                "wave" in s || "salam" in s || "greet" in s || "বিদায়" in orig || "হাত নাড়" in orig || "সালাম" in orig -> WAVE
                "work" in s || "fix" in s || "build" in s || "cook" in s || "কাজ" in orig -> WORK
                "carry" in s || "hold" in s || "lift" in s || "বই" in orig || "নেওয়া" in orig || "ধরা" in orig -> CARRY
                "phone" in s || "call" in s || "text" in s || "ফোন" in orig || "কল" in orig -> PHONE
                "write" in s || "study" in s || "book" in s || "read" in s || "লেখা" in orig || "পড়া" in orig || "পড়া" in orig -> WRITE
                "eat" in s || "food" in s || "খাওয়া" in orig || "ভাত" in orig -> EAT
                "sleep" in s || "rest" in s || "ঘুম" in orig || "বিশ্রাম" in orig -> SLEEP
                "pray" in s || "dua" in s || "দোয়া" in orig || "দোয়া" in orig || "প্রার্থনা" in orig -> PRAY
                "beg" in s || "plead" in s || "অনুরোধ" in orig || "মিনতি" in orig -> BEG
                "fight" in s || "kick" in s || "punch" in s || "লড়াই" in orig || "লড়াই" in orig || "মারামারি" in orig -> FIGHT
                else -> IDLE
            }
        }
    }
}

enum class CameraShot(val id: String, val label: String, val zoomMultiplier: Float) {
    AUTO("auto", "Auto", 1.0f),
    ESTABLISH("es", "Establish", 0.92f),
    WIDE("ws", "Wide Shot", 1.0f),
    FULL("fs", "Full Body", 1.06f),
    MEDIUM("ms", "Medium Shot", 1.24f),
    CLOSEUP("cu", "Close-Up", 1.48f);

    companion object {
        fun fromString(raw: String?): CameraShot {
            val s = raw?.trim()?.lowercase() ?: return AUTO
            return when {
                s == "cu" || s == "mcu" || "close" in s -> CLOSEUP
                s == "ms" || "med" in s || "two" in s -> MEDIUM
                s == "ws" || "wide" in s -> WIDE
                s == "fs" || "full" in s -> FULL
                s == "es" || "est" in s -> ESTABLISH
                else -> AUTO
            }
        }
    }
}

enum class CameraMove(val id: String, val label: String) {
    AUTO("auto", "Cinematic Auto"),
    ZOOM_IN("zoomIn", "Slow Zoom In"),
    ZOOM_OUT("zoomOut", "Zoom Out"),
    PAN("pan", "Smooth Pan"),
    TRACKING("tracking", "Track Actor"),
    STILL("still", "Locked Tripod");

    companion object {
        fun fromString(raw: String?): CameraMove {
            val s = raw?.trim()?.lowercase() ?: return AUTO
            return when {
                "out" in s -> ZOOM_OUT
                "in" in s || "push" in s || "dolly" in s -> ZOOM_IN
                "pan" in s -> PAN
                "track" in s || "follow" in s -> TRACKING
                "still" in s || "static" in s || "lock" in s -> STILL
                else -> AUTO
            }
        }
    }
}

enum class CameraEffect(val id: String, val label: String) {
    NONE("none", "Clean"),
    DOF("dof", "Depth Focus"),
    VIGNETTE("vignette", "Cinema Vignette"),
    WARM("warm", "Golden Glow"),
    SEPIA("sepia", "Flashback Sepia");

    companion object {
        fun fromString(raw: String?): CameraEffect {
            val s = raw?.trim()?.lowercase() ?: return NONE
            return entries.firstOrNull { it.id == s } ?: NONE
        }
    }
}

enum class SubtitleStyle(val id: String, val label: String) {
    CLASSIC("classic", "Classic Bar"),
    PILL("pill", "Rounded Pill"),
    MINIMAL("minimal", "Clean Shadow"),
    BOX("box", "High-Contrast Box"),
    CINEMATIC("cinematic", "Letterbox"),
    KARAOKE("karaoke", "Word Highlight")
}

enum class ArtLook(val id: String, val label: String) {
    BANGLA_FOLK("bangla_folk", "Bangla Rural Story"),
    DEPTH("depth", "Depth & Shadow"),
    FLAT("flat", "Crisp Flat 2D"),
    STORYBOOK("book", "Storybook Warm"),
    SKETCH("sketch", "Pencil Ink");

    companion object {
        fun fromLegacyName(raw: String?): ArtLook {
            val clean = raw?.trim().orEmpty()
            if (clean.equals("SEMI_3D", ignoreCase = true) || clean.equals("semi3d", ignoreCase = true)) {
                return DEPTH
            }
            return entries.firstOrNull { it.name.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true) }
                ?: DEPTH
        }
    }
}

enum class SceneTemplateKind(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    COURTYARD("courtyard", "Courtyard Ensemble"),
    TWO_SHOT("two_shot", "Two-Shot Dialogue"),
    SPLIT_SCREEN("split_screen", "50/50 Split Screen"),
    INTERIOR_LAMP("interior_lamp", "Interior & Lantern"),
    STORM_RAIN("storm_rain", "Storm & Rain"),
    RIVER_GHAT("river_ghat", "River Ghat & Boat"),
    DOCUMENT_CLOSEUP("document_closeup", "Document Close-Up"),
    YEAR_COUNTER("year_counter", "Year Time-Jump"),
    THOUGHT_CLOUD("thought_cloud", "Thought Flashback"),
    OVERHEAD_PROP("overhead_prop", "Overhead Plate/Prop"),
    SILHOUETTE_MYSTERY("silhouette_mystery", "Mystery Silhouette"),
    END_CARD("end_card", "Starry End-Card");

    companion object {
        fun fromString(raw: String?): SceneTemplateKind {
            val s = raw?.trim()?.lowercase() ?: return AUTO
            if (s.isBlank()) return AUTO
            return entries.firstOrNull { it.id == s } ?: when {
                "split" in s -> SPLIT_SCREEN
                "doc" in s || "stamp" in s || "letter" in s || "deed" in s -> DOCUMENT_CLOSEUP
                "year" in s || "jump" in s || "counter" in s -> YEAR_COUNTER
                "thought" in s || "flash" in s || "memory" in s -> THOUGHT_CLOUD
                "overhead" in s || "plate" in s || "fish" in s -> OVERHEAD_PROP
                "silh" in s || "mystery" in s -> SILHOUETTE_MYSTERY
                "end" in s || "outro" in s || "cta" in s -> END_CARD
                "ghat" in s || "boat" in s -> RIVER_GHAT
                "storm" in s || "rain" in s || "flood" in s -> STORM_RAIN
                "lamp" in s || "lantern" in s || "interior" in s -> INTERIOR_LAMP
                "two" in s || "dialog" in s -> TWO_SHOT
                "court" in s || "ensemble" in s -> COURTYARD
                else -> AUTO
            }
        }
    }
}

enum class SceneTransition(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    CROSS_DISSOLVE("cross_dissolve", "Cross-Dissolve"),
    HARD_CUT("hard_cut", "Hard Cut"),
    DIP_TO_BLACK("dip_to_black", "Dip to Black");

    companion object {
        fun fromString(raw: String?): SceneTransition {
            val s = raw?.trim()?.lowercase() ?: return AUTO
            return entries.firstOrNull { it.id == s } ?: when {
                "dissolve" in s || "fade" in s -> CROSS_DISSOLVE
                "cut" in s || "hard" in s -> HARD_CUT
                "black" in s || "dip" in s -> DIP_TO_BLACK
                else -> AUTO
            }
        }
    }
}

enum class TimeOfDay(val id: String, val label: String) {
    DAY("day", "Daylight"),
    DAWN("dawn", "Morning Mist"),
    SUNSET("sunset", "Golden Hour"),
    NIGHT("night", "Moonlit Night"),
    RAIN("rain", "Rainy Mood")
}

enum class HairStyle(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    SPIKY("spiky", "Spiky"),
    SIDE("side", "Side Part"),
    BUN("bun", "Classic Bun"),
    PONYTAIL("ponytail", "Ponytail"),
    LONG("long", "Long Wave"),
    BRAID("braid", "Braided"),
    CURLY("curly", "Curly"),
    SHORT("short", "Short Trim"),
    CAP("cap", "Cap / Hat"),
    BALD("bald", "Clean Bald")
}

enum class ClothingPattern(val id: String, val label: String) {
    NONE("none", "Solid"),
    CHECK("check", "Woven Check"),
    STRIPES("stripes", "Striped"),
    DOTS("dots", "Polka Dots")
}

enum class OutfitKind(val id: String, val label: String) {
    SHIRT("shirt", "Casual Shirt"),
    JACKET("jacket", "Studio Jacket"),
    DRESS("dress", "Classic Dress"),
    SAREE("saree", "Traditional Saree"),
    SALWAR("salwar", "Salwar Dupatta"),
    FROCK("frock", "Child Frock"),
    TUNIC("tunic", "Panjabi Tunic"),
    LUNGI("lungi", "Checked Lungi"),
    VEST("vest", "Panjabi & Vest"),
    UNIFORM("uniform", "School Uniform"),
    COAT("coat", "Doctor / Coat"),
    APRONS("apron", "Shop Apron"),
    HOODIE("hoodie", "Modern Hoodie"),
    SUIT("suit", "Formal Suit")
}

enum class MotionPanelKind(val id: String) {
    AUTO("auto"),
    NOTEBOOK("notebook"),
    JAR("jar"),
    ENVELOPE("envelope"),
    CHART("chart"),
    CALENDAR("calendar"),
    BILL("bill"),
    MONEY("money"),
    COMPARISON("comparison"),
    RULES("rules")
}

data class CharacterRig(
    val id: String,
    val name: String,
    val role: String,
    val isFemale: Boolean = false,
    val isElder: Boolean = false,
    val isChild: Boolean = false,
    val outfitKind: OutfitKind = OutfitKind.SHIRT,
    val skinColor: Color = Color(0xFFF0B48C),
    val hairColor: Color = Color(0xFF17202B),
    val shirtColor: Color = Color(0xFF2F7DF6),
    val pantsColor: Color = Color(0xFF263238),
    val hasGlasses: Boolean = false,
    val hasCap: Boolean = false,
    val hairStyle: HairStyle = HairStyle.AUTO,
    val secondaryColor: Color = Color(0xFFFFD54F),
    val shoeColor: Color = Color(0xFF37474F),
    val blouseColor: Color? = null,
    val lungiColor: Color? = null,
    val vestColor: Color? = null,
    val pattern: ClothingPattern = ClothingPattern.NONE,
    val hasBeard: Boolean = false,
    val hasMoustache: Boolean = false,
    val hasTie: Boolean = false,
    val hasStethoscope: Boolean = false,
    val hasMask: Boolean = false,
    val buildFactor: Float = 1.0f,
    val scaleFactor: Float = 1.0f,
    val defaultDanceStyle: DanceStyle = DanceStyle.FREESTYLE
)

data class ActorSpec(
    val id: String,
    val name: String,
    val x: Float = 0.5f,
    val y: Float = 1.0f,
    val scale: Float = 1.0f,
    val action: CharacterAction = CharacterAction.IDLE,
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val facingLeft: Boolean = false,
    val danceStyle: DanceStyle? = null
)

data class BackgroundSpec(
    val id: String,
    val name: String,
    val category: String,
    val skyTop: Color,
    val skyBottom: Color,
    val groundColor: Color,
    val accentColor: Color,
    val isIndoor: Boolean = false,
    val isNight: Boolean = false
)

data class MotionGraphicCard(
    val headline: String = "",
    val moneyBadge: String = "",
    val panelTitle: String = "",
    val rows: List<Triple<String, String, String>> = emptyList(),
    val checklist: List<String> = emptyList(),
    val chartValues: List<Pair<String, Float>> = emptyList(),
    val kind: MotionPanelKind = MotionPanelKind.AUTO,
    val panelColorHex: Long = 0xFF2E7D5BL,
    val isPhoneMockup: Boolean = false,
    val phoneBigNumber: String = "",
    val phoneLines: List<String> = emptyList()
)

data class CartoonScene(
    val id: String = UUID.randomUUID().toString(),
    val isTitleCard: Boolean = false,
    val chapter: String = "",
    val speaker: String = "Narrator",
    val text: String = "",
    val voiceText: String = "",
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val bgId: String = "courtyard",
    val durationSec: Float = 4.2f,
    val cameraShot: CameraShot = CameraShot.AUTO,
    val cameraMove: CameraMove = CameraMove.AUTO,
    val cameraEffect: CameraEffect = CameraEffect.NONE,
    val actors: List<ActorSpec> = emptyList(),
    val props: List<String> = emptyList(),
    val animals: List<String> = emptyList(),
    val vehicles: List<String> = emptyList(),
    val sticker: String = "",
    val timeOfDay: TimeOfDay = TimeOfDay.DAY,
    val motionGraphic: MotionGraphicCard? = null,
    val timeLabel: String = "",
    val locationLabel: String = "",
    val bigCallout: String = "",
    val bigCalloutColor: Long = 0xFFB03A2EL,
    val showSpeechBubble: Boolean = true,
    val danceStyle: DanceStyle? = null,
    val sfxTags: List<String> = emptyList(),
    val speechStartSec: Float = -1f,
    val speechEndSec: Float = -1f,
    val template: SceneTemplateKind = SceneTemplateKind.AUTO,
    val transition: SceneTransition = SceneTransition.AUTO,
    val yearFrom: String = "",
    val yearTo: String = "",
    val thoughtText: String = "",
    val documentTitle: String = "",
    val documentBody: String = "",
    val endCardQuote: String = "",
    val endCardCta: String = "",
    val splitRightBgId: String = ""
) {
    val spokenLine: String
        get() = voiceText.ifBlank { text }.trim()
}

enum class VoicePartStatus(val id: String, val label: String) {
    PENDING("pending", "Pending"),
    SYNTHESIZING("synthesizing", "Generating"),
    READY("ready", "Synced"),
    FAILED("failed", "Failed")
}

data class VoicePart(
    val id: String = UUID.randomUUID().toString(),
    val index: Int = 0,
    val sceneIndex: Int = 0,
    val partIndexInScene: Int = 0,
    val speaker: String = "Narrator",
    val text: String = "",
    val emotion: CharacterEmotion = CharacterEmotion.NORMAL,
    val voiceCategory: CartesiaVoiceCategory = CartesiaVoiceCategory.YOUNG,
    val voiceId: String = "",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val cacheKey: String = "",
    val wavPath: String? = null,
    val sampleCount: Int = 0,
    val durationSec: Float = 0f,
    val status: VoicePartStatus = VoicePartStatus.PENDING,
    val error: String? = null
)

data class PartTimelineSpan(
    val partId: String,
    val sceneIndex: Int,
    val startSample: Long,
    val endSample: Long,
    val sampleCount: Int
) {
    fun startSec(sampleRate: Int = 48_000): Float = startSample.toFloat() / sampleRate.toFloat()
    fun endSec(sampleRate: Int = 48_000): Float = endSample.toFloat() / sampleRate.toFloat()
}

data class SceneTimelineSpan(
    val sceneIndex: Int,
    val startSample: Long,
    val endSample: Long,
    val speechStartSample: Long,
    val speechEndSample: Long
) {
    val sampleCount: Long get() = (endSample - startSample).coerceAtLeast(0L)
    fun startSec(sampleRate: Int = 48_000): Float = startSample.toFloat() / sampleRate.toFloat()
    fun endSec(sampleRate: Int = 48_000): Float = endSample.toFloat() / sampleRate.toFloat()
    fun durationSec(sampleRate: Int = 48_000): Float = sampleCount.toFloat() / sampleRate.toFloat()
    fun speechStartSecRel(sampleRate: Int = 48_000): Float =
        if (speechStartSample >= startSample) (speechStartSample - startSample).toFloat() / sampleRate.toFloat() else -1f
    fun speechEndSecRel(sampleRate: Int = 48_000): Float =
        if (speechEndSample >= speechStartSample && speechStartSample >= startSample) {
            (speechEndSample - startSample).toFloat() / sampleRate.toFloat()
        } else {
            -1f
        }
}

data class MasterTimeline(
    val sampleRate: Int = 48_000,
    val totalSamples: Long = 0L,
    val sceneSpans: List<SceneTimelineSpan> = emptyList(),
    val partSpans: List<PartTimelineSpan> = emptyList(),
    val isAudioMaster: Boolean = false
) {
    val totalDurationSec: Float
        get() = if (totalSamples > 0L) totalSamples.toFloat() / sampleRate.toFloat() else 0f
}

data class SyncDriftEntry(
    val partId: String,
    val sceneIndex: Int,
    val audioStartMs: Double,
    val frameStartMs: Double,
    val startDriftMs: Double,
    val audioEndMs: Double,
    val frameEndMs: Double,
    val endDriftMs: Double
)

enum class StoryGenre(val id: String, val label: String, val defaultEmotion: CharacterEmotion) {
    AUTO("auto", "Auto Detect", CharacterEmotion.NORMAL),
    LIFE("life", "Life & Moral", CharacterEmotion.EMOTIONAL),
    COMEDY("comedy", "Family Comedy", CharacterEmotion.HAPPY),
    HORROR("horror", "Mystery & Suspense", CharacterEmotion.FEAR),
    FINANCE("finance", "Money & Business", CharacterEmotion.NORMAL),
    SCIENCE("science", "Science & Tech", CharacterEmotion.EXCITED),
    HISTORY("history", "History & Adventure", CharacterEmotion.NORMAL),
    HEALTH("health", "Health & Care", CharacterEmotion.NORMAL),
    EDUCATION("education", "Study & Growth", CharacterEmotion.HAPPY),
    CHAT("chat", "Message Drama", CharacterEmotion.SURPRISE)
}

enum class VoiceTonePreset(
    val id: String,
    val label: String,
    val pitchMultiplier: Float,
    val speedMultiplier: Float
) {
    WARM_NARRATOR("narrator", "Warm Storyteller", 0.94f, 0.84f),
    NORMAL("normal", "Natural Clear", 1.0f, 0.90f),
    DEEP("deep", "Deep Cinematic", 0.82f, 0.82f),
    SOFT("soft", "Soft Emotional", 0.96f, 0.78f),
    BRIGHT("bright", "Bright Energetic", 1.08f, 0.96f)
}

data class UtteranceSegment(
    val startSec: Float,
    val endSec: Float,
    val pitchHz: Float,
    val speakerCluster: Int
)

data class AudioAnalysisResult(
    val durationSec: Float,
    val sampleRate: Int,
    val peaks: List<Float>,
    val utterances: List<UtteranceSegment>,
    val rmsEnvelope: List<Float> = emptyList(),
    val envelopeStepSec: Float = 0.05f
) {
    fun amplitudeAt(audioTimeSec: Float): Float {
        if (rmsEnvelope.isEmpty() || envelopeStepSec <= 0f) return -1f
        if (audioTimeSec < 0f || audioTimeSec > durationSec) return 0f
        val pos = audioTimeSec / envelopeStepSec
        val i0 = pos.toInt().coerceIn(0, rmsEnvelope.lastIndex)
        val i1 = (i0 + 1).coerceAtMost(rmsEnvelope.lastIndex)
        val frac = (pos - i0).coerceIn(0f, 1f)
        return (rmsEnvelope[i0] * (1f - frac) + rmsEnvelope[i1] * frac).coerceIn(0f, 1f)
    }
}

data class StockStoryTemplate(
    val id: String,
    val title: String,
    val genre: StoryGenre,
    val aspectRatio: AspectRatio,
    val summary: String,
    val scenes: List<CartoonScene> = emptyList()
)

data class ProjectDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Story",
    val aspectRatio: AspectRatio = AspectRatio.RATIO_9_16,
    val subtitleEnabled: Boolean = true,
    val subtitleStyle: SubtitleStyle = SubtitleStyle.CLASSIC,
    val voiceoverEnabled: Boolean = true,
    val voiceoverSpeed: Float = 0.84f,
    val voicePitch: Float = 1.0f,
    val voiceTonePreset: VoiceTonePreset = VoiceTonePreset.WARM_NARRATOR,
    val artLook: ArtLook = ArtLook.DEPTH,
    val timeOfDay: TimeOfDay = TimeOfDay.DAY,
    val cartoonScenes: List<CartoonScene> = emptyList(),
    val voiceParts: List<VoicePart> = emptyList(),
    val timeline: MasterTimeline? = null,
    val audioPath: String? = null,
    val audioName: String? = null,
    val audioOffsetSec: Float = 0f,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.62f,
    val autoSfx: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val totalDurationSec: Float
        get() = timeline?.takeIf { it.isAudioMaster && it.totalSamples > 0L }?.totalDurationSec
            ?: cartoonScenes.sumOf { it.durationSec.toDouble() }.toFloat().coerceAtLeast(1f)

    val sceneCount: Int
        get() = cartoonScenes.size
}
