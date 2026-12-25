package com.example.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.engine.MotionXRenderer
import com.example.engine.SfxTag
import com.example.engine.SoundEffectsEngine
import com.example.model.AspectRatio
import com.example.model.CharacterRig
import com.example.model.ProjectDocument
import com.example.model.VideoMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MotionXTheme
import com.example.ui.theme.StudioSpace
import com.example.viewmodel.StudioRoute
import kotlin.math.roundToInt

/**
 * Formats seconds into crisp SMPTE-style tabular timecode (`00:04.2`).
 */
fun formatTimecode(sec: Float): String {
    val safe = sec.coerceAtLeast(0f)
    val totalTenths = (safe * 10f).roundToInt()
    val tenths = totalTenths % 10
    val totalSec = totalTenths / 10
    val s = totalSec % 60
    val m = totalSec / 60
    return String.format("%02d:%02d.%d", m, s, tenths)
}

/**
 * Signature MotionX element: SMPTE Filmstrip Frame-Tick Ruler.
 * Draws hairline calibration ticks with every 5th tick elongated and a single Signal Vermilion
 * playhead registration mark positioned at `markerFraction`.
 */
@Composable
fun FilmTickRule(
    modifier: Modifier = Modifier,
    markerFraction: Float = 0.22f,
    tickCount: Int = 36
) {
    val tickColor = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val baseY = size.height
        val count = tickCount.coerceAtLeast(10)
        val step = size.width / count
        // Base hairline
        drawLine(
            color = tickColor,
            start = Offset(0f, baseY - 1f),
            end = Offset(size.width, baseY - 1f),
            strokeWidth = 1.dp.toPx()
        )
        for (i in 0..count) {
            val x = i * step
            val isMajor = i % 6 == 0
            val tickH = if (isMajor) 9.dp.toPx() else 4.5.dp.toPx()
            drawLine(
                color = tickColor.copy(alpha = if (isMajor) 0.9f else 0.55f),
                start = Offset(x, baseY - tickH),
                end = Offset(x, baseY - 1f),
                strokeWidth = 1.dp.toPx()
            )
        }
        val mx = (markerFraction.coerceIn(0f, 1f)) * size.width
        drawLine(
            color = accent,
            start = Offset(mx, 0f),
            end = Offset(mx, baseY),
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = accent,
            radius = 2.5.dp.toPx(),
            center = Offset(mx, 2.5.dp.toPx())
        )
    }
}

/**
 * Screening stage wrapped with minimalist camera viewfinder corner brackets `[ ]`
 * and crisp tabular aspect-ratio / live timecode metadata.
 */
@Composable
fun MotionXCanvasStage(
    project: ProjectDocument,
    timeSec: Float,
    customCharacters: List<CharacterRig>,
    modifier: Modifier = Modifier,
    audioAmplitude: Float = -1f
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.xs)
    ) {
        // Minimal viewfinder telemetry strip above frame
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = if (project.mode == VideoMode.TEXT_MOTION) "MOTION STAGE" else "2D STAGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "TC ${formatTimecode(timeSec)}  ·  ${project.aspectRatio.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val bracketColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val ratio = project.aspectRatio.ratioFloat
            val maxW = maxWidth
            val maxH = 312.dp
            val (boxW, boxH) = if (maxW / maxH > ratio) {
                (maxH * ratio) to maxH
            } else {
                maxW to (maxW / ratio).coerceAtMost(maxH)
            }

            Box(
                modifier = Modifier
                    .width(boxW + 12.dp)
                    .height(boxH + 12.dp),
                contentAlignment = Alignment.Center
            ) {
                // Signature viewfinder crop brackets
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val len = 12.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    val w = size.width
                    val h = size.height
                    // Top-left
                    drawLine(bracketColor, Offset(0f, 0f), Offset(len, 0f), stroke)
                    drawLine(bracketColor, Offset(0f, 0f), Offset(0f, len), stroke)
                    // Top-right
                    drawLine(bracketColor, Offset(w, 0f), Offset(w - len, 0f), stroke)
                    drawLine(bracketColor, Offset(w, 0f), Offset(w, len), stroke)
                    // Bottom-left
                    drawLine(bracketColor, Offset(0f, h), Offset(len, h), stroke)
                    drawLine(bracketColor, Offset(0f, h), Offset(0f, h - len), stroke)
                    // Bottom-right
                    drawLine(bracketColor, Offset(w, h), Offset(w - len, h), stroke)
                    drawLine(bracketColor, Offset(w, h), Offset(w, h - len), stroke)
                }

                Surface(
                    modifier = Modifier
                        .width(boxW)
                        .height(boxH),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = Color.Black
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawIntoCanvas { canvas ->
                            MotionXRenderer.drawFrame(
                                canvas = canvas.nativeCanvas,
                                width = size.width.toInt(),
                                height = size.height.toInt(),
                                project = project,
                                timeSec = timeSec,
                                customCharacters = customCharacters,
                                audioAmplitude = audioAmplitude
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact active-scene Sound Effects bar placed right under the timeline in both studios
 * so users immediately see every auto-added SFX (rain, birds, phone call, whoosh, ticks, etc.),
 * tap to preview live, or jump straight to customization.
 */
@Composable
fun AutoSfxStrip(
    project: ProjectDocument,
    selectedIdx: Int,
    onPreview: (SfxTag) -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isMotion = project.mode == VideoMode.TEXT_MOTION
    val activeTags = remember(project, selectedIdx) {
        if (isMotion) {
            val safe = selectedIdx.coerceIn(0, (project.textMotionScenes.size - 1).coerceAtLeast(0))
            project.textMotionScenes.getOrNull(safe)?.let {
                SoundEffectsEngine.effectiveSfxForTextMotionScene(it, project)
            }.orEmpty()
        } else {
            val safe = selectedIdx.coerceIn(0, (project.cartoonScenes.size - 1).coerceAtLeast(0))
            project.cartoonScenes.getOrNull(safe)?.let {
                SoundEffectsEngine.effectiveSfxForCartoonScene(it, project)
            }.orEmpty()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
    ) {
        Text(
            text = if (project.sfxEnabled) "AUTO SFX" else "SFX OFF",
            style = MaterialTheme.typography.labelSmall,
            color = if (project.sfxEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 2.dp)
        )
        if (!project.sfxEnabled) {
            OutlinedButton(
                onClick = onEditClick,
                contentPadding = PaddingValues(horizontal = 12.dp),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Enable SFX", style = MaterialTheme.typography.labelMedium)
            }
        } else {
            activeTags.forEach { tag ->
                Surface(
                    onClick = { onPreview(tag) },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = "Preview ${tag.label}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tag.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            TextButton(
                onClick = onEditClick,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("sfx_strip_edit_button")
            ) {
                Text(
                    text = if (activeTags.isEmpty()) "Add" else "Edit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun RatioSelectorRow(
    selected: AspectRatio,
    onSelect: (AspectRatio) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(StudioSpace.xs)
    ) {
        AspectRatio.entries.forEach { ratio ->
            val isSelected = ratio == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(ratio) },
                shape = MaterialTheme.shapes.small,
                label = {
                    Text(
                        text = "${ratio.label} · ${ratio.subtitle}",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ratio_chip_${ratio.label.replace(':', '_')}")
            )
        }
    }
}

/**
 * Clean Swiss hairline card — flat surface, crisp 1dp border, zero bloated elevation.
 */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )
    Surface(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(StudioSpace.md),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun AccentPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "primary_action_button"
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(StudioSpace.xs))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WaveformVisualizer(
    peaks: List<Float>,
    progressFraction: Float,
    sceneBoundariesFraction: List<Float>,
    modifier: Modifier = Modifier
) {
    val barColorActive = MaterialTheme.colorScheme.primary
    val barColorIdle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
    val markerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        val count = peaks.size.coerceAtLeast(1)
        val slotW = size.width / count
        val barW = (slotW * 0.58f).coerceAtLeast(2f)
        val midY = size.height / 2f

        peaks.forEachIndexed { idx, amp ->
            val frac = idx.toFloat() / count.toFloat()
            val barH = (amp * size.height).coerceAtLeast(3f)
            val color = if (frac <= progressFraction) barColorActive else barColorIdle
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * slotW, midY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
        }

        sceneBoundariesFraction.forEach { bf ->
            val bx = bf.coerceIn(0f, 1f) * size.width
            drawLine(
                color = markerColor,
                start = Offset(bx, 0f),
                end = Offset(bx, size.height),
                strokeWidth = 1.5f
            )
        }

        // Vermilion playhead line
        val px = progressFraction.coerceIn(0f, 1f) * size.width
        drawLine(
            color = barColorActive,
            start = Offset(px, 0f),
            end = Offset(px, size.height),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotionXTopBar(
    route: StudioRoute,
    canGoBack: Boolean,
    darkTheme: Boolean,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenGuide: () -> Unit
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = if (route == StudioRoute.HOME) "MotionX Studio" else route.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (route == StudioRoute.HOME) {
                        Text(
                            text = "2D FILM & MOTION DESK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            navigationIcon = {
                if (canGoBack) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("nav_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                    }
                } else {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.testTag("nav_menu_button")
                    ) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open studio menu")
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Toggle theme"
                    )
                }
                IconButton(
                    onClick = onOpenGuide,
                    modifier = Modifier.testTag("open_guide_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = "Step-by-step guide")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun StudioDrawerContent(
    currentRoute: StudioRoute,
    projectCount: Int,
    onNavigate: (StudioRoute) -> Unit,
    onClose: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerShape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = StudioSpace.md, vertical = StudioSpace.lg),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                modifier = Modifier.padding(bottom = StudioSpace.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MX",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column {
                    Text("MotionX Studio", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Developer: Tofazzal Hossain",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilmTickRule(markerFraction = 0.14f, tickCount = 24)
            Spacer(Modifier.height(StudioSpace.xs))

            val items = listOf(
                Triple(StudioRoute.HOME, Icons.Outlined.Home, "Studio Desk"),
                Triple(StudioRoute.CREATE_3D, Icons.Outlined.ViewInAr, "3D Animation"),
                Triple(StudioRoute.STOCK_LIBRARY, Icons.Outlined.CollectionsBookmark, "Stock Library"),
                Triple(StudioRoute.CATEGORY_STUDIO, Icons.Outlined.Category, "Genre & Twist"),
                Triple(StudioRoute.CHARACTER_DESIGNER, Icons.Outlined.Face, "Character Rig"),
                Triple(StudioRoute.VOICEOVER_SCRIPT, Icons.Outlined.RecordVoiceOver, "Voiceover Script"),
                Triple(StudioRoute.PROJECTS, Icons.Outlined.FolderOpen, "Projects ($projectCount)"),
                Triple(StudioRoute.ALL_FEATURES, Icons.Outlined.GridView, "All Tools"),
                Triple(StudioRoute.GUIDE, Icons.AutoMirrored.Outlined.MenuBook, "Walkthrough"),
                Triple(StudioRoute.SETTINGS, Icons.Outlined.Settings, "Settings"),
                Triple(StudioRoute.DEVELOPER, Icons.Outlined.Person, "About")
            )

            items.forEach { (route, icon, label) ->
                NavigationDrawerItem(
                    label = { Text(label, style = MaterialTheme.typography.titleSmall) },
                    selected = currentRoute == route,
                    shape = MaterialTheme.shapes.small,
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.primary
                    ),
                    onClick = {
                        onNavigate(route)
                        onClose()
                    },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.testTag("drawer_item_${route.name.lowercase()}")
                )
            }
        }
    }
}

@Preview(name = "Film Desk Components · Light", showBackground = true)
@Preview(name = "Film Desk Components · Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun FilmDeskComponentsPreview() {
    MotionXTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilmTickRule(markerFraction = 0.38f)
                StudioCard {
                    Text("Scene 01 · Monsoon Call", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "TC 00:00.0 – 00:04.2  ·  Auto SFX: Rain, Phone Call",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WaveformVisualizer(
                        peaks = listOf(0.2f, 0.5f, 0.8f, 0.3f, 0.9f, 0.6f, 0.2f, 0.7f, 0.4f, 0.85f, 0.3f),
                        progressFraction = 0.42f,
                        sceneBoundariesFraction = listOf(0.55f)
                    )
                    AccentPrimaryButton(
                        text = "Open Studio Stage",
                        icon = Icons.Filled.PlayArrow,
                        onClick = {}
                    )
                }
            }
        }
    }
}
