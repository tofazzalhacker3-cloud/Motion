package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.StoryAndJsonEngine
import com.example.model.AspectRatio
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioSpace
import com.example.viewmodel.MotionXViewModel
import com.example.viewmodel.StudioRoute

private data class Demo3DCard(
    val title: String,
    val subtitle: String,
    val envTag: String
)

@Composable
fun Studio3DScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val settings by vm.settings.collectAsState()
    var ratio by remember(settings.defaultRatio) { mutableStateOf(settings.defaultRatio) }
    var topic by remember { mutableStateOf("একটি গ্রামের সৎ ছেলের গল্প") }
    var durationMin by remember { mutableStateOf(1.0f) }
    var jsonInput by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf<String?>(null) }

    val demos = remember {
        listOf(
            Demo3DCard("Village Morning", "Houses, tube-well, fence, shaded trees & walk/run", "VILLAGE · PARK"),
            Demo3DCard("City Dream Story", "Buildings, awnings, streetlamps, office counter & wave", "CITY · OFFICE"),
            Demo3DCard("Mosque & Memory", "Emerald dome mosque, night graveyard, bedroom & pray/cry", "MOSQUE · NIGHT")
        )
    }
    val durations = remember { listOf(0.5f to "30s", 1.0f to "1m", 2.0f to "2m", 3.0f to "3m") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(top = StudioSpace.sm, bottom = StudioSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
    ) {
        item(key = "header_3d") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "3D ANIMATION ENGINE",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "SHADOWS · PERSPECTIVE · LIP-SYNC",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilmTickRule(markerFraction = 0.62f)
                Text(
                    text = "Build realistic 3D-shaded stories with walk, run, stand, hand gestures, face blinks, talking lip-sync, and cast ground shadows.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "demos_3d") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                Text("Quick 3D Templates", style = MaterialTheme.typography.titleMedium)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                ) {
                    itemsIndexed(demos, key = { idx, _ -> "demo3d_$idx" }) { idx, d ->
                        Surface(
                            onClick = { vm.load3DDemo(idx, ratio) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .width(236.dp)
                                .defaultMinSize(minHeight = 96.dp)
                                .testTag("demo_3d_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(StudioSpace.sm),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = d.envTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(d.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    d.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "ratio_3d") {
            StudioCard {
                Text("Frame Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })
            }
        }

        item(key = "prompt_3d") {
            StudioCard {
                Text("1. Copy 3D AI Prompt", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("3D story topic (Bangla or English)") },
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("input_3d_topic")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
                ) {
                    durations.forEach { (valMin, lbl) ->
                        FilterChip(
                            selected = durationMin == valMin,
                            onClick = { durationMin = valMin },
                            label = { Text(lbl) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val prompt = StoryAndJsonEngine.build3DAiPrompt(topic, ratio, durationMin)
                        vm.copyToClipboard("MotionX 3D Prompt", prompt, "3D AI JSON prompt copied!")
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("copy_3d_prompt_btn")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(StudioSpace.xs))
                    Text("Copy Markdown 3D JSON Prompt")
                }
            }
        }

        item(key = "json_3d") {
            StudioCard {
                Text("2. Paste JSON to Build 3D Video", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = {
                        jsonInput = it
                        parseError = null
                    },
                    label = { Text("Paste ```json ... ``` 3D script here") },
                    placeholder = { Text("{\"mode\":\"3d\",\"scenes\":[...]}") },
                    minLines = 6,
                    maxLines = 12,
                    isError = parseError != null,
                    supportingText = parseError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth().testTag("input_3d_json")
                )
                AccentPrimaryButton(
                    text = "Build & Preview 3D Video",
                    icon = Icons.Filled.PlayArrow,
                    onClick = {
                        if (jsonInput.isBlank()) {
                            parseError = "Paste 3D JSON first, or tap a Quick 3D Template above."
                        } else {
                            parseError = vm.build3DFromJson(jsonInput, ratio)
                        }
                    },
                    testTag = "build_3d_json_btn"
                )
            }
        }

        item(key = "voice_note_3d") {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Multi-Character AI Voices", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (settings.isCartesiaReady) "Cartesia AI ready · Boy / Girl / Young / Old / Ghost"
                            else "Add your Cartesia API key in Settings for AI voices",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { vm.navigateTo(StudioRoute.SETTINGS) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Configure")
                    }
                }
            }
        }
    }
}
