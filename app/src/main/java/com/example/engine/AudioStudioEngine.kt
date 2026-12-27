package com.example.engine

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
import com.example.data.MotionXCatalog
import com.example.data.local.StudioSettings
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Unified Voice & Audio Engine (NO background music / SFX system).
 * Handles:
 * - Microphone WAV recording (whole project or per-scene)
 * - Importing MP3/WAV/M4A/AAC/OGG audio files to 44.1kHz PCM WAV
 * - Waveform analysis + silence segmentation + F0 pitch speaker clustering (Audio-to-Video)
 * - Voice DSP (Normalize, Noise Gate, Trim Silence, Pitch & Speed resampling)
 * - Emotion-paced Slower Voiceover TTS playback & WAV synthesis for MP4 export
 */
class AudioStudioEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 44100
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
     * Synthesizes a complete, emotion-paced voiceover WAV track for the entire project.
     * Uses Cartesia AI multi-character voices (Boy/Girl/Young/Old/Ghost) when enabled and
     * the user's API key is configured, otherwise falls back cleanly to Android TextToSpeech.
     */
    suspend fun synthesizeProjectVoiceoverWav(
        project: ProjectDocument,
        cartesiaSettings: StudioSettings? = null,
        customCharacters: List<CharacterRig> = emptyList(),
        onProgress: (Float) -> Unit = {},
        onStatus: (String) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val useCartesia = cartesiaSettings?.isCartesiaReady == true
        data class LineJob(
            val text: String,
            val speaker: String,
            val emotion: CharacterEmotion,
            val durSec: Float,
            val rig: CharacterRig?
        )

        val charMap = (customCharacters + MotionXCatalog.characters).associateBy { it.id }
        val items: List<LineJob> = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map { sc ->
                val emo = if (sc.emotion == CharacterEmotion.NORMAL) {
                    StoryAndJsonEngine.detectEmotionExtreme(sc.spokenLine, sc.speaker)
                } else sc.emotion
                val speakerActor = sc.actors.firstOrNull {
                    it.name.equals(sc.speaker, ignoreCase = true) ||
                        it.id.equals(sc.speaker, ignoreCase = true)
                } ?: sc.actors.firstOrNull()
                val rig = speakerActor?.let {
                    charMap[it.id] ?: MotionXCatalog.characters.firstOrNull { c ->
                        c.name.equals(it.name, ignoreCase = true)
                    }
                }
                LineJob(StoryAndJsonEngine.cleanSpokenLine(sc.spokenLine), sc.speaker, emo, sc.durationSec, rig)
            }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map { sc ->
                val emo = if (sc.emotion == CharacterEmotion.NORMAL) {
                    StoryAndJsonEngine.detectEmotionExtreme(sc.spokenLine)
                } else sc.emotion
                LineJob(StoryAndJsonEngine.cleanSpokenLine(sc.spokenLine), "Narrator", emo, sc.durationSec, null)
            }
        }
        if (items.isEmpty()) return@withContext null

        if (!useCartesia && !ttsReady) {
            val ready = suspendCancellableCoroutine<Boolean> { cont ->
                initTts { ok -> if (cont.isActive) cont.resume(ok) }
            }
            if (!ready) return@withContext null
        }

        val outDir = File(context.filesDir, "audio").apply { mkdirs() }
        val totalSamples = (project.totalDurationSec * SAMPLE_RATE).roundToInt().coerceAtLeast(SAMPLE_RATE)
        val mixBuffer = ShortArray(totalSamples)
        var cursorSec = 0f
        var cartesiaHits = 0
        var lastError: String? = null

        for ((index, item) in items.withIndex()) {
            if (item.text.isNotBlank()) {
                val cleanWords = item.text.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(1)
                val wps = if (StoryAndJsonEngine.containsBanglaScript(item.text)) 2.15f else 2.55f
                val estBaseSec = cleanWords / wps
                val fitFactor = (estBaseSec / (item.durSec * 0.88f).coerceAtLeast(0.6f)).coerceIn(0.68f, 1.32f)
                val emotionRate = project.voiceoverSpeed * item.emotion.speechRateFactor * project.voiceTonePreset.speedMultiplier
                val finalRate = (emotionRate * 0.45f + fitFactor * 0.55f).coerceIn(0.55f, 1.38f)
                val finalPitch = (project.voicePitch * item.emotion.pitchFactor * project.voiceTonePreset.pitchMultiplier).coerceIn(0.60f, 1.50f)

                var pcm: ShortArray? = null
                if (useCartesia && cartesiaSettings != null) {
                    val cat = CartesiaTtsEngine.detectVoiceCategory(
                        speaker = item.speaker,
                        rig = item.rig,
                        emotion = item.emotion,
                        text = item.text
                    )
                    val res = CartesiaTtsEngine.synthesizeLineWavBytes(
                        settings = cartesiaSettings,
                        transcript = item.text,
                        category = cat,
                        speed = finalRate.coerceIn(0.65f, 1.35f),
                        volume = 1.05f
                    )
                    if (res.wavBytes != null) {
                        var decoded = CartesiaTtsEngine.decodeWavBytesToMonoPcm(res.wavBytes)
                        if (cat == CartesiaVoiceCategory.GHOST) {
                            decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                        }
                        if (decoded.isNotEmpty()) {
                            pcm = decoded
                            cartesiaHits++
                        }
                    } else if (res.error != null) {
                        lastError = res.error
                    }
                }

                // Fallback to device TTS if Cartesia disabled or a single line failed
                if (pcm == null) {
                    if (!ttsReady) {
                        suspendCancellableCoroutine<Boolean> { cont ->
                            initTts { ok -> if (cont.isActive) cont.resume(ok) }
                        }
                    }
                    val engine = tts
                    if (engine != null && ttsReady) {
                        val tempWav = File(context.cacheDir, "tts_seg_${index}_${System.nanoTime()}.wav")
                        selectTtsLanguageForText(engine, item.text)
                        engine.setSpeechRate(finalRate)
                        engine.setPitch(finalPitch)
                        val ok = synthesizeSingleToFile(item.text, tempWav, "seg_$index")
                        if (ok && tempWav.exists() && tempWav.length() > 44) {
                            val cat = CartesiaTtsEngine.detectVoiceCategory(item.speaker, item.rig, item.emotion, item.text)
                            var decoded = readWavAs44100Mono(tempWav)
                            if (cat == CartesiaVoiceCategory.GHOST) {
                                decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                            }
                            pcm = decoded
                        }
                        tempWav.delete()
                    }
                }

                if (pcm != null && pcm.isNotEmpty()) {
                    val startSample = (cursorSec * SAMPLE_RATE).roundToInt().coerceIn(0, totalSamples - 1)
                    val maxWritable = (item.durSec * SAMPLE_RATE).roundToInt().coerceAtMost(totalSamples - startSample)
                    val count = min(pcm.size, maxWritable)
                    val clipped = pcm.size > maxWritable
                    val fadeLen = min(count, (0.02f * SAMPLE_RATE).roundToInt())
                    for (s in 0 until count) {
                        val gain = if (clipped && s >= count - fadeLen && fadeLen > 0) {
                            (count - s).toFloat() / fadeLen.toFloat()
                        } else 1f
                        mixBuffer[startSample + s] = (pcm[s] * gain).roundToInt().toShort()
                    }
                }
            }
            cursorSec += item.durSec
            onProgress((index + 1).toFloat() / items.size.toFloat())
        }

        if (useCartesia && cartesiaHits == 0 && lastError != null) {
            onStatus("Cartesia fallback to device TTS ($lastError)")
        } else if (useCartesia && cartesiaHits > 0) {
            onStatus("Cartesia AI voiceover ready ($cartesiaHits lines)")
        }

        val outFile = File(outDir, "voiceover_${project.id.take(8)}.wav")
        writePcm16Wav(outFile, mixBuffer, SAMPLE_RATE)
        outFile
    }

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
            val finalRate = (baseSpeed * line.emotion.speechRateFactor * preset.speedMultiplier).coerceIn(0.48f, 1.45f)
            val finalPitch = (basePitch * line.emotion.pitchFactor * preset.pitchMultiplier).coerceIn(0.60f, 1.50f)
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
                if (!ttsReady) {
                    suspendCancellableCoroutine<Boolean> { cont ->
                        initTts { ok -> if (cont.isActive) cont.resume(ok) }
                    }
                }
                val engine = tts
                if (engine != null && ttsReady) {
                    val tempWav = File(context.cacheDir, "tts_custom_${idx}_${System.nanoTime()}.wav")
                    selectTtsLanguageForText(engine, line.spokenText)
                    engine.setSpeechRate(finalRate)
                    engine.setPitch(finalPitch)
                    val ok = synthesizeSingleToFile(line.spokenText, tempWav, "custom_$idx")
                    if (ok && tempWav.exists() && tempWav.length() > 44) {
                        var decoded = readWavAs44100Mono(tempWav)
                        if (cat == CartesiaVoiceCategory.GHOST) {
                            decoded = CartesiaTtsEngine.applyGhostEffect(decoded, SAMPLE_RATE)
                        }
                        pcm = decoded
                    }
                    tempWav.delete()
                }
            }

            if (pcm != null && pcm.isNotEmpty()) {
                pcmSegments.add(pcm)
                val gapSamples = ((line.emotion.pauseAfterMs / 1000f) * SAMPLE_RATE).roundToInt()
                pcmSegments.add(ShortArray(gapSamples))
            }
            onProgress((idx + 1).toFloat() / report.lines.size.toFloat())
        }
        val total = pcmSegments.sumOf { it.size }
        if (total <= 0) return@withContext null
        val merged = ShortArray(total)
        var offset = 0
        for (seg in pcmSegments) {
            seg.copyInto(merged, offset)
            offset += seg.size
        }
        val outDir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = File(outDir, "voiceover_custom_${System.currentTimeMillis()}.wav")
        writePcm16Wav(outFile, merged, SAMPLE_RATE)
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
            val res = engine.synthesizeToFile(text, null, file, utteranceId)
            if (res != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resume(false)
            }
        }

    // -------------------------------------------------------------------------
    // MICROPHONE RECORDING (16-bit PCM WAV 44.1kHz Mono)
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

        Thread {
            val fos = FileOutputStream(outputFile)
            // Reserve 44-byte WAV header
            fos.write(ByteArray(44))
            val buf = ByteArray(minBuf)
            var totalBytes = 0L
            try {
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
                fos.close()
                if (totalBytes > 0) {
                    patchWavHeader(outputFile, totalBytes, SAMPLE_RATE, 1)
                }
            }
        }.start()
        return true
    }

    fun stopRecording() {
        isRecording = false
    }

    private fun stopRecordingCleanup() {
        isRecording = false
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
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
            mp.prepare()
            mediaPlayerPrepared = true
            val seekMs = (startSec * 1000f).roundToInt().coerceIn(0, (mp.duration - 1).coerceAtLeast(0))
            mp.seekTo(seekMs)
            runCatching {
                mp.playbackParams = mp.playbackParams.setSpeed(playbackRate.coerceIn(0.5f, 2.0f))
            }
            mp.setOnCompletionListener { onComplete() }
            mp.start()
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        mediaPlayerPrepared = false
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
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
            mp.prepare()
            val seekMs = (startSec * 1000f).roundToInt().coerceIn(0, (mp.duration - 1).coerceAtLeast(0))
            mp.seekTo(seekMs)
            runCatching {
                mp.playbackParams = mp.playbackParams.setSpeed(playbackRate.coerceIn(0.5f, 2.0f))
            }
            mp.setOnCompletionListener {
                if (sfxMediaPlayer === mp) stopSfxPlayback()
            }
            mp.start()
        } catch (_: Exception) {
            stopSfxPlayback()
        }
    }

    fun stopSfxPlayback() {
        val mp = sfxMediaPlayer
        sfxMediaPlayer = null
        if (mp != null) {
            runCatching { mp.stop(); mp.release() }
        }
    }

    suspend fun renderProjectSfxCacheWav(project: ProjectDocument): File? = withContext(Dispatchers.Default) {
        if (!SoundEffectsEngine.hasActiveSfx(project)) return@withContext null
        val dir = File(context.cacheDir, "sfx_cache").apply { mkdirs() }
        val key = SoundEffectsEngine.buildSfxCacheKey(project)
        val outFile = File(dir, "sfx_$key.wav")
        if (outFile.exists() && outFile.length() > 44) return@withContext outFile

        // Prune older cache files so disk stays tidy
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { runCatching { it.delete() } }

        val voicePcm = project.audioPath
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 44 }
            ?.let { readWavAs44100Mono(it) }
        val sfxPcm = SoundEffectsEngine.renderProjectSfxPcm(project, voicePcm)
        SoundEffectsEngine.writeWavFile(outFile, sfxPcm, SAMPLE_RATE)
        outFile
    }

    // -------------------------------------------------------------------------
    // IMPORT ANY AUDIO (MP3 / WAV / M4A / AAC / OGG) -> 44.1kHz MONO WAV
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

                while (!sawOutputEOS) {
                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(5000)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)!!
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

                    val outIdx = codec.dequeueOutputBuffer(info, 5000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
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
                            if (info.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)!!
                                val chunk = ByteArray(info.size)
                                outBuf.position(info.offset)
                                outBuf.get(chunk)
                                pcmStream.write(chunk)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                    }
                }

                val rawBytes = pcmStream.toByteArray()
                val mono = decodeRawPcmToMono16(rawBytes, srcChannels, pcmEncoding)
                if (mono.isEmpty()) return@withContext tryCopyRawWavFallback(uri, outFile)
                val resampled = resampleLinear(mono, srcSampleRate, SAMPLE_RATE)
                writePcm16Wav(outFile, resampled, SAMPLE_RATE)
                outFile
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
            val mono = readWavAs44100Mono(temp)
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
        var samples = readWavAs44100Mono(sourceFile)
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
            val pcm = readWavAs44100Mono(wavFile)
            analyzePcmSamples(pcm, SAMPLE_RATE, targetSpeakers)
        }

    /**
     * Pure deterministic audio analysis (callable from JVM unit tests without Android files):
     * - 120-bar waveform peaks
     * - 20Hz (50ms) smoothed RMS envelope for live lip-sync + energy-valley snapping
     * - Adaptive noise-floor hysteresis VAD with micro-pause merging & click filtering
     * - F0 pitch estimation & speaker clustering
     */
    fun analyzePcmSamples(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE, targetSpeakers: Int = 0): AudioAnalysisResult {
        if (pcm.isEmpty()) {
            return AudioAnalysisResult(0f, sampleRate, emptyList(), emptyList(), emptyList(), 0.05f)
        }
        val durationSec = pcm.size.toFloat() / sampleRate.toFloat()

        // Downsample waveform peaks to 120 bars for ultra-fast UI rendering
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

        // 50ms RMS energy windows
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

        // Smooth & normalize envelope for crisp, flicker-free lip-sync
        val envNorm = List(numWindows) { i ->
            val a = rms[(i - 1).coerceAtLeast(0)]
            val b = rms[i]
            val c = rms[(i + 1).coerceAtMost(numWindows - 1)]
            val smooth = (a * 0.25f + b * 0.50f + c * 0.25f)
            ((smooth / maxRms.coerceAtLeast(0.015f)) * 1.15f).coerceIn(0f, 1f)
        }

        // Adaptive noise floor (20th percentile) + hysteresis thresholds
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
                    if (silenceCount >= 8) { // 400ms silence separates natural clauses/turns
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

        // Merge tiny intra-sentence gaps (< 0.34s) and drop transient clicks (< 0.18s)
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

        // Estimate median F0 pitch per utterance via autocorrelation on 8kHz mono
        val utterances = cleanSpans.map { (s, e) ->
            val f0 = estimateMedianF0(pcm, sampleRate, s, e)
            UtteranceSegment(s, e, f0, 0)
        }.toMutableList()

        // Cluster speakers by pitch (Auto / 1 / 2 / 3)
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

    /**
     * Estimates relative spoken duration weight for Bangla / English / Banglish text.
     * Bangla Unicode syllables carry more spoken duration per whitespace token than English words.
     */
    fun estimateSpeechWeight(text: String): Float {
        val clean = StoryAndJsonEngine.cleanSpokenLine(text)
        if (clean.isBlank()) return 1.0f
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return 1.0f
        val weights = com.example.engine.render.SpeechSyncHelper.computeWordWeights(words)
        return weights.sum().coerceAtLeast(0.8f)
    }

    /**
     * Finds the exact active speech window `[relStart, relEnd]` inside a scene `[segStart, segEnd]`
     * by inspecting real detected utterances and falling back to the RMS energy envelope.
     * Returns `-1f to -1f` only when no energy/utterance data is available.
     */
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

    /**
     * Computes STRICTLY MONOTONIC, ZERO-DRIFT scene boundary timestamps `[b_0 = 0f, ..., b_N = totalDur]`
     * aligning `lines` (size N) to the real uploaded audio's pauses & RMS energy valleys.
     */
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
            // Case 1: 1-to-1 exact utterance pause locking!
            utts.size == n -> {
                FloatArray(n + 1) { i ->
                    when (i) {
                        0 -> 0f
                        n -> totalDur
                        else -> ((utts[i - 1].endSec + utts[i].startSec) * 0.5f).coerceIn(0f, totalDur)
                    }
                }
            }
            // Case 2: More speech pauses than lines -> optimal DP grouping merging across smallest gaps
            utts.size > n -> {
                partitionUtterancesWithDp(utts, weights, totalDur)
            }
            // Case 3: Fewer pauses than lines -> proportional speech-weight split snapped to deepest RMS valleys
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

        // Guarantee strict monotonicity & zero drift (final boundary always == exact audio duration)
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

    /**
     * Optimal Dynamic Programming partition of M utterances into N contiguous line spans (`M > N`),
     * matching spoken-weight ratios while strongly rewarding cuts at genuine long silence gaps.
     */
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
                    // Reward ending right before a real long pause gap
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
     * Automatically aligns every scene & subtitle of an EXISTING project (Cartoon 2D or Text Motion)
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
        return when (project.mode) {
            VideoMode.CARTOON_2D -> {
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

                project.copy(
                    cartoonScenes = finalScenes,
                    audioPath = wavPath,
                    audioName = wavName,
                    audioOffsetSec = 0f
                )
            }
            VideoMode.TEXT_MOTION -> {
                val scenes = project.textMotionScenes
                if (scenes.isEmpty()) {
                    return project.copy(audioPath = wavPath, audioName = wavName, audioOffsetSec = 0f)
                }
                val boundaries = computeExactBoundaries(scenes.map { it.spokenLine.ifBlank { it.title } }, analysis)
                val synced = scenes.mapIndexed { idx, sc ->
                    val segS = boundaries[idx]
                    val segE = boundaries[idx + 1]
                    val (spStart, spEnd) = computeActiveSpeechSpan(segS, segE, analysis)
                    sc.copy(
                        durationSec = (segE - segS).coerceAtLeast(0.4f),
                        speechStartSec = spStart,
                        speechEndSec = spEnd
                    )
                }
                project.copy(
                    textMotionScenes = synced,
                    audioPath = wavPath,
                    audioName = wavName,
                    audioOffsetSec = 0f
                )
            }
        }
    }

    fun buildAudioToVideoProject(
        title: String,
        transcript: String,
        wavPath: String,
        wavName: String,
        analysis: AudioAnalysisResult,
        ratio: AspectRatio,
        mode: VideoMode = VideoMode.CARTOON_2D,
        textMotionTheme: TextMotionTheme = TextMotionTheme.BLACK_YELLOW
    ): ProjectDocument {
        val rawLines = StoryAndJsonEngine.splitSmartLines(transcript)
        val totalDur = analysis.durationSec.coerceAtLeast(1.0f)

        if (mode == VideoMode.TEXT_MOTION) {
            val utterances = analysis.utterances.ifEmpty { listOf(UtteranceSegment(0f, totalDur, 140f, 0)) }
            val useTranscript = rawLines.isNotEmpty()
            val effectiveLines = if (useTranscript) rawLines else utterances.map { "" }
            val boundaries = computeExactBoundaries(effectiveLines, analysis)
            val rotation = listOf(
                TextMotionBlockType.HOOK,
                TextMotionBlockType.PROBLEM,
                TextMotionBlockType.SOLUTION,
                TextMotionBlockType.YELLOW_BOX,
                TextMotionBlockType.QUESTION,
                TextMotionBlockType.BOOK,
                TextMotionBlockType.STICK,
                TextMotionBlockType.STATS
            )
            val tmScenes = effectiveLines.mapIndexed { idx, rawLine ->
                val segS = boundaries[idx]
                val segE = boundaries[idx + 1]
                val segDur = (segE - segS).coerceAtLeast(0.4f)
                val (spStart, spEnd) = computeActiveSpeechSpan(segS, segE, analysis)
                val stripped = StoryAndJsonEngine.stripListPrefix(rawLine)
                val colon = stripped.indexOf(':')
                val spoken = when {
                    !useTranscript -> "Voicebeat ${idx + 1}"
                    colon in 1..25 && !stripped.substring(0, colon).trim().all { it.isDigit() } ->
                        stripped.substring(colon + 1).trim()
                    else -> stripped.trim()
                }
                val words = spoken.split(Regex("\\s+")).filter { it.isNotBlank() }
                val shortTitle = if (words.size > 6) words.take(6).joinToString(" ") else spoken
                val hl = Regex("(\\d+%?|\\d+x|\\$\\d[\\d,]*|৳\\d[\\d,]*)").find(spoken)?.value
                    ?: words.maxByOrNull { it.length }?.trim(',', '.', '!', '?', ':').orEmpty()
                val emo = if (useTranscript) {
                    StoryAndJsonEngine.detectEmotionExtreme(spoken, "", null, idx, effectiveLines.size)
                } else CharacterEmotion.NORMAL
                val type = when {
                    idx == 0 -> TextMotionBlockType.HOOK
                    idx == effectiveLines.lastIndex && effectiveLines.size >= 3 -> TextMotionBlockType.CTA
                    spoken.contains("?") -> TextMotionBlockType.QUESTION
                    Regex("\\d+%").containsMatchIn(spoken) -> TextMotionBlockType.STATS
                    else -> rotation[idx % rotation.size]
                }
                TextMotionScene(
                    type = type,
                    label = if (idx == 0) "INTRO" else if (idx == effectiveLines.lastIndex) "NEXT" else "",
                    title = shortTitle,
                    highlight = hl,
                    subtitle = if (useTranscript) spoken else "",
                    emotion = emo,
                    durationSec = segDur,
                    speechStartSec = spStart,
                    speechEndSec = spEnd
                )
            }
            return ProjectDocument(
                title = title.ifBlank { wavName.substringBeforeLast('.') },
                mode = VideoMode.TEXT_MOTION,
                aspectRatio = ratio,
                textMotionTheme = textMotionTheme,
                textMotionScenes = tmScenes,
                audioPath = wavPath,
                audioName = wavName,
                audioOffsetSec = 0f,
                voiceoverSpeed = 0.84f
            )
        }

        val clusterActors = listOf(
            MotionXCatalog.characters.first { it.id == "rafi" },
            MotionXCatalog.characters.first { it.id == "mina" },
            MotionXCatalog.characters.first { it.id == "kid_boy" }
        )

        val defaultBgId = MotionXCatalog.detectBackgroundIdOrNull("$title $transcript") ?: "courtyard"
        val utterances = analysis.utterances.ifEmpty { listOf(UtteranceSegment(0f, totalDur, 140f, 0)) }

        // If user supplied transcript lines, align EVERY line with zero drift & zero dropped text!
        // If no transcript was supplied, create scenes directly from real detected speech spans.
        val useTranscript = rawLines.isNotEmpty()
        val effectiveLines = if (useTranscript) rawLines else utterances.map { "" }
        val boundaries = computeExactBoundaries(effectiveLines, analysis)

        // Pre-map each line to its best-matching acoustic utterance cluster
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
            mode = VideoMode.CARTOON_2D,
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

    fun readWavAs44100Mono(file: File): ShortArray {
        if (!file.exists() || file.length() <= 44) return ShortArray(0)
        val bytes = FileInputStream(file).use { it.readBytes() }
        return parseWavBytesToMono44100(bytes)
    }

    /**
     * Proper RIFF/WAV chunk parser: safely skips LIST/JUNK/bext/INFO metadata chunks
     * and decodes PCM 8-bit, 16-bit, 24-bit, or IEEE 32-bit float WAV files accurately.
     */
    fun parseWavBytesToMono44100(bytes: ByteArray): ShortArray {
        if (bytes.size < 44) return ShortArray(0)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") {
            return ShortArray(0)
        }

        var audioFormat = 1
        var channels = 1
        var sampleRate = SAMPLE_RATE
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
        return if (sampleRate == SAMPLE_RATE) mono else resampleLinear(mono, sampleRate, SAMPLE_RATE)
    }

    private fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).roundToInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = floor(pos).toInt().coerceIn(0, input.size - 1)
            val i1 = (i0 + 1).coerceAtMost(input.size - 1)
            val frac = pos - i0
            out[i] = (input[i0] * (1.0 - frac) + input[i1] * frac).roundToInt().toShort()
        }
        return out
    }

    fun writePcm16Wav(file: File, samples: ShortArray, sampleRate: Int = SAMPLE_RATE) {
        file.parentFile?.mkdirs()
        val dataBytes = samples.size.toLong() * 2L
        FileOutputStream(file).use { fos ->
            fos.write(createWavHeader(dataBytes, sampleRate, 1))
            val bb = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            bb.asShortBuffer().put(samples)
            fos.write(bb.array())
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
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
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
