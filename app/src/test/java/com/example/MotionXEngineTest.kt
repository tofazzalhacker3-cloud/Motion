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

    @Test
    fun catalogCoverage_matchesHtmlCharactersAnd42Backgrounds() {
        assertTrue("Expected 38+ HTML cast characters", MotionXCatalog.characters.size >= 38)
        assertTrue("Expected 42+ HTML backgrounds", MotionXCatalog.backgrounds.size >= 42)
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "motherhouse" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "policestation" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "agrioffice" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "super" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "union" })
        assertTrue(MotionXCatalog.characters.any { it.id == "shashuri" })
        assertTrue(MotionXCatalog.characters.any { it.id == "rickshaw" })
        assertTrue(MotionXCatalog.characters.any { it.id == "imam" })
    }

    @Test
    fun autoBackgroundContinuity_andMultiActorAndMotionGraphics_workCleanly() {
        val script = """
            হাসপাতালে ডাক্তার সাহেব এবং মিনা কথা বলছেন।
            রফি: চিন্তা করবেন না, আমরা ৫০০০ টাকা জমার বয়ামে রেখেছি!
            ডাক্তার: এখন সময়মতো ওষুধ নিন এবং হোয়াটসঅ্যাপ মেসেজ দেখুন।
        """.trimIndent()

        val project = StoryAndJsonEngine.convertRawTextToCartoonProject("Hospital Care", script)
        assertEquals(3, project.cartoonScenes.size)

        // Scene 0 detects hospital and multi-cast
        assertEquals("hospital", project.cartoonScenes[0].bgId)
        assertTrue(project.cartoonScenes[0].actors.size >= 2)

        // Scene 1 has no new explicit place -> continues hospital from Scene 0! + auto detects Savings Jar panel
        assertEquals("hospital", project.cartoonScenes[1].bgId)
        assertEquals(MotionPanelKind.JAR, project.cartoonScenes[1].motionGraphic?.kind)

        // Scene 2 triggers phone mockup card for WhatsApp message
        assertEquals("hospital", project.cartoonScenes[2].bgId)
        assertEquals(true, project.cartoonScenes[2].motionGraphic?.isPhoneMockup)
    }

    @Test
    fun rendererSmokeTest_rendersAllBackgroundsCharactersActionsDancesAndTextMotionThemes() {
        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)

        // Render all 42 backgrounds & all characters paired
        MotionXCatalog.backgrounds.forEachIndexed { idx, bg ->
            val rig = MotionXCatalog.characters[idx % MotionXCatalog.characters.size]
            val act = CharacterAction.entries[idx % CharacterAction.entries.size]
            val dance = DanceStyle.entries[idx % DanceStyle.entries.size]
            val doc = ProjectDocument(
                title = bg.name,
                mode = VideoMode.CARTOON_2D,
                aspectRatio = AspectRatio.RATIO_9_16,
                cartoonScenes = listOf(
                    CartoonScene(
                        speaker = rig.name,
                        text = "Testing ${bg.name} with ${rig.name}!",
                        bgId = bg.id,
                        timeLabel = "Evening",
                        locationLabel = bg.name,
                        bigCallout = "৳1,500!",
                        motionGraphic = MotionGraphicCard(
                            panelTitle = "Summary",
                            moneyBadge = "৳1,500",
                            kind = MotionPanelKind.entries[idx % MotionPanelKind.entries.size]
                        ),
                        actors = listOf(
                            ActorSpec(rig.id, rig.name, 0.38f, action = act, emotion = CharacterEmotion.HAPPY, danceStyle = dance),
                            ActorSpec("mina", "Mina", 0.68f, action = CharacterAction.CLAP, facingLeft = true)
                        ),
                        animals = if (idx % 2 == 0) listOf("cow", "chicken") else listOf("cockroach"),
                        vehicles = if (idx % 2 == 0) listOf("rickshaw") else listOf("boat")
                    )
                )
            )
            MotionXRenderer.drawFrame(canvas, 720, 1280, doc, 1.4f, emptyList(), 0.55f)
        }

        // Render all Text Motion themes & Golden Stick metaphors
        TextMotionTheme.entries.forEach { theme ->
            val tmDoc = ProjectDocument(
                title = theme.title,
                mode = VideoMode.TEXT_MOTION,
                textMotionTheme = theme,
                textMotionScenes = listOf(
                    TextMotionScene(type = TextMotionBlockType.HOOK, label = "TIP", title = "Build Daily Habits", highlight = "DAILY"),
                    TextMotionScene(type = TextMotionBlockType.STICK, title = "Deep Roots", iconHint = "roots", subtitle = "Water your roots daily"),
                    TextMotionScene(type = TextMotionBlockType.STICK, title = "Cross the Gap", iconHint = "bridge", subtitle = "Step across courageously"),
                    TextMotionScene(type = TextMotionBlockType.CTA, title = "Start Now", highlight = "GO")
                )
            )
            MotionXRenderer.drawFrame(canvas, 720, 1280, tmDoc, 1.2f)
            MotionXRenderer.drawFrame(canvas, 720, 1280, tmDoc, 5.2f)
            MotionXRenderer.drawFrame(canvas, 720, 1280, tmDoc, 9.0f)
        }
        bmp.recycle()
    }

    @Test
    fun zeroFalsePositives_forWordBoundaries_animalsVehiclesAndActions() {
        val tricky = "Mina is in the kitchen when she is scared about her busy business card and teacher's tears in the forest."
        assertEquals("kitchen", MotionXCatalog.detectBackgroundIdOrNull(tricky))
        assertTrue("No Chicken from 'when'/'kitchen'", StoryAndJsonEngine.detectAnimalsExtreme(tricky).isEmpty())
        assertTrue("No Car/Bus from 'scared'/'business'", StoryAndJsonEngine.detectVehiclesExtreme(tricky).isEmpty())

        val emoAction = StoryAndJsonEngine.detectActionExtreme(
            "He sat at a great creative desk in the forest without beginning to drink.",
            CharacterEmotion.NORMAL
        )
        assertNotEquals(CharacterAction.EAT, emoAction)
        assertNotEquals(CharacterAction.SLEEP, emoAction)
        assertNotEquals(CharacterAction.BEG, emoAction)
    }

    @Test
    fun originVsDestinationBackground_prioritizesDestinationInBanglaAndEnglish() {
        val bnMove = "রফি বাড়ি থেকে বেরিয়ে বাজারে গেল।"
        assertEquals("market", MotionXCatalog.detectBackgroundIdOrNull(bnMove))

        val enMove = "Mina left home and arrived at the hospital."
        assertEquals("hospital", MotionXCatalog.detectBackgroundIdOrNull(enMove))

        // Decomposed Bangla nukta (য + ়) + inflected "মায়ের"
        val nuktaLine = "মায়ের বাড়ি থেকে নদির ঘাটে নৌকা ছাড়ল, যেয়ে পৌঁছাল স্কুলে।"
        assertEquals("school", MotionXCatalog.detectBackgroundIdOrNull(nuktaLine))
        val maRig = MotionXCatalog.findCharacterByNameOrId("মায়ের দোয়া")
        assertEquals("mother", maRig.id)
    }

    @Test
    fun stageSlotPersistence_keepsSpeakersFromSwappingSides_andPreservesOrder() {
        val dialogue = """
            1. [shop] Rafi: Please write every expense in the ledger.
            2. Mina: Yes, I already saved five hundred taka today!
            3. Rafi: Now let us check our plan.
        """.trimIndent()

        val project = StoryAndJsonEngine.convertRawTextToCartoonProject("Order & Slots", dialogue)
        assertEquals(3, project.cartoonScenes.size)

        // Exact chronological line order ("age piche na hoy")
        assertEquals("Rafi", project.cartoonScenes[0].speaker)
        assertEquals("Mina", project.cartoonScenes[1].speaker)
        assertEquals("Rafi", project.cartoonScenes[2].speaker)

        // Persistent shop background across turns
        assertTrue(project.cartoonScenes.all { it.bgId == "shop" })

        // Rafi stays on Left and Mina stays on Right across ALL 3 turns (no Left<->Right flipping!)
        val s0RafiX = project.cartoonScenes[0].actors.first { it.id == "rafi" }.x
        val s0MinaX = project.cartoonScenes[0].actors.first { it.id == "mina" }.x
        val s1RafiX = project.cartoonScenes[1].actors.first { it.id == "rafi" }.x
        val s1MinaX = project.cartoonScenes[1].actors.first { it.id == "mina" }.x
        val s2RafiX = project.cartoonScenes[2].actors.first { it.id == "rafi" }.x
        val s2MinaX = project.cartoonScenes[2].actors.first { it.id == "mina" }.x

        assertEquals(s0RafiX, s1RafiX, 0.001f)
        assertEquals(s0RafiX, s2RafiX, 0.001f)
        assertEquals(s0MinaX, s1MinaX, 0.001f)
        assertEquals(s0MinaX, s2MinaX, 0.001f)
        assertTrue(s0RafiX < s0MinaX)

        // Turn 1: Mina (Right) speaks so Mina faces Left toward Rafi (Left) while Rafi faces Right toward Mina
        val s1Rafi = project.cartoonScenes[1].actors.first { it.id == "rafi" }
        val s1Mina = project.cartoonScenes[1].actors.first { it.id == "mina" }
        assertFalse(s1Rafi.facingLeft)
        assertTrue(s1Mina.facingLeft)
        assertEquals(CharacterAction.TALK, s1Mina.action)
        assertEquals(CharacterAction.IDLE, s1Rafi.action)
    }
}
