package com.studio.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.studio.app.engine.ExportQuality
import com.studio.app.engine.SfxTag
import com.studio.app.engine.SoundEffectsEngine
import com.studio.app.engine.StoryAndJsonEngine
import com.studio.app.model.*
import com.studio.app.ui.theme.StudioMotion
import com.studio.app.viewmodel.MotionXViewModel
import com.studio.app.viewmodel.StudioRoute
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
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(StudioMotion.STANDARD_MS, easing = StudioMotion.CrispEasing)) + fadeIn(tween(StudioMotion.FAST_MS)),
                exit = shrinkVertically(tween(StudioMotion.FAST_MS, easing = StudioMotion.CrispEasing)) + fadeOut(tween(StudioMotion.FAST_MS))
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
                }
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
    val ctx = LocalContext.current
    val savedPath by vm.lastSavedVideoPath.collectAsState()
    val legacyWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Export proceeds regardless; falls back cleanly if user denies on Android 7-9
        vm.exportMp4(selectedQuality)
    }

    StudioAccordionCard(
        title = "Export MP4 Video & Share",
        subtitle = "Saves to Internal Storage / Movies / 2DStudio",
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccentPrimaryButton(
                text = if (isExporting) "Exporting MP4..." else "Export to Movies/2DStudio",
                icon = Icons.Filled.Download,
                enabled = !isExporting,
                onClick = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) {
                        legacyWriteLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        vm.exportMp4(selectedQuality)
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "export_mp4_button"
            )
            if (isExporting) {
                OutlinedButton(
                    onClick = { vm.cancelExport() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("cancel_export_button")
                ) {
                    Text("Cancel")
                }
            }
        }

        lastMp4?.let {
            if (!savedPath.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = savedPath.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = { vm.shareLastExportedMp4(project.title) },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Share Exported MP4", color = MaterialTheme.colorScheme.primary)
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

        val voiceProgress by vm.voiceSynthProgress.collectAsState()
        val voiceStatus by vm.voiceSynthStatus.collectAsState()
        if (isSynthesizing) {
            LinearProgressIndicator(
                progress = { voiceProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (voiceStatus.isNotBlank()) {
            Text(voiceStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { vm.requestAiVoiceGeneration(null) },
                enabled = !isSynthesizing,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("gen_voiceover_btn")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isSynthesizing) "Generating AI Voice..." else "Generate AI Voiceover Track")
            }
            if (isSynthesizing) {
                OutlinedButton(
                    onClick = { vm.cancelVoiceSynthesis() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("cancel_voice_script_btn")
                ) {
                    Text("Cancel")
                }
            }
        }

        FailedVoicePartsSection(vm = vm, project = project, isSynthesizing = isSynthesizing)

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

        val voiceProgress by vm.voiceSynthProgress.collectAsState()
        val voiceStatus by vm.voiceSynthStatus.collectAsState()
        if (isSynthesizing) {
            LinearProgressIndicator(
                progress = { voiceProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (voiceStatus.isNotBlank()) {
            Text(voiceStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { vm.requestAiVoiceGeneration(null) },
                enabled = !isSynthesizing,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("audio_auto_tts_btn")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSynthesizing) "Generating AI Voice..." else "AI Voice Generator (Boy/Girl/Old/Ghost)")
            }
            if (isSynthesizing) {
                OutlinedButton(
                    onClick = { vm.cancelVoiceSynthesis() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("cancel_voice_audio_btn")
                ) {
                    Text("Cancel")
                }
            }
        }

        FailedVoicePartsSection(vm = vm, project = project, isSynthesizing = isSynthesizing)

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundEffectsAccordion(
    vm: MotionXViewModel,
    project: ProjectDocument,
    selectedIdx: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val safeIdx = selectedIdx.coerceIn(0, (project.cartoonScenes.size - 1).coerceAtLeast(0))

    val activeTags = remember(project, safeIdx) {
        project.cartoonScenes.getOrNull(safeIdx)?.let {
            SoundEffectsEngine.effectiveSfxForCartoonScene(it, project)
        }.orEmpty()
    }

    val speechRange = project.cartoonScenes.getOrNull(safeIdx)?.let { it.speechStartSec to it.speechEndSec }

    val summaryText = when {
        !project.sfxEnabled -> "Off • Tap to enable scene sound effects"
        activeTags.isEmpty() -> "On • ${Math.round(project.sfxVolume * 100)}% • No SFX on scene #${safeIdx + 1}"
        else -> "Scene #${safeIdx + 1}: ${activeTags.joinToString(", ") { it.label }} • ${Math.round(project.sfxVolume * 100)}%"
    }

    val catalog = remember {
        listOf(
            SfxTag.RAIN, SfxTag.THUNDER, SfxTag.BIRDS, SfxTag.WIND,
            SfxTag.RIVER, SfxTag.TRAFFIC, SfxTag.CRICKETS, SfxTag.FIRE,
            SfxTag.PHONE_RING, SfxTag.DOOR_KNOCK, SfxTag.DOOR_OPEN, SfxTag.FOOTSTEPS,
            SfxTag.CLAP, SfxTag.HORN, SfxTag.SPLASH, SfxTag.DOG_BARK,
            SfxTag.COW_MOO, SfxTag.ROOSTER, SfxTag.BELL, SfxTag.COINS,
            SfxTag.WRITE, SfxTag.CAMERA, SfxTag.PUNCH, SfxTag.ALERT,
            SfxTag.SUCCESS, SfxTag.SAD_CHIME, SfxTag.WHOOSH
        )
    }

    StudioAccordionCard(
        title = "Scene Sound Effects (Auto SFX)",
        subtitle = summaryText,
        icon = Icons.Filled.GraphicEq,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "accordion_sfx"
    ) {
        if (speechRange != null && speechRange.first >= 0f && speechRange.second > speechRange.first) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "CC Speech Window Locked: ${String.format("%.2f", speechRange.first)}s – ${String.format("%.2f", speechRange.second)}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sound Effects", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Rain, birds, phone call, foley & ambience",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = project.sfxEnabled,
                onCheckedChange = { vm.setSfxEnabled(it) },
                modifier = Modifier.testTag("sfx_enabled_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-Detect from Scene", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Matches background, weather, actions & words",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = project.autoSfx,
                enabled = project.sfxEnabled,
                onCheckedChange = { vm.setAutoSfx(it) },
                modifier = Modifier.testTag("sfx_auto_switch")
            )
        }

        Text(
            "SFX Volume: ${Math.round(project.sfxVolume * 100)}% (auto-ducks under voice)",
            style = MaterialTheme.typography.labelMedium
        )
        StudioSlider(
            value = project.sfxVolume,
            onValueChange = { vm.setSfxVolume(it) },
            valueRange = 0f..1f,
            enabled = project.sfxEnabled,
            modifier = Modifier.testTag("sfx_volume_slider")
        )

        if (project.sfxEnabled) {
            Text(
                "Scene #${safeIdx + 1} Active SFX (tap to preview & toggle):",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (activeTags.isEmpty()) {
                Text(
                    "No SFX attached to this scene yet. Tap any sound below to add it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeTags.forEach { tag ->
                        FilterChip(
                            selected = true,
                            onClick = { vm.previewSfx(tag) },
                            label = { Text(tag.label, maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Preview ${tag.label}", modifier = Modifier.size(16.dp))
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { vm.toggleSceneSfx(safeIdx, tag) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove ${tag.label}", modifier = Modifier.size(16.dp))
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            Text(
                "Sound Library (tap to add / remove & preview):",
                style = MaterialTheme.typography.labelMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                catalog.forEach { tag ->
                    val isSelected = tag in activeTags
                    FilterChip(
                        selected = isSelected,
                        onClick = { vm.toggleSceneSfx(safeIdx, tag) },
                        label = { Text(tag.label, maxLines = 1) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FailedVoicePartsSection(
    vm: MotionXViewModel,
    project: ProjectDocument,
    isSynthesizing: Boolean
) {
    val failedParts = remember(project.voiceParts) {
        project.voiceParts.filter { it.status == VoicePartStatus.FAILED }
    }
    val readyCount = remember(project.voiceParts) {
        project.voiceParts.count { it.status == VoicePartStatus.READY }
    }
    val staleCount = remember(project.voiceParts) {
        project.voiceParts.count { it.status == VoicePartStatus.PENDING }
    }

    if (project.timeline?.isAudioMaster == true && failedParts.isEmpty() && project.voiceParts.isNotEmpty()) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    "Master Audio Synced · $readyCount/${project.voiceParts.size} parts · 48 kHz",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    } else if (staleCount > 0 && failedParts.isEmpty() && project.voiceParts.isNotEmpty()) {
        Text(
            "$staleCount edited line(s) need voice regeneration ($readyCount cached).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary
        )
    }

    if (failedParts.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Failed voice lines (${failedParts.size}) — retry without re-generating cached lines:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
            failedParts.forEach { part ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${part.speaker}: \"${part.text}\"",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                part.error ?: "Synthesis failed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { vm.retryVoicePart(part.id) },
                            enabled = !isSynthesizing,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("retry_part_${part.id}")
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }
}
