package com.studio.app

import com.studio.app.data.MotionXCatalog
import com.studio.app.engine.*
import com.studio.app.engine.render.BanglaFolkStyle
import com.studio.app.engine.render.SkeletalRig2D
import com.studio.app.engine.render.SpeechSyncHelper
import com.studio.app.model.*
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
        assertEquals(1, project.cartoonScenes.size)
        val sc = project.cartoonScenes.first()
        assertEquals(CharacterEmotion.EMOTIONAL, sc.emotion)
        assertEquals("shop", sc.bgId)
        assertEquals(2, sc.actors.size)
        assertNotNull(sc.motionGraphic)
        assertEquals("$5,000 Saved", sc.motionGraphic?.moneyBadge)
    }

    @Test
    fun parseLegacyKineticFieldsJson_gracefullyIgnoresKineticFieldsAndBuilds2DScenes() {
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
        assertEquals(AspectRatio.RATIO_1_1, project.aspectRatio)
        assertEquals(2, project.cartoonScenes.size)
        assertEquals("Turn JSON into video.", project.cartoonScenes[0].text)
        assertEquals(CharacterEmotion.EXCITED, project.cartoonScenes[0].emotion)
        assertEquals("Paste, preview, and export.", project.cartoonScenes[1].text)
    }

    @Test
    fun parseLegacySemi3DArtLook_mapsGracefullyToDepth() {
        val raw = """
            {
              "title": "Legacy Look",
              "artLook": "SEMI_3D",
              "cartoonScenes": [
                {"speaker": "Rafi", "text": "Hello village!"}
              ]
            }
        """.trimIndent()
        val restored = StoryAndJsonEngine.deserializeProject(raw)
        assertEquals(ArtLook.DEPTH, restored.artLook)
        assertEquals(1, restored.cartoonScenes.size)
    }

    @Test
    fun voiceoverCleanScript_hasZeroExtraText_andEmotionScriptHasSlowerCues() {
        val project = ProjectDocument(
            title = "Quiet Sacrifice",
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

        assertFalse(report.cleanScript.contains("মা:"))
        assertFalse(report.cleanScript.contains("বর্ণনা:"))
        assertFalse(report.cleanScript.contains("রফি:"))
        assertFalse(report.cleanScript.contains("[রাত]"))
        assertTrue(report.cleanScript.contains("সাবধানে যেও খোকা"))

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

        assertEquals("hospital", project.cartoonScenes[0].bgId)
        assertTrue(project.cartoonScenes[0].actors.size >= 2)

        assertEquals("hospital", project.cartoonScenes[1].bgId)
        assertEquals(MotionPanelKind.JAR, project.cartoonScenes[1].motionGraphic?.kind)

        assertEquals("hospital", project.cartoonScenes[2].bgId)
        assertEquals(true, project.cartoonScenes[2].motionGraphic?.isPhoneMockup)
    }

    @Test
    fun rendererSmokeTest_rendersAllBackgroundsCharactersActionsAndDances() {
        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)

        MotionXCatalog.backgrounds.forEachIndexed { idx, bg ->
            val rig = MotionXCatalog.characters[idx % MotionXCatalog.characters.size]
            val act = CharacterAction.entries[idx % CharacterAction.entries.size]
            val dance = DanceStyle.entries[idx % DanceStyle.entries.size]
            val doc = ProjectDocument(
                title = bg.name,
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

        assertEquals("Rafi", project.cartoonScenes[0].speaker)
        assertEquals("Mina", project.cartoonScenes[1].speaker)
        assertEquals("Rafi", project.cartoonScenes[2].speaker)

        assertTrue(project.cartoonScenes.all { it.bgId == "shop" })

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
        val sampleCount = 4410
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

        val env = MutableList(160) { 0.75f }
        for (i in 61..67) env[i] = 0.02f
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
    fun durationPlan_andMarkdownJsonPrompts_generate2DSpecs() {
        val p30 = StoryAndJsonEngine.computeDurationPlan(0.5f)
        val p1 = StoryAndJsonEngine.computeDurationPlan(1.0f)
        val p5 = StoryAndJsonEngine.computeDurationPlan(5.0f)
        val p10 = StoryAndJsonEngine.computeDurationPlan(10.0f)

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
    }

    @Test
    fun parseFencedMarkdownJson_andRenderWalkRunPoses() {
        val fenced = """
            Here is your 2D story JSON:
            ```json
            {
              "title": "Village Walk",
              "aspect_ratio": "9:16",
              "scenes": [
                {"speaker": "Rafi", "bg": "village", "text": "Walking down the path.", "duration": 4.0, "actors": [{"id": "rafi", "x": 0.35, "action": "walk"}]},
                {"speaker": "Rafi", "bg": "village", "text": "Running fast!", "duration": 4.0, "actors": [{"id": "rafi", "x": 0.65, "action": "run"}]}
              ]
            }
            ```
        """.trimIndent()

        val project = StoryAndJsonEngine.parseJsonToProject(fenced)
        assertEquals("Village Walk", project.title)
        assertEquals(2, project.cartoonScenes.size)

        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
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
    fun speechSyncHelper_locksActiveWindow_weightsPunctuation_andChunksClauses() {
        val pLead = SpeechSyncHelper.computeSpeechProgress(0.3f, 5.0f, 1.0f, 4.0f)
        val pMid = SpeechSyncHelper.computeSpeechProgress(2.5f, 5.0f, 1.0f, 4.0f)
        val pTail = SpeechSyncHelper.computeSpeechProgress(4.7f, 5.0f, 1.0f, 4.0f)
        assertEquals(0f, pLead, 0.001f)
        assertEquals(0.5f, pMid, 0.001f)
        assertEquals(1f, pTail, 0.001f)

        assertEquals(0.4f, SpeechSyncHelper.computeSpeechProgress(2.0f, 5.0f, -1f, -1f), 0.001f)

        val wPlain = SpeechSyncHelper.computeWordWeights(listOf("stop", "now"))
        val wPause = SpeechSyncHelper.computeWordWeights(listOf("stop.", "now"))
        assertTrue(wPause[0] > wPlain[0] + 1.0f)

        val bnWeights = SpeechSyncHelper.computeWordWeights(listOf("হ্যালো,", "আমি", "বৃষ্টি", "দেখছি।"))
        assertEquals(4, bnWeights.size)
        assertTrue(bnWeights[0] > bnWeights[1])

        val sentence = listOf("One", "two", "three", "four", "five,", "six", "seven", "eight", "nine", "ten")
        val chunk0 = SpeechSyncHelper.resolvePhraseWindow(sentence, 2, maxWords = 8)
        assertEquals(0..4, chunk0)
        val chunk1 = SpeechSyncHelper.resolvePhraseWindow(sentence, 7, maxWords = 8)
        assertEquals(5..9, chunk1)
    }

    @Test
    fun soundEffectsEngine_autoDetectsCartoonSfx_synthesizesAndDucks() {
        val rainCallScene = CartoonScene(
            bgId = "storm",
            timeOfDay = TimeOfDay.RAIN,
            text = "বৃষ্টি আর বজ্রপাত হচ্ছে, হঠাৎ ফোনে একটা কল এল!",
            animals = listOf("dog"),
            actors = listOf(ActorSpec("rafi", "Rafi", 0.4f, action = CharacterAction.WALK))
        )
        val rainTags = SoundEffectsEngine.detectCartoonSceneSfx(rainCallScene, TimeOfDay.RAIN)
        assertTrue(SfxTag.RAIN in rainTags)
        assertTrue(SfxTag.PHONE_RING in rainTags || SfxTag.THUNDER in rainTags)

        val villageScene = CartoonScene(
            bgId = "riverbank",
            timeOfDay = TimeOfDay.DAWN,
            text = "সকালে পাখি ডাকছে, নদীতে নৌকা চলছে আর টাকা গুনছি।",
            vehicles = listOf("rickshaw")
        )
        val villageTags = SoundEffectsEngine.detectCartoonSceneSfx(villageScene, TimeOfDay.DAY)
        assertTrue(SfxTag.BIRDS in villageTags)
        assertTrue(SfxTag.RIVER in villageTags)
        assertTrue(SfxTag.COINS in villageTags)

        val callScene = CartoonScene(
            bgId = "office",
            text = "He got a phone call on his mobile!",
            emotion = CharacterEmotion.SURPRISE
        )
        val callTags = SoundEffectsEngine.detectCartoonSceneSfx(callScene)
        assertTrue(SfxTag.PHONE_RING in callTags)

        val resolved = SoundEffectsEngine.resolveEffectiveTags(
            autoDetected = listOf(SfxTag.RAIN, SfxTag.BIRDS),
            manualOverrides = listOf("-rain", "phone_ring"),
            autoSfx = true
        )
        assertFalse(SfxTag.RAIN in resolved)
        assertTrue(SfxTag.BIRDS in resolved)
        assertTrue(SfxTag.PHONE_RING in resolved)

        SfxTag.entries.forEach { tag ->
            val pcm = SoundEffectsEngine.renderSingleSfxPcm(tag, 0.5f, seed = 42)
            assertTrue("Tag ${tag.id} should not be empty", pcm.isNotEmpty())
            val maxAbs = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("Tag ${tag.id} should be audible (maxAbs=$maxAbs)", maxAbs > 200)
            assertTrue("Tag ${tag.id} should not clip", maxAbs <= 32767)
        }

        val rainProj = ProjectDocument(
            sfxEnabled = true,
            sfxVolume = 0.8f,
            cartoonScenes = listOf(CartoonScene(bgId = "storm", timeOfDay = TimeOfDay.RAIN, text = "Rain", durationSec = 2.0f))
        )
        val totalSamples = (2.0f * AudioStudioEngine.SAMPLE_RATE).toInt()
        val loudVoice = ShortArray(totalSamples) { i -> (kotlin.math.sin(i * 0.05) * 22000.0).toInt().toShort() }
        val sfxDry = SoundEffectsEngine.renderProjectSfxPcm(rainProj, voicePcm = null)
        val sfxDucked = SoundEffectsEngine.renderProjectSfxPcm(rainProj, voicePcm = loudVoice)
        val dryRms = kotlin.math.sqrt(sfxDry.map { (it / 32768.0).let { v -> v * v } }.average())
        val duckedRms = kotlin.math.sqrt(sfxDucked.map { (it / 32768.0).let { v -> v * v } }.average())
        assertTrue("SFX should duck smoothly beneath voice (dry=$dryRms, ducked=$duckedRms)", duckedRms < dryRms * 0.72)
    }

    @Test
    fun serializeProject_roundTripsSfxSettingsAndSpeechWindows() {
        val original = ProjectDocument(
            title = "Synced 2D Scene",
            sfxEnabled = true,
            sfxVolume = 0.45f,
            autoSfx = false,
            cartoonScenes = listOf(
                CartoonScene(
                    speaker = "Rafi",
                    text = "Hello world",
                    durationSec = 3.2f,
                    sfxTags = listOf("whoosh", "bell"),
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
        assertEquals(listOf("whoosh", "bell"), loaded.cartoonScenes[0].sfxTags)
        assertEquals(0.25f, loaded.cartoonScenes[0].speechStartSec, 0.01f)
        assertEquals(2.85f, loaded.cartoonScenes[0].speechEndSec, 0.01f)
    }

    @Test
    fun attachAutoSfx_materializesTagsWithoutOverwritingManualOverrides() {
        val cartoon = ProjectDocument(
            title = "Rainy Call",
            autoSfx = true,
            cartoonScenes = listOf(
                CartoonScene(bgId = "village_road", timeOfDay = TimeOfDay.RAIN, text = "বৃষ্টি পড়ছে, একটা ফোন কল এল"),
                CartoonScene(bgId = "room", text = "Quiet room", sfxTags = listOf("-whoosh", "bell"))
            )
        )
        val attachedCartoon = SoundEffectsEngine.attachAutoSfx(cartoon)
        assertTrue(attachedCartoon.cartoonScenes[0].sfxTags.contains("rain"))
        assertTrue(attachedCartoon.cartoonScenes[0].sfxTags.contains("phone_ring"))
        assertEquals(listOf("-whoosh", "bell"), attachedCartoon.cartoonScenes[1].sfxTags)

        val reattached = SoundEffectsEngine.attachAutoSfx(attachedCartoon)
        assertEquals(attachedCartoon.cartoonScenes[0].sfxTags, reattached.cartoonScenes[0].sfxTags)
    }

    @Test
    fun cartesiaVoiceDetection_classifiesAllFiveCategoriesInBanglaAndEnglish() {
        assertEquals(
            CartesiaVoiceCategory.GHOST,
            CartesiaTtsEngine.detectVoiceCategory("ভূত", null, CharacterEmotion.FEAR, "কে হাঁটছে?")
        )
        assertEquals(
            CartesiaVoiceCategory.GHOST,
            CartesiaTtsEngine.detectVoiceCategory("Shadow Ghost")
        )
        assertEquals(
            CartesiaVoiceCategory.OLD,
            CartesiaTtsEngine.detectVoiceCategory("Dada")
        )
        assertEquals(
            CartesiaVoiceCategory.OLD,
            CartesiaTtsEngine.detectVoiceCategory("বৃদ্ধ বাবা")
        )
        assertEquals(
            CartesiaVoiceCategory.BOY,
            CartesiaTtsEngine.detectVoiceCategory("Little Boy")
        )
        assertEquals(
            CartesiaVoiceCategory.BOY,
            CartesiaTtsEngine.detectVoiceCategory("খোকা")
        )
        assertEquals(
            CartesiaVoiceCategory.GIRL,
            CartesiaTtsEngine.detectVoiceCategory("Mina")
        )
        assertEquals(
            CartesiaVoiceCategory.GIRL,
            CartesiaTtsEngine.detectVoiceCategory("মা")
        )
        assertEquals(
            CartesiaVoiceCategory.YOUNG,
            CartesiaTtsEngine.detectVoiceCategory("Narrator")
        )
    }

    @Test
    fun cartesiaAutoAssign_selectsDistinctVoicesForAllFiveSlots() {
        val sampleVoices = listOf(
            CartesiaRemoteVoice("v-ghost", "Whisper Ghost", "eerie dark horror", "en", "neutral"),
            CartesiaRemoteVoice("v-old", "Wise Elder", "mature grandfather warm", "en", "masculine"),
            CartesiaRemoteVoice("v-boy", "Sunny Kid", "playful bright boy", "en", "masculine"),
            CartesiaRemoteVoice("v-girl", "Sweet Maya", "soft woman warm", "bn", "feminine"),
            CartesiaRemoteVoice("v-young", "Clear Narrator", "friendly young storyteller", "en", "masculine")
        )
        val assigned = CartesiaTtsEngine.autoAssignVoiceCategories(sampleVoices)
        assertEquals("v-ghost", assigned[CartesiaVoiceCategory.GHOST])
        assertEquals("v-old", assigned[CartesiaVoiceCategory.OLD])
        assertEquals("v-boy", assigned[CartesiaVoiceCategory.BOY])
        assertEquals("v-girl", assigned[CartesiaVoiceCategory.GIRL])
        assertEquals("v-young", assigned[CartesiaVoiceCategory.YOUNG])
    }

    @Test
    fun skeletalRig2D_deterministicTiming_andShortestAngleInterpolation() {
        val rig = SkeletalRig2D
        assertEquals(0.0f, rig.frameTimeSec(0, 30), 1e-5f)
        assertEquals(0.5f, rig.frameTimeSec(15, 30), 1e-5f)
        assertEquals(1.0f, rig.frameTimeSec(30, 30), 1e-5f)
        assertEquals(0f, rig.sanitizeTime(Float.NaN), 1e-5f)
        assertEquals(0f, rig.sanitizeTime(-2.5f), 1e-5f)

        val from = (Math.PI - 0.1).toFloat()
        val to = (-Math.PI + 0.1).toFloat()
        val mid = rig.normalizeAngleRad(rig.lerpAngle(from, to, 0.5f))
        assertTrue("Expected shortest arc near ±PI, got $mid", kotlin.math.abs(kotlin.math.abs(mid) - Math.PI.toFloat()) < 0.05f)
    }

    @Test
    fun skeletalRig2D_twoBoneIK_preservesBoneLengths_andEnforcesKneeLimits() {
        val rig = SkeletalRig2D
        val hip = SkeletalRig2D.Vec2(0f, -190f)
        val l1 = 96f
        val l2 = 94f
        val targets = listOf(
            SkeletalRig2D.Vec2(32f, -20f),
            SkeletalRig2D.Vec2(-45f, -40f),
            SkeletalRig2D.Vec2(120f, 50f),
            SkeletalRig2D.Vec2(0f, -185f)
        )
        for (target in targets) {
            val res = rig.solveTwoBoneIK(hip, target, l1, l2, bendSign = 1, minLocalBendRad = 0.03f, maxLocalBendRad = 2.15f)
            assertTrue("upperLen must remain exact", kotlin.math.abs((res.mid - res.root).length() - l1) < 0.25f)
            assertTrue("lowerLen must remain exact", kotlin.math.abs((res.end - res.mid).length() - l2) < 0.25f)
            assertTrue("knee must NEVER bend backwards (lowerLocal <= 0)", res.lowerLocalAngleRad <= 0.001f)
            assertTrue("knee bend must stay within anatomical limits", kotlin.math.abs(res.lowerLocalAngleRad) <= 2.16f)
        }
    }

    @Test
    fun skeletalRig2D_distanceSyncedWalk_keepsStanceFootGroundedAndLocked() {
        val rig = SkeletalRig2D
        val stride = 58f
        val a = rig.computeDistanceSyncedWalkTargets(distanceRigUnits = 10f, strideLength = stride, isRun = false)
        val b = rig.computeDistanceSyncedWalkTargets(distanceRigUnits = 20f, strideLength = stride, isRun = false)
        assertEquals(0f, a.footL.y, 1e-4f)
        assertEquals(0f, b.footL.y, 1e-4f)
        val travelledDelta = 10f
        val actualShift = a.footL.x - b.footL.x
        assertTrue("Stance foot must lock 1:1 to ground travel distance (actual=$actualShift, expected=$travelledDelta)",
            kotlin.math.abs(actualShift - travelledDelta) < 0.05f)
    }

    @Test
    fun skeletalRig2D_smoothCrossSceneActorAndPoseBlending() {
        val rig = SkeletalRig2D
        val prev = ActorSpec("rafi", "Rafi", x = 0.25f, y = 0.90f, scale = 1.0f, action = CharacterAction.IDLE, facingLeft = false)
        val curr = ActorSpec("rafi", "Rafi", x = 0.65f, y = 0.92f, scale = 1.1f, action = CharacterAction.WALK, facingLeft = true)

        val start = rig.interpolateActorState(prev, curr, localT = 0f, transitionWindowSec = 0.5f)
        val mid = rig.interpolateActorState(prev, curr, localT = 0.25f, transitionWindowSec = 0.5f)
        val end = rig.interpolateActorState(prev, curr, localT = 0.5f, transitionWindowSec = 0.5f)
        assertEquals(0.25f, start.x, 1e-4f)
        assertTrue("Mid transition should smoothly travel between start and end", mid.x > 0.35f && mid.x < 0.55f)
        assertEquals(0.65f, end.x, 1e-4f)

        val pIdle = rig.computeActionPose(CharacterAction.IDLE, CharacterEmotion.NORMAL, 0.5f, false, DanceStyle.FREESTYLE, 1)
        val pSit = rig.computeActionPose(CharacterAction.SIT, CharacterEmotion.NORMAL, 0.5f, false, DanceStyle.FREESTYLE, 1)
        val blended = rig.blendRigPose(pIdle, pSit, 0.5f)
        assertTrue("Blended leg should be between idle and sit", blended.legLUpper > pIdle.legLUpper && blended.legLUpper < pSit.legLUpper)

        val skel = rig.solveSkeleton(
            rig.computeActionPose(CharacterAction.WALK, CharacterEmotion.HAPPY, 1.0f, false, DanceStyle.FREESTYLE, 1),
            build = 1f,
            isChild = false
        )
        assertTrue("Planted foot must align close to groundYLocal = 0", skel.plantedL || skel.plantedR)
    }

    @Test
    fun jsonSchemaValidation_rejectsMalformedSchemasWithClearErrors() {
        val missingScenes = runCatching { StoryAndJsonEngine.parseJsonToProject("""{"title":"Oops"}""") }.exceptionOrNull()
        assertTrue("Missing scenes must throw clear error", missingScenes?.message?.contains("scenes") == true)

        val wrongScenesType = runCatching { StoryAndJsonEngine.parseJsonToProject("""{"scenes":"bad"}""") }.exceptionOrNull()
        assertTrue("Wrong scenes type must throw clear error", wrongScenesType?.message?.contains("array") == true)

        val wrongActorsType = runCatching {
            StoryAndJsonEngine.parseJsonToProject("""{"scenes":[{"text":"Hi","actors":"bad"}]}""")
        }.exceptionOrNull()
        assertTrue("Wrong actors type must throw clear error", wrongActorsType?.message?.contains("actors") == true)

        val badDuration = runCatching {
            StoryAndJsonEngine.parseJsonToProject("""{"scenes":[{"text":"Hi","duration":"abc"}]}""")
        }.exceptionOrNull()
        assertTrue("Non-numeric duration must throw clear error", badDuration?.message?.contains("duration") == true)

        val ok = StoryAndJsonEngine.parseJsonToProject(
            """{"title":"Walk Test","scenes":[{"bg":"village","duration":4.0,"speaker":"Rafi","text":"Hello!","actors":[{"id":"rafi","x":0.35,"action":"walk"}]}]}"""
        )
        assertEquals(1, ok.sceneCount)
    }

    @Test
    fun renderer2D_multiResolution_andDebugRigOverlaySmokeTest() {
        val project = ProjectDocument(
            title = "2D Rig Smoke",
            aspectRatio = AspectRatio.RATIO_9_16,
            cartoonScenes = listOf(
                CartoonScene(
                    bgId = "village",
                    durationSec = 4.0f,
                    speaker = "Rafi",
                    text = "Testing smooth IK walk!",
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.30f, 0.90f, action = CharacterAction.IDLE),
                        ActorSpec("mina", "Mina", 0.68f, 0.88f, action = CharacterAction.TALK, facingLeft = true)
                    )
                ),
                CartoonScene(
                    bgId = "village",
                    durationSec = 4.0f,
                    speaker = "Rafi",
                    text = "Now walking smoothly!",
                    actors = listOf(
                        ActorSpec("rafi", "Rafi", 0.56f, 0.90f, action = CharacterAction.WALK),
                        ActorSpec("mina", "Mina", 0.72f, 0.88f, action = CharacterAction.RUN, facingLeft = true)
                    )
                )
            )
        )
        listOf(360 to 640, 640 to 360).forEach { (w, h) ->
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            MotionXRenderer.drawFrame(canvas, w, h, project, timeSec = 4.18f, debugRig = false)
            MotionXRenderer.drawFrame(canvas, w, h, project, timeSec = 4.18f, debugRig = true)
            bmp.recycle()
        }
    }

    @Test
    fun banglaFolkStyle_tokens_andBengaliDigits() {
        val style = BanglaFolkStyle
        assertEquals("২০২১", style.toBengaliDigits("2021"))
        assertEquals("২০২৫", style.toBengaliDigits("2025"))
        assertEquals(2021, style.parseFlexibleYear("২০২১"))
        assertEquals(2025, style.parseFlexibleYear("2025"))
        assertNull(style.parseFlexibleYear(""))
        assertEquals(680f, style.horizonY(1000f), 0.1f)
        assertEquals(840f, style.footlineY(1000f), 0.1f)
        assertTrue(style.outlineWidth(1920f, 1080f) in 3.0f..5.0f)
        assertTrue(MotionXCatalog.characters.any { it.id == "rafiq" })
        assertTrue(MotionXCatalog.characters.any { it.id == "sister_rupa" })
        assertTrue(MotionXCatalog.characters.any { it.id == "elder_man" })
        assertTrue(MotionXCatalog.characters.any { it.id == "child_boy" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "river_ghat" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "wood_desk" })
        assertTrue(MotionXCatalog.backgrounds.any { it.id == "interior_blue" })
        assertTrue(MotionXCatalog.stockTemplates.any { it.id == "bangla_rural_story" })
    }

    @Test
    fun jsonParser_roundTripsBanglaRuralTemplateFields() {
        val prompt = StoryAndJsonEngine.buildBanglaRuralPrompt("পুরোনো দলিল", 1.5f)
        assertTrue(prompt.contains("bangla_folk"))
        assertTrue(prompt.contains("year_counter"))
        assertTrue(prompt.contains("document_closeup"))
        assertTrue(prompt.contains("end_card"))

        val raw = """
            {
              "title": "ভাঙা বাড়ির চিঠি",
              "artLook": "bangla_folk",
              "aspect_ratio": "16:9",
              "scenes": [
                {
                  "chapter": "পর্ব ১",
                  "speaker": "Rafiq",
                  "text": "চার বছর পর ফিরে এলাম।",
                  "bg": "courtyard",
                  "template": "split_screen",
                  "transition": "cross_dissolve",
                  "splitRightBgId": "interior_blue",
                  "props": ["kalash", "lantern"],
                  "duration": 4.2
                },
                {
                  "chapter": "পর্ব ২",
                  "speaker": "Narrator",
                  "text": "বদলে গেছে সময়।",
                  "bg": "river_ghat",
                  "template": "year_counter",
                  "transition": "dip_to_black",
                  "yearFrom": "২০২১",
                  "yearTo": "২০২৫",
                  "duration": 3.5
                },
                {
                  "speaker": "Narrator",
                  "text": "পুরোনো দলিল",
                  "bg": "wood_desk",
                  "template": "document_closeup",
                  "transition": "hard_cut",
                  "documentTitle": "জমির দলিল",
                  "documentBody": "যৌথ নামে সংরক্ষিত।",
                  "duration": 4.0
                },
                {
                  "speaker": "Narrator",
                  "text": "স্মৃতি বেঁচে থাকে।",
                  "template": "end_card",
                  "transition": "dip_to_black",
                  "endCardCta": "কেমন লাগলো?",
                  "endCardQuote": "ভালোবাসা অমর।",
                  "duration": 4.5
                }
              ]
            }
        """.trimIndent()

        val parsed = StoryAndJsonEngine.parseJsonToProject(raw)
        assertEquals(ArtLook.BANGLA_FOLK, parsed.artLook)
        assertEquals(AspectRatio.RATIO_16_9, parsed.aspectRatio)
        assertFalse("bangla_folk defaults to no bottom captions", parsed.subtitleEnabled)

        val serialized = StoryAndJsonEngine.serializeProject(parsed)
        val restored = StoryAndJsonEngine.deserializeProject(serialized)
        assertEquals(ArtLook.BANGLA_FOLK, restored.artLook)
        assertFalse(restored.subtitleEnabled)
        assertEquals(4, restored.cartoonScenes.size)
        assertEquals(SceneTemplateKind.SPLIT_SCREEN, restored.cartoonScenes[0].template)
        assertEquals(SceneTransition.CROSS_DISSOLVE, restored.cartoonScenes[0].transition)
        assertEquals("interior_blue", restored.cartoonScenes[0].splitRightBgId)
        assertEquals(SceneTemplateKind.YEAR_COUNTER, restored.cartoonScenes[1].template)
        assertEquals("২০২১", restored.cartoonScenes[1].yearFrom)
        assertEquals("২০২৫", restored.cartoonScenes[1].yearTo)
        assertEquals("জমির দলিল", restored.cartoonScenes[2].documentTitle)
        assertEquals("কেমন লাগলো?", restored.cartoonScenes[3].endCardCta)
        assertEquals("ভালোবাসা অমর।", restored.cartoonScenes[3].endCardQuote)
    }

    @Test
    fun renderer2D_banglaFolkTemplatesAndTransitions_smokeTest() {
        val scenes = listOf(
            SceneTemplateKind.COURTYARD,
            SceneTemplateKind.TWO_SHOT,
            SceneTemplateKind.SPLIT_SCREEN,
            SceneTemplateKind.INTERIOR_LAMP,
            SceneTemplateKind.STORM_RAIN,
            SceneTemplateKind.RIVER_GHAT,
            SceneTemplateKind.DOCUMENT_CLOSEUP,
            SceneTemplateKind.YEAR_COUNTER,
            SceneTemplateKind.THOUGHT_CLOUD,
            SceneTemplateKind.OVERHEAD_PROP,
            SceneTemplateKind.SILHOUETTE_MYSTERY,
            SceneTemplateKind.END_CARD
        ).mapIndexed { idx, tpl ->
            CartoonScene(
                chapter = "পর্ব ${(idx / 4) + 1}",
                speaker = if (idx % 2 == 0) "Rafiq" else "Rupa",
                text = "গ্রামের গল্পের দৃশ্য ${idx + 1}",
                bgId = when (tpl) {
                    SceneTemplateKind.RIVER_GHAT -> "river_ghat"
                    SceneTemplateKind.INTERIOR_LAMP -> "interior_blue"
                    SceneTemplateKind.DOCUMENT_CLOSEUP, SceneTemplateKind.OVERHEAD_PROP -> "wood_desk"
                    else -> "courtyard"
                },
                timeOfDay = when (idx % 4) {
                    0 -> TimeOfDay.DAY
                    1 -> TimeOfDay.SUNSET
                    2 -> TimeOfDay.NIGHT
                    else -> TimeOfDay.RAIN
                },
                durationSec = 3.0f,
                template = tpl,
                transition = when {
                    tpl == SceneTemplateKind.YEAR_COUNTER || tpl == SceneTemplateKind.END_CARD -> SceneTransition.DIP_TO_BLACK
                    tpl == SceneTemplateKind.DOCUMENT_CLOSEUP -> SceneTransition.HARD_CUT
                    else -> SceneTransition.CROSS_DISSOLVE
                },
                props = if (tpl == SceneTemplateKind.STORM_RAIN) listOf("lantern", "flood") else listOf("kalash", "trunk"),
                yearFrom = "2021",
                yearTo = "2025",
                thoughtText = "পুরোনো স্মৃতি",
                documentTitle = "জমির দলিল",
                documentBody = "অঙ্গীকারনামা",
                endCardQuote = "ভালোবাসার স্মৃতি কখনো মরে না।",
                endCardCta = "কেমন লাগলো?",
                splitRightBgId = "interior_blue",
                actors = listOf(
                    ActorSpec("rafiq", "Rafiq", 0.34f, action = CharacterAction.TALK, emotion = CharacterEmotion.EMOTIONAL),
                    ActorSpec("sister_rupa", "Rupa", 0.66f, action = CharacterAction.CRY, emotion = CharacterEmotion.SAD, facingLeft = true)
                )
            )
        }

        val proj = ProjectDocument(
            title = "Bangla Rural Smoke",
            aspectRatio = AspectRatio.RATIO_16_9,
            artLook = ArtLook.BANGLA_FOLK,
            subtitleEnabled = false,
            cartoonScenes = scenes
        )

        val bmp = android.graphics.Bitmap.createBitmap(1280, 720, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        scenes.indices.forEach { i ->
            val startT = i * 3.0f
            MotionXRenderer.drawFrame(canvas, 1280, 720, proj, startT + 0.12f)
            MotionXRenderer.drawFrame(canvas, 1280, 720, proj, startT + 1.50f)
        }
        val envProj = proj.copy(
            cartoonScenes = listOf(
                CartoonScene(
                    template = SceneTemplateKind.OVERHEAD_PROP,
                    props = listOf("envelope"),
                    durationSec = 2.0f
                )
            )
        )
        MotionXRenderer.drawFrame(canvas, 1280, 720, envProj, 1.0f)
        MotionXRenderer.clearCaches()
        bmp.recycle()
    }

    @Test
    fun honestyMarketScene_noFakePopup_naturalPoses_andCleanSfx() {
        val line = "Honesty always turns small steps into lasting trust!"
        assertNull(StoryAndJsonEngine.autoDetectMotionGraphic(line, "Mina"))

        val scene = CartoonScene(
            speaker = "Mina",
            text = line,
            bgId = "market",
            locationLabel = "Open Market",
            emotion = CharacterEmotion.HAPPY,
            actors = listOf(
                ActorSpec("mina", "Mina", 0.34f, action = CharacterAction.TALK),
                ActorSpec("rafi", "Rafi", 0.66f, action = CharacterAction.POINT, facingLeft = true)
            )
        )
        val sfx = SoundEffectsEngine.detectCartoonSceneSfx(scene, TimeOfDay.DAY)
        assertFalse("Market dialogue should not trigger TRAFFIC SFX", sfx.contains(SfxTag.TRAFFIC))
        assertFalse("Word 'Open' in location should not trigger WRITE SFX", sfx.contains(SfxTag.WRITE))
        assertFalse("Ordinary happy line without callout should not trigger SUCCESS chime", sfx.contains(SfxTag.SUCCESS))
        assertTrue("Daytime market should have calm BIRDS ambience", sfx.contains(SfxTag.BIRDS))

        val pointPose = SkeletalRig2D.computeActionPose(CharacterAction.POINT, CharacterEmotion.HAPPY, 1.0f, true, DanceStyle.FREESTYLE, 1)
        val talkPose = SkeletalRig2D.computeActionPose(CharacterAction.TALK, CharacterEmotion.HAPPY, 1.0f, true, DanceStyle.FREESTYLE, 2)
        val wavePose = SkeletalRig2D.computeActionPose(CharacterAction.WAVE, CharacterEmotion.HAPPY, 9.8f, false, DanceStyle.FREESTYLE, 3)
        val idlePose = SkeletalRig2D.computeActionPose(CharacterAction.IDLE, CharacterEmotion.NORMAL, 1.0f, false, DanceStyle.FREESTYLE, 4)
        val givePose = SkeletalRig2D.computeActionPose(CharacterAction.GIVE, CharacterEmotion.HAPPY, 1.0f, false, DanceStyle.FREESTYLE, 5)
        assertTrue("POINT elbow must stay naturally bent", pointPose.armRLower >= 0.40f)
        assertTrue("POINT upper arm must not jab horizontally straight out", pointPose.armRUpper <= 1.15f)
        val skelPoint = SkeletalRig2D.solveSkeleton(pointPose, 1.0f, isChild = false)
        val skelTalk = SkeletalRig2D.solveSkeleton(talkPose, 1.0f, isChild = false)
        val skelWave = SkeletalRig2D.solveSkeleton(wavePose, 1.0f, isChild = false)
        val skelIdle = SkeletalRig2D.solveSkeleton(idlePose, 1.0f, isChild = false)
        val skelGive = SkeletalRig2D.solveSkeleton(givePose, 1.0f, isChild = false)
        assertTrue("POINT hand reach should stay comfortably bounded", skelPoint.handR.x < 140f)
        assertTrue("TALK hand reach should stay comfortably bounded", skelTalk.handR.x < 115f)
        assertTrue("WAVE hand should stay beside character instead of poking neighbor", skelWave.handR.x < 125f)
        assertTrue("WAVE hand should be raised near/above shoulder level", skelWave.handR.y < skelWave.shoulderR.y + 10f)
        listOf(
            "POINT" to skelPoint,
            "TALK" to skelTalk,
            "WAVE" to skelWave,
            "IDLE" to skelIdle,
            "GIVE" to skelGive
        ).forEach { (label, skel) ->
            assertTrue("$label back (left) elbow must be visible outside torso (x=${skel.elbowL.x})", skel.elbowL.x < -40f)
            assertTrue("$label back (left) hand must be visible outside torso (x=${skel.handL.x})", skel.handL.x < -40f)
            assertTrue("$label front (right) hand must be visible outside torso (x=${skel.handR.x})", skel.handR.x > 40f)
        }

        val proj = ProjectDocument(
            title = "Market Realism Test",
            aspectRatio = AspectRatio.RATIO_9_16,
            artLook = ArtLook.DEPTH,
            cartoonScenes = listOf(scene)
        )
        val bmp = android.graphics.Bitmap.createBitmap(720, 1280, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        MotionXRenderer.drawFrame(canvas, 720, 1280, proj, 1.2f)
        MotionXRenderer.clearCaches()
        bmp.recycle()
    }

    @Test
    fun nightContinuity_noNightRoadHijack_cleanBanglaSfx_andSameDirectionRun() {
        val story = """
            রফিক: রাত বারোটায় বাঁশবাগানের ভেতর থেকে হঠাৎ নূপুরের শব্দ ভেসে এল।
            রুপা: ভাইয়া, চলো তাড়াতাড়ি বাড়ি ফিরি, এখানে কেউ নেই।
            রফিক: দাঁড়া রুপা, এই অন্ধকারে একা যাওয়া ঠিক হবে না।
            রফিক: পালাও রুপা, পেছনে তাকাবি না একদম!
            রুপা: আমার পা আর চলছে না ভাইয়া, বাতাস যেন ভারী হয়ে যাচ্ছে।
        """.trimIndent()

        val project = StoryAndJsonEngine.convertRawTextToCartoonProject(
            title = "রাত বারোটায় বাঁশবাগান",
            rawText = story,
            ratio = AspectRatio.RATIO_9_16
        )
        assertEquals("Should build 5 scenes", 5, project.cartoonScenes.size)

        project.cartoonScenes.forEachIndexed { idx, sc ->
            assertEquals("Scene #$idx ('${sc.text}') must preserve TimeOfDay.NIGHT", TimeOfDay.NIGHT, sc.timeOfDay)
            assertNotEquals("Rural horror scene #$idx must NOT hijack to urban night_road skyscrapers", "night_road", sc.bgId)
        }

        val runScene = project.cartoonScenes[3]
        assertTrue("Scene 4 should have RUN actors", runScene.actors.any { it.action == CharacterAction.RUN })
        val runners = runScene.actors.filter { it.action == CharacterAction.RUN }
        assertTrue("Paired flee line should promote both actors to RUN", runners.size >= 2)
        val firstFacing = runners.first().facingLeft
        assertTrue(
            "All running actors must face the SAME travel direction (never head-on)",
            runners.all { it.facingLeft == firstFacing }
        )

        val lastScene = project.cartoonScenes[4]
        val lastSfx = SoundEffectsEngine.detectCartoonSceneSfx(lastScene, TimeOfDay.NIGHT)
        assertFalse("'আমার' must NOT trigger PUNCH/Action Hit SFX", SfxTag.PUNCH in lastSfx)
        assertFalse("Night scene must NOT trigger BIRDS ambience", SfxTag.BIRDS in lastSfx)
        assertTrue("Night outdoor scene should include CRICKETS", SfxTag.CRICKETS in lastSfx)

        assertNull(MotionXCatalog.detectBackgroundIdOrNull("গভীর রাতে নিস্তব্ধ অন্ধকার"))
        assertNull(MotionXCatalog.detectBackgroundIdOrNull("মধ্যরাত পেরিয়ে গেল"))
        assertEquals("night_road", MotionXCatalog.detectBackgroundIdOrNull("অন্ধকার রাস্তায় হেঁটে যাচ্ছে"))
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun parallaxAnimatedBackgrounds_andRunCycle_renderAndAdvanceOverTime() {
        val runPoseA = SkeletalRig2D.computeActionPose(CharacterAction.RUN, CharacterEmotion.FEAR, 0.2f, false, DanceStyle.FREESTYLE, 1)
        val runPoseB = SkeletalRig2D.computeActionPose(CharacterAction.RUN, CharacterEmotion.FEAR, 0.6f, false, DanceStyle.FREESTYLE, 1)
        assertTrue("RUN forward lean should be dynamic (> 0.18 rad)", runPoseA.lean > 0.18f)
        assertNotEquals("RUN pose must advance across time", runPoseA.ikTargetL.x, runPoseB.ikTargetL.x)

        val bgs = listOf("bamboo", "night_road", "courtyard", "market")
        val bmpA = android.graphics.Bitmap.createBitmap(360, 640, android.graphics.Bitmap.Config.ARGB_8888)
        val bmpB = android.graphics.Bitmap.createBitmap(360, 640, android.graphics.Bitmap.Config.ARGB_8888)
        val canvasA = android.graphics.Canvas(bmpA)
        val canvasB = android.graphics.Canvas(bmpB)

        bgs.forEach { bgId ->
            val proj = ProjectDocument(
                title = "Parallax $bgId",
                aspectRatio = AspectRatio.RATIO_9_16,
                artLook = ArtLook.DEPTH,
                cartoonScenes = listOf(
                    CartoonScene(
                        speaker = "Rafi",
                        text = "পালাও রুপা!",
                        bgId = bgId,
                        timeOfDay = if (bgId == "bamboo" || bgId == "night_road") TimeOfDay.NIGHT else TimeOfDay.DAY,
                        durationSec = 4.0f,
                        actors = listOf(
                            ActorSpec("rafi", "Rafi", 0.34f, action = CharacterAction.RUN, facingLeft = false),
                            ActorSpec("mina", "Rupa", 0.64f, action = CharacterAction.RUN, facingLeft = false)
                        )
                    )
                )
            )
            bmpA.eraseColor(android.graphics.Color.BLACK)
            bmpB.eraseColor(android.graphics.Color.BLACK)
            MotionXRenderer.drawFrame(canvasA, 360, 640, proj, 0.2f)
            MotionXRenderer.drawFrame(canvasB, 360, 640, proj, 1.0f)

            var diffPixels = 0
            for (y in 80 until 560 step 16) {
                for (x in 20 until 340 step 16) {
                    if (bmpA.getPixel(x, y) != bmpB.getPixel(x, y)) diffPixels++
                }
            }
            assertTrue(
                "Background '$bgId' with RUN must visually animate over time (diff=$diffPixels)",
                diffPixels > 0
            )
        }
        val walkPose = SkeletalRig2D.computeActionPose(CharacterAction.WALK, CharacterEmotion.NORMAL, 0.3f, false, DanceStyle.FREESTYLE, 1)
        assertTrue("RUN should lean forward more strongly than WALK", runPoseA.lean > walkPose.lean)
        MotionXRenderer.clearCaches()
        bmpA.recycle()
        bmpB.recycle()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun bankLedgerStory_preservesDeclaredCast_andRendersCleanScenes() {
        val json = """
            {
              "title": "Forged Ledger",
              "aspectRatio": "9:16",
              "characters": [
                { "id": "rafiq", "name": "Rafiq" },
                { "id": "mother", "name": "Mom" },
                { "id": "grandpa", "name": "Grandpa" }
              ],
              "scenes": [
                { "speaker": "Rafiq", "bg": "wood_desk", "timeOfDay": "night", "text": "One midnight keystroke can shake a vault... or save a village." },
                { "speaker": "Rafiq", "bg": "home", "timeOfDay": "night", "text": "The bank never froze it, Ma... someone forged our ledger." },
                { "speaker": "Narrator", "bg": "bank", "timeOfDay": "day", "text": "Why is the transfer screen flashing red in front of you? An officer watched closely." },
                { "speaker": "Grandpa", "bg": "bank", "timeOfDay": "day", "text": "Every siphoned loan is timestamped... right to your account." }
              ]
            }
        """.trimIndent()

        val project = StoryAndJsonEngine.parseJsonToProject(json)
        assertEquals(4, project.cartoonScenes.size)

        project.cartoonScenes.forEachIndexed { idx, sc ->
            assertFalse(
                "Scene #$idx must NOT auto-spawn police/Officer Kabir",
                sc.actors.any { it.id == "police" || it.id == "officer" }
            )
            assertFalse(
                "Scene #$idx must NOT falsely trigger CROUCH on bank/ledger dialogue",
                sc.actors.any { it.action == CharacterAction.CROUCH }
            )
        }
        val allowed = setOf("rafiq", "mother", "grandpa")
        project.cartoonScenes.forEachIndexed { idx, sc ->
            sc.actors.forEach { a ->
                assertTrue("Scene #$idx actor '${a.id}' must stay within declared cast", a.id in allowed)
            }
        }

        val rawCast = MotionXCatalog.findAllCharactersInText(
            "The officer and police checked our ledger with a friend.",
            limit = 4,
            allowRoleWords = false
        )
        assertTrue("Role nouns must be ignored when allowRoleWords=false", rawCast.isEmpty())

        val bmp = android.graphics.Bitmap.createBitmap(360, 640, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        project.cartoonScenes.forEachIndexed { idx, sc ->
            val p = project.copy(cartoonScenes = listOf(sc))
            bmp.eraseColor(android.graphics.Color.BLACK)
            MotionXRenderer.drawFrame(canvas, 360, 640, p, 1.0f)
            assertNotEquals("Scene #$idx should draw non-blank pixels", android.graphics.Color.BLACK, bmp.getPixel(180, 320))
        }
        MotionXRenderer.clearCaches()
        bmp.recycle()
    }

    @Test
    fun timelineSyncEngine_fiveMinuteAudioMaster_staysUnder40msDriftAndLogsEveryScene() {
        val sr = TimelineSyncEngine.SAMPLE_RATE
        assertEquals("Canonical sample rate must be 48,000 Hz", 48_000, sr)
        assertEquals("Tail padding must be exactly 150 ms at 48 kHz", 7_200, TimelineSyncEngine.TAIL_SAMPLES)

        // Build ~5-minute (300s) story with varied non-frame-aligned scene PCM durations
        // so rounding drift would accumulate severely if float durations were used naively.
        val count = 80
        val scenes = (0 until count).map { idx ->
            CartoonScene(
                id = "s_$idx",
                speaker = if (idx % 2 == 0) "Rafiq" else "Mom",
                text = "Line number $idx spoken clearly for sync testing.",
                bgId = "home",
                durationSec = 1.0f // intentionally wrong estimate; audio must override
            )
        }
        val pcmPerScene = (0 until count).map { idx ->
            // 3.55s to 3.71s varied odd sample counts (~3.6s + 0.15s tail = 3.75s * 80 = 300s)
            val samples = (3.55 * sr).toInt() + ((idx * 1777) % (0.16 * sr).toInt())
            ShortArray(samples) { s -> ((s * 7 + idx * 13) % 10_000 - 5_000).toShort() }
        }

        val (timeline, updatedScenes) = TimelineSyncEngine.buildMasterTimelineFromSceneAudio(
            scenes = scenes,
            scenePcmList = pcmPerScene,
            sampleRate = sr,
            tailSamples = TimelineSyncEngine.TAIL_SAMPLES
        )

        assertTrue(timeline.isAudioMaster)
        assertEquals(count, timeline.sceneSpans.size)
        val totalSec = timeline.totalSamples.toDouble() / sr
        assertTrue("Expected ~5-minute timeline (~300s), got ${totalSec}s", totalSec in 295.0..305.0)

        // Verify every scene equals exact measured audio duration + 150ms tail padding
        var expectedCursor = 0L
        for (i in 0 until count) {
            val span = timeline.sceneSpans[i]
            val expectedLen = pcmPerScene[i].size.toLong() + TimelineSyncEngine.TAIL_SAMPLES.toLong()
            assertEquals("Scene #$i startSample mismatch", expectedCursor, span.startSample)
            assertEquals("Scene #$i endSample mismatch", expectedCursor + expectedLen, span.endSample)
            assertEquals(
                "Scene #$i durationSec must equal audio + 150ms tail",
                expectedLen.toFloat() / sr.toFloat(),
                updatedScenes[i].durationSec,
                1e-4f
            )
            expectedCursor += expectedLen
        }

        // Verify drift < 40ms at start, middle, and end for both 24fps and 30fps
        listOf(24, 30).forEach { fps ->
            val report = TimelineSyncEngine.computeSceneDriftReport(timeline, fps)
            assertEquals(count, report.size)
            val checkIndices = listOf(0, count / 2, count - 1)
            checkIndices.forEach { idx ->
                val e = report[idx]
                assertTrue(
                    "fps=$fps scene #$idx start drift=${e.startDriftMs}ms must be < 40ms",
                    e.startDriftMs < 40.0
                )
                assertTrue(
                    "fps=$fps scene #$idx end drift=${e.endDriftMs}ms must be < 40ms",
                    e.endDriftMs < 40.0
                )
            }
            val maxDrift = report.maxOf { maxOf(it.startDriftMs, it.endDriftMs) }
            assertTrue("fps=$fps max drift across all $count scenes ($maxDrift ms) must be < 40ms", maxDrift < 40.0)

            val log = TimelineSyncEngine.logSceneSyncReport("UnitTest", timeline, fps)
            assertTrue(log.contains("scene #0:"))
            assertTrue(log.contains("scene #${count / 2}:"))
            assertTrue(log.contains("scene #${count - 1}:"))
            assertTrue(log.contains("expected="))
            assertTrue(log.contains("actual="))
        }

        // Verify preview/export shared lookup matches exact master timeline spans
        val proj = ProjectDocument(
            title = "5 Min Sync Test",
            cartoonScenes = updatedScenes,
            timeline = timeline
        )
        listOf(0, count / 2, count - 1).forEach { idx ->
            val expectedStartSec = TimelineSyncEngine.sceneStartTimeSec(proj, idx)
            val (resolvedIdx, localSec) = TimelineSyncEngine.sceneIndexAndLocalTime(proj, expectedStartSec + 0.05f)
            assertEquals("Resolved scene index must match master span", idx, resolvedIdx)
            assertEquals("Resolved local time must match offset", 0.05f, localSec, 0.005f)
        }
    }

    @Test
    fun timelineSyncEngine_trimSilence_removesDeadAirWithoutClippingSpeech() {
        val sr = TimelineSyncEngine.SAMPLE_RATE
        val leadSilence = ShortArray(sr / 2) { 0 } // 500 ms dead air
        val speech = ShortArray(sr / 4) { i -> (kotlin.math.sin(i * 0.08) * 12_000).toInt().toShort() }
        val tailSilence = ShortArray(sr / 2) { 0 } // 500 ms dead air
        val combined = leadSilence + speech + tailSilence

        val trimmed = TimelineSyncEngine.trimLeadingAndTrailingSilence(combined, sr)
        assertTrue(
            "Trimmed PCM (${trimmed.size}) must be much shorter than raw (${combined.size})",
            trimmed.size < combined.size / 2
        )
        assertTrue(
            "Trimmed PCM (${trimmed.size}) must preserve full speech body (${speech.size})",
            trimmed.size >= speech.size
        )
    }

    @Test
    fun timelineSyncEngine_resampleToCanonical_convertsSampleRateAndChannels() {
        // 1 second of 22,050 Hz stereo -> 48,000 samples mono
        val srcRate = 22_050
        val stereoFrames = srcRate
        val stereo = ShortArray(stereoFrames * 2) { idx ->
            val f = idx / 2
            (kotlin.math.sin(f * 0.05) * 10_000).toInt().toShort()
        }
        val mono48k = TimelineSyncEngine.resampleToCanonical(stereo, srcRate = srcRate, srcChannels = 2, dstRate = 48_000)
        assertEquals(48_000, mono48k.size)

        // 1 second of 44,100 Hz mono -> 48,000 samples mono
        val mono44k = ShortArray(44_100) { i -> (kotlin.math.sin(i * 0.03) * 8_000).toInt().toShort() }
        val converted44k = TimelineSyncEngine.resampleToCanonical(mono44k, srcRate = 44_100, srcChannels = 1, dstRate = 48_000)
        assertEquals(48_000, converted44k.size)
    }

    @Test
    fun phase1_banglaTenSceneProject_voicePartsSync_cacheAndRetry() = kotlinx.coroutines.runBlocking {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val engine = AudioStudioEngine(ctx)
        val tmpRoot = java.io.File.createTempFile("p1_test_", "").apply { delete(); mkdirs() }
        val cacheDir = java.io.File(tmpRoot, "parts")
        val masterWav = java.io.File(tmpRoot, "master.wav")

        try {
            val banglaLines = listOf(
                "আজ সকালে গ্রামের দোকানে খুব ভিড়। সবাই চালের দাম জিজ্ঞেস করছে!",
                "রাফিক খাতা খুলে হিসাব মেলাতে লাগল। কোথাও একটা বড় ভুল হয়েছে?",
                "মা বললেন, শান্ত হয়ে দেখো বাবা, সত্যিটা নিশ্চয়ই বেরিয়ে আসবে।",
                "দোকানদার তখন ধীরে ধীরে পাল্লায় চাল ওজন করলেন।",
                "পুরোনো খাতায় পাঁচ হাজার টাকা জমা থাকার কথা লেখা ছিল!",
                "কিন্তু আজকের হিসাবে সেই টাকা আর দেখা যাচ্ছে না কেন?",
                "রহিম চাচা কাছে এসে চশমা ঠিক করে পাতাগুলো উল্টালেন।",
                "দেখো, এখানে তারিখের নিচে অন্য কারো হাতের লেখা আছে!",
                "সবাই অবাক হয়ে একে অপরের মুখের দিকে তাকিয়ে রইল।",
                "শেষ পর্যন্ত সত্যিটা সবার সামনে পরিষ্কার হয়ে গেল।"
            )
            val scenes = banglaLines.mapIndexed { idx, line ->
                CartoonScene(
                    id = "bn_scene_$idx",
                    speaker = if (idx % 3 == 0) "রহিম" else if (idx % 3 == 1) "রাফিক" else "মা",
                    text = line,
                    bgId = "shop",
                    durationSec = 1.0f // intentionally too short — audio must drive scene duration
                )
            }
            val project = ProjectDocument(
                id = "bn_10_scene_proj",
                title = "বাংলা দশ দৃশ্যের গল্প",
                cartoonScenes = scenes,
                voiceoverEnabled = true
            )

            var callCount = 0
            val expectedLenById = mutableMapOf<String, Int>()
            val synth = object : VoicePartSynthesizer {
                override suspend fun synthesize(part: VoicePart): Result<ShortArray> {
                    callCount++
                    // Deterministic non-frame-aligned tone burst (1.1s..2.3s at 48kHz)
                    val len = 52_800 + ((part.index * 5_431) % 58_000)
                    expectedLenById[part.id] = len
                    val pcm = ShortArray(len) { i ->
                        (kotlin.math.sin(i * 0.06 + part.index) * 14_000).toInt().toShort()
                    }
                    return Result.success(pcm)
                }
            }

            // 1. First full synthesis
            val res1 = engine.synthesizeProjectVoicePartsMaster(
                project = project,
                fps = 30,
                customSynthesizer = synth,
                partsCacheDir = cacheDir,
                outputWavFile = masterWav
            )
            assertNotNull(res1)
            val r1 = res1!!
            assertTrue("Expected zero failed parts, got ${r1.failedParts}", r1.failedParts.isEmpty())
            assertTrue("Master timeline must be audio-mastered", r1.timeline.isAudioMaster)
            assertEquals("All 10 scenes must have spans", 10, r1.timeline.sceneSpans.size)
            assertTrue("Multi-clause Bangla script should produce > 10 VoiceParts", r1.voiceParts.size > 10)
            assertEquals(r1.voiceParts.size, r1.synthesizedPartCount)
            assertEquals(0, r1.cachedPartCount)
            assertNotNull("audioPath must be populated when all parts succeed", r1.updatedProject.audioPath)

            // Verify NO part is truncated
            r1.timeline.partSpans.forEach { span ->
                val rawLen = expectedLenById[span.partId]!!
                assertEquals("Part ${span.partId} must not be truncated", rawLen, span.sampleCount)
                assertEquals(rawLen.toLong(), span.endSample - span.startSample)
            }

            // Verify every part starts within 40 ms of its frame via computeDriftReport
            listOf(24, 30).forEach { fps ->
                val drift = TimelineSyncEngine.computeDriftReport(r1.timeline, fps)
                assertEquals(r1.voiceParts.size, drift.size)
                drift.forEach { d ->
                    assertTrue(
                        "fps=$fps part ${d.partId} startDrift=${d.startDriftMs}ms must be < 40ms",
                        d.startDriftMs < 40.0
                    )
                    assertTrue(
                        "fps=$fps part ${d.partId} endDrift=${d.endDriftMs}ms must be < 40ms",
                        d.endDriftMs < 40.0
                    )
                }
            }

            // Verify total video length == total audio length
            val wavPcm = engine.readWavAsCanonicalMono(masterWav, 48_000)
            assertEquals("Master WAV sample count must equal MasterTimeline.totalSamples", r1.timeline.totalSamples, wavPcm.size.toLong())
            assertEquals(
                "Project totalDurationSec must equal WAV duration",
                wavPcm.size.toFloat() / 48_000f,
                r1.updatedProject.totalDurationSec,
                1e-4f
            )

            // 2. Cache hit test: unchanged script synthesizes ZERO parts
            callCount = 0
            val resCached = engine.synthesizeProjectVoicePartsMaster(
                project = r1.updatedProject,
                fps = 30,
                customSynthesizer = synth,
                partsCacheDir = cacheDir,
                outputWavFile = masterWav
            )!!
            assertEquals(0, resCached.synthesizedPartCount)
            assertEquals(r1.voiceParts.size, resCached.cachedPartCount)
            assertEquals(0, callCount)

            // 3. Edit ONE scene: only that scene's changed part re-synthesizes
            val editedScenes = r1.updatedProject.cartoonScenes.toMutableList()
            editedScenes[4] = editedScenes[4].copy(text = "পুরোনো খাতায় দশ হাজার টাকা জমা লেখা ছিল!")
            val editedProject = r1.updatedProject.copy(cartoonScenes = editedScenes)
            callCount = 0
            val resEdited = engine.synthesizeProjectVoicePartsMaster(
                project = editedProject,
                fps = 30,
                customSynthesizer = synth,
                partsCacheDir = cacheDir,
                outputWavFile = masterWav
            )!!
            assertEquals("Only the 1 edited part should re-synthesize", 1, resEdited.synthesizedPartCount)
            assertEquals(r1.voiceParts.size - 1, resEdited.cachedPartCount)
            assertEquals(1, callCount)

            // 4. Single-part failure reports FAILED clearly & clears audioPath; retry fixes only that part
            val targetFailPart = resEdited.voiceParts.first { it.sceneIndex == 2 }
            val failingSynth = object : VoicePartSynthesizer {
                override suspend fun synthesize(part: VoicePart): Result<ShortArray> {
                    return if (part.id == targetFailPart.id) {
                        Result.failure(IllegalStateException("Network timeout"))
                    } else synth.synthesize(part)
                }
            }
            val resFailed = engine.synthesizeProjectVoicePartsMaster(
                project = resEdited.updatedProject,
                fps = 30,
                onlyPartIds = setOf(targetFailPart.id),
                customSynthesizer = failingSynth,
                partsCacheDir = cacheDir,
                outputWavFile = masterWav
            )!!
            assertEquals(1, resFailed.failedParts.size)
            assertEquals(targetFailPart.id, resFailed.failedParts.first().id)
            assertNull("audioPath must stay null when any voice part failed", resFailed.updatedProject.audioPath)

            // Retry only the failed part -> restores READY and full master WAV
            callCount = 0
            val resRetried = engine.synthesizeProjectVoicePartsMaster(
                project = resFailed.updatedProject,
                fps = 30,
                onlyPartIds = setOf(targetFailPart.id),
                customSynthesizer = synth,
                partsCacheDir = cacheDir,
                outputWavFile = masterWav
            )!!
            assertTrue("Expected zero failures after retry", resRetried.failedParts.isEmpty())
            assertEquals(1, callCount)
            assertNotNull("audioPath must be restored after retry succeeds", resRetried.updatedProject.audioPath)
        } finally {
            tmpRoot.deleteRecursively()
        }
    }
}
