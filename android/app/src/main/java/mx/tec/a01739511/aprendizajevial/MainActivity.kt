package mx.tec.a01739511.aprendizajevial

import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Trace
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.concurrent.Executor
import java.util.UUID
import java.io.File
import kotlinx.coroutines.isActive
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppNavigationSnapshot
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowController
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowSnapshot
import mx.tec.a01739511.aprendizajevial.core.cup.CupPhase
import mx.tec.a01739511.aprendizajevial.core.audio.AndroidSessionAudioOutput
import mx.tec.a01739511.aprendizajevial.core.audio.AudioCatalog
import mx.tec.a01739511.aprendizajevial.core.audio.AudioDestination
import mx.tec.a01739511.aprendizajevial.core.audio.AudioPlaylist
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSessionController
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSfx
import mx.tec.a01739511.aprendizajevial.core.audio.AudioTrack
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotGameHostProcess
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import mx.tec.a01739511.aprendizajevial.core.navigation.DefaultAppNavigator
import mx.tec.a01739511.aprendizajevial.core.navigation.AppScreenSessionManager
import mx.tec.a01739511.aprendizajevial.core.navigation.GameplayReturnPolicy
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapConfiguration
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryPerformanceMonitor
import mx.tec.a01739511.aprendizajevial.core.performance.AndroidNavigationFrameMetricsRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.AndroidMapFrameMetricsRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.DiagnosticCacheState
import mx.tec.a01739511.aprendizajevial.core.performance.DiagnosticExecutionMode
import mx.tec.a01739511.aprendizajevial.core.performance.DiagnosticRunMetadata
import mx.tec.a01739511.aprendizajevial.core.performance.DiagnosticScenarioCatalog
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryDiagnosticReportCollector
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryNavigationDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryMapDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.JsonDiagnosticReportSink
import mx.tec.a01739511.aprendizajevial.core.performance.NavigationDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpNavigationDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.MapDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpMapDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.InMemoryPatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.JsonPatternDiagnosticReportSink
import mx.tec.a01739511.aprendizajevial.core.performance.PatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.core.performance.NoOpPatternDiagnosticRecorder
import mx.tec.a01739511.aprendizajevial.ui.home.AprendizajeVialHome
import mx.tec.a01739511.aprendizajevial.ui.home.AprendizajeVialBackground
import mx.tec.a01739511.aprendizajevial.ui.home.PodiumScreen
import mx.tec.a01739511.aprendizajevial.ui.home.AppScreenHost
import mx.tec.a01739511.aprendizajevial.ui.home.LocalMusicMuteProgress
import mx.tec.a01739511.aprendizajevial.ui.home.LocalInteractiveButtonSound
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroCanvas
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryAnimationValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryMorphValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme

class MainActivity : ComponentActivity() {
    private var audioSessionController: AudioSessionController? = null

    override fun onStart() {
        super.onStart()
        GodotGameHostProcess.onActivityStart()
    }

    override fun onResume() {
        super.onResume()
        configureSystemBars()
        audioSessionController?.onLifecycleResumed()
        GodotGameHostProcess.onActivityResume()
    }

    override fun onPause() {
        audioSessionController?.onLifecyclePaused()
        GodotGameHostProcess.onActivityPause()
        super.onPause()
    }

    override fun onStop() {
        GodotGameHostProcess.onActivityStop()
        super.onStop()
    }

    override fun onDestroy() {
        audioSessionController?.close()
        audioSessionController = null
        GodotGameHostProcess.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val audioCatalog = AudioCatalog(
            playlist = listOf(
                AudioTrack(
                    id = "stroll_through_the_grand_plaza",
                    resourceId = R.raw.stroll_through_the_grand_plaza
                )
            ),
            sfxResourceIds = AudioSfx.entries.associateWith { R.raw.button_press }
        )
        audioSessionController = AudioSessionController(
            playlist = AudioPlaylist(audioCatalog.playlist, seed = 0L),
            output = AndroidSessionAudioOutput(this, audioCatalog)
        )
        val audioController = checkNotNull(audioSessionController)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        configureSystemBars()
        val validationMode = intent.getBooleanExtra("intro_validation", false)
        val entryValidationMode = intent.getBooleanExtra("intro_entry_validation", false)
        val entryAnimationValidationMode = intent.getBooleanExtra("intro_entry_animation_validation", false)
        val entryMorphValidationMode = intent.getBooleanExtra("intro_entry_morph_validation", false)
        val podiumValidationMode = intent.getBooleanExtra("podium_validation", false)
        val podiumValidationPlayers = intent.getIntExtra("podium_players", 4).coerceIn(2, 4)
        val podiumValidationTeams = intent.getBooleanExtra("podium_teams", false)
        val navigationDiagnosticRecorder = createNavigationDiagnosticRecorder()
        val mapDiagnosticRecorder = createMapDiagnosticRecorder()
        val patternDiagnosticRecorder = createPatternDiagnosticRecorder()
        val diagnosticInitialDestination = if (
            intent.getBooleanExtra(EXTRA_DIAGNOSTIC_NAVIGATION, false) ||
                intent.getBooleanExtra(EXTRA_DIAGNOSTIC_MAP, false) ||
                intent.getBooleanExtra(EXTRA_DIAGNOSTIC_MAP_BASELINE, false) ||
                intent.getBooleanExtra(EXTRA_DIAGNOSTIC_PATTERN, false)
        ) {
            intent.getStringExtra(EXTRA_DIAGNOSTIC_INITIAL_DESTINATION)
                ?.let { value ->
                    AppDestination.entries.firstOrNull { it.name == value }
                }
                ?: AppDestination.HOME
        } else {
            AppDestination.HOME
        }
        setContent {
            AprendizajeVialTheme {
                val musicProgress by audioController.musicProgress.collectAsState()
                val musicTransitionActive by audioController.musicTransitionActive.collectAsState()
                val musicTransitionRequest by audioController.musicTransitionRequest.collectAsState()
                LaunchedEffect(
                    audioController,
                    musicTransitionActive,
                    musicTransitionRequest
                ) {
                    if (!musicTransitionActive) return@LaunchedEffect

                    var previousFrameNanos = 0L
                    while (isActive && audioController.musicTransitionActive.value) {
                        withFrameNanos { frameNanos ->
                            val elapsedMillis = if (previousFrameNanos == 0L) {
                                0L
                            } else {
                                ((frameNanos - previousFrameNanos) / 1_000_000L)
                                    .coerceAtLeast(0L)
                            }
                            previousFrameNanos = frameNanos
                            audioController.advanceMusicTransition(elapsedMillis)
                        }
                    }
                }
                if (entryMorphValidationMode) {
                    FundacionAdoEntryMorphValidationScreen()
                } else if (entryAnimationValidationMode) {
                    FundacionAdoEntryAnimationValidationScreen()
                } else if (entryValidationMode) {
                    FundacionAdoEntryValidationScreen()
                } else if (validationMode) {
                    FundacionAdoIntroValidationScreen()
                } else if (podiumValidationMode) {
                    Box(Modifier.fillMaxSize()) {
                        AprendizajeVialBackground(
                            modifier = Modifier.fillMaxSize(),
                            animatePattern = true,
                            showFocusMask = false,
                            showCorners = false
                        )
                        PodiumScreen(
                            players = podiumValidationPlayers,
                            teams = podiumValidationTeams,
                            rounds = 3,
                            onHome = {},
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val introKey = rememberSaveable { UUID.randomUUID().toString() }
                    var restoredDestination by rememberSaveable {
                        mutableStateOf(diagnosticInitialDestination)
                    }
                    var restoredBackStack by rememberSaveable {
                        mutableStateOf(emptyList<String>())
                    }
                    val restoredNavigation = AppNavigationSnapshot(
                        destination = restoredDestination,
                        backStack = restoredBackStack.mapNotNull { name ->
                            AppDestination.entries.firstOrNull { it.name == name }
                        }
                    )
                    val navigator = remember {
                        DefaultAppNavigator(snapshot = restoredNavigation)
                    }
                    val appRuntime = remember {
                        val mainHandler = Handler(Looper.getMainLooper())
                        AppRuntime(
                            taskScheduler = DefaultAppTaskScheduler(
                                completionExecutor = Executor { completion ->
                                    if (Looper.myLooper() == Looper.getMainLooper()) {
                                        completion.run()
                                    } else {
                                        mainHandler.post(completion)
                                    }
                                }
                            ),
                            performanceMonitor = InMemoryPerformanceMonitor(),
                            navigationDiagnosticRecorder = navigationDiagnosticRecorder,
                            mapDiagnosticRecorder = mapDiagnosticRecorder,
                            patternDiagnosticRecorder = patternDiagnosticRecorder
                        )
                    }
                    val screenSessions = remember(appRuntime) {
                        AppScreenSessionManager(appRuntime.taskScheduler)
                    }
                    DisposableEffect(appRuntime, screenSessions) {
                        onDispose {
                            screenSessions.close()
                            appRuntime.close()
                        }
                    }
                    val appDestination by navigator.currentDestination.collectAsState()
                    val appRoute by navigator.currentRoute.collectAsState()
                    LaunchedEffect(appDestination, appRoute) {
                        val audioDestination = when (appDestination) {
                            AppDestination.HOME -> AudioDestination.HOME
                            AppDestination.MULTIPLAYER_SETUP -> AudioDestination.MULTIPLAYER_SETUP
                            AppDestination.MINIGAMES -> AudioDestination.MINIGAMES
                            AppDestination.STORE -> AudioDestination.STORE
                            AppDestination.INDIVIDUAL_MAP -> AudioDestination.INDIVIDUAL_MAP
                            AppDestination.GAMEPLAY -> if (
                                (appRoute as? AppRoute.Gameplay)?.context?.flow == GameFlow.MULTIPLAYER
                            ) {
                                AudioDestination.CUP_GAMEPLAY
                            } else {
                                AudioDestination.INDIVIDUAL_GAMEPLAY
                            }
                            AppDestination.RECAP -> AudioDestination.RECAP
                            AppDestination.PODIUM -> AudioDestination.PODIUM
                        }
                        audioController.setDestination(audioDestination)
                    }
                    var cupController by remember { mutableStateOf<CupFlowController?>(null) }
                    var cupRevision by remember { mutableStateOf(0) }
                    val cupSnapshot: CupFlowSnapshot? = remember(cupController, cupRevision) {
                        cupController?.snapshot()
                    }
                    val screenScope = remember(screenSessions, appDestination) {
                        screenSessions.activate(appDestination)
                        checkNotNull(screenSessions.currentScope)
                    }
                    val individualPlaceProgression = remember {
                        IndividualPlaceProgression(
                            manifest = IndividualMapConfiguration.placeManifest,
                            progress = IndividualProgress(
                                InMemoryIndividualProgressStore()
                            )
                        )
                    }
                    val requestNavigation = { destination: AppDestination ->
                        if (navigator.currentDestination.value != destination) {
                            val requestedAtNanos = System.nanoTime()
                            val traceName = "AprendizajeVial.navigation.request.${destination.name}"
                            Trace.beginSection(traceName)
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                navigator.navigate(destination)
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    val requestRouteReplacement = { route: AppRoute ->
                        if (navigator.currentRoute.value != route &&
                            navigator.replaceCurrent(route)
                        ) {
                            val requestedAtNanos = System.nanoTime()
                            val destination = route.destination
                            Trace.beginSection(
                                "AprendizajeVial.navigation.replace.${destination.name}"
                            )
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    val requestIndividualGameplay = { route: AppRoute.Gameplay ->
                        if (navigator.currentRoute.value != route) {
                            val requestedAtNanos = System.nanoTime()
                            val destination = route.destination
                            Trace.beginSection(
                                "AprendizajeVial.navigation.request.${destination.name}"
                            )
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                navigator.navigate(route)
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    val requestBack = {
                        if (navigator.back()) {
                            val destination = navigator.currentDestination.value
                            val requestedAtNanos = System.nanoTime()
                            Trace.beginSection("AprendizajeVial.navigation.back.${destination.name}")
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    val requestRoot = {
                        if (navigator.popToRoot()) {
                            val requestedAtNanos = System.nanoTime()
                            Trace.beginSection("AprendizajeVial.navigation.root.HOME")
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = AppDestination.HOME.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = AppDestination.HOME.name,
                                    timestampNanos = requestedAtNanos
                                )
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    fun multiplayerGameplayRoute(cup: CupFlowController): AppRoute.Gameplay {
                        val snapshot = cup.snapshot()
                        val gameId = requireNotNull(snapshot.currentGameId) {
                            "A cup gameplay route requires an active round."
                        }
                        return AppRoute.Gameplay(
                            context = GameLaunchContext(
                                contractVersion = 1,
                                sessionId = snapshot.sessionId,
                                gameId = gameId,
                                flow = GameFlow.MULTIPLAYER,
                                mode = snapshot.configuration.mode,
                                level = 1,
                                difficulty = "default",
                                activePlayers = snapshot.configuration.players,
                                currentRound = snapshot.currentRound,
                                totalRounds = snapshot.roundGameIds.size,
                                seed = snapshot.sessionId.hashCode().toLong()
                            )
                        )
                    }
                    val requestRecap = { result: GameResult ->
                        val route = AppRoute.Recap(
                            sessionId = result.sessionId,
                            result = result
                        )
                        if (navigator.currentRoute.value != route) {
                            val requestedAtNanos = System.nanoTime()
                            Trace.beginSection(
                                "AprendizajeVial.navigation.request.${route.destination.name}"
                            )
                            try {
                                appRuntime.performanceMonitor.navigationRequested(
                                    destination = route.destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                appRuntime.navigationDiagnosticRecorder.navigationRequested(
                                    destination = route.destination.name,
                                    timestampNanos = requestedAtNanos
                                )
                                navigator.navigate(route)
                            } finally {
                                Trace.endSection()
                            }
                        }
                    }
                    val requestGameplayResult = { result: GameResult ->
                        val gameplayContext =
                            (navigator.currentRoute.value as? AppRoute.Gameplay)?.context
                        if (gameplayContext != null &&
                            gameplayContext.sessionId == result.sessionId &&
                            gameplayContext.gameId == result.gameId
                        ) {
                            if (gameplayContext.flow == GameFlow.INDIVIDUAL) {
                                individualPlaceProgression.acceptResult(gameplayContext, result)
                                requestBack()
                            } else {
                                val cup = cupController
                                if (cup != null && cup.session.sessionId == result.sessionId) {
                                    if (cup.acceptResult(result)) {
                                        cupRevision += 1
                                        if (cup.snapshot().phase == CupPhase.CANCELLED) {
                                            requestRoot()
                                        } else {
                                            requestRecap(result)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    var homePrepared by remember { mutableStateOf(false) }
                    var homeVisible by rememberSaveable {
                        mutableStateOf(
                            diagnosticInitialDestination != AppDestination.HOME ||
                                intent.getBooleanExtra(EXTRA_DIAGNOSTIC_PATTERN, false)
                        )
                    }
                    var multiplayerPlayers by rememberSaveable { mutableStateOf(2) }
                    var multiplayerTeams by rememberSaveable { mutableStateOf(false) }
                    var multiplayerRounds by rememberSaveable { mutableStateOf(3) }
                    var selectedMiniGameIds by rememberSaveable {
                        mutableStateOf(
                            intent.getStringArrayListExtra(EXTRA_DIAGNOSTIC_SELECTED_MINIGAMES)
                                ?.toList()
                                .orEmpty()
                        )
                    }
                    var musicEnabled by rememberSaveable { mutableStateOf(true) }
                    var overlay by rememberSaveable { mutableStateOf(AppOverlay.NONE) }
                    BackHandler(enabled = appDestination != AppDestination.HOME || overlay != AppOverlay.NONE) {
                        if (overlay != AppOverlay.NONE) {
                            overlay = AppOverlay.NONE
                        } else if (
                            cupController != null &&
                                appDestination in setOf(
                                    AppDestination.GAMEPLAY,
                                    AppDestination.RECAP,
                                    AppDestination.PODIUM
                                )
                        ) {
                            cupController?.cancel()
                            cupController = null
                            cupRevision += 1
                            multiplayerPlayers = 2
                            multiplayerTeams = false
                            multiplayerRounds = 3
                            selectedMiniGameIds = emptyList()
                            requestRoot()
                        } else {
                            requestBack()
                        }
                    }
                    val resetMultiplayerSetup = {
                        cupController?.cancel()
                        cupController = null
                        cupRevision += 1
                        multiplayerPlayers = 2
                        multiplayerTeams = false
                        multiplayerRounds = 3
                        selectedMiniGameIds = emptyList()
                    }
                    val continueCupRecap = {
                        val cup = cupController
                        if (cup != null && cup.continueAfterRecap()) {
                            cupRevision += 1
                            when (cup.snapshot().phase) {
                                CupPhase.GAMEPLAY -> {
                                    requestIndividualGameplay(multiplayerGameplayRoute(cup))
                                }

                                CupPhase.PODIUM -> requestNavigation(AppDestination.PODIUM)
                                CupPhase.RECAP,
                                CupPhase.CANCELLED -> Unit
                            }
                        }
                    }
                    val homeAlpha by animateFloatAsState(
                        targetValue = if (homeVisible) 1f else 0f,
                        animationSpec = tween(durationMillis = 420),
                        label = "intro-to-home-fade"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .semantics { testTagsAsResourceId = true }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = homeAlpha }
                        ) {
                            CompositionLocalProvider(
                                LocalMusicMuteProgress provides musicProgress,
                                LocalInteractiveButtonSound provides {
                                    audioController.playSfx(AudioSfx.CONFIRM)
                                }
                            ) {
                            AppScreenHost(
                                destination = appDestination,
                                runtime = appRuntime,
                                screenScope = screenScope,
                                homeVisible = homeVisible,
                                multiplayerPlayers = multiplayerPlayers,
                                multiplayerTeams = multiplayerTeams,
                                multiplayerRounds = multiplayerRounds,
                                selectedMiniGameIds = selectedMiniGameIds,
                                musicEnabled = musicEnabled,
                                overlay = overlay,
                                onMultiplayerBack = {
                                    resetMultiplayerSetup()
                                    requestBack()
                                },
                                onMultiplayerNext = { players, teams, rounds ->
                                    multiplayerPlayers = players
                                    multiplayerTeams = teams
                                    multiplayerRounds = rounds
                                    selectedMiniGameIds = selectedMiniGameIds.take(rounds)
                                    requestNavigation(AppDestination.MINIGAMES)
                                },
                                onPlayersChange = { multiplayerPlayers = it },
                                onTeamsChange = { multiplayerTeams = it },
                                onRoundsChange = { rounds ->
                                    multiplayerRounds = rounds
                                    selectedMiniGameIds = selectedMiniGameIds.take(rounds)
                                },
                                onMiniGameBack = requestBack,
                                onSelectedMiniGameIdsChange = { selectedMiniGameIds = it },
                                onMiniGamePlay = {
                                    val mode = if (multiplayerTeams) {
                                        MultiplayerMode.TEAMS
                                    } else {
                                        MultiplayerMode.NO_TEAMS
                                    }
                                    val configuration = configureMultiplayerGame(
                                        playerCount = multiplayerPlayers,
                                        mode = mode,
                                        totalRounds = multiplayerRounds
                                    )
                                    val newCup = runCatching {
                                        CupFlowController.start(
                                            sessionId = "cup-${UUID.randomUUID()}",
                                            configuration = configuration,
                                            roundGameIds = selectedMiniGameIds
                                        )
                                    }.getOrNull()
                                    cupController = newCup
                                    cupRevision += 1
                                    if (newCup != null) {
                                        requestIndividualGameplay(
                                            multiplayerGameplayRoute(newCup)
                                        )
                                    }
                                },
                                onPodiumHome = {
                                    resetMultiplayerSetup()
                                    requestRoot()
                                },
                                onStoreBack = requestBack,
                                onIndividualBack = requestBack,
                                onHomeIndividual = {
                                    requestNavigation(AppDestination.INDIVIDUAL_MAP)
                                },
                                onHomeMultiplayer = {
                                    resetMultiplayerSetup()
                                    requestNavigation(AppDestination.MULTIPLAYER_SETUP)
                                },
                                onHomeStore = { requestNavigation(AppDestination.STORE) },
                                  onIndividualGameplay = requestIndividualGameplay,
                                  onGameplayResult = requestGameplayResult,
                                  onGameplayFinish = {
                                      val gameplayRoute =
                                          navigator.currentRoute.value as? AppRoute.Gameplay
                                      if (gameplayRoute != null) {
                                          val destination =
                                              GameplayReturnPolicy.temporaryExitDestinationFor(
                                                  gameplayRoute.context.flow
                                              )
                                          requestRouteReplacement(AppRoute.Standard(destination))
                                      }
                                  },
                                  individualPlaceProgression = individualPlaceProgression,
                                 cupSnapshot = cupSnapshot,
                                onCupRecapContinue = continueCupRecap,
                                cupPodium = cupSnapshot
                                    ?.takeIf { it.phase == CupPhase.PODIUM }
                                    ?.podium,
                                onInfo = { overlay = AppOverlay.INFO },
                                onLogin = { overlay = AppOverlay.LOGIN },
                                onOverlayDismiss = { overlay = AppOverlay.NONE },
                                onMusicToggle = {
                                    musicEnabled = audioController.toggleMusic()
                                },
                                onAnimationProfileChanged = audioController::setAnimationProfile,
                                route = appRoute
                            )
                            }
                        }
                        // The home tree is fully composed before the intro is
                        // allowed to start. It remains invisible and does not
                        // draw or animate while the intro owns the frame loop.
                        SideEffect {
                            homePrepared = true
                            val navigationSnapshot = navigator.snapshot()
                            restoredDestination = navigationSnapshot.destination
                            restoredBackStack = navigationSnapshot.backStack.map { it.name }
                        }
                        if (homePrepared && !homeVisible) {
                            FundacionAdoIntroCanvas(
                                modifier = Modifier.fillMaxSize(),
                                restartKey = introKey,
                                onFinished = {
                                    homeVisible = true
                                    audioController.startAfterIntro()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun createNavigationDiagnosticRecorder(): NavigationDiagnosticRecorder {
        if (!intent.getBooleanExtra(EXTRA_DIAGNOSTIC_NAVIGATION, false) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O
        ) {
            return NoOpNavigationDiagnosticRecorder
        }

        val refreshRateHz = windowManager.defaultDisplay.refreshRate
            .takeIf { it.isFinite() && it > 0f }
            ?: DEFAULT_REFRESH_RATE_HZ
        val cacheState = when (intent.getStringExtra(EXTRA_DIAGNOSTIC_CACHE_STATE)
            ?.uppercase()) {
            DiagnosticCacheState.WARM.name -> DiagnosticCacheState.WARM
            else -> DiagnosticCacheState.COLD
        }
        val warmupIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_WARMUP_ITERATIONS,
            DEFAULT_WARMUP_ITERATIONS
        ).coerceAtLeast(0)
        val measuredIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_MEASURED_ITERATIONS,
            DEFAULT_MEASURED_ITERATIONS
        ).coerceAtLeast(0)
        val runIdPrefix = intent.getStringExtra(EXTRA_DIAGNOSTIC_RUN_ID)
            ?.takeIf { it.isNotBlank() }
            ?: "d1-${System.currentTimeMillis()}"
        val outputDirectory = intent.getStringExtra(EXTRA_DIAGNOSTIC_OUTPUT_DIRECTORY)
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?: File(cacheDir, "diagnostics")
        val collector = InMemoryDiagnosticReportCollector()
        val recorder = InMemoryNavigationDiagnosticRecorder(
            collector = collector,
            metadataFactory = { runId, scenario ->
                DiagnosticRunMetadata(
                    runId = "$runIdPrefix-$runId",
                    scenario = scenario,
                    apkVersion = packageManager
                        .getPackageInfo(packageName, 0)
                        .versionName
                        .orEmpty()
                        .ifBlank { "unknown" },
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                    apiLevel = Build.VERSION.SDK_INT,
                    orientation = when (resources.configuration.orientation) {
                        Configuration.ORIENTATION_LANDSCAPE -> "landscape"
                        Configuration.ORIENTATION_PORTRAIT -> "portrait"
                        else -> "unknown"
                    },
                    refreshRateHz = refreshRateHz,
                    warmupIterations = warmupIterations,
                    measuredIterations = measuredIterations,
                    cacheState = cacheState,
                    executionMode = diagnosticExecutionMode()
                )
            },
            reportSink = JsonDiagnosticReportSink(outputDirectory)
        )
        return AndroidNavigationFrameMetricsRecorder(
            window = window,
            handler = Handler(Looper.getMainLooper()),
            delegate = recorder,
            refreshRateHz = refreshRateHz
        )
    }

    private fun createPatternDiagnosticRecorder(): PatternDiagnosticRecorder {
        if (!intent.getBooleanExtra(EXTRA_DIAGNOSTIC_PATTERN, false)) {
            return NoOpPatternDiagnosticRecorder
        }

        val refreshRateHz = windowManager.defaultDisplay.refreshRate
            .takeIf { it.isFinite() && it > 0f }
            ?: DEFAULT_REFRESH_RATE_HZ
        val cacheState = when (intent.getStringExtra(EXTRA_DIAGNOSTIC_CACHE_STATE)
            ?.uppercase()) {
            DiagnosticCacheState.WARM.name -> DiagnosticCacheState.WARM
            else -> DiagnosticCacheState.COLD
        }
        val warmupIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_WARMUP_ITERATIONS,
            DEFAULT_WARMUP_ITERATIONS
        ).coerceAtLeast(0)
        val measuredIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_MEASURED_ITERATIONS,
            DEFAULT_MEASURED_ITERATIONS
        ).coerceAtLeast(0)
        val runIdPrefix = intent.getStringExtra(EXTRA_DIAGNOSTIC_RUN_ID)
            ?.takeIf { it.isNotBlank() }
            ?: "d3-pattern-${System.currentTimeMillis()}"
        val outputDirectory = intent.getStringExtra(EXTRA_DIAGNOSTIC_OUTPUT_DIRECTORY)
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?: File(cacheDir, "diagnostics")
        val metadata = DiagnosticRunMetadata(
            runId = "$runIdPrefix-${UUID.randomUUID()}",
            scenario = DiagnosticScenarioCatalog.PATTERN_SCREEN_CONTINUITY,
            apkVersion = packageManager
                .getPackageInfo(packageName, 0)
                .versionName
                .orEmpty()
                .ifBlank { "unknown" },
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            apiLevel = Build.VERSION.SDK_INT,
            orientation = when (resources.configuration.orientation) {
                Configuration.ORIENTATION_LANDSCAPE -> "landscape"
                Configuration.ORIENTATION_PORTRAIT -> "portrait"
                else -> "unknown"
            },
            refreshRateHz = refreshRateHz,
            warmupIterations = warmupIterations,
            measuredIterations = measuredIterations,
            cacheState = cacheState,
            executionMode = diagnosticExecutionMode()
        )
        return InMemoryPatternDiagnosticRecorder(
            metadata = metadata,
            reportSink = JsonPatternDiagnosticReportSink(outputDirectory)
        )
    }

    private fun createMapDiagnosticRecorder(): MapDiagnosticRecorder {
        val baselineRequested = intent.getBooleanExtra(EXTRA_DIAGNOSTIC_MAP_BASELINE, false)
        if ((!intent.getBooleanExtra(EXTRA_DIAGNOSTIC_MAP, false) && !baselineRequested) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O
        ) {
            return NoOpMapDiagnosticRecorder
        }

        val refreshRateHz = windowManager.defaultDisplay.refreshRate
            .takeIf { it.isFinite() && it > 0f }
            ?: DEFAULT_REFRESH_RATE_HZ
        val cacheState = when (intent.getStringExtra(EXTRA_DIAGNOSTIC_CACHE_STATE)
            ?.uppercase()) {
            DiagnosticCacheState.WARM.name -> DiagnosticCacheState.WARM
            else -> DiagnosticCacheState.COLD
        }
        val warmupIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_WARMUP_ITERATIONS,
            DEFAULT_WARMUP_ITERATIONS
        ).coerceAtLeast(0)
        val measuredIterations = intent.getIntExtra(
            EXTRA_DIAGNOSTIC_MEASURED_ITERATIONS,
            DEFAULT_MEASURED_ITERATIONS
        ).coerceAtLeast(0)
        val runIdPrefix = intent.getStringExtra(EXTRA_DIAGNOSTIC_RUN_ID)
            ?.takeIf { it.isNotBlank() }
            ?: if (baselineRequested) {
                "baseline-map-${System.currentTimeMillis()}"
            } else {
                "d2-${System.currentTimeMillis()}"
            }
        val outputDirectory = intent.getStringExtra(EXTRA_DIAGNOSTIC_OUTPUT_DIRECTORY)
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?: File(cacheDir, "diagnostics")
        val recorder = InMemoryMapDiagnosticRecorder(
            collector = InMemoryDiagnosticReportCollector(),
            reportSink = JsonDiagnosticReportSink(
                directory = outputDirectory,
                filePrefix = if (baselineRequested) "baseline-map" else "d2-map"
            )
        )
        recorder.mapPresented(
            DiagnosticRunMetadata(
                runId = "$runIdPrefix-${UUID.randomUUID()}",
                scenario = if (baselineRequested) {
                    DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE.name
                } else {
                    DiagnosticScenarioCatalog.INDIVIDUAL_MAP_GESTURE_SEQUENCE
                },
                apkVersion = packageManager
                    .getPackageInfo(packageName, 0)
                    .versionName
                    .orEmpty()
                    .ifBlank { "unknown" },
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                apiLevel = Build.VERSION.SDK_INT,
                orientation = when (resources.configuration.orientation) {
                    Configuration.ORIENTATION_LANDSCAPE -> "landscape"
                    Configuration.ORIENTATION_PORTRAIT -> "portrait"
                    else -> "unknown"
                },
                refreshRateHz = refreshRateHz,
                warmupIterations = warmupIterations,
                measuredIterations = measuredIterations,
                cacheState = cacheState,
                executionMode = diagnosticExecutionMode()
            )
        )
        return AndroidMapFrameMetricsRecorder(
            window = window,
            handler = Handler(Looper.getMainLooper()),
            delegate = recorder,
            refreshRateHz = refreshRateHz
        )
    }

    private fun diagnosticExecutionMode(): DiagnosticExecutionMode = when (
        intent.getStringExtra(EXTRA_DIAGNOSTIC_MODE)?.uppercase()
    ) {
        DiagnosticExecutionMode.ACCEPTANCE.name -> DiagnosticExecutionMode.ACCEPTANCE
        else -> DiagnosticExecutionMode.CAUSAL
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) configureSystemBars()
    }

    private fun configureSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val EXTRA_DIAGNOSTIC_NAVIGATION = "diagnostic_navigation"
        const val EXTRA_DIAGNOSTIC_MAP = "diagnostic_map"
        const val EXTRA_DIAGNOSTIC_MAP_BASELINE = "diagnostic_map_baseline"
        const val EXTRA_DIAGNOSTIC_PATTERN = "diagnostic_pattern"
        const val EXTRA_DIAGNOSTIC_MODE = "diagnostic_mode"
        const val EXTRA_DIAGNOSTIC_CACHE_STATE = "diagnostic_cache_state"
        const val EXTRA_DIAGNOSTIC_WARMUP_ITERATIONS = "diagnostic_warmup_iterations"
        const val EXTRA_DIAGNOSTIC_MEASURED_ITERATIONS = "diagnostic_measured_iterations"
        const val EXTRA_DIAGNOSTIC_RUN_ID = "diagnostic_run_id"
        const val EXTRA_DIAGNOSTIC_OUTPUT_DIRECTORY = "diagnostic_output_directory"
        const val EXTRA_DIAGNOSTIC_SELECTED_MINIGAMES = "diagnostic_selected_minigames"
        const val EXTRA_DIAGNOSTIC_INITIAL_DESTINATION = "diagnostic_initial_destination"
        const val DEFAULT_REFRESH_RATE_HZ = 60f
        const val DEFAULT_WARMUP_ITERATIONS = 5
        const val DEFAULT_MEASURED_ITERATIONS = 10
    }
}

@Preview(showBackground = true, widthDp = 1280, heightDp = 720)
@Composable
fun AprendizajeVialPreview() {
    AprendizajeVialTheme {
        AprendizajeVialHome()
    }
}
