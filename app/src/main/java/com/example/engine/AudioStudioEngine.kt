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
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.MotionXCatalog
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
     * Synthesizes a complete, emotion-paced, slower voiceover WAV track for the entire project
     * using Android's TextToSpeech.synthesizeToFile() (auto-switching Bangla/English per line)
     * and stitches every scene with its exact timeline timing.
     */
    suspend fun synthesizeProjectVoiceoverWav(
        project: ProjectDocument,
        onProgress: (Float) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        if (!ttsReady) {
            val ready = suspendCancellableCoroutine<Boolean> { cont ->
                initTts { ok -> if (cont.isActive) cont.resume(ok) }
            }
            if (!ready) return@withContext null
        }

        val items: List<Triple<String, CharacterEmotion, Float>> = when (project.mode) {
            VideoMode.CARTOON_2D -> project.cartoonScenes.map {
                val emo = if (it.emotion == CharacterEmotion.NORMAL) {
                    StoryAndJsonEngine.detectEmotionExtreme(it.spokenLine, it.speaker)
                } else it.emotion
                Triple(StoryAndJsonEngine.cleanSpokenLine(it.spokenLine), emo, it.durationSec)
            }
            VideoMode.TEXT_MOTION -> project.textMotionScenes.map {
                val emo = if (it.emotion == CharacterEmotion.NORMAL) {
                    StoryAndJsonEngine.detectEmotionExtreme(it.spokenLine)
                } else it.emotion
                Triple(StoryAndJsonEngine.cleanSpokenLine(it.spokenLine), emo, it.durationSec)
            }
        }
        if (items.isEmpty()) return@withContext null

        val outDir = File(context.filesDir, "audio").apply { mkdirs() }
        val totalSamples = (project.totalDurationSec * SAMPLE_RATE).roundToInt().coerceAtLeast(SAMPLE_RATE)
        val mixBuffer = ShortArray(totalSamples)
        val engine = tts ?: return@withContext null

        var cursorSec = 0f
        for ((index, item) in items.withIndex()) {
            val (clean, emotion, durSec) = item
            if (clean.isNotBlank()) {
                val tempWav = File(context.cacheDir, "tts_seg_${index}_${System.nanoTime()}.wav")
                val finalRate = (project.voiceoverSpeed * emotion.speechRateFactor * project.voiceTonePreset.speedMultiplier).coerceIn(0.48f, 1.45f)
                val finalPitch = (project.voicePitch * emotion.pitchFactor * project.voiceTonePreset.pitchMultiplier).coerceIn(0.60f, 1.50f)

                selectTtsLanguageForText(engine, clean)
                engine.setSpeechRate(finalRate)
                engine.setPitch(finalPitch)

                val ok = synthesizeSingleToFile(clean, tempWav, "seg_$index")
                if (ok && tempWav.exists() && tempWav.length() > 44) {
                    val pcm = readWavAs44100Mono(tempWav)
                    val startSample = (cursorSec * SAMPLE_RATE).roundToInt().coerceIn(0, totalSamples - 1)
                    val maxWritable = (durSec * SAMPLE_RATE).roundToInt().coerceAtMost(totalSamples - startSample)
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
                tempWav.delete()
            }
            cursorSec += durSec
            onProgress((index + 1).toFloat() / items.size.toFloat())
        }

        val outFile = File(outDir, "voiceover_${project.id.take(8)}.wav")
        writePcm16Wav(outFile, mixBuffer, SAMPLE_RATE)
        outFile
    }

    /**
     * Synthesizes raw multi-line Bangla/English voiceover text with per-line extreme emotion & slower delivery.
     */
    suspend fun synthesizeCustomScriptWav(
        rawText: String,
        baseSpeed: Float = 0.80f,
        basePitch: Float = 1.0f,
        preset: VoiceTonePreset = VoiceTonePreset.WARM_NARRATOR,
        onProgress: (Float) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        if (!ttsReady) {
            val ready = suspendCancellableCoroutine<Boolean> { cont ->
                initTts { ok -> if (cont.isActive) cont.resume(ok) }
            }
            if (!ready) return@withContext null
        }
        val report = StoryAndJsonEngine.analyzeRawVoiceoverText(rawText)
        if (report.lines.isEmpty()) return@withContext null
        val engine = tts ?: return@withContext null

        val pcmSegments = mutableListOf<ShortArray>()
        report.lines.forEachIndexed { idx, line ->
            val tempWav = File(context.cacheDir, "tts_custom_${idx}_${System.nanoTime()}.wav")
            val finalRate = (baseSpeed * line.emotion.speechRateFactor * preset.speedMultiplier).coerceIn(0.48f, 1.45f)
            val finalPitch = (basePitch * line.emotion.pitchFactor * preset.pitchMultiplier).coerceIn(0.60f, 1.50f)

            selectTtsLanguageForText(engine, line.spokenText)
            engine.setSpeechRate(finalRate)
            engine.setPitch(finalPitch)

            val ok = synthesizeSingleToFile(line.spokenText, tempWav, "custom_$idx")
            if (ok && tempWav.exists() && tempWav.length() > 44) {
                pcmSegments.add(readWavAs44100Mono(tempWav))
                val gapSamples = ((line.emotion.pauseAfterMs / 1000f) * SAMPLE_RATE).roundToInt()
                pcmSegments.add(ShortArray(gapSamples))
            }
            tempWav.delete()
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

    fun playAudioFile(path: String, startSec: Float = 0f, playbackRate: Float = 1.0f, onComplete: () -> Unit = {}) {
        stopPlayback()
        val f = File(path)
        if (!f.exists()) return
        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(f.absolutePath)
            mp.prepare()
            val seekMs = (startSec * 1000f).roundToInt().coerceIn(0, mp.duration.coerceAtLeast(1) - 1)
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
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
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
                if (audioTrackIdx < 0 || format == null) return@withContext null

                extractor.selectTrack(audioTrackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
                var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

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
                val shortBuf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val totalSrcShorts = shortBuf.remaining()
                val srcMonoFrames = totalSrcShorts / max(1, srcChannels)
                val mono = ShortArray(srcMonoFrames)
                for (i in 0 until srcMonoFrames) {
                    var sum = 0
                    for (c in 0 until srcChannels) {
                        sum += shortBuf.get(i * srcChannels + c).toInt()
                    }
                    mono[i] = (sum / max(1, srcChannels)).toShort()
                }
                val resampled = resampleLinear(mono, srcSampleRate, SAMPLE_RATE)
                writePcm16Wav(outFile, resampled, SAMPLE_RATE)
                outFile
            } catch (_: Exception) {
                null
            } finally {
                runCatching { codec?.stop(); codec?.release() }
                runCatching { extractor.release() }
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
            if (pcm.isEmpty()) {
                return@withContext AudioAnalysisResult(0f, SAMPLE_RATE, emptyList(), emptyList())
            }
            val durationSec = pcm.size.toFloat() / SAMPLE_RATE.toFloat()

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
            val winSamples = (winSec * SAMPLE_RATE).roundToInt()
            val numWindows = max(1, pcm.size / winSamples)
            val rms = FloatArray(numWindows)
            var maxRms = 1e-5f
            for (w in 0 until numWindows) {
                var sumSq = 0.0
                val base = w * winSamples
                for (j in 0 until winSamples) {
                    val v = pcm[base + j] / 32768.0
                    sumSq += v * v
                }
                rms[w] = sqrt(sumSq / winSamples).toFloat()
                if (rms[w] > maxRms) maxRms = rms[w]
            }

            val thr = max(0.012f, maxRms * 0.14f)
            val rawSpans = mutableListOf<Pair<Float, Float>>()
            var activeStart = -1
            var silenceCount = 0
            for (w in 0 until numWindows) {
                if (rms[w] > thr) {
                    if (activeStart < 0) activeStart = w
                    silenceCount = 0
                } else if (activeStart >= 0) {
                    silenceCount++
                    if (silenceCount >= 5) { // 250ms silence breaks utterance
                        val endW = w - silenceCount + 1
                        if (endW > activeStart) {
                            rawSpans.add((activeStart * winSec) to (endW * winSec))
                        }
                        activeStart = -1
                        silenceCount = 0
                    }
                }
            }
            if (activeStart >= 0) {
                rawSpans.add((activeStart * winSec) to durationSec)
            }

            if (rawSpans.isEmpty()) {
                rawSpans.add(0f to durationSec)
            }

            // Estimate median F0 pitch per utterance via autocorrelation on 8kHz mono
            val utterances = rawSpans.map { (s, e) ->
                val f0 = estimateMedianF0(pcm, SAMPLE_RATE, s, e)
                UtteranceSegment(s, e, f0, 0)
            }.toMutableList()

            // Cluster speakers by pitch (Auto / 1 / 2 / 3)
            val k = if (targetSpeakers in 1..3) targetSpeakers else {
                val voiced = utterances.map { it.pitchHz }.filter { it > 60f }
                if (voiced.size < 2) 1 else {
                    val spread = (voiced.max() - voiced.min())
                    if (spread > 55f) 2 else 1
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

            AudioAnalysisResult(durationSec, SAMPLE_RATE, peaks, clustered)
        }

    fun buildAudioToVideoProject(
        title: String,
        transcript: String,
        wavPath: String,
        wavName: String,
        analysis: AudioAnalysisResult,
        ratio: AspectRatio
    ): ProjectDocument {
        val lines = StoryAndJsonEngine.splitSmartLines(transcript)
        val totalDur = analysis.durationSec.coerceAtLeast(3.0f)

        val clusterActors = listOf(
            MotionXCatalog.characters.first { it.id == "rafi" },
            MotionXCatalog.characters.first { it.id == "mina" },
            MotionXCatalog.characters.first { it.id == "kid_boy" }
        )

        val segments = if (analysis.utterances.isNotEmpty()) analysis.utterances else listOf(UtteranceSegment(0f, totalDur, 140f, 0))
        val defaultBgId = MotionXCatalog.detectBackgroundIdOrNull("$title $transcript") ?: "courtyard"

        val scenes = mutableListOf<CartoonScene>()
        var cursor = 0f
        var prevEmo: CharacterEmotion? = null
        var prevBg = defaultBgId
        var prevSpeaker = ""
        val stageSlots = mutableMapOf<String, Float>()

        segments.forEachIndexed { idx, seg ->
            val segDur = ((seg.endSec - cursor).coerceAtLeast(1.6f))
            cursor += segDur

            val lineRaw = StoryAndJsonEngine.stripListPrefix(lines.getOrNull(idx).orEmpty())
            val colon = lineRaw.indexOf(':')
            val speakerName: String
            val spokenText: String
            if (colon in 1..25 && !lineRaw.substring(0, colon).trim().all { it.isDigit() }) {
                speakerName = lineRaw.substring(0, colon).trim()
                spokenText = lineRaw.substring(colon + 1).trim()
            } else {
                val rig = clusterActors[seg.speakerCluster % clusterActors.size]
                speakerName = rig.name
                spokenText = lineRaw.ifBlank { "Voice segment ${idx + 1}" }
            }

            val emo = StoryAndJsonEngine.detectEmotionExtreme(spokenText, speakerName, prevEmo, idx, segments.size)
            prevEmo = emo
            val sceneBg = MotionXCatalog.detectBackgroundIdOrNull(spokenText) ?: prevBg
            val isNewPlace = sceneBg != prevBg
            prevBg = sceneBg

            val activeRig = MotionXCatalog.findCharacterByNameOrId(speakerName)
            val mentioned = MotionXCatalog.findAllCharactersInText(spokenText, excludeIds = setOf(activeRig.id), limit = 2)
            val companionRig = mentioned.firstOrNull()
                ?: if (prevSpeaker.isNotBlank() && !prevSpeaker.equals(speakerName, true)) {
                    MotionXCatalog.findCharacterByNameOrId(prevSpeaker)
                } else {
                    clusterActors.firstOrNull { it.id != activeRig.id } ?: clusterActors[1]
                }
            val cast = (listOf(activeRig, companionRig) + mentioned).distinctBy { it.id }.take(3)
            val positioned = StoryAndJsonEngine.assignStableActorSlots(cast, stageSlots)
            val leadX = positioned.firstOrNull { it.first.id == activeRig.id }?.second ?: 0.34f
            val partnerX = positioned.firstOrNull { it.first.id != activeRig.id }?.second
            val action = StoryAndJsonEngine.detectActionExtreme(spokenText, emo).let {
                if (it in setOf(CharacterAction.IDLE, CharacterAction.THINK)) CharacterAction.TALK else it
            }

            val actors = positioned.map { (rig, x) ->
                val isLead = rig.id == activeRig.id
                ActorSpec(
                    id = rig.id,
                    name = if (isLead) speakerName else rig.name,
                    x = x,
                    action = if (isLead) action else CharacterAction.IDLE,
                    emotion = if (isLead) emo else CharacterEmotion.NORMAL,
                    facingLeft = when {
                        isLead && partnerX != null -> x > partnerX
                        !isLead -> x > leadX
                        else -> x > 0.55f
                    }
                )
            }.sortedBy { it.x }
            prevSpeaker = speakerName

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
                    animals = StoryAndJsonEngine.detectAnimalsExtreme(spokenText),
                    vehicles = StoryAndJsonEngine.detectVehiclesExtreme(spokenText),
                    timeOfDay = StoryAndJsonEngine.detectTimeOfDayExtreme(spokenText, sceneBg),
                    motionGraphic = StoryAndJsonEngine.autoDetectMotionGraphic(spokenText, speakerName),
                    timeLabel = StoryAndJsonEngine.extractTimeLabel(spokenText),
                    locationLabel = StoryAndJsonEngine.extractLocationLabel(spokenText, sceneBg)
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
        FileInputStream(file).use { fis ->
            val header = ByteArray(44)
            if (fis.read(header) < 44) return ShortArray(0)
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val sr = bb.getInt(24).coerceAtLeast(8000)

            val payload = fis.readBytes()
            val sb = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val frames = sb.remaining() / channels
            val mono = ShortArray(frames)
            for (i in 0 until frames) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += sb.get(i * channels + c).toInt()
                }
                mono[i] = (sum / channels).toShort()
            }
            return if (sr == SAMPLE_RATE) mono else resampleLinear(mono, sr, SAMPLE_RATE)
        }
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
