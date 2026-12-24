package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MotionXCatalog
import com.example.engine.StoryAndJsonEngine
import com.example.model.*
import com.example.ui.components.AccentPrimaryButton
import com.example.ui.components.MotionXCanvasStage
import com.example.ui.components.RatioSelectorRow
import com.example.ui.components.StudioCard
import com.example.viewmodel.MotionXViewModel
import java.util.UUID

@Composable
fun CategoryTwistScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    var selectedGenre by remember { mutableStateOf(StoryGenre.AUTO) }
    var topic by remember { mutableStateOf("") }
    var addTwist by remember { mutableStateOf(true) }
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
                Text("Genre & Twist Story Engine", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Choose Auto Detect or a specific genre and enable Twist Mode to generate multi-scene English or Bangla 2D stories with emotional turns.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Story Premise or Title (English / Bangla)") },
                    placeholder = { Text("e.g. The Lost Ledger") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Story Genre", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoryGenre.entries.forEach { genre ->
                        FilterChip(
                            selected = selectedGenre == genre,
                            onClick = { selectedGenre = genre },
                            label = { Text(genre.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Surprise Twist Ending", style = MaterialTheme.typography.titleSmall)
                        Text("Adds an unexpected plot reveal in the final act", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = addTwist, onCheckedChange = { addTwist = it })
                }

                RatioSelectorRow(selected = ratio, onSelect = { ratio = it })

                AccentPrimaryButton(
                    text = "Generate Genre Story & Play",
                    icon = Icons.Filled.Psychology,
                    onClick = {
                        val title = topic.trim().ifBlank { "${selectedGenre.label} Tale" }
                        val script = StoryAndJsonEngine.generateGenreStoryScript(title, selectedGenre, addTwist)
                        vm.createDetailed2DVideo(title, script, ratio, "rafi", "courtyard", CameraMove.AUTO, true, true)
                    },
                    testTag = "genre_generate_button"
                )
            }
        }
    }
}

@Composable
fun CharacterDesignerScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val customChars by vm.customCharacters.collectAsState()

    var name by remember { mutableStateOf("Hero Leo") }
    var role by remember { mutableStateOf("Custom Lead") }
    var isFemale by remember { mutableStateOf(false) }
    var isChild by remember { mutableStateOf(false) }
    var outfitKind by remember { mutableStateOf(OutfitKind.JACKET) }
    var shirtColor by remember { mutableStateOf(Color(0xFF2563EB)) }
    var skinColor by remember { mutableStateOf(Color(0xFFD69A70)) }
    var hairStyle by remember { mutableStateOf(HairStyle.AUTO) }
    var hasGlasses by remember { mutableStateOf(false) }
    var hasCap by remember { mutableStateOf(false) }

    val previewRig = remember(name, role, isFemale, isChild, outfitKind, hairStyle, shirtColor, skinColor, hasGlasses, hasCap) {
        CharacterRig(
            id = "preview_rig",
            name = name.ifBlank { "Character" },
            role = role,
            isFemale = isFemale,
            isChild = isChild,
            outfitKind = outfitKind,
            hairStyle = hairStyle,
            skinColor = skinColor,
            shirtColor = shirtColor,
            hasGlasses = hasGlasses,
            hasCap = hasCap
        )
    }

    val previewDoc = remember(previewRig) {
        ProjectDocument(
            title = "Character Preview",
            mode = VideoMode.CARTOON_2D,
            aspectRatio = AspectRatio.RATIO_16_9,
            subtitleEnabled = false,
            cartoonScenes = listOf(
                CartoonScene(
                    speaker = previewRig.name,
                    text = "Looking sharp!",
                    bgId = "courtyard",
                    actors = listOf(ActorSpec(previewRig.id, previewRig.name, 0.5f, action = CharacterAction.WAVE, emotion = CharacterEmotion.HAPPY))
                )
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MotionXCanvasStage(
                project = previewDoc,
                timeSec = 1.2f,
                customCharacters = listOf(previewRig)
            )
        }

        item {
            StudioCard {
                Text("Customize Character Rig", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Character Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Role Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isFemale,
                        onClick = { isFemale = false },
                        label = { Text("Male Style") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = isFemale,
                        onClick = { isFemale = true },
                        label = { Text("Female Style") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = isChild,
                        onClick = { isChild = !isChild },
                        label = { Text("Child Scale") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                Text("Outfit", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutfitKind.entries.forEach { ok ->
                        FilterChip(
                            selected = outfitKind == ok,
                            onClick = { outfitKind = ok },
                            label = { Text(ok.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Hair Style", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HairStyle.entries.forEach { hs ->
                        FilterChip(
                            selected = hairStyle == hs,
                            onClick = { hairStyle = hs },
                            label = { Text(hs.label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                Text("Outfit Color", style = MaterialTheme.typography.titleSmall)
                val palette = listOf(
                    Color(0xFF2563EB), Color(0xFFE11D48), Color(0xFF059669),
                    Color(0xFFD97706), Color(0xFF7C3AED), Color(0xFF0F172A), Color(0xFFF8FAFC)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { col ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(col)
                                .clickable { shirtColor = col }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Eyeglasses", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = hasGlasses, onCheckedChange = { hasGlasses = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cap / Hat", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = hasCap, onCheckedChange = { hasCap = it })
                }

                AccentPrimaryButton(
                    text = "Save Custom Character",
                    icon = Icons.Filled.Save,
                    onClick = {
                        vm.saveCustomCharacter(
                            previewRig.copy(id = "custom_${UUID.randomUUID().toString().take(6)}")
                        )
                    },
                    testTag = "save_character_button"
                )
            }
        }

        if (customChars.isNotEmpty()) {
            item {
                Text("Saved Custom Cast (${customChars.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(customChars) { ch ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleSmall)
                            Text("${ch.role} • ${ch.outfitKind.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.deleteCustomCharacter(ch.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete character")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StockLibraryScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableIntStateOf(0) }
    val customChars by vm.customCharacters.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Stories (${MotionXCatalog.stockTemplates.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Cast (${MotionXCatalog.characters.size + customChars.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Places (${MotionXCatalog.backgrounds.size})") })
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tab) {
                0 -> {
                    items(MotionXCatalog.stockTemplates) { tpl ->
                        StudioCard(onClick = { vm.loadStockTemplate(tpl) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                                    Text(tpl.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${tpl.genre.label} • ${tpl.aspectRatio.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(Icons.Filled.PlayCircle, contentDescription = "Launch template", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                1 -> {
                    items(customChars + MotionXCatalog.characters) { ch ->
                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(ch.shirtColor)
                                    )
                                    Column {
                                        Text(ch.name, style = MaterialTheme.typography.titleSmall)
                                        Text("${ch.role} • ${ch.outfitKind.label} (id: ${ch.id})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    items(MotionXCatalog.backgrounds) { bg ->
                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(bg.skyTop)
                                )
                                Column {
                                    Text(bg.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${bg.category} • id: ${bg.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyProjectsScreen(
    vm: MotionXViewModel,
    modifier: Modifier = Modifier
) {
    val projects by vm.savedProjects.collectAsState()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AccentPrimaryButton(
                text = "Save Current Active Project",
                icon = Icons.Filled.Save,
                onClick = { vm.saveCurrentProject() },
                testTag = "save_active_project_button"
            )
        }

        if (projects.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No projects saved yet. Tap 'Save Current Active Project' above to store your work locally on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(projects, key = { it.id }) { proj ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.openSavedProject(proj) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${proj.mode.title} • ${proj.sceneCount} scenes • ${String.format("%.1fs", proj.totalDurationSec)} • ${proj.aspectRatio.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { vm.deleteSavedProject(proj.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete project")
                        }
                    }
                }
            }
        }
    }
}
