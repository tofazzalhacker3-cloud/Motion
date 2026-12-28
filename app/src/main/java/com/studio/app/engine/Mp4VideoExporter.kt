package com.studio.app.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.studio.app.engine.render.SkeletalRig2D
import com.studio.app.model.CharacterRig
import com.studio.app.model.ProjectDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class ExportQuality(val label: String, val fps: Int, val bitrate: Int, val scale: Float) {
    COMPACT("Compact (Fast Share)", 24, 1_400_000, 0.72f),
    STANDARD("Standard HD (720p)", 30, 3_000_000, 1.0f),
    HIGH("High Crisp (30fps)", 30, 4_800_000, 1.0f)
}

data class SavedExportResult(
    val cacheFile: File,
    val publicUri: Uri?,
    val displayPath: String,
    val savedToPublicStorage: Boolean
)

/**
 * Pure Native MP4 Video + AAC Audio Exporter using Android MediaCodec Surface + MediaMuxer.
 * Automatically publishes exported MP4 videos into internal storage `Movies/2DStudio`,
 * thumbnails into `Pictures/2DStudio`, and SRT/JSON into `Download/2DStudio` using
 * MediaStore (API 29+, zero permission required) or MediaScanner (API 24-28).
 */
object Mp4VideoExporter {

    const val EXPORT_FOLDER = "2DStudio"

    suspend fun exportProjectToMp4(
        context: Context,
        project: ProjectDocument,
        customCharacters: List<CharacterRig>,
        quality: ExportQuality = ExportQuality.STANDARD,
        wavAudioFile: File? = null,
        onProgress: (Float, String) -> Unit
    ): SavedExportResult = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeFileName(project.title, fallback = "cartoon_video")
        val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"
        val outFile = File(exportDir, fileName)

        // Ensure dimensions are even and >= 16 (required by H.264 hardware encoders)
        val rawW = (project.aspectRatio.widthPx * quality.scale).roundToInt().coerceAtLeast(16)
        val rawH = (project.aspectRatio.heightPx * quality.scale).roundToInt().coerceAtLeast(16)
        val width = ((rawW / 2) * 2).coerceAtLeast(16)
        val height = ((rawH / 2) * 2).coerceAtLeast(16)

        val sampleRate = AudioStudioEngine.SAMPLE_RATE
        val fps = quality.fps

        val targetSamplesLong = TimelineSyncEngine.totalProjectSamples(project, sampleRate)
        val totalDur = (targetSamplesLong.toDouble() / sampleRate.toDouble()).toFloat().coerceAtLeast(1.0f)
        val totalFrames = ((targetSamplesLong.toDouble() * fps) / sampleRate.toDouble())
            .roundToLong().toInt().coerceAtLeast(fps)

        // Log expected audio start vs quantized video frame start for every scene
        project.timeline?.takeIf { it.isAudioMaster }?.let { tl ->
            TimelineSyncEngine.logSceneSyncReport("MP4Export", tl, fps)
        } ?: run {
            val (fallbackTl, _) = TimelineSyncEngine.buildMasterTimelineFromSceneAudio(
                scenes = project.cartoonScenes,
                scenePcmList = emptyList(),
                sampleRate = sampleRate,
                tailSamples = TimelineSyncEngine.TAIL_SAMPLES
            )
            TimelineSyncEngine.logSceneSyncReport("MP4ExportNoAudioMaster", fallbackTl, fps)
        }

        val voicePcm: ShortArray? = if (wavAudioFile != null && wavAudioFile.exists() && wavAudioFile.length() > 44) {
            AudioStudioEngine(context).readWavAsCanonicalMono(wavAudioFile, sampleRate)
        } else null
        val hasVoice = voicePcm != null && voicePcm.isNotEmpty()
        val hasSfx = SoundEffectsEngine.hasActiveSfx(project)
        val hasAudio = hasVoice || hasSfx
        val targetSamples = targetSamplesLong.coerceIn(1024L, Int.MAX_VALUE.toLong()).toInt()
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
            var emptyEosRetries = 0
            while (true) {
                val outIdx = videoCodec.dequeueOutputBuffer(videoBufferInfo, if (endOfStream) 10_000 else 0)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                        emptyEosRetries++
                        if (emptyEosRetries > 120) break
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrackIndex = muxer.addTrack(videoCodec.outputFormat)
                        tryStartMuxer()
                    }
                    outIdx >= 0 -> {
                        emptyEosRetries = 0
                        val encoded = videoCodec.getOutputBuffer(outIdx)
                        if (encoded != null && (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && videoBufferInfo.size > 0) {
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
                    else -> if (!endOfStream) break
                }
            }
        }

        var exportFailedOrCancelled = false
        try {
            for (frame in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeSec = SkeletalRig2D.frameTimeSec(frame, fps).coerceAtMost(totalDur)
                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    val liveAmp = if (hasVoice) {
                        val audioTimeSec = timeSec - project.audioOffsetSec
                        if (audioTimeSec < 0f || audioTimeSec >= (voicePcm!!.size.toFloat() / AudioStudioEngine.SAMPLE_RATE)) {
                            0f
                        } else {
                            val sampleIdx = (audioTimeSec * AudioStudioEngine.SAMPLE_RATE)
                                .roundToInt()
                                .coerceIn(0, (voicePcm.size - 1).coerceAtLeast(0))
                            val winEnd = (sampleIdx + 735).coerceAtMost(voicePcm.size)
                            var sumSq = 0.0
                            val count = (winEnd - sampleIdx).coerceAtLeast(1)
                            for (k in sampleIdx until winEnd) {
                                val v = voicePcm[k] / 32768.0
                                sumSq += v * v
                            }
                            (kotlin.math.sqrt(sumSq / count) * 4.5).toFloat().coerceIn(0f, 1f)
                        }
                    } else -1f
                    MotionXRenderer.drawFrame(canvas, width, height, project, timeSec, customCharacters, liveAmp)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainVideo(endOfStream = false)
                if (frame % 3 == 0 || frame == totalFrames - 1) {
                    onProgress(
                        (frame + 1).toFloat() / totalFrames.toFloat() * (if (hasAudio) 0.78f else 0.94f),
                        "Rendering frame ${frame + 1} / $totalFrames"
                    )
                }
            }

            coroutineContext.ensureActive()
            drainVideo(endOfStream = true)

            if (audioCodec != null && pcmSamples != null) {
                onProgress(0.84f, if (hasSfx && hasVoice) "Encoding voiceover + SFX..." else if (hasSfx) "Encoding scene SFX..." else "Encoding voiceover audio...")
                var offset = 0L
                val totalPcmLen = pcmSamples.size.toLong()
                val chunkSamples = 1024
                val pcmChunkBuf = ByteBuffer.allocate(chunkSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
                val pcmChunkArr = pcmChunkBuf.array()
                var sawInputEOS = false
                var sawOutputEOS = false
                var audioEosRetries = 0
                var aacEncoderDelayUs = 0L
                var lastAudioPtsUs = -1L

                while (!sawOutputEOS) {
                    coroutineContext.ensureActive()
                    if (!sawInputEOS) {
                        val inIdx = audioCodec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = audioCodec.getInputBuffer(inIdx)
                            if (inBuf == null) {
                                audioCodec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                            } else {
                                inBuf.clear()
                                if (offset >= totalPcmLen) {
                                    audioCodec.queueInputBuffer(
                                        inIdx, 0, 0,
                                        (offset * 1_000_000L) / sampleRate,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEOS = true
                                } else {
                                    val count = min(chunkSamples.toLong(), totalPcmLen - offset).toInt()
                                    pcmChunkBuf.clear()
                                    val baseIdx = offset.toInt()
                                    for (i in 0 until count) {
                                        pcmChunkBuf.putShort(pcmSamples[baseIdx + i])
                                    }
                                    inBuf.put(pcmChunkArr, 0, count * 2)
                                    val ptsUs = (offset * 1_000_000L) / sampleRate
                                    audioCodec.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                                    offset += count.toLong()
                                }
                            }
                        }
                    }

                    val outIdx = audioCodec.dequeueOutputBuffer(audioBufferInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (sawInputEOS) {
                                audioEosRetries++
                                if (audioEosRetries > 120) break
                            }
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = audioCodec.outputFormat
                            val delaySamples = runCatching {
                                when {
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && outFmt.containsKey(MediaFormat.KEY_ENCODER_DELAY) ->
                                        outFmt.getInteger(MediaFormat.KEY_ENCODER_DELAY)
                                    outFmt.containsKey("encoder-delay") ->
                                        outFmt.getInteger("encoder-delay")
                                    else -> 0
                                }
                            }.getOrDefault(0).coerceAtLeast(0)
                            aacEncoderDelayUs = (delaySamples.toLong() * 1_000_000L) / sampleRate
                            runCatching {
                                android.util.Log.i(
                                    "2DStudioSync",
                                    "AAC encoder delay compensated: delaySamples=$delaySamples (${aacEncoderDelayUs}us) sr=$sampleRate"
                                )
                            }
                            audioTrackIndex = muxer.addTrack(outFmt)
                            tryStartMuxer()
                        }
                        outIdx >= 0 -> {
                            audioEosRetries = 0
                            val encoded = audioCodec.getOutputBuffer(outIdx)
                            if (encoded != null && (audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && audioBufferInfo.size > 0) {
                                encoded.position(audioBufferInfo.offset)
                                encoded.limit(audioBufferInfo.offset + audioBufferInfo.size)

                                // Shift presentation timestamp by AAC encoder priming delay so first audible sample aligns to frame 0
                                val rawCompPtsUs = audioBufferInfo.presentationTimeUs - aacEncoderDelayUs
                                val clampedPtsUs = if (rawCompPtsUs < 0L) 0L else rawCompPtsUs
                                val monotonicPtsUs = if (lastAudioPtsUs >= 0L && clampedPtsUs <= lastAudioPtsUs) {
                                    lastAudioPtsUs + 1L
                                } else clampedPtsUs
                                lastAudioPtsUs = monotonicPtsUs

                                val compInfo = MediaCodec.BufferInfo().apply {
                                    set(audioBufferInfo.offset, audioBufferInfo.size, monotonicPtsUs, audioBufferInfo.flags)
                                }
                                if (muxerStarted) {
                                    muxer.writeSampleData(audioTrackIndex, encoded, compInfo)
                                } else {
                                    val copy = ByteBuffer.allocate(compInfo.size).put(encoded)
                                    copy.flip()
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, compInfo.size, monotonicPtsUs, compInfo.flags)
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
        } catch (ce: CancellationException) {
            exportFailedOrCancelled = true
            throw ce
        } catch (t: Throwable) {
            exportFailedOrCancelled = true
            throw t
        } finally {
            runCatching { videoCodec.stop(); videoCodec.release() }
            runCatching { audioCodec?.stop(); audioCodec?.release() }
            runCatching { inputSurface.release() }
            runCatching { if (muxerStarted) muxer.stop(); muxer.release() }
            MotionXRenderer.clearCaches()
            if (exportFailedOrCancelled) {
                runCatching { if (outFile.exists()) outFile.delete() }
            }
        }

        onProgress(0.96f, "Saving to Movies/$EXPORT_FOLDER...")
        val saved = publishToPublicStorage(
            context = context,
            sourceFile = outFile,
            fileName = fileName,
            mimeType = "video/mp4",
            category = PublicCategory.VIDEO
        )
        onProgress(1.0f, "Saved to ${saved.displayPath}")
        saved
    }

    suspend fun exportThumbnailPng(
        context: Context,
        project: ProjectDocument,
        customCharacters: List<CharacterRig>,
        timeSec: Float
    ): SavedExportResult = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "${sanitizeFileName(project.title, "cartoon")}_thumb_${System.currentTimeMillis()}.png"
        val file = File(exportDir, fileName)
        val bmp = Bitmap.createBitmap(
            project.aspectRatio.widthPx.coerceAtLeast(16),
            project.aspectRatio.heightPx.coerceAtLeast(16),
            Bitmap.Config.ARGB_8888
        )
        try {
            val canvas = Canvas(bmp)
            MotionXRenderer.drawFrame(canvas, bmp.width, bmp.height, project, timeSec, customCharacters)
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        } finally {
            bmp.recycle()
        }
        publishToPublicStorage(
            context = context,
            sourceFile = file,
            fileName = fileName,
            mimeType = "image/png",
            category = PublicCategory.IMAGE
        )
    }

    suspend fun exportTextArtifact(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String
    ): SavedExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content)
        publishToPublicStorage(
            context = context,
            sourceFile = file,
            fileName = fileName,
            mimeType = mimeType,
            category = PublicCategory.DOWNLOAD
        )
    }

    private enum class PublicCategory { VIDEO, IMAGE, DOWNLOAD }

    private fun publishToPublicStorage(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        category: PublicCategory
    ): SavedExportResult {
        val baseDirName = when (category) {
            PublicCategory.VIDEO -> Environment.DIRECTORY_MOVIES
            PublicCategory.IMAGE -> Environment.DIRECTORY_PICTURES
            PublicCategory.DOWNLOAD -> Environment.DIRECTORY_DOWNLOADS
        }
        val relFolder = "$baseDirName/$EXPORT_FOLDER"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = when (category) {
                PublicCategory.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                PublicCategory.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                PublicCategory.DOWNLOAD -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relFolder)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (category == PublicCategory.VIDEO) {
                    put(MediaStore.Video.Media.TITLE, fileName.substringBeforeLast('.'))
                    put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
                }
            }
            val insertedUri = runCatching { resolver.insert(collection, values) }.getOrNull()
            if (insertedUri != null) {
                val writeOk = runCatching {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Null output stream")
                    val readyValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, readyValues, null, null)
                }.isSuccess
                if (writeOk) {
                    return SavedExportResult(
                        cacheFile = sourceFile,
                        publicUri = insertedUri,
                        displayPath = "$relFolder/$fileName",
                        savedToPublicStorage = true
                    )
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val publicRoot = Environment.getExternalStoragePublicDirectory(baseDirName)
            val targetDir = File(publicRoot, EXPORT_FOLDER)
            val savedLegacy = runCatching {
                if (!targetDir.exists()) targetDir.mkdirs()
                val destFile = File(targetDir, fileName)
                sourceFile.copyTo(destFile, overwrite = true)
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )
                destFile
            }.getOrNull()
            if (savedLegacy != null && savedLegacy.exists()) {
                return SavedExportResult(
                    cacheFile = savedLegacy,
                    publicUri = Uri.fromFile(savedLegacy),
                    displayPath = "$relFolder/$fileName",
                    savedToPublicStorage = true
                )
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(baseDirName) ?: context.filesDir, EXPORT_FOLDER).apply { mkdirs() }
        val fallbackFile = File(fallbackDir, fileName)
        runCatching { sourceFile.copyTo(fallbackFile, overwrite = true) }
        return SavedExportResult(
            cacheFile = if (fallbackFile.exists()) fallbackFile else sourceFile,
            publicUri = null,
            displayPath = "Android/data/${context.packageName}/files/$relFolder/$fileName",
            savedToPublicStorage = false
        )
    }

    private fun sanitizeFileName(raw: String, fallback: String): String =
        raw.replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(48)
            .ifBlank { fallback }
}
