package com.studio.app.ui.screens

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studio.app.data.MotionXCatalog
import com.studio.app.data.local.AppThemeMode
import com.studio.app.data.local.CartesiaDefaults
import com.studio.app.data.local.StudioSettings
import com.studio.app.engine.MotionXRenderer
import com.studio.app.model.ArtLook
import com.studio.app.model.AspectRatio
import com.studio.app.model.CartesiaVoiceCategory
import com.studio.app.model.CharacterRig
import com.studio.app.model.ProjectDocument
import com.studio.app.model.StockStoryTemplate
import com.studio.app.ui.components.AccentPrimaryButton
import com.studio.app.ui.components.FilmTickRule
import com.studio.app.ui.components.RatioSelectorRow
import com.studio.app.ui.components.StudioCard
import com.studio.app.ui.components.StudioHeroBanner
import com.studio.app.ui.components.StudioSlider
import com.studio.app.ui.theme.JetBrainsMonoFamily
import com.studio.app.ui.theme.MotionXTheme
import com.studio.app.ui.theme.StudioSpace
import com.studio.app.viewmodel.StudioRoute

@Composable
fun HomeDashboardScreen(
    savedProjects: List<ProjectDocument>,
    customCharacters: List<CharacterRig> = emptyList(),
    onNavigate: (StudioRoute) -> Unit,
    onLoadTemplate: (StockStoryTemplate) -> Unit,
    onOpenSavedProject: (ProjectDocument) -> Unit,
    onOpenAllVideos: () -> Unit = { onNavigate(StudioRoute.PROJECTS) },
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(top = StudioSpace.sm, bottom = StudioSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.lg)
    ) {
        // 1. Live Studio Banner + Single Large Primary Action
        item(key = "hero_and_cta") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
            ) {
                StudioHeroBanner(
                    onClick = { onNavigate(StudioRoute.STORY_QUICK) }
                )

                Button(
                    onClick = { onNavigate(StudioRoute.STORY_QUICK) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .testTag("home_primary_cta"),
                    shape = MaterialTheme.shapes.large,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddCircle,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(StudioSpace.xs))
                    Text(
                        text = "নতুন ভিডিও বানান",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Ready Templates with Real 2D Scene Thumbnails
        item(key = "templates_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Ready Templates", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Tap any story to open & customize",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    TemplateThumbnailCard(
                        template = tpl,
                        customCharacters = customCharacters,
                        onClick = { onLoadTemplate(tpl) }
                    )
                }
            }
        }

        // 3. Recent Videos
        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Videos", style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = onOpenAllVideos,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("See All (${savedProjects.size})")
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
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "No videos yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tap \"নতুন ভিডিও বানান\" above or pick a ready template to get started.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = savedProjects.take(5),
                key = { it.id }
            ) { proj ->
                RecentVideoCard(
                    project = proj,
                    customCharacters = customCharacters,
                    onClick = { onOpenSavedProject(proj) }
                )
            }
        }

        // 4. Subtle Footer Credit
        item(key = "footer_credit") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onNavigate(StudioRoute.DEVELOPER) }
                    .padding(vertical = StudioSpace.xs),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "2D Studio  ·  Developer: Tofazzal Hossain",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TemplateThumbnailCard(
    template: StockStoryTemplate,
    customCharacters: List<CharacterRig>,
    onClick: () -> Unit
) {
    val thumb = rememberSceneThumbnail(
        cacheKey = "tpl_${template.id}",
        project = remember(template) {
            val isBanglaRural = template.id == "bangla_rural_story"
            ProjectDocument(
                id = "thumb_${template.id}",
                title = template.title,
                aspectRatio = if (isBanglaRural) AspectRatio.RATIO_16_9 else template.aspectRatio,
                artLook = if (isBanglaRural) ArtLook.BANGLA_FOLK else ArtLook.DEPTH,
                subtitleEnabled = false,
                cartoonScenes = template.scenes
            )
        },
        customCharacters = customCharacters,
        widthPx = 320,
        heightPx = 200
    )

    Surface(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
            .testTag("template_card_${template.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = "${template.title} preview thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(StudioSpace.xs)
                ) {
                    Text(
                        text = "${template.scenes.size} scenes · ${template.aspectRatio.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = template.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentVideoCard(
    project: ProjectDocument,
    customCharacters: List<CharacterRig>,
    onClick: () -> Unit
) {
    val thumb = rememberSceneThumbnail(
        cacheKey = "proj_${project.id}_${project.cartoonScenes.firstOrNull()?.bgId}_${project.aspectRatio.name}",
        project = project.copy(subtitleEnabled = false),
        customCharacters = customCharacters,
        widthPx = 180,
        heightPx = 120
    )

    StudioCard(
        onClick = onClick,
        modifier = Modifier.testTag("recent_video_${project.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
        ) {
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(54.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = "${project.title} thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VideoFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.sceneCount} scenes · ${project.aspectRatio.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open video",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun rememberSceneThumbnail(
    cacheKey: String,
    project: ProjectDocument,
    customCharacters: List<CharacterRig>,
    widthPx: Int,
    heightPx: Int
): ImageBitmap? {
    return remember(cacheKey) {
        if (project.cartoonScenes.isEmpty()) return@remember null
        runCatching {
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            MotionXRenderer.drawFrame(
                canvas = canvas,
                width = widthPx,
                height = heightPx,
                project = project,
                timeSec = 0.8f,
                customCharacters = customCharacters,
                audioAmplitude = -1f,
                debugRig = false
            )
            bmp.asImageBitmap()
        }.getOrNull()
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
        Triple("Or Build From JSON", "Paste 2D Story, Master, or Minimal JSON directly into the parser.", StudioRoute.JSON_VIDEO),
        Triple("Generate Voiceover Script", "Get pure spoken lines with zero extra text, or emotion-paced slower cues.", StudioRoute.VOICEOVER_SCRIPT),
        Triple("Add Voice & Auto SFX", "Record mic, import audio, or generate AI speech. Built-in SFX attach automatically to every scene.", StudioRoute.PREVIEW),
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
    debugRigOverlay: Boolean = false,
    onToggleDebugRigOverlay: () -> Unit = {},
    onNavigate: (StudioRoute) -> Unit = {},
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
    var advancedExpanded by remember { mutableStateOf(false) }

    val advancedTools = remember {
        listOf(
            Triple("JSON to Video", Icons.Outlined.DataObject, StudioRoute.JSON_VIDEO),
            Triple("2D Story Builder", Icons.Outlined.Movie, StudioRoute.CREATE_2D),
            Triple("AI Prompt Builder", Icons.Outlined.AutoAwesome, StudioRoute.AI_FORM),
            Triple("Audio to Video", Icons.Outlined.GraphicEq, StudioRoute.AUDIO_TO_VIDEO),
            Triple("Voiceover Script", Icons.Outlined.RecordVoiceOver, StudioRoute.VOICEOVER_SCRIPT),
            Triple("Genre & Twist Studio", Icons.Outlined.Psychology, StudioRoute.CATEGORY_STUDIO),
            Triple("Character Designer", Icons.Outlined.Face, StudioRoute.CHARACTER_DESIGNER),
            Triple("Stock Library", Icons.Outlined.CollectionsBookmark, StudioRoute.STOCK_LIBRARY),
            Triple("All Features", Icons.Outlined.GridView, StudioRoute.ALL_FEATURES),
            Triple("Step-by-Step Guide", Icons.AutoMirrored.Outlined.MenuBook, StudioRoute.GUIDE),
            Triple("Developer & About", Icons.Outlined.Person, StudioRoute.DEVELOPER)
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = StudioSpace.md),
        contentPadding = PaddingValues(top = StudioSpace.sm, bottom = StudioSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
    ) {
        item(key = "appearance") {
            StudioCard {
                Text("Appearance & Defaults", style = MaterialTheme.typography.titleMedium)
                val themeHint = when (settings.themeMode) {
                    AppThemeMode.SYSTEM -> "Following device theme (${if (effectiveDark) "Dark" else "Light"})"
                    AppThemeMode.LIGHT -> "Always use light theme"
                    AppThemeMode.DARK -> "Always use dark theme"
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
                    title = "Show Subtitles by Default",
                    subtitle = "Display captions in preview and saved videos",
                    checked = settings.defaultSubtitles,
                    onCheckedChange = onSetDefaultSubtitles
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitchRow(
                    title = "Enable Voiceover by Default",
                    subtitle = "Speak lines automatically with natural pacing",
                    checked = settings.defaultVoiceover,
                    onCheckedChange = onSetDefaultVoiceover
                )
            }
        }

        item(key = "pace") {
            StudioCard {
                Text("Default Voice Speed", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Speed: ${String.format("%.2fx", settings.defaultVoiceoverSpeed)}  ·  Lower is slower and calmer",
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
                Text("Default Video Size", style = MaterialTheme.typography.titleMedium)
                RatioSelectorRow(selected = settings.defaultRatio, onSelect = onSetDefaultRatio)
            }
        }

        item(key = "cartesia_simple") {
            CartesiaSimpleCard(
                settings = settings,
                isBusy = isCartesiaBusy,
                onSetEnabled = onSetCartesiaEnabled,
                onSetApiKey = onSetCartesiaApiKey,
                onAutoFetchVoices = onAutoFetchCartesiaVoices,
                onOpenUrl = onOpenUrl
            )
        }

        item(key = "advanced_section") {
            StudioCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { advancedExpanded = !advancedExpanded }
                        .testTag("settings_advanced_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Advanced", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "More tools, voice IDs & developer options",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (advancedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (advancedExpanded) "Collapse advanced settings" else "Expand advanced settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = advancedExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier.padding(top = StudioSpace.sm),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.md)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // More Studio Tools (all existing routes preserved)
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(
                                text = "MORE TOOLS",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = StudioSpace.xs)
                            )
                            advancedTools.forEachIndexed { idx, (label, icon, route) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                        .clickable { onNavigate(route) }
                                        .testTag("settings_adv_${route.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (idx < advancedTools.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // Rig Debug Overlay
                        Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)) {
                            Text(
                                text = "ANIMATION DEBUG",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            SettingSwitchRow(
                                title = "Rig Debug Overlay",
                                subtitle = "Show skeletal bones, joints, IK targets & ground line in preview",
                                checked = debugRigOverlay,
                                onCheckedChange = { onToggleDebugRigOverlay() },
                                switchTestTag = "settings_rig_debug_switch"
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // Technical Cartesia Settings (Endpoint, Model, API Version, Voice IDs)
                        CartesiaAdvancedFields(
                            settings = settings,
                            isBusy = isCartesiaBusy,
                            onSetBaseUrl = onSetCartesiaBaseUrl,
                            onSetModelId = onSetCartesiaModelId,
                            onSetApiVersion = onSetCartesiaApiVersion,
                            onSetVoiceId = onSetCartesiaVoiceId,
                            onPreviewVoice = onPreviewCartesiaVoice
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartesiaSimpleCard(
    settings: StudioSettings,
    isBusy: Boolean,
    onSetEnabled: (Boolean) -> Unit,
    onSetApiKey: (String) -> Unit,
    onAutoFetchVoices: () -> Unit,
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
                Text("AI Voices (Cartesia)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Natural character voices for every scene",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (settings.isCartesiaReady) "READY" else "SETUP",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = if (settings.isCartesiaReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingSwitchRow(
            title = "Use AI Character Voices",
            subtitle = "Matches Boy, Girl, Young, Old & Ghost voices automatically",
            checked = settings.cartesiaEnabled,
            onCheckedChange = onSetEnabled
        )

        OutlinedTextField(
            value = settings.cartesiaApiKey,
            onValueChange = onSetApiKey,
            label = { Text("API Key") },
            placeholder = { Text("sk_car_...") },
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
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cartesia_api_key_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAutoFetchVoices,
                enabled = !isBusy && settings.cartesiaApiKey.isNotBlank(),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("cartesia_autofetch_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(StudioSpace.xs))
                Text("Auto-Fetch Voices", maxLines = 1)
            }
            TextButton(
                onClick = { onOpenUrl(CartesiaDefaults.CONSOLE_URL) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Get Key")
            }
        }
    }
}

@Composable
private fun CartesiaAdvancedFields(
    settings: StudioSettings,
    isBusy: Boolean,
    onSetBaseUrl: (String) -> Unit,
    onSetModelId: (String) -> Unit,
    onSetApiVersion: (String) -> Unit,
    onSetVoiceId: (CartesiaVoiceCategory, String) -> Unit,
    onPreviewVoice: (CartesiaVoiceCategory) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
        Text(
            text = "CARTESIA ENGINE & VOICE IDS",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.primary
        )

        OutlinedTextField(
            value = settings.cartesiaBaseUrl,
            onValueChange = onSetBaseUrl,
            label = { Text("Endpoint URL") },
            placeholder = { Text(CartesiaDefaults.ENDPOINT_URL) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cartesia_url_input")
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

        Text("Character Voice IDs", style = MaterialTheme.typography.titleSmall)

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
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cartesia_voice_${cat.id}")
                )
                IconButton(
                    onClick = { onPreviewVoice(cat) },
                    enabled = !isBusy && settings.cartesiaApiKey.isNotBlank(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("cartesia_test_${cat.id}")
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
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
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
                            text = "Architect · 2D Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "2D Studio is built as a fast native Android animation desk so creators can turn stories, structured JSON, and voiceovers into 2D animated cartoon MP4 videos with automatically attached sound effects.",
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
                text = "2D Studio\n© Tofazzal Hossain",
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
