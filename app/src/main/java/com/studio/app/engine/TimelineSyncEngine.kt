package com.studio.app.engine

import com.studio.app.data.MotionXCatalog
import com.studio.app.data.local.StudioSettings
import com.studio.app.model.CartesiaVoiceCategory
import com.studio.app.model.CartoonScene
import com.studio.app.model.CharacterEmotion
import com.studio.app.model.CharacterRig
import com.studio.app.model.MasterTimeline
import com.studio.app.model.PartTimelineSpan
import com.studio.app.model.ProjectDocument
import com.studio.app.model.SceneTimelineSpan
import com.studio.app.model.SyncDriftEntry
import com.studio.app.model.VoicePart
import com.studio.app.model.VoicePartStatus
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Audio-Master Timeline & Voice-Part Synchronization Engine (48,000 Hz mono).
 *
 * Enforces deterministic pipeline order:
 * script -> ordered VoiceParts -> synthesize/decode/resample to 48,000 Hz mono
 * -> measure exact sampleCount -> MasterTimeline -> render frames -> mix & mux MP4.
 */
object TimelineSyncEngine {

    const val SAMPLE_RATE: Int = 48_000
    const val GAP_SAMPLES: Int = 7_200       // 150 ms pause between voice parts
    const val LEAD_IN_SAMPLES: Int = 0       // leading silence trimmed before placement
    const val TAIL_SAMPLES: Int = 7_200      // exact 150 ms tail padding after measured audio

    const val MAX_CLAUSE_CHARS: Int = 110
    const val MAX_CLAUSE_WORDS: Int = 16

    private val ABBREVIATIONS = setOf(
        "dr.", "mr.", "mrs.", "ms.", "prof.", "sr.", "jr.", "st.", "vs.", "etc.", "e.g.", "i.e."
    )

    /**
     * Splits dialogue/narration into speakable clauses without splitting inside decimals (`3.14`),
     * thousands (`1,000`), abbreviations (`Dr.`, `Mr.`, `Mrs.`, `Ms.`, `Prof.`, `Sr.`, `Jr.`,
     * `St.`, `vs.`, `etc.`, `e.g.`, `i.e.`), ellipses (`...`), or mid-word.
     *
     * Primary boundaries: `। ? ! .`
     * Secondary boundary: `,` ONLY when the clause exceeds [MAX_CLAUSE_CHARS] chars or [MAX_CLAUSE_WORDS] words.
     */
    fun splitIntoVoiceParts(text: String): List<String> {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()

        val sentences = mutableListOf<String>()
        val buf = StringBuilder()
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            buf.append(ch)
            val prev = if (i > 0) clean[i - 1] else '\u0000'
            val next = if (i + 1 < clean.length) clean[i + 1] else '\u0000'

            var isBoundary = false
            if (ch == '।' || ch == '?' || ch == '!') {
                // Group consecutive sentence marks like `?!` or `!!`
                val nextIsSentenceMark = next == '?' || next == '!' || next == '।'
                if (!nextIsSentenceMark) {
                    isBoundary = true
                }
            } else if (ch == '.') {
                val isDecimal = prev.isDigit() && next.isDigit()
                val isEllipsis = prev == '.' || next == '.'
                val isAbbrev = isTrailingAbbreviation(buf)
                val nextStartsWordWithoutSpace = next != '\u0000' && !next.isWhitespace() && next != '"' && next != '\'' && next != ')' && next != ']'
                if (!isDecimal && !isEllipsis && !isAbbrev && !nextStartsWordWithoutSpace) {
                    isBoundary = true
                }
            }

            if (isBoundary) {
                val seg = buf.toString().trim()
                if (seg.isNotEmpty()) sentences.add(seg)
                buf.clear()
                while (i + 1 < clean.length && clean[i + 1].isWhitespace()) {
                    i++
                }
            }
            i++
        }
        val leftover = buf.toString().trim()
        if (leftover.isNotEmpty()) sentences.add(leftover)

        // Secondary comma split ONLY when a sentence exceeds threshold
        val out = mutableListOf<String>()
        for (sentence in sentences) {
            val wordCount = countWords(sentence)
            if (sentence.length <= MAX_CLAUSE_CHARS && wordCount <= MAX_CLAUSE_WORDS) {
                out.add(sentence)
            } else {
                out.addAll(splitLongSentenceAtSafeCommas(sentence))
            }
        }
        return out.filter { it.isNotBlank() }
    }

    private fun isTrailingAbbreviation(buf: StringBuilder): Boolean {
        val current = buf.toString()
        val lower = current.lowercase()
        for (abbr in ABBREVIATIONS) {
            if (lower.endsWith(abbr)) {
                val startIdx = lower.length - abbr.length
                val beforeOk = startIdx == 0 || current[startIdx - 1].isWhitespace() || current[startIdx - 1] in "(\"'["
                if (beforeOk) return true
            }
        }
        return false
    }

    private fun splitLongSentenceAtSafeCommas(sentence: String): List<String> {
        val commaIndices = mutableListOf<Int>()
        for (idx in sentence.indices) {
            if (sentence[idx] == ',') {
                val prev = if (idx > 0) sentence[idx - 1] else '\u0000'
                val next = if (idx + 1 < sentence.length) sentence[idx + 1] else '\u0000'
                // Protect thousands separators (`1,000`) and mid-token commas
                val isNumericComma = prev.isDigit() && next.isDigit()
                val nextIsSpace = next == '\u0000' || next.isWhitespace()
                if (!isNumericComma && nextIsSpace) {
                    commaIndices.add(idx)
                }
            }
        }
        if (commaIndices.isEmpty()) return listOf(sentence)

        val clauses = mutableListOf<String>()
        var start = 0
        for (cIdx in commaIndices) {
            val candidate = sentence.substring(start, cIdx + 1).trim()
            val remaining = sentence.substring(cIdx + 1).trim()
            if (candidate.isNotEmpty() &&
                remaining.isNotEmpty() &&
                (candidate.length >= MAX_CLAUSE_CHARS / 2 || countWords(candidate) >= MAX_CLAUSE_WORDS / 2)
            ) {
                clauses.add(candidate)
                start = cIdx + 1
                while (start < sentence.length && sentence[start].isWhitespace()) start++
            }
        }
        val tail = sentence.substring(start).trim()
        if (tail.isNotEmpty()) clauses.add(tail)
        return if (clauses.isEmpty()) listOf(sentence) else clauses
    }

    private fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    /**
     * Builds the ordered [VoicePart] list across all 2D scenes, preserving already-synthesized
     * parts when their cacheKey matches.
     */
    fun buildVoicePartList(
        project: ProjectDocument,
        settings: StudioSettings,
        customCharacters: List<CharacterRig> = emptyList()
    ): List<VoicePart> {
        val existingByKey = project.voiceParts.associateBy { it.cacheKey }
        val existingById = project.voiceParts.associateBy { it.id }
        val catalog = MotionXCatalog.characters + customCharacters
        val parts = mutableListOf<VoicePart>()
        var globalIdx = 0

        project.cartoonScenes.forEachIndexed { sceneIdx, scene ->
            val spoken = scene.spokenLine
            if (spoken.isBlank()) return@forEachIndexed
            val clauses = splitIntoVoiceParts(spoken)
            val rig = catalog.firstOrNull { c ->
                c.name.equals(scene.speaker, ignoreCase = true) ||
                    c.id.equals(scene.speaker, ignoreCase = true) ||
                    scene.actors.any { a -> a.id.equals(c.id, ignoreCase = true) && a.name.equals(scene.speaker, ignoreCase = true) }
            }
            val category = CartesiaTtsEngine.detectVoiceCategory(
                speaker = scene.speaker,
                rig = rig,
                emotion = scene.emotion,
                text = spoken
            )
            val voiceId = if (settings.isCartesiaReady) settings.voiceIdFor(category) else "android-tts"
            val modelId = if (settings.isCartesiaReady) settings.cartesiaModelId else "android-tts-local"
            val effSpeed = computeEffectiveSpeed(project, scene.emotion)
            val effPitch = computeEffectivePitch(project, scene.emotion)

            clauses.forEachIndexed { partInScene, clauseText ->
                val partId = "${scene.id}_p$partInScene"
                val key = computeCacheKey(
                    text = clauseText,
                    voiceId = voiceId,
                    speed = effSpeed,
                    pitch = effPitch,
                    category = category,
                    model = modelId
                )
                val cachedPrev = existingByKey[key] ?: existingById[partId]?.takeIf { it.cacheKey == key }
                parts.add(
                    VoicePart(
                        id = partId,
                        index = globalIdx++,
                        sceneIndex = sceneIdx,
                        partIndexInScene = partInScene,
                        speaker = scene.speaker,
                        text = clauseText,
                        emotion = scene.emotion,
                        voiceCategory = category,
                        voiceId = voiceId,
                        speed = effSpeed,
                        pitch = effPitch,
                        cacheKey = key,
                        wavPath = cachedPrev?.wavPath,
                        sampleCount = cachedPrev?.sampleCount ?: 0,
                        durationSec = cachedPrev?.durationSec ?: 0f,
                        status = cachedPrev?.status?.takeIf { cachedPrev.sampleCount > 0 && cachedPrev.wavPath != null }
                            ?: VoicePartStatus.PENDING,
                        error = null
                    )
                )
            }
        }
        return parts
    }

    fun computeEffectiveSpeed(project: ProjectDocument, emotion: CharacterEmotion): Float {
        val base = ((project.voiceoverSpeed + project.voiceTonePreset.speedMultiplier) * 0.5f)
            .coerceIn(0.65f, 1.35f)
        return (base * emotion.speechRateFactor / CharacterEmotion.NORMAL.speechRateFactor)
            .coerceIn(0.65f, 1.38f)
    }

    fun computeEffectivePitch(project: ProjectDocument, emotion: CharacterEmotion): Float {
        val base = (project.voicePitch * project.voiceTonePreset.pitchMultiplier)
            .coerceIn(0.68f, 1.40f)
        return (base * emotion.pitchFactor).coerceIn(0.65f, 1.42f)
    }

    fun computeCacheKey(
        text: String,
        voiceId: String,
        speed: Float,
        pitch: Float,
        category: CartesiaVoiceCategory,
        model: String
    ): String {
        val spd = (speed * 100f).roundToInt()
        val pch = (pitch * 100f).roundToInt()
        val raw = "${text.trim()}|$voiceId|$spd|$pch|${category.id}|${model.trim()}|$SAMPLE_RATE"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    /**
     * Constructs the sample-exact [MasterTimeline] at [SAMPLE_RATE] (48,000 Hz) from already
     * measured [VoicePart] sample counts. Returns both the [MasterTimeline] and updated
     * [CartoonScene] list whose `durationSec`, `speechStartSec`, and `speechEndSec` match audio
     * down to individual PCM samples.
     */
    fun buildMasterTimeline(
        scenes: List<CartoonScene>,
        voiceParts: List<VoicePart>,
        sampleRate: Int = SAMPLE_RATE
    ): Pair<MasterTimeline, List<CartoonScene>> {
        val partsByScene = voiceParts.groupBy { it.sceneIndex }
        val sceneSpans = mutableListOf<SceneTimelineSpan>()
        val partSpans = mutableListOf<PartTimelineSpan>()
        val updatedScenes = ArrayList<CartoonScene>(scenes.size)

        var cursor = 0L
        scenes.forEachIndexed { sceneIdx, scene ->
            val sceneParts = partsByScene[sceneIdx].orEmpty()
                .filter { it.sampleCount > 0 && it.status == VoicePartStatus.READY }
                .sortedBy { it.partIndexInScene }

            val sceneStart = cursor
            if (sceneParts.isEmpty()) {
                val silentSamples = (scene.durationSec.coerceAtLeast(1.2f) * sampleRate).roundToLong()
                    .coerceAtLeast(sampleRate.toLong())
                val sceneEnd = sceneStart + silentSamples
                sceneSpans.add(
                    SceneTimelineSpan(
                        sceneIndex = sceneIdx,
                        startSample = sceneStart,
                        endSample = sceneEnd,
                        speechStartSample = -1L,
                        speechEndSample = -1L
                    )
                )
                updatedScenes.add(
                    scene.copy(
                        durationSec = silentSamples.toFloat() / sampleRate.toFloat(),
                        speechStartSec = -1f,
                        speechEndSec = -1f
                    )
                )
                cursor = sceneEnd
            } else {
                var partCursor = sceneStart + LEAD_IN_SAMPLES
                val speechStart = partCursor
                var lastPartEnd = partCursor
                sceneParts.forEachIndexed { idx, part ->
                    val pStart = partCursor
                    val pEnd = pStart + part.sampleCount
                    partSpans.add(
                        PartTimelineSpan(
                            partId = part.id,
                            sceneIndex = sceneIdx,
                            startSample = pStart,
                            endSample = pEnd,
                            sampleCount = part.sampleCount
                        )
                    )
                    lastPartEnd = pEnd
                    partCursor = if (idx < sceneParts.lastIndex) pEnd + GAP_SAMPLES else pEnd
                }
                val sceneEnd = lastPartEnd + TAIL_SAMPLES
                val span = SceneTimelineSpan(
                    sceneIndex = sceneIdx,
                    startSample = sceneStart,
                    endSample = sceneEnd,
                    speechStartSample = speechStart,
                    speechEndSample = lastPartEnd
                )
                sceneSpans.add(span)
                updatedScenes.add(
                    scene.copy(
                        durationSec = span.durationSec(sampleRate),
                        speechStartSec = span.speechStartSecRel(sampleRate),
                        speechEndSec = span.speechEndSecRel(sampleRate)
                    )
                )
                cursor = sceneEnd
            }
        }

        val timeline = MasterTimeline(
            sampleRate = sampleRate,
            totalSamples = cursor,
            sceneSpans = sceneSpans,
            partSpans = partSpans,
            isAudioMaster = partSpans.isNotEmpty()
        )
        return timeline to updatedScenes
    }

    /**
     * Clamps cross-dissolve / dip-to-black transition duration strictly inside silence margins
     * (lead-in before speech or tail after speech) so active dialogue is never faded or covered.
     */
    fun clampedTransitionSec(
        scene: CartoonScene,
        desiredSec: Float,
        isEnter: Boolean,
        sceneSpan: SceneTimelineSpan? = null,
        sampleRate: Int = SAMPLE_RATE
    ): Float {
        if (desiredSec <= 0f) return 0f
        if (sceneSpan != null) {
            if (sceneSpan.speechStartSample < 0L) {
                return desiredSec.coerceAtMost(sceneSpan.durationSec(sampleRate) * 0.35f)
            }
            val availableSamples = if (isEnter) {
                (sceneSpan.speechStartSample - sceneSpan.startSample).coerceAtLeast(0L)
            } else {
                (sceneSpan.endSample - sceneSpan.speechEndSample).coerceAtLeast(0L)
            }
            return desiredSec.coerceAtMost(availableSamples.toFloat() / sampleRate.toFloat())
        }
        if (scene.speechStartSec < 0f || scene.speechEndSec <= scene.speechStartSec) {
            return desiredSec.coerceAtMost(scene.durationSec * 0.35f)
        }
        val marginSec = if (isEnter) {
            scene.speechStartSec.coerceAtLeast(0f)
        } else {
            (scene.durationSec - scene.speechEndSec).coerceAtLeast(0f)
        }
        return desiredSec.coerceAtMost(marginSec)
    }

    /**
     * Computes per-part drift (in milliseconds) between exact audio sample positions and
     * rendered video frames at [fps]. Used for logging and verification (< 40 ms budget).
     */
    fun computeDriftReport(timeline: MasterTimeline, fps: Int): List<SyncDriftEntry> {
        val sr = timeline.sampleRate.toDouble().coerceAtLeast(1.0)
        val safeFps = fps.coerceAtLeast(1).toDouble()
        return timeline.partSpans.map { span ->
            val audioStartMs = span.startSample * 1000.0 / sr
            val startFrame = (span.startSample * safeFps / sr).roundToLong()
            val frameStartMs = startFrame * 1000.0 / safeFps

            val audioEndMs = span.endSample * 1000.0 / sr
            val endFrame = (span.endSample * safeFps / sr).roundToLong()
            val frameEndMs = endFrame * 1000.0 / safeFps

            SyncDriftEntry(
                partId = span.partId,
                sceneIndex = span.sceneIndex,
                audioStartMs = audioStartMs,
                frameStartMs = frameStartMs,
                startDriftMs = abs(frameStartMs - audioStartMs),
                audioEndMs = audioEndMs,
                frameEndMs = frameEndMs,
                endDriftMs = abs(frameEndMs - audioEndMs)
            )
        }
    }

    /**
     * Trims leading and trailing near-silence from synthesized TTS/AI PCM while keeping a tiny
     * safety margin so soft initial consonants and trailing breath releases are never clipped.
     */
    fun trimLeadingAndTrailingSilence(
        pcm: ShortArray,
        sampleRate: Int = SAMPLE_RATE,
        threshold: Int = 260,
        keepLeadMs: Int = 8,
        keepTailMs: Int = 20
    ): ShortArray {
        if (pcm.isEmpty()) return pcm
        val safeThresh = threshold.coerceAtLeast(32)
        val win = (sampleRate * 0.004).roundToInt().coerceAtLeast(16)
        var firstVoice = -1
        var i = 0
        while (i < pcm.size) {
            val end = (i + win).coerceAtMost(pcm.size)
            var peak = 0
            for (k in i until end) {
                val a = abs(pcm[k].toInt())
                if (a > peak) peak = a
            }
            if (peak >= safeThresh) {
                firstVoice = i
                break
            }
            i += win
        }
        if (firstVoice < 0) {
            // Entire clip is silence: return empty rather than dead air
            return ShortArray(0)
        }

        var lastVoice = pcm.lastIndex
        var j = pcm.size - 1
        while (j >= firstVoice) {
            val start = (j - win + 1).coerceAtLeast(firstVoice)
            var peak = 0
            for (k in start..j) {
                val a = abs(pcm[k].toInt())
                if (a > peak) peak = a
            }
            if (peak >= safeThresh) {
                lastVoice = j
                break
            }
            j -= win
        }

        val leadPad = (sampleRate * keepLeadMs / 1000.0).roundToInt().coerceAtLeast(0)
        val tailPad = (sampleRate * keepTailMs / 1000.0).roundToInt().coerceAtLeast(0)
        val outStart = (firstVoice - leadPad).coerceAtLeast(0)
        val outEnd = (lastVoice + tailPad).coerceAtMost(pcm.lastIndex)
        if (outEnd <= outStart) return ShortArray(0)
        return pcm.copyOfRange(outStart, outEnd + 1)
    }

    /**
     * Converts arbitrary-rate, arbitrary-channel 16-bit PCM into a single canonical mono sample rate
     * (default [SAMPLE_RATE] = 48,000 Hz) using linear interpolation before concatenation.
     */
    fun resampleToCanonical(
        pcm: ShortArray,
        srcRate: Int,
        srcChannels: Int = 1,
        dstRate: Int = SAMPLE_RATE
    ): ShortArray {
        if (pcm.isEmpty()) return pcm
        val ch = srcChannels.coerceAtLeast(1)
        val mono: ShortArray = if (ch == 1) {
            pcm
        } else {
            val frames = pcm.size / ch
            ShortArray(frames) { f ->
                var sum = 0
                val base = f * ch
                for (c in 0 until ch) {
                    sum += pcm[base + c].toInt()
                }
                (sum / ch).coerceIn(-32767, 32767).toShort()
            }
        }
        val safeSrc = srcRate.coerceAtLeast(8_000)
        val safeDst = dstRate.coerceAtLeast(8_000)
        if (safeSrc == safeDst || mono.isEmpty()) return mono
        val ratio = safeSrc.toDouble() / safeDst.toDouble()
        val outLen = (mono.size / ratio).roundToLong().coerceAtLeast(1L).toInt()
        return ShortArray(outLen) { idx ->
            val pos = idx * ratio
            val i0 = pos.toInt().coerceIn(0, mono.lastIndex)
            val i1 = (i0 + 1).coerceAtMost(mono.lastIndex)
            val frac = pos - i0
            (mono[i0] * (1.0 - frac) + mono[i1] * frac).roundToInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Builds the master timeline directly from each scene's real decoded PCM audio sample count.
     * Scene duration = measured audio sample count + exact 150 ms tail padding ([TAIL_SAMPLES]).
     * Silent scenes (empty PCM) retain their authored duration quantized to exact integer samples.
     */
    fun buildMasterTimelineFromSceneAudio(
        scenes: List<CartoonScene>,
        scenePcmList: List<ShortArray>,
        sampleRate: Int = SAMPLE_RATE,
        tailSamples: Int = (sampleRate * 0.150).roundToInt()
    ): Pair<MasterTimeline, List<CartoonScene>> {
        val safeSr = sampleRate.coerceAtLeast(8_000)
        val safeTail = tailSamples.coerceAtLeast(0).toLong()
        val sceneSpans = ArrayList<SceneTimelineSpan>(scenes.size)
        val partSpans = ArrayList<PartTimelineSpan>(scenes.size)
        val updatedScenes = ArrayList<CartoonScene>(scenes.size)

        var cursor = 0L
        var anySpeech = false
        scenes.forEachIndexed { idx, scene ->
            val pcm = scenePcmList.getOrNull(idx)
            val startSample = cursor
            if (pcm != null && pcm.isNotEmpty()) {
                anySpeech = true
                val speechStart = startSample
                val speechEnd = speechStart + pcm.size.toLong()
                val endSample = speechEnd + safeTail
                val span = SceneTimelineSpan(
                    sceneIndex = idx,
                    startSample = startSample,
                    endSample = endSample,
                    speechStartSample = speechStart,
                    speechEndSample = speechEnd
                )
                sceneSpans.add(span)
                partSpans.add(
                    PartTimelineSpan(
                        partId = "${scene.id}_voice",
                        sceneIndex = idx,
                        startSample = speechStart,
                        endSample = speechEnd,
                        sampleCount = pcm.size
                    )
                )
                updatedScenes.add(
                    scene.copy(
                        durationSec = span.durationSec(safeSr),
                        speechStartSec = 0f,
                        speechEndSec = pcm.size.toFloat() / safeSr.toFloat()
                    )
                )
                cursor = endSample
            } else {
                val silentSamples = (scene.durationSec.coerceAtLeast(0.5f).toDouble() * safeSr).roundToLong()
                    .coerceAtLeast((safeSr / 2).toLong())
                val endSample = startSample + silentSamples
                sceneSpans.add(
                    SceneTimelineSpan(
                        sceneIndex = idx,
                        startSample = startSample,
                        endSample = endSample,
                        speechStartSample = -1L,
                        speechEndSample = -1L
                    )
                )
                updatedScenes.add(
                    scene.copy(
                        durationSec = silentSamples.toFloat() / safeSr.toFloat(),
                        speechStartSec = -1f,
                        speechEndSec = -1f
                    )
                )
                cursor = endSample
            }
        }

        val timeline = MasterTimeline(
            sampleRate = safeSr,
            totalSamples = cursor,
            sceneSpans = sceneSpans,
            partSpans = partSpans,
            isAudioMaster = anySpeech
        )
        return timeline to updatedScenes
    }

    /**
     * Resolves `(sceneIndex, localTimeSec)` from the shared sample-exact [MasterTimeline]
     * when audio-mastered, or from double-precision cumulative durations otherwise.
     * Used identically by both real-time preview and MP4 export so they never drift apart.
     */
    fun sceneIndexAndLocalTime(project: ProjectDocument, timeSec: Float): Pair<Int, Float> {
        val scenes = project.cartoonScenes
        if (scenes.isEmpty()) return 0 to 0f
        val safeT = timeSec.coerceAtLeast(0f).toDouble()
        val tl = project.timeline
        if (tl != null && tl.isAudioMaster && tl.sceneSpans.size == scenes.size) {
            val sr = tl.sampleRate.coerceAtLeast(1).toDouble()
            for (span in tl.sceneSpans) {
                val startSec = span.startSample / sr
                val endSec = span.endSample / sr
                if (safeT < endSec || span.sceneIndex == scenes.lastIndex) {
                    val local = (safeT - startSec).coerceIn(0.0, (endSec - startSec).coerceAtLeast(0.0))
                    return span.sceneIndex.coerceIn(0, scenes.lastIndex) to local.toFloat()
                }
            }
            val last = tl.sceneSpans.last()
            return scenes.lastIndex to ((last.endSample - last.startSample) / sr).toFloat()
        }
        var cursor = 0.0
        for (i in scenes.indices) {
            val dur = scenes[i].durationSec.coerceAtLeast(0.5f).toDouble()
            if (safeT < cursor + dur || i == scenes.lastIndex) {
                val local = (safeT - cursor).coerceIn(0.0, dur)
                return i to local.toFloat()
            }
            cursor += dur
        }
        return scenes.lastIndex to scenes.last().durationSec.coerceAtLeast(0.5f)
    }

    /**
     * Returns the exact scene start time in seconds from the shared [MasterTimeline]
     * (or double-precision cumulative durations when no audio master is attached).
     */
    fun sceneStartTimeSec(project: ProjectDocument, index: Int): Float {
        val scenes = project.cartoonScenes
        if (scenes.isEmpty()) return 0f
        val clamped = index.coerceIn(0, scenes.size)
        val tl = project.timeline
        if (tl != null && tl.isAudioMaster && tl.sceneSpans.size == scenes.size) {
            val sr = tl.sampleRate.coerceAtLeast(1).toDouble()
            return if (clamped >= tl.sceneSpans.size) {
                (tl.totalSamples / sr).toFloat()
            } else {
                (tl.sceneSpans[clamped].startSample / sr).toFloat()
            }
        }
        var sum = 0.0
        for (i in 0 until clamped) {
            sum += scenes[i].durationSec.coerceAtLeast(0.5f).toDouble()
        }
        return sum.toFloat()
    }

    /**
     * Builds the total sample count for a project, preferring [MasterTimeline.totalSamples].
     */
    fun totalProjectSamples(project: ProjectDocument, sampleRate: Int = SAMPLE_RATE): Long {
        val tl = project.timeline
        if (tl != null && tl.totalSamples > 0L && tl.sampleRate == sampleRate) {
            return tl.totalSamples
        }
        val durSec = project.cartoonScenes.sumOf { it.durationSec.coerceAtLeast(0.5f).toDouble() }
            .coerceAtLeast(0.5)
        return (durSec * sampleRate).roundToLong().coerceAtLeast(1024L)
    }

    /**
     * Computes exact per-scene expected (audio sample) vs actual (video frame PTS) start times.
     */
    fun computeSceneDriftReport(timeline: MasterTimeline, fps: Int): List<SyncDriftEntry> {
        val sr = timeline.sampleRate.toDouble().coerceAtLeast(1.0)
        val safeFps = fps.coerceAtLeast(1).toDouble()
        return timeline.sceneSpans.map { span ->
            val audioStartMs = span.startSample * 1000.0 / sr
            val startFrame = (span.startSample * safeFps / sr).roundToLong()
            val frameStartMs = startFrame * 1000.0 / safeFps

            val audioEndMs = span.endSample * 1000.0 / sr
            val endFrame = (span.endSample * safeFps / sr).roundToLong()
            val frameEndMs = endFrame * 1000.0 / safeFps

            SyncDriftEntry(
                partId = "scene_${span.sceneIndex}",
                sceneIndex = span.sceneIndex,
                audioStartMs = audioStartMs,
                frameStartMs = frameStartMs,
                startDriftMs = abs(frameStartMs - audioStartMs),
                audioEndMs = audioEndMs,
                frameEndMs = frameEndMs,
                endDriftMs = abs(frameEndMs - audioEndMs)
            )
        }
    }

    /**
     * Formats and logs expected vs actual start time of every scene to Logcat (`2DStudioSync`).
     * Safe to call in local JVM unit tests (ignores stubbed `android.util.Log`).
     */
    fun logSceneSyncReport(tag: String, timeline: MasterTimeline, fps: Int): String {
        val entries = computeSceneDriftReport(timeline, fps)
        val maxDrift = entries.maxOfOrNull { maxOf(it.startDriftMs, it.endDriftMs) } ?: 0.0
        val sb = StringBuilder()
        sb.append("SceneSync[$tag] sr=${timeline.sampleRate} fps=$fps scenes=${entries.size} totalSamples=${timeline.totalSamples} maxDriftMs=${"%.2f".format(maxDrift)}")
        entries.forEach { e ->
            sb.append("\n  scene #${e.sceneIndex}: expected=${"%.2f".format(e.audioStartMs)}ms actual=${"%.2f".format(e.frameStartMs)}ms drift=${"%.2f".format(e.startDriftMs)}ms")
        }
        val report = sb.toString()
        runCatching { android.util.Log.i("2DStudioSync", report) }
        return report
    }

    /**
     * Formats and logs expected vs actual frame start times for every [PartTimelineSpan]
     * using [computeDriftReport]. Safe to call in local JVM unit tests.
     */
    fun logPartDriftReport(tag: String, timeline: MasterTimeline, fps: Int): String {
        val entries = computeDriftReport(timeline, fps)
        val maxDrift = entries.maxOfOrNull { maxOf(it.startDriftMs, it.endDriftMs) } ?: 0.0
        val sb = StringBuilder()
        sb.append("PartSync[$tag] sr=${timeline.sampleRate} fps=$fps parts=${entries.size} totalSamples=${timeline.totalSamples} maxDriftMs=${"%.2f".format(maxDrift)}")
        entries.forEach { e ->
            sb.append("\n  part ${e.partId} (scene #${e.sceneIndex}): expected=${"%.2f".format(e.audioStartMs)}ms actual=${"%.2f".format(e.frameStartMs)}ms drift=${"%.2f".format(e.startDriftMs)}ms")
        }
        val report = sb.toString()
        runCatching { android.util.Log.i("2DStudioSync", report) }
        return report
    }
}
