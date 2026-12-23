package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.MotionXRenderer
import com.example.model.AspectRatio
import com.example.model.CharacterRig
import com.example.model.ProjectDocument
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioOrange
import com.example.ui.theme.StudioPurple
import com.example.viewmodel.StudioRoute

@Composable
fun MotionXCanvasStage(
    project: ProjectDocument,
    timeSec: Float,
    customCharacters: List<CharacterRig>,
    modifier: Modifier = Modifier,
    audioAmplitude: Float = -1f
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val ratio = project.aspectRatio.ratioFloat
        val maxW = maxWidth
        val maxH = 320.dp
        val (boxW, boxH) = if (maxW / maxH > ratio) {
            (maxH * ratio) to maxH
        } else {
            maxW to (maxW / ratio).coerceAtMost(maxH)
        }

        Surface(
            modifier = Modifier
                .width(boxW)
                .height(boxH),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 4.dp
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
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AspectRatio.entries.forEach { ratio ->
            val isSelected = ratio == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(ratio) },
                label = {
                    Text(
                        text = "${ratio.label} • ${ratio.subtitle}",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ratio_chip_${ratio.label.replace(':', '_')}")
            )
        }
    }
}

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
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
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
    val barColorIdle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val markerColor = MaterialTheme.colorScheme.tertiary

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        val count = peaks.size.coerceAtLeast(1)
        val slotW = size.width / count
        val barW = (slotW * 0.65f).coerceAtLeast(2f)
        val midY = size.height / 2f

        peaks.forEachIndexed { idx, amp ->
            val frac = idx.toFloat() / count.toFloat()
            val barH = (amp * size.height).coerceAtLeast(4f)
            val color = if (frac <= progressFraction) barColorActive else barColorIdle
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * slotW, midY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }

        sceneBoundariesFraction.forEach { bf ->
            val bx = bf.coerceIn(0f, 1f) * size.width
            drawLine(
                color = markerColor,
                start = Offset(bx, 0f),
                end = Offset(bx, size.height),
                strokeWidth = 2f
            )
        }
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
    TopAppBar(
        title = {
            Column {
                Text(
                    text = route.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (route == StudioRoute.HOME) {
                    Text(
                        text = "Create • Animate • Inspire",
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
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
        )
    )
}

@Composable
fun StudioDrawerContent(
    currentRoute: StudioRoute,
    projectCount: Int,
    onNavigate: (StudioRoute) -> Unit,
    onClose: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(StudioGold, StudioOrange, StudioPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                }
                Column {
                    Text("MotionX Studio", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "by Tofazzal Hossain",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))

            val items = listOf(
                Triple(StudioRoute.HOME, Icons.Outlined.Home, "Home Dashboard"),
                Triple(StudioRoute.STOCK_LIBRARY, Icons.Outlined.AutoAwesomeMosaic, "Stock Library"),
                Triple(StudioRoute.CATEGORY_STUDIO, Icons.Outlined.Category, "Genre & Twist Studio"),
                Triple(StudioRoute.CHARACTER_DESIGNER, Icons.Outlined.Face, "Character Designer"),
                Triple(StudioRoute.VOICEOVER_SCRIPT, Icons.Outlined.RecordVoiceOver, "Voiceover Script"),
                Triple(StudioRoute.PROJECTS, Icons.Outlined.FolderOpen, "My Projects ($projectCount)"),
                Triple(StudioRoute.ALL_FEATURES, Icons.Outlined.Apps, "All Features"),
                Triple(StudioRoute.GUIDE, Icons.Outlined.MenuBook, "Step-by-Step Guide"),
                Triple(StudioRoute.SETTINGS, Icons.Outlined.Settings, "Settings"),
                Triple(StudioRoute.DEVELOPER, Icons.Outlined.Person, "Developer (Tofazzal Hossain)")
            )

            items.forEach { (route, icon, label) ->
                NavigationDrawerItem(
                    label = { Text(label, style = MaterialTheme.typography.titleSmall) },
                    selected = currentRoute == route,
                    onClick = {
                        onNavigate(route)
                        onClose()
                    },
                    icon = { Icon(icon, contentDescription = null) },
                    modifier = Modifier.testTag("drawer_item_${route.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun SplashBrandingOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(),
        label = "splash_alpha"
    )
    if (alpha <= 0.02f) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2A1A6E), Color(0xFF070B20))
                )
            )
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(StudioGold, StudioOrange, StudioPurple))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MovieCreation,
                    contentDescription = "MotionX Studio logo",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }
            Text(
                text = "MotionX Studio",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Text(
                text = "Create • Animate • Inspire",
                style = MaterialTheme.typography.titleSmall,
                color = StudioGold
            )
            Text(
                text = "Developer: Tofazzal Hossain",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFAAB4E8)
            )
        }
    }
}
