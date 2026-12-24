package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.engine.ExportQuality
import com.example.engine.StoryAndJsonEngine
import com.example.model.*
import com.example.viewmodel.MotionXViewModel
import com.example.viewmodel.StudioRoute
import java.io.File

@Composable
fun StudioAccordionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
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
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
fun ExportShareAccordion(
    vm: MotionXViewModel,
    project: ProjectDocument,
    selectedQuality: ExportQuality,
    onSelectQuality: (ExportQuality) -> Unit,
    isExporting: Boolean,
    exportProgress: Float,
    exportStatus: String,
    lastMp4: File?,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    StudioAccordionCard(
        title = "Export MP4 Video & Share",
        subtitle = "Native H.264 MP4 + AAC Voiceover • PNG • SRT • JSON",
        icon = Icons.Filled.VideoFile,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "accordion_export"
    ) {
        Text("Export Quality", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExportQuality.entries.forEach { q ->
                FilterChip(
                    selected = selectedQuality == q,
                    onClick = { onSelectQuality(q) },
                    label = { Text(q.label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        if (isExporting) {
            LinearProgressIndicator(
                progress = { exportProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (exportStatus.isNotBlank()) {
            Text(exportStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        AccentPrimaryButton(
            text = if (isExporting) "Exporting MP4..." else "Export MP4 Video",
            icon = Icons.Filled.Download,
            enabled = !isExporting,
            onClick = { vm.exportMp4(selectedQuality) },
            testTag = "export_mp4_button"
        )

        lastMp4?.let { mp4 ->
            Button(
                onClick = { vm.shareFile(mp4, "video/mp4", project.title) },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share Exported MP4")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { vm.exportAndShareThumbnail() },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Thumb", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { vm.exportAndShareSrt() },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text(".SRT", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { vm.exportAndShareProjectJson() },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text(".JSON", maxLines = 1, softWrap = false) }
        }
        OutlinedButton(
            onClick = { vm.saveCurrentProject() },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
        ) {
            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Project to Device")
        }
    }
}

@Composable
fun VoiceoverScriptAccordion(
    vm: MotionXViewModel,
    project: ProjectDocument,
    isSynthesizing: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    StudioAccordionCard(
        title = "Voiceover Script (Emotion & Slower)",
        subtitle = "Pure spoken text (no extra text) + Emotion-paced cues",
        icon = Icons.Filled.RecordVoiceOver,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "accordion_script"
    ) {
        val report = remember(project) { StoryAndJsonEngine.analyzeVoiceoverProject(project) }
        val cleanScript = report.cleanScript
        val emotionScript = report.emotionSlowerScript
        val timedScript = report.timedSyncScript

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = {},
                label = { Text("Lang: ${report.detectedLanguage.label}") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
            AssistChip(
                onClick = {},
                label = { Text("Mood: ${report.dominantEmotion.label}") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
        }

        Text(
            "Clean Voiceover (Zero Extra Text):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            cleanScript.ifBlank { "No spoken lines yet." },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { vm.copyToClipboard("Clean Voiceover", cleanScript, "Copied pure voiceover script (no extra text)") },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Clean", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { vm.copyToClipboard("Emotion Slower Voiceover", emotionScript, "Copied emotion + slower script") },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Emotion", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { vm.copyToClipboard("Timed Sync Voiceover", timedScript, "Copied exact timestamp-matched voiceover script") },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Timed", maxLines = 1, softWrap = false) }
        }

        Button(
            onClick = { vm.generateVoiceoverAudioFromScript() },
            enabled = !isSynthesizing,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("gen_voiceover_btn")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isSynthesizing) "Synthesizing Voiceover..." else "Generate Slower Emotion Audio Track")
        }

        OutlinedButton(
            onClick = { vm.navigateTo(StudioRoute.VOICEOVER_SCRIPT) },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
        ) {
            Text("Open Full Voiceover Script Studio")
        }
    }
}

@Composable
fun AudioVoiceStudioAccordion(
    vm: MotionXViewModel,
    project: ProjectDocument,
    playTime: Float,
    audioAnalysis: AudioAnalysisResult?,
    sceneBoundaries: List<Float>,
    isRecording: Boolean,
    isSynthesizing: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val context = LocalContext.current

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.importAudioUri(uri)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startVoiceRecording()
        else vm.showToast("Microphone permission is needed for recording")
    }

    StudioAccordionCard(
        title = "Audio & Voice Studio",
        subtitle = project.audioName ?: "Built-in emotion voiceover • Mic • File import",
        icon = Icons.Filled.Mic,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "accordion_audio"
    ) {
        audioAnalysis?.let { analysis ->
            WaveformVisualizer(
                peaks = analysis.peaks,
                progressFraction = (playTime / project.totalDurationSec.coerceAtLeast(1f)).coerceIn(0f, 1f),
                sceneBoundariesFraction = sceneBoundaries
            )
            val totalMatch = kotlin.math.abs(project.totalDurationSec - analysis.durationSec) < 0.25f
            Text(
                text = if (totalMatch) {
                    "Synced: ${project.audioName ?: "Voice"} • ${String.format("%.1fs", analysis.durationSec)} (${analysis.utterances.size} pauses)"
                } else {
                    "Attached: ${project.audioName ?: "Voice"} (${String.format("%.1fs", analysis.durationSec)}) — tap Sync Exact"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Voiceover Enabled", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = project.voiceoverEnabled,
                onCheckedChange = { on -> vm.updateProject { it.copy(voiceoverEnabled = on) } }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (isRecording) vm.stopVoiceRecording()
                    else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) vm.startVoiceRecording() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("audio_record_btn")
            ) {
                Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRecording) "Stop Rec" else "Record Mic", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("audio_import_btn")
            ) {
                Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Audio", maxLines = 1, softWrap = false)
            }
        }

        Button(
            onClick = { vm.generateVoiceoverAudioFromScript() },
            enabled = !isSynthesizing,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("audio_auto_tts_btn")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isSynthesizing) "Synthesizing Voiceover..." else "Generate AI TTS Voiceover Track")
        }

        if (project.audioPath != null) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.applyAudioEffect(normalize = true) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Normalize") }
                OutlinedButton(
                    onClick = { vm.applyAudioEffect(noiseGate = true) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Clean Noise") }
                OutlinedButton(
                    onClick = { vm.applyAudioEffect(trimSilence = true) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Trim Silence") }
                OutlinedButton(
                    onClick = { vm.syncScenesToAudioDuration() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Sync Exact") }
                OutlinedButton(
                    onClick = { vm.removeAttachedAudio() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Remove") }
            }

            Text("Audio Offset: ${String.format("%.1fs", project.audioOffsetSec)}", style = MaterialTheme.typography.labelMedium)
            StudioSlider(
                value = project.audioOffsetSec,
                onValueChange = { off -> vm.updateProject { it.copy(audioOffsetSec = off) } },
                valueRange = -3.0f..3.0f
            )
        }

        Text("Voice Tone Preset", style = MaterialTheme.typography.labelMedium)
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

        Text("Voiceover Speed (Slower = deeper emotion): ${String.format("%.2fx", project.voiceoverSpeed)}", style = MaterialTheme.typography.labelMedium)
        StudioSlider(
            value = project.voiceoverSpeed,
            onValueChange = { spd -> vm.updateProject { it.copy(voiceoverSpeed = spd) } },
            valueRange = 0.60f..1.25f
        )

        Text("Voice Pitch: ${String.format("%.2f", project.voicePitch)}", style = MaterialTheme.typography.labelMedium)
        StudioSlider(
            value = project.voicePitch,
            onValueChange = { p -> vm.updateProject { it.copy(voicePitch = p) } },
            valueRange = 0.70f..1.35f
        )
    }
}

@Composable
fun TextMotionSceneEditorAccordion(
    vm: MotionXViewModel,
    project: ProjectDocument,
    selectedIdx: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    if (project.textMotionScenes.isEmpty()) return
    val safeIdx = selectedIdx.coerceIn(0, project.textMotionScenes.lastIndex)
    val sc = project.textMotionScenes[safeIdx]

    StudioAccordionCard(
        title = "Motion Scene Editor (#${safeIdx + 1})",
        subtitle = "${sc.type.id.uppercase()} • ${sc.emotion.label} • ${String.format("%.1fs", sc.durationSec)}",
        icon = Icons.Filled.Edit,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "accordion_tmx_edit"
    ) {
        Text("Block Type", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextMotionBlockType.entries.forEach { bt ->
                FilterChip(
                    selected = sc.type == bt,
                    onClick = {
                        vm.updateProject { p ->
                            p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                                if (i == safeIdx) item.copy(type = bt) else item
                            })
                        }
                    },
                    label = { Text(bt.id.uppercase()) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        OutlinedTextField(
            value = sc.label,
            onValueChange = { lbl ->
                vm.updateProject { p ->
                    p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                        if (i == safeIdx) item.copy(label = lbl) else item
                    })
                }
            },
            label = { Text("Top Eyebrow Label (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = sc.title,
            onValueChange = { ttl ->
                vm.updateProject { p ->
                    p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                        if (i == safeIdx) item.copy(title = ttl) else item
                    })
                }
            },
            label = { Text("On-Screen Kinetic Title") },
            minLines = 1,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = sc.highlight,
            onValueChange = { hl ->
                vm.updateProject { p ->
                    p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                        if (i == safeIdx) item.copy(highlight = hl) else item
                    })
                }
            },
            label = { Text("Highlight Word / Metric / CTA Badge") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (sc.type in setOf(TextMotionBlockType.LIST, TextMotionBlockType.STEPS, TextMotionBlockType.GRID, TextMotionBlockType.BARS)) {
            OutlinedTextField(
                value = sc.items.joinToString(", "),
                onValueChange = { raw ->
                    val parsed = raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    vm.updateProject { p ->
                        p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                            if (i == safeIdx) item.copy(items = parsed) else item
                        })
                    }
                },
                label = { Text("Items (Comma separated)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = sc.subtitle,
            onValueChange = { sub ->
                vm.updateProject { p ->
                    p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                        if (i == safeIdx) item.copy(subtitle = sub) else item
                    })
                }
            },
            label = { Text("Subtitle & Spoken Voiceover Line") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Voiceover Emotion", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CharacterEmotion.entries.forEach { emo ->
                FilterChip(
                    selected = sc.emotion == emo,
                    onClick = {
                        vm.updateProject { p ->
                            p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                                if (i == safeIdx) item.copy(emotion = emo) else item
                            })
                        }
                    },
                    label = { Text(emo.label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        Text("Scene Duration: ${String.format("%.1fs", sc.durationSec)}", style = MaterialTheme.typography.labelMedium)
        StudioSlider(
            value = sc.durationSec,
            onValueChange = { d ->
                vm.updateProject { p ->
                    p.copy(textMotionScenes = p.textMotionScenes.mapIndexed { i, item ->
                        if (i == safeIdx) item.copy(durationSec = d) else item
                    })
                }
            },
            valueRange = 1.0f..15.0f
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { vm.undo() },
                enabled = vm.canUndo(),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Undo", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = {
                    val inserted = TextMotionScene(
                        type = TextMotionBlockType.HOOK,
                        title = "New Motion Scene",
                        highlight = "KEY",
                        subtitle = "Add your voiceover line here.",
                        durationSec = 3.5f
                    )
                    vm.updateProject { p ->
                        val next = p.textMotionScenes.toMutableList()
                        next.add((safeIdx + 1).coerceAtMost(next.size), inserted)
                        p.copy(textMotionScenes = next)
                    }
                    vm.jumpToScene((safeIdx + 1).coerceAtMost(project.textMotionScenes.size))
                },
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Add Scene", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = {
                    if (project.textMotionScenes.size > 1) {
                        vm.updateProject { p ->
                            p.copy(textMotionScenes = p.textMotionScenes.filterIndexed { i, _ -> i != safeIdx })
                        }
                        vm.jumpToScene((safeIdx - 1).coerceAtLeast(0))
                    }
                },
                enabled = project.textMotionScenes.size > 1,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) { Text("Delete", maxLines = 1, softWrap = false) }
        }
    }
}
