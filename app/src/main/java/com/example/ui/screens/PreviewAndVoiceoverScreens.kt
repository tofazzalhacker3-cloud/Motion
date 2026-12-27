package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MotionXCatalog
import com.example.engine.ExportQuality
import com.example.engine.MotionXRenderer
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
import com.example.viewmodel.MotionXViewModel
import com.example.viewmodel.StudioRoute

@Composable
fun PreviewStudioScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
    val debugRigOverlay by vm.debugRigOverlay.collectAsState()

    var openSection by remember { mutableStateOf("export") }
    var selectedQuality by remember { mutableStateOf(ExportQuality.STANDARD) }
    @Suppress("UNUSED_VARIABLE") val unusedCtx = context

    val sceneBoundaries = remember(project) {
        val total = project.totalDurationSec.coerceAtLeast(1f)
        val durations = if (project.mode == VideoMode.CARTOON_2D) {
            project.cartoonScenes.map { it.durationSec }
        } else {
            project.textMotionScenes.map { it.durationSec }
        }
        var acc = 0f
        durations.dropLast(1).map { d ->
            acc += d
            acc / total
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stage Canvas
        item {
            MotionXCanvasStage(
                project = project,
                timeSec = playTime,
                customCharacters = customChars,
                audioAmplitude = audioAmplitude,
                debugRig = debugRigOverlay
            )
        }

        // Playback & Speed Controls
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledIconButton(
                        onClick = { vm.togglePlay() },
                        modifier = Modifier.testTag("preview_play_button")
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
                    if (project.mode == VideoMode.CARTOON_2D) {
                        FilterChip(
                            selected = debugRigOverlay,
                            onClick = { vm.toggleDebugRigOverlay() },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.AccessibilityNew,
                                    contentDescription = "Toggle bone and IK debug overlay",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Rig Debug") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("toggle_debug_rig")
                        )
                    }
                }
            }
        }

        // Active-Scene Auto SFX Strip (visible, tap-to-preview)
        item(key = "preview_auto_sfx_strip") {
            com.example.ui.components.AutoSfxStrip(
                project = project,
                selectedIdx = selectedIdx,
                onPreview = { vm.previewSfx(it) },
                onEditClick = { openSection = "sfx" }
            )
        }

        // Scene Strip
        item(key = "preview_scene_strip") {
            val count = project.sceneCount
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(
                    items = (0 until count).toList(),
                    key = { idx, _ ->
                        if (project.mode == VideoMode.CARTOON_2D) "c_${project.cartoonScenes[idx].id}"
                        else "m_${project.textMotionScenes[idx].id}"
                    }
                ) { idx, _ ->
                    val label = if (project.mode == VideoMode.CARTOON_2D) {
                        val sc = project.cartoonScenes[idx]
                        if (sc.isTitleCard) "Title" else "#${idx + 1} ${sc.speaker}"
                    } else {
                        "#${idx + 1} ${project.textMotionScenes[idx].type.id}"
                    }
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { vm.jumpToScene(idx) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }
        }

        // 1. EXPORT MP4 & SHARE ACCORDION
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

        // 2. VOICEOVER SCRIPT (NO EXTRA TEXT + EMOTION WITH SLOWER)
        item {
            VoiceoverScriptAccordion(
                vm = vm,
                project = project,
                isSynthesizing = isSynthesizing,
                expanded = openSection == "script",
                onToggle = { openSection = if (openSection == "script") "" else "script" }
            )
        }

        // 3. AUDIO & VOICE STUDIO (NO MUSIC SYSTEM)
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

        // 3b. SCENE SOUND EFFECTS (Auto-Detected Rain, Birds, Phone Call, Foley & Motion SFX)
        item {
            SoundEffectsAccordion(
                vm = vm,
                project = project,
                selectedIdx = selectedIdx,
                expanded = openSection == "sfx",
                onToggle = { openSection = if (openSection == "sfx") "" else "sfx" }
            )
        }

        // 4. SCENE EDITOR & UNDO
        if (project.mode == VideoMode.CARTOON_2D && project.cartoonScenes.isNotEmpty()) {
            item {
                val safeIdx = selectedIdx.coerceIn(0, project.cartoonScenes.lastIndex)
                val sc = project.cartoonScenes[safeIdx]
                AccordionCard(
                    title = "Scene Editor (#${safeIdx + 1})",
                    subtitle = "${sc.speaker} • ${sc.emotion.label} • ${String.format("%.1fs", sc.durationSec)}",
                    icon = Icons.Filled.Edit,
                    expanded = openSection == "edit",
                    onToggle = { openSection = if (openSection == "edit") "" else "edit" }
                ) {
                    OutlinedTextField(
                        value = sc.speaker,
                        onValueChange = { sp ->
                            vm.updateProject { p ->
                                p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item -> if (i == safeIdx) item.copy(speaker = sp) else item })
                            }
                        },
                        label = { Text("Speaker") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sc.text,
                        onValueChange = { txt ->
                            vm.updateProject { p ->
                                p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                    if (i == safeIdx) item.copy(text = txt, voiceText = txt) else item
                                })
                            }
                        },
                        label = { Text("Subtitle & Spoken Line") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Emotion (Affects Face + Slower Voiceover)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CharacterEmotion.entries.forEach { emo ->
                            FilterChip(
                                selected = sc.emotion == emo,
                                onClick = {
                                    vm.updateProject { p ->
                                        p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                            if (i == safeIdx) item.copy(
                                                emotion = emo,
                                                actors = item.actors.map { a -> a.copy(emotion = emo) }
                                            ) else item
                                        })
                                    }
                                },
                                label = { Text(emo.label) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }

                    Text("Background Place", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotionXCatalog.backgrounds.forEach { bg ->
                            FilterChip(
                                selected = sc.bgId == bg.id,
                                onClick = {
                                    vm.updateProject { p ->
                                        p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                            if (i == safeIdx) item.copy(bgId = bg.id) else item
                                        })
                                    }
                                },
                                label = { Text(bg.name) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }

                    Text("Scene Template", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SceneTemplateKind.entries.forEach { tpl ->
                            FilterChip(
                                selected = sc.template == tpl,
                                onClick = {
                                    vm.updateProject { p ->
                                        p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                            if (i == safeIdx) item.copy(template = tpl) else item
                                        })
                                    }
                                },
                                label = { Text(tpl.label) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("scene_template_${tpl.id}")
                            )
                        }
                    }

                    Text("Transition", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SceneTransition.entries.forEach { tr ->
                            FilterChip(
                                selected = sc.transition == tr,
                                onClick = {
                                    vm.updateProject { p ->
                                        p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                            if (i == safeIdx) item.copy(transition = tr) else item
                                        })
                                    }
                                },
                                label = { Text(tr.label) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("scene_transition_${tr.id}")
                            )
                        }
                    }

                    Text("Scene Duration: ${String.format("%.1fs", sc.durationSec)}", style = MaterialTheme.typography.labelMedium)
                    StudioSlider(
                        value = sc.durationSec,
                        onValueChange = { d ->
                            vm.updateProject { p ->
                                p.copy(cartoonScenes = p.cartoonScenes.mapIndexed { i, item ->
                                    if (i == safeIdx) item.copy(durationSec = d) else item
                                })
                            }
                        },
                        valueRange = 1.5f..15.0f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.undo() },
                            enabled = vm.canUndo(),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) { Text("Undo") }
                        OutlinedButton(
                            onClick = {
                                if (project.cartoonScenes.size > 1) {
                                    vm.updateProject { p ->
                                        p.copy(cartoonScenes = p.cartoonScenes.filterIndexed { i, _ -> i != safeIdx })
                                    }
                                    vm.jumpToScene((safeIdx - 1).coerceAtLeast(0))
                                }
                            },
                            enabled = project.cartoonScenes.size > 1,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) { Text("Delete Scene") }
                    }
                }
            }
        } else if (project.mode == VideoMode.TEXT_MOTION && project.textMotionScenes.isNotEmpty()) {
            item {
                TextMotionSceneEditorAccordion(
                    vm = vm,
                    project = project,
                    selectedIdx = selectedIdx,
                    expanded = openSection == "edit",
                    onToggle = { openSection = if (openSection == "edit") "" else "edit" }
                )
            }
        }

        // 5. RATIO, SUBTITLES, LOOK & TIME OF DAY
        item {
            AccordionCard(
                title = "Ratio, Subtitles & Visual Look",
                subtitle = "${project.aspectRatio.label} • ${project.subtitleStyle.label} • ${project.artLook.label}",
                icon = Icons.Filled.AspectRatio,
                expanded = openSection == "look",
                onToggle = { openSection = if (openSection == "look") "" else "look" }
            ) {
                Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium)
                RatioSelectorRow(
                    selected = project.aspectRatio,
                    onSelect = { r -> vm.updateProject { it.copy(aspectRatio = r) } }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Subtitles", style = MaterialTheme.typography.bodyLarge)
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

                Text("Art Look", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val orderedLooks = listOf(ArtLook.BANGLA_FOLK) + ArtLook.entries.filter { it != ArtLook.BANGLA_FOLK }
                    orderedLooks.forEach { look ->
                        FilterChip(
                            selected = project.artLook == look,
                            onClick = { vm.updateProject { it.copy(artLook = look) } },
                            label = { Text(look.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("art_look_${look.id}")
                        )
                    }
                }

                if (project.artLook == ArtLook.BANGLA_FOLK) {
                    OutlinedButton(
                        onClick = { vm.applyBanglaRuralPreset() },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("apply_bangla_rural_preset")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Apply Clean Broadcast Frame (16:9, No Subtitles)")
                    }
                }

                Text("Time of Day", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeOfDay.entries.forEach { tod ->
                        FilterChip(
                            selected = project.timeOfDay == tod,
                            onClick = { vm.updateProject { it.copy(timeOfDay = tod) } },
                            label = { Text(tod.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccordionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun VoiceoverScriptScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val project by vm.project.collectAsState()
    val isSynthesizing by vm.isSynthesizingVoice.collectAsState()

    var sourceMode by remember { mutableIntStateOf(0) } // 0 = Active Project, 1 = Custom / Paste Raw Text
    var scriptTab by remember { mutableIntStateOf(1) }  // 0 = Pure Clean (No Extra Text), 1 = Emotion + Slower
    var customRawText by remember { mutableStateOf("") }

    val report = remember(sourceMode, project, customRawText) {
        if (sourceMode == 0) {
            StoryAndJsonEngine.analyzeVoiceoverProject(project)
        } else {
            StoryAndJsonEngine.analyzeRawVoiceoverText(customRawText)
        }
    }

    val activeScript = when (scriptTab) {
        0 -> report.cleanScript
        1 -> report.emotionSlowerScript
        else -> report.timedSyncScript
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
                Text("Voiceover Script Studio", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Auto-detects English, Bangla, and mixed scripts with extreme line-by-line emotion & slower pause timing. Clean mode has zero extra text.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sourceMode == 0,
                        onClick = { sourceMode = 0 },
                        label = { Text("Active Project") },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("vo_source_project")
                    )
                    FilterChip(
                        selected = sourceMode == 1,
                        onClick = { sourceMode = 1 },
                        label = { Text("Paste Bangla / English") },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("vo_source_custom")
                    )
                }

                AnimatedVisibility(visible = sourceMode == 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customRawText,
                            onValueChange = { customRawText = it },
                            label = { Text("Paste Bangla or English Script / Story") },
                            placeholder = {
                                Text("Paste Bangla or English lines (optional 'Speaker: Line') for instant auto-detection...")
                            },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("vo_custom_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    customRawText = listOf(
                                        "মা: সাবধানে যেও খোকা, রাতের বাতাস বেশ ঠান্ডা।",
                                        "রফি: চিন্তা করো না মা, আমি ঠিক সময়েই বাড়ি ফিরব।",
                                        "বর্ণনা: কয়েক মাস পর, রফি তার পুরোনো ব্যাগ খুলে মায়ের জমানো টাকা খুঁজে পেল... চোখে জল এসে গেল।",
                                        "রফি: আমি ফিরে এসেছি মা! তোমার দোয়া আমাকে হারতে দেয়নি!"
                                    ).joinToString("\n")
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("load_bangla_vo_sample")
                            ) { Text("Load Bangla Sample") }
                            OutlinedButton(
                                onClick = {
                                    customRawText = listOf(
                                        "Mom: Take this warm coat, Rafi. The night wind gets sharp.",
                                        "Narrator: Months later, Rafi found her folded savings tucked inside his suitcase.",
                                        "Rafi: I'm home, Mom! Every step was carried by your prayers!"
                                    ).joinToString("\n")
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Load English Sample") }
                            OutlinedButton(
                                onClick = { vm.buildVideoFromVoiceoverText(customRawText) },
                                enabled = customRawText.isNotBlank(),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("vo_convert_to_video")
                            ) { Text("Build 2D Video") }
                            OutlinedButton(
                                onClick = { vm.buildTextMotionFromVoiceoverText(customRawText) },
                                enabled = customRawText.isNotBlank(),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("vo_convert_to_tmx")
                            ) { Text("Build Text Motion") }
                        }
                    }
                }

                // Extreme Auto-Detection Summary Row
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Auto Language: ${report.detectedLanguage.label}") },
                        leadingIcon = { Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("vo_detected_lang_chip")
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text("Emotion: ${report.dominantEmotion.label}") },
                        leadingIcon = { Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text("Ideal Pace: ${String.format("%.2fx", report.recommendedSpeed)}") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = scriptTab == 0,
                        onClick = { scriptTab = 0 },
                        label = { Text("Clean (No Extra)") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tab_clean_voiceover")
                    )
                    FilterChip(
                        selected = scriptTab == 1,
                        onClick = { scriptTab = 1 },
                        label = { Text("Emotion + Slower") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tab_emotion_voiceover")
                    )
                    FilterChip(
                        selected = scriptTab == 2,
                        onClick = { scriptTab = 2 },
                        label = { Text("Timed Sync") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tab_timed_voiceover")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeScript.ifBlank { "Create a story, load JSON, or switch to 'Paste Bangla / English' above." },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.SansSerif),
                        modifier = Modifier.padding(14.dp).testTag("voiceover_script_output")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPrimaryButton(
                        text = when (scriptTab) {
                            0 -> "Copy Clean Script"
                            1 -> "Copy Emotion Script"
                            else -> "Copy Timed Sync Script"
                        },
                        icon = Icons.Filled.ContentCopy,
                        onClick = {
                            vm.copyToClipboard(
                                "Voiceover Script",
                                activeScript,
                                when (scriptTab) {
                                    0 -> "Copied pure script (no extra text)"
                                    1 -> "Copied emotion + slower script"
                                    else -> "Copied exact timestamp-matched voiceover script"
                                }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "copy_voiceover_script_button"
                    )
                }
            }
        }

        item {
            StudioCard {
                Text("Slower Emotion Voiceover Delivery", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pace: ${String.format("%.2fx", project.voiceoverSpeed)} • Preset: ${project.voiceTonePreset.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                StudioSlider(
                    value = project.voiceoverSpeed,
                    onValueChange = { spd -> vm.updateProject { it.copy(voiceoverSpeed = spd) } },
                    valueRange = 0.60f..1.15f
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceTonePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = project.voiceTonePreset == preset,
                            onClick = { vm.updateProject { it.copy(voiceTonePreset = preset) } },
                            label = { Text(preset.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (sourceMode == 0) vm.requestAiVoiceGeneration(null)
                        else vm.requestAiVoiceGeneration(customRawText)
                    },
                    enabled = !isSynthesizing,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("synthesize_voiceover_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isSynthesizing) "Generating AI Voice..." else "AI Voice Generator (Attach Audio)")
                }
            }
        }

        item {
            Text("Auto-Detected Line-by-Line Breakdown (${report.lines.size})", style = MaterialTheme.typography.titleMedium)
        }

        itemsIndexed(report.lines) { idx, item ->
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "#${idx + 1} • ${String.format("%.1f–%.1fs", item.startSec, item.endSec)} • ${String.format("%.2fx", item.suggestedRate)} • ${item.language.label} • ${item.emotion.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(item.spokenText, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { vm.previewEmotionVoiceoverLine(item.spokenText, item.emotion) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak line with emotion")
                    }
                }
            }
        }
    }
}
