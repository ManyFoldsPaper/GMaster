package com.gmaster.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gmaster.app.data.audio.LocalSoundEffects
import com.gmaster.app.data.audio.SoundCue
import com.gmaster.app.di.AppContainer
import com.gmaster.app.ui.navigation.Destination
import com.gmaster.app.ui.navigation.Routes
import com.gmaster.app.ui.screens.AssessmentScreen
import com.gmaster.app.ui.screens.BattlesScreen
import com.gmaster.app.ui.screens.GameScreen
import com.gmaster.app.ui.screens.HomeScreen
import com.gmaster.app.ui.screens.LearnScreen
import com.gmaster.app.ui.screens.PlayScreen
import com.gmaster.app.ui.screens.ProfileScreen
import com.gmaster.app.ui.screens.ProgressScreen
import com.gmaster.app.ui.screens.PuzzlesScreen
import com.gmaster.app.ui.screens.SettingsScreen
import com.gmaster.app.ui.theme.GMasterTheme
import com.gmaster.app.ui.theme.LocalGMasterColors
import com.gmaster.app.ui.theme.ThemeStyle
import com.gmaster.app.ui.viewmodel.AssessmentViewModel
import com.gmaster.app.ui.viewmodel.ProfileViewModel
import com.gmaster.app.ui.viewmodel.ProgressViewModel
import com.gmaster.app.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GMasterApp(container: AppContainer) {
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(container),
    )
    val progressViewModel: ProgressViewModel = viewModel(
        factory = ProgressViewModel.factory(container),
    )
    val settingsState by settingsViewModel.settings.collectAsStateWithLifecycle()
    val gameCount by progressViewModel.gameCount.collectAsStateWithLifecycle()
    val puzzleSolved by progressViewModel.puzzleSolved.collectAsStateWithLifecycle()

    // Match the launch splash while the saved theme loads, rather than flashing the
    // default theme for a frame or two on slower devices.
    val loadedSettings = settingsState
    if (loadedSettings == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF81B64C)),
        )
        return
    }
    val settings = loadedSettings
    LaunchedEffect(settings.soundEnabled, settings.soundVolume) {
        container.soundEffects.enabled = settings.soundEnabled
        container.soundEffects.volume = settings.soundVolume
    }

    // Never let a coach keep talking after the app is backgrounded. The voice object is
    // app-scoped, so it survives configuration changes; this only stops playback.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, container.coachVoice) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) container.coachVoice.stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // The assessment gate: while the completion flag is false, no other screen exists.
    var assessmentAttempt by remember { mutableStateOf(0) }
    var openProfileAfterAssessment by remember { mutableStateOf(false) }
    // Keep the gate on screen after the completion flag flips so the summary is seen.
    var assessmentSession by remember { mutableStateOf(!settings.assessmentCompleted) }
    LaunchedEffect(settings.assessmentCompleted) {
        if (!settings.assessmentCompleted) assessmentSession = true
    }
    if (!settings.assessmentCompleted || assessmentSession) {
        val assessmentViewModel: AssessmentViewModel = viewModel(
            key = "assessment-$assessmentAttempt",
            factory = AssessmentViewModel.factory(
                container = container,
                reassessment = settings.assessmentElo > 0,
                playerName = settings.playerName,
            ),
        )
        CompositionLocalProvider(LocalSoundEffects provides container.soundEffects) {
            GMasterTheme(themeId = settings.theme) {
                AssessmentScreen(
                    viewModel = assessmentViewModel,
                    onFinished = { assessmentSession = false },
                    onViewProfile = {
                        assessmentSession = false
                        openProfileAfterAssessment = true
                    },
                )
            }
        }
        return
    }

    CompositionLocalProvider(LocalSoundEffects provides container.soundEffects) {
    GMasterTheme(themeId = settings.theme) {
        val navController = rememberNavController()
        LaunchedEffect(openProfileAfterAssessment) {
            if (openProfileAfterAssessment) {
                openProfileAfterAssessment = false
                navController.navigate(Routes.PROFILE)
            }
        }
        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route
        val isGame = route == Routes.GAME
        val current = Destination.fromRoute(route)

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val useNavigationRail = settings.tabletMode && isLandscape && !isGame

        val sound = LocalSoundEffects.current
        val navigate: (Destination) -> Unit = { destination ->
            sound?.play(SoundCue.TAP)
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GmTopBar(
                    current = current,
                    isGame = isGame,
                    engineOpponent = settings.engineOpponent,
                    onNavigate = navigate,
                    onBack = { navController.popBackStack() },
                )
            },
            bottomBar = {
                if (!useNavigationRail && !isGame) {
                    GmBottomBar(current = current, onNavigate = navigate)
                }
            },
        ) { innerPadding ->
            GmAppBackground {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    GmNavigationRail(current = current, onNavigate = navigate)
                }
                NavHost(
                    navController = navController,
                    startDestination = Destination.HOME.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(Destination.HOME.route) {
                        HomeScreen(
                            onNavigate = navigate,
                            gameCount = gameCount,
                            puzzleSolved = puzzleSolved,
                            settings = settings,
                        )
                    }
                    composable(Destination.PLAY.route) {
                        PlayScreen(
                            settings = settings,
                            onCoachSelected = settingsViewModel::setDefaultCoach,
                            onDifficultySelected = settingsViewModel::setDefaultDifficulty,
                            onTimeControlSelected = settingsViewModel::setDefaultTimeControl,
                            onEngineOpponentChanged = settingsViewModel::setEngineOpponent,
                            onPlayerSideChanged = settingsViewModel::setPlayerSide,
                            onStartGame = {
                                sound?.play(SoundCue.START)
                                navController.navigate(Routes.GAME)
                            },
                        )
                    }
                    composable(Routes.GAME) {
                        GameScreen(
                            container = container,
                            settings = settings,
                            onExit = { navController.popBackStack() },
                        )
                    }
                    composable(Destination.PUZZLES.route) {
                        PuzzlesScreen(container = container, settings = settings)
                    }
                    composable(Destination.LEARN.route) {
                        LearnScreen()
                    }
                    composable(Destination.BATTLES.route) {
                        BattlesScreen()
                    }
                    composable(Destination.PROGRESS.route) {
                        ProgressScreen(gameCount = gameCount)
                    }
                    composable(Routes.PROFILE) {
                        val profileViewModel: ProfileViewModel = viewModel(
                            factory = ProfileViewModel.factory(container),
                        )
                        ProfileScreen(viewModel = profileViewModel)
                    }
                    composable(Destination.SETTINGS.route) {
                        SettingsScreen(
                            settings = settings,
                            voice = container.coachVoice,
                            onThemeSelected = settingsViewModel::setTheme,
                            onTabletModeChanged = settingsViewModel::setTabletMode,
                            onCoachSelected = settingsViewModel::setDefaultCoach,
                            onDifficultySelected = settingsViewModel::setDefaultDifficulty,
                            onTimeControlSelected = settingsViewModel::setDefaultTimeControl,
                            onVoiceEnabledChanged = settingsViewModel::setVoiceEnabled,
                            onVoiceVolumeChanged = settingsViewModel::setVoiceVolume,
                            onVoiceRateChanged = settingsViewModel::setVoiceRate,
                            onSoundEnabledChanged = settingsViewModel::setSoundEnabled,
                            onSoundVolumeChanged = settingsViewModel::setSoundVolume,
                            onHapticsEnabledChanged = settingsViewModel::setHapticsEnabled,
                            onPlayerNameChanged = settingsViewModel::setPlayerName,
                            onOpenProfile = { navController.navigate(Routes.PROFILE) },
                            onReassess = {
                                assessmentAttempt += 1
                                settingsViewModel.beginReassessment()
                            },
                            onResetSettings = settingsViewModel::resetSettings,
                            onClearHistory = settingsViewModel::clearGameHistory,
                        )
                    }
                }
            }
            }
        }
    }
    }
}

@Composable
private fun GmAppBackground(content: @Composable () -> Unit) {
    val gm = LocalGMasterColors.current
    val base = gm.backgroundBrush ?: Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    )
    Box(modifier = Modifier.fillMaxSize().background(base)) {
        if (gm.style == ThemeStyle.CHESS_COM) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                gm.accent.copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                            center = androidx.compose.ui.geometry.Offset(80f, 120f),
                            radius = 900f,
                        ),
                    ),
            )
        }
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GmTopBar(
    current: Destination,
    isGame: Boolean,
    engineOpponent: Boolean,
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
) {
    val gm = LocalGMasterColors.current
    val titleStyle = when (gm.style) {
        ThemeStyle.MATERIAL3 -> MaterialTheme.typography.headlineSmall
        ThemeStyle.HOLO -> MaterialTheme.typography.titleLarge
        ThemeStyle.AERO -> MaterialTheme.typography.titleLarge
        ThemeStyle.CHESS_COM -> MaterialTheme.typography.titleLarge
    }
    val topBrush = gm.topBarBrush ?: SolidColor(gm.topBarColor)
    Box(modifier = Modifier.background(topBrush)) {
        if (gm.style == ThemeStyle.AERO) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.30f),
                            0.55f to Color.White.copy(alpha = 0.05f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (current == Destination.HOME && !isGame) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(gm.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "♞",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column {
                    Text(
                        text = when {
                            isGame -> "Game"
                            current == Destination.HOME -> "GMaster"
                            else -> stringResource(current.labelRes)
                        },
                        style = titleStyle,
                        fontWeight = FontWeight.Bold,
                        color = gm.onTopBarColor,
                    )
                    if (current == Destination.HOME && !isGame) {
                        Text(
                            text = "Play · Learn · Improve",
                            style = MaterialTheme.typography.labelSmall,
                            color = gm.topBarSubtitleColor,
                        )
                    }
                    if (isGame) {
                        Text(
                            text = if (engineOpponent) {
                                "Stockfish opponent · offline"
                            } else {
                                "Local two-player board"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = gm.topBarSubtitleColor,
                        )
                    }
                    }
                }
            },
            navigationIcon = {
                if (isGame) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to play setup",
                        )
                    }
                }
            },
            actions = {
                if (!isGame) {
                    if (current != Destination.BATTLES) {
                        IconButton(onClick = { onNavigate(Destination.BATTLES) }) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = "Coach battles",
                            )
                        }
                    }
                    if (current != Destination.SETTINGS) {
                        IconButton(onClick = { onNavigate(Destination.SETTINGS) }) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                            )
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = gm.onTopBarColor,
                navigationIconContentColor = gm.onTopBarColor,
                actionIconContentColor = gm.onTopBarColor,
            ),
        )
        if (gm.style == ThemeStyle.HOLO || gm.style == ThemeStyle.CHESS_COM) {
            HorizontalDivider(
                modifier = Modifier.align(Alignment.BottomCenter),
                thickness = 1.dp,
                color = gm.cardBorderColor,
            )
        }
    }
}

@Composable
private fun GmBottomBar(
    current: Destination,
    onNavigate: (Destination) -> Unit,
) {
    val gm = LocalGMasterColors.current
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = gm.navSelectedColor,
        selectedTextColor = gm.navSelectedColor,
        indicatorColor = gm.navIndicatorColor,
        unselectedIconColor = gm.navUnselectedColor,
        unselectedTextColor = gm.navUnselectedColor,
    )
    val items = Destination.entries.filter { it.inBottomBar }

    when (gm.style) {
        ThemeStyle.MATERIAL3 -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                NavigationBar(
                    modifier = Modifier.clip(RoundedCornerShape(30.dp)),
                    containerColor = gm.bottomBarColor,
                    tonalElevation = 2.dp,
                ) {
                    items.forEach { destination ->
                        NavigationBarItem(
                            selected = current == destination,
                            onClick = { onNavigate(destination) },
                            colors = itemColors,
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.labelRes),
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        }

        ThemeStyle.AERO -> {
            Column(modifier = Modifier.background(gm.bottomBarBrush ?: SolidColor(gm.bottomBarColor))) {
                HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.55f))
                NavigationBar(
                    containerColor = Color.Transparent,
                    tonalElevation = 0.dp,
                ) {
                    items.forEach { destination ->
                        NavigationBarItem(
                            selected = current == destination,
                            onClick = { onNavigate(destination) },
                            colors = itemColors,
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.labelRes),
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        }

        ThemeStyle.HOLO -> {
            Column {
                HorizontalDivider(
                    thickness = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                NavigationBar(
                    containerColor = gm.bottomBarColor,
                    tonalElevation = 0.dp,
                ) {
                    items.forEach { destination ->
                        NavigationBarItem(
                            selected = current == destination,
                            onClick = { onNavigate(destination) },
                            colors = itemColors,
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.labelRes),
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        }

        ThemeStyle.CHESS_COM -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(26.dp)),
                    shape = RoundedCornerShape(26.dp),
                    color = gm.bottomBarColor,
                    tonalElevation = 2.dp,
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                    ) {
                        items.forEach { destination ->
                            NavigationBarItem(
                                selected = current == destination,
                                onClick = { onNavigate(destination) },
                                colors = itemColors,
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = stringResource(destination.labelRes),
                                    )
                                },
                                label = { Text(stringResource(destination.labelRes)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GmNavigationRail(
    current: Destination,
    onNavigate: (Destination) -> Unit,
) {
    val gm = LocalGMasterColors.current
    val itemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = gm.navSelectedColor,
        selectedTextColor = gm.navSelectedColor,
        indicatorColor = gm.navIndicatorColor,
        unselectedIconColor = gm.navUnselectedColor,
        unselectedTextColor = gm.navUnselectedColor,
    )
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = gm.bottomBarColor,
    ) {
        LazyColumn(modifier = Modifier.fillMaxHeight()) {
            items(Destination.entries) { destination ->
                NavigationRailItem(
                    selected = current == destination,
                    onClick = { onNavigate(destination) },
                    colors = itemColors,
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.labelRes),
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
