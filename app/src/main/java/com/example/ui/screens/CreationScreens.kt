package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MotionXCatalog
import com.example.engine.ExportQuality
import com.example.engine.StoryAndJsonEngine
import com.example.model.*
import com.example.ui.components.AccentPrimaryButton
import com.example.ui.components.AudioVoiceStudioAccordion
import com.example.ui.components.ExportShareAccordion
import com.example.ui.components.MotionXCanvasStage
import com.example.ui.components.RatioSelectorRow
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSlider
import com.example.ui.components.TextMotionSceneEditorAccordion
import com.example.ui.components.SoundEffectsAccordion
import com.example.ui.components.VoiceoverScriptAccordion
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.MotionXViewModel
import com.example.viewmodel.StudioRoute

@Composable
fun QuickStoryScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    var topic by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(VideoMode.CARTOON_2D) }
    var ratio by remember { mutableStateOf(vm.settings.value.defaultRatio) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("1-Click Story to Video", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Enter an English or Bangla topic or paste a full multi-line script. MotionX auto-detects language, characters, places, emotions, actions, and slower emotional voiceover.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Story Topic or Script (English / Bangla)") },
                    placeholder = { Text("e.g. The Honest Ledger or paste Bangla/English lines...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("quick_story_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { topic = MotionXCatalog.storyTopics.random() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Random Topic")
                    }
                    OutlinedButton(
                        onClick = { vm.navigateTo(StudioRoute.CREATE_2D) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Detailed Editor")
                    }
                }
            }
        }

        item {
            StudioCard {
                Text("Ready Topic Ideas", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MotionXCatalog.storyTopics.forEach { item ->
                        FilterChip(
                            selected = topic == item,
                            onClick = { topic = item },
                            label = { Text(item) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Video Style", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == VideoMode.CARTOON_2D,
                        onClick = { mode = VideoMode.CARTOON_2D },
                        label = { Text("2D Cartoon") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = mode == VideoMode.TEXT_MOTION,
                        onClick = { mode = VideoMode.TEXT_MOTION },
                        label = { Text("Kinetic Text Motion") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                Spacer(Modifier.height(4.dp))
                AccentPrimaryButton(
                    text = "Create Video & Preview",
                    icon = Icons.Filled.PlayArrow,
                    onClick = { vm.createQuickStoryVideo(topic, mode, ratio) },
                    testTag = "quick_story_create_button"
                )
                OutlinedButton(
                    onClick = {
                        val tpl = MotionXCatalog.stockTemplates.firstOrNull { it.id == "bangla_rural_story" }
                            ?: MotionXCatalog.stockTemplates.first()
                        vm.loadStockTemplate(tpl, openPreview = true)
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("launch_bangla_rural_template")
                ) {
                    Icon(Icons.Outlined.MovieFilter, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Bangla Rural Story (16:9)")
                }
            }
        }
    }
}

@Composable
fun Create2DStoryScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val customChars by vm.customCharacters.collectAsState()
    val allChars = customChars + MotionXCatalog.characters

    var title by remember { mutableStateOf("") }
    var story by remember { mutableStateOf("") }
    var ratio by remember { mutableStateOf(vm.settings.value.defaultRatio) }
    var leadCharId by remember { mutableStateOf(allChars.first().id) }
    var bgId by remember { mutableStateOf(MotionXCatalog.backgrounds.first().id) }
    var cameraMove by remember { mutableStateOf(CameraMove.AUTO) }
    var subtitles by remember { mutableStateOf(true) }
    var voiceover by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("Step 1 • Title & Script", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video Title") },
                    placeholder = { Text("e.g. The Honest Ledger") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create2d_title_input")
                )
                OutlinedTextField(
                    value = story,
                    onValueChange = { story = it },
                    label = { Text("Story Lines (One line = One scene)") },
                    placeholder = {
                        Text("[courtyard] Rafi: Good morning everyone!\n[school] Ms. Clara: Let us begin today's lesson.")
                    },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("create2d_script_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val t = title.ifBlank { MotionXCatalog.storyTopics.random() }
                            title = t
                            story = StoryAndJsonEngine.generateGenreStoryScript(t, StoryGenre.LIFE, true)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Auto-Fill Sample")
                    }
                    OutlinedButton(
                        onClick = { story = "" },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        item {
            StudioCard {
                Text("Step 2 • Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })
            }
        }

        item {
            StudioCard {
                Text("Step 3 • Lead Character & Background", style = MaterialTheme.typography.titleMedium)
                Text("Lead Character", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allChars.take(14).forEach { c ->
                        FilterChip(
                            selected = leadCharId == c.id,
                            onClick = { leadCharId = c.id },
                            label = { Text(c.name) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Primary Scene Place", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MotionXCatalog.backgrounds.take(14).forEach { b ->
                        FilterChip(
                            selected = bgId == b.id,
                            onClick = { bgId = b.id },
                            label = { Text(b.name) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }

        item {
            StudioCard {
                Text("Step 4 • Camera & Voiceover", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CameraMove.entries.forEach { move ->
                        FilterChip(
                            selected = cameraMove == move,
                            onClick = { cameraMove = move },
                            label = { Text(move.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Subtitles", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = subtitles, onCheckedChange = { subtitles = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emotion Slower Voiceover", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = voiceover, onCheckedChange = { voiceover = it })
                }

                AccentPrimaryButton(
                    text = "Build 2D Video & Preview",
                    icon = Icons.Filled.Movie,
                    onClick = {
                        vm.createDetailed2DVideo(title, story, ratio, leadCharId, bgId, cameraMove, subtitles, voiceover)
                    },
                    testTag = "create2d_build_button"
                )
            }
        }
    }
}

@Composable
fun TextMotionStudioScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val project by vm.project.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val playTime by vm.playTimeSec.collectAsState()
    val playbackSpeed by vm.playbackSpeed.collectAsState()
    val selectedIdx by vm.selectedSceneIdx.collectAsState()
    val customChars by vm.customCharacters.collectAsState()
    val audioAnalysis by vm.audioAnalysis.collectAsState()
    val audioAmplitude by vm.audioAmplitude.collectAsState()
    val isRecording by vm.isRecording.collectAsState()
    val isSynthesizing by vm.isSynthesizingVoice.collectAsState()
    val isExporting by vm.isExporting.collectAsState()
    val exportProgress by vm.exportProgress.collectAsState()
    val exportStatus by vm.exportStatus.collectAsState()
    val lastMp4 by vm.lastExportedMp4.collectAsState()

    var selectedTheme by remember { mutableStateOf(project.textMotionTheme) }
    var ratio by remember { mutableStateOf(project.aspectRatio) }
    var sceneDur by remember { mutableFloatStateOf(selectedTheme.defaultSceneSec) }
    var openSection by remember { mutableStateOf("audio") }
    var selectedQuality by remember { mutableStateOf(ExportQuality.STANDARD) }
    var scriptText by remember {
        mutableStateOf(
            if (project.mode == VideoMode.TEXT_MOTION && project.textMotionScenes.isNotEmpty()) {
                project.textMotionScenes.joinToString("\n") { sc ->
                    when (sc.type) {
                        TextMotionBlockType.PROBLEM -> "! ${sc.title}${if (sc.highlight.isNotBlank()) " | ${sc.highlight}" else ""}"
                        TextMotionBlockType.SOLUTION -> "+ ${sc.title}${if (sc.highlight.isNotBlank()) " | ${sc.highlight}" else ""}"
                        TextMotionBlockType.LIST -> "list: ${sc.title} | ${sc.items.joinToString(", ")}"
                        TextMotionBlockType.STEPS -> "steps: ${sc.title} | ${sc.items.joinToString(", ")}"
                        TextMotionBlockType.GRID -> "grid: ${sc.title} | ${sc.items.joinToString(", ")}"
                        TextMotionBlockType.BARS -> "bars: ${sc.title} | ${sc.items.joinToString(", ")}"
                        TextMotionBlockType.CTA -> "cta: ${sc.title} | ${sc.highlight}"
                        else -> "${if (sc.label.isNotBlank()) "[${sc.label}] " else ""}${sc.title}${if (sc.highlight.isNotBlank()) " | ${sc.highlight}" else ""}"
                    }
                }
            } else {
                MotionXCatalog.sampleScriptForTheme(selectedTheme)
            }
        )
    }

    LaunchedEffect(Unit) {
        if (project.mode != VideoMode.TEXT_MOTION || project.textMotionScenes.isEmpty()) {
            vm.applyTextMotionScript(selectedTheme.title, scriptText, selectedTheme, ratio, sceneDur)
        }
    }

    val sceneBoundaries = remember(project) {
        val total = project.totalDurationSec.coerceAtLeast(1f)
        var acc = 0f
        project.textMotionScenes.map { it.durationSec }.dropLast(1).map { d ->
            acc += d
            acc / total
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Motion Stage
        item {
            MotionXCanvasStage(
                project = project,
                timeSec = playTime,
                customCharacters = customChars,
                audioAmplitude = audioAmplitude
            )
        }

        // Playback, Speed & Quick Jump Actions
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledIconButton(
                        onClick = { vm.togglePlay() },
                        modifier = Modifier.testTag("tmx_play_button")
                    ) {
                        Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play or pause")
                    }
                    StudioSlider(
                        value = playTime.coerceIn(0f, project.totalDurationSec),
                        onValueChange = { vm.seekTo(it) },
                        valueRange = 0f..project.totalDurationSec.coerceAtLeast(1f),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${com.example.ui.components.formatTimecode(playTime)} / ${com.example.ui.components.formatTimecode(project.totalDurationSec)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Speed:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(0.5f, 0.85f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                        FilterChip(
                            selected = kotlin.math.abs(playbackSpeed - spd) < 0.02f,
                            onClick = { vm.setPlaybackSpeed(spd) },
                            label = { Text("${spd}x") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { openSection = "audio" },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Audio", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { openSection = "script" },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Script", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { openSection = "sfx" },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SFX", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { openSection = "export" },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // Active-Scene Auto SFX Strip (visible, tap-to-preview)
        item(key = "tmx_auto_sfx_strip") {
            com.example.ui.components.AutoSfxStrip(
                project = project,
                selectedIdx = selectedIdx,
                onPreview = { vm.previewSfx(it) },
                onEditClick = { openSection = "sfx" }
            )
        }

        // Scene Strip Chips
        if (project.textMotionScenes.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    project.textMotionScenes.forEachIndexed { idx, sc ->
                        FilterChip(
                            selected = idx == selectedIdx,
                            onClick = { vm.jumpToScene(idx) },
                            label = { Text("#${idx + 1} ${sc.type.id.uppercase()}", maxLines = 1) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }

        // 1. AUDIO & VOICE STUDIO (Mic • Import Audio • AI TTS • Waveform • Effects • Sync Exact)
        item {
            AudioVoiceStudioAccordion(
                vm = vm,
                project = project,
                playTime = playTime,
                audioAnalysis = audioAnalysis,
                sceneBoundaries = sceneBoundaries,
                isRecording = isRecording,
                isSynthesizing = isSynthesizing,
                expanded = openSection == "audio",
                onToggle = { openSection = if (openSection == "audio") "" else "audio" }
            )
        }

        // 2. SOUND EFFECTS (Auto-Detected Kinetic Motion SFX + Speech Lock Badge)
        item {
            SoundEffectsAccordion(
                vm = vm,
                project = project,
                selectedIdx = selectedIdx,
                expanded = openSection == "sfx",
                onToggle = { openSection = if (openSection == "sfx") "" else "sfx" }
            )
        }

        // 3. VOICEOVER SCRIPT (Clean / Emotion / Timed + TTS Track)
        item {
            VoiceoverScriptAccordion(
                vm = vm,
                project = project,
                isSynthesizing = isSynthesizing,
                expanded = openSection == "script",
                onToggle = { openSection = if (openSection == "script") "" else "script" }
            )
        }

        // 3. MOTION SCENE EDITOR (Edit active scene block, title, highlight, subtitle, emotion, duration)
        item {
            TextMotionSceneEditorAccordion(
                vm = vm,
                project = project,
                selectedIdx = selectedIdx,
                expanded = openSection == "edit",
                onToggle = { openSection = if (openSection == "edit") "" else "edit" }
            )
        }

        // 4. EXPORT MP4 & SHARE
        item {
            ExportShareAccordion(
                vm = vm,
                project = project,
                selectedQuality = selectedQuality,
                onSelectQuality = { selectedQuality = it },
                isExporting = isExporting,
                exportProgress = exportProgress,
                exportStatus = exportStatus,
                lastMp4 = lastMp4,
                expanded = openSection == "export",
                onToggle = { openSection = if (openSection == "export") "" else "export" }
            )
        }

        // 5. THEME, RATIO & SUBTITLES
        item {
            StudioCard {
                Text("Motion Theme (8 Styles)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextMotionTheme.entries.forEach { t ->
                        FilterChip(
                            selected = selectedTheme == t,
                            onClick = {
                                selectedTheme = t
                                ratio = t.defaultRatio
                                sceneDur = t.defaultSceneSec
                                scriptText = MotionXCatalog.sampleScriptForTheme(t)
                                vm.applyTextMotionScript(t.title, scriptText, t, ratio, sceneDur)
                                vm.play()
                            },
                            label = { Text(t.title) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(
                    selected = ratio,
                    onSelect = {
                        ratio = it
                        vm.updateProject { p -> p.copy(aspectRatio = it) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Subtitles (CC)", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = project.subtitleEnabled,
                        onCheckedChange = { on -> vm.updateProject { it.copy(subtitleEnabled = on) } }
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubtitleStyle.entries.forEach { st ->
                        FilterChip(
                            selected = project.subtitleStyle == st,
                            onClick = { vm.updateProject { it.copy(subtitleStyle = st) } },
                            label = { Text(st.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }

        // 6. MOTION SCRIPT DSL
        item {
            StudioCard {
                Text("Motion Script DSL (One Line = One Scene)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Syntax: [Label] Title | highlight   •   ! Problem   •   + Solution   •   list: Title | A, B, C   •   bars: Title | Item 85   •   stick: Text   •   CTA: Action | BADGE",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = scriptText,
                    onValueChange = { scriptText = it },
                    minLines = 6,
                    maxLines = 12,
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.fillMaxWidth().testTag("tmx_script_input")
                )
                Text("Duration per Scene: ${String.format("%.1fs", sceneDur)}", style = MaterialTheme.typography.labelMedium)
                StudioSlider(
                    value = sceneDur,
                    onValueChange = { sceneDur = it },
                    valueRange = 2.0f..7.0f
                )
                AccentPrimaryButton(
                    text = "Apply Script & Play",
                    icon = Icons.Filled.PlayArrow,
                    onClick = {
                        vm.applyTextMotionScript(selectedTheme.title, scriptText, selectedTheme, ratio, sceneDur)
                        vm.play()
                    },
                    testTag = "tmx_apply_button"
                )
                OutlinedButton(
                    onClick = { vm.navigateTo(StudioRoute.AUDIO_TO_VIDEO) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Audio-to-Video Auto Matcher")
                }
            }
        }
    }
}

@Composable
fun JsonToVideoScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var jsonText by remember { mutableStateOf("") }

    val openJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { loaded ->
                jsonText = loaded
                vm.showToast("Loaded JSON file")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("Build Video Directly From JSON", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Supports 2D Story JSON (actors, bg, emotion, camera, motion_graphics), Master JSON (dialogue/action arrays), Minimal JSON, and Kinetic Text Motion JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            jsonText = """
                                {
                                  "title": "The Honest Ledger",
                                  "aspect_ratio": "9:16",
                                  "characters": [{"id": "rafi", "name": "Rafi"}, {"id": "mina", "name": "Mina"}],
                                  "scenes": [
                                    {
                                      "speaker": "Rafi",
                                      "text": "Every penny we earned is recorded cleanly in this book.",
                                      "voiceText": "Every penny we earned... is recorded cleanly in this book.",
                                      "emotion": "emotional",
                                      "bg": "shop",
                                      "duration": 5.0,
                                      "actors": [
                                        {"id": "rafi", "action": "write", "emotion": "emotional", "x": 0.36},
                                        {"id": "mina", "action": "idle", "emotion": "happy", "x": 0.68}
                                      ],
                                      "motion_graphics": {
                                        "money": "$5,000 Saved",
                                        "panel": {"title": "Daily Ledger", "rows": [["+", "Income", "$8,400"], ["-", "Cost", "$3,400"]]}
                                      },
                                      "camera": {"shot": "ms", "movement": "zoomIn", "effect": "warm"}
                                    },
                                    {
                                      "speaker": "Mina",
                                      "text": "Honesty always turns small steps into lasting trust!",
                                      "emotion": "happy",
                                      "bg": "market",
                                      "duration": 4.8,
                                      "actors": [
                                        {"id": "mina", "action": "talk", "emotion": "happy", "x": 0.38},
                                        {"id": "rafi", "action": "wave", "emotion": "happy", "x": 0.68}
                                      ]
                                    }
                                  ]
                                }
                            """.trimIndent()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Load 2D Sample")
                    }
                    OutlinedButton(
                        onClick = {
                            jsonText = """
                                {
                                  "theme": "blackyellow",
                                  "ratio": "1:1",
                                  "sceneDuration": 3.8,
                                  "scenes": [
                                    {"type": "yhook", "title": "Turn JSON Into Video Instantly", "highlight": "JSON Into Video", "subtitle": "Turn JSON into a crisp animated video in seconds.", "emotion": "excited"},
                                    {"type": "steps", "title": "3 Fast Steps", "items": ["Paste valid JSON", "Preview slower emotion voice", "Export HD MP4"], "subtitle": "Paste valid JSON, preview your voiceover, and export HD MP4.", "emotion": "normal"},
                                    {"type": "cta", "title": "Start Building", "highlight": "MOTIONX", "subtitle": "Create effortlessly with MotionX Studio.", "emotion": "happy"}
                                  ]
                                }
                            """.trimIndent()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Load Motion Sample")
                    }
                    OutlinedButton(
                        onClick = { openJsonFileLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open .json")
                    }
                    OutlinedButton(
                        onClick = { vm.navigateTo(StudioRoute.AI_FORM) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("AI Form")
                    }
                }

                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    label = { Text("Paste Video JSON") },
                    placeholder = { Text("{ \"title\": \"...\", \"scenes\": [ ... ] }") },
                    minLines = 9,
                    maxLines = 18,
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.fillMaxWidth().testTag("json_video_input")
                )

                AccentPrimaryButton(
                    text = "Build Video From JSON",
                    icon = Icons.Filled.PlayArrow,
                    onClick = { vm.applyJsonToVideo(jsonText) },
                    testTag = "json_build_button"
                )
            }
        }
    }
}

@Composable
fun AiPromptBuilderScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    var topic by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(VideoMode.CARTOON_2D) }
    var ratio by remember { mutableStateOf(AspectRatio.RATIO_9_16) }
    var theme by remember { mutableStateOf(TextMotionTheme.MAROON) }
    var fullSchema by remember { mutableStateOf(false) }
    var banglaRuralMode by remember { mutableStateOf(false) }
    var languageMode by remember { mutableStateOf("Auto") }
    var durationMinutes by remember { mutableFloatStateOf(1.0f) }

    val durationPlan = remember(durationMinutes, mode) {
        StoryAndJsonEngine.computeDurationPlan(durationMinutes, mode)
    }

    val generatedPrompt = remember(topic, mode, ratio, theme, fullSchema, banglaRuralMode, languageMode, durationMinutes) {
        when {
            mode == VideoMode.CARTOON_2D && banglaRuralMode ->
                StoryAndJsonEngine.buildBanglaRuralPrompt(topic, durationMinutes)
            mode == VideoMode.CARTOON_2D ->
                StoryAndJsonEngine.buildCartoonAiPrompt(topic, ratio, fullSchema, languageMode, durationMinutes)
            else ->
                StoryAndJsonEngine.buildTextMotionAiPrompt(topic, theme, ratio, languageMode, durationMinutes)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("AI Application Form (JSON Generator)", style = MaterialTheme.typography.titleLarge)
                Text(
                    "1) Pick duration, topic & mode  2) Copy the Markdown JSON prompt to Claude, ChatGPT, or Gemini  3) Paste the returned ```json block into JSON-to-Video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Video Topic (English or Bangla)") },
                    placeholder = { Text("e.g. Promo video for my expense tracker app...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = mode == VideoMode.CARTOON_2D && !banglaRuralMode,
                        onClick = {
                            mode = VideoMode.CARTOON_2D
                            banglaRuralMode = false
                        },
                        label = { Text("2D Cartoon JSON") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = mode == VideoMode.CARTOON_2D && banglaRuralMode,
                        onClick = {
                            mode = VideoMode.CARTOON_2D
                            banglaRuralMode = true
                            ratio = AspectRatio.RATIO_16_9
                            languageMode = "Bangla"
                        },
                        label = { Text("Bangla Rural Story (16:9)") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_prompt_bangla_rural")
                    )
                    FilterChip(
                        selected = mode == VideoMode.TEXT_MOTION,
                        onClick = {
                            mode = VideoMode.TEXT_MOTION
                            banglaRuralMode = false
                        },
                        label = { Text("Text Motion JSON") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                Text(
                    "Target Video Length (${durationPlan.label} • ${durationPlan.sceneCountMin}–${durationPlan.sceneCountMax} scenes • ~${durationPlan.approxWords} words)",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0.5f to "30 sec",
                        1.0f to "1 min",
                        2.0f to "2 min",
                        3.0f to "3 min",
                        5.0f to "5 min",
                        8.0f to "8 min",
                        10.0f to "10 min"
                    ).forEach { (mins, lbl) ->
                        FilterChip(
                            selected = kotlin.math.abs(durationMinutes - mins) < 0.05f,
                            onClick = { durationMinutes = mins },
                            label = { Text(lbl) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Script Language", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Auto", "English", "Bangla").forEach { lang ->
                        FilterChip(
                            selected = languageMode == lang,
                            onClick = { languageMode = lang },
                            label = { Text(lang) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                if (mode == VideoMode.CARTOON_2D) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include Full Camera Specs", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = fullSchema, onCheckedChange = { fullSchema = it })
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "App / Website Mode: AI will first ask you in Bangla for screenshots if real UI visuals are needed, then generate the Markdown ```json motion video.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextMotionTheme.entries.forEach { t ->
                            FilterChip(
                                selected = theme == t,
                                onClick = { theme = t },
                                label = { Text(t.title) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                AccentPrimaryButton(
                    text = "Copy AI Prompt",
                    icon = Icons.Filled.ContentCopy,
                    onClick = { vm.copyToClipboard("MotionX AI Prompt", generatedPrompt, "Prompt copied! Paste in Claude, ChatGPT, or Gemini") },
                    testTag = "copy_ai_prompt_button"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("MotionX AI Prompt", generatedPrompt, "Copied prompt — opening Claude")
                            vm.openExternalUrl("https://claude.ai/new")
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("Claude") }
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("MotionX AI Prompt", generatedPrompt, "Copied prompt — opening ChatGPT")
                            vm.openExternalUrl("https://chatgpt.com/")
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("ChatGPT") }
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("MotionX AI Prompt", generatedPrompt, "Copied prompt — opening Gemini")
                            vm.openExternalUrl("https://gemini.google.com/app")
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("Gemini") }
                }

                OutlinedButton(
                    onClick = { vm.navigateTo(StudioRoute.JSON_VIDEO) },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Paste Returned JSON → Build Video")
                }
            }
        }

        item {
            StudioCard {
                Text("Prompt Preview", style = MaterialTheme.typography.titleSmall)
                Text(
                    generatedPrompt,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AudioToVideoScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isRecording by vm.isRecording.collectAsState()
    val isAnalyzing by vm.isAnalyzingAudio.collectAsState()
    val stagedAnalysis by vm.stagedAudioAnalysis.collectAsState()
    val stagedName by vm.stagedAudioName.collectAsState()
    val project by vm.project.collectAsState()

    var selectedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var audioLabel by remember(stagedName, project.audioName) {
        mutableStateOf(stagedName ?: project.audioName ?: "No audio selected yet")
    }
    var title by remember { mutableStateOf("") }
    var transcript by remember { mutableStateOf("") }
    var speakerCount by remember { mutableIntStateOf(0) }
    var ratio by remember { mutableStateOf(vm.settings.value.defaultRatio) }
    var targetMode by remember { mutableStateOf(VideoMode.CARTOON_2D) }
    var selectedTheme by remember { mutableStateOf(TextMotionTheme.BLACK_YELLOW) }
    var autoBuildOnUpload by remember { mutableStateOf(true) }

    val parsedLines = remember(transcript) {
        StoryAndJsonEngine.splitSmartLines(transcript)
    }

    val previewBoundaries = remember(stagedAnalysis, parsedLines) {
        val analysis = stagedAnalysis ?: return@remember emptyList()
        val lines = if (parsedLines.isNotEmpty()) parsedLines else analysis.utterances.map { "" }
        vm.computeMatchedBoundariesPreview(lines, analysis)
    }

    val previewCutFractions = remember(stagedAnalysis, previewBoundaries) {
        val dur = stagedAnalysis?.durationSec?.coerceAtLeast(0.5f) ?: return@remember emptyList()
        if (previewBoundaries.size <= 2) emptyList()
        else previewBoundaries.drop(1).dropLast(1).map { (it / dur).coerceIn(0f, 1f) }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedAudioUri = uri
            audioLabel = "Analyzing uploaded audio..."
            vm.stageAudioForA2V(
                uri = uri,
                speakerCount = speakerCount,
                autoBuildIfTranscriptReady = autoBuildOnUpload,
                title = title,
                transcript = transcript,
                ratio = ratio,
                mode = targetMode,
                textMotionTheme = selectedTheme
            )
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startVoiceRecording()
        else vm.showToast("Microphone permission is needed to record voice")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("Audio-to-Video Studio (Voice Only)", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Upload MP3, WAV, M4A, or record your voice. Auto-detects speech pauses & RMS valleys and locks every subtitle and scene directly to your audio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { audioPicker.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("Choose Audio File (Auto-Match)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isAnalyzing) "Decoding & aligning pauses..." else audioLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        }
                    }
                }

                stagedAnalysis?.let { analysis ->
                    WaveformVisualizer(
                        peaks = analysis.peaks,
                        progressFraction = 0f,
                        sceneBoundariesFraction = previewCutFractions
                    )
                    Text(
                        "Matched: ${String.format("%.1fs", analysis.durationSec)} • ${analysis.utterances.size} speech pauses • ${analysis.utterances.map { it.speakerCluster }.distinct().size} pitch voice(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (previewBoundaries.size >= 2) {
                        val lineCount = previewBoundaries.size - 1
                        val previewSummary = (0 until lineCount.coerceAtMost(6)).joinToString("  •  ") { idx ->
                            "#${idx + 1}: ${String.format("%.1f", previewBoundaries[idx])}–${String.format("%.1f", previewBoundaries[idx + 1])}s"
                        } + if (lineCount > 6) "  •  +${lineCount - 6} more" else ""
                        Text(
                            previewSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-build when audio uploads (if script ready)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = autoBuildOnUpload,
                        onCheckedChange = { autoBuildOnUpload = it }
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (isRecording) {
                            vm.stopVoiceRecording()
                            selectedAudioUri = null
                            audioLabel = "Recorded Voiceover"
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) vm.startVoiceRecording() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRecording) "Stop Recording" else "Record Voice With Microphone")
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video Title (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Transcript / Subtitles", style = MaterialTheme.typography.titleSmall)
                    if (project.sceneCount > 0) {
                        TextButton(
                            onClick = {
                                val loaded = if (project.mode == VideoMode.CARTOON_2D) {
                                    project.cartoonScenes
                                        .filter { !it.isTitleCard && it.text.isNotBlank() }
                                        .joinToString("\n") { sc ->
                                            if (sc.speaker.isNotBlank() && !sc.speaker.equals("Narrator", true)) {
                                                "${sc.speaker}: ${sc.text}"
                                            } else sc.text
                                        }
                                } else {
                                    project.textMotionScenes.joinToString("\n") { it.spokenLine }
                                }
                                if (loaded.isNotBlank()) transcript = loaded
                                if (title.isBlank()) title = project.title
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Text("Load Current Script") }
                    }
                }

                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    label = { Text("One line = One synced subtitle & scene") },
                    placeholder = { Text("Rafi: Hey Mina, listen to this!\nMina: That sounds amazing!") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Speakers", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Auto Pitch", 1 to "1 Speaker", 2 to "2 Speakers", 3 to "3 Speakers").forEach { (cnt, lbl) ->
                        FilterChip(
                            selected = speakerCount == cnt,
                            onClick = {
                                speakerCount = cnt
                                if (stagedAnalysis != null) vm.reanalyzeStagedAudio(cnt)
                            },
                            label = { Text(lbl) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Video Style", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetMode == VideoMode.CARTOON_2D,
                        onClick = { targetMode = VideoMode.CARTOON_2D },
                        label = { Text("2D Cartoon") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = targetMode == VideoMode.TEXT_MOTION,
                        onClick = { targetMode = VideoMode.TEXT_MOTION },
                        label = { Text("Kinetic Text Motion") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                if (targetMode == VideoMode.TEXT_MOTION) {
                    Text("Motion Theme", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextMotionTheme.entries.forEach { t ->
                            FilterChip(
                                selected = selectedTheme == t,
                                onClick = { selectedTheme = t },
                                label = { Text(t.title) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                AccentPrimaryButton(
                    text = if (isAnalyzing) "Analyzing Audio..." else "Sync Subtitles & Create Video",
                    icon = Icons.Filled.GraphicEq,
                    onClick = {
                        vm.buildAudioToVideo(
                            uri = selectedAudioUri,
                            title = title,
                            transcript = transcript,
                            speakerCount = speakerCount,
                            ratio = ratio,
                            mode = targetMode,
                            textMotionTheme = selectedTheme
                        )
                    },
                    testTag = "a2v_build_button"
                )
            }
        }
    }
}
