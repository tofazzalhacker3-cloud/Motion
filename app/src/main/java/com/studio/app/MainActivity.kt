package com.studio.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studio.app.data.local.AppThemeMode
import com.studio.app.ui.components.AnimatedMotionXSplash
import com.studio.app.ui.components.MotionXTopBar
import com.studio.app.ui.components.StudioBottomBar
import com.studio.app.ui.screens.*
import com.studio.app.ui.theme.MotionXTheme
import com.studio.app.viewmodel.MotionXViewModel
import com.studio.app.viewmodel.StudioRoute
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MotionXViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (settings.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
            }

            val showSplashState = remember { mutableStateOf(true) }
            val useDarkBars = effectiveDark && !showSplashState.value

            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            MotionXTheme(darkTheme = effectiveDark) {
                MotionXAppRoot(
                    vm = vm,
                    effectiveDark = effectiveDark,
                    showSplash = showSplashState.value,
                    onSplashFinished = { showSplashState.value = false }
                )
            }
        }
    }
}

@Composable
fun MotionXAppRoot(
    vm: MotionXViewModel,
    effectiveDark: Boolean,
    showSplash: Boolean = true,
    onSplashFinished: () -> Unit = {}
) {
    val currentRoute by vm.currentRoute.collectAsState()
    val canGoBack by vm.canGoBack.collectAsState()
    val settings by vm.settings.collectAsState()
    val savedProjects by vm.savedProjects.collectAsState()
    val customCharacters by vm.customCharacters.collectAsState()
    val toastMsg by vm.toastMessage.collectAsState()
    val isCartesiaBusy by vm.isCartesiaBusy.collectAsState()
    val showCartesiaKeyDialog by vm.showCartesiaKeyDialog.collectAsState()
    val debugRigOverlay by vm.debugRigOverlay.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val isRootTab = currentRoute == StudioRoute.HOME ||
        currentRoute == StudioRoute.PROJECTS ||
        currentRoute == StudioRoute.SETTINGS

    LaunchedEffect(Unit) {
        delay(1300L)
        onSplashFinished()
    }

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            vm.clearToast()
        }
    }

    BackHandler(enabled = canGoBack || currentRoute != StudioRoute.HOME) {
        if (canGoBack) {
            vm.navigateBack()
        } else {
            vm.selectRootTab(StudioRoute.HOME)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                MotionXTopBar(
                    route = currentRoute,
                    canGoBack = canGoBack,
                    darkTheme = effectiveDark,
                    onBack = { vm.navigateBack() },
                    onToggleTheme = {
                        vm.setThemeMode(if (effectiveDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                    },
                    onOpenGuide = { vm.navigateTo(StudioRoute.GUIDE) }
                )
            },
            bottomBar = {
                if (isRootTab) {
                    StudioBottomBar(
                        currentRoute = currentRoute,
                        onSelectTab = vm::selectRootTab
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    label = "route_transition"
                ) { route ->
                    when (route) {
                        StudioRoute.HOME -> HomeDashboardScreen(
                            savedProjects = savedProjects,
                            customCharacters = customCharacters,
                            onNavigate = { vm.navigateTo(it) },
                            onLoadTemplate = { vm.loadStockTemplate(it) },
                            onOpenSavedProject = { vm.openSavedProject(it) },
                            onOpenAllVideos = { vm.selectRootTab(StudioRoute.PROJECTS) }
                        )
                        StudioRoute.STORY_QUICK -> QuickStoryScreen(vm)
                        StudioRoute.CREATE_2D -> Create2DStoryScreen(vm)
                        StudioRoute.AUDIO_TO_VIDEO -> AudioToVideoScreen(vm)
                        StudioRoute.JSON_VIDEO -> JsonToVideoScreen(vm)
                        StudioRoute.AI_FORM -> AiPromptBuilderScreen(vm)
                        StudioRoute.CATEGORY_STUDIO -> CategoryTwistScreen(vm)
                        StudioRoute.CHARACTER_DESIGNER -> CharacterDesignerScreen(vm)
                        StudioRoute.STOCK_LIBRARY -> StockLibraryScreen(vm)
                        StudioRoute.PROJECTS -> MyProjectsScreen(vm)
                        StudioRoute.PREVIEW -> PreviewStudioScreen(vm)
                        StudioRoute.VOICEOVER_SCRIPT -> VoiceoverScriptScreen(vm)
                        StudioRoute.GUIDE -> GuideScreen(onNavigate = { vm.navigateTo(it) })
                        StudioRoute.SETTINGS -> SettingsScreen(
                            settings = settings,
                            effectiveDark = effectiveDark,
                            isCartesiaBusy = isCartesiaBusy,
                            debugRigOverlay = debugRigOverlay,
                            onToggleDebugRigOverlay = vm::toggleDebugRigOverlay,
                            onNavigate = { vm.navigateTo(it) },
                            onSetThemeMode = vm::setThemeMode,
                            onSetDefaultSubtitles = vm::setDefaultSubtitles,
                            onSetDefaultVoiceover = vm::setDefaultVoiceover,
                            onSetDefaultRatio = vm::setDefaultRatio,
                            onSetDefaultVoiceSpeed = vm::setDefaultVoiceSpeed,
                            onSetCartesiaEnabled = vm::setCartesiaEnabled,
                            onSetCartesiaApiKey = vm::setCartesiaApiKey,
                            onSetCartesiaBaseUrl = vm::setCartesiaBaseUrl,
                            onSetCartesiaModelId = vm::setCartesiaModelId,
                            onSetCartesiaApiVersion = vm::setCartesiaApiVersion,
                            onSetCartesiaVoiceId = vm::setCartesiaVoiceId,
                            onAutoFetchCartesiaVoices = vm::autoFetchAndAssignCartesiaVoices,
                            onPreviewCartesiaVoice = vm::previewCartesiaVoice,
                            onOpenUrl = vm::openExternalUrl
                        )
                        StudioRoute.ALL_FEATURES -> AllFeaturesScreen(onNavigate = { vm.navigateTo(it) })
                        StudioRoute.DEVELOPER -> DeveloperScreen(onOpenGuide = { vm.navigateTo(StudioRoute.GUIDE) })
                    }
                }
            }
        }

        AnimatedMotionXSplash(
            visible = showSplash,
            onDismiss = onSplashFinished
        )

        if (showCartesiaKeyDialog) {
            CartesiaKeyPromptDialog(
                onDismiss = vm::dismissCartesiaKeyDialog,
                onSaveAndGenerate = vm::saveCartesiaKeyAndGenerate,
                onOpenUrl = vm::openExternalUrl
            )
        }
    }
}

@Composable
private fun CartesiaKeyPromptDialog(
    onDismiss: () -> Unit,
    onSaveAndGenerate: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var apiKey by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cartesia API Key Required") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter your own Cartesia API key to generate realistic Boy, Girl, Young, Old, and Ghost AI voices. Once saved, you will not be asked again.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Cartesia API Key") },
                    placeholder = { Text("sk_car_...") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_cartesia_key_input")
                )
                TextButton(
                    onClick = { onOpenUrl("https://play.cartesia.ai") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Get API Key at play.cartesia.ai")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndGenerate(apiKey) },
                enabled = apiKey.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("dialog_cartesia_save_btn")
            ) {
                Text("Save & Generate")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
