package com.studio.app.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studio.app.data.MotionXCatalog
import com.studio.app.data.local.AppThemeMode
import com.studio.app.data.local.MotionXDatabase
import com.studio.app.data.local.MotionXRepository
import com.studio.app.data.local.SettingsStore
import com.studio.app.data.local.StudioSettings
import com.studio.app.engine.AudioStudioEngine
import com.studio.app.engine.CartesiaTtsEngine
import com.studio.app.engine.ExportQuality
import com.studio.app.engine.MotionXRenderer
import com.studio.app.engine.Mp4VideoExporter
import com.studio.app.engine.SfxTag
import com.studio.app.engine.SoundEffectsEngine
import com.studio.app.engine.StoryAndJsonEngine
import com.studio.app.engine.TimelineSyncEngine
import com.studio.app.engine.render.RenderPrimitives
import com.studio.app.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class StudioRoute(val title: String) {
    HOME("2D Studio"),
    STORY_QUICK("Story to Video"),
    CREATE_2D("2D Story Builder"),
    AUDIO_TO_VIDEO("Audio to Video"),
    JSON_VIDEO("JSON to Video"),
    AI_FORM("AI Prompt Builder"),
    CATEGORY_STUDIO("Genre & Twist Studio"),
    CHARACTER_DESIGNER("Character Designer"),
    STOCK_LIBRARY("Stock Library"),
    PROJECTS("My Videos"),
    PREVIEW("Studio Preview"),
    VOICEOVER_SCRIPT("Voiceover Script"),
    GUIDE("Step-by-Step Guide"),
    SETTINGS("Settings"),
    ALL_FEATURES("All Features"),
    DEVELOPER("Developer")
}

class MotionXViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = MotionXRepository(
        MotionXDatabase.getInstance(application).dao(),
        SettingsStore(application)
    )

    val audioEngine = AudioStudioEngine(application)

    private val _routeStack = MutableStateFlow(listOf(StudioRoute.HOME))
    val currentRoute: StateFlow<StudioRoute> = _routeStack.map { it.last() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioRoute.HOME)
    val canGoBack: StateFlow<Boolean> = _routeStack.map { it.size > 1 }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val settings: StateFlow<StudioSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioSettings())

    val savedProjects: StateFlow<List<ProjectDocument>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customCharacters: StateFlow<List<CharacterRig>> = repo.customCharacters
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _project = MutableStateFlow(
        SoundEffectsEngine.attachAutoSfx(
            ProjectDocument(
                title = MotionXCatalog.stockTemplates.first().title,
                aspectRatio = AspectRatio.RATIO_9_16,
                cartoonScenes = MotionXCatalog.stockTemplates.first().scenes
            )
        )
    )
    val project: StateFlow<ProjectDocument> = _project.asStateFlow()

    private val undoStack = ArrayDeque<ProjectDocument>()

    // Playback state
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playTimeSec = MutableStateFlow(0f)
    val playTimeSec: StateFlow<Float> = _playTimeSec.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _selectedSceneIdx = MutableStateFlow(0)
    val selectedSceneIdx: StateFlow<Int> = _selectedSceneIdx.asStateFlow()

    // Audio & Voiceover state
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _audioAnalysis = MutableStateFlow<AudioAnalysisResult?>(null)
    val audioAnalysis: StateFlow<AudioAnalysisResult?> = _audioAnalysis.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(-1f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _isAnalyzingAudio = MutableStateFlow(false)
    val isAnalyzingAudio: StateFlow<Boolean> = _isAnalyzingAudio.asStateFlow()

    private val _stagedAudioFile = MutableStateFlow<File?>(null)
    val stagedAudioFile: StateFlow<File?> = _stagedAudioFile.asStateFlow()

    private val _stagedAudioName = MutableStateFlow<String?>(null)
    val stagedAudioName: StateFlow<String?> = _stagedAudioName.asStateFlow()

    private val _stagedAudioAnalysis = MutableStateFlow<AudioAnalysisResult?>(null)
    val stagedAudioAnalysis: StateFlow<AudioAnalysisResult?> = _stagedAudioAnalysis.asStateFlow()

    private val _isSynthesizingVoice = MutableStateFlow(false)
    val isSynthesizingVoice: StateFlow<Boolean> = _isSynthesizingVoice.asStateFlow()

    private val _voiceSynthProgress = MutableStateFlow(0f)
    val voiceSynthProgress: StateFlow<Float> = _voiceSynthProgress.asStateFlow()

    private val _voiceSynthStatus = MutableStateFlow("")
    val voiceSynthStatus: StateFlow<String> = _voiceSynthStatus.asStateFlow()

    // Export state
    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress.asStateFlow()

    private val _exportStatus = MutableStateFlow("")
    val exportStatus: StateFlow<String> = _exportStatus.asStateFlow()

    private val _lastExportedMp4 = MutableStateFlow<File?>(null)
    val lastExportedMp4: StateFlow<File?> = _lastExportedMp4.asStateFlow()

    private val _lastExportedVideoUri = MutableStateFlow<Uri?>(null)
    val lastExportedVideoUri: StateFlow<Uri?> = _lastExportedVideoUri.asStateFlow()

    private val _lastSavedVideoPath = MutableStateFlow<String?>(null)
    val lastSavedVideoPath: StateFlow<String?> = _lastSavedVideoPath.asStateFlow()

    // Debug overlay toggle for 2D skeletal bones, joints, IK targets & ground line
    private val _debugRigOverlay = MutableStateFlow(false)
    val debugRigOverlay: StateFlow<Boolean> = _debugRigOverlay.asStateFlow()

    // Smart Cartesia API-key prompt (shown ONLY when user triggers AI Voice Gen with no key saved)
    private val _showCartesiaKeyDialog = MutableStateFlow(false)
    val showCartesiaKeyDialog: StateFlow<Boolean> = _showCartesiaKeyDialog.asStateFlow()
    private var pendingVoiceRawText: String? = null

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var playJob: Job? = null
    private var exportJob: Job? = null
    private var voiceSynthJob: Job? = null
    private var sfxPrepJob: Job? = null
    private var activeRecordingFile: File? = null

    init {
        RenderPrimitives.initFonts(application)
        audioEngine.initTts()
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectRootTab(route: StudioRoute) {
        if (currentRoute.value == route && _routeStack.value.size == 1) return
        if (currentRoute.value == StudioRoute.PREVIEW) {
            pause()
        }
        _routeStack.value = listOf(route)
    }

    fun navigateTo(route: StudioRoute) {
        if (currentRoute.value == route) return
        if (currentRoute.value == StudioRoute.PREVIEW) {
            pause()
        }
        _routeStack.update { stack ->
            if (route == StudioRoute.HOME) listOf(StudioRoute.HOME)
            else stack + route
        }
    }

    fun navigateBack(): Boolean {
        val stack = _routeStack.value
        if (stack.size <= 1) return false
        pause()
        _routeStack.value = stack.dropLast(1)
        return true
    }

    // -------------------------------------------------------------------------
    // PLAYBACK ENGINE (60fps smooth ticker)
    // -------------------------------------------------------------------------

    fun togglePlay() {
        if (_isPlaying.value) pause() else play()
    }

    fun computeMatchedBoundariesPreview(lines: List<String>, analysis: AudioAnalysisResult): List<Float> =
        audioEngine.computeExactBoundaries(lines, analysis)

    private fun updateLiveAudioAmp(proj: ProjectDocument, timeSec: Float) {
        val analysis = _audioAnalysis.value
        _audioAmplitude.value = if (proj.audioPath != null && analysis != null) {
            analysis.amplitudeAt(timeSec - proj.audioOffsetSec)
        } else {
            -1f
        }
    }

    fun play() {
        if (_isPlaying.value) return
        val proj = _project.value
        val dur = proj.totalDurationSec
        if (_playTimeSec.value >= dur - 0.05f) {
            _playTimeSec.value = 0f
        }
        _isPlaying.value = true

        // Play the single master WAV track if available (identical to MP4 export; no live device TTS)
        val audioFile = proj.audioPath?.let { File(it) }?.takeIf { it.exists() }
        if (audioFile != null) {
            val startAt = (_playTimeSec.value - proj.audioOffsetSec).coerceAtLeast(0f)
            audioEngine.playAudioFile(audioFile.absolutePath, startAt, _playbackSpeed.value)
        }

        // Play procedural synced SFX bed in lockstep
        launchSyncedSfxPlayback(proj, _playTimeSec.value)

        playJob?.cancel()
        playJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (_isPlaying.value) {
                delay(16L)
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.08f) * _playbackSpeed.value
                lastNs = now

                val currentProj = _project.value
                // Lock preview clock directly to real MediaPlayer position when playing audio (ZERO drift!)
                val mpPosSec = if (audioFile != null) audioEngine.getCurrentPositionSec() else null
                val nextT = if (mpPosSec != null) {
                    (mpPosSec + currentProj.audioOffsetSec).coerceIn(0f, currentProj.totalDurationSec)
                } else {
                    _playTimeSec.value + dt
                }
                if (nextT >= currentProj.totalDurationSec) {
                    _playTimeSec.value = currentProj.totalDurationSec
                    updateLiveAudioAmp(currentProj, currentProj.totalDurationSec)
                    pause()
                    break
                } else {
                    _playTimeSec.value = nextT
                    updateLiveAudioAmp(currentProj, nextT)
                    val idx = MotionXRenderer.sceneIndexAtTime(currentProj, nextT)
                    if (idx != _selectedSceneIdx.value) {
                        _selectedSceneIdx.value = idx
                    }
                }
            }
        }
    }

    fun pause() {
        _isPlaying.value = false
        playJob?.cancel()
        sfxPrepJob?.cancel()
        audioEngine.stopPlayback()
        audioEngine.stopSfxPlayback()
        audioEngine.stopTts()
    }

    fun seekTo(sec: Float) {
        val proj = _project.value
        val dur = proj.totalDurationSec
        val clamped = sec.coerceIn(0f, dur)
        _playTimeSec.value = clamped
        updateLiveAudioAmp(proj, clamped)
        _selectedSceneIdx.value = MotionXRenderer.sceneIndexAtTime(proj, clamped)
        if (_isPlaying.value) {
            val audioFile = proj.audioPath?.let { File(it) }?.takeIf { it.exists() }
            if (audioFile != null) {
                val startAt = (clamped - proj.audioOffsetSec).coerceAtLeast(0f)
                audioEngine.playAudioFile(audioFile.absolutePath, startAt, _playbackSpeed.value)
            }
            launchSyncedSfxPlayback(proj, clamped)
        }
    }

    private fun launchSyncedSfxPlayback(proj: ProjectDocument, startTimelineSec: Float) {
        sfxPrepJob?.cancel()
        if (!SoundEffectsEngine.hasActiveSfx(proj)) {
            audioEngine.stopSfxPlayback()
            return
        }
        val speed = _playbackSpeed.value
        sfxPrepJob = viewModelScope.launch {
            val wav = audioEngine.renderProjectSfxCacheWav(proj) ?: return@launch
            if (!_isPlaying.value) return@launch
            val livePos = _playTimeSec.value.coerceAtLeast(startTimelineSec)
            audioEngine.playSfxFile(wav.absolutePath, livePos, speed)
        }
    }

    fun previewSfx(tag: SfxTag) {
        SoundEffectsEngine.playPreviewSfx(tag)
    }

    fun setSfxEnabled(enabled: Boolean) {
        updateProject { it.copy(sfxEnabled = enabled) }
        if (!enabled) audioEngine.stopSfxPlayback()
        else if (_isPlaying.value) launchSyncedSfxPlayback(_project.value, _playTimeSec.value)
    }

    fun setAutoSfx(auto: Boolean) {
        updateProject { it.copy(autoSfx = auto) }
        if (_isPlaying.value) launchSyncedSfxPlayback(_project.value, _playTimeSec.value)
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        updateProject { it.copy(sfxVolume = v) }
    }

    fun toggleSceneSfx(sceneIdx: Int, tag: SfxTag) {
        val proj = _project.value
        updateProject { p ->
            val sc = p.cartoonScenes.getOrNull(sceneIdx) ?: return@updateProject p
            val autoTags = SoundEffectsEngine.detectCartoonSceneSfx(sc, p.timeOfDay)
            val updatedOverrides = updateOverrideList(sc.sfxTags, autoTags, tag, p.autoSfx)
            val list = p.cartoonScenes.toMutableList()
            list[sceneIdx] = sc.copy(sfxTags = updatedOverrides)
            p.copy(cartoonScenes = list)
        }
        val activeAfter = _project.value.cartoonScenes.getOrNull(sceneIdx)?.let {
            SoundEffectsEngine.effectiveSfxForCartoonScene(it, _project.value)
        }.orEmpty()
        if (tag in activeAfter) previewSfx(tag)
        if (_isPlaying.value && proj.sfxEnabled) launchSyncedSfxPlayback(_project.value, _playTimeSec.value)
    }

    private fun updateOverrideList(
        current: List<String>,
        autoTags: List<SfxTag>,
        tag: SfxTag,
        autoEnabled: Boolean
    ): List<String> {
        val next = current.toMutableList()
        val id = tag.id
        val negId = "-$id"
        val isAuto = autoEnabled && tag in autoTags
        when {
            id in next -> next.remove(id)
            negId in next -> next.remove(negId)
            isAuto -> next.add(negId)
            else -> next.add(id)
        }
        return next
    }

    fun jumpToScene(index: Int) {
        val t = MotionXRenderer.sceneStartTime(_project.value, index)
        _selectedSceneIdx.value = index
        seekTo(t)
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        if (_isPlaying.value) {
            val current = _playTimeSec.value
            pause()
            seekTo(current)
            play()
        }
    }

    // -------------------------------------------------------------------------
    // PROJECT CREATION & MUTATION
    // -------------------------------------------------------------------------

    private fun pushUndo() {
        if (undoStack.size >= 20) undoStack.removeFirst()
        undoStack.addLast(_project.value)
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    fun undo() {
        if (undoStack.isEmpty()) return
        _project.value = undoStack.removeLast()
        showToast("Undid last change")
    }

    fun updateProject(transform: (ProjectDocument) -> ProjectDocument) {
        pushUndo()
        val prev = _project.value
        val transformed = transform(prev)
        val next = invalidateAudioIfScriptOrVoiceChanged(prev, transformed)
        _project.value = next
        if (prev.audioPath != null && next.audioPath == null) {
            audioEngine.stopPlayback()
            _audioAnalysis.value = null
            _audioAmplitude.value = -1f
        }
    }

    private fun invalidateAudioIfScriptOrVoiceChanged(
        prev: ProjectDocument,
        next: ProjectDocument
    ): ProjectDocument {
        // Do not invalidate if this transform itself just attached a new audio track or timeline
        if (next.audioPath != prev.audioPath || next.timeline != prev.timeline) {
            return next
        }
        val voiceSettingsChanged = prev.voiceoverSpeed != next.voiceoverSpeed ||
            prev.voicePitch != next.voicePitch ||
            prev.voiceTonePreset != next.voiceTonePreset
        val scenesChanged = prev.cartoonScenes.size != next.cartoonScenes.size ||
            prev.cartoonScenes.zip(next.cartoonScenes).any { (a, b) ->
                a.id != b.id ||
                    a.spokenLine != b.spokenLine ||
                    a.speaker != b.speaker ||
                    a.emotion != b.emotion
            }
        if (!voiceSettingsChanged && !scenesChanged) {
            return next
        }

        // Recompute VoicePart cacheKeys: unchanged lines keep READY metadata; changed lines go PENDING
        val refreshedParts = TimelineSyncEngine.buildVoicePartList(
            project = next,
            settings = settings.value,
            customCharacters = customCharacters.value
        )
        val staleSceneIndices = refreshedParts
            .filter { it.status != VoicePartStatus.READY }
            .map { it.sceneIndex }
            .toSet()
        val resetScenes = if (staleSceneIndices.isEmpty() && next.timeline?.isAudioMaster == true) {
            next.cartoonScenes
        } else {
            next.cartoonScenes.mapIndexed { idx, sc ->
                if (idx in staleSceneIndices || staleSceneIndices.isEmpty()) {
                    sc.copy(speechStartSec = -1f, speechEndSec = -1f)
                } else sc
            }
        }
        // Only preserve old audioPath if zero voice parts are stale and voice is still valid
        val hasStale = refreshedParts.any { it.status != VoicePartStatus.READY }
        return next.copy(
            cartoonScenes = resetScenes,
            voiceParts = refreshedParts,
            timeline = if (hasStale || scenesChanged || voiceSettingsChanged) null else next.timeline,
            audioPath = if (hasStale || scenesChanged || voiceSettingsChanged) null else next.audioPath,
            audioName = if (hasStale || scenesChanged || voiceSettingsChanged) null else next.audioName,
            audioOffsetSec = if (hasStale) 0f else next.audioOffsetSec
        )
    }

    fun loadStockTemplate(template: StockStoryTemplate, openPreview: Boolean = true) {
        pause()
        val s = settings.value
        val isBanglaRural = template.id == "bangla_rural_story"
        _project.value = SoundEffectsEngine.attachAutoSfx(
            ProjectDocument(
                title = template.title,
                aspectRatio = if (isBanglaRural) AspectRatio.RATIO_16_9 else template.aspectRatio,
                artLook = if (isBanglaRural) ArtLook.BANGLA_FOLK else ArtLook.DEPTH,
                subtitleEnabled = if (isBanglaRural) false else s.defaultSubtitles,
                voiceoverEnabled = s.defaultVoiceover,
                voiceoverSpeed = if (isBanglaRural) 0.84f else s.defaultVoiceoverSpeed,
                cartoonScenes = template.scenes
            )
        )
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        _audioAnalysis.value = null
        _lastExportedMp4.value = null
        if (openPreview) {
            navigateTo(StudioRoute.PREVIEW)
            play()
        }
    }

    fun applyBanglaRuralPreset() {
        updateProject { p ->
            p.copy(
                artLook = ArtLook.BANGLA_FOLK,
                aspectRatio = AspectRatio.RATIO_16_9,
                subtitleEnabled = false
            )
        }
        showToast("Bangla Rural Story preset applied (16:9, speech bubbles, no bottom captions)")
    }

    fun createQuickStoryVideo(topic: String, ratio: AspectRatio) {
        val cleanTopic = topic.trim().ifBlank { MotionXCatalog.storyTopics.random() }
        val s = settings.value
        val autoGenre = StoryAndJsonEngine.detectGenreExtreme(cleanTopic)
        val story = if (cleanTopic.contains("\n") || cleanTopic.length > 90) {
            cleanTopic
        } else {
            StoryAndJsonEngine.generateGenreStoryScript(cleanTopic, autoGenre, addTwist = true)
        }
        val scenes = StoryAndJsonEngine.buildCartoonScenesFromStory(cleanTopic.lines().first().take(48), story)
        val tempDoc = ProjectDocument(
            title = cleanTopic.lines().first().take(48),
            aspectRatio = ratio,
            subtitleEnabled = s.defaultSubtitles,
            voiceoverEnabled = s.defaultVoiceover,
            voiceoverSpeed = s.defaultVoiceoverSpeed,
            cartoonScenes = scenes
        )
        val report = StoryAndJsonEngine.analyzeVoiceoverProject(tempDoc)
        _project.value = SoundEffectsEngine.attachAutoSfx(
            tempDoc.copy(
                voiceoverSpeed = minOf(s.defaultVoiceoverSpeed, report.recommendedSpeed)
            )
        )
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        navigateTo(StudioRoute.PREVIEW)
        play()
    }

    fun createDetailed2DVideo(
        title: String,
        storyScript: String,
        ratio: AspectRatio,
        leadCharacterId: String,
        defaultBgId: String,
        cameraMove: CameraMove,
        subtitles: Boolean,
        voiceover: Boolean
    ) {
        val cleanTitle = title.trim().ifBlank { "My Animated Story" }
        val cleanScript = storyScript.trim().ifBlank {
            StoryAndJsonEngine.generateGenreStoryScript(cleanTitle, StoryGenre.LIFE, addTwist = true)
        }
        val scenes = StoryAndJsonEngine.buildCartoonScenesFromStory(
            cleanTitle, cleanScript, leadCharacterId, defaultBgId, cameraMove
        )
        _project.value = SoundEffectsEngine.attachAutoSfx(
            _project.value.copy(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                aspectRatio = ratio,
                subtitleEnabled = subtitles,
                voiceoverEnabled = voiceover,
                cartoonScenes = scenes
            )
        )
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        navigateTo(StudioRoute.PREVIEW)
        play()
    }

    fun applyJsonToVideo(rawJson: String): Boolean {
        return try {
            val parsed = StoryAndJsonEngine.parseJsonToProject(rawJson, settings.value.defaultRatio)
            val s = settings.value
            _project.value = SoundEffectsEngine.attachAutoSfx(
                parsed.copy(
                    subtitleEnabled = s.defaultSubtitles,
                    voiceoverEnabled = s.defaultVoiceover,
                    voiceoverSpeed = s.defaultVoiceoverSpeed
                )
            )
            _playTimeSec.value = 0f
            _selectedSceneIdx.value = 0
            _audioAnalysis.value = null
            _lastExportedMp4.value = null
            showToast("Built ${parsed.sceneCount} scenes from JSON")
            navigateTo(StudioRoute.PREVIEW)
            play()
            true
        } catch (e: Exception) {
            showToast("JSON Error: ${e.message ?: "Check JSON format"}")
            false
        }
    }

    fun saveCurrentProject() {
        viewModelScope.launch {
            repo.saveProject(_project.value)
            showToast("Project saved locally")
        }
    }

    fun openSavedProject(proj: ProjectDocument) {
        pause()
        _project.value = SoundEffectsEngine.attachAutoSfx(proj)
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        proj.audioPath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                viewModelScope.launch {
                    _audioAnalysis.value = audioEngine.analyzeAudioWav(f)
                }
            }
        }
        navigateTo(StudioRoute.PREVIEW)
    }

    fun deleteSavedProject(id: String) {
        viewModelScope.launch {
            repo.deleteProject(id)
            showToast("Project deleted")
        }
    }

    fun saveCustomCharacter(rig: CharacterRig) {
        viewModelScope.launch {
            repo.saveCustomCharacter(rig)
            showToast("Saved character ${rig.name}")
        }
    }

    fun deleteCustomCharacter(id: String) {
        viewModelScope.launch {
            repo.deleteCustomCharacter(id)
        }
    }

    // -------------------------------------------------------------------------
    // AUDIO STUDIO & VOICEOVER SCRIPT ACTIONS (NO MUSIC SYSTEM)
    // -------------------------------------------------------------------------

    fun startVoiceRecording() {
        val dir = File(getApplication<Application>().filesDir, "audio").apply { mkdirs() }
        val file = File(dir, "rec_${System.currentTimeMillis()}.wav")
        activeRecordingFile = file
        if (audioEngine.startRecordingWav(file)) {
            _isRecording.value = true
            showToast("Recording voiceover...")
        } else {
            showToast("Microphone permission required")
        }
    }

    fun stopVoiceRecording() {
        _isRecording.value = false
        val file = activeRecordingFile
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                audioEngine.stopRecording()
            }
            if (file != null && file.exists() && file.length() > 44) {
                attachAudioFile(file, "Recorded Voiceover")
            }
        }
    }

    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            _isAnalyzingAudio.value = true
            showToast("Analyzing & auto-syncing audio...")
            val displayName = audioEngine.resolveDisplayName(uri)
            val wav = audioEngine.importAudioUriToWav(uri)
            _isAnalyzingAudio.value = false
            if (wav != null) {
                attachAudioFile(wav, displayName, autoSyncScenes = true)
            } else {
                showToast("Could not decode audio file")
            }
        }
    }

    fun stageAudioForA2V(
        uri: Uri,
        speakerCount: Int,
        autoBuildIfTranscriptReady: Boolean = false,
        title: String = "",
        transcript: String = "",
        ratio: AspectRatio = AspectRatio.RATIO_9_16
    ) {
        viewModelScope.launch {
            _isAnalyzingAudio.value = true
            val displayName = audioEngine.resolveDisplayName(uri)
            val wav = audioEngine.importAudioUriToWav(uri)
            if (wav == null) {
                _isAnalyzingAudio.value = false
                showToast("Could not decode audio file")
                return@launch
            }
            val analysis = audioEngine.analyzeAudioWav(wav, speakerCount)
            _stagedAudioFile.value = wav
            _stagedAudioName.value = displayName
            _stagedAudioAnalysis.value = analysis
            _isAnalyzingAudio.value = false
            if (autoBuildIfTranscriptReady && transcript.isNotBlank()) {
                buildAudioToVideo(null, title, transcript, speakerCount, ratio)
            } else {
                showToast("Analyzed ${String.format("%.1fs", analysis.durationSec)} (${analysis.utterances.size} speech segments)")
            }
        }
    }

    fun reanalyzeStagedAudio(speakerCount: Int) {
        val wav = _stagedAudioFile.value ?: return
        if (!wav.exists()) return
        viewModelScope.launch {
            _isAnalyzingAudio.value = true
            _stagedAudioAnalysis.value = audioEngine.analyzeAudioWav(wav, speakerCount)
            _isAnalyzingAudio.value = false
        }
    }

    private suspend fun attachAudioFile(file: File, name: String, autoSyncScenes: Boolean = true) {
        val analysis = audioEngine.analyzeAudioWav(file)
        _audioAnalysis.value = analysis
        if (autoSyncScenes && _project.value.sceneCount > 0) {
            pushUndo()
            val synced = audioEngine.alignExistingProjectToAudio(
                project = _project.value,
                wavPath = file.absolutePath,
                wavName = name,
                analysis = analysis
            )
            _project.value = synced
            _playTimeSec.value = 0f
            _selectedSceneIdx.value = 0
            updateLiveAudioAmp(synced, 0f)
            showToast("Auto-synced ${synced.sceneCount} scenes to ${String.format("%.1fs", analysis.durationSec)} audio")
        } else {
            _project.update {
                it.copy(audioPath = file.absolutePath, audioName = name, audioOffsetSec = 0f)
            }
            showToast("Audio attached (${String.format("%.1fs", analysis.durationSec)})")
        }
    }

    fun removeAttachedAudio() {
        audioEngine.stopPlayback()
        _audioAnalysis.value = null
        _audioAmplitude.value = -1f
        _project.update { it.copy(audioPath = null, audioName = null, audioOffsetSec = 0f) }
        showToast("Audio removed")
    }

    fun applyAudioEffect(normalize: Boolean = false, noiseGate: Boolean = false, trimSilence: Boolean = false) {
        val path = _project.value.audioPath ?: return
        val file = File(path)
        if (!file.exists()) return
        viewModelScope.launch {
            val processed = audioEngine.processWavEffect(
                file,
                normalize = normalize,
                noiseGate = noiseGate,
                trimSilence = trimSilence,
                pitchShift = _project.value.voicePitch,
                speedScale = _project.value.voiceoverSpeed
            )
            attachAudioFile(processed, "${_project.value.audioName ?: "Voice"} (Processed)", autoSyncScenes = true)
        }
    }

    fun syncScenesToAudioDuration() {
        val analysis = _audioAnalysis.value ?: return
        val proj = _project.value
        val path = proj.audioPath ?: return
        if (analysis.durationSec < 0.5f) return

        pushUndo()
        val synced = audioEngine.alignExistingProjectToAudio(
            project = proj,
            wavPath = path,
            wavName = proj.audioName ?: "Audio",
            analysis = analysis
        )
        _project.value = synced
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        updateLiveAudioAmp(synced, 0f)
        showToast("Exact-synced ${synced.sceneCount} scenes to ${String.format("%.1fs", analysis.durationSec)} pauses")
    }

    fun buildAudioToVideo(
        uri: Uri?,
        title: String,
        transcript: String,
        speakerCount: Int,
        ratio: AspectRatio
    ) {
        viewModelScope.launch {
            _isAnalyzingAudio.value = true
            val staged = _stagedAudioFile.value?.takeIf { it.exists() }
            val wavFile: File?
            val displayName: String
            when {
                uri != null -> {
                    displayName = audioEngine.resolveDisplayName(uri)
                    wavFile = audioEngine.importAudioUriToWav(uri)
                }
                staged != null -> {
                    wavFile = staged
                    displayName = _stagedAudioName.value ?: staged.name
                }
                else -> {
                    wavFile = _project.value.audioPath?.let { File(it) }?.takeIf { it.exists() }
                    displayName = _project.value.audioName ?: wavFile?.name ?: "Audio"
                }
            }
            if (wavFile == null) {
                _isAnalyzingAudio.value = false
                showToast("Please select or record an audio file first")
                return@launch
            }
            val analysis = audioEngine.analyzeAudioWav(wavFile, speakerCount)
            _audioAnalysis.value = analysis
            _stagedAudioFile.value = wavFile
            _stagedAudioName.value = displayName
            _stagedAudioAnalysis.value = analysis

            val newProj = SoundEffectsEngine.attachAutoSfx(
                audioEngine.buildAudioToVideoProject(
                    title = title,
                    transcript = transcript,
                    wavPath = wavFile.absolutePath,
                    wavName = displayName,
                    analysis = analysis,
                    ratio = ratio
                )
            )
            _project.value = newProj
            _playTimeSec.value = 0f
            _selectedSceneIdx.value = 0
            updateLiveAudioAmp(newProj, 0f)
            _isAnalyzingAudio.value = false
            showToast("Auto-matched ${newProj.sceneCount} scenes to ${String.format("%.1fs", analysis.durationSec)}")
            navigateTo(StudioRoute.PREVIEW)
            play()
        }
    }

    fun cancelVoiceSynthesis() {
        if (!_isSynthesizingVoice.value) return
        voiceSynthJob?.cancel()
        voiceSynthJob = null
        _voiceSynthStatus.value = "Voice generation cancelled"
        showToast("Voice generation cancelled")
    }

    /**
     * Synthesizes each scene's voiceover BEFORE rendering video, trims leading silence,
     * measures exact decoded sample counts, and locks the project's [MasterTimeline]
     * so every scene duration = measured audio duration + 150 ms tail padding.
     */
    fun generateVoiceoverAudioFromScript() {
        if (_isSynthesizingVoice.value) return
        voiceSynthJob?.cancel()
        voiceSynthJob = viewModelScope.launch {
            _isSynthesizingVoice.value = true
            _voiceSynthProgress.value = 0f
            _voiceSynthStatus.value = "Preparing voice synthesis..."
            try {
                val proj = _project.value
                val cfg = settings.value
                val clean = StoryAndJsonEngine.buildCleanVoiceoverScript(proj)
                if (cfg.isCartesiaReady) {
                    showToast("Generating Cartesia AI voices (Boy/Girl/Young/Old/Ghost)...")
                } else if (StoryAndJsonEngine.containsBanglaScript(clean) && !audioEngine.isBanglaTtsAvailable()) {
                    showToast("Synthesizing Bangla voiceover (verify Android Bangla TTS voice if silent)")
                } else {
                    showToast("Generating synced emotion voiceover...")
                }
                val result = audioEngine.synthesizeProjectVoicePartsMaster(
                    project = proj,
                    cartesiaSettings = cfg,
                    customCharacters = customCharacters.value,
                    fps = 30,
                    onProgress = { p ->
                        _voiceSynthProgress.value = p
                        _voiceSynthStatus.value = "Synthesizing voice parts ${(p * 100).toInt()}%"
                    },
                    onStatus = { note -> _voiceSynthStatus.value = note }
                )
                if (result != null) {
                    pushUndo()
                    _project.value = result.updatedProject
                    _playTimeSec.value = 0f
                    _selectedSceneIdx.value = 0
                    if (result.failedParts.isEmpty() && result.wavFile.exists() && result.timeline.totalSamples > 0L) {
                        val analysis = audioEngine.analyzeAudioWav(result.wavFile)
                        _audioAnalysis.value = analysis
                        updateLiveAudioAmp(result.updatedProject, 0f)
                        _voiceSynthProgress.value = 1f
                    } else {
                        _audioAnalysis.value = null
                        _audioAmplitude.value = -1f
                        _voiceSynthProgress.value = 0f
                    }
                    showToast(result.statusNote ?: "Voiceover synced to master timeline")
                } else {
                    showToast(_voiceSynthStatus.value.ifBlank { "Voice engine unavailable" })
                }
            } catch (_: CancellationException) {
                _voiceSynthStatus.value = "Voice generation cancelled"
            } catch (e: Exception) {
                _voiceSynthStatus.value = "Voice error: ${e.message ?: "Unknown error"}"
                showToast("Voice error: ${e.message ?: "Could not synthesize audio"}")
            } finally {
                _isSynthesizingVoice.value = false
                voiceSynthJob = null
            }
        }
    }

    /**
     * Retries synthesis for a single failed or stale [VoicePart], keeping all other
     * cached READY lines intact, then rebuilds the sample-exact master timeline and WAV.
     */
    fun retryVoicePart(partId: String) {
        if (_isSynthesizingVoice.value) return
        voiceSynthJob?.cancel()
        voiceSynthJob = viewModelScope.launch {
            _isSynthesizingVoice.value = true
            _voiceSynthProgress.value = 0f
            _voiceSynthStatus.value = "Retrying failed line..."
            try {
                val result = audioEngine.synthesizeProjectVoicePartsMaster(
                    project = _project.value,
                    cartesiaSettings = settings.value,
                    customCharacters = customCharacters.value,
                    fps = 30,
                    onlyPartIds = setOf(partId),
                    onProgress = { p -> _voiceSynthProgress.value = p },
                    onStatus = { note -> _voiceSynthStatus.value = note }
                )
                if (result != null) {
                    _project.value = result.updatedProject
                    if (result.failedParts.isEmpty() && result.wavFile.exists() && result.timeline.totalSamples > 0L) {
                        _audioAnalysis.value = audioEngine.analyzeAudioWav(result.wavFile)
                        updateLiveAudioAmp(result.updatedProject, _playTimeSec.value)
                        _voiceSynthProgress.value = 1f
                    }
                    showToast(result.statusNote ?: "Retry finished")
                } else {
                    showToast("Retry failed — check voice engine or API key")
                }
            } catch (_: CancellationException) {
                _voiceSynthStatus.value = "Retry cancelled"
            } catch (e: Exception) {
                _voiceSynthStatus.value = "Retry error: ${e.message ?: "Unknown error"}"
                showToast("Retry error: ${e.message ?: "Could not retry line"}")
            } finally {
                _isSynthesizingVoice.value = false
                voiceSynthJob = null
            }
        }
    }

    fun generateVoiceoverAudioFromRawText(rawText: String) {
        if (_isSynthesizingVoice.value) return
        if (rawText.isBlank()) {
            showToast("Enter or paste voiceover text first")
            return
        }
        voiceSynthJob?.cancel()
        voiceSynthJob = viewModelScope.launch {
            _isSynthesizingVoice.value = true
            _voiceSynthProgress.value = 0f
            _voiceSynthStatus.value = "Synthesizing custom voiceover..."
            try {
                val proj = _project.value
                val cfg = settings.value
                if (cfg.isCartesiaReady) {
                    showToast("Generating Cartesia AI voiceover...")
                } else if (StoryAndJsonEngine.containsBanglaScript(rawText) && !audioEngine.isBanglaTtsAvailable()) {
                    showToast("Synthesizing Bangla script (verify Android Bangla TTS voice if silent)")
                } else {
                    showToast("Synthesizing custom emotion voiceover...")
                }
                val wav = audioEngine.synthesizeCustomScriptWav(
                    rawText = rawText,
                    baseSpeed = proj.voiceoverSpeed,
                    basePitch = proj.voicePitch,
                    preset = proj.voiceTonePreset,
                    cartesiaSettings = cfg,
                    onProgress = { p ->
                        _voiceSynthProgress.value = p
                        _voiceSynthStatus.value = "Synthesizing script ${(p * 100).toInt()}%"
                    }
                )
                if (wav != null && wav.exists()) {
                    val label = if (cfg.isCartesiaReady) "Cartesia AI Custom Voice" else "Custom Voiceover (Synced)"
                    attachAudioFile(wav, label)
                    _voiceSynthProgress.value = 1f
                    _voiceSynthStatus.value = "Custom voiceover ready"
                } else {
                    _voiceSynthStatus.value = "Could not synthesize audio for this script"
                    showToast("Could not synthesize audio for this script")
                }
            } catch (_: CancellationException) {
                _voiceSynthStatus.value = "Voice generation cancelled"
            } catch (e: Exception) {
                _voiceSynthStatus.value = "Voice error: ${e.message ?: "Unknown error"}"
                showToast("Voice error: ${e.message ?: "Could not synthesize audio"}")
            } finally {
                _isSynthesizingVoice.value = false
                voiceSynthJob = null
            }
        }
    }

    fun buildVideoFromVoiceoverText(rawText: String) {
        if (rawText.isBlank()) {
            showToast("Enter or paste script text first")
            return
        }
        val built = StoryAndJsonEngine.convertRawTextToCartoonProject(
            title = "",
            rawText = rawText,
            ratio = _project.value.aspectRatio
        )
        val s = settings.value
        _project.value = SoundEffectsEngine.attachAutoSfx(
            built.copy(
                subtitleEnabled = s.defaultSubtitles,
                voiceoverEnabled = s.defaultVoiceover
            )
        )
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        showToast("Built ${built.sceneCount} auto-detected scenes")
        navigateTo(StudioRoute.PREVIEW)
        play()
    }

    fun previewEmotionVoiceoverLine(text: String, emotion: CharacterEmotion) {
        val proj = _project.value
        if (StoryAndJsonEngine.containsBanglaScript(text) && !audioEngine.isBanglaTtsAvailable()) {
            showToast("Speaking Bangla via system TTS (install Bangla voice pack in Android Settings if needed)")
        }
        audioEngine.speakLineWithEmotion(
            text, emotion, proj.voiceoverSpeed, proj.voicePitch, proj.voiceTonePreset
        )
    }

    // -------------------------------------------------------------------------
    // EXPORT (MP4 VIDEO, PNG THUMBNAIL, SRT CAPTIONS, PROJECT JSON)
    // -------------------------------------------------------------------------

    fun toggleDebugRigOverlay() {
        _debugRigOverlay.value = !_debugRigOverlay.value
    }

    fun cancelExport() {
        if (!_isExporting.value) return
        exportJob?.cancel()
        exportJob = null
        _exportStatus.value = "Export cancelled"
        showToast("MP4 export cancelled")
    }

    fun exportMp4(quality: ExportQuality) {
        if (_isExporting.value) return
        pause()
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _isExporting.value = true
            _exportProgress.value = 0.02f
            _exportStatus.value = "Preparing video & voiceover..."
            try {
                var proj = _project.value
                var audioFile = proj.audioPath?.let { File(it) }?.takeIf { it.exists() }
                val hasUnreadyParts = proj.voiceParts.any { it.status != VoicePartStatus.READY }
                val needsSynthOnExport = proj.voiceoverEnabled && (audioFile == null || hasUnreadyParts)
                if (needsSynthOnExport) {
                    _exportStatus.value = "Synthesizing voice parts master before render..."
                    val synthResult = audioEngine.synthesizeProjectVoicePartsMaster(
                        project = proj,
                        cartesiaSettings = settings.value,
                        customCharacters = customCharacters.value,
                        fps = quality.fps,
                        onProgress = { p -> _exportProgress.value = p * 0.25f },
                        onStatus = { note -> _exportStatus.value = note }
                    )
                    if (synthResult == null) {
                        _exportStatus.value = "Export stopped: voice engine unavailable"
                        showToast("Voice engine unavailable — add a Cartesia key or install device TTS")
                        return@launch
                    }
                    proj = synthResult.updatedProject
                    _project.value = proj
                    if (synthResult.failedParts.isNotEmpty()) {
                        val firstFail = synthResult.failedParts.first()
                        _exportStatus.value = "Export paused: ${synthResult.failedParts.size} voice line(s) failed (${firstFail.speaker})"
                        showToast("Retry failed voice line before exporting: ${firstFail.speaker}")
                        return@launch
                    }
                    audioFile = synthResult.wavFile
                    _audioAnalysis.value = audioEngine.analyzeAudioWav(synthResult.wavFile)
                }
                val synthesizedOnExport = needsSynthOnExport
                val saved = Mp4VideoExporter.exportProjectToMp4(
                    context = getApplication(),
                    project = proj,
                    customCharacters = customCharacters.value,
                    quality = quality,
                    wavAudioFile = audioFile
                ) { frac, msg ->
                    _exportProgress.value = if (synthesizedOnExport) 0.25f + frac * 0.75f else frac
                    _exportStatus.value = msg
                }
                _lastExportedMp4.value = saved.cacheFile
                _lastExportedVideoUri.value = saved.publicUri
                _lastSavedVideoPath.value = saved.displayPath
                val kb = saved.cacheFile.length() / 1024
                _exportStatus.value = if (saved.savedToPublicStorage) {
                    "Saved to ${saved.displayPath} (${kb} KB)"
                } else {
                    "Exported (${kb} KB): ${saved.displayPath}"
                }
                showToast(
                    if (saved.savedToPublicStorage) "Saved to Internal Storage/${saved.displayPath}"
                    else "Video exported to app folder"
                )
            } catch (_: CancellationException) {
                _exportStatus.value = "Export cancelled"
            } catch (e: Exception) {
                _exportStatus.value = "Export failed: ${e.message}"
                showToast("Export error: ${e.message}")
            } finally {
                _isExporting.value = false
                exportJob = null
            }
        }
    }

    fun shareFile(file: File, mimeType: String, title: String, contentUri: Uri? = null) {
        val ctx = getApplication<Application>()
        val uri = when {
            contentUri != null && contentUri.scheme == "content" -> contentUri
            else -> FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(chooser)
    }

    fun shareLastExportedMp4(title: String) {
        val file = _lastExportedMp4.value ?: return
        shareFile(file, "video/mp4", title, _lastExportedVideoUri.value)
    }

    fun exportAndShareThumbnail() {
        viewModelScope.launch {
            runCatching {
                val saved = Mp4VideoExporter.exportThumbnailPng(
                    getApplication(), _project.value, customCharacters.value, _playTimeSec.value
                )
                showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "Thumbnail exported")
                shareFile(saved.cacheFile, "image/png", "${_project.value.title} Thumbnail", saved.publicUri)
            }.onFailure { err ->
                showToast("Thumbnail export failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    fun exportAndShareSrt() {
        viewModelScope.launch {
            runCatching {
                val srt = StoryAndJsonEngine.buildSrtSubtitles(_project.value)
                val fileName = "captions_${System.currentTimeMillis()}.srt"
                val saved = Mp4VideoExporter.exportTextArtifact(
                    getApplication(), fileName, srt, "application/x-subrip"
                )
                showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "SRT exported")
                shareFile(saved.cacheFile, "text/plain", "${_project.value.title} Subtitles (.srt)", saved.publicUri)
            }.onFailure { err ->
                showToast("SRT export failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    fun exportAndShareProjectJson() {
        viewModelScope.launch {
            runCatching {
                val json = StoryAndJsonEngine.serializeProject(_project.value)
                val fileName = "project_${System.currentTimeMillis()}.json"
                val saved = Mp4VideoExporter.exportTextArtifact(
                    getApplication(), fileName, json, "application/json"
                )
                showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "JSON exported")
                shareFile(saved.cacheFile, "application/json", "${_project.value.title} Project (.json)", saved.publicUri)
            }.onFailure { err ->
                showToast("JSON export failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    fun copyToClipboard(label: String, text: String, toastMsg: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast(toastMsg)
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            showToast("Could not open browser")
        }
    }

    // -------------------------------------------------------------------------
    // SETTINGS UPDATES
    // -------------------------------------------------------------------------

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { repo.setThemeMode(mode) }
    fun setDarkTheme(v: Boolean) = viewModelScope.launch { repo.setDarkTheme(v) }
    fun setDefaultSubtitles(v: Boolean) = viewModelScope.launch { repo.setDefaultSubtitles(v) }
    fun setDefaultVoiceover(v: Boolean) = viewModelScope.launch { repo.setDefaultVoiceover(v) }
    fun setDefaultRatio(r: AspectRatio) = viewModelScope.launch { repo.setDefaultRatio(r) }
    fun setDefaultVoiceSpeed(s: Float) = viewModelScope.launch { repo.setDefaultVoiceSpeed(s) }

    // -------------------------------------------------------------------------
    // CARTESIA AI VOICE GENERATOR (Prompts for API key ONLY if missing!)
    // -------------------------------------------------------------------------

    fun requestAiVoiceGeneration(rawText: String? = null) {
        if (_isSynthesizingVoice.value) return
        if (rawText != null && rawText.isBlank()) {
            showToast("Enter or paste voiceover text first")
            return
        }
        val cfg = settings.value
        if (cfg.cartesiaApiKey.isBlank()) {
            pendingVoiceRawText = rawText
            _showCartesiaKeyDialog.value = true
            return
        }
        if (!cfg.cartesiaEnabled) {
            viewModelScope.launch { repo.setCartesiaEnabled(true) }
        }
        if (rawText == null) generateVoiceoverAudioFromScript()
        else generateVoiceoverAudioFromRawText(rawText)
    }

    fun dismissCartesiaKeyDialog() {
        _showCartesiaKeyDialog.value = false
        pendingVoiceRawText = null
    }

    fun saveCartesiaKeyAndGenerate(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            showToast("Please enter a valid Cartesia API key")
            return
        }
        val raw = pendingVoiceRawText
        pendingVoiceRawText = null
        _showCartesiaKeyDialog.value = false
        viewModelScope.launch {
            repo.setCartesiaApiKey(clean)
            repo.setCartesiaEnabled(true)
            val updatedCfg = settings.value.copy(cartesiaApiKey = clean, cartesiaEnabled = true)
            val missingVoiceSlots = updatedCfg.cartesiaVoiceBoy.isBlank() ||
                updatedCfg.cartesiaVoiceGirl.isBlank() ||
                updatedCfg.cartesiaVoiceOld.isBlank() ||
                updatedCfg.cartesiaVoiceGhost.isBlank()
            if (missingVoiceSlots) {
                CartesiaTtsEngine.fetchVoices(updatedCfg).onSuccess { voices ->
                    val assigned = CartesiaTtsEngine.autoAssignVoiceCategories(voices)
                    if (assigned.isNotEmpty()) repo.applyCartesiaVoiceMap(assigned)
                }
            }
            if (raw == null) generateVoiceoverAudioFromScript()
            else generateVoiceoverAudioFromRawText(raw)
        }
    }

    // -------------------------------------------------------------------------
    // CARTESIA AI TTS CONFIGURATION & AUTO VOICE ASSIGNMENT
    // -------------------------------------------------------------------------

    private val _isCartesiaBusy = MutableStateFlow(false)
    val isCartesiaBusy: StateFlow<Boolean> = _isCartesiaBusy.asStateFlow()

    fun setCartesiaEnabled(enabled: Boolean) = viewModelScope.launch { repo.setCartesiaEnabled(enabled) }
    fun setCartesiaApiKey(key: String) = viewModelScope.launch { repo.setCartesiaApiKey(key) }
    fun setCartesiaBaseUrl(url: String) = viewModelScope.launch { repo.setCartesiaBaseUrl(url) }
    fun setCartesiaModelId(modelId: String) = viewModelScope.launch { repo.setCartesiaModelId(modelId) }
    fun setCartesiaApiVersion(version: String) = viewModelScope.launch { repo.setCartesiaApiVersion(version) }
    fun setCartesiaVoiceId(cat: CartesiaVoiceCategory, voiceId: String) =
        viewModelScope.launch { repo.setCartesiaVoiceId(cat, voiceId) }

    fun autoFetchAndAssignCartesiaVoices() {
        if (_isCartesiaBusy.value) return
        val cfg = settings.value
        if (cfg.cartesiaApiKey.isBlank()) {
            showToast("Enter your Cartesia API key first")
            return
        }
        viewModelScope.launch {
            _isCartesiaBusy.value = true
            showToast("Fetching voices from Cartesia...")
            val res = CartesiaTtsEngine.fetchVoices(cfg)
            res.onSuccess { voices ->
                val assigned = CartesiaTtsEngine.autoAssignVoiceCategories(voices)
                if (assigned.isNotEmpty()) {
                    repo.applyCartesiaVoiceMap(assigned)
                    showToast("Auto-assigned ${assigned.size}/5 voices (Boy, Girl, Young, Old, Ghost)")
                } else {
                    showToast("No voices found in your Cartesia account")
                }
            }.onFailure { err ->
                showToast(err.message ?: "Could not fetch Cartesia voices")
            }
            _isCartesiaBusy.value = false
        }
    }

    fun previewCartesiaVoice(category: CartesiaVoiceCategory) {
        if (_isCartesiaBusy.value) return
        val cfg = settings.value
        if (cfg.cartesiaApiKey.isBlank()) {
            showToast("Add your Cartesia API key to test ${category.label} voice")
            return
        }
        viewModelScope.launch {
            _isCartesiaBusy.value = true
            val res = audioEngine.synthesizeCartesiaPreviewWav(cfg, category)
            res.onSuccess { wav ->
                audioEngine.playAudioFile(wav.absolutePath, 0f, 1.0f)
                showToast("Playing ${category.label} Cartesia voice")
            }.onFailure { err ->
                showToast(err.message ?: "Preview failed")
            }
            _isCartesiaBusy.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceSynthJob?.cancel()
        exportJob?.cancel()
        pause()
        SoundEffectsEngine.stopPreviewSfx()
        MotionXRenderer.clearCaches()
        audioEngine.release()
    }
}
