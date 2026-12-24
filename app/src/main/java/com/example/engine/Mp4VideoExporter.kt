package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.model.CharacterRig
import com.example.model.ProjectDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

enum class ExportQuality(val label: String, val fps: Int, val bitrate: Int, val scale: Float) {
    COMPACT("Compact (Fast Share)", 24, 1_400_000, 0.72f),
    STANDARD("Standard HD (720p)", 30, 3_000_000, 1.0f),
    HIGH("High Crisp (30fps)", 30, 4_800_000, 1.0f)
}

/**
 * Pure Native MP4 Video + AAC Audio Exporter using Android MediaCodec Surface + MediaMuxer.
 * Zero HTML, zero WebView, zero background music — includes Voice/Audio track only.
 */
object Mp4VideoExporter {

    suspend fun exportProjectToMp4(
        context: Context,
        project: ProjectDocument,
        customCharacters: List<CharacterRig>,
        quality: ExportQuality = ExportQuality.STANDARD,
        wavAudioFile: File? = null,
        onProgress: (Float, String) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .trim()
            .replace(" ", "_")
            .ifBlank { "motionx_video" }
        val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")

        // Ensure dimensions are even (required by H.264 hardware encoders)
        val rawW = (project.aspectRatio.widthPx * quality.scale).roundToInt()
        val rawH = (project.aspectRatio.heightPx * quality.scale).roundToInt()
        val width = (rawW / 2) * 2
        val height = (rawH / 2) * 2

        val totalDur = project.totalDurationSec.coerceAtLeast(1.0f)
        val fps = quality.fps
        val totalFrames = (totalDur * fps).roundToInt().coerceAtLeast(fps)

        val voicePcm: ShortArray? = if (wavAudioFile != null && wavAudioFile.exists() && wavAudioFile.length() > 44) {
            AudioStudioEngine(context).readWavAs44100Mono(wavAudioFile)
        } else null
        val hasVoice = voicePcm != null && voicePcm.isNotEmpty()
        val hasSfx = SoundEffectsEngine.hasActiveSfx(project)
        val hasAudio = hasVoice || hasSfx
        val targetSamples = (totalDur * AudioStudioEngine.SAMPLE_RATE).roundToInt().coerceAtLeast(1024)
        val sfxPcm: ShortArray? = if (hasSfx) {
            onProgress(0.03f, "Synthesizing scene sound effects...")
            SoundEffectsEngine.renderProjectSfxPcm(project, voicePcm)
        } else null
        val pcmSamples: ShortArray? = if (hasAudio) {
            SoundEffectsEngine.mixVoiceAndSfx(voicePcm, sfxPcm, targetSamples, project.audioOffsetSec)
        } else null

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, quality.bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = videoCodec.createInputSurface()
        videoCodec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        var audioCodec: MediaCodec? = null
        if (hasAudio) {
            val audioFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                AudioStudioEngine.SAMPLE_RATE,
                1
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        }

        val videoBufferInfo = MediaCodec.BufferInfo()
        val audioBufferInfo = MediaCodec.BufferInfo()

        val pendingVideoFrames = mutableListOf<Pair<ByteBuffer, MediaCodec.BufferInfo>>()
        val pendingAudioFrames = mutableListOf<Pair<ByteBuffer, MediaCodec.BufferInfo>>()

        fun tryStartMuxer() {
            if (!muxerStarted && videoTrackIndex >= 0 && (!hasAudio || audioTrackIndex >= 0)) {
                muxer.start()
                muxerStarted = true
                pendingVideoFrames.forEach { (buf, info) -> muxer.writeSampleData(videoTrackIndex, buf, info) }
                pendingAudioFrames.forEach { (buf, info) -> muxer.writeSampleData(audioTrackIndex, buf, info) }
                pendingVideoFrames.clear()
                pendingAudioFrames.clear()
            }
        }

        var encodedVideoFrames = 0L

        fun drainVideo(endOfStream: Boolean) {
            if (endOfStream) videoCodec.signalEndOfInputStream()
            while (true) {
                val outIdx = videoCodec.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 10_000 else 0)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrackIndex = muxer.addTrack(videoCodec.outputFormat)
                        tryStartMuxer()
                    }
                    outIdx >= 0 -> {
                        val encoded = videoCodec.getOutputBuffer(outIdx)!!
                        if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && videoBufferInfo.size > 0) {
                            encoded.position(videoBufferInfo.offset)
                            encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                            val exactPtsUs = (encodedVideoFrames * 1_000_000L) / fps
                            encodedVideoFrames++
                            val normalizedInfo = MediaCodec.BufferInfo().apply {
                                set(videoBufferInfo.offset, videoBufferInfo.size, exactPtsUs, videoBufferInfo.flags)
                            }
                            if (muxerStarted) {
                                muxer.writeSampleData(videoTrackIndex, encoded, normalizedInfo)
                            } else {
                                val copy = ByteBuffer.allocate(normalizedInfo.size).put(encoded)
                                copy.flip()
                                val infoCopy = MediaCodec.BufferInfo().apply {
                                    set(0, normalizedInfo.size, exactPtsUs, normalizedInfo.flags)
                                }
                                pendingVideoFrames.add(copy to infoCopy)
                            }
                        }
                        videoCodec.releaseOutputBuffer(outIdx, false)
                        if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            onProgress(0.05f, "Rendering frames...")
            for (frameIdx in 0 until totalFrames) {
                val tSec = frameIdx.toFloat() / fps.toFloat()
                val amp = if (voicePcm != null) {
                    val center = ((tSec - project.audioOffsetSec) * AudioStudioEngine.SAMPLE_RATE).roundToInt()
                    val halfWin = (0.02f * AudioStudioEngine.SAMPLE_RATE).roundToInt()
                    val s0 = (center - halfWin).coerceAtLeast(0)
                    val s1 = (center + halfWin).coerceAtMost(voicePcm.size)
                    if (s1 > s0) {
                        var sumSq = 0.0
                        for (k in s0 until s1) {
                            val v = voicePcm[k] / 32768.0
                            sumSq += v * v
                        }
                        (kotlin.math.sqrt(sumSq / (s1 - s0)).toFloat() * 4.2f).coerceIn(0f, 1f)
                    } else 0f
                } else -1f

                val canvas = inputSurface.lockCanvas(null)
                try {
                    MotionXRenderer.drawFrame(canvas, width, height, project, tSec, customCharacters, amp)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainVideo(false)

                if (frameIdx % 6 == 0) {
                    val p = 0.05f + 0.70f * (frameIdx.toFloat() / totalFrames.toFloat())
                    onProgress(p, "Rendering video frame ${frameIdx + 1} / $totalFrames")
                }
            }
            drainVideo(true)

            if (hasAudio && audioCodec != null && pcmSamples != null) {
                onProgress(0.80f, "Encoding voiceover & SFX audio...")
                val padded = pcmSamples

                val samplesPerChunk = 1024
                var cursor = 0
                var sawOutputEOS = false
                var sentInputEOS = false

                while (!sawOutputEOS) {
                    if (!sentInputEOS) {
                        val inIdx = audioCodec.dequeueInputBuffer(5000)
                        if (inIdx >= 0) {
                            val inBuf = audioCodec.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            if (cursor >= padded.size) {
                                audioCodec.queueInputBuffer(inIdx, 0, 0, (cursor * 1_000_000L) / AudioStudioEngine.SAMPLE_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sentInputEOS = true
                            } else {
                                val count = min(samplesPerChunk, padded.size - cursor)
                                val byteArr = ByteArray(count * 2)
                                ByteBuffer.wrap(byteArr).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(padded, cursor, count)
                                inBuf.put(byteArr)
                                val ptsUs = (cursor * 1_000_000L) / AudioStudioEngine.SAMPLE_RATE
                                audioCodec.queueInputBuffer(inIdx, 0, byteArr.size, ptsUs, 0)
                                cursor += count
                            }
                        }
                    }

                    val outIdx = audioCodec.dequeueOutputBuffer(audioBufferInfo, 5000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            audioTrackIndex = muxer.addTrack(audioCodec.outputFormat)
                            tryStartMuxer()
                        }
                        outIdx >= 0 -> {
                            val encoded = audioCodec.getOutputBuffer(outIdx)!!
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && audioBufferInfo.size > 0) {
                                encoded.position(audioBufferInfo.offset)
                                encoded.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                if (muxerStarted) {
                                    muxer.writeSampleData(audioTrackIndex, encoded, audioBufferInfo)
                                } else {
                                    val copy = ByteBuffer.allocate(audioBufferInfo.size).put(encoded)
                                    copy.flip()
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, audioBufferInfo.size, audioBufferInfo.presentationTimeUs, audioBufferInfo.flags)
                                    }
                                    pendingAudioFrames.add(copy to infoCopy)
                                }
                            }
                            audioCodec.releaseOutputBuffer(outIdx, false)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                    }
                }
            }

            onProgress(1.0f, "Export complete!")
            outFile
        } finally {
            runCatching { videoCodec.stop(); videoCodec.release() }
            runCatching { audioCodec?.stop(); audioCodec?.release() }
            runCatching { inputSurface.release() }
            runCatching { if (muxerStarted) muxer.stop(); muxer.release() }
        }
    }

    suspend fun exportThumbnailPng(
        context: Context,
        project: ProjectDocument,
        customCharacters: List<CharacterRig>,
        timeSec: Float
    ): File = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "thumb_${System.currentTimeMillis()}.png")
        val bmp = Bitmap.createBitmap(project.aspectRatio.widthPx, project.aspectRatio.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        MotionXRenderer.drawFrame(canvas, bmp.width, bmp.height, project, timeSec, customCharacters)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        file
    }
}
