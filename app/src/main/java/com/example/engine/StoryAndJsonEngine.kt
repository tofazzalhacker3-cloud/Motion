package com.example.engine

import com.example.data.MotionXCatalog
import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

enum class DetectedLanguage(val label: String) {
    ENGLISH("English"),
    BANGLA("Bangla"),
    BANGLISH("Banglish"),
    MIXED("Bangla + English")
}

data class VoiceoverLineItem(
    val lineIndex: Int,
    val speaker: String,
    val spokenText: String,
    val emotion: CharacterEmotion,
    val language: DetectedLanguage,
    val emotionSlowerLine: String,
    val startSec: Float = 0f,
    val endSec: Float = 0f,
    val durationSec: Float = 0f,
    val suggestedRate: Float = 0.84f,
    val timedSyncLine: String = emotionSlowerLine
)

data class VoiceoverReport(
    val cleanScript: String,
    val emotionSlowerScript: String,
    val detectedLanguage: DetectedLanguage,
    val dominantEmotion: CharacterEmotion,
    val recommendedSpeed: Float,
    val lines: List<VoiceoverLineItem>,
    val timedSyncScript: String = emotionSlowerScript,
    val totalDurationSec: Float = 0f
)

object StoryAndJsonEngine {

    // -------------------------------------------------------------------------
    // 1. VOICEOVER SCRIPT ENGINE (English & Bangla + Zero Extra Text + Emotion + Slower)
    // -------------------------------------------------------------------------

    fun containsBanglaScript(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }

    fun detectLanguage(text: String): DetectedLanguage {
        if (text.isBlank()) return DetectedLanguage.ENGLISH
        var bnCount = 0
        var enCount = 0
        for (ch in text) {
            when {
                ch in '\u0980'..'\u09FF' -> bnCount++
                ch in 'a'..'z' || ch in 'A'..'Z' -> enCount++
            }
        }
        if (bnCount > 0) {
            val total = (bnCount + enCount).coerceAtLeast(1)
            return if (enCount >= 10 && bnCount.toFloat() / total < 0.72f) {
                DetectedLanguage.MIXED
            } else {
                DetectedLanguage.BANGLA
            }
        }
        val tokens = text.lowercase().split(Regex("[^a-z]+")).filter { it.isNotBlank() }
        val banglishLexicon = setOf(
            "ami", "tumi", "amar", "tomar", "kemon", "keno", "kothay", "bhalo", "valo",
            "kosto", "mon", "ammu", "abba", "baba", "bari", "gram", "nodi", "rasta",
            "taka", "poisa", "kanna", "hashi", "bhoy", "voy", "raag", "bhalobasha",
            "valobasha", "swapno", "sopno", "jibon", "raat", "shokal", "bristi",
            "golpo", "kotha", "ekta", "ache", "chilo", "hobe", "korbo", "jeno", "mane",
            "bhai", "apu", "didi", "kakhon", "dorkar", "shotti", "ekhon", "ar", "na",
            "kintu", "tobuo", "sob", "shob", "kore", "bole", "diye", "niye", "theke",
            "bangla", "bengali"
        )
        val hits = tokens.count { it in banglishLexicon }
        if (hits >= 2 || (tokens.size <= 5 && hits >= 1)) {
            return DetectedLanguage.BANGLISH
        }
        return DetectedLanguage.ENGLISH
    }

    /**
     * Produces a pure voiceover script containing ONLY the spoken lines (English or Bangla) —
     * no titles, no headers, no scene numbers, no speaker prefixes, no stage tags, no extra text.
     */
    fun buildCleanVoiceoverScript(project: ProjectDocument): String {
        val rawLines = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes
                .filter { !it.isTitleCard }
                .map { it.spokenLine }
            VideoMode.TEXT_MOTION -> project.textMotionScenes
                .map { it.spokenLine }
        }
        return rawLines
            .map { cleanSpokenLine(it) }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    /**
     * Produces an emotion-tagged, slower-paced voiceover script (English or Bangla) with zero extra commentary.
     * Auto-detects missing/neutral scene emotions at extreme accuracy and inserts natural pause ellipses.
     */
    fun buildEmotionSlowerScript(project: ProjectDocument): String =
        analyzeVoiceoverProject(project).emotionSlowerScript

    private data class VoiceoverInputEntry(
        val speaker: String,
        val emotion: CharacterEmotion,
        val text: String,
        val startSec: Float,
        val durationSec: Float
    )

    private fun estimateNaturalSpeakSec(text: String, lang: DetectedLanguage, baseSpeed: Float = 0.84f): Float {
        val clean = cleanSpokenLine(text)
        if (clean.isBlank()) return 0f
        val words = clean.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(1)
        val pauseSec = Regex("\\.{3}|[।?!]").findAll(clean).count() * 0.28f +
            clean.count { it == ',' || it == ';' } * 0.14f
        val wordsPerSec = when (lang) {
            DetectedLanguage.BANGLA, DetectedLanguage.MIXED -> 2.15f
            else -> 2.55f
        }
        return ((words / wordsPerSec) + pauseSec) / baseSpeed.coerceIn(0.55f, 1.35f)
    }

    private fun formatTimeTag(sec: Float): String {
        val clamped = sec.coerceAtLeast(0f)
        val mins = (clamped / 60f).toInt()
        val rem = clamped - mins * 60f
        return String.format("%02d:%04.1f", mins, rem)
    }

    fun analyzeVoiceoverProject(project: ProjectDocument): VoiceoverReport {
        val entries = mutableListOf<VoiceoverInputEntry>()
        var cursor = 0f
        when (project.mode) {
            VideoMode.CARTOON_2D -> {
                project.cartoonScenes.forEach { sc ->
                    val dur = sc.durationSec.coerceAtLeast(0.4f)
                    if (!sc.isTitleCard && sc.spokenLine.isNotBlank()) {
                        entries.add(VoiceoverInputEntry(sc.speaker, sc.emotion, sc.spokenLine, cursor, dur))
                    }
                    cursor += dur
                }
            }
            VideoMode.TEXT_MOTION -> {
                project.textMotionScenes.forEach { sc ->
                    val dur = sc.durationSec.coerceAtLeast(0.4f)
                    if (sc.spokenLine.isNotBlank()) {
                        entries.add(VoiceoverInputEntry("Narrator", sc.emotion, sc.spokenLine, cursor, dur))
                    }
                    cursor += dur
                }
            }
        }
        return buildVoiceoverReport(entries, extractSpeakerPrefix = false, totalDurationSec = cursor)
    }

    fun analyzeRawVoiceoverText(rawText: String): VoiceoverReport {
        val lines = splitSmartLines(rawText)
        var cursor = 0f
        val entries = lines.map { raw ->
            val (speaker, spoken) = extractSpeakerAndLine(raw)
            val detectedEmo = detectEmotionExtreme(spoken, speaker)
            val lang = detectLanguage(spoken)
            val estDur = (estimateNaturalSpeakSec(spoken, lang, 0.82f) + 0.45f).coerceIn(1.8f, 12.0f)
            val entry = VoiceoverInputEntry(speaker, detectedEmo, spoken, cursor, estDur)
            cursor += estDur
            entry
        }
        return buildVoiceoverReport(entries, extractSpeakerPrefix = true, totalDurationSec = cursor)
    }

    private fun buildVoiceoverReport(
        rawEntries: List<VoiceoverInputEntry>,
        extractSpeakerPrefix: Boolean,
        totalDurationSec: Float
    ): VoiceoverReport {
        val items = mutableListOf<VoiceoverLineItem>()
        var prevEmotion: CharacterEmotion? = null
        val total = rawEntries.size.coerceAtLeast(1)

        rawEntries.forEachIndexed { idx, entry ->
            val (extractedSpeaker, stripped) = if (extractSpeakerPrefix) {
                extractSpeakerAndLine(entry.text)
            } else {
                entry.speaker to entry.text
            }
            val resolvedSpeaker = if (extractedSpeaker != "Narrator") extractedSpeaker else entry.speaker
            val cleaned = cleanSpokenLine(stripped)
            if (cleaned.isBlank()) return@forEachIndexed

            val resolvedEmotion = if (entry.emotion == CharacterEmotion.NORMAL) {
                detectEmotionExtreme(cleaned, resolvedSpeaker, prevEmotion, idx, total)
            } else {
                entry.emotion
            }
            prevEmotion = resolvedEmotion

            val lang = detectLanguage(cleaned)
            val targetDur = entry.durationSec.coerceAtLeast(0.8f)
            // Compute exact pace so spoken audio finishes cleanly inside the scene slot (~88% fill leaving natural breath pause)
            val baseNatural = estimateNaturalSpeakSec(cleaned, lang, baseSpeed = 1.0f)
            val usableSlot = (targetDur * 0.88f).coerceAtLeast(0.6f)
            val fitRate = (baseNatural / usableSlot)
            val suggestedRate = (fitRate * 0.72f + resolvedEmotion.speechRateFactor * 0.28f).coerceIn(0.60f, 1.25f)

            val paced = addSlowerNaturalPauses(cleaned, resolvedEmotion)
            val taggedLine = "[${resolvedEmotion.voiceCue}, slower] $paced"
            val endSec = entry.startSec + entry.durationSec
            val timeLabel = "${formatTimeTag(entry.startSec)}–${formatTimeTag(endSec)}"
            val rateLabel = String.format("%.2fx", suggestedRate)
            val durLabel = String.format("%.1fs", entry.durationSec)
            val timedLine = "[$timeLabel | $durLabel | $rateLabel | ${resolvedEmotion.voiceCue}, slower] $paced"

            items.add(
                VoiceoverLineItem(
                    lineIndex = items.size,
                    speaker = resolvedSpeaker,
                    spokenText = cleaned,
                    emotion = resolvedEmotion,
                    language = lang,
                    emotionSlowerLine = taggedLine,
                    startSec = entry.startSec,
                    endSec = endSec,
                    durationSec = entry.durationSec,
                    suggestedRate = suggestedRate,
                    timedSyncLine = timedLine
                )
            )
        }

        val cleanScript = items.joinToString("\n") { it.spokenText }
        val emotionScript = items.joinToString("\n") { it.emotionSlowerLine }
        val timedScript = items.joinToString("\n") { it.timedSyncLine }
        val overallLang = detectLanguage(cleanScript)

        val emoCounts = items.groupingBy { it.emotion }.eachCount()
        val dominant = emoCounts
            .filterKeys { it != CharacterEmotion.NORMAL }
            .maxByOrNull { it.value }?.key
            ?: items.firstOrNull()?.emotion
            ?: CharacterEmotion.NORMAL

        val recSpeed = when (dominant) {
            CharacterEmotion.EMOTIONAL, CharacterEmotion.SAD -> 0.74f
            CharacterEmotion.FEAR, CharacterEmotion.WORRIED -> 0.78f
            CharacterEmotion.EXCITED, CharacterEmotion.HAPPY -> 0.88f
            else -> 0.84f
        }

        return VoiceoverReport(
            cleanScript = cleanScript,
            emotionSlowerScript = emotionScript,
            detectedLanguage = overallLang,
            dominantEmotion = dominant,
            recommendedSpeed = recSpeed,
            lines = items,
            timedSyncScript = timedScript,
            totalDurationSec = totalDurationSec
        )
    }

    internal fun stripListPrefix(raw: String): String {
        var line = raw.trim()
        // Strip leading bullet/numbering/scene tags such as "1. ", "2) ", "- ", "• ", "Scene 1: ", "দৃশ্য ১: "
        line = line.replace(
            Regex("^(?:(?:Scene|দৃশ্য)\\s*[০-৯0-9]+\\s*[:.\\-–—]\\s*|[০-৯0-9]{1,3}\\s*[.)।]\\s+|[-–—•*]\\s+)"),
            ""
        ).trim()
        return line
    }

    private fun extractSpeakerAndLine(raw: String): Pair<String, String> {
        var line = stripListPrefix(MotionXCatalog.normalizeMatchText(raw))
        // Strip leading bracket stage/place tags such as [courtyard] or [emotional, slower]
        line = line.replace(Regex("^\\[[^\\]]+]\\s*"), "").trim()
        line = stripListPrefix(line)
        val colonIdx = line.indexOf(':')
        if (colonIdx in 1..28) {
            val prefix = line.substring(0, colonIdx).trim()
            val after = line.substring(colonIdx + 1).trim()
            // Do not mistake timestamps (e.g. 10:30) or empty trailing text for speaker
            val isNumericTime = prefix.all { it.isDigit() }
            if (!isNumericTime && after.isNotBlank() && !prefix.contains("http", ignoreCase = true)) {
                val normalizedSpeaker = if (isNarratorSpeaker(prefix)) "Narrator" else prefix
                return normalizedSpeaker to after
            }
        }
        return "Narrator" to line
    }

    fun isNarratorSpeaker(speaker: String): Boolean {
        val s = speaker.trim().lowercase()
        return s.isBlank() || s == "narrator" || s == "speaker" || s == "voice" ||
            s == "বর্ণনা" || s == "কথক" || s == "বক্তা" || s == "সূত্র"
    }

    fun cleanSpokenLine(raw: String): String {
        var out = stripListPrefix(MotionXCatalog.normalizeMatchText(raw))
        out = out.replace(Regex("^\\[[^\\]]+]\\s*"), "")
        out = stripListPrefix(out)
        val colonIdx = out.indexOf(':')
        if (colonIdx in 1..28) {
            val prefix = out.substring(0, colonIdx).trim()
            val after = out.substring(colonIdx + 1).trim()
            if (isNarratorSpeaker(prefix) && after.isNotBlank()) {
                out = after
            } else if (!prefix.all { it.isDigit() } && !prefix.contains(' ') && after.isNotBlank() &&
                (prefix.equals("Speaker", true) || prefix.equals("Narrator", true))
            ) {
                out = after
            }
        }
        return out
            .replace(Regex("^(Narrator|Speaker|বর্ণনা|বক্তা|কথক)\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun addSlowerNaturalPauses(text: String, emotion: CharacterEmotion): String {
        var out = text
        val isSlowMood = emotion in setOf(
            CharacterEmotion.SAD,
            CharacterEmotion.EMOTIONAL,
            CharacterEmotion.FEAR,
            CharacterEmotion.WORRIED
        )
        if (isSlowMood) {
            out = out.replace(Regex(",\\s+"), "... ")
            out = out.replace(Regex(";\\s+"), "... ")
            out = out.replace(Regex("\\s+—\\s+"), "... ")
            // Gentle breathing pause after mid-line Bangla dari '।' if another sentence follows
            out = out.replace(Regex("।\\s+(?=\\S)"), "। ... ")
            // Subtle emotional pause before Bangla/English contrast connectors in longer lines
            if (out.length > 38 && "..." !in out) {
                out = out.replaceFirst(
                    Regex("\\s+(কিন্তু|তবুও|কারণ|আর|হঠাৎ|but|yet|because)\\s+", RegexOption.IGNORE_CASE),
                    "... $1 "
                )
            }
        }
        return out.replace(Regex("\\s{2,}"), " ").trim()
    }

    internal fun splitSmartLines(rawText: String): List<String> {
        val out = mutableListOf<String>()
        for (rawLine in rawText.split('\n')) {
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) continue
            val hasColonSpeaker = Regex("^(\\[[^\\]]+]\\s*)?[^:\\n]{1,26}:\\s+\\S").containsMatchIn(trimmed)
            val sentenceBreakCount = Regex("(?<![.])[.!?।](?=\\s+\\S)").findAll(trimmed).count()
            if ((trimmed.length > 90 && !hasColonSpeaker) || (sentenceBreakCount >= 1 && trimmed.length > 105)) {
                val protected = trimmed
                    .replace("...", "<<<ELLIPSIS>>>")
                    .replace(Regex("\\b(Dr|Mr|Mrs|Ms|Prof|Sr|Jr|St|vs|etc)\\.", RegexOption.IGNORE_CASE), "$1<<<DOT>>>")
                val sentences = protected.split(Regex("(?<=[.!?।])\\s+"))
                    .map {
                        it.replace("<<<ELLIPSIS>>>", "...")
                            .replace("<<<DOT>>>", ".")
                            .trim()
                    }
                    .filter { it.isNotBlank() }
                out.addAll(sentences)
            } else {
                out.add(trimmed)
            }
        }
        return out
    }

    // -------------------------------------------------------------------------
    // 2. JSON-TO-VIDEO PARSER (Supports Minimal, Actor/Rich, Master, and TextMotion JSON)
    // -------------------------------------------------------------------------

    fun parseJsonToProject(rawInput: String, fallbackRatio: AspectRatio = AspectRatio.RATIO_9_16): ProjectDocument {
        val trimmed = rawInput
            .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty." }

        val objIdx = trimmed.indexOf('{')
        val arrIdx = trimmed.indexOf('[')
        val startIdx = listOf(objIdx, arrIdx).filter { it >= 0 }.minOrNull()
            ?: throw IllegalArgumentException("No valid JSON object or array found.")

        val isArray = trimmed[startIdx] == '['
        val endIdx = if (isArray) trimmed.lastIndexOf(']') else trimmed.lastIndexOf('}')
        require(endIdx > startIdx) { "Incomplete JSON structure." }

        val jsonSlice = trimmed.substring(startIdx, endIdx + 1)

        val rootObj: JSONObject = if (isArray) {
            JSONObject().apply { put("scenes", JSONArray(jsonSlice)) }
        } else {
            JSONObject(jsonSlice)
        }

        val rawScenesValue = when {
            rootObj.has("scenes") -> rootObj.get("scenes")
            rootObj.has("scene") -> rootObj.get("scene")
            else -> throw IllegalArgumentException("Schema error: JSON must include a 'scenes' array.")
        }
        val scenesArray = rawScenesValue as? JSONArray
            ?: throw IllegalArgumentException("Schema error: 'scenes' must be a JSON array, not ${rawScenesValue::class.simpleName}.")
        require(scenesArray.length() > 0) { "Schema error: 'scenes' array cannot be empty." }

        // Check if this is a Text Motion JSON (has "theme" or scene "type" matching motion blocks)
        val firstScene = scenesArray.optJSONObject(0)
        val isTextMotion = rootObj.has("theme") ||
            (firstScene != null && firstScene.has("type") && !firstScene.has("actors") && !firstScene.has("bg"))

        if (isTextMotion) {
            return parseTextMotionJson(rootObj, scenesArray, fallbackRatio)
        }

        return parseCartoonJson(rootObj, scenesArray, fallbackRatio)
    }

    private fun parseTextMotionJson(
        rootObj: JSONObject,
        scenesArray: JSONArray,
        fallbackRatio: AspectRatio
    ): ProjectDocument {
        val theme = TextMotionTheme.fromString(rootObj.optString("theme"))
        val ratio = AspectRatio.fromString(
            rootObj.optString("ratio").ifBlank { rootObj.optString("aspect_ratio").ifBlank { fallbackRatio.label } }
        )
        val defaultDur = rootObj.optDouble("sceneDuration", theme.defaultSceneSec.toDouble()).toFloat().coerceIn(1.8f, 12f)
        val title = rootObj.optString("title").ifBlank { "Kinetic Motion Video" }

        val scenes = mutableListOf<TextMotionScene>()
        for (i in 0 until scenesArray.length().coerceAtMost(220)) {
            val item = scenesArray.optJSONObject(i) ?: continue
            val blockType = TextMotionBlockType.fromString(item.optString("type"))
            val label = item.optString("label")
            val sceneTitle = item.optString("title").ifBlank { item.optString("headline").ifBlank { item.optString("text") } }
            val highlight = item.optString("highlight")
            val subtitle = item.optString("subtitle").ifBlank { item.optString("voiceText").ifBlank { sceneTitle } }
            val rawEmo = item.optString("emotion")
            val emotion = if (rawEmo.isNotBlank()) CharacterEmotion.fromString(rawEmo) else detectEmotionExtreme(subtitle)
            val dur = item.optDouble("duration", item.optDouble("durationSec", defaultDur.toDouble())).toFloat().coerceIn(1.8f, 12f)
            val itemsList = mutableListOf<String>()
            val itemsArr = item.optJSONArray("items") ?: item.optJSONArray("list")
            if (itemsArr != null) {
                for (j in 0 until itemsArr.length()) {
                    itemsArr.optString(j)?.takeIf { it.isNotBlank() }?.let { itemsList.add(it) }
                }
            }
            val iconHint = item.optString("icon").ifBlank { item.optString("iconHint").ifBlank { item.optString("metaphor") } }
            val sfxList = mutableListOf<String>()
            item.optJSONArray("sfx")?.let { sfxArr ->
                for (j in 0 until sfxArr.length()) {
                    sfxArr.optString(j)?.takeIf { it.isNotBlank() }?.let { sfxList.add(it) }
                }
            }
            val spStart = item.optDouble("speechStartSec", -1.0).toFloat()
            val spEnd = item.optDouble("speechEndSec", -1.0).toFloat()
            if (sceneTitle.isNotBlank() || subtitle.isNotBlank()) {
                scenes.add(
                    TextMotionScene(
                        type = blockType,
                        label = label,
                        title = sceneTitle,
                        highlight = highlight,
                        subtitle = subtitle,
                        emotion = emotion,
                        items = itemsList,
                        durationSec = dur,
                        iconHint = iconHint,
                        sfxTags = sfxList,
                        speechStartSec = spStart,
                        speechEndSec = spEnd
                    )
                )
            }
        }
        require(scenes.isNotEmpty()) { "No valid Text Motion scenes found in JSON." }

        return ProjectDocument(
            title = title,
            mode = VideoMode.TEXT_MOTION,
            aspectRatio = ratio,
            textMotionTheme = theme,
            textMotionScenes = scenes,
            voiceoverSpeed = 0.84f
        )
    }

    private fun parseCartoonJson(
        rootObj: JSONObject,
        scenesArray: JSONArray,
        fallbackRatio: AspectRatio
    ): ProjectDocument {
        val title = rootObj.optString("title").ifBlank { rootObj.optString("name").ifBlank { "JSON Story Video" } }
        val ratioRaw = rootObj.optString("aspect_ratio")
            .ifBlank { rootObj.optString("aspectRatio") }
            .ifBlank { rootObj.optString("ratio") }
            .ifBlank { rootObj.optString("format") }
        val ratio = if (ratioRaw.isNotBlank()) AspectRatio.fromString(ratioRaw) else fallbackRatio
        val styleRaw = rootObj.optString("artLook").ifBlank { rootObj.optString("style") }.trim()
        val parsedArtLook = when {
            styleRaw.equals("bangla_folk", true) || styleRaw.equals("BANGLA_FOLK", true) || styleRaw.contains("bangla", true) || styleRaw.contains("folk", true) -> ArtLook.BANGLA_FOLK
            styleRaw.isNotBlank() -> runCatching { ArtLook.valueOf(styleRaw.uppercase()) }.getOrDefault(ArtLook.DEPTH)
            else -> ArtLook.DEPTH
        }
        val defaultSubtitleEnabled = if (rootObj.has("subtitleEnabled")) {
            rootObj.optBoolean("subtitleEnabled", parsedArtLook != ArtLook.BANGLA_FOLK)
        } else {
            parsedArtLook != ArtLook.BANGLA_FOLK
        }

        val charNameMap = mutableMapOf<String, String>()
        val charsArr = rootObj.optJSONArray("characters")
        if (charsArr != null) {
            for (i in 0 until charsArr.length()) {
                val c = charsArr.optJSONObject(i) ?: continue
                val cid = c.optString("id")
                val cname = c.optString("name").ifBlank { cid }
                if (cid.isNotBlank()) charNameMap[cid] = cname
            }
        }

        val parsedScenes = mutableListOf<CartoonScene>()
        var prevBg = ""
        var prevEmo: CharacterEmotion? = null
        var prevTimeOfDay: TimeOfDay? = null
        val stageSlots = mutableMapOf<String, Float>()

        for (i in 0 until scenesArray.length().coerceAtMost(200)) {
            val rawObj = scenesArray.optJSONObject(i)
            if (rawObj == null) {
                val line = scenesArray.optString(i).trim()
                if (line.isNotBlank()) {
                    val sc = buildSceneFromLine(
                        rawLine = line,
                        leadCharacterId = MotionXCatalog.characters[0].id,
                        defaultBgId = "courtyard",
                        cameraMove = CameraMove.AUTO,
                        prevEmotion = prevEmo,
                        prevBgId = prevBg,
                        prevTimeOfDay = prevTimeOfDay,
                        sceneIndex = i,
                        totalScenes = scenesArray.length(),
                        stageSlots = stageSlots
                    )
                    prevBg = sc.bgId
                    prevEmo = sc.emotion
                    prevTimeOfDay = sc.timeOfDay
                    parsedScenes.add(sc)
                }
                continue
            }

            // Master JSON support: dialogue can be an array of {character, text}
            val dialogueArr = rawObj.optJSONArray("dialogue")
            if (dialogueArr != null && dialogueArr.length() > 0) {
                val place = rawObj.optString("place").ifBlank { rawObj.optString("bg").ifBlank { rawObj.optString("background") } }
                val bgId = if (place.isNotBlank()) {
                    MotionXCatalog.detectBackgroundIdOrNull(place) ?: prevBg.ifBlank { "courtyard" }
                } else {
                    prevBg.ifBlank { "courtyard" }
                }
                val masterActors = parseMasterActors(rawObj, charNameMap)
                val camObj = rawObj.optJSONObject("camera")
                val camStr = rawObj.optString("camera")
                val shot = CameraShot.fromString(camObj?.optString("shot") ?: camStr)
                val move = CameraMove.fromString(camObj?.optString("movement") ?: camStr)
                val effect = CameraEffect.fromString(camObj?.optString("effect"))

                for (dIdx in 0 until dialogueArr.length()) {
                    val dObj = dialogueArr.optJSONObject(dIdx)
                    val dText = dObj?.optString("text")?.ifBlank { dObj.optString("line") }
                        ?: dialogueArr.optString(dIdx)
                    if (dText.isNullOrBlank()) continue
                    val resolvedBg = if (place.isNotBlank()) bgId else (MotionXCatalog.detectBackgroundIdOrNull(dText) ?: bgId)
                    val charKey = dObj?.optString("character")?.ifBlank { dObj.optString("speaker") }.orEmpty()
                    val resolvedKey = charNameMap[charKey] ?: charKey
                    val speakerName = if (isNarratorSpeaker(resolvedKey)) "Narrator" else resolvedKey
                    val rawEmo = dObj?.optString("emotion")?.ifBlank { rawObj.optString("emotion") }.orEmpty()
                    val emo = if (rawEmo.isNotBlank()) CharacterEmotion.fromString(rawEmo) else detectEmotionExtreme(dText, speakerName, prevEmo)
                    prevEmo = emo

                    val actorsForTurn = if (masterActors.isNotEmpty()) {
                        val spX = masterActors.firstOrNull {
                            it.name.equals(speakerName, true) || it.id.equals(charKey, true)
                        }?.x ?: 0.5f
                        val otherX = masterActors.firstOrNull {
                            !(it.name.equals(speakerName, true) || it.id.equals(charKey, true))
                        }?.x
                        masterActors.map { actor ->
                            stageSlots[actor.id] = actor.x
                            val isSp = actor.name.equals(speakerName, true) || actor.id.equals(charKey, true)
                            if (isSp) {
                                actor.copy(
                                    action = CharacterAction.TALK,
                                    emotion = emo,
                                    facingLeft = otherX?.let { actor.x > it } ?: actor.facingLeft
                                )
                            } else {
                                actor.copy(facingLeft = actor.x > spX)
                            }
                        }.sortedBy { it.x }
                    } else {
                        val rig = MotionXCatalog.findCharacterByNameOrId(speakerName)
                        val x = stageSlots.getOrPut(rig.id) { 0.5f }
                        listOf(ActorSpec(rig.id, if (isNarratorSpeaker(speakerName)) rig.name else speakerName, x, action = CharacterAction.TALK, emotion = emo, facingLeft = x > 0.55f))
                    }
                    val resolvedTod = detectTimeOfDayExtreme(
                        text = "$place $dText",
                        bgId = resolvedBg,
                        fallback = prevTimeOfDay ?: TimeOfDay.DAY
                    )
                    prevTimeOfDay = resolvedTod
                    val (autoShot, autoMove) = detectCameraExtreme(dText, emo, actorsForTurn.size, resolvedBg != prevBg)
                    prevBg = resolvedBg
                    parsedScenes.add(
                        CartoonScene(
                            speaker = speakerName,
                            text = dText.trim(),
                            voiceText = dObj?.optString("voiceText").orEmpty().ifBlank { dText.trim() },
                            emotion = emo,
                            bgId = resolvedBg,
                            durationSec = estimateDurationExtreme(dText, emo),
                            cameraShot = if (shot == CameraShot.AUTO) autoShot else shot,
                            cameraMove = if (move == CameraMove.AUTO) autoMove else move,
                            cameraEffect = effect,
                            actors = actorsForTurn,
                            animals = detectAnimalsExtreme(dText),
                            vehicles = detectVehiclesExtreme(dText),
                            timeOfDay = resolvedTod,
                            motionGraphic = autoDetectMotionGraphic(dText, speakerName),
                            timeLabel = extractTimeLabel(dText),
                            locationLabel = extractLocationLabel(dText, resolvedBg)
                        )
                    )
                }
                continue
            }

            // Standard / Rich JSON scene
            val text = listOf(
                rawObj.optString("text"),
                rawObj.optString("dialogue"),
                rawObj.optString("voiceText"),
                rawObj.optString("voice_text"),
                rawObj.optString("line"),
                rawObj.optString("narration"),
                rawObj.optString("subtitle")
            ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()

            if (text.isBlank()) continue

            val voiceText = rawObj.optString("voiceText").ifBlank { rawObj.optString("voice_text") }.ifBlank { text }
            val speakerRaw = rawObj.optString("speaker")
                .ifBlank { rawObj.optString("character") }
                .ifBlank { rawObj.optString("name") }
                .trim()
            val mappedSpeaker = charNameMap[speakerRaw] ?: speakerRaw
            val speaker = if (isNarratorSpeaker(mappedSpeaker)) "Narrator" else mappedSpeaker

            val emoStr = rawObj.optString("emotion").ifBlank { rawObj.optString("mood") }.ifBlank { rawObj.optString("voiceTone") }
            val emotion = if (emoStr.isNotBlank()) {
                CharacterEmotion.fromString(emoStr)
            } else {
                detectEmotionExtreme(text, speaker, prevEmo, i, scenesArray.length())
            }
            prevEmo = emotion

            val bgQuery = rawObj.optString("bg")
                .ifBlank { rawObj.optString("background") }
                .ifBlank { rawObj.optString("place") }
                .ifBlank { rawObj.optString("location") }
            val explicitBg = if (bgQuery.isNotBlank()) MotionXCatalog.detectBackgroundIdOrNull(bgQuery) else null
            val inferredBg = explicitBg ?: MotionXCatalog.detectBackgroundIdOrNull(text)
            val bgId = inferredBg ?: prevBg.ifBlank { "courtyard" }

            val actors = mutableListOf<ActorSpec>()
            val rawActorsField = when {
                rawObj.has("actors") -> rawObj.get("actors")
                rawObj.has("characters") -> rawObj.get("characters")
                else -> null
            }
            if (rawActorsField != null && rawActorsField !is JSONArray) {
                throw IllegalArgumentException("Schema error at scenes[$i]: 'actors' must be a JSON array.")
            }
            val actorsArr = rawActorsField as? JSONArray
            if (actorsArr != null) {
                val totalActors = actorsArr.length()
                for (aIdx in 0 until totalActors) {
                    val aObj = actorsArr.optJSONObject(aIdx)
                    if (aObj == null) {
                        val idStr = actorsArr.optString(aIdx)
                        if (idStr.isNotBlank()) {
                            val rig = MotionXCatalog.findCharacterByNameOrId(charNameMap[idStr] ?: idStr)
                            val x = defaultActorX(aIdx, totalActors)
                            actors.add(ActorSpec(rig.id, charNameMap[idStr] ?: rig.name, x, facingLeft = x > 0.55f))
                        }
                        continue
                    }
                    val idRaw = aObj.optString("id").ifBlank { aObj.optString("character") }
                    val nameRaw = aObj.optString("name").ifBlank { charNameMap[idRaw] ?: idRaw }
                    val rig = MotionXCatalog.findCharacterByNameOrId(idRaw.ifBlank { nameRaw })
                    val xVal = if (aObj.has("x")) {
                        val rawX = aObj.optDouble("x", Double.NaN).toFloat()
                        if (!rawX.isFinite()) {
                            throw IllegalArgumentException("Schema error at scenes[$i].actors[$aIdx].x: must be a valid finite number.")
                        }
                        if (rawX > 1f) (rawX / 100f).coerceIn(0.12f, 0.88f) else rawX.coerceIn(0.12f, 0.88f)
                    } else defaultActorX(aIdx, totalActors)

                    val actStr = aObj.optString("action").ifBlank { aObj.optString("pose") }.ifBlank { rawObj.optString("action") }
                    val actorEmo = aObj.optString("emotion").ifBlank { aObj.optString("mood") }
                    val resolvedEmo = if (actorEmo.isNotBlank()) CharacterEmotion.fromString(actorEmo) else emotion
                    val resolvedAction = if (actStr.isNotBlank()) {
                        CharacterAction.fromString(actStr)
                    } else if (speaker.equals(nameRaw, true) || speaker.equals(rig.name, true)) {
                        CharacterAction.TALK
                    } else {
                        detectActionExtreme(text, resolvedEmo)
                    }
                    val actorDance = DanceStyle.fromString(aObj.optString("danceStyle").ifBlank { aObj.optString("dance_style") })
                    val defaultFacing = if (resolvedAction == CharacterAction.RUN || resolvedAction == CharacterAction.WALK) {
                        false
                    } else {
                        xVal > 0.55f
                    }
                    actors.add(
                        ActorSpec(
                            id = rig.id,
                            name = nameRaw.ifBlank { rig.name },
                            x = xVal,
                            y = aObj.optDouble("y", 1.0).toFloat().coerceIn(0.6f, 1.1f),
                            scale = aObj.optDouble("scale", 1.0).toFloat().coerceIn(0.65f, 1.4f),
                            action = resolvedAction,
                            emotion = resolvedEmo,
                            facingLeft = if (aObj.has("facingLeft")) aObj.optBoolean("facingLeft") else defaultFacing,
                            danceStyle = actorDance
                        )
                    )
                }
            }

            if (actors.isEmpty()) {
                val mentioned = MotionXCatalog.findAllCharactersInText(text, limit = 3, allowRoleWords = false)
                    .filter { charNameMap.isEmpty() || it.id in charNameMap.keys || charNameMap.values.any { n -> n.equals(it.name, true) } }
                val leadRig = if (isNarratorSpeaker(speaker)) {
                    mentioned.firstOrNull()
                        ?: charNameMap.keys.firstOrNull()?.let { MotionXCatalog.findCharacterByNameOrId(it) }
                        ?: MotionXCatalog.findCharacterByNameOrId(text)
                } else {
                    MotionXCatalog.findCharacterByNameOrId(speaker)
                }
                val combined = (listOf(leadRig) + mentioned.filter { it.id != leadRig.id }).take(3)
                val positioned = assignStableActorSlots(combined, stageSlots)
                val leadX = positioned.firstOrNull { it.first.id == leadRig.id }?.second ?: 0.5f
                val partnerX = positioned.firstOrNull { it.first.id != leadRig.id }?.second
                val autoAction = detectActionExtreme(text, emotion)
                val sharedLocomotion = autoAction == CharacterAction.RUN || autoAction == CharacterAction.WALK
                val travelFacingLeft = false
                positioned.forEach { (rig, x) ->
                    val isLead = rig.id == leadRig.id
                    val act = when {
                        sharedLocomotion -> autoAction
                        isLead && !isNarratorSpeaker(speaker) -> {
                            if (autoAction in setOf(CharacterAction.IDLE, CharacterAction.THINK)) CharacterAction.TALK else autoAction
                        }
                        isLead -> autoAction
                        else -> CharacterAction.IDLE
                    }
                    val facingLeft = when {
                        sharedLocomotion -> travelFacingLeft
                        isLead && partnerX != null -> x > partnerX
                        !isLead -> x > leadX
                        else -> x > 0.55f
                    }
                    actors.add(
                        ActorSpec(
                            id = rig.id,
                            name = if (isLead && !isNarratorSpeaker(speaker)) speaker else rig.name,
                            x = x,
                            action = act,
                            emotion = if (isLead) emotion else CharacterEmotion.NORMAL,
                            facingLeft = facingLeft
                        )
                    )
                }
                actors.sortBy { it.x }
            } else {
                // Keep stageSlots synced with explicit JSON actor coordinates for subsequent dialogue turns
                actors.forEach { stageSlots[it.id] = it.x }
            }

            val camObj = rawObj.optJSONObject("camera")
            val camStr = rawObj.optString("camera")
            val parsedShot = CameraShot.fromString(camObj?.optString("shot") ?: rawObj.optString("shot").ifBlank { camStr })
            val parsedMove = CameraMove.fromString(camObj?.optString("movement") ?: rawObj.optString("move").ifBlank { camStr })
            val (autoShot, autoMove) = detectCameraExtreme(text, emotion, actors.size, bgId != prevBg)
            prevBg = bgId

            val shot = if (parsedShot == CameraShot.AUTO) autoShot else parsedShot
            val move = if (parsedMove == CameraMove.AUTO) autoMove else parsedMove
            val effect = CameraEffect.fromString(camObj?.optString("effect") ?: rawObj.optString("effect"))

            val durKey = listOf("duration", "durationSec", "dur").firstOrNull { rawObj.has(it) }
            val durRaw = if (durKey != null) {
                val d = rawObj.optDouble(durKey, Double.NaN).toFloat()
                if (!d.isFinite()) {
                    throw IllegalArgumentException("Schema error at scenes[$i].$durKey: must be a valid finite number.")
                }
                d
            } else -1f
            val duration = if (durRaw > 0.5f) durRaw.coerceIn(1.5f, 18f) else estimateDurationExtreme(text, emotion)

            val mgObj = rawObj.optJSONObject("motion_graphics") ?: rawObj.optJSONObject("motionGraphics")
            val rootPanel = rawObj.optJSONObject("panel")
            val rootPhone = rawObj.optJSONObject("phone")
            val motionGraphic = parseMotionGraphic(mgObj, rootPanel, rootPhone) ?: autoDetectMotionGraphic(text, speaker)

            val todRaw = rawObj.optString("timeOfDay")
            val timeOfDay = runCatching { TimeOfDay.valueOf(todRaw.uppercase()) }.getOrNull()
                ?: detectTimeOfDayExtreme("$bgQuery $text", bgId, fallback = prevTimeOfDay ?: TimeOfDay.DAY)
            prevTimeOfDay = timeOfDay

            val explicitAnimals = parseStringArray(rawObj.optJSONArray("animals"))
            val animals = if (explicitAnimals.isNotEmpty()) explicitAnimals else detectAnimalsExtreme(text)

            val explicitVehicles = parseStringArray(rawObj.optJSONArray("vehicles"))
            val vehicles = if (explicitVehicles.isNotEmpty()) explicitVehicles else detectVehiclesExtreme(text)

            val explicitProps = parseStringArray(rawObj.optJSONArray("props"))
            val sceneDance = DanceStyle.fromString(rawObj.optString("danceStyle").ifBlank { rawObj.optString("dance_style") })
                ?: detectDanceStyle(text)
            val timeLabel = rawObj.optString("timeLabel").ifBlank { extractTimeLabel(text) }
            val locationLabel = rawObj.optString("locationLabel").ifBlank { rawObj.optString("location") }.ifBlank { extractLocationLabel(text, bgId) }
            val bigText = rawObj.optString("bigText").ifBlank { rawObj.optString("bigCallout") }
            val (autoBigText, autoBigCol) = extractBigCallout(text)
            val resolvedBig = bigText.ifBlank { autoBigText }
            val showBubble = rawObj.optBoolean("showSpeechBubble", true)
            val sfxList = mutableListOf<String>()
            rawObj.optJSONArray("sfx")?.let { sfxArr ->
                for (j in 0 until sfxArr.length()) {
                    sfxArr.optString(j)?.takeIf { it.isNotBlank() }?.let { sfxList.add(it) }
                }
            }
            val spStart = rawObj.optDouble("speechStartSec", -1.0).toFloat()
            val spEnd = rawObj.optDouble("speechEndSec", -1.0).toFloat()
            val templateKind = SceneTemplateKind.fromString(rawObj.optString("template"))
            val transitionKind = SceneTransition.fromString(rawObj.optString("transition"))
            val yearFrom = rawObj.optString("yearFrom").ifBlank { rawObj.optString("year_from") }
            val yearTo = rawObj.optString("yearTo").ifBlank { rawObj.optString("year_to") }
            val thoughtText = rawObj.optString("thoughtText").ifBlank { rawObj.optString("thought_text") }
            val documentTitle = rawObj.optString("documentTitle").ifBlank { rawObj.optString("document_title") }
            val documentBody = rawObj.optString("documentBody").ifBlank { rawObj.optString("document_body") }
            val endCardQuote = rawObj.optString("endCardQuote").ifBlank { rawObj.optString("end_card_quote") }
            val endCardCta = rawObj.optString("endCardCta").ifBlank { rawObj.optString("end_card_cta") }
            val splitRightBgId = rawObj.optString("splitRightBgId").ifBlank { rawObj.optString("split_right_bg") }

            parsedScenes.add(
                CartoonScene(
                    isTitleCard = rawObj.optBoolean("titleCard", false),
                    chapter = rawObj.optString("chapter"),
                    speaker = speaker,
                    text = text,
                    voiceText = voiceText,
                    emotion = emotion,
                    bgId = bgId,
                    durationSec = duration,
                    cameraShot = shot,
                    cameraMove = move,
                    cameraEffect = effect,
                    actors = actors,
                    props = explicitProps,
                    animals = animals,
                    vehicles = vehicles,
                    sticker = rawObj.optString("sticker"),
                    timeOfDay = timeOfDay,
                    motionGraphic = motionGraphic,
                    timeLabel = timeLabel,
                    locationLabel = locationLabel,
                    bigCallout = resolvedBig,
                    bigCalloutColor = autoBigCol,
                    showSpeechBubble = showBubble,
                    danceStyle = sceneDance,
                    sfxTags = sfxList,
                    speechStartSec = spStart,
                    speechEndSec = spEnd,
                    template = templateKind,
                    transition = transitionKind,
                    yearFrom = yearFrom,
                    yearTo = yearTo,
                    thoughtText = thoughtText,
                    documentTitle = documentTitle,
                    documentBody = documentBody,
                    endCardQuote = endCardQuote,
                    endCardCta = endCardCta,
                    splitRightBgId = splitRightBgId
                )
            )
        }

        require(parsedScenes.isNotEmpty()) { "No valid scenes found in JSON." }

        return ProjectDocument(
            title = title,
            mode = VideoMode.CARTOON_2D,
            aspectRatio = ratio,
            artLook = parsedArtLook,
            subtitleEnabled = defaultSubtitleEnabled,
            cartoonScenes = parsedScenes,
            voiceoverSpeed = 0.84f
        )
    }

    private fun parseMasterActors(rawObj: JSONObject, charNameMap: Map<String, String>): List<ActorSpec> {
        val actionArr = rawObj.optJSONArray("action") ?: return emptyList()
        val list = mutableListOf<ActorSpec>()
        for (i in 0 until actionArr.length()) {
            val a = actionArr.optJSONObject(i) ?: continue
            val cid = a.optString("character").ifBlank { a.optString("id") }
            val name = charNameMap[cid] ?: cid
            val rig = MotionXCatalog.findCharacterByNameOrId(name)
            val moves = a.optJSONArray("movement")
            val actStr = if (moves != null && moves.length() > 0) moves.optString(0) else a.optString("action")
            val emo = CharacterEmotion.fromString(a.optString("emotion"))
            val x = defaultActorX(i, actionArr.length())
            list.add(
                ActorSpec(
                    id = rig.id,
                    name = name.ifBlank { rig.name },
                    x = x,
                    action = CharacterAction.fromString(actStr),
                    emotion = emo,
                    facingLeft = x > 0.55f
                )
            )
        }
        return list
    }

    private fun parseMotionGraphic(
        mg: JSONObject?,
        rootPanel: JSONObject? = null,
        rootPhone: JSONObject? = null
    ): MotionGraphicCard? {
        if (rootPhone != null) {
            val lines = mutableListOf<String>()
            val msgs = rootPhone.optJSONArray("msgs") ?: rootPhone.optJSONArray("lines")
            if (msgs != null) {
                for (i in 0 until msgs.length()) {
                    val item = msgs.optJSONObject(i)?.optString("text") ?: msgs.optString(i)
                    if (!item.isNullOrBlank()) lines.add(item)
                }
            }
            return MotionGraphicCard(
                panelTitle = rootPhone.optString("title").ifBlank { rootPhone.optString("name").ifBlank { "MESSAGE" } },
                kind = MotionPanelKind.AUTO,
                isPhoneMockup = true,
                phoneBigNumber = rootPhone.optString("big"),
                phoneLines = lines
            )
        }
        val panel = mg?.optJSONObject("panel") ?: rootPanel
        if (mg == null && panel == null) return null
        val rows = mutableListOf<Triple<String, String, String>>()
        val rowsArr = panel?.optJSONArray("rows")
        if (rowsArr != null) {
            for (i in 0 until rowsArr.length()) {
                val r = rowsArr.optJSONArray(i)
                if (r != null) {
                    rows.add(Triple(r.optString(0), r.optString(1), r.optString(2)))
                } else {
                    val s = rowsArr.optString(i)
                    if (s.isNotBlank()) rows.add(Triple(s, "", ""))
                }
            }
        }
        val checklist = parseStringArray(panel?.optJSONArray("items"))
        val money = mg?.optString("money").orEmpty().ifBlank { panel?.optString("big").orEmpty() }
        val headline = mg?.optString("headline").orEmpty().ifBlank { panel?.optString("title").orEmpty() }
        val kindStr = panel?.optString("kind").orEmpty().ifBlank { mg?.optString("kind").orEmpty() }
        val kind = MotionPanelKind.entries.firstOrNull { it.id.equals(kindStr, true) } ?: MotionPanelKind.AUTO
        if (money.isBlank() && headline.isBlank() && rows.isEmpty() && checklist.isEmpty() && kind == MotionPanelKind.AUTO) return null
        return MotionGraphicCard(
            headline = headline,
            moneyBadge = money,
            panelTitle = panel?.optString("title").orEmpty(),
            rows = rows,
            checklist = checklist,
            kind = kind
        )
    }

    // -------------------------------------------------------------------------
    // 3. STORY / SCRIPT TO SCENES BUILDER
    // -------------------------------------------------------------------------

    fun buildCartoonScenesFromStory(
        title: String,
        storyText: String,
        leadCharacterId: String = "rafi",
        defaultBgId: String = "courtyard",
        cameraMove: CameraMove = CameraMove.AUTO
    ): List<CartoonScene> {
        val lines = splitSmartLines(storyText)

        val scenes = mutableListOf<CartoonScene>()
        if (title.isNotBlank()) {
            val titleBg = MotionXCatalog.detectBackgroundId(title).let { if (it == "courtyard") defaultBgId else it }
            scenes.add(
                CartoonScene(
                    isTitleCard = true,
                    speaker = "Narrator",
                    text = title.trim(),
                    voiceText = title.trim(),
                    bgId = titleBg,
                    durationSec = 2.6f,
                    cameraShot = CameraShot.WIDE,
                    cameraMove = CameraMove.ZOOM_IN,
                    timeOfDay = detectTimeOfDayExtreme(title, titleBg)
                )
            )
        }

        // Pre-scan speakers in strict order so lookahead companion pairing stays lockstepped
        val lineSpeakers = lines.map { line ->
            if (line.startsWith("##")) "" else extractSpeakerAndLine(line).first
        }

        var prevEmo: CharacterEmotion? = null
        var prevBg = defaultBgId
        var prevTimeOfDay: TimeOfDay? = detectTimeOfDayOrNull(title, defaultBgId)
        var prevSpeaker = ""
        val stageSlots = mutableMapOf<String, Float>()
        lines.forEachIndexed { idx, line ->
            if (line.startsWith("##")) {
                val ch = line.removePrefix("##").trim()
                scenes.add(
                    CartoonScene(
                        chapter = ch,
                        speaker = "Narrator",
                        text = ch,
                        voiceText = ch,
                        bgId = prevBg,
                        timeOfDay = prevTimeOfDay ?: TimeOfDay.DAY,
                        durationSec = 2.5f,
                        cameraShot = CameraShot.ESTABLISH
                    )
                )
            } else {
                val curSp = lineSpeakers[idx]
                val nextSpeaker = ((idx + 1) until lines.size)
                    .asSequence()
                    .map { lineSpeakers[it] }
                    .firstOrNull { it.isNotBlank() && !isNarratorSpeaker(it) && !it.equals(curSp, true) }
                    .orEmpty()
                val sc = buildSceneFromLine(
                    rawLine = line,
                    leadCharacterId = leadCharacterId,
                    defaultBgId = prevBg,
                    cameraMove = cameraMove,
                    prevEmotion = prevEmo,
                    prevBgId = prevBg,
                    prevTimeOfDay = prevTimeOfDay,
                    sceneIndex = idx,
                    totalScenes = lines.size,
                    prevSpeaker = prevSpeaker,
                    nextSpeaker = nextSpeaker,
                    stageSlots = stageSlots
                )
                prevEmo = sc.emotion
                prevBg = sc.bgId
                prevTimeOfDay = sc.timeOfDay
                if (!isNarratorSpeaker(sc.speaker)) prevSpeaker = sc.speaker
                scenes.add(sc)
            }
        }
        return scenes
    }

    fun convertRawTextToCartoonProject(
        title: String,
        rawText: String,
        ratio: AspectRatio = AspectRatio.RATIO_9_16
    ): ProjectDocument {
        val report = analyzeRawVoiceoverText(rawText)
        val firstLineTitle = title.trim().ifBlank {
            report.lines.firstOrNull()?.spokenText?.take(44)?.ifBlank { "Voiceover Story" } ?: "Voiceover Story"
        }
        val scenes = buildCartoonScenesFromStory(
            title = "",
            storyText = rawText,
            leadCharacterId = "rafi",
            defaultBgId = MotionXCatalog.detectBackgroundId(rawText),
            cameraMove = CameraMove.AUTO
        )
        return ProjectDocument(
            title = firstLineTitle,
            mode = VideoMode.CARTOON_2D,
            aspectRatio = ratio,
            cartoonScenes = scenes,
            voiceoverSpeed = report.recommendedSpeed
        )
    }

    internal fun assignStableActorSlots(
        castRigs: List<CharacterRig>,
        stageSlots: MutableMap<String, Float>
    ): List<Pair<CharacterRig, Float>> {
        if (castRigs.isEmpty()) return emptyList()
        if (castRigs.size == 1) {
            val solo = castRigs[0]
            val x = stageSlots[solo.id] ?: 0.5f
            stageSlots[solo.id] = x
            return listOf(solo to x)
        }
        // If all characters are completely new (fresh cast in a new setting), start clean slots
        if (stageSlots.isNotEmpty() && castRigs.none { it.id in stageSlots }) {
            stageSlots.clear()
        }
        val preferred = if (castRigs.size == 2) listOf(0.34f, 0.68f) else listOf(0.22f, 0.50f, 0.78f, 0.88f)
        // Rebalance if only 1 actor was previously centered at 0.50f and a partner now joins
        if (stageSlots.size == 1) {
            val existingEntry = stageSlots.entries.first()
            if (kotlin.math.abs(existingEntry.value - 0.50f) < 0.04f && castRigs.any { it.id == existingEntry.key }) {
                stageSlots[existingEntry.key] = 0.34f
            }
        }
        val usedByCurrent = castRigs.mapNotNull { stageSlots[it.id] }.toMutableList()
        val result = castRigs.map { rig ->
            val existing = stageSlots[rig.id]
            val assigned = if (existing != null) {
                existing
            } else {
                val free = preferred.firstOrNull { cand -> usedByCurrent.none { kotlin.math.abs(it - cand) < 0.10f } }
                    ?: preferred[usedByCurrent.size.coerceAtMost(preferred.lastIndex)]
                usedByCurrent.add(free)
                stageSlots[rig.id] = free
                free
            }
            rig to assigned
        }
        return result
    }

    private fun buildSceneFromLine(
        rawLine: String,
        leadCharacterId: String,
        defaultBgId: String,
        cameraMove: CameraMove = CameraMove.AUTO,
        prevEmotion: CharacterEmotion? = null,
        prevBgId: String = "",
        prevTimeOfDay: TimeOfDay? = null,
        sceneIndex: Int = 0,
        totalScenes: Int = 1,
        prevSpeaker: String = "",
        nextSpeaker: String = "",
        stageSlots: MutableMap<String, Float> = mutableMapOf()
    ): CartoonScene {
        var line = stripListPrefix(MotionXCatalog.normalizeMatchText(rawLine))
        var explicitPlace = ""
        val placeMatch = Regex("^\\[([^\\]]+)]\\s*(.*)$").find(line)
        if (placeMatch != null) {
            explicitPlace = placeMatch.groupValues[1]
            line = placeMatch.groupValues[2].trim()
        }

        val (speaker, dialogue) = extractSpeakerAndLine(line)

        val emotion = detectEmotionExtreme(dialogue, speaker, prevEmotion, sceneIndex, totalScenes)
        val action = detectActionExtreme(dialogue, emotion)
        val bgId = if (explicitPlace.isNotBlank()) {
            MotionXCatalog.detectBackgroundIdOrNull(explicitPlace)
                ?: MotionXCatalog.detectBackgroundIdOrNull(dialogue)
                ?: defaultBgId
        } else {
            MotionXCatalog.detectBackgroundIdOrNull(dialogue)
                ?: prevBgId.ifBlank { defaultBgId }
        }

        val mentioned = MotionXCatalog.findAllCharactersInText(dialogue, limit = 3, allowRoleWords = false)
        val leadRig = if (isNarratorSpeaker(speaker)) {
            mentioned.firstOrNull() ?: MotionXCatalog.findCharacterByNameOrId(leadCharacterId)
        } else {
            MotionXCatalog.findCharacterByNameOrId(speaker)
        }

        val castRigs = mutableListOf(leadRig)
        for (m in mentioned) {
            if (castRigs.none { it.id == m.id } && castRigs.size < 3) {
                castRigs.add(m)
            }
        }
        if (!isNarratorSpeaker(speaker) && castRigs.size < 2) {
            val partnerName = when {
                prevSpeaker.isNotBlank() && !prevSpeaker.equals(speaker, true) -> prevSpeaker
                nextSpeaker.isNotBlank() && !nextSpeaker.equals(speaker, true) -> nextSpeaker
                else -> ""
            }
            val companion = if (partnerName.isNotBlank()) {
                MotionXCatalog.findCharacterByNameOrId(partnerName)
            } else {
                MotionXCatalog.characters.firstOrNull { it.id != leadRig.id } ?: MotionXCatalog.characters[1]
            }
            if (castRigs.none { it.id == companion.id }) castRigs.add(companion)
        }

        val positioned = assignStableActorSlots(castRigs, stageSlots)
        val leadX = positioned.firstOrNull { it.first.id == leadRig.id }?.second ?: 0.5f
        val partnerX = positioned.firstOrNull { it.first.id != leadRig.id }?.second

        val danceStyle = detectDanceStyle(dialogue)
        val sharedLocomotion = action == CharacterAction.RUN || action == CharacterAction.WALK
        val travelFacingLeft = false
        val actors = positioned.map { (rig, x) ->
            val isLead = rig.id == leadRig.id
            val act = when {
                action == CharacterAction.DANCE || action == CharacterAction.FIGHT ||
                    action == CharacterAction.CLAP || action == CharacterAction.RUN ||
                    action == CharacterAction.WALK -> action
                isLead && !isNarratorSpeaker(speaker) -> {
                    if (action in setOf(CharacterAction.IDLE, CharacterAction.THINK)) CharacterAction.TALK else action
                }
                isLead -> action
                else -> CharacterAction.IDLE
            }
            val facingLeft = when {
                sharedLocomotion -> travelFacingLeft
                isLead && partnerX != null -> x > partnerX
                !isLead -> x > leadX
                else -> x > 0.55f
            }
            ActorSpec(
                id = rig.id,
                name = if (isLead && !isNarratorSpeaker(speaker)) speaker else rig.name,
                x = x,
                action = act,
                emotion = if (isLead) emotion else CharacterEmotion.NORMAL,
                facingLeft = facingLeft,
                danceStyle = danceStyle
            )
        }.sortedBy { it.x }

        val (autoShot, autoMove) = detectCameraExtreme(dialogue, emotion, actors.size, bgId != prevBgId)
        val resolvedMove = if (cameraMove == CameraMove.AUTO) autoMove else cameraMove
        val (bigTxt, bigCol) = extractBigCallout(dialogue)

        return CartoonScene(
            speaker = speaker,
            text = dialogue,
            voiceText = addSlowerNaturalPauses(dialogue, emotion),
            emotion = emotion,
            bgId = bgId,
            durationSec = estimateDurationExtreme(dialogue, emotion),
            cameraShot = autoShot,
            cameraMove = resolvedMove,
            actors = actors,
            animals = detectAnimalsExtreme(dialogue),
            vehicles = detectVehiclesExtreme(dialogue),
            timeOfDay = detectTimeOfDayExtreme("$explicitPlace $dialogue", bgId, fallback = prevTimeOfDay ?: TimeOfDay.DAY),
            motionGraphic = autoDetectMotionGraphic(dialogue, speaker),
            timeLabel = extractTimeLabel(dialogue),
            locationLabel = extractLocationLabel(explicitPlace.ifBlank { dialogue }, bgId),
            bigCallout = bigTxt,
            bigCalloutColor = bigCol,
            danceStyle = danceStyle
        )
    }

    fun detectGenreExtreme(topic: String): StoryGenre {
        val raw = topic.trim()
        val s = raw.lowercase()
        return when {
            "ভূত" in raw || "রাত" in raw || "ভয়" in raw || "ভয়" in raw || "অন্ধকার" in raw ||
                "ghost" in s || "midnight" in s || "horror" in s || "scary" in s || "mystery" in s -> StoryGenre.HORROR
            "টাকা" in raw || "ব্যবসা" in raw || "দোকান" in raw || "খাতা" in raw || "সঞ্চয়" in raw || "সঞ্চয়" in raw || "হিসাব" in raw ||
                "money" in s || "ledger" in s || "business" in s || "finance" in s || "shop" in s -> StoryGenre.FINANCE
            "বিজ্ঞান" in raw || "ল্যাব" in raw || "প্রযুক্তি" in raw || "আবিষ্কার" in raw ||
                "science" in s || "lab" in s || "experiment" in s || "tech" in s -> StoryGenre.SCIENCE
            "স্বাস্থ্য" in raw || "ডাক্তার" in raw || "হাসপাতাল" in raw || "অসুস্থ" in raw ||
                "health" in s || "doctor" in s || "hospital" in s -> StoryGenre.HEALTH
            "হাসি" in raw || "মজা" in raw || "কমেডি" in raw || "পোকা" in raw ||
                "comedy" in s || "funny" in s || "laugh" in s || "joke" in s -> StoryGenre.COMEDY
            "পড়া" in raw || "পড়া" in raw || "স্কুল" in raw || "শিক্ষা" in raw ||
                "study" in s || "school" in s || "learn" in s || "education" in s -> StoryGenre.EDUCATION
            else -> StoryGenre.LIFE
        }
    }

    fun generateGenreStoryScript(topic: String, genre: StoryGenre, addTwist: Boolean = true): String {
        val t = topic.trim().ifBlank { "A New Beginning" }
        val resolvedGenre = if (genre == StoryGenre.AUTO) detectGenreExtreme(t) else genre
        val lang = detectLanguage(t)

        if (lang == DetectedLanguage.BANGLA || lang == DetectedLanguage.BANGLISH || lang == DetectedLanguage.MIXED) {
            return generateBanglaStoryScript(t, resolvedGenre, addTwist)
        }

        val lines = when (resolvedGenre) {
            StoryGenre.COMEDY -> listOf(
                "[living_room] Sumon: Listen everyone! Today I am going to master $t in five minutes!",
                "[living_room] Mina: Are you sure, Sumon? Last time you tripped over your own backpack!",
                "[kitchen] Sumon: Watch and learn—wait, why is the teapot whistling like a train?",
                "[kitchen] Mina: Ha ha! You turned the sugar jar upside down again!",
                "[courtyard] Narrator: In the end, both friends laughed until sunset, proving humor beats perfection."
            )
            StoryGenre.HORROR -> listOf(
                "[night_road] Narrator: Midnight settled quietly over the lane of $t.",
                "[night_road] Sumon: Wait... did you hear footsteps behind the old gate?",
                "[forest] Rafi: Stay close and shine the lantern toward the banyan tree.",
                if (addTwist) "[forest] Rafi: Look! It isn't a ghost at all—it's a lost puppy hiding from the storm!"
                else "[forest] Narrator: Shadows danced in the wind until the morning sun returned.",
                "[courtyard] Narrator: Courage turns every midnight fear into a calm sunrise."
            )
            StoryGenre.FINANCE -> listOf(
                "[shop] Tariq: Starting $t with tiny savings felt impossible at first.",
                "[shop] Mina: Write down every coin earned and every expense cleanly.",
                "[market] Tariq: Look at the ledger—our honest pricing brought double the regulars!",
                "[office] Narrator: Consistency and clear math turned a small dream into lasting stability."
            )
            StoryGenre.SCIENCE -> listOf(
                "[lab] Dr. Nova: Have you ever wondered how $t actually works?",
                "[classroom] Leo: Every failure in our test gave us one sharper clue.",
                "[lab] Dr. Nova: Look at the meter! The experiment finally succeeded!",
                "[school] Narrator: Curiosity paired with patience unlocks tomorrow's breakthroughs."
            )
            StoryGenre.HEALTH -> listOf(
                "[home] Mom: You look exhausted—have you rested since morning?",
                "[hospital] Dr. Karim: Small daily habits protect your health far better than rushed cures.",
                "[courtyard] Rafi: Fresh air, proper sleep, and calm meals changed everything.",
                "[home] Narrator: Taking care of today builds strength for every tomorrow."
            )
            else -> listOf(
                "[village] Narrator: Everyone in town whispered about $t as evening settled in.",
                "[courtyard] Rafi: No matter how heavy the road feels, I won't give up now.",
                "[veranda] Mom: Remember, quiet patience carries you farther than loud shortcuts.",
                if (addTwist) "[market] Mina: Wait—the stranger you helped last winter just returned to fund our whole project!"
                else "[courtyard] Narrator: Step by step, hard work turned quiet hope into reality.",
                "[courtyard] Narrator: When kindness leads the way, nothing good is ever wasted."
            )
        }
        return lines.joinToString("\n")
    }

    private fun generateBanglaStoryScript(topic: String, genre: StoryGenre, addTwist: Boolean): String {
        val lines = when (genre) {
            StoryGenre.COMEDY -> listOf(
                "[living_room] সুমন: শোনো সবাই, আজ আমি পাঁচ মিনিটেই $topic শিখে ফেলব!",
                "[living_room] মিনা: সত্যি বলছ সুমন? আগের বার তো নিজের ব্যাগেই হোঁচট খেয়েছিলে!",
                "[kitchen] সুমন: আরে দেখো—এ কী, চায়ের কেতলি ট্রেনের মতো বাঁশি বাজাচ্ছে কেন?",
                "[kitchen] মিনা: হা হা! তুমি তো লবণের জায়গায় চিনি ঢেলে দিয়েছ!",
                "[courtyard] বর্ণনা: দিনশেষে দুই বন্ধুর প্রাণখোলা হাসিতে পুরো উঠান ভরে উঠল।"
            )
            StoryGenre.HORROR -> listOf(
                "[bamboo] বর্ণনা: গভীর রাতে $topic ঘিরে নেমে এল নিস্তব্ধ অন্ধকার।",
                "[bamboo] সুমন: এই রফি, শুনতে পাচ্ছ... বাঁশবাগানের পেছনে কার যেন পায়ের শব্দ!",
                "[bamboo] রফি: ভয় পেও না, লণ্ঠনটা উঁচু করে ধরো তো।",
                if (addTwist) "[bamboo] রফি: আরে দেখো! এটা কোনো ভূত নয়, বৃষ্টিতে ভেজা একটা ছোট্ট কুকুরছানা!"
                else "[bamboo] বর্ণনা: বাতাসের শব্দ থেমে গেল, আর ধীরে ধীরে ভোরের আলো ফুটে উঠল।",
                "[courtyard] বর্ণনা: সাহস আর সত্যের আলো সব অন্ধকার ভয় দূর করে দেয়।"
            )
            StoryGenre.FINANCE -> listOf(
                "[shop] তারেক: অল্প পুঁজিতে $topic শুরু করাটা প্রথমে অসম্ভব মনে হয়েছিল।",
                "[shop] মিনা: প্রতিদিন আয় আর খরচের প্রতিটি টাকা খাতায় পরিষ্কার লিখে রাখো।",
                "[market] তারেক: দারুণ! আমাদের সততা দেখে আজ দোকানে দ্বিগুণ ক্রেতা এসেছে!",
                "[office] বর্ণনা: সৎ হিসাব আর ধৈর্যই ছোট স্বপ্নকে বড় সাফল্যে পরিণত করে।"
            )
            StoryGenre.SCIENCE -> listOf(
                "[lab] বিজ্ঞানী: কখনো ভেবে দেখেছ, $topic কীভাবে কাজ করে?",
                "[classroom] ছাত্র: প্রতিটি ভুল পরীক্ষা আমাদের নতুন করে শেখার পথ দেখিয়েছে।",
                "[lab] বিজ্ঞানী: অবশেষে আমাদের পরীক্ষা সফল হয়েছে, মিটারে আলো জ্বলে উঠেছে!",
                "[school] বর্ণনা: কৌতূহল আর পরিশ্রম মিলেই তৈরি হয় নতুন ভবিষ্যৎ।"
            )
            StoryGenre.HEALTH -> listOf(
                "[home] মা: সকাল থেকে কিছুই খাওনি, শরীরটা এত ক্লান্ত লাগছে কেন?",
                "[hospital] ডাক্তার: প্রতিদিন নিয়ম মেনে চলা আর বিশ্রামই সুস্থ থাকার সবচেয়ে বড় উপায়।",
                "[courtyard] রফি: সময়মতো ঘুম আর পরিষ্কার খাবার আমার জীবনটাই বদলে দিয়েছে।",
                "[home] বর্ণনা: নিজের শরীরের যত্ন নেওয়াই প্রতিটি দিনের সবচেয়ে বড় সঞ্চয়।"
            )
            else -> listOf(
                "[village] বর্ণনা: সন্ধ্যা নামতেই পুরো গ্রামে $topic নিয়ে নানা কথা শুরু হলো।",
                "[courtyard] রফি: পথ যতই কঠিন হোক, আমি কিছুতেই হাল ছাড়ব না।",
                "[veranda] মা: মনে রেখো খোকা, নীরব ধৈর্য আর দোয়া মানুষকে অনেক দূর নিয়ে যায়।",
                if (addTwist) "[market] মিনা: জানো রফি! সেদিন যাকে সাহায্য করেছিলে, তিনিই আজ আমাদের পুরো স্বপ্ন সত্যি করে দিলেন!"
                else "[courtyard] বর্ণনা: ধীরে ধীরে কঠিন পরিশ্রম আর মমতায় সব কষ্ট দূর হলো।",
                "[courtyard] বর্ণনা: মানুষের ভালোবাসা আর সততা কখনো বৃথা যায় না।"
            )
        }
        return lines.joinToString("\n")
    }

    // -------------------------------------------------------------------------
    // 4. TEXT MOTION DSL PARSER
    // -------------------------------------------------------------------------

    fun parseTextMotionScript(script: String, defaultDur: Float = 3.6f): List<TextMotionScene> {
        val out = mutableListOf<TextMotionScene>()
        for (rawLine in script.split('\n')) {
            val line = rawLine.trim()
            if (line.isBlank()) continue

            val parts = line.split('|').map { it.trim() }
            val head = parts.getOrElse(0) { "" }
            val p1 = parts.getOrElse(1) { "" }
            val p2 = parts.getOrElse(2) { "" }

            val scene = when {
                head.startsWith("!") -> {
                    val title = head.removePrefix("!").trim()
                    TextMotionScene(
                        type = TextMotionBlockType.PROBLEM,
                        title = title,
                        highlight = p1,
                        subtitle = "$title ${if (p1.isNotBlank()) "— $p1" else ""}".trim(),
                        emotion = CharacterEmotion.WORRIED,
                        durationSec = defaultDur
                    )
                }
                head.startsWith("+") -> {
                    val title = head.removePrefix("+").trim()
                    TextMotionScene(
                        type = TextMotionBlockType.SOLUTION,
                        title = title,
                        highlight = p1,
                        subtitle = "$title ${if (p1.isNotBlank()) "— $p1" else ""}".trim(),
                        emotion = CharacterEmotion.HAPPY,
                        durationSec = defaultDur
                    )
                }
                head.startsWith("book:", true) -> TextMotionScene(
                    type = TextMotionBlockType.BOOK,
                    title = head.substringAfter(':').trim(),
                    highlight = p1,
                    subtitle = head.substringAfter(':').trim(),
                    emotion = CharacterEmotion.NORMAL,
                    durationSec = defaultDur
                )
                head.startsWith("grid:", true) -> TextMotionScene(
                    type = TextMotionBlockType.GRID,
                    title = head.substringAfter(':').trim(),
                    items = p1.split(',').map { it.trim() }.filter { it.isNotBlank() },
                    subtitle = "${head.substringAfter(':').trim()}: $p1",
                    emotion = CharacterEmotion.NORMAL,
                    durationSec = defaultDur + 0.4f
                )
                head.startsWith("list:", true) -> TextMotionScene(
                    type = TextMotionBlockType.LIST,
                    title = head.substringAfter(':').trim(),
                    items = p1.split(',').map { it.trim() }.filter { it.isNotBlank() },
                    subtitle = "${head.substringAfter(':').trim()}: $p1",
                    emotion = CharacterEmotion.NORMAL,
                    durationSec = defaultDur + 0.4f
                )
                head.startsWith("steps:", true) -> TextMotionScene(
                    type = TextMotionBlockType.STEPS,
                    title = head.substringAfter(':').trim(),
                    items = p1.split(',').map { it.trim() }.filter { it.isNotBlank() },
                    subtitle = "${head.substringAfter(':').trim()}: $p1",
                    emotion = CharacterEmotion.NORMAL,
                    durationSec = defaultDur + 0.4f
                )
                head.startsWith("toggle:", true) -> TextMotionScene(
                    type = TextMotionBlockType.TOGGLE,
                    title = head.substringAfter(':').trim(),
                    subtitle = head.substringAfter(':').trim().replace("/", "versus"),
                    emotion = CharacterEmotion.EXCITED,
                    durationSec = defaultDur
                )
                head.startsWith("cta:", true) -> TextMotionScene(
                    type = TextMotionBlockType.CTA,
                    title = head.substringAfter(':').trim(),
                    highlight = p1.ifBlank { "START" },
                    subtitle = head.substringAfter(':').trim(),
                    emotion = CharacterEmotion.EXCITED,
                    durationSec = defaultDur
                )
                head.startsWith("yhook:", true) -> TextMotionScene(
                    type = TextMotionBlockType.YELLOW_BOX,
                    title = head.substringAfter(':').trim(),
                    highlight = p1,
                    subtitle = head.substringAfter(':').trim(),
                    emotion = CharacterEmotion.SURPRISE,
                    durationSec = defaultDur
                )
                head.startsWith("stats:", true) -> TextMotionScene(
                    type = TextMotionBlockType.STATS,
                    title = head.substringAfter(':').trim(),
                    highlight = p1,
                    items = p2.split(',').map { it.trim() }.filter { it.isNotBlank() },
                    subtitle = "${head.substringAfter(':').trim()}. $p2",
                    emotion = CharacterEmotion.HAPPY,
                    durationSec = defaultDur + 0.4f
                )
                head.startsWith("question:", true) -> TextMotionScene(
                    type = TextMotionBlockType.QUESTION,
                    title = head.substringAfter(':').trim(),
                    highlight = p1,
                    subtitle = head.substringAfter(':').trim(),
                    emotion = CharacterEmotion.SURPRISE,
                    durationSec = defaultDur
                )
                head.startsWith("bars:", true) -> TextMotionScene(
                    type = TextMotionBlockType.BARS,
                    title = head.substringAfter(':').trim(),
                    items = p1.split(',').map { it.trim() }.filter { it.isNotBlank() },
                    subtitle = "${head.substringAfter(':').trim()}. $p1",
                    emotion = CharacterEmotion.NORMAL,
                    durationSec = defaultDur + 0.4f
                )
                head.startsWith("stick:", true) -> TextMotionScene(
                    type = TextMotionBlockType.STICK,
                    title = head.substringAfter(':').trim(),
                    highlight = p1,
                    subtitle = head.substringAfter(':').trim(),
                    emotion = CharacterEmotion.EMOTIONAL,
                    durationSec = defaultDur + 0.5f
                )
                else -> {
                    val labelMatch = Regex("^\\[([^\\]]+)]\\s*(.*)$").find(head)
                    val label = labelMatch?.groupValues?.get(1).orEmpty()
                    val title = labelMatch?.groupValues?.get(2)?.trim() ?: head
                    TextMotionScene(
                        type = TextMotionBlockType.HOOK,
                        label = label,
                        title = title,
                        highlight = p1,
                        subtitle = title,
                        emotion = detectEmotionExtreme(title),
                        durationSec = defaultDur
                    )
                }
            }
            out.add(scene)
        }
        return out
    }

    // -------------------------------------------------------------------------
    // 5. AI PROMPT BUILDER (Auto-Detects English or Bangla for Claude / ChatGPT / Gemini)
    // -------------------------------------------------------------------------

    data class DurationPlan(
        val totalSeconds: Int,
        val sceneCountMin: Int,
        val sceneCountMax: Int,
        val avgSceneSec: Float,
        val approxWords: Int,
        val label: String
    )

    fun computeDurationPlan(durationMinutes: Float, mode: VideoMode): DurationPlan {
        val totalSec = (durationMinutes.coerceIn(0.5f, 15f) * 60f).roundToInt()
        val avgSec = if (mode == VideoMode.CARTOON_2D) 4.4f else 3.8f
        val idealScenes = (totalSec / avgSec).roundToInt().coerceIn(6, 210)
        val minScenes = (idealScenes - maxOf(1, (idealScenes * 0.08f).roundToInt())).coerceAtLeast(5)
        val maxScenes = (idealScenes + maxOf(1, (idealScenes * 0.08f).roundToInt())).coerceAtMost(215)
        val words = ((totalSec / 60f) * if (mode == VideoMode.CARTOON_2D) 115f else 125f).roundToInt()
        val lbl = if (totalSec < 60) "${totalSec} sec" else if (totalSec % 60 == 0) "${totalSec / 60} min" else String.format("%.1f min", durationMinutes)
        return DurationPlan(totalSec, minScenes, maxScenes, avgSec, words, lbl)
    }

    fun buildCartoonAiPrompt(
        topic: String,
        ratio: AspectRatio,
        fullDetails: Boolean = false,
        languageMode: String = "Auto",
        durationMinutes: Float = 1.0f
    ): String {
        val cleanTopic = topic.trim().ifBlank { "Choose an inspiring human story with an emotional twist" }
        val useBangla = languageMode.equals("Bangla", true) ||
            (languageMode.equals("Auto", true) && detectLanguage(cleanTopic) != DetectedLanguage.ENGLISH)
        val plan = computeDurationPlan(durationMinutes, VideoMode.CARTOON_2D)
        val charList = MotionXCatalog.characters.joinToString(", ") { "${it.id}(${it.name})" }
        val bgList = MotionXCatalog.backgrounds.joinToString(", ") { it.id }
        val actionList = CharacterAction.entries.joinToString(", ") { it.id }
        val emotionList = CharacterEmotion.entries.joinToString(", ") { it.id }

        return buildString {
            appendLine("You are a senior 2D animation director and story writer creating a complete video project JSON for MotionX Studio.")
            appendLine()
            appendLine("## STRICT OUTPUT FORMAT")
            appendLine("- Return your final JSON **ONLY inside a single fenced Markdown code block** starting with ```json and ending with ```.")
            appendLine("- Ensure 100% valid, parseable JSON (double quotes, no trailing commas, no comments inside JSON).")
            appendLine("- Do NOT add explanation text inside the code block.")
            appendLine()
            appendLine("## VIDEO SPECIFICATIONS")
            appendLine("- Topic: $cleanTopic")
            appendLine("- Aspect Ratio: \"${ratio.label}\"")
            appendLine("- Target Video Duration: **${plan.label} (${plan.totalSeconds} seconds total)**")
            appendLine("- Required Scene Count: **${plan.sceneCountMin} to ${plan.sceneCountMax} scenes** (average ~${String.format("%.1f", plan.avgSceneSec)}s per scene so the sum of all scene `duration` values equals ~${plan.totalSeconds}s!)")
            appendLine("- Target Spoken Word Budget: ~${plan.approxWords} words total")
            appendLine("- Spoken Script Language: ${if (useBangla) "Natural Bangla (Bengali Unicode script) for title, speaker names, text, and voiceText; keep JSON keys/IDs in English" else "Natural English"}")
            appendLine()
            appendLine("## STORY PACING & VOICEOVER RULES")
            appendLine("- Structure cleanly across the full ${plan.label}: Hook (0–10%) → Setup (10–30%) → Rising Conflict (30–65%) → Emotional Twist / Climax (65–85%) → Warm Resolution (85–100%).")
            appendLine("- Keep `voiceText` pure, emotional, and slower-paced with gentle '...' pauses for natural breathing — NO stage directions or `[brackets]` inside `voiceText`.")
            appendLine("- Keep character stage positions (`x` between 0.25 and 0.75) consistent across dialogue turns so speakers don't swap Left↔Right randomly.")
            appendLine("- Match `bg` accurately to the place mentioned in each scene and keep continuity until the location changes.")
            appendLine()
            appendLine("## ALLOWED IDs")
            appendLine("- Character IDs: $charList")
            appendLine("- Background IDs: $bgList")
            appendLine("- Actions: $actionList")
            appendLine("- Emotions: $emotionList")
            if (fullDetails) {
                appendLine("- Camera shots: es, ws, fs, ms, cu")
                appendLine("- Camera movements: auto, zoomIn, zoomOut, pan, tracking, still")
                appendLine("- Camera effects: none, dof, vignette, warm, sepia")
            }
            appendLine()
            appendLine("## MARKDOWN JSON SCHEMA EXAMPLE")
            appendLine("```json")
            appendLine("""
            {
              "title": "${if (useBangla) "সততার খাতা" else "The Honest Ledger"}",
              "aspect_ratio": "${ratio.label}",
              "targetDurationSec": ${plan.totalSeconds},
              "characters": [{"id": "rafi", "name": "${if (useBangla) "রফি" else "Rafi"}"}, {"id": "mina", "name": "${if (useBangla) "মিনা" else "Mina"}"}],
              "scenes": [
                {
                  "speaker": "${if (useBangla) "রফি" else "Rafi"}",
                  "text": "${if (useBangla) "আজ আমরা প্রতিটি হিসাব পরিষ্কারভাবে মিলিয়েছি।" else "Today we finally balanced every single ledger page."}",
                  "voiceText": "${if (useBangla) "আজ... আমরা প্রতিটি হিসাব পরিষ্কারভাবে মিলিয়েছি।" else "Today... we finally balanced every single ledger page."}",
                  "emotion": "emotional",
                  "bg": "shop",
                  "duration": 4.8,
                  "actors": [
                    {"id": "rafi", "action": "talk", "emotion": "emotional", "x": 0.34},
                    {"id": "mina", "action": "idle", "emotion": "happy", "x": 0.68}
                  ],
                  "camera": {"shot": "ms", "movement": "zoomIn", "effect": "warm"}
                }
              ]
            }
            """.trimIndent())
            appendLine("```")
        }
    }

    /**
     * Generates a ready-to-paste AI JSON prompt following the Bangla Rural Story Cartoon skill spec:
     * flat cel palette, 16:9 composition, dialogue speech bubbles (no bottom captions), 12 scene templates,
     * calm camera push-in, and cross-dissolve / dip-to-black transitions.
     */
    fun buildBanglaRuralPrompt(
        topic: String,
        durationMinutes: Float = 1.5f
    ): String {
        val cleanTopic = topic.trim().ifBlank { "একটি গ্রামের পুরোনো জমির দলিল ও ভাই-বোনের ভালোবাসা" }
        val plan = computeDurationPlan(durationMinutes, VideoMode.CARTOON_2D)
        val templates = SceneTemplateKind.entries.joinToString(", ") { it.id }
        val transitions = SceneTransition.entries.joinToString(", ") { it.id }
        return buildString {
            appendLine("You are a Bangla Rural Story 2D Animation Director creating a MotionX Studio JSON video.")
            appendLine()
            appendLine("## STRICT OUTPUT FORMAT")
            appendLine("- Output ONLY a single fenced ```json code block. Double quotes, no trailing commas, no comments.")
            appendLine("- Keep `" + "artLook" + "`: \"bangla_folk\", `" + "aspect_ratio" + "`: \"16:9\", `" + "subtitleEnabled" + "`: false (speech bubbles, documents & year counters carry text).")
            appendLine()
            appendLine("## STORY BRIEF")
            appendLine("- Topic: $cleanTopic")
            appendLine("- Target Duration: ${plan.label} (${plan.totalSeconds}s total, ${plan.sceneCountMin}–${plan.sceneCountMax} scenes)")
            appendLine("- Language: Natural emotional Bangla (Unicode) for title, chapter, speaker dialogue, document text, and end-card quote. Keep JSON keys/IDs in English.")
            appendLine("- Pacing Arc: Cold Open Courtyard (Day) → Family Tension (Sunset Two-Shot) → Storm / Interior Lamp Conflict → Kinetic Year Jump (`year_counter`) → Stamp Deed Proof (`document_closeup`) → River Ghat Resolution → Starry Navy Outro (`end_card`).")
            appendLine()
            appendLine("## ALLOWED IDs")
            appendLine("- Cast IDs: rafiq (Rafiq), sister_rupa (Rupa), elder_man (Abdul Chacha), child_boy (Babul), mother (Mom), father (Dad), rafi (Rafi), mina (Mina)")
            appendLine("- Backgrounds: courtyard, river_ghat, home, interior_blue, tea_stall, wood_desk, stage")
            appendLine("- Templates: $templates")
            appendLine("- Transitions: $transitions")
            appendLine("- Props: kalash, lantern, trunk, boat, mat, table, bag, bed, envelope, flood")
            appendLine("- Emotions: normal, happy, sad, emotional, worried, angry, surprise, fear, excited")
            appendLine("- Actions: idle, walk, run, talk, wave, point, cry, sit, carry, pray, think")
            appendLine()
            appendLine("## JSON EXAMPLE")
            appendLine("```json")
            appendLine("""
            {
              "title": "ভাঙা বাড়ির চিঠি",
              "artLook": "bangla_folk",
              "aspect_ratio": "16:9",
              "subtitleEnabled": false,
              "scenes": [
                {
                  "chapter": "পর্ব ১",
                  "speaker": "Rafiq",
                  "text": "চার বছর পর আজ আবার এই পুরোনো উঠানে পা রাখলাম।",
                  "voiceText": "চার বছর পর... আজ আবার এই পুরোনো উঠানে পা রাখলাম।",
                  "emotion": "emotional",
                  "bg": "courtyard",
                  "timeOfDay": "DAY",
                  "template": "courtyard",
                  "transition": "cross_dissolve",
                  "duration": 4.6,
                  "props": ["kalash", "trunk"],
                  "actors": [
                    {"id": "rafiq", "action": "walk", "emotion": "emotional", "x": 0.34},
                    {"id": "child_boy", "action": "wave", "emotion": "happy", "x": 0.68}
                  ]
                },
                {
                  "chapter": "পর্ব ২",
                  "speaker": "Narrator",
                  "text": "বদলে গেছে চারটি বছর।",
                  "bg": "river_ghat",
                  "timeOfDay": "NIGHT",
                  "template": "year_counter",
                  "transition": "dip_to_black",
                  "yearFrom": "2021",
                  "yearTo": "2025",
                  "duration": 3.8
                },
                {
                  "chapter": "পর্ব ২",
                  "speaker": "Narrator",
                  "text": "বাবার দলিল",
                  "bg": "wood_desk",
                  "template": "document_closeup",
                  "transition": "hard_cut",
                  "documentTitle": "জমির দলিল",
                  "documentBody": "এই ভিটেমাটি রফিক ও রূপার যৌথ নামে সংরক্ষিত থাকিবে।",
                  "duration": 4.8
                },
                {
                  "speaker": "Narrator",
                  "text": "সম্পর্ক ভেঙে গেলেও ভালোবাসার স্মৃতি কখনো মরে না।",
                  "template": "end_card",
                  "transition": "dip_to_black",
                  "endCardCta": "এই গল্পটি আপনার কেমন লাগলো?",
                  "endCardQuote": "সম্পর্ক ভেঙে গেলেও ভালোবাসার স্মৃতি কখনো মরে না।",
                  "duration": 5.0
                }
              ]
            }
            """.trimIndent())
            appendLine("```")
        }
    }

    fun buildTextMotionAiPrompt(
        topic: String,
        theme: TextMotionTheme?,
        ratio: AspectRatio,
        languageMode: String = "Auto",
        durationMinutes: Float = 1.0f
    ): String {
        val cleanTopic = topic.trim().ifBlank { "Choose a high-retention app promo, educational breakdown, or motivational kinetic video topic" }
        val useBangla = languageMode.equals("Bangla", true) ||
            (languageMode.equals("Auto", true) && detectLanguage(cleanTopic) != DetectedLanguage.ENGLISH)
        val chosenTheme = theme ?: TextMotionTheme.BLACK_YELLOW
        val plan = computeDurationPlan(durationMinutes, VideoMode.TEXT_MOTION)

        return buildString {
            appendLine("You are an elite Apple-Keynote / After-Effects level Kinetic Motion Graphics Director creating a complete Text Motion video JSON for MotionX Studio.")
            appendLine()
            appendLine("## STEP 1 — SMART SCREENSHOT CHECK (MANDATORY BEFORE WRITING JSON)")
            appendLine("Check whether the topic involves an **app, mobile/web UI, software, SaaS product, website, dashboard, or step-by-step app tutorial**.")
            appendLine("- **IF screenshots would make the motion video much more accurate and screenshots have NOT been uploaded yet:** DO NOT generate the JSON yet! First reply politely in natural **Bangla** asking the user for screenshots, like:")
            appendLine("  > \"ভাই, এই অ্যাপ/ওয়েবসাইটের একদম প্রফেশনাল ও অ্যাকুরেট মোশন ভিডিও বানানোর জন্য দয়া করে কয়েকটি স্ক্রিনশট দিন (যেমন: হোম স্ক্রিন, মেইন ফিচার পেজ, এবং রেজাল্ট/প্রোফাইল স্ক্রিন)। স্ক্রিনশট দিলেই আমি আসল ফিচার, নাম, কালার ও ফ্লো দেখে পুরো Kinetic Motion JSON বানিয়ে দেব!\"")
            appendLine("- **Once the user uploads screenshots** (or if the topic is a general motivational/educational topic that does NOT need screenshots): analyze every visible feature, label, stat, and workflow from the screenshots and proceed immediately to Step 2!")
            appendLine()
            appendLine("## STEP 2 — STRICT MARKDOWN JSON OUTPUT")
            appendLine("- Output the complete JSON **ONLY inside a single fenced Markdown code block** (` ```json ... ``` `).")
            appendLine("- 100% valid, copy-paste ready JSON — double quotes, no trailing commas, no comments inside the JSON block.")
            appendLine()
            appendLine("## VIDEO SPECIFICATIONS")
            appendLine("- Topic: $cleanTopic")
            appendLine("- Theme: \"${chosenTheme.id}\" (${chosenTheme.description})")
            appendLine("- Aspect Ratio: \"${ratio.label}\"")
            appendLine("- Target Video Duration: **${plan.label} (${plan.totalSeconds} seconds total)**")
            appendLine("- Required Scene Count: **${plan.sceneCountMin} to ${plan.sceneCountMax} scenes** (mix block types rapidly every ~${String.format("%.1f", plan.avgSceneSec)}s so the sum of all `duration` values equals ~${plan.totalSeconds}s!)")
            appendLine("- Target Spoken Word Budget: ~${plan.approxWords} words total")
            appendLine("- Language: ${if (useBangla) "Natural Bangla (Bengali Unicode) for title, label, highlight, items, and subtitle; keep JSON keys/types/theme in English" else "Punchy modern English"}")
            appendLine()
            appendLine("## PRO KINETIC DESIGN RULES")
            appendLine("- **Strong Hook first (0–3s)**: bold curiosity gap or pain-point `hook`/`yhook` scene.")
            appendLine("- **High visual variety**: NEVER repeat the same block `type` back-to-back! Rotate dynamically through: `hook`, `yhook`, `problem`, `solution`, `stats`, `bars`, `list`, `steps`, `grid`, `book`, `toggle`, `question`, `stick`, `cta`.")
            appendLine("- **Crisp short on-screen titles**: max 4–7 words per `title` so kinetic typography punches cleanly with zero clutter; put the key emotional/metric word in `highlight`.")
            appendLine("- **Rich synced narration**: write smooth, natural `subtitle` / `voiceText` (matching spoken duration of each scene) so voiceover & CC captions hit every beat perfectly!")
            appendLine("- For `stats` and `bars`, use real punchy numbers (e.g. \"98%\", \"10x\", \"Speed 94\", \"Quality 98\"). For `toggle`, use `\"Old Way / New Way\"` format.")
            appendLine()
            appendLine("## ALLOWED SCENE TYPES")
            appendLine("hook, yhook, problem, solution, stats, bars, list, steps, grid, book, toggle, question, stick, cta")
            appendLine()
            appendLine("## MARKDOWN JSON SCHEMA EXAMPLE")
            appendLine("```json")
            appendLine("""
            {
              "title": "${if (useBangla) "প্রো মোশন ভিডিও" else "Pro Kinetic Promo"}",
              "theme": "${chosenTheme.id}",
              "ratio": "${ratio.label}",
              "targetDurationSec": ${plan.totalSeconds},
              "sceneDuration": ${chosenTheme.defaultSceneSec},
              "scenes": [
                {"type": "hook", "label": "NEW LAUNCH", "title": "${if (useBangla) "এক ক্লিকেই প্রো ভিডিও!" else "Pro videos in one tap!"}", "highlight": "${if (useBangla) "এক ক্লিকেই" else "one tap"}", "subtitle": "${if (useBangla) "এখন আর ঘণ্টার পর ঘণ্টা এডিট করতে হবে না, এক ক্লিকেই তৈরি করুন প্রো ভিডিও!" else "Stop spending hours editing when you can launch pro motion videos in one tap."}", "duration": 3.5, "emotion": "excited"},
                {"type": "stats", "label": "SPEED", "title": "${if (useBangla) "১০ গুণ দ্রুত রেন্ডার" else "Faster Creation"}", "highlight": "10x", "subtitle": "${if (useBangla) "সাধারণ এডিটরের চেয়ে ১০ গুণ দ্রুত কাজ করুন।" else "Create studio-grade promos ten times faster."}", "duration": 3.4, "emotion": "happy"},
                {"type": "steps", "title": "${if (useBangla) "মাত্র ৩টি ধাপ" else "Just 3 Steps"}", "items": ["${if (useBangla) "আইডিয়া বা স্ক্রিনশট দিন" else "Share your topic"}", "${if (useBangla) "ভয়েস ও ক্যাপশন সিঙ্ক করুন" else "Sync voice & CC"}", "${if (useBangla) "এইচডি ভিডিও এক্সপোর্ট করুন" else "Export crisp MP4"}"], "subtitle": "${if (useBangla) "প্রথমে আইডিয়া দিন, তারপর ভয়েস সিঙ্ক করে এইচডি ভিডিও এক্সপোর্ট করুন।" else "Share your idea, sync the voiceover, and export a crisp HD video."}", "duration": 4.5, "emotion": "normal"},
                {"type": "cta", "title": "${if (useBangla) "আজই তৈরি করুন" else "Start Creating Now"}", "highlight": "CREATE", "subtitle": "${if (useBangla) "আজই শুরু করুন আপনার প্রথম মোশন ভিডিও!" else "Build your first kinetic motion video today!"}", "duration": 3.2, "emotion": "excited"}
              ]
            }
            """.trimIndent())
            appendLine("```")
        }
    }

    // -------------------------------------------------------------------------
    // 6. PROJECT SERIALIZER (Lossless persistence + .json export)
    // -------------------------------------------------------------------------

    fun serializeProject(project: ProjectDocument): String {
        val root = JSONObject()
        root.put("id", project.id)
        root.put("title", project.title)
        root.put("mode", project.mode.name)
        root.put("aspect_ratio", project.aspectRatio.label)
        root.put("subtitleEnabled", project.subtitleEnabled)
        root.put("subtitleStyle", project.subtitleStyle.name)
        root.put("voiceoverEnabled", project.voiceoverEnabled)
        root.put("voiceoverSpeed", project.voiceoverSpeed.toDouble())
        root.put("voicePitch", project.voicePitch.toDouble())
        root.put("voiceTonePreset", project.voiceTonePreset.name)
        root.put("artLook", project.artLook.name)
        root.put("timeOfDay", project.timeOfDay.name)
        root.put("textMotionTheme", project.textMotionTheme.id)
        project.audioPath?.let { root.put("audioPath", it) }
        project.audioName?.let { root.put("audioName", it) }
        root.put("audioOffsetSec", project.audioOffsetSec.toDouble())
        root.put("sfxEnabled", project.sfxEnabled)
        root.put("sfxVolume", project.sfxVolume.toDouble())
        root.put("autoSfx", project.autoSfx)
        root.put("createdAt", project.createdAt)
        root.put("updatedAt", project.updatedAt)

        if (project.mode == VideoMode.CARTOON_2D) {
            val arr = JSONArray()
            project.cartoonScenes.forEach { sc ->
                val o = JSONObject()
                o.put("id", sc.id)
                o.put("titleCard", sc.isTitleCard)
                o.put("chapter", sc.chapter)
                o.put("speaker", sc.speaker)
                o.put("text", sc.text)
                o.put("voiceText", sc.voiceText)
                o.put("emotion", sc.emotion.id)
                o.put("bg", sc.bgId)
                o.put("duration", sc.durationSec.toDouble())
                o.put("shot", sc.cameraShot.id)
                o.put("move", sc.cameraMove.id)
                o.put("effect", sc.cameraEffect.id)
                o.put("timeOfDay", sc.timeOfDay.name)
                o.put("sticker", sc.sticker)
                o.put("props", JSONArray(sc.props))
                o.put("animals", JSONArray(sc.animals))
                o.put("vehicles", JSONArray(sc.vehicles))
                if (sc.timeLabel.isNotBlank()) o.put("timeLabel", sc.timeLabel)
                if (sc.locationLabel.isNotBlank()) o.put("locationLabel", sc.locationLabel)
                if (sc.bigCallout.isNotBlank()) o.put("bigCallout", sc.bigCallout)
                o.put("showSpeechBubble", sc.showSpeechBubble)
                sc.danceStyle?.let { o.put("danceStyle", it.id) }
                if (sc.sfxTags.isNotEmpty()) o.put("sfx", JSONArray(sc.sfxTags))
                if (sc.speechStartSec >= 0f) o.put("speechStartSec", sc.speechStartSec.toDouble())
                if (sc.speechEndSec >= 0f) o.put("speechEndSec", sc.speechEndSec.toDouble())
                if (sc.template != SceneTemplateKind.AUTO) o.put("template", sc.template.id)
                if (sc.transition != SceneTransition.AUTO) o.put("transition", sc.transition.id)
                if (sc.yearFrom.isNotBlank()) o.put("yearFrom", sc.yearFrom)
                if (sc.yearTo.isNotBlank()) o.put("yearTo", sc.yearTo)
                if (sc.thoughtText.isNotBlank()) o.put("thoughtText", sc.thoughtText)
                if (sc.documentTitle.isNotBlank()) o.put("documentTitle", sc.documentTitle)
                if (sc.documentBody.isNotBlank()) o.put("documentBody", sc.documentBody)
                if (sc.endCardQuote.isNotBlank()) o.put("endCardQuote", sc.endCardQuote)
                if (sc.endCardCta.isNotBlank()) o.put("endCardCta", sc.endCardCta)
                if (sc.splitRightBgId.isNotBlank()) o.put("splitRightBgId", sc.splitRightBgId)

                val actorsArr = JSONArray()
                sc.actors.forEach { a ->
                    val ao = JSONObject()
                    ao.put("id", a.id)
                    ao.put("name", a.name)
                    ao.put("x", a.x.toDouble())
                    ao.put("y", a.y.toDouble())
                    ao.put("scale", a.scale.toDouble())
                    ao.put("action", a.action.id)
                    ao.put("emotion", a.emotion.id)
                    ao.put("facingLeft", a.facingLeft)
                    a.danceStyle?.let { ao.put("danceStyle", it.id) }
                    actorsArr.put(ao)
                }
                o.put("actors", actorsArr)

                sc.motionGraphic?.let { mg ->
                    val mo = JSONObject()
                    mo.put("headline", mg.headline)
                    mo.put("money", mg.moneyBadge)
                    mo.put("kind", mg.kind.id)
                    val panel = JSONObject()
                    panel.put("title", mg.panelTitle)
                    panel.put("kind", mg.kind.id)
                    val rows = JSONArray()
                    mg.rows.forEach { r ->
                        rows.put(JSONArray().apply { put(r.first); put(r.second); put(r.third) })
                    }
                    panel.put("rows", rows)
                    if (mg.checklist.isNotEmpty()) panel.put("items", JSONArray(mg.checklist))
                    mo.put("panel", panel)
                    if (mg.isPhoneMockup) {
                        val ph = JSONObject()
                        ph.put("title", mg.panelTitle)
                        ph.put("big", mg.phoneBigNumber)
                        ph.put("lines", JSONArray(mg.phoneLines))
                        o.put("phone", ph)
                    }
                    o.put("motion_graphics", mo)
                }
                arr.put(o)
            }
            root.put("scenes", arr)
        } else {
            root.put("theme", project.textMotionTheme.id)
            val arr = JSONArray()
            project.textMotionScenes.forEach { tm ->
                val o = JSONObject()
                o.put("id", tm.id)
                o.put("type", tm.type.id)
                o.put("label", tm.label)
                o.put("title", tm.title)
                o.put("highlight", tm.highlight)
                o.put("subtitle", tm.subtitle)
                o.put("emotion", tm.emotion.id)
                o.put("items", JSONArray(tm.items))
                o.put("duration", tm.durationSec.toDouble())
                if (tm.iconHint.isNotBlank()) o.put("iconHint", tm.iconHint)
                if (tm.sfxTags.isNotEmpty()) o.put("sfx", JSONArray(tm.sfxTags))
                if (tm.speechStartSec >= 0f) o.put("speechStartSec", tm.speechStartSec.toDouble())
                if (tm.speechEndSec >= 0f) o.put("speechEndSec", tm.speechEndSec.toDouble())
                arr.put(o)
            }
            root.put("scenes", arr)
        }
        return root.toString(2)
    }

    fun deserializeProject(jsonString: String): ProjectDocument {
        val root = JSONObject(jsonString)
        val parsed = parseJsonToProject(jsonString, AspectRatio.fromString(root.optString("aspect_ratio")))
        return parsed.copy(
            id = root.optString("id").ifBlank { parsed.id },
            subtitleEnabled = root.optBoolean("subtitleEnabled", true),
            subtitleStyle = runCatching { SubtitleStyle.valueOf(root.optString("subtitleStyle")) }.getOrDefault(SubtitleStyle.CLASSIC),
            voiceoverEnabled = root.optBoolean("voiceoverEnabled", true),
            voiceoverSpeed = root.optDouble("voiceoverSpeed", 0.84).toFloat().coerceIn(0.6f, 1.4f),
            voicePitch = root.optDouble("voicePitch", 1.0).toFloat().coerceIn(0.6f, 1.5f),
            voiceTonePreset = runCatching { VoiceTonePreset.valueOf(root.optString("voiceTonePreset")) }.getOrDefault(VoiceTonePreset.WARM_NARRATOR),
            artLook = runCatching { ArtLook.valueOf(root.optString("artLook")) }.getOrDefault(ArtLook.DEPTH),
            timeOfDay = runCatching { TimeOfDay.valueOf(root.optString("timeOfDay")) }.getOrDefault(TimeOfDay.DAY),
            audioPath = root.optString("audioPath").takeIf { it.isNotBlank() },
            audioName = root.optString("audioName").takeIf { it.isNotBlank() },
            audioOffsetSec = root.optDouble("audioOffsetSec", 0.0).toFloat(),
            sfxEnabled = root.optBoolean("sfxEnabled", true),
            sfxVolume = root.optDouble("sfxVolume", 0.62).toFloat().coerceIn(0f, 1.2f),
            autoSfx = root.optBoolean("autoSfx", true),
            createdAt = root.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = root.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun buildSrtSubtitles(project: ProjectDocument): String {
        val entries: List<Pair<Float, String>> = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map { it.durationSec to it.text }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map { it.durationSec to it.subtitle.ifBlank { it.title } }
        }
        val sb = StringBuilder()
        var cursor = 0f
        var idx = 1
        for ((dur, txt) in entries) {
            val clean = txt.trim()
            if (clean.isNotBlank()) {
                sb.appendLine(idx++)
                sb.appendLine("${formatSrtTime(cursor)} --> ${formatSrtTime(cursor + dur)}")
                sb.appendLine(clean)
                sb.appendLine()
            }
            cursor += dur
        }
        return sb.toString()
    }

    private fun formatSrtTime(seconds: Float): String {
        val totalMs = (seconds.coerceAtLeast(0f) * 1000f).roundToInt()
        val hrs = totalMs / 3600000
        val mins = (totalMs % 3600000) / 60000
        val secs = (totalMs % 60000) / 1000
        val ms = totalMs % 1000
        return String.format("%02d:%02d:%02d,%03d", hrs, mins, secs, ms)
    }

    private fun defaultActorX(index: Int, total: Int): Float = when {
        total <= 1 -> 0.5f
        total == 2 -> if (index == 0) 0.34f else 0.68f
        else -> listOf(0.22f, 0.50f, 0.78f, 0.88f).getOrElse(index) { 0.5f }
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            arr.optString(i)?.takeIf { it.isNotBlank() }?.let { list.add(it) }
        }
        return list
    }

    fun estimateDurationExtreme(text: String, emotion: CharacterEmotion): Float {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val isBangla = containsBanglaScript(text)
        // Bangla words tend to carry more syllables; calibrate cleanly for slower emotional TTS
        val wordsPerSec = if (isBangla) 1.55f else 1.88f
        val base = (words / wordsPerSec).coerceIn(3.2f, 11.8f)
        val pauseDots = Regex("\\.{3}|[।?!,]").findAll(text).count() * 0.24f
        val slowExtra = when (emotion) {
            CharacterEmotion.EMOTIONAL, CharacterEmotion.SAD -> 0.95f
            CharacterEmotion.FEAR, CharacterEmotion.WORRIED -> 0.7f
            else -> 0f
        }
        return (base + pauseDots + slowExtra).coerceIn(3.2f, 14.0f)
    }

    private fun hasWholeWord(lower: String, word: String): Boolean {
        val escaped = Regex.escape(word.lowercase())
        val pattern = if (' ' in word) {
            Regex("(?<![a-z0-9])$escaped(?:s|'s)?(?![a-z0-9])")
        } else {
            Regex("(?<![a-z0-9])$escaped(?:s|es|ed|ing|'s)?(?![a-z0-9])")
        }
        return pattern.containsMatchIn(lower)
    }

    private fun hasAnyWord(lower: String, vararg words: String): Boolean =
        words.any { hasWholeWord(lower, it) }

    private fun hasBanglaCue(normRaw: String, vararg cues: String): Boolean {
        for (cue in cues) {
            val c = MotionXCatalog.normalizeMatchText(cue)
            if (c.isEmpty()) continue
            var pos = 0
            while (pos < normRaw.length) {
                val idx = normRaw.indexOf(c, pos)
                if (idx < 0) break
                val startOk = idx == 0 || normRaw[idx - 1].isWhitespace() || normRaw[idx - 1] in ",.:;!?|()[]{}\"'`—–-/<>\\।"
                if (startOk) {
                    if (c.length <= 3) {
                        val end = idx + c.length
                        val endOk = end >= normRaw.length ||
                            normRaw[end].isWhitespace() ||
                            normRaw[end] in ",.:;!?|()[]{}\"'`—–-/<>\\।" ||
                            normRaw[end] in setOf('ে', 'র', 'য়', 'ত', 'া', 'ি', 'ু', 'স', 'ক', 'ছ', 'ল', 'ব')
                        if (endOk) return true
                    } else {
                        return true
                    }
                }
                pos = idx + 1
            }
        }
        return false
    }

    fun detectEmotionFromText(text: String): String = detectEmotionExtreme(text).id

    fun detectEmotionExtreme(
        text: String,
        speaker: String = "",
        prevEmotion: CharacterEmotion? = null,
        sceneIndex: Int = 0,
        totalScenes: Int = 1
    ): CharacterEmotion {
        val raw = MotionXCatalog.normalizeMatchText(text)
        if (raw.isBlank()) return CharacterEmotion.NORMAL
        val s = raw.lowercase()

        val scores = mutableMapOf<CharacterEmotion, Float>()
        fun add(emo: CharacterEmotion, pts: Float) {
            scores[emo] = (scores[emo] ?: 0f) + pts
        }

        // Bangla + English + Banglish Emotional triggers (boundary-safe for English)
        val bnEmotional = listOf(
            "অশ্রু", "চোখের জল", "মনে পড়ে", "স্মৃতি", "দোয়া", "প্রার্থনা",
            "ক্ষমা", "মাফ", "হৃদয়", "মমতা", "স্নেহ", "আশীর্বাদ", "ত্যাগ", "ভালোবাসি",
            "ভালোবাসা", "মায়ের", "আগলে", "বুকটা", "মনটা"
        )
        val enEmotional = listOf(
            "tears", "tearful", "sacrifice", "prayer", "prayers", "miss you", "forgive", "forever",
            "heartbroken", "touched", "memory", "memories", "cherish", "ashru", "doa", "bhalobasha"
        )
        val bnSad = listOf(
            "কান্না", "কাঁদে", "কাঁদছে", "কাঁদতে", "দুঃখ", "বেদনা", "ব্যথা", "কষ্ট", "হারিয়ে",
            "একা", "নিঃসঙ্গ", "ভাঙা", "ভেঙে", "মারা", "মৃত্যু", "হতাশ", "অভাব", "ক্ষুধা",
            "গরিব", "নীরব", "দীর্ঘশ্বাস", "অসহায়", "ছেড়ে", "বিদায়"
        )
        val enSad = listOf(
            "cry", "cried", "weep", "wept", "sob", "sad", "lost", "broken", "alone", "pain", "grief",
            "sorrow", "sorry", "starve", "starving", "kanna", "dukkho", "kosto"
        )
        val bnFear = listOf(
            "ভয়", "আতঙ্ক", "ভূত", "ছায়া", "অন্ধকার", "মধ্যরাত", "গভীর রাত",
            "ফিসফিস", "কাঁপছে", "ভীষণ", "বিপদ", "পালাও", "শিউরে", "গোপন শব্দ", "কঙ্কাল"
        )
        val enFear = listOf(
            "scare", "scared", "ghost", "shadow", "midnight", "afraid", "terrified", "whisper",
            "tremble", "darkness", "horror", "bhoy", "voy", "andhokar", "bhut"
        )
        val bnAngry = listOf(
            "রাগ", "ক্ষোভ", "চিৎকার", "ধমক", "থামো", "অন্যায়", "মিথ্যা", "প্রতারণা",
            "শাস্তি", "লজ্জা", "সহ্য", "বেরিয়ে", "চুপ করো", "খবরদার"
        )
        val enAngry = listOf(
            "angry", "shout", "furious", "liar", "betray", "cheat", "shame", "enough", "raag"
        )
        val bnWorried = listOf(
            "চিন্তা", "উদ্বেগ", "দুশ্চিন্তা", "কী হবে", "কি হবে", "সমস্যা", "বিপদে", "দেনা", "ঋণ",
            "পারবো না", "পারব না", "দেরি", "অস্থির", "ভাবনা", "সন্দেহ", "ক্লান্ত", "অসুস্থ"
        )
        val enWorried = listOf(
            "worry", "worried", "anxious", "nervous", "debt", "problem", "exhausted", "mistake",
            "struggle", "chinta", "tension"
        )
        val bnSurprise = listOf(
            "আরে", "ওহ", "সত্যি", "অবাক", "বিস্ময়", "একি", "কী বলছ", "কি বলছ",
            "হঠাৎ", "চমকে", "অবিশ্বাস্য", "দেখো", "জানো"
        )
        val enSurprise = listOf(
            "surprise", "shocked", "incredible", "oh really", "whoa", "obak"
        )
        val bnExcited = listOf(
            "দারুণ", "অসাধারণ", "জয়", "সাফল্য", "সফল", "শাবাশ", "অবশেষে", "পেরেছি",
            "স্বপ্ন পূরণ", "চমৎকার", "এগিয়ে", "উঠেছে"
        )
        val enExcited = listOf(
            "excited", "succeeded", "victory", "amazing", "awesome", "thrilled", "breakthrough", "sofol", "darun"
        )
        val bnHappy = listOf(
            "হাসি", "হাসছে", "হাসতে", "খুশি", "আনন্দ", "ভালো", "সুন্দর", "মিষ্টি", "ধন্যবাদ",
            "কৃতজ্ঞ", "শান্তি", "স্বস্তি", "মজা", "হা হা", "হাহা", "হাসিখুশি"
        )
        val enHappy = listOf(
            "laugh", "smile", "happy", "great", "success", "ha ha", "haha", "peace", "grateful",
            "thank", "bright", "khushi", "anondo", "hashi", "dhonnobad"
        )

        bnEmotional.forEach { if (it in raw) add(CharacterEmotion.EMOTIONAL, 2.2f) }
        enEmotional.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.EMOTIONAL, 2.2f) }
        bnSad.forEach { if (it in raw) add(CharacterEmotion.SAD, 2.0f) }
        enSad.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.SAD, 2.0f) }
        bnFear.forEach { if (it in raw) add(CharacterEmotion.FEAR, 2.2f) }
        enFear.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.FEAR, 2.2f) }
        bnAngry.forEach { if (it in raw) add(CharacterEmotion.ANGRY, 2.2f) }
        enAngry.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.ANGRY, 2.2f) }
        bnWorried.forEach { if (it in raw) add(CharacterEmotion.WORRIED, 1.8f) }
        enWorried.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.WORRIED, 1.8f) }
        bnSurprise.forEach { if (it in raw) add(CharacterEmotion.SURPRISE, 2.0f) }
        enSurprise.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.SURPRISE, 2.0f) }
        bnExcited.forEach { if (it in raw) add(CharacterEmotion.EXCITED, 2.0f) }
        enExcited.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.EXCITED, 2.0f) }
        bnHappy.forEach { if (it in raw) add(CharacterEmotion.HAPPY, 1.7f) }
        enHappy.forEach { if (hasWholeWord(s, it)) add(CharacterEmotion.HAPPY, 1.7f) }

        // Prosody & punctuation cues
        if ("..." in raw || "…" in raw) {
            add(CharacterEmotion.EMOTIONAL, 0.9f)
            add(CharacterEmotion.WORRIED, 0.6f)
        }
        if ("?!" in raw || "!?" in raw) {
            add(CharacterEmotion.SURPRISE, 1.5f)
        } else if ('!' in raw && (hasAnyWord(s, "look", "wait", "what") || "দেখো" in raw || "আরে" in raw)) {
            add(CharacterEmotion.SURPRISE, 1.4f)
        } else if (raw.count { it == '!' } >= 2) {
            add(CharacterEmotion.EXCITED, 1.1f)
        }

        // Speaker relationship signal
        val normSp = MotionXCatalog.normalizeMatchText(speaker)
        val spLower = normSp.lowercase()
        if (("মা" == normSp || "আম্মু" in normSp || hasAnyWord(spLower, "mom", "mother")) &&
            ("খোকা" in raw || "সাবধানে" in raw || "দোয়া" in raw || "খেয়েছ" in raw || hasAnyWord(s, "son", "warm"))
        ) {
            add(CharacterEmotion.EMOTIONAL, 1.5f)
        }

        val best = scores.maxByOrNull { it.value }
        if (best != null && best.value >= 1.5f) {
            return best.key
        }
        // Subtle arc continuity for quiet emotional pauses
        if (prevEmotion in setOf(CharacterEmotion.EMOTIONAL, CharacterEmotion.SAD) &&
            ("..." in raw || sceneIndex == totalScenes - 1)
        ) {
            return prevEmotion ?: CharacterEmotion.NORMAL
        }
        return CharacterEmotion.NORMAL
    }

    fun detectActionFromText(text: String): CharacterAction =
        detectActionExtreme(text, detectEmotionExtreme(text))

    fun detectActionExtreme(text: String, emotion: CharacterEmotion): CharacterAction {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        return when {
            hasAnyWord(s, "dance", "dancing", "naach", "disco") || hasBanglaCue(raw, "নাচ", "নাচে", "নাচছে", "ড্যান্স") -> CharacterAction.DANCE
            hasAnyWord(s, "fight", "fought", "punch", "kick", "slap") || hasBanglaCue(raw, "লড়াই", "মারামারি", "ঘুষি") -> CharacterAction.FIGHT
            hasAnyWord(s, "clap", "clapped", "clapping", "applaud") || hasBanglaCue(raw, "তালি", "হাততালি", "শাবাশ") -> CharacterAction.CLAP
            hasAnyWord(s, "shock", "shocked", "gasp") || hasBanglaCue(raw, "চমকে", "আঁতকে", "সর্বনাশ") -> CharacterAction.SHOCK
            hasAnyWord(s, "count", "cash") || hasBanglaCue(raw, "টাকা গুন", "গুনছে", "গুন") -> CharacterAction.COUNT
            "hands on hips" in s || "কোমরে হাত" in raw -> CharacterAction.HIPS
            "arms crossed" in s || "fold" in s && "arms" in s || "হাত বেঁধে" in raw || "বুক বেঁধে" in raw -> CharacterAction.CROSSED
            hasAnyWord(s, "kneel", "knelt") || hasBanglaCue(raw, "হাঁটু গেড়ে", "হাঁটু") -> CharacterAction.KNEEL
            hasAnyWord(s, "climb", "ladder") || hasBanglaCue(raw, "বেয়ে উঠ", "গাছে উঠ") -> CharacterAction.CLIMB
            hasAnyWord(s, "bless") || hasBanglaCue(raw, "মাথায় হাত", "দোয়া করে", "আশীর্বাদ") -> CharacterAction.BLESS
            hasAnyWord(s, "hug", "hugged", "hugging", "embrace") || hasBanglaCue(raw, "জড়িয়ে", "কোলাকুলি") -> CharacterAction.HUG
            hasAnyWord(s, "handshake", "shake hand") || hasBanglaCue(raw, "করমর্দন", "হ্যান্ডশেক") -> CharacterAction.HANDSHAKE
            hasAnyWord(s, "jump", "leap", "leapt") || hasBanglaCue(raw, "লাফ", "লাফা") -> CharacterAction.JUMP
            hasAnyWord(s, "give", "gave", "given", "giving", "gift", "offer") || hasBanglaCue(raw, "উপহার", "দাও", "দিলেন") -> CharacterAction.GIVE
            hasAnyWord(s, "crouch", "squat") || hasBanglaCue(raw, "লুকিয়ে", "উবু") -> CharacterAction.CROUCH
            hasAnyWord(s, "drink", "drank", "drunk", "sip", "water", "tea", "coffee") || hasBanglaCue(raw, "চা খা", "পানি খা", "পান কর") -> CharacterAction.DRINK
            hasAnyWord(s, "run", "ran", "running", "rush", "chase", "flee", "escape", "hurry") || hasBanglaCue(raw, "দৌড়", "ছুটে", "পালাও", "পালাই", "পালিয়ে") -> CharacterAction.RUN
            hasAnyWord(s, "walk", "stroll") || hasBanglaCue(raw, "হাঁট", "হেঁটে", "চলে") -> CharacterAction.WALK
            hasAnyWord(s, "cry", "cried", "crying", "weep", "wept", "sob") || hasBanglaCue(raw, "কাঁদ", "কান্না", "অশ্রু") -> CharacterAction.CRY
            hasAnyWord(s, "laugh", "smile", "smiling", "smiled") || hasBanglaCue(raw, "হাস") -> CharacterAction.LAUGH
            hasAnyWord(s, "sit", "sat", "sitting", "chair", "bench") || hasBanglaCue(raw, "বস", "বসে", "বেঞ্চ") -> CharacterAction.SIT
            hasAnyWord(s, "phone", "call", "message", "whatsapp") || hasBanglaCue(raw, "ফোন", "কল", "মেসেজ") -> CharacterAction.PHONE
            hasAnyWord(s, "write", "wrote", "written", "writing", "ledger", "book", "study") || hasBanglaCue(raw, "লিখ", "খাতা", "বই", "পড়") -> CharacterAction.WRITE
            hasAnyWord(s, "carry", "carried", "bring", "brought", "coat", "bag") || hasBanglaCue(raw, "বয়ে", "নিয়ে", "ব্যাগ", "লণ্ঠন") -> CharacterAction.CARRY
            hasAnyWord(s, "pray", "prayer") || hasBanglaCue(raw, "দোয়া", "প্রার্থনা", "মোনাজাত") -> CharacterAction.PRAY
            hasAnyWord(s, "beg", "begged", "begging", "plead") || hasBanglaCue(raw, "অনুরোধ", "মিনতি", "ক্ষমা") -> CharacterAction.BEG
            hasAnyWord(s, "eat", "ate", "eaten", "eating", "food", "meal", "rice") || hasBanglaCue(raw, "খাবার", "খাওয়া", "ভাত") -> CharacterAction.EAT
            hasAnyWord(s, "sleep", "slept", "sleeping", "rest", "nap") || hasBanglaCue(raw, "ঘুম", "বিশ্রাম") -> CharacterAction.SLEEP
            hasAnyWord(s, "point", "look at") || hasBanglaCue(raw, "দেখো", "ইশারা") -> CharacterAction.POINT
            hasAnyWord(s, "wave", "waved", "waving", "goodbye") || hasBanglaCue(raw, "বিদায়", "সালাম") -> CharacterAction.WAVE
            hasAnyWord(s, "think", "thought", "wonder") || hasBanglaCue(raw, "ভাব", "চিন্তা") -> CharacterAction.THINK
            hasAnyWord(s, "work", "fix", "build") || hasBanglaCue(raw, "কাজ", "পরিশ্রম") -> CharacterAction.WORK
            emotion == CharacterEmotion.SAD -> CharacterAction.CRY
            emotion == CharacterEmotion.HAPPY -> CharacterAction.LAUGH
            else -> CharacterAction.IDLE
        }
    }

    fun detectDanceStyle(text: String): DanceStyle? {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        return when {
            hasAnyWord(s, "hiphop", "hip-hop") || "হিপহপ" in raw -> DanceStyle.HIPHOP
            hasAnyWord(s, "classical", "mudra") || "শাস্ত্রীয়" in raw || "কথক" in raw -> DanceStyle.CLASSICAL
            hasAnyWord(s, "folk", "baul") || "লোকনাচ" in raw || "বাউল" in raw -> DanceStyle.FOLK
            hasAnyWord(s, "salsa") || "সালসা" in raw -> DanceStyle.SALSA
            hasAnyWord(s, "break", "bboy") || "ব্রেক" in raw -> DanceStyle.BREAK
            hasAnyWord(s, "robot") || "রোবট" in raw -> DanceStyle.ROBOT
            hasAnyWord(s, "belly") || "বেলি" in raw -> DanceStyle.BELLY
            else -> null
        }
    }

    fun autoDetectMotionGraphic(text: String, speaker: String): MotionGraphicCard? {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        val moneyMatch = Regex("(৳\\s?[\\d,]+|\\$\\s?[\\d,]+|\\d[\\d,]*\\s?(?:টাকা|taka|tk|rupees|dollars|%))", RegexOption.IGNORE_CASE).find(raw)
        val badge = moneyMatch?.value?.trim().orEmpty()
        // Only auto-attach unmistakably specific visual props (explicit phone/WhatsApp message or savings jar).
        // Generic info cards (KEY RULES, COMPARISON, GROWTH, LEDGER, CALENDAR, AMOUNT) are no longer auto-injected
        // onto ordinary story dialogue; they still render whenever explicitly provided in JSON.
        return when {
            hasAnyWord(s, "whatsapp", "sms") || "হোয়াটসঅ্যাপ" in raw || "মেসেজ" in raw ->
                MotionGraphicCard(
                    panelTitle = speaker.take(12).ifBlank { "MESSAGE" },
                    kind = MotionPanelKind.AUTO,
                    isPhoneMockup = true,
                    phoneBigNumber = badge,
                    phoneLines = listOf(raw.take(22))
                )
            hasAnyWord(s, "savings jar", "jar") || "\u09AC\u09DF\u09BE\u09AE" in raw || "বয়াম" in raw || "সঞ্চয়ের বয়াম" in raw || "সঞ্চয়ের বয়াম" in raw ->
                MotionGraphicCard(panelTitle = "SAVINGS JAR", moneyBadge = badge.ifBlank { "৳ Saving" }, kind = MotionPanelKind.JAR)
            else -> null
        }
    }

    fun extractTimeLabel(text: String): String {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        return when {
            "সকাল" in raw || hasWholeWord(s, "morning") -> "Morning"
            "দুপুর" in raw || hasWholeWord(s, "noon") || hasWholeWord(s, "midday") -> "Midday"
            "বিকেল" in raw || hasWholeWord(s, "afternoon") -> "Afternoon"
            "সন্ধ্যা" in raw || hasWholeWord(s, "evening") -> "Evening"
            "গভীর রাত" in raw || hasWholeWord(s, "midnight") -> "Midnight"
            "রাত" in raw || hasWholeWord(s, "night") -> "Night"
            "ভোর" in raw || hasWholeWord(s, "dawn") -> "Dawn"
            else -> ""
        }
    }

    fun extractLocationLabel(text: String, bgId: String): String {
        val bgSpec = MotionXCatalog.backgrounds.firstOrNull { it.id == bgId } ?: return ""
        val norm = MotionXCatalog.normalizeMatchText(text)
        val s = norm.lowercase()
        return if (bgId != "courtyard" || hasWholeWord(s, "courtyard") || "উঠান" in norm) bgSpec.name else ""
    }

    fun extractBigCallout(text: String): Pair<String, Long> {
        val money = Regex("(৳\\s?[\\d,]+|\\$\\s?[\\d,]+|\\d+%)").find(text)?.value
        if (!money.isNullOrBlank() && "!" in text) return money to 0xFF15803DL
        if ("সাবধান" in text || hasWholeWord(text.lowercase(), "danger")) return "ALERT!" to 0xFFB91C1CL
        return "" to 0xFFB03A2EL
    }

    fun detectTimeOfDayOrNull(text: String, bgId: String): TimeOfDay? {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        return when {
            "night" in bgId || "bedroom" in bgId ||
                hasAnyWord(s, "night", "midnight", "moonlight", "darkness") ||
                "রাত" in raw || "রাত্রি" in raw || "মধ্যরাত" in raw || "চাঁদ" in raw || "অন্ধকার" in raw -> TimeOfDay.NIGHT
            bgId == "storm" || hasAnyWord(s, "rain", "rainy", "storm", "stormy") ||
                "বৃষ্টি" in raw || "বর্ষা" in raw || "ঝড়" in raw || "মেঘ" in raw -> TimeOfDay.RAIN
            hasAnyWord(s, "sunset", "evening", "dusk") ||
                "সন্ধ্যা" in raw || "বিকেল" in raw || "গোধূলি" in raw -> TimeOfDay.SUNSET
            hasAnyWord(s, "dawn", "sunrise", "morning") ||
                "ভোর" in raw || "সকাল" in raw || "সূর্যোদয়" in raw -> TimeOfDay.DAWN
            hasAnyWord(s, "noon", "midday", "afternoon", "daytime", "sunny") ||
                "দুপুর" in raw || "দিনের বেলা" in raw -> TimeOfDay.DAY
            else -> null
        }
    }

    fun detectTimeOfDayExtreme(text: String, bgId: String, fallback: TimeOfDay = TimeOfDay.DAY): TimeOfDay =
        detectTimeOfDayOrNull(text, bgId) ?: fallback

    fun detectAnimalsExtreme(text: String): List<String> {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        val found = mutableListOf<String>()
        if (hasAnyWord(s, "cow", "calf") || hasBanglaCue(raw, "গরু", "বাছুর", "গাভী")) found.add("Cow")
        if (hasAnyWord(s, "goat") || hasBanglaCue(raw, "ছাগল")) found.add("Goat")
        if (hasAnyWord(s, "chicken", "hen", "rooster", "duck") || hasBanglaCue(raw, "মুরগি", "মোরগ", "হাঁস")) found.add("Chicken")
        if (hasAnyWord(s, "cat", "kitten") || hasBanglaCue(raw, "বিড়াল")) found.add("Cat")
        if (hasAnyWord(s, "dog", "puppy") || hasBanglaCue(raw, "কুকুর")) found.add("Dog")
        if (hasAnyWord(s, "bird", "sparrow") || hasBanglaCue(raw, "পাখি", "চড়ুই")) found.add("Sparrow")
        if (hasAnyWord(s, "pigeon", "dove") || hasBanglaCue(raw, "কবুতর")) found.add("Pigeon")
        if (hasAnyWord(s, "horse", "pony") || hasBanglaCue(raw, "ঘোড়া")) found.add("Horse")
        return found.distinct().take(2)
    }

    fun detectVehiclesExtreme(text: String): List<String> {
        val raw = MotionXCatalog.normalizeMatchText(text)
        val s = raw.lowercase()
        val found = mutableListOf<String>()
        if (hasAnyWord(s, "bicycle", "bike") || hasBanglaCue(raw, "সাইকেল")) found.add("Bicycle")
        if (hasAnyWord(s, "rickshaw") || hasBanglaCue(raw, "রিকশা")) found.add("Rickshaw")
        if (hasAnyWord(s, "boat", "ferry") || hasBanglaCue(raw, "নৌকা", "ডিঙি")) found.add("Boat")
        if (hasAnyWord(s, "ambulance") || hasBanglaCue(raw, "অ্যাম্বুলেন্স")) found.add("Ambulance")
        if (hasAnyWord(s, "bus") || hasBanglaCue(raw, "বাস")) found.add("Bus")
        if (hasAnyWord(s, "car", "taxi", "cab") || hasBanglaCue(raw, "গাড়ি")) found.add("Car")
        return found.distinct().take(2)
    }

    fun detectCameraExtreme(
        text: String,
        emotion: CharacterEmotion,
        actorCount: Int,
        isNewPlace: Boolean
    ): Pair<CameraShot, CameraMove> {
        return when {
            emotion in setOf(CharacterEmotion.EMOTIONAL, CharacterEmotion.SAD, CharacterEmotion.FEAR) && actorCount <= 1 ->
                CameraShot.CLOSEUP to CameraMove.ZOOM_IN
            emotion == CharacterEmotion.SURPRISE ->
                CameraShot.CLOSEUP to CameraMove.ZOOM_IN
            isNewPlace && text.length > 42 ->
                CameraShot.ESTABLISH to CameraMove.PAN
            actorCount >= 3 ->
                CameraShot.WIDE to CameraMove.ZOOM_OUT
            actorCount == 2 ->
                CameraShot.MEDIUM to CameraMove.AUTO
            else ->
                CameraShot.WIDE to CameraMove.AUTO
        }
    }
}
