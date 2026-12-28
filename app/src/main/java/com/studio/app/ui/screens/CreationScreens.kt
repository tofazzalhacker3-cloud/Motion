package com.studio.app.ui.screens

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
import com.studio.app.data.MotionXCatalog
import com.studio.app.engine.StoryAndJsonEngine
import com.studio.app.model.*
import com.studio.app.ui.components.AccentPrimaryButton
import com.studio.app.ui.components.RatioSelectorRow
import com.studio.app.ui.components.StudioCard
import com.studio.app.ui.components.WaveformVisualizer
import com.studio.app.ui.theme.JetBrainsMonoFamily
import com.studio.app.viewmodel.MotionXViewModel
import com.studio.app.viewmodel.StudioRoute

@Composable
fun QuickStoryScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    var topic by remember { mutableStateOf("") }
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
                    "Enter an English or Bangla topic or paste a full multi-line script. 2D Studio auto-detects language, characters, places, emotions, actions, and slower emotional voiceover.",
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

                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                Spacer(Modifier.height(4.dp))
                AccentPrimaryButton(
                    text = "Create Video & Preview",
                    icon = Icons.Filled.PlayArrow,
                    onClick = { vm.createQuickStoryVideo(topic, ratio) },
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
                    "Supports 2D Story JSON (actors, bg, emotion, camera, motion_graphics), Master JSON (dialogue/action arrays), and Minimal JSON.",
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
    var ratio by remember { mutableStateOf(AspectRatio.RATIO_9_16) }
    var fullSchema by remember { mutableStateOf(false) }
    var banglaRuralMode by remember { mutableStateOf(false) }
    var languageMode by remember { mutableStateOf("Auto") }
    var durationMinutes by remember { mutableFloatStateOf(1.0f) }

    val durationPlan = remember(durationMinutes) {
        StoryAndJsonEngine.computeDurationPlan(durationMinutes)
    }

    val generatedPrompt = remember(topic, ratio, fullSchema, banglaRuralMode, languageMode, durationMinutes) {
        if (banglaRuralMode) {
            StoryAndJsonEngine.buildBanglaRuralPrompt(topic, durationMinutes)
        } else {
            StoryAndJsonEngine.buildCartoonAiPrompt(topic, ratio, fullSchema, languageMode, durationMinutes)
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
                    "1) Pick duration & topic  2) Copy the Markdown JSON prompt to Claude, ChatGPT, or Gemini  3) Paste the returned ```json block into JSON-to-Video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Video Topic (English or Bangla)") },
                    placeholder = { Text("e.g. A village boy saving his family farm...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !banglaRuralMode,
                        onClick = { banglaRuralMode = false },
                        label = { Text("2D Cartoon JSON") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = banglaRuralMode,
                        onClick = {
                            banglaRuralMode = true
                            ratio = AspectRatio.RATIO_16_9
                            languageMode = "Bangla"
                        },
                        label = { Text("Bangla Rural Story (16:9)") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_prompt_bangla_rural")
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Full Camera Specs", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = fullSchema, onCheckedChange = { fullSchema = it })
                }

                AccentPrimaryButton(
                    text = "Copy AI Prompt",
                    icon = Icons.Filled.ContentCopy,
                    onClick = { vm.copyToClipboard("2D Studio AI Prompt", generatedPrompt, "Prompt copied! Paste in Claude, ChatGPT, or Gemini") },
                    testTag = "copy_ai_prompt_button"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("2D Studio AI Prompt", generatedPrompt, "Copied prompt — opening Claude")
                            vm.openExternalUrl("https://claude.ai/new")
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("Claude") }
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("2D Studio AI Prompt", generatedPrompt, "Copied prompt — opening ChatGPT")
                            vm.openExternalUrl("https://chatgpt.com/")
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) { Text("ChatGPT") }
                    OutlinedButton(
                        onClick = {
                            vm.copyToClipboard("2D Studio AI Prompt", generatedPrompt, "Copied prompt — opening Gemini")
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
                ratio = ratio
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
                    "Upload MP3, WAV, M4A, or record your voice. Auto-detects speech pauses & RMS valleys and locks every subtitle and 2D scene directly to your audio.",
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
                                val loaded = project.cartoonScenes
                                    .filter { !it.isTitleCard && it.text.isNotBlank() }
                                    .joinToString("\n") { sc ->
                                        if (sc.speaker.isNotBlank() && !sc.speaker.equals("Narrator", true)) {
                                            "${sc.speaker}: ${sc.text}"
                                        } else sc.text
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

                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                AccentPrimaryButton(
                    text = if (isAnalyzing) "Analyzing Audio..." else "Sync Subtitles & Create 2D Video",
                    icon = Icons.Filled.GraphicEq,
                    onClick = {
                        vm.buildAudioToVideo(
                            uri = selectedAudioUri,
                            title = title,
                            transcript = transcript,
                            speakerCount = speakerCount,
                            ratio = ratio
                        )
                    },
                    testTag = "a2v_build_button"
                )
            }
        }
    }
}
