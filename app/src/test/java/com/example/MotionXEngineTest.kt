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

    private fun buildSyntheticPcm(sampleRate: Int, segments: List<Triple<Float, Float, Float>>): ShortArray {
        val totalDur = segments.maxOfOrNull { it.second } ?: 0f
        val pcm = ShortArray((totalDur * sampleRate).toInt())
        for ((startSec, endSec, amp) in segments) {
            if (amp <= 0f) continue
            val s0 = (startSec * sampleRate).toInt().coerceIn(0, pcm.size)
            val s1 = (endSec * sampleRate).toInt().coerceIn(s0, pcm.size)
            for (i in s0 until s1) {
                val t = i.toDouble() / sampleRate
                pcm[i] = (kotlin.math.sin(2.0 * Math.PI * 200.0 * t) * amp * 26000.0).toInt().toShort()
            }
        }
        return pcm
    }

    @Test
    fun parseWavBytes_skipsListAndJunkMetadataChunksBeforeData() {
        val sampleRate = 44100
        val sampleCount = 4410 // 0.1s
        val samples = ShortArray(sampleCount) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 18000.0).toInt().toShort()
        }
        val junkPayload = ByteArray(10) { 0x42 }
        val listPayload = "INFOISFTLavf".toByteArray(Charsets.US_ASCII)
        val dataBytes = sampleCount * 2
        val totalPayload = 4 + (8 + 16) + (8 + junkPayload.size) + (8 + listPayload.size) + (8 + dataBytes)
        val bb = java.nio.ByteBuffer.allocate(8 + totalPayload).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(totalPayload)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(1)
        bb.putShort(1)
        bb.putInt(sampleRate)
        bb.putInt(sampleRate * 2)
        bb.putShort(2)
        bb.putShort(16)
        bb.put("JUNK".toByteArray(Charsets.US_ASCII))
        bb.putInt(junkPayload.size)
        bb.put(junkPayload)
        bb.put("LIST".toByteArray(Charsets.US_ASCII))
        bb.putInt(listPayload.size)
        bb.put(listPayload)
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataBytes)
        samples.forEach { bb.putShort(it) }

        val engine = AudioStudioEngine(org.robolectric.RuntimeEnvironment.getApplication())
        val decoded = engine.parseWavBytesToMono44100(bb.array())
        assertEquals(sampleCount, decoded.size)
        assertEquals(samples[100], decoded[100])
        assertEquals(samples[2000], decoded[2000])
    }

    @Test
    fun analyzePcmSamples_detectsSpeechBursts_filtersShortClicks_andBuildsEnvelope() {
        val sr = 44100
        // 0-0.6 silence, 0.6-0.68 short click (<0.18s), 1.2-2.6 speech 1, 2.6-3.3 silence, 3.3-4.8 speech 2, 4.8-5.2 silence
        val pcm = buildSyntheticPcm(
            sr,
            listOf(
                Triple(0f, 0.6f, 0f),
                Triple(0.6f, 0.68f, 0.9f),
                Triple(1.2f, 2.6f, 0.85f),
                Triple(2.6f, 3.3f, 0f),
                Triple(3.3f, 4.8f, 0.80f),
                Triple(4.8f, 5.2f, 0f)
            )
        )
        val engine = AudioStudioEngine(org.robolectric.RuntimeEnvironment.getApplication())
        val analysis = engine.analyzePcmSamples(pcm, sr, targetSpeakers = 1)

        assertEquals(5.2f, analysis.durationSec, 0.05f)
        assertEquals(2, analysis.utterances.size)
        assertEquals(1.2f, analysis.utterances[0].startSec, 0.15f)
        assertEquals(2.6f, analysis.utterances[0].endSec, 0.15f)
        assertEquals(3.3f, analysis.utterances[1].startSec, 0.15f)
        assertEquals(4.8f, analysis.utterances[1].endSec, 0.15f)
        assertTrue(analysis.rmsEnvelope.isNotEmpty())
        assertTrue(analysis.amplitudeAt(1.9f) > 0.5f)
        assertTrue(analysis.amplitudeAt(0.2f) < 0.05f)
        assertTrue(analysis.amplitudeAt(2.95f) < 0.05f)
    }

    @Test
    fun computeExactBoundaries_zeroDriftAcrossAllThreeCases() {
        val engine = AudioStudioEngine(org.robolectric.RuntimeEnvironment.getApplication())
        // Case 1: lines == utterances -> exact pause midpoints
        val utts2 = listOf(
            UtteranceSegment(0.5f, 2.0f, 130f, 0),
            UtteranceSegment(3.0f, 5.0f, 210f, 1)
        )
        val a2 = AudioAnalysisResult(6.0f, 44100, emptyList(), utts2, List(120) { 0.5f }, 0.05f)
        val b1 = engine.computeExactBoundaries(listOf("First line", "Second line"), a2)
        assertEquals(3, b1.size)
        assertEquals(0f, b1.first(), 0.001f)
        assertEquals(2.5f, b1[1], 0.01f)
        assertEquals(6.0f, b1.last(), 0.001f)

        // Case 2: utterances > lines -> DP partition merges small pause and preserves long pause cut
        val utts4 = listOf(
            UtteranceSegment(0.2f, 1.4f, 130f, 0),
            UtteranceSegment(1.8f, 3.0f, 130f, 0),
            UtteranceSegment(4.2f, 5.6f, 210f, 1),
            UtteranceSegment(6.0f, 7.6f, 210f, 1)
        )
        val a4 = AudioAnalysisResult(8.0f, 44100, emptyList(), utts4, List(160) { 0.5f }, 0.05f)
        val b2 = engine.computeExactBoundaries(
            listOf("First long line with several words", "Second long line with several words"),
            a4
        )
        assertEquals(3, b2.size)
        assertEquals(0f, b2.first(), 0.001f)
        assertEquals(3.6f, b2[1], 0.05f)
        assertEquals(8.0f, b2.last(), 0.001f)

        // Case 3: lines > utterances -> snaps split to deepest RMS energy valley
        val env = MutableList(160) { 0.75f }
        // Place a clear valley around 3.2s (index 64)
        for (i in 61..67) env[i] = 0.02f
        // Place a clear valley around 5.8s (index 116)
        for (i in 113..119) env[i] = 0.02f
        val a1 = AudioAnalysisResult(
            8.0f,
            44100,
            emptyList(),
            listOf(UtteranceSegment(0.2f, 7.8f, 140f, 0)),
            env,
            0.05f
        )
        val b3 = engine.computeExactBoundaries(
            listOf("আমি বাজারে যাচ্ছি", "সেখানে সবজি কিনব", "তারপর বাড়ি ফিরব"),
            a1
        )
        assertEquals(4, b3.size)
        assertEquals(0f, b3.first(), 0.001f)
        assertEquals(8.0f, b3.last(), 0.001f)
        for (i in 0 until b3.lastIndex) assertTrue(b3[i] < b3[i + 1])
    }

    @Test
    fun alignExistingProjectAndBuildA2V_matchDurationExactly_andKeepAllLines() {
        val engine = AudioStudioEngine(org.robolectric.RuntimeEnvironment.getApplication())
        val analysis = AudioAnalysisResult(
            durationSec = 9.0f,
            sampleRate = 44100,
            peaks = List(120) { 0.4f },
            utterances = listOf(
                UtteranceSegment(1.2f, 3.6f, 130f, 0),
                UtteranceSegment(4.4f, 6.4f, 220f, 1),
                UtteranceSegment(7.0f, 8.8f, 135f, 0)
            ),
            rmsEnvelope = List(180) { 0.4f },
            envelopeStepSec = 0.05f
        )

        val existing = ProjectDocument(
            title = "Shop Story",
            mode = VideoMode.CARTOON_2D,
            cartoonScenes = listOf(
                CartoonScene(isTitleCard = true, text = "Shop Story", durationSec = 4.0f),
                CartoonScene(speaker = "Rafi", text = "Hello Mina", durationSec = 2.0f),
                CartoonScene(speaker = "Mina", text = "Hello Rafi", durationSec = 2.0f),
                CartoonScene(speaker = "Rafi", text = "Let us work", durationSec = 2.0f)
            )
        )
        val aligned = engine.alignExistingProjectToAudio(existing, "/tmp/test.wav", "test.wav", analysis)
        assertEquals(0f, aligned.audioOffsetSec, 0.001f)
        assertEquals(9.0f, aligned.totalDurationSec, 0.05f)
        assertTrue("Title card should fit inside lead silence", aligned.cartoonScenes[0].durationSec <= 1.3f)

        val transcript = "Rafi: Come to the shop.\nMina: I am already here!\nRafi: Great, open the ledger."
        val a2v = engine.buildAudioToVideoProject("Ledger", transcript, "/tmp/test.wav", "test.wav", analysis, AspectRatio.RATIO_9_16)
        assertEquals(3, a2v.cartoonScenes.size)
        assertEquals(9.0f, a2v.totalDurationSec, 0.05f)
        assertEquals(0f, a2v.audioOffsetSec, 0.001f)
        assertFalse(a2v.cartoonScenes.any { it.text.contains("Voice segment") })
        val s0RafiX = a2v.cartoonScenes[0].actors.first { it.id == "rafi" }.x
        val s1RafiX = a2v.cartoonScenes[1].actors.first { it.id == "rafi" }.x
        val s2RafiX = a2v.cartoonScenes[2].actors.first { it.id == "rafi" }.x
        assertEquals(s0RafiX, s1RafiX, 0.001f)
        assertEquals(s0RafiX, s2RafiX, 0.001f)
    }

    @Test
    fun timedSyncVoiceover_andCcSubtitlesRenderCleanly() {
        val project = ProjectDocument(
            title = "Honest Shop",
            mode = VideoMode.CARTOON_2D,
            aspectRatio = AspectRatio.RATIO_9_16,
            cartoonScenes = listOf(
                CartoonScene(isTitleCard = true, text = "Honest Shop", durationSec = 2.0f),
                CartoonScene(
                    speaker = "Rafi",
                    text = "Every penny we earned is recorded clearly in this book.",
                    emotion = CharacterEmotion.EMOTIONAL,
                    bgId = "shop",
                    durationSec = 4.5f,
                    motionGraphic = MotionGraphicCard(panelTitle = "Ledger", moneyBadge = "$5,000 Saved"),
                    actors = listOf(ActorSpec("rafi", "Rafi", 0.34f, action = CharacterAction.WRITE))
                ),
                CartoonScene(
                    speaker = "Mina",
                    text = "তোমার সততা আমাদের সবচেয়ে বড় শক্তি!",
                    emotion = CharacterEmotion.HAPPY,
                    bgId = "shop",
                    durationSec = 3.5f,
                    actors = listOf(ActorSpec("mina", "Mina", 0.66f, action = CharacterAction.TALK))
                )
            )
        )

        val report = StoryAndJsonEngine.analyzeVoiceoverProject(project)
        assertEquals(2, report.lines.size)
        assertEquals(10.0f, report.totalDurationSec, 0.01f)
        assertEquals(2.0f, report.lines[0].startSec, 0.01f)
        assertEquals(6.5f, report.lines[0].endSec, 0.01f)
        assertEquals(6.5f, report.lines[1].startSec, 0.01f)
        assertEquals(10.0f, report.lines[1].endSec, 0.01f)
        assertTrue(report.lines[0].suggestedRate in 0.60f..1.25f)
        assertTrue(report.timedSyncScript.contains("00:02.0–00:06.5"))
        assertTrue(report.timedSyncScript.contains("00:06.5–00:10.0"))
        assertFalse(report.cleanScript.contains("Rafi:"))
        assertFalse(report.cleanScript.contains("["))

        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        SubtitleStyle.entries.forEach { st ->
            MotionXRenderer.drawFrame(canvas, 720, 1280, project.copy(subtitleStyle = st), 4.0f)
            MotionXRenderer.drawFrame(canvas, 720, 1280, project.copy(subtitleStyle = st), 8.0f)
        }
        bmp.recycle()
    }

    @Test
    fun durationPlan_andMarkdownJsonPrompts_andBanglaScreenshotProtocol() {
        val p30 = StoryAndJsonEngine.computeDurationPlan(0.5f, VideoMode.TEXT_MOTION)
        val p1 = StoryAndJsonEngine.computeDurationPlan(1.0f, VideoMode.TEXT_MOTION)
        val p5 = StoryAndJsonEngine.computeDurationPlan(5.0f, VideoMode.CARTOON_2D)
        val p10 = StoryAndJsonEngine.computeDurationPlan(10.0f, VideoMode.TEXT_MOTION)

        assertEquals(30, p30.totalSeconds)
        assertEquals(60, p1.totalSeconds)
        assertEquals(300, p5.totalSeconds)
        assertEquals(600, p10.totalSeconds)
        assertTrue(p30.sceneCountMin < p1.sceneCountMin)
        assertTrue(p1.sceneCountMax < p10.sceneCountMax)
        assertTrue(p10.approxWords > p1.approxWords * 8)

        val cartoonPrompt = StoryAndJsonEngine.buildCartoonAiPrompt("Village Honesty", AspectRatio.RATIO_9_16, fullDetails = true, durationMinutes = 3.0f)
        assertTrue(cartoonPrompt.contains("```json"))
        assertTrue(cartoonPrompt.contains("180 seconds"))
        assertTrue(cartoonPrompt.contains("targetDurationSec"))

        val textMotionPrompt = StoryAndJsonEngine.buildTextMotionAiPrompt("My Expense Tracker App Promo", TextMotionTheme.BLACK_YELLOW, AspectRatio.RATIO_9_16, durationMinutes = 2.0f)
        assertTrue(textMotionPrompt.contains("```json"))
        assertTrue(textMotionPrompt.contains("স্ক্রিনশট"))
        assertTrue(textMotionPrompt.contains("120 seconds"))
        assertTrue(textMotionPrompt.contains("targetDurationSec"))
    }

    @Test
    fun parseFencedMarkdownJson_andRenderAll14KineticBlocksAndWalkRunPoses() {
        val fenced = """
            Here is your motion video JSON:
            ```json
            {
              "theme": "blackyellow",
              "ratio": "9:16",
              "targetDurationSec": 56,
              "scenes": [
                {"type": "hook", "label": "INTRO", "title": "Build Smarter Videos Fast", "highlight": "Smarter", "subtitle": "Build smarter videos fast with kinetic motion.", "duration": 4.0},
                {"type": "problem", "title": "Slow Manual Editing Wastes Hours", "highlight": "3x slower", "subtitle": "Manual editing wastes hours every week.", "duration": 4.0},
                {"type": "solution", "title": "One Prompt Builds Every Scene", "highlight": "10x faster", "subtitle": "One prompt builds every scene cleanly.", "duration": 4.0},
                {"type": "stats", "title": "Viewer Retention Boost", "highlight": "94%", "subtitle": "Retention rises to ninety four percent.", "duration": 4.0},
                {"type": "bars", "title": "Performance Breakdown", "items": ["Speed 96%", "Clarity 92%", "Design 98%"], "subtitle": "Speed, clarity, and design hit top scores.", "duration": 4.0},
                {"type": "steps", "title": "Three Quick Steps", "items": ["Copy Prompt", "Paste JSON", "Export MP4"], "subtitle": "Copy prompt, paste JSON, and export MP4.", "duration": 4.0},
                {"type": "list", "title": "Included Features", "items": ["Kinetic Type", "Auto Sync", "Bangla CC"], "subtitle": "Includes kinetic type, auto sync, and Bangla captions.", "duration": 4.0},
                {"type": "grid", "title": "Built For Creators", "items": ["Reels", "Shorts", "Explainers", "Promos"], "subtitle": "Made for reels, shorts, explainers, and promos.", "duration": 4.0},
                {"type": "book", "title": "Clarity multiplies attention.", "highlight": "MotionX Studio", "subtitle": "Clarity multiplies attention.", "duration": 4.0},
                {"type": "toggle", "title": "Old Way / New Way", "highlight": "Instant Pro Motion", "subtitle": "Switch from the old way to the new way.", "duration": 4.0},
                {"type": "question", "title": "Ready To Launch Your App?", "highlight": "Ask yourself", "subtitle": "Are you ready to launch your app?", "duration": 4.0},
                {"type": "yellowbox", "title": "Stand Out On Every Feed", "highlight": "VIRAL", "subtitle": "Stand out on every feed today.", "duration": 4.0},
                {"type": "stick", "title": "Grow Deep Roots First", "iconHint": "roots", "subtitle": "Grow deep roots before chasing speed.", "duration": 4.0},
                {"type": "cta", "title": "Try MotionX Now", "highlight": "START FREE", "subtitle": "Try MotionX right now.", "duration": 4.0}
              ]
            }
            ```
        """.trimIndent()

        val project = StoryAndJsonEngine.parseJsonToProject(fenced)
        assertEquals(VideoMode.TEXT_MOTION, project.mode)
        assertEquals(14, project.textMotionScenes.size)

        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        // Render every block at enter (0.4s), mid (1.8s), and settle (3.2s)
        for (i in 0 until 14) {
            val baseT = i * 4.0f
            MotionXRenderer.drawFrame(canvas, 720, 1280, project, baseT + 0.4f)
            MotionXRenderer.drawFrame(canvas, 720, 1280, project, baseT + 1.8f)
            MotionXRenderer.drawFrame(canvas, 720, 1280, project, baseT + 3.2f)
        }

        // Also smoke-test fixed 2D character poses (WALK/RUN/IDLE/TALK/JUMP/SIT) across frames with lungi & saree
        val poseActions = listOf(
            CharacterAction.WALK,
            CharacterAction.RUN,
            CharacterAction.IDLE,
            CharacterAction.TALK,
            CharacterAction.JUMP,
            CharacterAction.SIT
        )
        for (act in poseActions) {
            val charDoc = ProjectDocument(
                title = "Kinematics",
                mode = VideoMode.CARTOON_2D,
                cartoonScenes = listOf(
                    CartoonScene(
                        speaker = "Rafi",
                        text = "Testing smooth pose $act.",
                        bgId = "village",
                        durationSec = 4.0f,
                        actors = listOf(
                            ActorSpec("rafi", "Rafi", 0.30f, action = act),
                            ActorSpec("mother", "Mother", 0.56f, action = act, facingLeft = true),
                            ActorSpec("grandpa", "Grandpa", 0.78f, action = act, facingLeft = true)
                        )
                    )
                )
            )
            listOf(0.15f, 0.55f, 1.05f, 1.75f).forEach { t ->
                MotionXRenderer.drawFrame(canvas, 720, 1280, charDoc, t)
            }
        }
        bmp.recycle()
    }

    @Test
    fun buildAudioToVideo_textMotionMode_syncsExactDurationsAndBlocks() {
        val engine = AudioStudioEngine(org.robolectric.RuntimeEnvironment.getApplication())
        val analysis = AudioAnalysisResult(
            durationSec = 12.0f,
            sampleRate = 44100,
            peaks = List(120) { 0.45f },
            utterances = listOf(
                UtteranceSegment(0.2f, 3.6f, 140f, 0),
                UtteranceSegment(4.2f, 7.6f, 145f, 0),
                UtteranceSegment(8.4f, 11.8f, 140f, 0)
            ),
            rmsEnvelope = List(240) { 0.45f },
            envelopeStepSec = 0.05f
        )

        val transcript = """
            Stop wasting hours editing by hand.
            Our kinetic engine boosts retention by 94%!
            Ready to launch your next viral video?
        """.trimIndent()

        val tmxProj = engine.buildAudioToVideoProject(
            title = "Motion Promo",
            transcript = transcript,
            wavPath = "/tmp/promo.wav",
            wavName = "promo.wav",
            analysis = analysis,
            ratio = AspectRatio.RATIO_9_16,
            mode = VideoMode.TEXT_MOTION,
            textMotionTheme = TextMotionTheme.NEON_RETRO
        )

        assertEquals(VideoMode.TEXT_MOTION, tmxProj.mode)
        assertEquals(TextMotionTheme.NEON_RETRO, tmxProj.textMotionTheme)
        assertEquals(3, tmxProj.textMotionScenes.size)
        assertEquals(12.0f, tmxProj.totalDurationSec, 0.05f)
        assertEquals(TextMotionBlockType.HOOK, tmxProj.textMotionScenes[0].type)
        assertEquals(TextMotionBlockType.STATS, tmxProj.textMotionScenes[1].type)
        assertEquals("94%", tmxProj.textMotionScenes[1].highlight)
        assertEquals(TextMotionBlockType.CTA, tmxProj.textMotionScenes[2].type)
        assertEquals("/tmp/promo.wav", tmxProj.audioPath)

        // Also verify alignExistingProjectToAudio matches TEXT_MOTION scenes with zero drift
        val aligned = engine.alignExistingProjectToAudio(tmxProj, "/tmp/promo.wav", "promo.wav", analysis)
        assertEquals(12.0f, aligned.totalDurationSec, 0.05f)
        assertEquals(3, aligned.textMotionScenes.size)
        assertTrue(aligned.textMotionScenes[0].speechStartSec >= 0.1f)
        assertTrue(aligned.textMotionScenes[0].speechEndSec > aligned.textMotionScenes[0].speechStartSec)
    }

    @Test
    fun speechSyncHelper_locksActiveWindow_weightsPunctuation_andChunksClauses() {
        // Active speech window holds word 0 during lead-in silence and holds end during trailing silence
        val pLead = com.example.engine.render.SpeechSyncHelper.computeSpeechProgress(0.3f, 5.0f, 1.0f, 4.0f)
        val pMid = com.example.engine.render.SpeechSyncHelper.computeSpeechProgress(2.5f, 5.0f, 1.0f, 4.0f)
        val pTail = com.example.engine.render.SpeechSyncHelper.computeSpeechProgress(4.7f, 5.0f, 1.0f, 4.0f)
        assertEquals(0f, pLead, 0.001f)
        assertEquals(0.5f, pMid, 0.001f)
        assertEquals(1f, pTail, 0.001f)

        // Fallback to linear progress when no speech window attached
        assertEquals(0.4f, com.example.engine.render.SpeechSyncHelper.computeSpeechProgress(2.0f, 5.0f, -1f, -1f), 0.001f)

        // Punctuation pauses add realistic weight in both English and Bangla
        val wPlain = com.example.engine.render.SpeechSyncHelper.computeWordWeights(listOf("stop", "now"))
        val wPause = com.example.engine.render.SpeechSyncHelper.computeWordWeights(listOf("stop.", "now"))
        assertTrue(wPause[0] > wPlain[0] + 1.0f)

        val bnWeights = com.example.engine.render.SpeechSyncHelper.computeWordWeights(listOf("হ্যালো,", "আমি", "বৃষ্টি", "দেখছি।"))
        assertEquals(4, bnWeights.size)
        assertTrue(bnWeights[0] > bnWeights[1])

        // Clause-aware chunking prefers breaking at punctuation rather than mid-phrase
        val sentence = listOf("One", "two", "three", "four", "five,", "six", "seven", "eight", "nine", "ten")
        val chunk0 = com.example.engine.render.SpeechSyncHelper.resolvePhraseWindow(sentence, 2, maxWords = 8)
        assertEquals(0..4, chunk0)
        val chunk1 = com.example.engine.render.SpeechSyncHelper.resolvePhraseWindow(sentence, 7, maxWords = 8)
        assertEquals(5..9, chunk1)
    }

    @Test
    fun soundEffectsEngine_autoDetectsCartoonAndMotionSfx_synthesizesAndDucks() {
        // 2D Cartoon rain + thunder + phone call + birds + dog + river + coins + footsteps
        val rainCallScene = CartoonScene(
            bgId = "storm",
            timeOfDay = TimeOfDay.RAIN,
            text = "বৃষ্টি আর বজ্রপাত হচ্ছে, হঠাৎ ফোনে একটা কল এল!",
            animals = listOf("dog"),
            actors = listOf(ActorSpec("rafi", "Rafi", 0.4f, action = CharacterAction.WALK))
        )
        val rainTags = com.example.engine.SoundEffectsEngine.detectCartoonSceneSfx(rainCallScene, TimeOfDay.RAIN)
        assertTrue(com.example.engine.SfxTag.RAIN in rainTags)
        assertTrue(com.example.engine.SfxTag.PHONE_RING in rainTags || com.example.engine.SfxTag.THUNDER in rainTags)

        val villageScene = CartoonScene(
            bgId = "riverbank",
            timeOfDay = TimeOfDay.DAWN,
            text = "সকালে পাখি ডাকছে, নদীতে নৌকা চলছে আর টাকা গুনছি।",
            vehicles = listOf("rickshaw")
        )
        val villageTags = com.example.engine.SoundEffectsEngine.detectCartoonSceneSfx(villageScene, TimeOfDay.DAY)
        assertTrue(com.example.engine.SfxTag.BIRDS in villageTags)
        assertTrue(com.example.engine.SfxTag.RIVER in villageTags)
        assertTrue(com.example.engine.SfxTag.COINS in villageTags)

        val callScene = CartoonScene(
            bgId = "office",
            text = "He got a phone call on his mobile!",
            emotion = CharacterEmotion.SURPRISE
        )
        val callTags = com.example.engine.SoundEffectsEngine.detectCartoonSceneSfx(callScene)
        assertTrue(com.example.engine.SfxTag.PHONE_RING in callTags)

        // Kinetic Text Motion SFX auto-mapping
        val statsTags = com.example.engine.SoundEffectsEngine.detectTextMotionSceneSfx(
            TextMotionScene(type = TextMotionBlockType.STATS, title = "Retention", highlight = "94%")
        )
        assertTrue(com.example.engine.SfxTag.COUNT_TICKS in statsTags)
        assertTrue(com.example.engine.SfxTag.DING in statsTags)

        val toggleTags = com.example.engine.SoundEffectsEngine.detectTextMotionSceneSfx(
            TextMotionScene(type = TextMotionBlockType.TOGGLE, title = "Old vs New")
        )
        assertTrue(com.example.engine.SfxTag.TOGGLE_CLICK in toggleTags)

        val stepsTags = com.example.engine.SoundEffectsEngine.detectTextMotionSceneSfx(
            TextMotionScene(type = TextMotionBlockType.STEPS, title = "3 Steps", items = listOf("A", "B", "C"))
        )
        assertTrue(com.example.engine.SfxTag.STEP_CLICK in stepsTags)

        val questionTags = com.example.engine.SoundEffectsEngine.detectTextMotionSceneSfx(
            TextMotionScene(type = TextMotionBlockType.QUESTION, title = "Why now?")
        )
        assertTrue(com.example.engine.SfxTag.QUESTION_PING in questionTags)

        // Override mute (-tag) and add (+tag)
        val resolved = com.example.engine.SoundEffectsEngine.resolveEffectiveTags(
            autoDetected = listOf(com.example.engine.SfxTag.RAIN, com.example.engine.SfxTag.BIRDS),
            manualOverrides = listOf("-rain", "phone_ring"),
            autoSfx = true
        )
        assertFalse(com.example.engine.SfxTag.RAIN in resolved)
        assertTrue(com.example.engine.SfxTag.BIRDS in resolved)
        assertTrue(com.example.engine.SfxTag.PHONE_RING in resolved)

        // Every SfxTag synthesizes non-silent, clipping-free PCM audio
        com.example.engine.SfxTag.entries.forEach { tag ->
            val pcm = com.example.engine.SoundEffectsEngine.renderSingleSfxPcm(tag, 0.5f, seed = 42)
            assertTrue("Tag ${tag.id} should not be empty", pcm.isNotEmpty())
            val maxAbs = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("Tag ${tag.id} should be audible (maxAbs=$maxAbs)", maxAbs > 200)
            assertTrue("Tag ${tag.id} should not clip", maxAbs <= 32767)
        }

        // Ducking reduces ambient SFX level when strong voiceover is present
        val rainProj = ProjectDocument(
            mode = VideoMode.CARTOON_2D,
            sfxEnabled = true,
            sfxVolume = 0.8f,
            cartoonScenes = listOf(CartoonScene(bgId = "storm", timeOfDay = TimeOfDay.RAIN, text = "Rain", durationSec = 2.0f))
        )
        val totalSamples = (2.0f * AudioStudioEngine.SAMPLE_RATE).toInt()
        val loudVoice = ShortArray(totalSamples) { i -> (kotlin.math.sin(i * 0.05) * 22000.0).toInt().toShort() }
        val sfxDry = com.example.engine.SoundEffectsEngine.renderProjectSfxPcm(rainProj, voicePcm = null)
        val sfxDucked = com.example.engine.SoundEffectsEngine.renderProjectSfxPcm(rainProj, voicePcm = loudVoice)
        val dryRms = kotlin.math.sqrt(sfxDry.map { (it / 32768.0).let { v -> v * v } }.average())
        val duckedRms = kotlin.math.sqrt(sfxDucked.map { (it / 32768.0).let { v -> v * v } }.average())
        assertTrue("SFX should duck smoothly beneath voice (dry=$dryRms, ducked=$duckedRms)", duckedRms < dryRms * 0.72)
    }

    @Test
    fun serializeProject_roundTripsSfxSettingsAndSpeechWindows() {
        val original = ProjectDocument(
            title = "Synced Motion",
            mode = VideoMode.TEXT_MOTION,
            sfxEnabled = true,
            sfxVolume = 0.45f,
            autoSfx = false,
            textMotionScenes = listOf(
                TextMotionScene(
                    type = TextMotionBlockType.HOOK,
                    title = "Boom!",
                    subtitle = "Hello world",
                    durationSec = 3.2f,
                    sfxTags = listOf("whoosh", "impact"),
                    speechStartSec = 0.25f,
                    speechEndSec = 2.85f
                )
            )
        )
        val json = StoryAndJsonEngine.serializeProject(original)
        val loaded = StoryAndJsonEngine.deserializeProject(json)
        assertEquals(true, loaded.sfxEnabled)
        assertEquals(0.45f, loaded.sfxVolume, 0.01f)
        assertEquals(false, loaded.autoSfx)
        assertEquals(listOf("whoosh", "impact"), loaded.textMotionScenes[0].sfxTags)
        assertEquals(0.25f, loaded.textMotionScenes[0].speechStartSec, 0.01f)
        assertEquals(2.85f, loaded.textMotionScenes[0].speechEndSec, 0.01f)
    }

    @Test
    fun attachAutoSfx_materializesTagsWithoutOverwritingManualOverrides() {
        val cartoon = ProjectDocument(
            title = "Rainy Call",
            mode = VideoMode.CARTOON_2D,
            autoSfx = true,
            cartoonScenes = listOf(
                CartoonScene(bgId = "village_road", timeOfDay = TimeOfDay.RAIN, text = "বৃষ্টি পড়ছে, একটা ফোন কল এল"),
                CartoonScene(bgId = "room", text = "Quiet room", sfxTags = listOf("-whoosh", "bell"))
            )
        )
        val attachedCartoon = com.example.engine.SoundEffectsEngine.attachAutoSfx(cartoon)
        assertTrue(attachedCartoon.cartoonScenes[0].sfxTags.contains("rain"))
        assertTrue(attachedCartoon.cartoonScenes[0].sfxTags.contains("phone_ring"))
        assertEquals(listOf("-whoosh", "bell"), attachedCartoon.cartoonScenes[1].sfxTags)

        val motion = ProjectDocument(
            title = "Growth Metrics",
            mode = VideoMode.TEXT_MOTION,
            autoSfx = true,
            textMotionScenes = listOf(
                TextMotionScene(type = TextMotionBlockType.STATS, title = "3x Growth"),
                TextMotionScene(type = TextMotionBlockType.TOGGLE, title = "Switch On", sfxTags = listOf("ding"))
            )
        )
        val attachedMotion = com.example.engine.SoundEffectsEngine.attachAutoSfx(motion)
        assertTrue(attachedMotion.textMotionScenes[0].sfxTags.contains("count_ticks"))
        assertEquals(listOf("ding"), attachedMotion.textMotionScenes[1].sfxTags)

        // Calling again is idempotent
        val reattached = com.example.engine.SoundEffectsEngine.attachAutoSfx(attachedMotion)
        assertEquals(attachedMotion.textMotionScenes[0].sfxTags, reattached.textMotionScenes[0].sfxTags)
    }

    @Test
    fun cartesiaVoiceDetection_classifiesAllFiveCategoriesInBanglaAndEnglish() {
        assertEquals(
            CartesiaVoiceCategory.GHOST,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("ভূত", null, CharacterEmotion.FEAR, "কে হাঁটছে?")
        )
        assertEquals(
            CartesiaVoiceCategory.GHOST,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("Shadow Ghost")
        )
        assertEquals(
            CartesiaVoiceCategory.OLD,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("Dada")
        )
        assertEquals(
            CartesiaVoiceCategory.OLD,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("বৃদ্ধ বাবা")
        )
        assertEquals(
            CartesiaVoiceCategory.BOY,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("Little Boy")
        )
        assertEquals(
            CartesiaVoiceCategory.BOY,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("খোকা")
        )
        assertEquals(
            CartesiaVoiceCategory.GIRL,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("Mina")
        )
        assertEquals(
            CartesiaVoiceCategory.GIRL,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("মা")
        )
        assertEquals(
            CartesiaVoiceCategory.YOUNG,
            com.example.engine.CartesiaTtsEngine.detectVoiceCategory("Narrator")
        )
    }

    @Test
    fun cartesiaAutoAssign_selectsDistinctVoicesForAllFiveSlots() {
        val sampleVoices = listOf(
            com.example.engine.CartesiaRemoteVoice("v-ghost", "Whisper Ghost", "eerie dark horror", "en", "neutral"),
            com.example.engine.CartesiaRemoteVoice("v-old", "Wise Elder", "mature grandfather warm", "en", "masculine"),
            com.example.engine.CartesiaRemoteVoice("v-boy", "Sunny Kid", "playful bright boy", "en", "masculine"),
            com.example.engine.CartesiaRemoteVoice("v-girl", "Sweet Maya", "soft woman warm", "bn", "feminine"),
            com.example.engine.CartesiaRemoteVoice("v-young", "Clear Narrator", "friendly young storyteller", "en", "masculine")
        )
        val assigned = com.example.engine.CartesiaTtsEngine.autoAssignVoiceCategories(sampleVoices)
        assertEquals("v-ghost", assigned[CartesiaVoiceCategory.GHOST])
        assertEquals("v-old", assigned[CartesiaVoiceCategory.OLD])
        assertEquals("v-boy", assigned[CartesiaVoiceCategory.BOY])
        assertEquals("v-girl", assigned[CartesiaVoiceCategory.GIRL])
        assertEquals("v-young", assigned[CartesiaVoiceCategory.YOUNG])
    }

    @Test
    fun jsonTo3D_parsesMode3D_attachesSfx_andRendersAllEnvironments() {
        val raw = """
            ```json
            {
              "title": "Village 3D Test",
              "mode": "3d",
              "aspect_ratio": "9:16",
              "scenes": [
                {
                  "bg": "village",
                  "duration": 4.0,
                  "speaker": "Rafi",
                  "emotion": "happy",
                  "text": "চলো স্কুলে যাই!",
                  "actors": [{"id": "rafi", "x": 0.4, "y": 0.88, "action": "walk"}]
                },
                {
                  "bg": "graveyard",
                  "duration": 4.0,
                  "speaker": "Ghost",
                  "emotion": "fear",
                  "text": "কে ওখানে?",
                  "actors": [{"id": "dada", "x": 0.5, "y": 0.86, "action": "cry"}]
                }
              ]
            }
            ```
        """.trimIndent()
        val parsed = StoryAndJsonEngine.parseJsonToProject(raw, AspectRatio.RATIO_9_16)
        assertEquals(VideoMode.ANIMATION_3D, parsed.mode)
        assertEquals(2, parsed.sceneCount)

        val withSfx = com.example.engine.SoundEffectsEngine.attachAutoSfx(parsed)
        assertTrue(withSfx.cartoonScenes[0].sfxTags.isNotEmpty())
        assertTrue(com.example.engine.SoundEffectsEngine.hasActiveSfx(withSfx))

        // Render smoke test across all 8 3D environments
        val bmp = android.graphics.Bitmap.createBitmap(360, 640, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val envs = listOf("village", "city", "bedroom", "living_room", "office", "mosque", "graveyard", "park_sunset")
        val demo3D = ProjectDocument(
            title = "3D Smoke",
            mode = VideoMode.ANIMATION_3D,
            aspectRatio = AspectRatio.RATIO_9_16,
            cartoonScenes = envs.mapIndexed { i, bg ->
                CartoonScene(
                    bgId = bg,
                    speaker = if (i % 2 == 0) "Rafi" else "Mina",
                    text = "Testing 3D $bg scene",
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.35f, 0.88f, action = CharacterAction.WALK),
                        ActorSpec("mina", "Mina", 0.65f, 0.86f, action = CharacterAction.TALK, facingLeft = true)
                    )
                )
            }
        )
        envs.indices.forEach { i ->
            MotionXRenderer.drawFrame(canvas, 360, 640, demo3D, i * 4.0f + 1.2f)
        }
        bmp.recycle()
    }
}

