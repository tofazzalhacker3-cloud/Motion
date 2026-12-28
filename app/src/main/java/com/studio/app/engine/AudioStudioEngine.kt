package com.studio.app.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.studio.app.data.MotionXCatalog
import com.studio.app.data.local.StudioSettings
import com.studio.app.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Unified Voice & Audio Engine for 2D Studio.
 * Handles:
 * - Microphone WAV recording (whole project or per-scene)
 * - Importing MP3/WAV/M4A/AAC/OGG audio files to 48kHz mono PCM WAV
 * - Waveform analysis + silence segmentation + F0 pitch speaker clustering (Audio-to-Video)
 * - Voice DSP (Normalize, Noise Gate, Trim Silence, Pitch & Speed resampling)
 * - Per-VoicePart cached synthesis (Cartesia AI or device TTS) -> MasterTimeline (48kHz mono)
 */
interface VoicePartSynthesizer {
    suspend fun synthesize(part: VoicePart): Result<ShortArray>
}

data class SynthesizedVoiceoverResult(
    val wavFile: File,
    val updatedProject: ProjectDocument,
    val timeline: MasterTimeline,
    val statusNote: String?,
    val syncLog: String,
    val voiceParts: List<VoicePart> = emptyList(),
    val failedParts: List<VoicePart> = emptyList(),
    val cachedPartCount: Int = 0,
    val synthesizedPartCount: Int = 0
)

class AudioStudioEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = TimelineSyncEngine.SAMPLE_RATE
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var englishLocale: Locale = Locale.US
    private var banglaLocale: Locale? = null
    private var lastAppliedLocale: Locale? = null
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var mediaPlayerPrepared = false
    private var sfxMediaPlayer: MediaPlayer? = null
    private var audioRecord: AudioRecord? = null
    @Volatile
    private var isRecording = false
    @Volatile
    private var recordingThread: Thread? = null

    fun isBanglaTtsAvailable(): Boolean = banglaLocale != null

    fun initTts(onReady: (Boolean) -> Unit = {}) {
        if (tts != null && ttsReady) {
            onReady(true)
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                if (engine != null) {
                    englishLocale = listOf(Locale.US, Locale.UK, Locale.ENGLISH).firstOrNull { loc ->
                        engine.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE
                    } ?: Locale.US

                    banglaLocale = listOf(
                        Locale.forLanguageTag("bn-BD"),
                        Locale.forLanguageTag("bn-IN"),
                        Locale.forLanguageTag("bn")
                    ).firstOrNull { loc ->
                        engine.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE
                    }

                    val res = engine.setLanguage(englishLocale)
                    lastAppliedLocale = englishLocale
                    ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                } else {
                    ttsReady = false
                }
            } else {
                ttsReady = false
            }
            onReady(ttsReady)
        }
    }

    private fun selectTtsLanguageForText(engine: TextToSpeech, text: String) {
        val target = if (StoryAndJsonEngine.containsBanglaScript(text)) {
            banglaLocale ?: Locale.forLanguageTag("bn-BD")
        } else {
            englishLocale
        }
        if (lastAppliedLocale != target) {
            runCatching { engine.setLanguage(target) }
            lastAppliedLocale = target
        }
    }

    fun speakLineWithEmotion(
        text: String,
        emotion: CharacterEmotion,
        baseSpeed: Float = 0.84f,
        basePitch: Float = 1.0f,
        preset: VoiceTonePreset = VoiceTonePreset.WARM_NARRATOR
    ) {
        val spoken = StoryAndJsonEngine.cleanSpokenLine(text)
        if (spoken.isBlank()) return
        val engine = tts ?: return
        if (!ttsReady) return

        val resolvedEmotion = if (emotion == CharacterEmotion.NORMAL) {
            StoryAndJsonEngine.detectEmotionExtreme(spoken)
        } else emotion

        selectTtsLanguageForText(engine, spoken)
        val finalRate = (baseSpeed * resolvedEmotion.speechRateFactor * preset.speedMultiplier).coerceIn(0.48f, 1.50f)
        val finalPitch = (basePitch * resolvedEmotion.pitchFactor * preset.pitchMultiplier).coerceIn(0.60f, 1.50f)
        engine.setSpeechRate(finalRate)
        engine.setPitch(finalPitch)
        engine.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "preview_${System.currentTimeMillis()}")
    }

    fun stopTts() {
        runCatching { tts?.stop() }
    }

    fun release() {
        stopTts()
        runCatching { tts?.shutdown() }
        tts = null
        lastAppliedLocale = null
        stopPlayback()
        stopRecordingCleanup()
    }

    /**
     * Synthesizes ordered [VoicePart]s BEFORE rendering video:
     * 1. Builds clause-level [VoicePart] list via [TimelineSyncEngine.buildVoicePartList].
     * 2. Reuses cached 48 kHz mono WAVs for unchanged parts whose `cacheKey` matches.
     * 3. Synthesizes only missing/stale/failed parts via Cartesia AI (or Android TTS fallback),
     *    trims leading/trailing silence, resamples to 48,000 Hz mono, and measures exact sampleCount.
     * 4. Builds the sample-exact [MasterTimeline] via [TimelineSyncEngine.buildMasterTimeline]
     *    (zero truncation, zero speed warping — scenes grow to fit audio + 150 ms tail).
     * 5. Streams the master WAV at exact [PartTimelineSpan.startSample] offsets and logs drift.
     * 6. Tracks failed parts explicitly with their line text and error message (never silently drops).
     */
    suspend fun synthesizeProjectVoicePartsMaster(
        project: ProjectDocument,
        cartesiaSettings: StudioSettings? = null,
        customCharacters: List<CharacterRig> = emptyList(),
        fps: Int = 30,
        onlyPartIds: Set<String>? = null,
        customSynthesizer: VoicePartSynthesizer? = null,
        partsCacheDir: File? = null,
        outputWavFile: File? = null,
        onProgress: (Float) -> Unit = {},
        onStatus: (String) -> Unit = {}
    ): SynthesizedVoiceoverResult? = withContext(Dispatchers.IO) {
        val settingsObj = cartesiaSettings ?: StudioSettings()
        val useCartesia = settingsObj.isCartesiaReady && customSynthesizer == null
        val plannedParts = TimelineSyncEngine.buildVoicePartList(
            project = project,
            settings = settingsObj,
            customCharacters = customCharacters
        )
        if (project.cartoonScenes.isEmpty()) return@withContext null

        val cacheDir = (partsCacheDir ?: File(context.filesDir, "audio/parts")).apply { mkdirs() }
        val outDir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = outputWavFile ?: File(outDir, "voiceover_${project.id.take(8)}.wav")

        val resolvedParts = ArrayList<VoicePart>(plannedParts.size)
        val partPcmMap = LinkedHashMap<String, ShortArray>(plannedParts.size)
        var cachedHits = 0
        var synthHits = 0
        var cartesiaHits = 0
        var lastError: String? = null

        val needsDefaultTts = customSynthesizer == null && !useCartesia && plannedParts.isNotEmpty()
        if (needsDefaultTts && !ttsReady) {
            val ready = suspendCancellableCoroutine<Boolean> { cont ->
                initTts { ok -> if (cont.isActive) cont.resume(ok) }
            }
            if (!ready && plannedParts.any { p ->
                    val f = File(cacheDir, "${p.cacheKey}.wav")
                    !f.exists() || f.length() <= 44L
                }) {
                onStatus("Device TTS engine is unavailable")
                return@withContext null
            }
        }

        val totalCount = plannedParts.size.coerceAtLeast(1)
        for ((index, part) in plannedParts.withIndex()) {
            coroutineContext.ensureActive()
            val forceRetry = onlyPartIds != null && part.id in onlyPartIds
            val skipSynth = onlyPartIds != null && part.id !in onlyPartIds
            val cachedFile = File(cacheDir, "${part.cacheKey}.wav")

            // 1. Check per-part disk cache keyed by cacheKey
            var loadedPcm: ShortArray? = null
            if (!forceRetry && cachedFile.exists() && cachedFile.length() > 44L) {
                val decoded = readWavAsCanonicalMono(cachedFile, SAMPLE_RATE)
                if (decoded.isNotEmpty()) {
                    loadedPcm = decoded
                    cachedHits++
                    resolvedParts.add(
                        part.copy(
                            wavPath = cachedFile.absolutePath,
                            sampleCount = decoded.size,
                            durationSec = decoded.size.toFloat() / SAMPLE_RATE.toFloat(),
                            status = VoicePartStatus.READY,
                            error = null
                        )
                    )
                    partPcmMap[part.id] = decoded
                    onProgress((index + 1).toFloat() / totalCount.toFloat())
                    continue
                }
            }

            if (skipSynth) {
                // Keep existing part status untouched when retrying a single failed line
                resolvedParts.add(part)
                onProgress((index + 1).toFloat() / totalCount.toFloat())
                continue
            }

            // 2. Synthesize fresh audio for this VoicePart
            val synthLabel = "Synthesizing line ${index + 1}/${plannedParts.size}: ${part.speaker}"
            onStatus(synthLabel)

            var partError: String? = null
            if (customSynthesizer != null) {
                val customRes = customSynthesizer.synthesize(part)
                customRes.onSuccess { pcm ->
                    loadedPcm = pcm
                }.onFailure { err ->
                    partError = err.message ?: "Synthesis failed"
                }
            } else {
                if (useCartesia) {
                    val res = CartesiaTtsEngine.synthesizeLineWavBytes(
                        settings = settingsObj,
                        transcript = part.text,
                        category = part.voiceCategory,
                        speed = part.speed.coerceIn(0.65f, 1.35f),
                        volume = 1.05f
                    )
                    if (res.wavBytes != null) {
                        var decoded = CartesiaTtsEngine.decodeWavBytesToMonoPcm(res.wavBytes)
                        if (part.voiceCategory == CartesiaVoiceCategory.GHOST) {
                            decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                        }
                        if (decoded.isNotEmpty()) {
                            loadedPcm = decoded
                            cartesiaHits++
                        } else {
                            partError = "Cartesia returned empty audio"
                        }
                    } else if (res.error != null) {
                        partError = res.error
                    }
                }

                // Fallback to device TTS only when Cartesia is not active or failed on this line
                if (loadedPcm == null) {
                    coroutineContext.ensureActive()
                    if (!ttsReady) {
                        suspendCancellableCoroutine<Boolean> { cont ->
                            initTts { ok -> if (cont.isActive) cont.resume(ok) }
                        }
                    }
                    val engine = tts
                    if (engine != null && ttsReady) {
                        val tempWav = File(context.cacheDir, "tts_part_${index}_${System.nanoTime()}.wav")
                        try {
                            selectTtsLanguageForText(engine, part.text)
                            engine.setSpeechRate(part.speed.coerceIn(0.55f, 1.45f))
                            engine.setPitch(part.pitch.coerceIn(0.65f, 1.45f))
                            val ok = synthesizeSingleToFile(part.text, tempWav, "part_$index")
                            if (ok && tempWav.exists() && tempWav.length() > 44L) {
                                var decoded = readWavAsCanonicalMono(tempWav, SAMPLE_RATE)
                                if (part.voiceCategory == CartesiaVoiceCategory.GHOST) {
                                    decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                                }
                                if (decoded.isNotEmpty()) {
                                    loadedPcm = decoded
                                    partError = null
                                } else if (partError == null) {
                                    partError = "Device TTS produced empty audio"
                                }
                            } else if (partError == null) {
                                partError = "Device TTS synthesis failed"
                            }
                        } finally {
                            runCatching { tempWav.delete() }
                        }
                    } else if (partError == null) {
                        partError = "TTS engine unavailable"
                    }
                }
            }

            val finalRaw = loadedPcm
            if (finalRaw != null && finalRaw.isNotEmpty()) {
                val trimmed = TimelineSyncEngine.trimLeadingAndTrailingSilence(
                    pcm = finalRaw,
                    sampleRate = SAMPLE_RATE,
                    threshold = 240,
                    keepLeadMs = 8,
                    keepTailMs = 20
                )
                val cleanPcm = if (trimmed.isNotEmpty()) trimmed else finalRaw
                writePcm16Wav(cachedFile, cleanPcm, SAMPLE_RATE)
                synthHits++
                partPcmMap[part.id] = cleanPcm
                resolvedParts.add(
                    part.copy(
                        wavPath = cachedFile.absolutePath,
                        sampleCount = cleanPcm.size,
                        durationSec = cleanPcm.size.toFloat() / SAMPLE_RATE.toFloat(),
                        status = VoicePartStatus.READY,
                        error = null
                    )
                )
            } else {
                val errMsg = partError ?: "No audio generated"
                lastError = errMsg
                resolvedParts.add(
                    part.copy(
                        wavPath = null,
                        sampleCount = 0,
                        durationSec = 0f,
                        status = VoicePartStatus.FAILED,
                        error = errMsg
                    )
                )
            }
            onProgress((index + 1).toFloat() / totalCount.toFloat())
        }

        coroutineContext.ensureActive()

        val failedParts = resolvedParts.filter { it.status == VoicePartStatus.FAILED }
        val (timeline, updatedScenes) = TimelineSyncEngine.buildMasterTimeline(
            scenes = project.cartoonScenes,
            voiceParts = resolvedParts,
            sampleRate = SAMPLE_RATE
        )

        writeMasterVoicePartsWavStreaming(
            file = outFile,
            partPcmMap = partPcmMap,
            timeline = timeline,
            sampleRate = SAMPLE_RATE
        )

        val partSyncLog = TimelineSyncEngine.logPartDriftReport("VoicePartsMaster", timeline, fps)
        val sceneSyncLog = TimelineSyncEngine.logSceneSyncReport("VoiceMaster", timeline, fps)
        val syncLog = "$partSyncLog\n$sceneSyncLog"

        val label = when {
            useCartesia && cartesiaHits > 0 -> "Cartesia AI Multi-Voice"
            customSynthesizer != null -> "Master Audio (48 kHz)"
            else -> "Emotion Voiceover (48 kHz)"
        }
        val allReady = failedParts.isEmpty()
        val statusNote = when {
            failedParts.isNotEmpty() ->
                "${failedParts.size} line(s) failed — tap Retry (${failedParts.first().speaker}: ${failedParts.first().error ?: lastError ?: "error"})"
            cachedHits > 0 && synthHits == 0 ->
                "Master audio ready ($cachedHits cached parts, 48 kHz)"
            useCartesia && cartesiaHits > 0 ->
                "Synced $cartesiaHits AI voice lines ($cachedHits cached, 48 kHz)"
            else ->
                "Synced ${resolvedParts.size} voice parts ($cachedHits cached, 48 kHz)"
        }
        onStatus(statusNote)

        val updatedProject = project.copy(
            cartoonScenes = updatedScenes,
            voiceParts = resolvedParts,
            timeline = if (allReady || timeline.isAudioMaster) timeline else null,
            audioPath = if (allReady && outFile.exists() && timeline.totalSamples > 0L) outFile.absolutePath else null,
            audioName = if (allReady) label else null,
            audioOffsetSec = 0f
        )

        SynthesizedVoiceoverResult(
            wavFile = outFile,
            updatedProject = updatedProject,
            timeline = timeline,
            statusNote = statusNote,
            syncLog = syncLog,
            voiceParts = resolvedParts,
            failedParts = failedParts,
            cachedPartCount = cachedHits,
            synthesizedPartCount = synthHits
        )
    }

    /**
     * Backward-compatible wrapper routing straight through [synthesizeProjectVoicePartsMaster].
     */
    suspend fun synthesizeProjectVoiceoverMaster(
        project: ProjectDocument,
        cartesiaSettings: StudioSettings? = null,
        customCharacters: List<CharacterRig> = emptyList(),
        fps: Int = 30,
        onProgress: (Float) -> Unit = {},
        onStatus: (String) -> Unit = {}
    ): SynthesizedVoiceoverResult? = synthesizeProjectVoicePartsMaster(
        project = project,
        cartesiaSettings = cartesiaSettings,
        customCharacters = customCharacters,
        fps = fps,
        onProgress = onProgress,
        onStatus = onStatus
    )

    /**
     * Legacy convenience wrapper returning only the synthesized WAV file.
     * Prefer [synthesizeProjectVoiceoverMaster] so scene durations lock to the master audio timeline.
     */
    suspend fun synthesizeProjectVoiceoverWav(
        project: ProjectDocument,
        cartesiaSettings: StudioSettings? = null,
        customCharacters: List<CharacterRig> = emptyList(),
        onProgress: (Float) -> Unit = {},
        onStatus: (String) -> Unit = {}
    ): File? = synthesizeProjectVoiceoverMaster(
        project = project,
        cartesiaSettings = cartesiaSettings,
        customCharacters = customCharacters,
        onProgress = onProgress,
        onStatus = onStatus
    )?.wavFile

    /**
     * Synthesizes raw multi-line Bangla/English voiceover text with per-line auto voice category
     * (Boy/Girl/Young/Old/Ghost) via Cartesia AI when configured, or Android TTS fallback.
     */
    suspend fun synthesizeCustomScriptWav(
        rawText: String,
        baseSpeed: Float = 0.80f,
        basePitch: Float = 1.0f,
        preset: VoiceTonePreset = VoiceTonePreset.WARM_NARRATOR,
        cartesiaSettings: StudioSettings? = null,
        onProgress: (Float) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val useCartesia = cartesiaSettings?.isCartesiaReady == true
        if (!useCartesia && !ttsReady) {
            val ready = suspendCancellableCoroutine<Boolean> { cont ->
                initTts { ok -> if (cont.isActive) cont.resume(ok) }
            }
            if (!ready) return@withContext null
        }
        val report = StoryAndJsonEngine.analyzeRawVoiceoverText(rawText)
        if (report.lines.isEmpty()) return@withContext null

        val pcmSegments = mutableListOf<ShortArray>()
        report.lines.forEachIndexed { idx, line ->
            coroutineContext.ensureActive()
            val finalRate = (baseSpeed * line.emotion.speechRateFactor * preset.speedMultiplier).coerceIn(0.55f, 1.45f)
            val finalPitch = (basePitch * line.emotion.pitchFactor * preset.pitchMultiplier).coerceIn(0.65f, 1.45f)
            val cat = CartesiaTtsEngine.detectVoiceCategory(
                speaker = line.speaker,
                emotion = line.emotion,
                text = line.spokenText
            )

            var pcm: ShortArray? = null
            if (useCartesia && cartesiaSettings != null) {
                val res = CartesiaTtsEngine.synthesizeLineWavBytes(
                    settings = cartesiaSettings,
                    transcript = line.spokenText,
                    category = cat,
                    speed = finalRate.coerceIn(0.65f, 1.35f),
                    volume = 1.05f
                )
                if (res.wavBytes != null) {
                    var decoded = CartesiaTtsEngine.decodeWavBytesToMonoPcm(res.wavBytes)
                    if (cat == CartesiaVoiceCategory.GHOST) {
                        decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                    }
                    if (decoded.isNotEmpty()) pcm = decoded
                }
            }

            if (pcm == null) {
                coroutineContext.ensureActive()
                if (!ttsReady) {
                    suspendCancellableCoroutine<Boolean> { cont ->
                        initTts { ok -> if (cont.isActive) cont.resume(ok) }
                    }
                }
                val engine = tts
                if (engine != null && ttsReady) {
                    val tempWav = File(context.cacheDir, "tts_custom_${idx}_${System.nanoTime()}.wav")
                    try {
                        selectTtsLanguageForText(engine, line.spokenText)
                        engine.setSpeechRate(finalRate)
                        engine.setPitch(finalPitch)
                        val ok = synthesizeSingleToFile(line.spokenText, tempWav, "custom_$idx")
                        if (ok && tempWav.exists() && tempWav.length() > 44) {
                            var decoded = readWavAsCanonicalMono(tempWav)
                            if (cat == CartesiaVoiceCategory.GHOST) {
                                decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                            }
                            pcm = decoded
                        }
                    } finally {
                        runCatching { tempWav.delete() }
                    }
                }
            }

            if (pcm != null && pcm.isNotEmpty()) {
                val trimmed = TimelineSyncEngine.trimLeadingAndTrailingSilence(pcm, SAMPLE_RATE, threshold = 240, keepLeadMs = 8, keepTailMs = 20)
                val clean = if (trimmed.isNotEmpty()) trimmed else pcm
                pcmSegments.add(clean)
                val gapSamples = ((line.emotion.pauseAfterMs / 1000f) * SAMPLE_RATE).roundToInt()
                if (gapSamples > 0) pcmSegments.add(ShortArray(gapSamples))
            }
            onProgress((idx + 1).toFloat() / report.lines.size.toFloat())
        }
        val total = pcmSegments.sumOf { it.size.toLong() }
        if (total <= 0L) return@withContext null
        val outDir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = File(outDir, "voiceover_custom_${System.currentTimeMillis()}.wav")
        writeSegmentsPcm16WavStreaming(outFile, pcmSegments, total, SAMPLE_RATE)
        outFile
    }

    suspend fun synthesizeCartesiaPreviewWav(
        settings: StudioSettings,
        category: CartesiaVoiceCategory
    ): Result<File> = withContext(Dispatchers.IO) {
        val sample = CartesiaTtsEngine.buildPreviewSampleText(category)
        val res = CartesiaTtsEngine.synthesizeLineWavBytes(settings, sample, category, speed = 1.0f, volume = 1.0f)
        if (res.wavBytes == null) {
            return@withContext Result.failure(IllegalStateException(res.error ?: "Preview failed"))
        }
        var pcm = CartesiaTtsEngine.decodeWavBytesToMonoPcm(res.wavBytes)
        if (pcm.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Empty WAV decoded"))
        }
        if (category == CartesiaVoiceCategory.GHOST) {
            pcm = CartesiaTtsEngine.applyGhostEffect(pcm, SAMPLE_RATE)
        }
        val outDir = File(context.cacheDir, "cartesia_preview").apply { mkdirs() }
        val outFile = File(outDir, "preview_${category.id}.wav")
        writePcm16Wav(outFile, pcm, SAMPLE_RATE)
        Result.success(outFile)
    }

    private suspend fun synthesizeSingleToFile(text: String, file: File, utteranceId: String): Boolean =
        suspendCancellableCoroutine { cont ->
            val engine = tts
            if (engine == null || !ttsReady) {
                if (cont.isActive) cont.resume(false)
                return@suspendCancellableCoroutine
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(true)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(false)
                }
                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && cont.isActive) cont.resume(false)
                }
            })
            cont.invokeOnCancellation {
                runCatching { engine.stop() }
                runCatching { if (file.exists()) file.delete() }
            }
            val res = engine.synthesizeToFile(text, null, file, utteranceId)
            if (res != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resume(false)
            }
        }

    // -------------------------------------------------------------------------
    // MICROPHONE RECORDING (16-bit PCM WAV 48kHz Mono)
    // -------------------------------------------------------------------------

    fun startRecordingWav(outputFile: File): Boolean {
        if (isRecording) return false
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (_: SecurityException) {
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        audioRecord = record
        isRecording = true
        outputFile.parentFile?.mkdirs()

        val t = Thread({
            var fos: FileOutputStream? = null
            var totalBytes = 0L
            try {
                fos = FileOutputStream(outputFile)
                fos.write(ByteArray(44))
                val buf = ByteArray(minBuf)
                record.startRecording()
                while (isRecording) {
                    val read = record.read(buf, 0, buf.size)
                    if (read > 0) {
                        fos.write(buf, 0, read)
                        totalBytes += read
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { record.stop() }
                runCatching { record.release() }
                runCatching { fos?.flush(); fos?.close() }
                if (audioRecord === record) audioRecord = null
                if (totalBytes > 0L) {
                    runCatching { patchWavHeader(outputFile, totalBytes, SAMPLE_RATE, 1) }
                }
            }
        }, "2DStudioAudioRecord")
        recordingThread = t
        t.start()
        return true
    }

    fun stopRecording() {
        isRecording = false
        val t = recordingThread
        recordingThread = null
        if (t != null && t !== Thread.currentThread()) {
            runCatching { t.join(1200L) }
        }
    }

    private fun stopRecordingCleanup() {
        isRecording = false
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        recordingThread = null
    }

    // -------------------------------------------------------------------------
    // PLAYBACK (With Speed & Offset Sync)
    // -------------------------------------------------------------------------

    fun getCurrentPositionSec(): Float? {
        val mp = mediaPlayer ?: return null
        if (!mediaPlayerPrepared) return null
        return runCatching {
            if (mp.isPlaying) mp.currentPosition / 1000f else null
        }.getOrNull()
    }

    fun isAudioPlaying(): Boolean {
        val mp = mediaPlayer ?: return false
        if (!mediaPlayerPrepared) return false
        return runCatching { mp.isPlaying }.getOrDefault(false)
    }

    fun resolveDisplayName(uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBefore('?')?.takeIf { it.isNotBlank() }
            ?: "Uploaded Audio"
    }

    fun playAudioFile(path: String, startSec: Float = 0f, playbackRate: Float = 1.0f, onComplete: () -> Unit = {}) {
        stopPlayback()
        val f = File(path)
        if (!f.exists()) return
        val mp = MediaPlayer()
        mediaPlayer = mp
        mediaPlayerPrepared = false
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.setOnPreparedListener { player ->
                if (mediaPlayer !== player) return@setOnPreparedListener
                mediaPlayerPrepared = true
                runCatching {
                    val seekMs = (startSec * 1000f).roundToInt().coerceIn(0, (player.duration - 1).coerceAtLeast(0))
                    player.seekTo(seekMs)
                    runCatching {
                        player.playbackParams = player.playbackParams.setSpeed(playbackRate.coerceIn(0.5f, 2.0f))
                    }
                    player.start()
                }.onFailure {
                    stopPlayback()
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                if (mediaPlayer === player) stopPlayback()
                true
            }
            mp.setOnCompletionListener { player ->
                if (mediaPlayer === player) onComplete()
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        mediaPlayerPrepared = false
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        stopSfxPlayback()
    }

    fun playSfxFile(path: String, startSec: Float = 0f, playbackRate: Float = 1.0f) {
        stopSfxPlayback()
        val f = File(path)
        if (!f.exists() || f.length() <= 44) return
        val mp = MediaPlayer()
        sfxMediaPlayer = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.setOnPreparedListener { player ->
                if (sfxMediaPlayer !== player) return@setOnPreparedListener
                runCatching {
                    val seekMs = (startSec * 1000f).roundToInt().coerceIn(0, (player.duration - 1).coerceAtLeast(0))
                    player.seekTo(seekMs)
                    runCatching {
                        player.playbackParams = player.playbackParams.setSpeed(playbackRate.coerceIn(0.5f, 2.0f))
                    }
                    player.start()
                }.onFailure {
                    stopSfxPlayback()
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                if (sfxMediaPlayer === player) stopSfxPlayback()
                true
            }
            mp.setOnCompletionListener { player ->
                if (sfxMediaPlayer === player) stopSfxPlayback()
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            stopSfxPlayback()
        }
    }

    fun stopSfxPlayback() {
        val mp = sfxMediaPlayer
        sfxMediaPlayer = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
    }

    suspend fun renderProjectSfxCacheWav(project: ProjectDocument): File? = withContext(Dispatchers.Default) {
        if (!SoundEffectsEngine.hasActiveSfx(project)) return@withContext null
        val dir = File(context.cacheDir, "sfx_cache").apply { mkdirs() }
        val key = SoundEffectsEngine.buildSfxCacheKey(project)
        val outFile = File(dir, "sfx_$key.wav")
        if (outFile.exists() && outFile.length() > 44) return@withContext outFile

        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { runCatching { it.delete() } }

        val voicePcm = project.audioPath
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 44 }
            ?.let { readWavAsCanonicalMono(it) }
        val sfxPcm = SoundEffectsEngine.renderProjectSfxPcm(project, voicePcm)
        SoundEffectsEngine.writeWavFile(outFile, sfxPcm, SAMPLE_RATE)
        outFile
    }

    // -------------------------------------------------------------------------
    // IMPORT ANY AUDIO (MP3 / WAV / M4A / AAC / OGG) -> 48kHz MONO WAV
    // -------------------------------------------------------------------------

    suspend fun importAudioUriToWav(uri: Uri, targetName: String = "imported_${UUID.randomUUID().toString().take(6)}.wav"): File? =
        withContext(Dispatchers.IO) {
            val outDir = File(context.filesDir, "audio").apply { mkdirs() }
            val outFile = File(outDir, targetName)
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri, null)
                var audioTrackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        format = fmt
                        break
                    }
                }
                if (audioTrackIdx < 0 || format == null) {
                    return@withContext tryCopyRawWavFallback(uri, outFile)
                }

                extractor.selectTrack(audioTrackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext tryCopyRawWavFallback(uri, outFile)
                var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
                var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val pcmStream = ByteArrayOutputStream()
                val info = MediaCodec.BufferInfo()
                var sawInputEOS = false
                var sawOutputEOS = false
                var idleRetries = 0

                while (!sawOutputEOS && idleRetries < 240) {
                    coroutineContext.ensureActive()
                    var progressed = false
                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(5000)
                        if (inIdx >= 0) {
                            progressed = true
                            val buf = codec.getInputBuffer(inIdx)
                            if (buf == null) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                            } else {
                                val sampleSize = extractor.readSampleData(buf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEOS = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 5000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            progressed = true
                            val newFmt = codec.outputFormat
                            if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                pcmEncoding = newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                        }
                        outIdx >= 0 -> {
                            progressed = true
                            if (info.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null) {
                                    val chunk = ByteArray(info.size)
                                    outBuf.position(info.offset)
                                    outBuf.get(chunk)
                                    pcmStream.write(chunk)
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                    }
                    if (progressed) idleRetries = 0 else idleRetries++
                }

                val rawBytes = pcmStream.toByteArray()
                val mono = decodeRawPcmToMono16(rawBytes, srcChannels, pcmEncoding)
                if (mono.isEmpty()) return@withContext tryCopyRawWavFallback(uri, outFile)
                val resampled = resampleLinear(mono, srcSampleRate, SAMPLE_RATE)
                writePcm16Wav(outFile, resampled, SAMPLE_RATE)
                outFile
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                tryCopyRawWavFallback(uri, outFile)
            } finally {
                runCatching { codec?.stop(); codec?.release() }
                runCatching { extractor.release() }
            }
        }

    private fun decodeRawPcmToMono16(rawBytes: ByteArray, channels: Int, pcmEncoding: Int): ShortArray {
        val ch = max(1, channels)
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val fb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                val frames = fb.remaining() / ch
                ShortArray(frames) { i ->
                    var sum = 0f
                    for (c in 0 until ch) sum += fb.get(i * ch + c)
                    ((sum / ch).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
                }
            }
            AudioFormat.ENCODING_PCM_8BIT -> {
                val frames = rawBytes.size / ch
                ShortArray(frames) { i ->
                    var sum = 0
                    for (c in 0 until ch) {
                        val u = rawBytes[i * ch + c].toInt() and 0xFF
                        sum += (u - 128) shl 8
                    }
                    (sum / ch).coerceIn(-32767, 32767).toShort()
                }
            }
            else -> {
                val sb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val frames = sb.remaining() / ch
                ShortArray(frames) { i ->
                    var sum = 0
                    for (c in 0 until ch) sum += sb.get(i * ch + c).toInt()
                    (sum / ch).toShort()
                }
            }
        }
    }

    private fun tryCopyRawWavFallback(uri: Uri, outFile: File): File? {
        return try {
            val temp = File(context.cacheDir, "wav_raw_${System.nanoTime()}.wav")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            } ?: return null
            val mono = readWavAsCanonicalMono(temp, SAMPLE_RATE)
            temp.delete()
            if (mono.isEmpty()) null else {
                writePcm16Wav(outFile, mono, SAMPLE_RATE)
                outFile
            }
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------------------
    // AUDIO DSP: NORMALIZE, NOISE GATE, TRIM SILENCE, PITCH/SPEED EFFECT
    // -------------------------------------------------------------------------

    suspend fun processWavEffect(
        sourceFile: File,
        normalize: Boolean = false,
        noiseGate: Boolean = false,
        trimSilence: Boolean = false,
        pitchShift: Float = 1.0f,
        speedScale: Float = 1.0f
    ): File = withContext(Dispatchers.IO) {
        var samples = readWavAsCanonicalMono(sourceFile, SAMPLE_RATE)
        if (samples.isEmpty()) return@withContext sourceFile

        if (trimSilence) {
            val thr = 380
            var start = 0
            while (start < samples.size - 1 && abs(samples[start].toInt()) < thr) start++
            var end = samples.size - 1
            while (end > start && abs(samples[end].toInt()) < thr) end--
            val padStart = max(0, start - (SAMPLE_RATE * 0.08f).toInt())
            val padEnd = min(samples.size, end + (SAMPLE_RATE * 0.12f).toInt())
            if (padEnd > padStart) {
                samples = samples.copyOfRange(padStart, padEnd)
            }
        }

        if (noiseGate) {
            val gateThr = 420
            for (i in samples.indices) {
                if (abs(samples[i].toInt()) < gateThr) {
                    samples[i] = (samples[i].toInt() / 4).toShort()
                }
            }
        }

        if (normalize) {
            var peak = 1
            for (s in samples) peak = max(peak, abs(s.toInt()))
            val gain = (29000f / peak.toFloat()).coerceAtMost(6.0f)
            for (i in samples.indices) {
                samples[i] = (samples[i] * gain).roundToInt().coerceIn(-32767, 32767).toShort()
            }
        }

        val combinedFactor = (pitchShift * speedScale).coerceIn(0.6f, 1.6f)
        if (abs(combinedFactor - 1.0f) > 0.03f) {
            val newLen = (samples.size / combinedFactor).roundToInt().coerceAtLeast(1)
            val shifted = ShortArray(newLen)
            for (i in 0 until newLen) {
                val srcPos = i * combinedFactor
                val i0 = floor(srcPos).toInt().coerceIn(0, samples.size - 1)
                val i1 = (i0 + 1).coerceAtMost(samples.size - 1)
                val frac = srcPos - i0
                shifted[i] = (samples[i0] * (1f - frac) + samples[i1] * frac).roundToInt().toShort()
            }
            samples = shifted
        }

        val outFile = File(sourceFile.parentFile, "fx_${System.currentTimeMillis()}_${sourceFile.name}")
        writePcm16Wav(outFile, samples, SAMPLE_RATE)
        outFile
    }

    // -------------------------------------------------------------------------
    // WAVEFORM + SILENCE SEGMENTATION + F0 PITCH SPEAKER CLUSTERING (Audio-to-Video)
    // -------------------------------------------------------------------------

    suspend fun analyzeAudioWav(wavFile: File, targetSpeakers: Int = 0): AudioAnalysisResult =
        withContext(Dispatchers.IO) {
            val pcm = readWavAsCanonicalMono(wavFile, SAMPLE_RATE)
            analyzePcmSamples(pcm, SAMPLE_RATE, targetSpeakers)
        }

    fun analyzePcmSamples(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE, targetSpeakers: Int = 0): AudioAnalysisResult {
        if (pcm.isEmpty()) {
            return AudioAnalysisResult(0f, sampleRate, emptyList(), emptyList(), emptyList(), 0.05f)
        }
        val durationSec = pcm.size.toFloat() / sampleRate.toFloat()

        val barCount = 120
        val chunk = max(1, pcm.size / barCount)
        val peaks = (0 until barCount).map { b ->
            val s0 = b * chunk
            val s1 = min(pcm.size, s0 + chunk)
            var maxAmp = 0
            for (k in s0 until s1) {
                val v = abs(pcm[k].toInt())
                if (v > maxAmp) maxAmp = v
            }
            (maxAmp / 32768f).coerceIn(0.02f, 1f)
        }

        val winSec = 0.05f
        val winSamples = max(1, (winSec * sampleRate).roundToInt())
        val numWindows = max(1, pcm.size / winSamples)
        val rms = FloatArray(numWindows)
        var maxRms = 1e-5f
        for (w in 0 until numWindows) {
            var sumSq = 0.0
            val base = w * winSamples
            val end = min(pcm.size, base + winSamples)
            val count = max(1, end - base)
            for (j in base until end) {
                val v = pcm[j] / 32768.0
                sumSq += v * v
            }
            rms[w] = sqrt(sumSq / count).toFloat()
            if (rms[w] > maxRms) maxRms = rms[w]
        }

        val envNorm = List(numWindows) { i ->
            val a = rms[(i - 1).coerceAtLeast(0)]
            val b = rms[i]
            val c = rms[(i + 1).coerceAtMost(numWindows - 1)]
            val smooth = (a * 0.25f + b * 0.50f + c * 0.25f)
            ((smooth / maxRms.coerceAtLeast(0.015f)) * 1.15f).coerceIn(0f, 1f)
        }

        val sortedRms = rms.sortedArray()
        val noiseFloor = sortedRms[(sortedRms.size * 0.20f).toInt().coerceIn(0, sortedRms.lastIndex)]
        val speechStartThr = max(0.015f, max(noiseFloor * 2.4f, maxRms * 0.14f))
        val speechKeepThr = max(0.010f, speechStartThr * 0.62f)

        val rawSpans = mutableListOf<Pair<Float, Float>>()
        var activeStart = -1
        var silenceCount = 0
        for (w in 0 until numWindows) {
            val energy = rms[w]
            if (activeStart < 0) {
                if (energy >= speechStartThr) {
                    activeStart = w
                    silenceCount = 0
                }
            } else {
                if (energy >= speechKeepThr) {
                    silenceCount = 0
                } else {
                    silenceCount++
                    if (silenceCount >= 8) {
                        val endW = w - silenceCount + 1
                        if (endW > activeStart) {
                            rawSpans.add((activeStart * winSec) to (endW * winSec))
                        }
                        activeStart = -1
                        silenceCount = 0
                    }
                }
            }
        }
        if (activeStart >= 0) {
            val endW = (numWindows - silenceCount).coerceAtLeast(activeStart + 1)
            val endSec = if (silenceCount > 0) (endW * winSec).coerceAtMost(durationSec) else durationSec
            rawSpans.add((activeStart * winSec) to endSec)
        }

        val mergedSpans = mutableListOf<Pair<Float, Float>>()
        for (span in rawSpans) {
            val prev = mergedSpans.lastOrNull()
            if (prev != null && (span.first - prev.second) < 0.34f) {
                mergedSpans[mergedSpans.lastIndex] = prev.first to span.second
            } else {
                mergedSpans.add(span)
            }
        }
        val cleanSpans = mergedSpans.filter { (s, e) -> (e - s) >= 0.18f }.ifEmpty {
            listOf(0f to durationSec)
        }

        val utterances = cleanSpans.map { (s, e) ->
            val f0 = estimateMedianF0(pcm, sampleRate, s, e)
            UtteranceSegment(s, e, f0, 0)
        }.toMutableList()

        val k = if (targetSpeakers in 1..3) targetSpeakers else {
            val voiced = utterances.map { it.pitchHz }.filter { it > 60f }
            if (voiced.size < 2) 1 else {
                val spread = (voiced.max() - voiced.min())
                when {
                    spread > 95f && voiced.size >= 3 -> 3
                    spread > 50f -> 2
                    else -> 1
                }
            }
        }

        val clustered = if (k == 1) {
            utterances.map { it.copy(speakerCluster = 0) }
        } else {
            val pitches = utterances.map { it.pitchHz }.filter { it > 60f }.sorted()
            val lowPivot = pitches.getOrElse(pitches.size / 3) { 130f }
            val highPivot = pitches.getOrElse((pitches.size * 2) / 3) { 210f }
            utterances.map { u ->
                val cluster = when {
                    k == 2 -> if (u.pitchHz > (lowPivot + highPivot) * 0.5f) 1 else 0
                    u.pitchHz < lowPivot -> 0
                    u.pitchHz > highPivot -> 2
                    else -> 1
                }
                u.copy(speakerCluster = cluster)
            }
        }

        return AudioAnalysisResult(durationSec, sampleRate, peaks, clustered, envNorm, winSec)
    }

    fun estimateSpeechWeight(text: String): Float {
        val clean = StoryAndJsonEngine.cleanSpokenLine(text)
        if (clean.isBlank()) return 1.0f
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return 1.0f
        val weights = com.studio.app.engine.render.SpeechSyncHelper.computeWordWeights(words)
        return weights.sum().coerceAtLeast(0.8f)
    }

    fun computeActiveSpeechSpan(
        segStart: Float,
        segEnd: Float,
        analysis: AudioAnalysisResult
    ): Pair<Float, Float> {
        val dur = (segEnd - segStart).coerceAtLeast(0.1f)
        val overlapping = analysis.utterances.filter { u ->
            u.endSec > segStart + 0.04f && u.startSec < segEnd - 0.04f
        }
        if (overlapping.isNotEmpty()) {
            val absStart = overlapping.minOf { it.startSec }.coerceIn(segStart, segEnd)
            val absEnd = overlapping.maxOf { it.endSec }.coerceIn(absStart, segEnd)
            if (absEnd - absStart >= 0.14f) {
                return (absStart - segStart).coerceIn(0f, dur) to (absEnd - segStart).coerceIn(0f, dur)
            }
        }
        val env = analysis.rmsEnvelope
        val step = analysis.envelopeStepSec
        if (env.isNotEmpty() && step > 0f) {
            val i0 = (segStart / step).toInt().coerceIn(0, env.lastIndex)
            val i1 = (segEnd / step).toInt().coerceIn(i0, env.lastIndex)
            var peak = 0f
            for (i in i0..i1) if (env[i] > peak) peak = env[i]
            if (peak > 0.03f) {
                val thr = (peak * 0.18f).coerceAtLeast(0.03f)
                var first = -1
                var last = -1
                for (i in i0..i1) {
                    if (env[i] >= thr) {
                        if (first < 0) first = i
                        last = i
                    }
                }
                if (first >= 0 && last > first) {
                    val relS = ((first * step) - segStart).coerceIn(0f, dur)
                    val relE = (((last + 1) * step) - segStart).coerceIn(relS + 0.12f, dur)
                    return relS to relE
                }
            }
        }
        return -1f to -1f
    }

    fun computeExactBoundaries(
        lines: List<String>,
        analysis: AudioAnalysisResult
    ): List<Float> {
        val totalDur = analysis.durationSec.coerceAtLeast(0.5f)
        val n = lines.size
        if (n <= 0) return listOf(0f, totalDur)
        if (n == 1) return listOf(0f, totalDur)

        val utts = analysis.utterances
            .filter { it.endSec > it.startSec && it.startSec < totalDur }
            .sortedBy { it.startSec }
        val weights = lines.map { estimateSpeechWeight(it) }
        val totalWeight = weights.sum().coerceAtLeast(0.01f)

        val rawBoundaries: FloatArray = when {
            utts.size == n -> {
                FloatArray(n + 1) { i ->
                    when (i) {
                        0 -> 0f
                        n -> totalDur
                        else -> ((utts[i - 1].endSec + utts[i].startSec) * 0.5f).coerceIn(0f, totalDur)
                    }
                }
            }
            utts.size > n -> {
                partitionUtterancesWithDp(utts, weights, totalDur)
            }
            else -> {
                val activeStart = utts.firstOrNull()?.startSec ?: 0f
                val activeEnd = utts.lastOrNull()?.endSec?.coerceAtLeast(activeStart + 0.5f) ?: totalDur
                val spanDur = (activeEnd - activeStart).coerceAtLeast(0.4f)
                val b = FloatArray(n + 1)
                b[0] = 0f
                b[n] = totalDur
                var cumW = 0f
                for (i in 1 until n) {
                    cumW += weights[i - 1]
                    val target = activeStart + (cumW / totalWeight) * spanDur
                    val prevB = b[i - 1]
                    val minAllow = (prevB + 0.35f).coerceAtMost(totalDur - (n - i) * 0.25f)
                    val maxAllow = (totalDur - (n - i) * 0.25f).coerceAtLeast(minAllow)
                    b[i] = snapToEnergyValley(target, minAllow, maxAllow, analysis)
                }
                b
            }
        }

        rawBoundaries[0] = 0f
        rawBoundaries[n] = totalDur
        val minSeg = min(0.65f, totalDur / (n * 1.4f))
        for (i in 1 until n) {
            val lo = rawBoundaries[i - 1] + minSeg
            val hi = totalDur - (n - i) * minSeg
            rawBoundaries[i] = if (lo <= hi) rawBoundaries[i].coerceIn(lo, hi) else (totalDur * i / n.toFloat())
        }
        return rawBoundaries.toList()
    }

    private fun partitionUtterancesWithDp(
        utts: List<UtteranceSegment>,
        weights: List<Float>,
        totalDur: Float
    ): FloatArray {
        val m = utts.size
        val n = weights.size
        val totalW = weights.sum().coerceAtLeast(0.01f)
        val totalSpeech = utts.sumOf { (it.endSec - it.startSec).toDouble() }.toFloat().coerceAtLeast(0.1f)
        val speechPrefix = FloatArray(m + 1)
        for (i in 0 until m) speechPrefix[i + 1] = speechPrefix[i] + (utts[i].endSec - utts[i].startSec).coerceAtLeast(0.05f)

        val inf = 1e12
        val dp = Array(n + 1) { DoubleArray(m + 1) { inf } }
        val prevIdx = Array(n + 1) { IntArray(m + 1) { 0 } }
        dp[0][0] = 0.0

        for (line in 1..n) {
            val targetSpeech = (weights[line - 1] / totalW) * totalSpeech
            val minEnd = line
            val maxEnd = m - (n - line)
            for (end in minEnd..maxEnd) {
                val minStart = line - 1
                val maxStart = end - 1
                for (start in minStart..maxStart) {
                    if (dp[line - 1][start] >= inf) continue
                    val grpSpeech = speechPrefix[end] - speechPrefix[start]
                    val err = (grpSpeech - targetSpeech).toDouble()
                    val ratioCost = (err * err) / (targetSpeech.toDouble().coerceAtLeast(0.25))
                    val gapBonus = if (end < m) {
                        val gap = (utts[end].startSec - utts[end - 1].endSec).coerceAtLeast(0f)
                        min(gap * 1.4f, 1.8f).toDouble()
                    } else 0.0
                    val cost = dp[line - 1][start] + ratioCost - gapBonus
                    if (cost < dp[line][end]) {
                        dp[line][end] = cost
                        prevIdx[line][end] = start
                    }
                }
            }
        }

        val cutUtts = IntArray(n + 1)
        var cur = m
        for (line in n downTo 1) {
            cutUtts[line] = cur
            cur = prevIdx[line][cur]
        }

        return FloatArray(n + 1) { i ->
            when (i) {
                0 -> 0f
                n -> totalDur
                else -> {
                    val uIdx = cutUtts[i].coerceIn(1, m - 1)
                    ((utts[uIdx - 1].endSec + utts[uIdx].startSec) * 0.5f).coerceIn(0f, totalDur)
                }
            }
        }
    }

    private fun snapToEnergyValley(
        targetSec: Float,
        minSec: Float,
        maxSec: Float,
        analysis: AudioAnalysisResult
    ): Float {
        val env = analysis.rmsEnvelope
        val step = analysis.envelopeStepSec
        if (env.isEmpty() || step <= 0f) return targetSec.coerceIn(minSec, maxSec)
        val searchLo = max(minSec, targetSec - 0.55f)
        val searchHi = min(maxSec, targetSec + 0.55f)
        val i0 = (searchLo / step).toInt().coerceIn(0, env.lastIndex)
        val i1 = (searchHi / step).toInt().coerceIn(i0, env.lastIndex)
        var bestIdx = (targetSec / step).toInt().coerceIn(i0, i1)
        var bestScore = Float.MAX_VALUE
        for (idx in i0..i1) {
            val t = idx * step
            val distPenalty = abs(t - targetSec) * 0.28f
            val score = env[idx] + distPenalty
            if (score < bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        return (bestIdx * step).coerceIn(minSec, maxSec)
    }

    /**
     * Automatically aligns every scene & subtitle of an EXISTING 2D project
     * to an uploaded/recorded audio track's exact silence pauses, speaking weights, and total duration.
     * Guarantees ZERO drift: `totalDurationSec == analysis.durationSec` and `audioOffsetSec == 0f`.
     */
    fun alignExistingProjectToAudio(
        project: ProjectDocument,
        wavPath: String,
        wavName: String,
        analysis: AudioAnalysisResult
    ): ProjectDocument {
        val totalDur = analysis.durationSec.coerceAtLeast(0.5f)
        val scenes = project.cartoonScenes
        if (scenes.isEmpty()) {
            return project.copy(audioPath = wavPath, audioName = wavName, audioOffsetSec = 0f)
        }
        val hasTitle = scenes.first().isTitleCard && scenes.size > 1
        val spokenScenes = if (hasTitle) scenes.drop(1) else scenes
        val leadSilence = analysis.utterances.firstOrNull()?.startSec ?: 0f
        val titleDur = if (hasTitle) {
            if (leadSilence >= 0.8f) leadSilence.coerceIn(0.8f, 2.8f) else 1.2f.coerceAtMost(totalDur * 0.16f)
        } else 0f

        val shiftedAnalysis = if (hasTitle && titleDur > 0f) {
            val remain = (totalDur - titleDur).coerceAtLeast(0.5f)
            val trimmedUtts = analysis.utterances.mapNotNull { u ->
                val s = (u.startSec - titleDur).coerceAtLeast(0f)
                val e = (u.endSec - titleDur).coerceAtMost(remain)
                if (e > s + 0.08f) u.copy(startSec = s, endSec = e) else null
            }
            val startBin = (titleDur / analysis.envelopeStepSec).toInt().coerceIn(0, analysis.rmsEnvelope.size)
            val shiftedEnv = if (startBin < analysis.rmsEnvelope.size) {
                analysis.rmsEnvelope.subList(startBin, analysis.rmsEnvelope.size)
            } else emptyList()
            analysis.copy(durationSec = remain, utterances = trimmedUtts, rmsEnvelope = shiftedEnv)
        } else analysis

        val boundaries = computeExactBoundaries(spokenScenes.map { it.spokenLine.ifBlank { it.text } }, shiftedAnalysis)
        val syncedSpoken = spokenScenes.mapIndexed { idx, sc ->
            val segS = boundaries[idx]
            val segE = boundaries[idx + 1]
            val segDur = (segE - segS).coerceAtLeast(0.4f)
            val (spStart, spEnd) = computeActiveSpeechSpan(segS, segE, shiftedAnalysis)
            sc.copy(durationSec = segDur, speechStartSec = spStart, speechEndSec = spEnd)
        }
        val finalScenes = if (hasTitle) {
            listOf(scenes.first().copy(durationSec = titleDur, speechStartSec = -1f, speechEndSec = -1f)) + syncedSpoken
        } else syncedSpoken

        return project.copy(
            cartoonScenes = finalScenes,
            audioPath = wavPath,
            audioName = wavName,
            audioOffsetSec = 0f
        )
    }

    fun buildAudioToVideoProject(
        title: String,
        transcript: String,
        wavPath: String,
        wavName: String,
        analysis: AudioAnalysisResult,
        ratio: AspectRatio
    ): ProjectDocument {
        val rawLines = StoryAndJsonEngine.splitSmartLines(transcript)
        val totalDur = analysis.durationSec.coerceAtLeast(1.0f)

        val clusterActors = listOf(
            MotionXCatalog.characters.first { it.id == "rafi" },
            MotionXCatalog.characters.first { it.id == "mina" },
            MotionXCatalog.characters.first { it.id == "kid_boy" }
        )

        val defaultBgId = MotionXCatalog.detectBackgroundIdOrNull("$title $transcript") ?: "courtyard"
        val utterances = analysis.utterances.ifEmpty { listOf(UtteranceSegment(0f, totalDur, 140f, 0)) }

        val useTranscript = rawLines.isNotEmpty()
        val effectiveLines = if (useTranscript) rawLines else utterances.map { "" }
        val boundaries = computeExactBoundaries(effectiveLines, analysis)

        val lineSpeakers = effectiveLines.mapIndexed { idx, raw ->
            val cleaned = StoryAndJsonEngine.stripListPrefix(raw)
            val colon = cleaned.indexOf(':')
            if (colon in 1..25 && !cleaned.substring(0, colon).trim().all { it.isDigit() }) {
                cleaned.substring(0, colon).trim()
            } else {
                val midT = (boundaries[idx] + boundaries[idx + 1]) * 0.5f
                val matchingUtt = utterances.firstOrNull { midT in it.startSec..it.endSec }
                    ?: utterances.minByOrNull { abs(((it.startSec + it.endSec) * 0.5f) - midT) }
                    ?: utterances[0]
                clusterActors[matchingUtt.speakerCluster % clusterActors.size].name
            }
        }

        val scenes = mutableListOf<CartoonScene>()
        var prevEmo: CharacterEmotion? = null
        var prevBg = defaultBgId
        var prevTimeOfDay: TimeOfDay? = StoryAndJsonEngine.detectTimeOfDayOrNull("$title $transcript", defaultBgId)
        var prevSpeaker = ""
        val stageSlots = mutableMapOf<String, Float>()

        effectiveLines.forEachIndexed { idx, rawLine ->
            val segStart = boundaries[idx]
            val segEnd = boundaries[idx + 1]
            val segDur = (segEnd - segStart).coerceAtLeast(0.4f)

            val stripped = StoryAndJsonEngine.stripListPrefix(rawLine)
            val colon = stripped.indexOf(':')
            val speakerName = lineSpeakers[idx]
            val spokenText = when {
                !useTranscript -> ""
                colon in 1..25 && !stripped.substring(0, colon).trim().all { it.isDigit() } ->
                    stripped.substring(colon + 1).trim()
                else -> stripped.trim()
            }

            val emo = if (spokenText.isNotBlank()) {
                StoryAndJsonEngine.detectEmotionExtreme(spokenText, speakerName, prevEmo, idx, effectiveLines.size)
            } else prevEmo ?: CharacterEmotion.NORMAL
            prevEmo = emo

            val sceneBg = if (spokenText.isNotBlank()) MotionXCatalog.detectBackgroundIdOrNull(spokenText) ?: prevBg else prevBg
            val isNewPlace = sceneBg != prevBg
            prevBg = sceneBg

            val activeRig = MotionXCatalog.findCharacterByNameOrId(speakerName)
            val mentioned = if (spokenText.isNotBlank()) {
                MotionXCatalog.findAllCharactersInText(
                    spokenText,
                    excludeIds = setOf(activeRig.id),
                    limit = 2,
                    allowRoleWords = false
                )
            } else emptyList()
            val nextSpeaker = ((idx + 1) until lineSpeakers.size)
                .asSequence()
                .map { lineSpeakers[it] }
                .firstOrNull { !it.equals(speakerName, true) }
                .orEmpty()
            val partnerName = when {
                prevSpeaker.isNotBlank() && !prevSpeaker.equals(speakerName, true) -> prevSpeaker
                nextSpeaker.isNotBlank() -> nextSpeaker
                else -> ""
            }
            val companionRig = mentioned.firstOrNull()
                ?: if (partnerName.isNotBlank()) MotionXCatalog.findCharacterByNameOrId(partnerName)
                else clusterActors.firstOrNull { it.id != activeRig.id } ?: clusterActors[1]

            val cast = (listOf(activeRig, companionRig) + mentioned).distinctBy { it.id }.take(3)
            val positioned = StoryAndJsonEngine.assignStableActorSlots(cast, stageSlots)
            val leadX = positioned.firstOrNull { it.first.id == activeRig.id }?.second ?: 0.34f
            val partnerX = positioned.firstOrNull { it.first.id != activeRig.id }?.second
            val action = if (spokenText.isNotBlank()) {
                StoryAndJsonEngine.detectActionExtreme(spokenText, emo).let {
                    if (it in setOf(CharacterAction.IDLE, CharacterAction.THINK)) CharacterAction.TALK else it
                }
            } else CharacterAction.TALK

            val sharedLocomotion = action == CharacterAction.RUN || action == CharacterAction.WALK
            val actors = positioned.map { (rig, x) ->
                val isLead = rig.id == activeRig.id
                ActorSpec(
                    id = rig.id,
                    name = if (isLead) speakerName else rig.name,
                    x = x,
                    action = if (sharedLocomotion) action else if (isLead) action else CharacterAction.IDLE,
                    emotion = if (isLead) emo else CharacterEmotion.NORMAL,
                    facingLeft = when {
                        sharedLocomotion -> false
                        isLead && partnerX != null -> x > partnerX
                        !isLead -> x > leadX
                        else -> x > 0.55f
                    }
                )
            }.sortedBy { it.x }
            prevSpeaker = speakerName

            val sceneTod = StoryAndJsonEngine.detectTimeOfDayExtreme(
                spokenText, sceneBg, fallback = prevTimeOfDay ?: TimeOfDay.DAY
            )
            prevTimeOfDay = sceneTod

            val (spStart, spEnd) = computeActiveSpeechSpan(segStart, segEnd, analysis)
            val (shot, move) = StoryAndJsonEngine.detectCameraExtreme(spokenText, emo, actors.size, isNewPlace)
            scenes.add(
                CartoonScene(
                    speaker = speakerName,
                    text = spokenText,
                    voiceText = spokenText,
                    emotion = emo,
                    bgId = sceneBg,
                    durationSec = segDur,
                    cameraShot = shot,
                    cameraMove = move,
                    actors = actors,
                    animals = if (spokenText.isNotBlank()) StoryAndJsonEngine.detectAnimalsExtreme(spokenText) else emptyList(),
                    vehicles = if (spokenText.isNotBlank()) StoryAndJsonEngine.detectVehiclesExtreme(spokenText) else emptyList(),
                    timeOfDay = sceneTod,
                    motionGraphic = if (spokenText.isNotBlank()) StoryAndJsonEngine.autoDetectMotionGraphic(spokenText, speakerName) else null,
                    timeLabel = if (spokenText.isNotBlank()) StoryAndJsonEngine.extractTimeLabel(spokenText) else "",
                    locationLabel = StoryAndJsonEngine.extractLocationLabel(spokenText, sceneBg),
                    showSpeechBubble = spokenText.isNotBlank(),
                    speechStartSec = spStart,
                    speechEndSec = spEnd
                )
            )
        }

        return ProjectDocument(
            title = title.ifBlank { wavName.substringBeforeLast('.') },
            aspectRatio = ratio,
            cartoonScenes = scenes,
            audioPath = wavPath,
            audioName = wavName,
            audioOffsetSec = 0f,
            voiceoverSpeed = 0.84f
        )
    }

    private fun estimateMedianF0(pcm: ShortArray, sr: Int, startSec: Float, endSec: Float): Float {
        val factor = max(1, sr / 8000)
        val dsr = sr.toFloat() / factor
        val sIdx = (startSec * sr).roundToInt().coerceIn(0, pcm.size - 1)
        val eIdx = (endSec * sr).roundToInt().coerceIn(sIdx + 1, pcm.size)
        val monoLen = (eIdx - sIdx) / factor
        val frameLen = (0.04f * dsr).roundToInt()
        if (monoLen < frameLen + 16) return 145f

        val loLag = max(2, (dsr / 380f).toInt())
        val hiLag = min(frameLen - 4, (dsr / 75f).toInt())
        val f0List = mutableListOf<Float>()

        var pos = 0
        val step = (0.05f * dsr).roundToInt().coerceAtLeast(1)
        while (pos + frameLen < monoLen) {
            var ac0 = 0.0
            for (j in 0 until frameLen) {
                val v = pcm[sIdx + (pos + j) * factor].toDouble()
                ac0 += v * v
            }
            if (ac0 > 1e6) {
                var bestLag = 0
                var bestR = 0.0
                for (lag in loLag..hiLag) {
                    var sum = 0.0
                    val lim = frameLen - lag
                    for (j in 0 until lim) {
                        val a = pcm[sIdx + (pos + j) * factor].toDouble()
                        val b = pcm[sIdx + (pos + j + lag) * factor].toDouble()
                        sum += a * b
                    }
                    val r = (sum / lim) / (ac0 / frameLen)
                    if (r > bestR) {
                        bestR = r
                        bestLag = lag
                    }
                }
                if (bestLag > 0 && bestR > 0.45) {
                    f0List.add(dsr / bestLag)
                }
            }
            pos += step
        }
        if (f0List.isEmpty()) return 145f
        f0List.sort()
        return f0List[f0List.size / 2]
    }

    // -------------------------------------------------------------------------
    // WAV I/O HELPERS
    // -------------------------------------------------------------------------

    fun readWavAsCanonicalMono(file: File, targetRate: Int = SAMPLE_RATE): ShortArray {
        if (!file.exists() || file.length() <= 44) return ShortArray(0)
        val bytes = FileInputStream(file).use { it.readBytes() }
        return parseWavBytesToMono(bytes, targetRate)
    }

    fun parseWavBytesToCanonicalMono(bytes: ByteArray, targetRate: Int = SAMPLE_RATE): ShortArray =
        parseWavBytesToMono(bytes, targetRate)

    fun readWavAs44100Mono(file: File): ShortArray {
        if (!file.exists() || file.length() <= 44) return ShortArray(0)
        val bytes = FileInputStream(file).use { it.readBytes() }
        return parseWavBytesToMono(bytes, 44_100)
    }

    fun parseWavBytesToMono44100(bytes: ByteArray): ShortArray =
        parseWavBytesToMono(bytes, 44_100)

    private fun parseWavBytesToMono(bytes: ByteArray, targetRate: Int): ShortArray {
        if (bytes.size < 44) return ShortArray(0)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") {
            return ShortArray(0)
        }

        var audioFormat = 1
        var channels = 1
        var sampleRate = targetRate
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4).coerceAtLeast(0)
            val bodyStart = pos + 8
            if (chunkId == "fmt " && chunkSize >= 16 && bodyStart + 16 <= bytes.size) {
                audioFormat = bb.getShort(bodyStart).toInt() and 0xFFFF
                channels = (bb.getShort(bodyStart + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                sampleRate = bb.getInt(bodyStart + 4).coerceAtLeast(8000)
                bitsPerSample = (bb.getShort(bodyStart + 14).toInt() and 0xFFFF).coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataOffset = bodyStart
                dataSize = min(chunkSize, bytes.size - bodyStart)
                break
            }
            val paddedSize = chunkSize + (chunkSize and 1)
            pos = bodyStart + paddedSize
        }

        if (dataOffset < 0 || dataSize <= 0) return ShortArray(0)
        val bytesPerSample = max(1, bitsPerSample / 8)
        val frames = dataSize / (channels * bytesPerSample)
        if (frames <= 0) return ShortArray(0)

        val mono = ShortArray(frames) { i ->
            val frameBase = dataOffset + i * channels * bytesPerSample
            var sum = 0.0
            for (c in 0 until channels) {
                val p = frameBase + c * bytesPerSample
                val sample = when {
                    audioFormat == 3 && bitsPerSample == 32 -> (bb.getFloat(p).coerceIn(-1f, 1f) * 32767.0)
                    bitsPerSample == 8 -> (((bytes[p].toInt() and 0xFF) - 128) shl 8).toDouble()
                    bitsPerSample == 24 -> {
                        val b0 = bytes[p].toInt() and 0xFF
                        val b1 = bytes[p + 1].toInt() and 0xFF
                        val b2 = bytes[p + 2].toInt()
                        val v24 = (b2 shl 16) or (b1 shl 8) or b0
                        (v24 shr 8).toDouble()
                    }
                    else -> bb.getShort(p).toDouble()
                }
                sum += sample
            }
            (sum / channels).roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return if (sampleRate == targetRate) mono else resampleLinear(mono, sampleRate, targetRate)
    }

    private fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray =
        TimelineSyncEngine.resampleToCanonical(input, srcRate, srcChannels = 1, dstRate = dstRate)

    fun writePcm16Wav(file: File, samples: ShortArray, sampleRate: Int = SAMPLE_RATE) {
        file.parentFile?.mkdirs()
        val dataBytes = samples.size.toLong() * 2L
        BufferedOutputStream(FileOutputStream(file), 65_536).use { out ->
            out.write(createWavHeader(dataBytes, sampleRate, 1))
            val chunkShorts = 8192
            val byteBuf = ByteArray(chunkShorts * 2)
            var idx = 0
            while (idx < samples.size) {
                val count = min(chunkShorts, samples.size - idx)
                for (k in 0 until count) {
                    val s = samples[idx + k].toInt()
                    byteBuf[k * 2] = (s and 0xFF).toByte()
                    byteBuf[k * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                }
                out.write(byteBuf, 0, count * 2)
                idx += count
            }
        }
    }

    private fun writeSegmentsPcm16WavStreaming(
        file: File,
        segments: List<ShortArray>,
        totalSamples: Long,
        sampleRate: Int
    ) {
        file.parentFile?.mkdirs()
        val dataBytes = totalSamples * 2L
        BufferedOutputStream(FileOutputStream(file), 65_536).use { out ->
            out.write(createWavHeader(dataBytes, sampleRate, 1))
            val byteBuf = ByteArray(8192 * 2)
            for (seg in segments) {
                var idx = 0
                while (idx < seg.size) {
                    val count = min(8192, seg.size - idx)
                    for (k in 0 until count) {
                        val s = seg[idx + k].toInt()
                        byteBuf[k * 2] = (s and 0xFF).toByte()
                        byteBuf[k * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                    }
                    out.write(byteBuf, 0, count * 2)
                    idx += count
                }
            }
        }
    }

    private fun writeMasterVoicePartsWavStreaming(
        file: File,
        partPcmMap: Map<String, ShortArray>,
        timeline: MasterTimeline,
        sampleRate: Int
    ) {
        file.parentFile?.mkdirs()
        val dataBytes = timeline.totalSamples * 2L
        BufferedOutputStream(FileOutputStream(file), 65_536).use { out ->
            out.write(createWavHeader(dataBytes, sampleRate, 1))
            val byteBuf = ByteArray(8192 * 2)
            val zeroBuf = ByteArray(8192 * 2)
            var cursor = 0L
            val orderedSpans = timeline.partSpans.sortedBy { it.startSample }
            for (span in orderedSpans) {
                val gap = (span.startSample - cursor).coerceAtLeast(0L)
                var gapRem = gap
                while (gapRem > 0L) {
                    val chunk = min(8192L, gapRem).toInt()
                    out.write(zeroBuf, 0, chunk * 2)
                    gapRem -= chunk
                }
                cursor += gap

                val pcm = partPcmMap[span.partId]
                val expectedLen = (span.endSample - span.startSample).coerceAtLeast(0L)
                var writtenForPart = 0L
                if (pcm != null && pcm.isNotEmpty() && expectedLen > 0L) {
                    val countTotal = min(pcm.size.toLong(), expectedLen).toInt()
                    var idx = 0
                    while (idx < countTotal) {
                        val count = min(8192, countTotal - idx)
                        for (k in 0 until count) {
                            val s = pcm[idx + k].toInt()
                            byteBuf[k * 2] = (s and 0xFF).toByte()
                            byteBuf[k * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                        }
                        out.write(byteBuf, 0, count * 2)
                        idx += count
                    }
                    writtenForPart = countTotal.toLong()
                }
                var padRem = (expectedLen - writtenForPart).coerceAtLeast(0L)
                while (padRem > 0L) {
                    val chunk = min(8192L, padRem).toInt()
                    out.write(zeroBuf, 0, chunk * 2)
                    padRem -= chunk
                }
                cursor += expectedLen
            }
            var tailRem = (timeline.totalSamples - cursor).coerceAtLeast(0L)
            while (tailRem > 0L) {
                val chunk = min(8192L, tailRem).toInt()
                out.write(zeroBuf, 0, chunk * 2)
                tailRem -= chunk
            }
        }
    }

    private fun createWavHeader(dataBytes: Long, sampleRate: Int, channels: Int): ByteArray {
        val totalDataLen = dataBytes + 36
        val byteRate = sampleRate * channels * 2L
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes.toInt())
        }.array()
    }

    private fun patchWavHeader(file: File, dataBytes: Long, sampleRate: Int, channels: Int) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(createWavHeader(dataBytes, sampleRate, channels))
        }
    }
}
