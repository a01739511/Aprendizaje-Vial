package mx.tec.a01739511.aprendizajevial

import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Trace
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.runtime.AppExecutionState
import mx.tec.a01739511.aprendizajevial.core.runtime.AppExecutionStateBoundary
import mx.tec.a01739511.aprendizajevial.core.runtime.ActivityLaunchIntentPolicy
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppNavigationSnapshot
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.minigames.GameLaunchContext
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowController
import mx.tec.a01739511.aprendizajevial.core.cup.CupPhase
import mx.tec.a01739511.aprendizajevial.core.audio.AndroidSessionAudioOutput
import mx.tec.a01739511.aprendizajevial.core.audio.AudioCatalog
import mx.tec.a01739511.aprendizajevial.core.audio.AudioPlaylist
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSessionController
import mx.tec.a01739511.aprendizajevial.core.audio.AudioSfx
import mx.tec.a01739511.aprendizajevial.core.audio.AudioTrack
import mx.tec.a01739511.aprendizajevial.core.audio.audioDestinationFor
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.navigation.GameplayPlatformTransitionPolicy
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotGameHostProcess
import mx.tec.a01739511.aprendizajevial.core.gameplay.AndroidMiniGamePackageCatalogLoader
import mx.tec.a01739511.aprendizajevial.core.gameplay.GodotAndroidEngineBridge
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import mx.tec.a01739511.aprendizajevial.core.navigation.DefaultAppNavigator
import mx.tec.a01739511.aprendizajevial.core.navigation.AppScreenSessionManager
import mx.tec.a01739511.aprendizajevial.core.navigation.GameplayReturnPolicy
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
import mx.tec.a01739511.aprendizajevial.ui.home.AppScreenHost
import mx.tec.a01739511.aprendizajevial.ui.home.GodotGameplayHost
import mx.tec.a01739511.aprendizajevial.ui.home.LocalMusicMuteProgress
import mx.tec.a01739511.aprendizajevial.ui.home.LocalInteractiveButtonSound
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroCanvas
import mx.tec.a01739511.aprendizajevial.ui.intro.FUNDACION_ADO_INTRO_DURATION_MS
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryAnimationValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryMorphValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme

private fun defaultMultiplayerPlayerNames(): ArrayList<String> = arrayListOf(
    "Jugador 1",
    "Jugador 2",
    "Jugador 3",
    "Jugador 4"
)

private data class GameplayEntryIntroRun(
    val key: String,
    val completion: CompletableDeferred<Unit>
)

class MainActivity : ComponentActivity() {
    private lateinit var appExecutionState: AppExecutionState
    private var audioSessionController: AudioSessionController? = null

    override fun onStart() {
        super.onStart()
        GodotGameHostProcess.onActivityStart(this)
    }

    override fun onResume() {
        super.onResume()
        configureSystemBars()
        audioSessionController?.onLifecycleResumed()
        GodotGameHostProcess.onActivityResume(this)
    }

    override fun onPause() {
        audioSessionController?.onLifecyclePaused()
        GodotGameHostProcess.onActivityPause(this)
        super.onPause()
    }

    override fun onStop() {
        GodotGameHostProcess.onActivityStop(this)
        super.onStop()
    }

    override fun onDestroy() {
        audioSessionController = null
        GodotGameHostProcess.onActivityDestroyed(
            activity = this,
            isChangingConfigurations = isChangingConfigurations
        )
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        GodotGameHostProcess.onActivityConfigurationChanged(this, newConfig)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GodotGameHostProcess.onActivityCreated(this)
        ActivityLaunchIntentPolicy.sanitizeForBuild(
            intent = intent,
            allowAppExtras = BuildConfig.ALLOW_DIAGNOSTIC_INTENT_EXTRAS
        )
        appExecutionState = ViewModelProvider(this)[AppExecutionState::class.java]
        val audioPreferences = getSharedPreferences(
            AUDIO_PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )
        val persistedMusicEnabled = audioPreferences.getBoolean(MUSIC_ENABLED_KEY, true)
        val godotRegistry = AndroidMiniGamePackageCatalogLoader
            .load(assets)
            .godotRegistry
        val godotGameHost = GodotGameHostProcess.current() ?: GodotGameHostProcess.obtain(
            registry = godotRegistry,
            engine = GodotAndroidEngineBridge(
                activity = this,
                onDiagnostic = { message -> Log.d("GodotGameHost", message) }
            ),
            onDiagnostic = { message -> Log.d("GodotGameHost", message) }
        )
        godotGameHost.bindActivity(this)
        val audioCatalog = AudioCatalog(
            playlist = listOf(
                AudioTrack(
                    id = "stroll_through_the_grand_plaza",
                    resourceId = R.raw.stroll_through_the_grand_plaza
                )
            ),
            sfxResourceIds = AudioSfx.entries.associateWith { R.raw.button_press }
        )
        audioSessionController = appExecutionState.audioControllerOrCreate {
            AudioSessionController(
                playlist = AudioPlaylist(audioCatalog.playlist, seed = 0L),
                output = AndroidSessionAudioOutput(applicationContext, audioCatalog),
                initialMusicEnabled = persistedMusicEnabled
            )
        }
        val audioController = checkNotNull(audioSessionController)
        godotGameHost.setAudioEnabledRequestListener { enabled ->
            val resolvedEnabled = audioController.setMusicEnabled(enabled)
            val saved = audioPreferences.edit()
                .putBoolean(MUSIC_ENABLED_KEY, resolvedEnabled)
                .commit()
            if (!saved) {
                Log.e("AudioPreferences", "Could not persist music enabled state.")
            }
        }
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        configureSystemBars()
        val validationMode = intent.getBooleanExtra("intro_validation", false)
        val entryValidationMode = intent.getBooleanExtra("intro_entry_validation", false)
        val entryAnimationValidationMode = intent.getBooleanExtra("intro_entry_animation_validation", false)
        val entryMorphValidationMode = intent.getBooleanExtra("intro_entry_morph_validation", false)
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
                AppExecutionStateBoundary(appExecutionState.namespace) {
                    val musicProgress by audioController.musicProgress.collectAsState()
                    val musicEnabled by audioController.musicEnabledState.collectAsState()
                    val musicTransitionActive by audioController.musicTransitionActive.collectAsState()
                    val musicTransitionRequest by audioController.musicTransitionRequest.collectAsState()
                    SideEffect { godotGameHost.setAudioEnabled(musicEnabled) }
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
                    val transitionAnimationProfile =
                        AnimationProfileProvider.rememberCurrent(this@MainActivity)
                    val platformTransitionPlan = remember(transitionAnimationProfile) {
                        GameplayPlatformTransitionPolicy.plan(transitionAnimationProfile)
                    }
                    val platformTransitionAlpha = remember { Animatable(0f) }
                    val platformTransitionAudioProgress = remember { Animatable(0f) }
                    var platformTransitionColor by remember { mutableStateOf(Color.Black) }
                    var gameplayEntryIntro by remember {
                        mutableStateOf<GameplayEntryIntroRun?>(null)
                    }
                    LaunchedEffect(audioController, platformTransitionAudioProgress) {
                        snapshotFlow { platformTransitionAudioProgress.value }
                            .collect(audioController::setPlatformTransitionProgress)
                    }
                    val gameplayLaunchEnded = remember { MutableStateFlow(false) }
                    val platformTransitionMutex = remember { Mutex() }
                    val platformTransitionScope = rememberCoroutineScope()
                    var platformTransitionActive by remember { mutableStateOf(false) }
                    val switchPlatform = { destination: AppDestination, action: () -> Unit ->
                        platformTransitionScope.launch {
                            platformTransitionMutex.withLock {
                                val from = navigator.currentDestination.value
                                if (!GameplayPlatformTransitionPolicy.crossesPlatformBoundary(
                                        from,
                                        destination
                                    )
                                ) {
                                    action()
                                    return@withLock
                                }
                                if (platformTransitionPlan.isImmediate && destination != AppDestination.GAMEPLAY) {
                                    action()
                                    return@withLock
                                }

                                val enteringGodot = destination == AppDestination.GAMEPLAY
                                platformTransitionColor = if (enteringGodot) {
                                    Color.White
                                } else {
                                    Color.Black
                                }
                                platformTransitionActive = true
                                try {
                                    platformTransitionAudioProgress.snapTo(
                                        platformTransitionAlpha.value
                                    )
                                    if (enteringGodot && !platformTransitionPlan.isImmediate) {
                                        val introRun = GameplayEntryIntroRun(
                                            key = UUID.randomUUID().toString(),
                                            completion = CompletableDeferred()
                                        )
                                        val audioFadeDuration =
                                            platformTransitionPlan.fadeInMillis +
                                                FUNDACION_ADO_INTRO_DURATION_MS.toInt()
                                        val audioFade = platformTransitionScope.launch {
                                            platformTransitionAudioProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(
                                                    durationMillis = audioFadeDuration,
                                                    easing = LinearEasing
                                                )
                                            )
                                        }
                                        platformTransitionAlpha.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(
                                                durationMillis = platformTransitionPlan.fadeInMillis,
                                                easing = FastOutSlowInEasing
                                            )
                                        )
                                        gameplayEntryIntro = introRun
                                        introRun.completion.await()
                                        audioFade.join()
                                    } else {
                                        val audioFade = platformTransitionScope.launch {
                                            platformTransitionAudioProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(
                                                    durationMillis = platformTransitionPlan.fadeInMillis,
                                                    easing = FastOutSlowInEasing
                                                )
                                            )
                                        }
                                        platformTransitionAlpha.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(
                                                durationMillis = platformTransitionPlan.fadeInMillis,
                                                easing = FastOutSlowInEasing
                                            )
                                        )
                                        audioFade.join()
                                    }
                                    if (enteringGodot) gameplayLaunchEnded.value = false
                                    action()
                                    withFrameNanos { }
                                    withFrameNanos { }
                                    if (enteringGodot) {
                                        // Keep the cover visible until this session has mounted.
                                        // A failure or navigation away must also release the cover.
                                        combine(
                                            godotGameHost.gameplayReadiness,
                                            godotGameHost.initializationError,
                                            navigator.currentDestination,
                                            gameplayLaunchEnded
                                        ) { ready, error, current, ended ->
                                            ready || error != null || ended || current != AppDestination.GAMEPLAY
                                        }.first { it }
                                        withFrameNanos { }
                                        withFrameNanos { }
                                    }
                                    if (!enteringGodot && platformTransitionPlan.coverHoldMillis > 0L) {
                                        delay(platformTransitionPlan.coverHoldMillis)
                                    }
                                    val revealFadeMillis = if (enteringGodot) {
                                        platformTransitionPlan.fadeOutMillis * 3 / 2
                                    } else {
                                        platformTransitionPlan.fadeOutMillis
                                    }
                                    val revealEasing = if (enteringGodot) {
                                        LinearEasing
                                    } else {
                                        FastOutSlowInEasing
                                    }
                                    val audioFadeOut = platformTransitionScope.launch {
                                        platformTransitionAudioProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(
                                                durationMillis = revealFadeMillis,
                                                easing = revealEasing
                                            )
                                        )
                                    }
                                    platformTransitionAlpha.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(
                                            durationMillis = revealFadeMillis,
                                            easing = revealEasing
                                        )
                                    )
                                    audioFadeOut.join()
                                    if (enteringGodot) {
                                        // Keep the intro's final frame over Godot until
                                        // the reveal fade has fully exposed the game.
                                        gameplayEntryIntro = null
                                    }
                                } finally {
                                    withContext(NonCancellable) {
                                        gameplayEntryIntro = null
                                        platformTransitionAlpha.snapTo(0f)
                                        platformTransitionAudioProgress.snapTo(0f)
                                        audioController.setPlatformTransitionProgress(0f)
                                        platformTransitionActive = false
                                    }
                                }
                            }
                        }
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
                    var pendingGameplayRoute by remember {
                        mutableStateOf<AppRoute.Gameplay?>(null)
                    }
                    LaunchedEffect(appDestination, appRoute) {
                        audioController.setDestination(audioDestinationFor(appDestination, appRoute))
                    }
                    var cupController by appExecutionState.cupControllerState
                    val screenScope = remember(screenSessions, appDestination) {
                        screenSessions.activate(appDestination)
                        checkNotNull(screenSessions.currentScope)
                    }
                    val individualPlaceProgression =
                        appExecutionState.individualPlaceProgression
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
                            switchPlatform(AppDestination.GAMEPLAY) {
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
                    }
                    val requestPreparedGameplay = { route: AppRoute.Gameplay ->
                        if (pendingGameplayRoute == null) {
                            pendingGameplayRoute = route
                            requestIndividualGameplay(route)
                        }
                    }
                    LaunchedEffect(appDestination) {
                        if (appDestination == AppDestination.GAMEPLAY) {
                            pendingGameplayRoute = null
                        }
                    }
                    val performBackImmediately: () -> Unit = {
                        val pendingRoute = pendingGameplayRoute
                        if (pendingRoute != null) {
                            pendingGameplayRoute = null
                            if (pendingRoute.context.flow == GameFlow.MULTIPLAYER) {
                                cupController?.cancel()
                                cupController = null
                            }
                        }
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
                    val requestBack: () -> Unit = {
                        if (navigator.currentDestination.value == AppDestination.GAMEPLAY) {
                            val destination = navigator.snapshot().backStack.lastOrNull()
                                ?: AppDestination.HOME
                            switchPlatform(destination, performBackImmediately)
                        } else {
                            performBackImmediately()
                        }
                        Unit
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
                        val gameId = snapshot.roundGameIds.firstOrNull()
                            ?: error("A cup gameplay route requires at least one selected minigame.")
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
                                currentRound = 1,
                                totalRounds = snapshot.roundGameIds.size,
                                seed = snapshot.sessionId.hashCode().toLong(),
                                roundGameIds = snapshot.roundGameIds
                            )
                        )
                    }
                    val requestGameplayResult = { result: GameResult ->
                        val gameplayContext =
                            (navigator.currentRoute.value as? AppRoute.Gameplay)?.context
                        if (gameplayContext != null &&
                            gameplayContext.sessionId == result.sessionId &&
                            gameplayContext.gameId == result.gameId
                        ) {
                            gameplayLaunchEnded.value = true
                            val returnDestination = when (gameplayContext.flow) {
                                GameFlow.INDIVIDUAL ->
                                    GameplayReturnPolicy.destinationFor(GameFlow.INDIVIDUAL)
                                GameFlow.MULTIPLAYER -> if (
                                    result.status == mx.tec.a01739511.aprendizajevial.core.minigames.GameResultStatus.COMPLETED
                                ) {
                                    GameplayReturnPolicy.destinationFor(GameFlow.MULTIPLAYER)
                                } else {
                                    AppDestination.HOME
                                }
                            }
                            switchPlatform(returnDestination) {
                                if (gameplayContext.flow == GameFlow.INDIVIDUAL) {
                                    individualPlaceProgression.acceptResult(gameplayContext, result)
                                    performBackImmediately()
                                } else {
                                    val cup = cupController
                                    val accepted = cup != null &&
                                        cup.session.sessionId == result.sessionId &&
                                        cup.acceptFinalResult(result)
                                    if (accepted) {
                                        when (cup?.snapshot()?.phase) {
                                            CupPhase.GAMEPLAY -> Unit
                                            CupPhase.COMPLETE -> {
                                                cupController = null
                                                requestRouteReplacement(
                                                    AppRoute.Standard(returnDestination)
                                                )
                                            }
                                            CupPhase.CANCELLED,
                                            CupPhase.ERROR -> {
                                                cupController = null
                                                requestRoot()
                                            }
                                            null -> {
                                                cupController = null
                                                requestRouteReplacement(
                                                    AppRoute.Standard(returnDestination)
                                                )
                                            }
                                        }
                                    } else {
                                        Log.e(
                                            "GodotGameHost",
                                            "Godot cup result was rejected; leaving gameplay to avoid a blank surface. " +
                                                "session=${result.sessionId}, game=${result.gameId}."
                                        )
                                        cupController = null
                                        requestRouteReplacement(
                                            AppRoute.Standard(returnDestination)
                                        )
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
                    LaunchedEffect(homePrepared) {
                        if (!homePrepared) return@LaunchedEffect

                        // Let Android present its first native frame before
                        // Godot starts its low-priority initialization worker.
                        // Engine setup must never occupy the UI thread.
                        withFrameNanos { }
                        delay(120)
                        val started = GodotGameHostProcess.prepareForGameplay(
                            activity = this@MainActivity,
                            registry = godotRegistry,
                            onDiagnostic = { message -> Log.d("GodotGameHost", message) }
                        )
                        if (!started) {
                            Log.w("GodotGameHost", "Godot prewarm could not be started.")
                        }
                    }
                    var multiplayerPlayers by rememberSaveable { mutableStateOf(2) }
                    var multiplayerTeams by rememberSaveable { mutableStateOf(false) }
                    var multiplayerRounds by rememberSaveable { mutableStateOf(2) }
                    var selectedMiniGameIds by rememberSaveable {
                        mutableStateOf(
                            intent.getStringArrayListExtra(EXTRA_DIAGNOSTIC_SELECTED_MINIGAMES)
                                ?.toList()
                                .orEmpty()
                        )
                    }
                    var multiplayerPlayerNames by rememberSaveable {
                        mutableStateOf(defaultMultiplayerPlayerNames())
                    }
                    var overlay by rememberSaveable { mutableStateOf(AppOverlay.NONE) }
                    BackHandler(enabled = appDestination != AppDestination.HOME || overlay != AppOverlay.NONE) {
                        if (platformTransitionActive) return@BackHandler
                        if (overlay != AppOverlay.NONE) {
                            overlay = AppOverlay.NONE
                        } else if (
                            cupController != null &&
                                appDestination == AppDestination.GAMEPLAY
                        ) {
                            switchPlatform(AppDestination.HOME) {
                                cupController?.cancel()
                                cupController = null
                                multiplayerPlayers = 2
                                multiplayerTeams = false
                                multiplayerRounds = 2
                                multiplayerPlayerNames = defaultMultiplayerPlayerNames()
                                selectedMiniGameIds = emptyList()
                                requestRoot()
                            }
                        } else {
                            requestBack()
                        }
                    }
                    val resetMultiplayerSetup = {
                        cupController?.cancel()
                        cupController = null
                        multiplayerPlayers = 2
                        multiplayerTeams = false
                        multiplayerRounds = 2
                        multiplayerPlayerNames = defaultMultiplayerPlayerNames()
                        selectedMiniGameIds = emptyList()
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
                                multiplayerPlayerNames = multiplayerPlayerNames,
                                selectedMiniGameIds = selectedMiniGameIds,
                                musicEnabled = musicEnabled,
                                gameplayPending = pendingGameplayRoute != null,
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
                                onPlayerNamesChange = { names ->
                                    multiplayerPlayerNames = ArrayList(names.take(4))
                                },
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
                                        totalRounds = multiplayerRounds,
                                        playerNames = multiplayerPlayerNames.take(multiplayerPlayers)
                                    )
                                    val newCup = runCatching {
                                        CupFlowController.start(
                                            sessionId = "cup-${UUID.randomUUID()}",
                                            configuration = configuration,
                                            roundGameIds = selectedMiniGameIds
                                        )
                                    }.getOrNull()
                                    cupController = newCup
                                    if (newCup != null) {
                                        requestPreparedGameplay(
                                            multiplayerGameplayRoute(newCup)
                                        )
                                    }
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
                                onIndividualGameplay = requestPreparedGameplay,
                                individualPlaceProgression = individualPlaceProgression,
                                onInfo = { overlay = AppOverlay.INFO },
                                onLogin = { overlay = AppOverlay.LOGIN },
                                onOverlayDismiss = { overlay = AppOverlay.NONE },
                                onMusicToggle = {
                                    val enabled = audioController.toggleMusic()
                                    val saved = audioPreferences.edit()
                                        .putBoolean(MUSIC_ENABLED_KEY, enabled)
                                        .commit()
                                    if (!saved) {
                                        Log.e("AudioPreferences", "Could not persist music enabled state.")
                                    }
                                },
                                onAnimationProfileChanged = audioController::setAnimationProfile,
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
                    GodotGameplayHost(
                                route = appRoute,
                                onResult = requestGameplayResult,
                                registry = godotRegistry,
                                onLaunchFailure = { gameplayLaunchEnded.value = true }
                    )
                    if (platformTransitionActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = platformTransitionAlpha.value }
                                .background(platformTransitionColor)
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes
                                                .forEach { it.consume() }
                                        }
                                    }
                                }
                                .testTag("gameplay-platform-transition-fade")
                        ) {
                            gameplayEntryIntro?.let { introRun ->
                                FundacionAdoIntroCanvas(
                                    modifier = Modifier.fillMaxSize(),
                                    holdFinalArtwork = true,
                                    restartKey = introRun.key,
                                    onFinished = { introRun.completion.complete(Unit) }
                                )
                            }
                        }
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
        const val AUDIO_PREFERENCES_NAME = "aprendizaje_vial_audio"
        const val MUSIC_ENABLED_KEY = "music_enabled"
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
