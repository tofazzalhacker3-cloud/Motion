package com.example

import com.example.data.MotionXCatalog
import com.example.engine.*
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionXEngineTest {

    @Test
    fun parse2dActorJson_createsValidScenes() {
        val raw = """
            {
              "title": "The Honest Ledger",
              "aspect_ratio": "16:9",
              "characters": [{"id": "rafi", "name": "Rafi"}, {"id": "mina", "name": "Mina"}],
              "scenes": [
                {
                  "speaker": "Rafi",
                  "text": "Every penny is written clearly.",
                  "voiceText": "Every penny... is written clearly.",
                  "emotion": "emotional",
                  "bg": "shop",
                  "duration": 5.0,
                  "actors": [
                    {"id": "rafi", "action": "write", "emotion": "emotional", "x": 0.35},
                    {"id": "mina", "action": "idle", "emotion": "happy", "x": 0.65}
                  ],
                  "motion_graphics": {
                    "money": "$5,000 Saved",
                    "panel": {"title": "Ledger", "rows": [["+", "Income", "$8,400"]]}
                  }
                }
              ]
            }
        """.trimIndent()

        val project = StoryAndJsonEngine.parseJsonToProject(raw)
        assertEquals("The Honest Ledger", project.title)
        assertEquals(AspectRatio.RATIO_16_9, project.aspectRatio)
        assertEquals(VideoMode.CARTOON_2D, project.mode)
        assertEquals(1, project.cartoonScenes.size)
        val sc = project.cartoonScenes.first()
        assertEquals(CharacterEmotion.EMOTIONAL, sc.emotion)
        assertEquals("shop", sc.bgId)
        assertEquals(2, sc.actors.size)
        assertNotNull(sc.motionGraphic)
        assertEquals("$5,000 Saved", sc.motionGraphic?.moneyBadge)
    }

    @Test
    fun parseTextMotionJson_createsValidMotionProject() {
        val raw = """
            {
              "theme": "blackyellow",
              "ratio": "1:1",
              "sceneDuration": 4.0,
              "scenes": [
                {"type": "yhook", "title": "Turn JSON Into Video", "highlight": "JSON", "subtitle": "Turn JSON into video.", "emotion": "excited"},
                {"type": "list", "title": "Steps", "items": ["Paste", "Preview", "Export"], "subtitle": "Paste, preview, and export."}
              ]
            }
        """.trimIndent()

        val project = StoryAndJsonEngine.parseJsonToProject(raw)
        assertEquals(VideoMode.TEXT_MOTION, project.mode)
        assertEquals(TextMotionTheme.BLACK_YELLOW, project.textMotionTheme)
        assertEquals(AspectRatio.RATIO_1_1, project.aspectRatio)
        assertEquals(2, project.textMotionScenes.size)
        assertEquals(3, project.textMotionScenes[1].items.size)
    }

    @Test
    fun voiceoverCleanScript_hasZeroExtraText_andEmotionScriptHasSlowerCues() {
        val project = ProjectDocument(
            title = "Quiet Sacrifice",
            mode = VideoMode.CARTOON_2D,
            cartoonScenes = listOf(
                CartoonScene(isTitleCard = true, text = "Quiet Sacrifice", voiceText = "Quiet Sacrifice"),
                CartoonScene(speaker = "Mom", text = "Take this warm coat, Rafi.", voiceText = "Take this warm coat, Rafi.", emotion = CharacterEmotion.EMOTIONAL),
                CartoonScene(speaker = "Rafi", text = "I will return soon.", voiceText = "I will return soon.", emotion = CharacterEmotion.SAD)
            )
        )

        val clean = StoryAndJsonEngine.buildCleanVoiceoverScript(project)
        assertEquals("Take this warm coat, Rafi.\nI will return soon.", clean)
        assertFalse(clean.contains("Scene"))
        assertFalse(clean.contains("Mom:"))
        assertFalse(clean.contains("["))

        val emotion = StoryAndJsonEngine.buildEmotionSlowerScript(project)
        assertTrue(emotion.contains("slower"))
        assertTrue(emotion.contains("deeply emotional"))
        assertTrue(emotion.contains("sad, slow"))
        assertTrue(emotion.contains("..."))
    }

    @Test
    fun projectRoundTripSerialization_preservesAllData() {
        val tpl = MotionXCatalog.stockTemplates.first()
        val orig = ProjectDocument(
            title = tpl.title,
            mode = tpl.mode,
            aspectRatio = tpl.aspectRatio,
            cartoonScenes = tpl.scenes,
            voiceoverSpeed = 0.80f
        )
        val json = StoryAndJsonEngine.serializeProject(orig)
        val restored = StoryAndJsonEngine.deserializeProject(json)
        assertEquals(orig.title, restored.title)
        assertEquals(orig.cartoonScenes.size, restored.cartoonScenes.size)
        assertEquals(0.80f, restored.voiceoverSpeed, 0.01f)
    }

    @Test
    fun banglaVoiceoverScript_autoDetectsLanguageEmotionAndZeroExtraText() {
        val rawBangla = """
            [রাত] মা: সাবধানে যেও খোকা, রাতের বাতাস বেশ ঠান্ডা।
            বর্ণনা: কয়েক মাস পর, রফি পুরোনো ব্যাগে মায়ের জমানো টাকা খুঁজে পেল... চোখে অশ্রু চলে এল।
            রফি: আমি ফিরে এসেছি মা, তোমার দোয়া আমাকে হারতে দেয়নি!
        """.trimIndent()

        val report = StoryAndJsonEngine.analyzeRawVoiceoverText(rawBangla)
        assertEquals(DetectedLanguage.BANGLA, report.detectedLanguage)
        assertEquals(3, report.lines.size)
        assertTrue(report.recommendedSpeed <= 0.80f)

        // Clean script must contain ONLY pure spoken Bangla lines with ZERO extra text
        assertFalse(report.cleanScript.contains("মা:"))
        assertFalse(report.cleanScript.contains("বর্ণনা:"))
        assertFalse(report.cleanScript.contains("রফি:"))
        assertFalse(report.cleanScript.contains("[রাত]"))
        assertTrue(report.cleanScript.contains("সাবধানে যেও খোকা"))

        // Emotion + Slower script must include emotion & slower tags + natural ellipses pauses
        assertTrue(report.emotionSlowerScript.contains("slower]"))
        assertTrue(report.emotionSlowerScript.contains("..."))
        assertEquals(CharacterEmotion.EMOTIONAL, report.lines[1].emotion)
    }

    @Test
    fun extremeAutoDetection_recognizesBanglaCharactersPlacesAnimalsVehiclesAndTime() {
        val story = """
            নদীর ঘাটে নৌকা বাঁধা ছিল, আর আকাশে ছিল প্রবল বৃষ্টি।
            দোকানদার: আজ খাতায় সব হিসাব লেখা হয়েছে, খুব ভালো লাগছে!
            সুমন: গভীর রাতে জঙ্গলের ছায়া দেখে ভীষণ ভয় লাগছে, ওই দেখো একটা কুকুর!
        """.trimIndent()

        val project = StoryAndJsonEngine.convertRawTextToCartoonProject("", story)
        assertEquals(3, project.cartoonScenes.size)

        val s0 = project.cartoonScenes[0]
        assertEquals("river", s0.bgId)
        assertTrue("Boat" in s0.vehicles)
        assertEquals(TimeOfDay.RAIN, s0.timeOfDay)

        val s1 = project.cartoonScenes[1]
        assertEquals("shopkeeper", MotionXCatalog.findCharacterByNameOrId(s1.speaker).id)
        assertEquals(CharacterEmotion.HAPPY, s1.emotion)

        val s2 = project.cartoonScenes[2]
        assertEquals(CharacterEmotion.FEAR, s2.emotion)
        assertTrue("Dog" in s2.animals)
        assertEquals(TimeOfDay.NIGHT, s2.timeOfDay)
    }

    @Test
    fun banglaTopic_generatesBanglaStoryAndBanglaAiPrompt() {
        val topic = "রাতের ভূতের ভয়"
        assertEquals(StoryGenre.HORROR, StoryAndJsonEngine.detectGenreExtreme(topic))

        val script = StoryAndJsonEngine.generateGenreStoryScript(topic, StoryGenre.AUTO, addTwist = true)
        assertEquals(DetectedLanguage.BANGLA, StoryAndJsonEngine.detectLanguage(script))
        assertTrue(script.contains("রফি:") || script.contains("সুমন:"))

        val prompt = StoryAndJsonEngine.buildCartoonAiPrompt("সততার খাতা", AspectRatio.RATIO_9_16)
        assertTrue(prompt.contains("Natural Bangla"))
        assertTrue(prompt.contains("সততার খাতা"))
    }
}
