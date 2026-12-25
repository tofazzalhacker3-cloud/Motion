package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.MotionXCatalog
import com.example.data.local.AppThemeMode
import com.example.data.local.CartesiaDefaults
import com.example.data.local.StudioSettings
import com.example.model.AspectRatio
import com.example.model.CartesiaVoiceCategory
import com.example.model.ProjectDocument
import com.example.model.StockStoryTemplate
import com.example.model.VideoMode
import com.example.ui.components.AccentPrimaryButton
import com.example.ui.components.FilmTickRule
import com.example.ui.components.RatioSelectorRow
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSlider
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MotionXTheme
import com.example.ui.theme.StudioSpace
import com.example.viewmodel.StudioRoute

@Composable
fun HomeDashboardScreen(
    savedProjects: List<ProjectDocument>,
    onNavigate: (StudioRoute) -> Unit,
    onLoadTemplate: (StockStoryTemplate) -> Unit,
    onOpenSavedProject: (ProjectDocument) -> Unit,
    modifier: Modifier = Modifier
) {
    val indexTools = remember {
        listOf(
            IndexTool("01", "JSON to Video", "Parse script JSON into timed scenes", Icons.Outlined.DataObject, StudioRoute.JSON_VIDEO),
            IndexTool("02", "Audio to Video", "Align scenes & captions to voice pauses", Icons.Outlined.GraphicEq, StudioRoute.AUDIO_TO_VIDEO),
            IndexTool("03", "Voiceover Script", "Clean spoken lines & slower emotion cues", Icons.Outlined.RecordVoiceOver, StudioRoute.VOICEOVER_SCRIPT),
            IndexTool("04", "AI Prompt Builder", "Generate scene-locked JSON prompts", Icons.Outlined.AutoAwesome, StudioRoute.AI_FORM),
            IndexTool("05", "Genre & Twist", "Story frameworks with plot twists", Icons.Outlined.Psychology, StudioRoute.CATEGORY_STUDIO),
            IndexTool("06", "Character Designer", "Customize outfits, skin & accessories", Icons.Outlined.Face, StudioRoute.CHARACTER_DESIGNER)
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(top = StudioSpace.sm, bottom = StudioSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.lg)
    ) {
        // 1. Editorial Masthead + Signature Film Tick Ruler
        item(key = "masthead") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MOTIONX STUDIO DESK",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "AUTO SFX · ON",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FilmTickRule(markerFraction = 0.28f)
            }
        }

        // 2. Zero-Lag Live Animated Dual-Monitor Hero Banner + Single Primary CTA
        item(key = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)
            ) {
                com.example.ui.components.StudioHeroBanner(
                    onClick = { onNavigate(StudioRoute.STORY_QUICK) }
                )

                // Single primary action per screen
                AccentPrimaryButton(
                    text = "New Story to Video",
                    icon = Icons.Filled.AutoFixHigh,
                    onClick = { onNavigate(StudioRoute.STORY_QUICK) },
                    testTag = "home_primary_cta"
                )
            }
        }

        // 3. Asymmetric Core Mode Spotlight (2 primary engines)
        item(key = "engines") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                Text(
                    text = "Core Engines",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                ) {
                    EngineSpotlightCard(
                        tag = "MODE A",
                        title = "2D Cartoon",
                        subtitle = "Rigged cast, rain, birds & foley",
                        icon = Icons.Outlined.Movie,
                        onClick = { onNavigate(StudioRoute.CREATE_2D) },
                        testTag = "tile_create_2d",
                        modifier = Modifier.weight(1f)
                    )
                    EngineSpotlightCard(
                        tag = "MODE B",
                        title = "Kinetic Motion",
                        subtitle = "Typography, synced CC & UI hits",
                        icon = Icons.Outlined.TextFields,
                        onClick = { onNavigate(StudioRoute.TEXT_MOTION) },
                        testTag = "tile_text_motion",
                        modifier = Modifier.weight(1f)
                    )
                }
                EngineSpotlightCard(
                    tag = "MODE C · NEW",
                    title = "3D Animation Studio",
                    subtitle = "JSON-to-3D · Shadows, walk, run, face & Cartesia voices",
                    icon = Icons.Outlined.ViewInAr,
                    onClick = { onNavigate(StudioRoute.CREATE_3D) },
                    testTag = "tile_create_3d",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Hairline Creation Index (varied rhythm instead of identical 8-tile card grid)
        item(key = "creation_index") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Studio Tools",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = { onNavigate(StudioRoute.ALL_FEATURES) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("All Features")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                indexTools.forEachIndexed { idx, tool ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable { onNavigate(tool.route) }
                            .padding(vertical = StudioSpace.sm)
                            .testTag("tile_${tool.route.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                    ) {
                        Text(
                            text = tool.number,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tool.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tool.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (idx < indexTools.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        // 5. Quick Shortcut Strip
        item(key = "shortcuts") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
            ) {
                OutlinedButton(
                    onClick = { onNavigate(StudioRoute.PREVIEW) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stage Preview")
                }
                OutlinedButton(
                    onClick = { onNavigate(StudioRoute.STOCK_LIBRARY) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stock Library")
                }
                OutlinedButton(
                    onClick = { onNavigate(StudioRoute.GUIDE) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guide")
                }
            }
        }

        // 6. Ready Story Templates Rail (stable keys)
        item(key = "templates_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ready Templates", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = { onNavigate(StudioRoute.STOCK_LIBRARY) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("See All")
                }
            }
        }

        item(key = "templates_rail") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                items(
                    items = MotionXCatalog.stockTemplates,
                    key = { it.id }
                ) { tpl ->
                    Surface(
                        modifier = Modifier
                            .width(236.dp)
                            .clickable { onLoadTemplate(tpl) }
                            .testTag("template_card_${tpl.id}"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(StudioSpace.md),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when (tpl.mode) {
                                        VideoMode.CARTOON_2D -> "2D CARTOON"
                                        VideoMode.ANIMATION_3D -> "3D ANIMATION"
                                        VideoMode.TEXT_MOTION -> "TEXT MOTION"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = tpl.aspectRatio.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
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

        // 7. Recent Saved Projects (stable keys + clean empty state)
        item(key = "recent_header") {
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
            item(key = "recent_empty") {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                    ) {
                        Icon(
                            Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "No saved projects yet. Open a template above or start a new story to save it on your device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = savedProjects.take(4),
                key = { it.id }
            ) { proj ->
                StudioCard(onClick = { onOpenSavedProject(proj) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${proj.mode.title} · ${proj.sceneCount} scenes · ${proj.aspectRatio.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open project",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 8. Footer About / Developer Credit
        item(key = "footer_credit") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(StudioRoute.DEVELOPER) }
                    .padding(vertical = StudioSpace.xs)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(StudioSpace.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MotionX Studio",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Developer: Tofazzal Hossain",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "About developer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class IndexTool(
    val number: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: StudioRoute
)

@Composable
private fun EngineSpotlightCard(
    tag: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 128.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(StudioSpace.md),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(StudioSpace.xs))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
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
            Triple("Story to Video", Icons.Outlined.AutoFixHigh, StudioRoute.STORY_QUICK),
            Triple("2D Story Builder", Icons.Outlined.Movie, StudioRoute.CREATE_2D),
            Triple("3D Animation Studio", Icons.Outlined.ViewInAr, StudioRoute.CREATE_3D),
            Triple("Kinetic Text Motion", Icons.Outlined.TextFields, StudioRoute.TEXT_MOTION),
            Triple("JSON to Video", Icons.Outlined.DataObject, StudioRoute.JSON_VIDEO),
            Triple("Audio to Video", Icons.Outlined.GraphicEq, StudioRoute.AUDIO_TO_VIDEO),
            Triple("AI Prompt Builder", Icons.Outlined.AutoAwesome, StudioRoute.AI_FORM),
            Triple("Genre & Twist Engine", Icons.Outlined.Psychology, StudioRoute.CATEGORY_STUDIO)
        ),
        "Voice & Auto SFX (No Music)" to listOf(
            Triple("Voiceover Script", Icons.Outlined.RecordVoiceOver, StudioRoute.VOICEOVER_SCRIPT),
            Triple("Emotion & Slower Voice Preview", Icons.Outlined.SlowMotionVideo, StudioRoute.VOICEOVER_SCRIPT),
            Triple("Stage Audio & Built-In SFX", Icons.Outlined.Mic, StudioRoute.PREVIEW)
        ),
        "Design & Library" to listOf(
            Triple("Character Designer", Icons.Outlined.Face, StudioRoute.CHARACTER_DESIGNER),
            Triple("Stock Library", Icons.Outlined.CollectionsBookmark, StudioRoute.STOCK_LIBRARY),
            Triple("My Saved Projects", Icons.Outlined.FolderOpen, StudioRoute.PROJECTS),
            Triple("Stage Preview & MP4 Export", Icons.Outlined.VideoFile, StudioRoute.PREVIEW)
        ),
        "App & About" to listOf(
            Triple("Step-by-Step Guide", Icons.AutoMirrored.Filled.MenuBook, StudioRoute.GUIDE),
            Triple("Studio Settings", Icons.Outlined.Settings, StudioRoute.SETTINGS),
            Triple("Developer: Tofazzal Hossain", Icons.Outlined.Person, StudioRoute.DEVELOPER)
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(vertical = StudioSpace.sm),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
    ) {
        groups.forEachIndexed { gIdx, (groupTitle, rows) ->
            item(key = "group_$gIdx") {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                    Text(
                        text = groupTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    rows.forEachIndexed { idx, (label, icon, route) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable { onNavigate(route) }
                                .padding(vertical = StudioSpace.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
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
        Triple("Write a Story or Topic", "Enter any topic or full dialogue script using 'Name: Line' and '[place]' tags.", StudioRoute.STORY_QUICK),
        Triple("Or Build From JSON", "Paste Minimal, Actor, Master, or Text Motion JSON directly into the parser.", StudioRoute.JSON_VIDEO),
        Triple("Generate Voiceover Script", "Get pure spoken lines with zero extra text, or emotion-paced slower cues.", StudioRoute.VOICEOVER_SCRIPT),
        Triple("Add Voice & Auto SFX", "Record mic, import audio, or synthesize speech. Built-in SFX attach automatically to every scene.", StudioRoute.PREVIEW),
        Triple("Preview & Adjust Scenes", "Fine-tune emotions, camera shots, subtitles, aspect ratio, and scene timing.", StudioRoute.PREVIEW),
        Triple("Export MP4 Video", "Render native H.264 + AAC MP4 with mixed voiceover and SFX, plus PNG, SRT, and JSON.", StudioRoute.PREVIEW)
    )
    var currentStep by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(StudioSpace.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
    ) {
        StudioCard {
            Text(
                text = "STEP ${String.format("%02d", currentStep + 1)} / ${String.format("%02d", steps.size)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(steps[currentStep].first, style = MaterialTheme.typography.headlineSmall)
            Text(
                steps[currentStep].second,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
            ) {
                OutlinedButton(
                    onClick = { if (currentStep > 0) currentStep-- },
                    enabled = currentStep > 0,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Previous")
                }
                Button(
                    onClick = { if (currentStep < steps.lastIndex) currentStep++ else onNavigate(steps[currentStep].third) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (currentStep < steps.lastIndex) "Next Step" else "Open Studio")
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            itemsIndexed(
                items = steps,
                key = { idx, item -> "${idx}_${item.first}" }
            ) { idx, step ->
                val active = idx == currentStep
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .background(if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                        .clickable { currentStep = idx }
                        .padding(horizontal = StudioSpace.xs, vertical = StudioSpace.xs),
                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format("%02d", idx + 1),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = step.first,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onNavigate(step.third) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Open")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    effectiveDark: Boolean,
    isCartesiaBusy: Boolean = false,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetDefaultSubtitles: (Boolean) -> Unit,
    onSetDefaultVoiceover: (Boolean) -> Unit,
    onSetDefaultRatio: (AspectRatio) -> Unit,
    onSetDefaultVoiceSpeed: (Float) -> Unit,
    onSetCartesiaEnabled: (Boolean) -> Unit = {},
    onSetCartesiaApiKey: (String) -> Unit = {},
    onSetCartesiaBaseUrl: (String) -> Unit = {},
    onSetCartesiaModelId: (String) -> Unit = {},
    onSetCartesiaApiVersion: (String) -> Unit = {},
    onSetCartesiaVoiceId: (CartesiaVoiceCategory, String) -> Unit = { _, _ -> },
    onAutoFetchCartesiaVoices: () -> Unit = {},
    onPreviewCartesiaVoice: (CartesiaVoiceCategory) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(vertical = StudioSpace.sm),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
    ) {
        item(key = "appearance") {
            StudioCard {
                Text("Appearance & Defaults", style = MaterialTheme.typography.titleMedium)
                val themeHint = when (settings.themeMode) {
                    AppThemeMode.SYSTEM -> "Following device theme (${if (effectiveDark) "Dark" else "Light"})"
                    AppThemeMode.LIGHT -> "Always use light paper desk theme"
                    AppThemeMode.DARK -> "Always use dark carbon desk theme"
                }
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                    Text("App Theme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(themeHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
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
                                shape = MaterialTheme.shapes.small,
                                label = { Text(mode.label, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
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
                    subtitle = "Display synced CC captions in preview & MP4 export",
                    checked = settings.defaultSubtitles,
                    onCheckedChange = onSetDefaultSubtitles
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitchRow(
                    title = "Voiceover Enabled by Default",
                    subtitle = "Speak scenes with emotion & slower storytelling pace",
                    checked = settings.defaultVoiceover,
                    onCheckedChange = onSetDefaultVoiceover
                )
            }
        }

        item(key = "pace") {
            StudioCard {
                Text("Default Voiceover Pace", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Speed: ${String.format("%.2fx", settings.defaultVoiceoverSpeed)}  ·  Lower = slower, deeper emotion",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                StudioSlider(
                    value = settings.defaultVoiceoverSpeed,
                    onValueChange = onSetDefaultVoiceSpeed,
                    valueRange = 0.65f..1.20f
                )
            }
        }

        item(key = "ratio") {
            StudioCard {
                Text("Default Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                RatioSelectorRow(selected = settings.defaultRatio, onSelect = onSetDefaultRatio)
            }
        }

        item(key = "cartesia_ai") {
            CartesiaSettingsCard(
                settings = settings,
                isBusy = isCartesiaBusy,
                onSetEnabled = onSetCartesiaEnabled,
                onSetApiKey = onSetCartesiaApiKey,
                onSetBaseUrl = onSetCartesiaBaseUrl,
                onSetModelId = onSetCartesiaModelId,
                onSetApiVersion = onSetCartesiaApiVersion,
                onSetVoiceId = onSetCartesiaVoiceId,
                onAutoFetchVoices = onAutoFetchCartesiaVoices,
                onPreviewVoice = onPreviewCartesiaVoice,
                onOpenUrl = onOpenUrl
            )
        }
    }
}

@Composable
private fun CartesiaSettingsCard(
    settings: StudioSettings,
    isBusy: Boolean,
    onSetEnabled: (Boolean) -> Unit,
    onSetApiKey: (String) -> Unit,
    onSetBaseUrl: (String) -> Unit,
    onSetModelId: (String) -> Unit,
    onSetApiVersion: (String) -> Unit,
    onSetVoiceId: (CartesiaVoiceCategory, String) -> Unit,
    onAutoFetchVoices: () -> Unit,
    onPreviewVoice: (CartesiaVoiceCategory) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var apiKeyVisible by remember { mutableStateOf(false) }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "CARTESIA AI VOICE ENGINE",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Multi-Character AI Voices", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                if (settings.isCartesiaReady) "READY" else "SETUP",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = if (settings.isCartesiaReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingSwitchRow(
            title = "Use Cartesia AI for Voiceover",
            subtitle = "Auto-assigns Boy, Girl, Young, Old & Ghost voices per scene",
            checked = settings.cartesiaEnabled,
            onCheckedChange = onSetEnabled
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Endpoint URL + clickable Cartesia console URL
        OutlinedTextField(
            value = settings.cartesiaBaseUrl,
            onValueChange = onSetBaseUrl,
            label = { Text("Cartesia TTS Endpoint URL") },
            placeholder = { Text(CartesiaDefaults.ENDPOINT_URL) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cartesia_url_input")
        )
        TextButton(
            onClick = { onOpenUrl(CartesiaDefaults.CONSOLE_URL) },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(StudioSpace.xs))
            Text("Open Cartesia Console (play.cartesia.ai)")
        }

        // User-supplied API Key (never hardcoded!)
        OutlinedTextField(
            value = settings.cartesiaApiKey,
            onValueChange = onSetApiKey,
            label = { Text("Your Cartesia API Key (X-API-Key)") },
            placeholder = { Text("Enter your own sk_car_... key") },
            singleLine = true,
            visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                    Icon(
                        imageVector = if (apiKeyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (apiKeyVisible) "Hide API key" else "Show API key"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("cartesia_api_key_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
        ) {
            OutlinedTextField(
                value = settings.cartesiaModelId,
                onValueChange = onSetModelId,
                label = { Text("Model ID") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = settings.cartesiaApiVersion,
                onValueChange = onSetApiVersion,
                label = { Text("API Version") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedButton(
            onClick = onAutoFetchVoices,
            enabled = !isBusy && settings.cartesiaApiKey.isNotBlank(),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cartesia_autofetch_btn")
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(StudioSpace.xs))
            Text("Auto-Fetch & Assign 5 Voices")
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Auto-Attached Character Voice IDs", style = MaterialTheme.typography.titleSmall)

        CartesiaVoiceCategory.entries.forEach { cat ->
            val currentVal = when (cat) {
                CartesiaVoiceCategory.BOY -> settings.cartesiaVoiceBoy
                CartesiaVoiceCategory.GIRL -> settings.cartesiaVoiceGirl
                CartesiaVoiceCategory.YOUNG -> settings.cartesiaVoiceYoung
                CartesiaVoiceCategory.OLD -> settings.cartesiaVoiceOld
                CartesiaVoiceCategory.GHOST -> settings.cartesiaVoiceGhost
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = currentVal,
                    onValueChange = { onSetVoiceId(cat, it) },
                    label = { Text("${cat.label} — ${cat.hint}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("cartesia_voice_${cat.id}")
                )
                IconButton(
                    onClick = { onPreviewVoice(cat) },
                    enabled = !isBusy && settings.cartesiaApiKey.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("cartesia_test_${cat.id}")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Test ${cat.label} voice")
                }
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
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = StudioSpace.sm)) {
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
    val specs = listOf(
        "UI Stack" to "Kotlin · Jetpack Compose · Material 3",
        "Video Engine" to "Native Hardware Canvas · H.264 MP4",
        "Audio Engine" to "Emotion TTS · Mic · Built-In Procedural SFX",
        "Persistence" to "Offline-first Room & DataStore"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(vertical = StudioSpace.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.lg)
    ) {
        item(key = "dev_header") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                FilmTickRule(markerFraction = 0.5f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TH",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ABOUT THE CREATOR",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Developer: Tofazzal Hossain",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Architect · MotionX Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "MotionX Studio is built as a fast native Android editing desk so creators can turn stories, structured JSON, and voiceovers into 2D animated and kinetic motion MP4 videos with automatically attached sound effects.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "dev_specs") {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                specs.forEachIndexed { idx, (label, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = StudioSpace.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (idx < specs.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        item(key = "dev_cta") {
            AccentPrimaryButton(
                text = "Open Studio Walkthrough",
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                onClick = onOpenGuide,
                testTag = "dev_guide_button"
            )
        }

        item(key = "dev_footer") {
            Text(
                text = "MotionX Studio\n© Tofazzal Hossain",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Home Light", showBackground = true)
@Preview(name = "Home Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun HomeDashboardPreview() {
    MotionXTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeDashboardScreen(
                savedProjects = emptyList(),
                onNavigate = {},
                onLoadTemplate = {},
                onOpenSavedProject = {}
            )
        }
    }
}

@Preview(name = "Developer Light", showBackground = true)
@Preview(name = "Developer Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun DeveloperScreenPreview() {
    MotionXTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            DeveloperScreen(onOpenGuide = {})
        }
    }
}
