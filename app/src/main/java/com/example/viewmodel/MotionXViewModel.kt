package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MotionXCatalog
import com.example.data.local.MotionXDatabase
import com.example.data.local.MotionXRepository
import com.example.data.local.SettingsStore
import com.example.data.local.StudioSettings
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class StudioRoute(val title: String) {
    HOME("MotionX Studio"),
    STORY_QUICK("Story to Video"),
    CREATE_2D("2D Story Builder"),
    TEXT_MOTION("Kinetic Text Motion"),
    AUDIO_TO_VIDEO("Audio to Video"),
    JSON_VIDEO("JSON to Video"),
    AI_FORM("AI Prompt Builder"),
    CATEGORY_STUDIO("Genre & Twist Studio"),
    CHARACTER_DESIGNER("Character Designer"),
    STOCK_LIBRARY("Stock Library"),
    PROJECTS("My Projects"),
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
                mode = VideoMode.CARTOON_2D,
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
    private var sfxPrepJob: Job? = null
    private var lastSpokenSceneIndex = -1
    private var activeRecordingFile: File? = null

    init {
        com.example.engine.render.RenderPrimitives.initFonts(application)
        audioEngine.initTts()
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun navigateTo(route: StudioRoute) {
        if (currentRoute.value == route) return
        if (currentRoute.value == StudioRoute.PREVIEW || currentRoute.value == StudioRoute.TEXT_MOTION) {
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
        lastSpokenSceneIndex = -1

        // Play attached audio track if available
        val audioFile = proj.audioPath?.let { File(it) }?.takeIf { it.exists() }
        if (audioFile != null) {
            val startAt = (_playTimeSec.value - proj.audioOffsetSec).coerceAtLeast(0f)
            audioEngine.playAudioFile(audioFile.absolutePath, startAt, _playbackSpeed.value)
        }

        // Play procedural synced SFX bed + motion UI hits in lockstep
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
                    if (idx != lastSpokenSceneIndex && currentProj.voiceoverEnabled && audioFile == null) {
                        lastSpokenSceneIndex = idx
                        speakSceneAt(currentProj, idx)
                    }
                }
            }
        }
    }

    private fun speakSceneAt(proj: ProjectDocument, idx: Int) {
        when (proj.mode) {
            VideoMode.CARTOON_2D -> {
                val sc = proj.cartoonScenes.getOrNull(idx) ?: return
                if (sc.spokenLine.isNotBlank()) {
                    audioEngine.speakLineWithEmotion(
                        sc.spokenLine, sc.emotion,
                        proj.voiceoverSpeed * _playbackSpeed.value,
                        proj.voicePitch,
                        proj.voiceTonePreset
                    )
                }
            }
            VideoMode.TEXT_MOTION -> {
                val sc = proj.textMotionScenes.getOrNull(idx) ?: return
                if (sc.spokenLine.isNotBlank()) {
                    audioEngine.speakLineWithEmotion(
                        sc.spokenLine, sc.emotion,
                        proj.voiceoverSpeed * _playbackSpeed.value,
                        proj.voicePitch,
                        proj.voiceTonePreset
                    )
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
            lastSpokenSceneIndex = -1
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
        if (!com.example.engine.SoundEffectsEngine.hasActiveSfx(proj)) {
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

    fun previewSfx(tag: com.example.engine.SfxTag) {
        com.example.engine.SoundEffectsEngine.playPreviewSfx(tag)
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

    fun toggleSceneSfx(sceneIdx: Int, tag: com.example.engine.SfxTag) {
        val proj = _project.value
        updateProject { p ->
            when (p.mode) {
                VideoMode.CARTOON_2D -> {
                    val sc = p.cartoonScenes.getOrNull(sceneIdx) ?: return@updateProject p
                    val autoTags = com.example.engine.SoundEffectsEngine.detectCartoonSceneSfx(sc, p.timeOfDay)
                    val updatedOverrides = updateOverrideList(sc.sfxTags, autoTags, tag, p.autoSfx)
                    val list = p.cartoonScenes.toMutableList()
                    list[sceneIdx] = sc.copy(sfxTags = updatedOverrides)
                    p.copy(cartoonScenes = list)
                }
                VideoMode.TEXT_MOTION -> {
                    val sc = p.textMotionScenes.getOrNull(sceneIdx) ?: return@updateProject p
                    val autoTags = com.example.engine.SoundEffectsEngine.detectTextMotionSceneSfx(sc, p.textMotionTheme)
                    val updatedOverrides = updateOverrideList(sc.sfxTags, autoTags, tag, p.autoSfx)
                    val list = p.textMotionScenes.toMutableList()
                    list[sceneIdx] = sc.copy(sfxTags = updatedOverrides)
                    p.copy(textMotionScenes = list)
                }
            }
        }
        val activeAfter = when (_project.value.mode) {
            VideoMode.CARTOON_2D -> _project.value.cartoonScenes.getOrNull(sceneIdx)?.let {
                com.example.engine.SoundEffectsEngine.effectiveSfxForCartoonScene(it, _project.value)
            }.orEmpty()
            VideoMode.TEXT_MOTION -> _project.value.textMotionScenes.getOrNull(sceneIdx)?.let {
                com.example.engine.SoundEffectsEngine.effectiveSfxForTextMotionScene(it, _project.value)
            }.orEmpty()
        }
        if (tag in activeAfter) previewSfx(tag)
        if (_isPlaying.value && proj.sfxEnabled) launchSyncedSfxPlayback(_project.value, _playTimeSec.value)
    }

    private fun updateOverrideList(
        current: List<String>,
        autoTags: List<com.example.engine.SfxTag>,
        tag: com.example.engine.SfxTag,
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
        _project.value = transform(_project.value)
    }

    fun loadStockTemplate(template: StockStoryTemplate, openPreview: Boolean = true) {
        pause()
        val s = settings.value
        val isBanglaRural = template.id == "bangla_rural_story"
        _project.value = SoundEffectsEngine.attachAutoSfx(
            ProjectDocument(
                title = template.title,
                mode = template.mode,
                aspectRatio = if (isBanglaRural) AspectRatio.RATIO_16_9 else template.aspectRatio,
                artLook = if (isBanglaRural) ArtLook.BANGLA_FOLK else ArtLook.DEPTH,
                subtitleEnabled = if (isBanglaRural) false else s.defaultSubtitles,
                voiceoverEnabled = s.defaultVoiceover,
                voiceoverSpeed = if (isBanglaRural) 0.84f else s.defaultVoiceoverSpeed,
                cartoonScenes = template.scenes,
                textMotionScenes = template.motionScenes,
                textMotionTheme = template.motionTheme
            )
        )
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
        _audioAnalysis.value = null
        _lastExportedMp4.value = null
        if (openPreview) {
            navigateTo(if (template.mode == VideoMode.TEXT_MOTION) StudioRoute.TEXT_MOTION else StudioRoute.PREVIEW)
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

    fun createQuickStoryVideo(topic: String, mode: VideoMode, ratio: AspectRatio) {
        val cleanTopic = topic.trim().ifBlank { MotionXCatalog.storyTopics.random() }
        val s = settings.value
        if (mode == VideoMode.TEXT_MOTION) {
            val script = """
                [Featured Insight] $cleanTopic | $cleanTopic
                ! Common mistake most people make | Low progress
                + Focused daily consistency | Real results
                list: 3 Action Steps | Start small today, Track every milestone, Keep your voice clear
                CTA: Start Creating Now | MOTIONX
            """.trimIndent()
            val scenes = StoryAndJsonEngine.parseTextMotionScript(script)
            _project.value = SoundEffectsEngine.attachAutoSfx(
                ProjectDocument(
                    title = cleanTopic,
                    mode = VideoMode.TEXT_MOTION,
                    aspectRatio = ratio,
                    subtitleEnabled = s.defaultSubtitles,
                    voiceoverEnabled = s.defaultVoiceover,
                    voiceoverSpeed = s.defaultVoiceoverSpeed,
                    textMotionTheme = TextMotionTheme.MAROON,
                    textMotionScenes = scenes
                )
            )
            _playTimeSec.value = 0f
            navigateTo(StudioRoute.TEXT_MOTION)
            play()
        } else {
            val autoGenre = StoryAndJsonEngine.detectGenreExtreme(cleanTopic)
            val story = if (cleanTopic.contains("\n") || cleanTopic.length > 90) {
                cleanTopic
            } else {
                StoryAndJsonEngine.generateGenreStoryScript(cleanTopic, autoGenre, addTwist = true)
            }
            val scenes = StoryAndJsonEngine.buildCartoonScenesFromStory(cleanTopic.lines().first().take(48), story)
            val tempDoc = ProjectDocument(
                title = cleanTopic.lines().first().take(48),
                mode = VideoMode.CARTOON_2D,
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
                mode = VideoMode.CARTOON_2D,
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

    fun applyTextMotionScript(
        title: String,
        script: String,
        theme: TextMotionTheme,
        ratio: AspectRatio,
        sceneDuration: Float
    ) {
        val parsed = StoryAndJsonEngine.parseTextMotionScript(script, sceneDuration)
        if (parsed.isEmpty()) {
            showToast("Add at least one script line")
            return
        }
        val s = settings.value
        val cur = _project.value
        val updated = SoundEffectsEngine.attachAutoSfx(
            cur.copy(
                title = title.ifBlank { theme.title },
                mode = VideoMode.TEXT_MOTION,
                aspectRatio = ratio,
                subtitleEnabled = s.defaultSubtitles,
                voiceoverEnabled = s.defaultVoiceover,
                voiceoverSpeed = s.defaultVoiceoverSpeed,
                textMotionTheme = theme,
                textMotionScenes = parsed
            )
        )
        val existingAnalysis = _audioAnalysis.value
        val existingPath = cur.audioPath
        _project.value = if (existingAnalysis != null && existingPath != null && File(existingPath).exists()) {
            audioEngine.alignExistingProjectToAudio(
                project = updated,
                wavPath = existingPath,
                wavName = cur.audioName ?: "Audio",
                analysis = existingAnalysis
            )
        } else {
            updated
        }
        _playTimeSec.value = 0f
        _selectedSceneIdx.value = 0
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
            navigateTo(if (parsed.mode == VideoMode.TEXT_MOTION) StudioRoute.TEXT_MOTION else StudioRoute.PREVIEW)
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
        navigateTo(if (proj.mode == VideoMode.TEXT_MOTION) StudioRoute.TEXT_MOTION else StudioRoute.PREVIEW)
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
        audioEngine.stopRecording()
        _isRecording.value = false
        val file = activeRecordingFile ?: return
        viewModelScope.launch {
            delay(180L)
            if (file.exists() && file.length() > 44) {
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
        ratio: AspectRatio = AspectRatio.RATIO_9_16,
        mode: VideoMode = VideoMode.CARTOON_2D,
        textMotionTheme: TextMotionTheme = TextMotionTheme.BLACK_YELLOW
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
                buildAudioToVideo(null, title, transcript, speakerCount, ratio, mode, textMotionTheme)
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
        ratio: AspectRatio,
        mode: VideoMode = VideoMode.CARTOON_2D,
        textMotionTheme: TextMotionTheme = TextMotionTheme.BLACK_YELLOW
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
                    ratio = ratio,
                    mode = mode,
                    textMotionTheme = textMotionTheme
                )
            )
            _project.value = newProj
            _playTimeSec.value = 0f
            _selectedSceneIdx.value = 0
            updateLiveAudioAmp(newProj, 0f)
            _isAnalyzingAudio.value = false
            showToast("Auto-matched ${newProj.sceneCount} scenes to ${String.format("%.1fs", analysis.durationSec)}")
            navigateTo(if (mode == VideoMode.TEXT_MOTION) StudioRoute.TEXT_MOTION else StudioRoute.PREVIEW)
            play()
        }
    }

    /**
     * Synthesizes emotion-paced slower TTS voiceover for the active project (or custom script)
     * and attaches it as a real WAV track.
     */
    fun generateVoiceoverAudioFromScript() {
        if (_isSynthesizingVoice.value) return
        viewModelScope.launch {
            _isSynthesizingVoice.value = true
            val proj = _project.value
            val cfg = settings.value
            val clean = StoryAndJsonEngine.buildCleanVoiceoverScript(proj)
            if (cfg.isCartesiaReady) {
                showToast("Generating Cartesia AI voices (Boy/Girl/Young/Old/Ghost)...")
            } else if (StoryAndJsonEngine.containsBanglaScript(clean) && !audioEngine.isBanglaTtsAvailable()) {
                showToast("Synthesizing Bangla voiceover (verify Android Bangla TTS voice if silent)")
            } else {
                showToast("Generating emotion-paced slower voiceover...")
            }
            var statusNote: String? = null
            val wav = audioEngine.synthesizeProjectVoiceoverWav(
                project = proj,
                cartesiaSettings = cfg,
                customCharacters = customCharacters.value,
                onStatus = { statusNote = it }
            )
            _isSynthesizingVoice.value = false
            if (wav != null && wav.exists()) {
                val label = if (cfg.isCartesiaReady) "Cartesia AI Multi-Voice" else "Emotion Voiceover (Slower)"
                attachAudioFile(wav, label)
                statusNote?.let { showToast(it) }
            } else {
                showToast(statusNote ?: "Voice engine unavailable")
            }
        }
    }

    fun generateVoiceoverAudioFromRawText(rawText: String) {
        if (_isSynthesizingVoice.value) return
        if (rawText.isBlank()) {
            showToast("Enter or paste voiceover text first")
            return
        }
        viewModelScope.launch {
            _isSynthesizingVoice.value = true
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
                cartesiaSettings = cfg
            )
            _isSynthesizingVoice.value = false
            if (wav != null && wav.exists()) {
                val label = if (cfg.isCartesiaReady) "Cartesia AI Custom Voice" else "Custom Voiceover (Slower)"
                attachAudioFile(wav, label)
            } else {
                showToast("Could not synthesize audio for this script")
            }
        }
    }

    fun buildTextMotionFromVoiceoverText(rawText: String) {
        if (rawText.isBlank()) {
            showToast("Enter or paste script text first")
            return
        }
        val theme = _project.value.textMotionTheme
        val ratio = _project.value.aspectRatio
        applyTextMotionScript("Voiceover Motion", rawText, theme, ratio, theme.defaultSceneSec)
        showToast("Built Kinetic Text Motion from voiceover script")
        navigateTo(StudioRoute.TEXT_MOTION)
        play()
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
                val proj = _project.value
                var audioFile = proj.audioPath?.let { File(it) }?.takeIf { it.exists() }
                if (audioFile == null && proj.voiceoverEnabled) {
                    _exportStatus.value = "Synthesizing slower emotional voiceover..."
                    audioFile = audioEngine.synthesizeProjectVoiceoverWav(
                        project = proj,
                        cartesiaSettings = settings.value,
                        customCharacters = customCharacters.value,
                        onProgress = { p -> _exportProgress.value = p * 0.25f }
                    )
                }
                val saved = Mp4VideoExporter.exportProjectToMp4(
                    context = getApplication(),
                    project = proj,
                    customCharacters = customCharacters.value,
                    quality = quality,
                    wavAudioFile = audioFile
                ) { frac, msg ->
                    _exportProgress.value = if (proj.audioPath == null && proj.voiceoverEnabled) 0.25f + frac * 0.75f else frac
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
            } catch (_: kotlinx.coroutines.CancellationException) {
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
            val saved = Mp4VideoExporter.exportThumbnailPng(
                getApplication(), _project.value, customCharacters.value, _playTimeSec.value
            )
            showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "Thumbnail exported")
            shareFile(saved.cacheFile, "image/png", "${_project.value.title} Thumbnail", saved.publicUri)
        }
    }

    fun exportAndShareSrt() {
        viewModelScope.launch {
            val srt = StoryAndJsonEngine.buildSrtSubtitles(_project.value)
            val fileName = "captions_${System.currentTimeMillis()}.srt"
            val saved = Mp4VideoExporter.exportTextArtifact(
                getApplication(), fileName, srt, "application/x-subrip"
            )
            showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "SRT exported")
            shareFile(saved.cacheFile, "text/plain", "${_project.value.title} Subtitles (.srt)", saved.publicUri)
        }
    }

    fun exportAndShareProjectJson() {
        viewModelScope.launch {
            val json = StoryAndJsonEngine.serializeProject(_project.value)
            val fileName = "project_${System.currentTimeMillis()}.json"
            val saved = Mp4VideoExporter.exportTextArtifact(
                getApplication(), fileName, json, "application/json"
            )
            showToast(if (saved.savedToPublicStorage) "Saved to ${saved.displayPath}" else "JSON exported")
            shareFile(saved.cacheFile, "application/json", "${_project.value.title} Project (.json)", saved.publicUri)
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

    fun setThemeMode(mode: com.example.data.local.AppThemeMode) = viewModelScope.launch { repo.setThemeMode(mode) }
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
        // Key is already configured — ensure enabled and generate immediately with zero prompt!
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
        pause()
        audioEngine.release()
    }
}
