package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MotionXCatalog
import com.example.data.local.AppThemeMode
import com.example.data.local.StudioSettings
import com.example.model.AspectRatio
import com.example.model.ProjectDocument
import com.example.model.VideoMode
import com.example.ui.components.AccentPrimaryButton
import com.example.ui.components.RatioSelectorRow
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSlider
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioOrange
import com.example.ui.theme.StudioPurple
import com.example.ui.theme.StudioTeal
import com.example.viewmodel.StudioRoute

@Composable
fun HomeDashboardScreen(
    savedProjects: List<ProjectDocument>,
    onNavigate: (StudioRoute) -> Unit,
    onLoadTemplate: (com.example.model.StockStoryTemplate) -> Unit,
    onOpenSavedProject: (ProjectDocument) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(196.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1798045978217),
                    contentDescription = "MotionX Studio cinematic banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), Color(0xEE0B1026))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Turn Any Story, Script, Audio or JSON into MP4 Video",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "Emotion-paced slower voiceover • 24 characters • 24 scenes",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // Primary Creation Tiles (2-column grid)
        item {
            Text(
                text = "Creation Studio",
                style = MaterialTheme.typography.titleLarge
            )
        }

        item {
            val tiles = listOf(
                CreationTile("Story to Video", "1-click topic or script", Icons.Filled.AutoFixHigh, StudioGold, StudioRoute.STORY_QUICK),
                CreationTile("Kinetic Text Motion", "8 pro motion styles", Icons.Filled.TextFields, StudioPurple, StudioRoute.TEXT_MOTION),
                CreationTile("JSON to Video", "Parse JSON into scenes", Icons.Filled.DataObject, StudioTeal, StudioRoute.JSON_VIDEO),
                CreationTile("Audio to Video", "Voice pitch & lip-sync", Icons.Filled.GraphicEq, StudioOrange, StudioRoute.AUDIO_TO_VIDEO),
                CreationTile("Voiceover Script", "Clean + slower emotion", Icons.Filled.RecordVoiceOver, Color(0xFF38BDF8), StudioRoute.VOICEOVER_SCRIPT),
                CreationTile("2D Story Builder", "Full cast & camera", Icons.Filled.Movie, Color(0xFFE91E8C), StudioRoute.CREATE_2D),
                CreationTile("AI Prompt Form", "Copy schema for AI", Icons.Filled.SmartToy, Color(0xFF818CF8), StudioRoute.AI_FORM),
                CreationTile("Genre & Twist", "Story packs + twists", Icons.Filled.Psychology, Color(0xFF34D399), StudioRoute.CATEGORY_STUDIO)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiles.forEach { tile ->
                            DashboardTileCard(
                                tile = tile,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(tile.route) }
                            )
                        }
                    }
                }
            }
        }

        // Quick Studio Shortcut Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onNavigate(StudioRoute.CHARACTER_DESIGNER) },
                    label = { Text("Design Character") },
                    leadingIcon = { Icon(Icons.Outlined.Face, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
                AssistChip(
                    onClick = { onNavigate(StudioRoute.STOCK_LIBRARY) },
                    label = { Text("Stock Library") },
                    leadingIcon = { Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
                AssistChip(
                    onClick = { onNavigate(StudioRoute.PREVIEW) },
                    label = { Text("Open Stage Preview") },
                    leadingIcon = { Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
                AssistChip(
                    onClick = { onNavigate(StudioRoute.ALL_FEATURES) },
                    label = { Text("All Features") },
                    leadingIcon = { Icon(Icons.Outlined.Apps, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        // Featured Ready Templates
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ready Story Templates", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = { onNavigate(StudioRoute.STOCK_LIBRARY) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("See All")
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(MotionXCatalog.stockTemplates) { tpl ->
                    Surface(
                        modifier = Modifier
                            .width(232.dp)
                            .clickable { onLoadTemplate(tpl) }
                            .testTag("template_card_${tpl.id}"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (tpl.mode == VideoMode.CARTOON_2D) "2D Cartoon" else "Text Motion",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioGold
                                )
                                Text(
                                    text = tpl.aspectRatio.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tpl.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Saved Projects
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Projects", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = { onNavigate(StudioRoute.PROJECTS) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Manage (${savedProjects.size})")
                }
            }
        }

        if (savedProjects.isEmpty()) {
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "No saved projects yet. Tap any template or create a story and save it locally.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(savedProjects.take(4)) { proj ->
                StudioCard(onClick = { onOpenSavedProject(proj) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${proj.mode.title} • ${proj.sceneCount} scenes • ${proj.aspectRatio.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open project")
                    }
                }
            }
        }

        // Footer Developer Credit
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(StudioRoute.DEVELOPER) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("MotionX Studio", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Developed by Tofazzal Hossain",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(Icons.Outlined.Info, contentDescription = "Developer info")
                }
            }
        }
    }
}

private data class CreationTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val route: StudioRoute
)

@Composable
private fun DashboardTileCard(
    tile: CreationTile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clickable(onClick = onClick)
            .testTag("tile_${tile.route.name.lowercase()}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tile.accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(tile.icon, contentDescription = null, tint = tile.accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AllFeaturesScreen(
    onNavigate: (StudioRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = listOf(
        "Create Video" to listOf(
            Triple("Story to Video (1-Click)", Icons.Filled.AutoFixHigh, StudioRoute.STORY_QUICK),
            Triple("2D Story Builder", Icons.Filled.Movie, StudioRoute.CREATE_2D),
            Triple("Kinetic Text Motion", Icons.Filled.TextFields, StudioRoute.TEXT_MOTION),
            Triple("JSON to Video", Icons.Filled.DataObject, StudioRoute.JSON_VIDEO),
            Triple("Audio to Video", Icons.Filled.GraphicEq, StudioRoute.AUDIO_TO_VIDEO),
            Triple("AI Prompt Form", Icons.Filled.SmartToy, StudioRoute.AI_FORM),
            Triple("Genre & Twist Engine", Icons.Filled.Psychology, StudioRoute.CATEGORY_STUDIO)
        ),
        "Voice & Audio System (No Music)" to listOf(
            Triple("Voiceover Script (No Extra Text)", Icons.Filled.RecordVoiceOver, StudioRoute.VOICEOVER_SCRIPT),
            Triple("Emotion & Slower Voice Preview", Icons.Filled.SlowMotionVideo, StudioRoute.VOICEOVER_SCRIPT),
            Triple("Audio Studio & Recorder", Icons.Filled.Mic, StudioRoute.PREVIEW)
        ),
        "Design & Library" to listOf(
            Triple("Character Designer", Icons.Filled.Face, StudioRoute.CHARACTER_DESIGNER),
            Triple("Stock Library", Icons.Filled.CollectionsBookmark, StudioRoute.STOCK_LIBRARY),
            Triple("My Saved Projects", Icons.Filled.FolderOpen, StudioRoute.PROJECTS),
            Triple("Stage Preview & MP4 Export", Icons.Filled.VideoFile, StudioRoute.PREVIEW)
        ),
        "App & Developer" to listOf(
            Triple("Step-by-Step Guide", Icons.Filled.MenuBook, StudioRoute.GUIDE),
            Triple("Studio Settings", Icons.Filled.Settings, StudioRoute.SETTINGS),
            Triple("Developer: Tofazzal Hossain", Icons.Filled.Person, StudioRoute.DEVELOPER)
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        groups.forEach { (groupTitle, rows) ->
            item {
                Text(groupTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            item {
                StudioCard {
                    rows.forEachIndexed { idx, (label, icon, route) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onNavigate(route) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        if (idx < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun GuideScreen(
    onNavigate: (StudioRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        Triple("1. Write a Story or Topic", "Enter any topic or full dialogue script using 'Name: Line' and '[place]' tags.", StudioRoute.STORY_QUICK),
        Triple("2. Or Build From JSON", "Paste Minimal, Actor, Master, or Text Motion JSON directly into the JSON-to-Video parser.", StudioRoute.JSON_VIDEO),
        Triple("3. Generate Voiceover Script", "Get a pure Voiceover Script with zero extra text, or Emotion + Slower paced cues.", StudioRoute.VOICEOVER_SCRIPT),
        Triple("4. Add Voice & Audio", "Record your mic, import MP3/WAV/M4A, or synthesize slower emotional voiceover audio.", StudioRoute.PREVIEW),
        Triple("5. Preview & Edit Scenes", "Adjust character emotions, camera shots, subtitles, aspect ratio, and scene timing.", StudioRoute.PREVIEW),
        Triple("6. Export MP4 Video", "Render native H.264 + AAC MP4 video, PNG thumbnail, SRT subtitles, or project JSON.", StudioRoute.PREVIEW)
    )
    var currentStep by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StudioCard {
            Text(
                "Step ${currentStep + 1} of ${steps.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(steps[currentStep].first, style = MaterialTheme.typography.headlineSmall)
            Text(steps[currentStep].second, style = MaterialTheme.typography.bodyLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { if (currentStep > 0) currentStep-- },
                    enabled = currentStep > 0,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Previous")
                }
                Button(
                    onClick = { if (currentStep < steps.lastIndex) currentStep++ else onNavigate(steps[currentStep].third) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (currentStep < steps.lastIndex) "Next Step" else "Try Now")
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(steps.indices.toList()) { idx ->
                val active = idx == currentStep
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentStep = idx },
                    shape = MaterialTheme.shapes.medium,
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(steps[idx].first, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onNavigate(steps[idx].third) }) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    effectiveDark: Boolean,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetDefaultSubtitles: (Boolean) -> Unit,
    onSetDefaultVoiceover: (Boolean) -> Unit,
    onSetDefaultRatio: (AspectRatio) -> Unit,
    onSetDefaultVoiceSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard {
                Text("Appearance & Defaults", style = MaterialTheme.typography.titleMedium)
                val themeHint = when (settings.themeMode) {
                    AppThemeMode.SYSTEM -> "Auto-detected from device (${if (effectiveDark) "Dark" else "Light"})"
                    AppThemeMode.LIGHT -> "Always use Daylight light theme"
                    AppThemeMode.DARK -> "Always use Midnight dark theme"
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Theme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(themeHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            val icon = when (mode) {
                                AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                                AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                                AppThemeMode.DARK -> Icons.Outlined.DarkMode
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("theme_mode_${mode.id}")
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitchRow(
                    title = "Subtitles Enabled by Default",
                    subtitle = "Display synced captions in preview & MP4 export",
                    checked = settings.defaultSubtitles,
                    onCheckedChange = onSetDefaultSubtitles
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitchRow(
                    title = "Voiceover Enabled by Default",
                    subtitle = "Speak scenes with emotion & slower pacing",
                    checked = settings.defaultVoiceover,
                    onCheckedChange = onSetDefaultVoiceover
                )
            }
        }

        item {
            StudioCard {
                Text("Default Voiceover Pace (Slower Storytelling)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Speed: ${String.format("%.2fx", settings.defaultVoiceoverSpeed)} (Lower = slower, deeper emotion)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                StudioSlider(
                    value = settings.defaultVoiceoverSpeed,
                    onValueChange = onSetDefaultVoiceSpeed,
                    valueRange = 0.65f..1.20f
                )
            }
        }

        item {
            StudioCard {
                Text("Default Video Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                RatioSelectorRow(selected = settings.defaultRatio, onSelect = onSetDefaultRatio)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun DeveloperScreen(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            StudioCard {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(StudioGold, StudioOrange, StudioPurple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TH",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text("Tofazzal Hossain", style = MaterialTheme.typography.headlineMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = "Lead Developer & Architect • MotionX Studio",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "Built MotionX Studio as a fast, zero-lag native Kotlin & Jetpack Compose animation suite so anyone can transform stories, JSON scripts, and emotion-paced voiceovers into polished 2D cartoon and kinetic motion MP4 videos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard("24+", "Rigged Characters", Modifier.weight(1f))
                StatChipCard("24+", "2D Backgrounds", Modifier.weight(1f))
                StatChipCard("8", "Motion Styles", Modifier.weight(1f))
            }
        }

        item {
            StudioCard {
                Text("Native Android Architecture", style = MaterialTheme.typography.titleMedium)
                Text("• 100% Native Kotlin + Jetpack Compose + Hardware Canvas", style = MaterialTheme.typography.bodyMedium)
                Text("• Native H.264 MP4 + AAC Voiceover MediaCodec Exporter", style = MaterialTheme.typography.bodyMedium)
                Text("• Clean Voiceover Script Engine with Slower Emotion Pacing", style = MaterialTheme.typography.bodyMedium)
                Text("• Offline-first Room & DataStore Persistence", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                AccentPrimaryButton(
                    text = "Open Studio Walkthrough",
                    icon = Icons.Outlined.MenuBook,
                    onClick = onOpenGuide,
                    testTag = "dev_guide_button"
                )
            }
        }

        item {
            Text(
                text = "MotionX Studio • Create • Animate • Inspire\n© Tofazzal Hossain — All Rights Reserved",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun StatChipCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
