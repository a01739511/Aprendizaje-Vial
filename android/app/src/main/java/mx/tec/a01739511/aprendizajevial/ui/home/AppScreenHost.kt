package mx.tec.a01739511.aprendizajevial.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.delay
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cup.CupFlowSnapshot
import mx.tec.a01739511.aprendizajevial.core.cup.CupPodiumData
import mx.tec.a01739511.aprendizajevial.core.minigames.DefaultMiniGameCatalogRepository
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import mx.tec.a01739511.aprendizajevial.core.multiplayer.DefaultMultiplayerSetupCatalogRepository
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupCatalog
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.navigation.DestinationTransitionPolicy
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.podium.DefaultPodiumCatalogRepository
import mx.tec.a01739511.aprendizajevial.core.podium.PodiumCatalog
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.navigation.DestinationContentState
import mx.tec.a01739511.aprendizajevial.core.minigames.GameResult
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.ui.home.map.DefaultRoadMapWarmupRepository
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapConfiguration
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPresentationState
import mx.tec.a01739511.aprendizajevial.ui.home.map.RoadMapRegion
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.store.DefaultStoreCatalogRepository
import mx.tec.a01739511.aprendizajevial.core.store.StoreCatalog
import mx.tec.a01739511.aprendizajevial.core.warmup.AppWarmupLifecycle
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState

/**
 * Composes the application's destination and overlay layer in one reusable host.
 *
 * Destination state is retained while the destination is outside composition so
 * screens can safely keep their existing [androidx.compose.runtime.saveable.rememberSaveable]
 * state during navigation.
 */
@Composable
fun AppScreenHost(
    destination: AppDestination,
    runtime: AppRuntime,
    screenScope: TaskScope,
    homeVisible: Boolean,
    multiplayerPlayers: Int,
    multiplayerTeams: Boolean,
    multiplayerRounds: Int,
    selectedMiniGameIds: List<String>,
    musicEnabled: Boolean,
    overlay: AppOverlay,
    onMultiplayerBack: () -> Unit,
    onMultiplayerNext: (Int, Boolean, Int) -> Unit,
    onPlayersChange: (Int) -> Unit,
    onTeamsChange: (Boolean) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onMiniGameBack: () -> Unit,
    onSelectedMiniGameIdsChange: (List<String>) -> Unit,
    onMiniGamePlay: () -> Unit,
    onPodiumHome: () -> Unit,
    onStoreBack: () -> Unit,
    onIndividualBack: () -> Unit,
    onHomeIndividual: () -> Unit,
    onHomeMultiplayer: () -> Unit,
    onHomeStore: () -> Unit,
    onInfo: () -> Unit,
    onLogin: () -> Unit,
    onOverlayDismiss: () -> Unit,
    onMusicToggle: () -> Unit,
    onAnimationProfileChanged: (mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile) -> Unit = {},
    modifier: Modifier = Modifier,
    route: AppRoute = AppRoute.forDestination(destination),
    onDestinationContentStateChanged: (DestinationContentState) -> Unit = {},
    onIndividualMapPresentationStateChanged: (IndividualMapPresentationState) -> Unit = {},
    onIndividualGameplay: (AppRoute.Gameplay) -> Unit = {},
    onGameplayResult: (GameResult) -> Unit = {},
    onGameplayFinish: () -> Unit = {},
    cupSnapshot: CupFlowSnapshot? = null,
    onCupRecapContinue: () -> Unit = {},
    cupPodium: CupPodiumData? = null,
    individualPlaceProgression: IndividualPlaceProgression? = null
) {
    val stateHolder = rememberSaveableStateHolder()
    val context = LocalContext.current
    val animationProfile = AnimationProfileProvider.rememberCurrent(context)
    LaunchedEffect(animationProfile) {
        onAnimationProfileChanged(animationProfile)
    }
    var previousDestination by remember { mutableStateOf(destination) }
    var homeReentrySignal by remember { mutableStateOf(0L) }
    var randomMiniGamesVisible by remember(destination) { mutableStateOf(false) }
    LaunchedEffect(destination, homeVisible) {
        if (
            destination == AppDestination.HOME &&
                homeVisible &&
                previousDestination != AppDestination.HOME
        ) {
            homeReentrySignal += 1L
        }
        previousDestination = destination
    }
    val returningHome =
        destination == AppDestination.HOME &&
            homeVisible &&
            previousDestination != AppDestination.HOME
    val effectiveHomeReentrySignal = homeReentrySignal + if (returningHome) 1L else 0L
    val warmupLifecycle = remember(runtime.warmupCoordinator) {
        AppWarmupLifecycle(runtime.warmupCoordinator)
    }
    val storeCatalogRepository = remember(runtime) {
        DefaultStoreCatalogRepository(runtime.cacheFor<StoreCatalog>())
    }
    val multiplayerSetupCatalogRepository = remember(runtime) {
        DefaultMultiplayerSetupCatalogRepository(runtime.cacheFor<MultiplayerSetupCatalog>())
    }
    val miniGameCatalogRepository = remember(runtime) {
        DefaultMiniGameCatalogRepository(runtime.cacheFor<MiniGameCatalog>())
    }
    val podiumCatalogRepository = remember(runtime) {
        DefaultPodiumCatalogRepository(runtime.cacheFor<PodiumCatalog>())
    }
    val miniGameArtworkRepository = remember(runtime, context) {
        MiniGameArtworkWarmupRepository(
            resources = context.resources,
            cache = runtime.cacheFor<Bitmap>()
        )
    }
    val individualMapWarmupRepository = remember(runtime) {
        DefaultRoadMapWarmupRepository(
            source = IndividualMapConfiguration.source(),
            cache = runtime.cacheFor<RoadMapRegion>()
        )
    }
    LaunchedEffect(
        runtime,
        storeCatalogRepository,
        multiplayerSetupCatalogRepository,
        miniGameCatalogRepository,
        podiumCatalogRepository,
        miniGameArtworkRepository,
        individualMapWarmupRepository
    ) {
        // Registration is intentionally inert until Home's first visible
        // frame enables the coordinator. It does not expose hidden screens.
        runtime.warmupCoordinator.submit(storeCatalogRepository.warmupSpec())
        runtime.warmupCoordinator.submit(multiplayerSetupCatalogRepository.warmupSpec())
        runtime.warmupCoordinator.submit(miniGameCatalogRepository.warmupSpec())
        runtime.warmupCoordinator.submit(miniGameArtworkRepository.warmupSpec())
        runtime.warmupCoordinator.submit(podiumCatalogRepository.warmupSpec())
        runtime.warmupCoordinator.submit(
            individualMapWarmupRepository.warmupSpec(IndividualMapConfiguration.regionIds)
        )
    }
    LaunchedEffect(destination, runtime.warmupCoordinator) {
        if (destination == AppDestination.INDIVIDUAL_MAP) {
            // Visible region requests own the map's foreground work. Cancel
            // only the background whole-map preparation when entering it.
            runtime.warmupCoordinator.cancel(AppDestination.INDIVIDUAL_MAP)
        }
    }
    LaunchedEffect(destination, runtime.performanceMonitor) {
        val presentedAtNanos = System.nanoTime()
        runtime.performanceMonitor.screenPresented(
            destination = destination.name,
            timestampNanos = presentedAtNanos
        )
        runtime.navigationDiagnosticRecorder.screenPresented(
            destination = destination.name,
            timestampNanos = presentedAtNanos
        )
    }
    LaunchedEffect(destination, homeVisible, warmupLifecycle) {
        if (destination == AppDestination.HOME && homeVisible) {
            withFrameNanos { }
            warmupLifecycle.onHomeVisibleFrame()
        }
    }
    val destinationContentState = rememberDestinationContentState(
        destination = destination,
        coordinator = runtime.warmupCoordinator
    )
    LaunchedEffect(destinationContentState) {
        onDestinationContentStateChanged(destinationContentState)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        AppBackgroundLayer(
            destination = destination,
            homeVisible = homeVisible,
            animationProfile = animationProfile,
            homeReentrySignal = effectiveHomeReentrySignal,
            runtime = runtime
        )

        val transitionPolicy = remember(destination, animationProfile) {
            DestinationTransitionPolicy.forDestination(destination, animationProfile)
        }

        val destinationContent: @Composable () -> Unit = {
            AppScreenStateProvider(
            stateHolder = stateHolder,
            key = destination.name
            ) {
            val destinationAlpha = remember(destination) { Animatable(0f) }
            LaunchedEffect(destination) {
                if (transitionPolicy.snapsToFinalState) {
                    destinationAlpha.snapTo(1f)
                } else {
                    destinationAlpha.snapTo(0f)
                    destinationAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(transitionPolicy.fadeInDurationMillis)
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = destinationAlpha.value }
                    .testTag("destination-content")
                    .semantics {
                        stateDescription = destinationContentState.name
                    }
            ) {
                when (destination) {
                    AppDestination.MULTIPLAYER_SETUP -> MultiplayerSetupDestinationContent(
                        players = multiplayerPlayers,
                        teams = multiplayerTeams,
                        rounds = multiplayerRounds,
                        setupCatalog = multiplayerSetupCatalogRepository.read(),
                        miniGameCatalog = miniGameCatalogRepository.read(),
                        onNext = onMultiplayerNext,
                        onPlayersChange = onPlayersChange,
                        onTeamsChange = onTeamsChange,
                        onRoundsChange = onRoundsChange,
                        onConfigurationReady = {}
                    )

                    AppDestination.MINIGAMES -> MiniGameListDestinationContent(
                        players = multiplayerPlayers,
                        teams = multiplayerTeams,
                        rounds = multiplayerRounds,
                        setupCatalog = multiplayerSetupCatalogRepository.read(),
                        catalog = miniGameCatalogRepository.read(),
                        artworkProvider = miniGameArtworkRepository,
                        onBack = onMiniGameBack,
                        musicEnabled = musicEnabled,
                        onMusicToggle = onMusicToggle,
                        selectedMiniGameIds = selectedMiniGameIds,
                        onSelectedMiniGameIdsChange = onSelectedMiniGameIdsChange,
                        onPlay = onMiniGamePlay,
                        renderSharedShell = false,
                        animationProfile = animationProfile,
                        onRandomScreenVisibilityChanged = { visible ->
                            randomMiniGamesVisible = visible
                        }
                    )

                    AppDestination.GAMEPLAY -> GodotGameplayHost(
                        route = route,
                        onResult = onGameplayResult,
                        onFinish = onGameplayFinish
                    )

                    AppDestination.RECAP -> if (
                        cupSnapshot != null &&
                            route is AppRoute.Recap &&
                            route.sessionId == cupSnapshot.sessionId
                    ) {
                        CupRecapScreen(
                            snapshot = cupSnapshot,
                            onContinue = onCupRecapContinue
                        )
                    } else {
                        RecapRoutePlaceholder(route)
                    }

                    AppDestination.PODIUM -> PodiumScreen(
                        players = multiplayerPlayers,
                        teams = multiplayerTeams,
                        rounds = multiplayerRounds,
                        catalog = podiumCatalogRepository.read(),
                        podiumData = cupPodium,
                        onHome = onPodiumHome
                    )

                    AppDestination.STORE -> StoreScreen(
                        onBack = onStoreBack,
                        musicEnabled = musicEnabled,
                        onMusicToggle = onMusicToggle,
                        animationProfile = animationProfile,
                        catalog = storeCatalogRepository.read()
                    )

                    AppDestination.INDIVIDUAL_MAP -> IndividualMapScreen(
                        onBack = onIndividualBack,
                        runtime = runtime,
                        taskScope = screenScope,
                        musicEnabled = musicEnabled,
                        onMusicToggle = onMusicToggle,
                        onPresentationStateChanged = onIndividualMapPresentationStateChanged,
                        onIndividualGameplay = onIndividualGameplay,
                        placeProgression = individualPlaceProgression
                    )

                    AppDestination.HOME -> AprendizajeVialHome(
                        showBackground = false,
                        showCorners = false,
                        showSideUtilities = false,
                        onIndividualClick = onHomeIndividual,
                        onMultiplayerClick = onHomeMultiplayer,
                        onStoreClick = onHomeStore,
                        onInfoClick = onInfo,
                        onLoginClick = onLogin,
                        musicEnabled = musicEnabled,
                        onMusicToggle = onMusicToggle
                    )
                }

                when (overlay) {
                    AppOverlay.INFO -> FundacionAdoInfoPopup(
                        onDismiss = onOverlayDismiss,
                        animationProfile = animationProfile
                    )
                    AppOverlay.LOGIN -> LoginPopup(onDismiss = onOverlayDismiss)
                    AppOverlay.NONE -> Unit
                }
            }
        }
        }

        val sharedShellSpec = when (destination) {
            AppDestination.MULTIPLAYER_SETUP,
            AppDestination.MINIGAMES -> multiplayerSetupShellSpec(destination)
            else -> null
        }
        if (sharedShellSpec != null) {
            MultiplayerSetupShell(
                spec = sharedShellSpec,
                onBack = when (sharedShellSpec.backDestination) {
                    AppDestination.HOME -> onMultiplayerBack
                    AppDestination.MULTIPLAYER_SETUP -> onMiniGameBack
                    else -> error(
                        "Unexpected shared multiplayer shell back destination: " +
                            sharedShellSpec.backDestination
                    )
                },
                musicEnabled = musicEnabled,
                onMusicToggle = onMusicToggle,
                animationProfile = animationProfile,
                showChrome = destination != AppDestination.MINIGAMES || !randomMiniGamesVisible
            ) {
                destinationContent()
            }
        } else {
            destinationContent()
        }
    }
}

@Composable
private fun rememberDestinationContentState(
    destination: AppDestination,
    coordinator: ScreenWarmupCoordinator
): DestinationContentState {
    val warmupKey = destinationWarmupKey(destination)
    var warmupState by remember(destination, coordinator) {
        androidx.compose.runtime.mutableStateOf(warmupKey?.let(coordinator::state))
    }

    LaunchedEffect(destination, coordinator, warmupKey) {
        if (warmupKey == null) return@LaunchedEffect

        while (true) {
            val current = coordinator.state(warmupKey)
            if (warmupState != current) {
                warmupState = current
            }
            if (current == WarmupState.READY ||
                current == WarmupState.FAILED ||
                current == WarmupState.CANCELLED
            ) {
                break
            }
            delay(16L)
        }
    }

    return when {
        warmupKey == null -> DestinationContentState.SHELL_VISIBLE
        warmupState == WarmupState.READY -> DestinationContentState.READY
        warmupState == WarmupState.FAILED -> DestinationContentState.FAILED
        else -> DestinationContentState.LOADING
    }
}

private fun destinationWarmupKey(destination: AppDestination): TaskKey? = when (destination) {
    AppDestination.MULTIPLAYER_SETUP -> TaskKey("multiplayer:setup:catalog")
    AppDestination.MINIGAMES -> TaskKey("minigames:catalog")
    AppDestination.PODIUM -> TaskKey("podium:catalog")
    AppDestination.STORE -> TaskKey("store:catalog")
    AppDestination.GAMEPLAY,
    AppDestination.RECAP -> null
    AppDestination.HOME,
    AppDestination.INDIVIDUAL_MAP -> null
}

@Composable
private fun RecapRoutePlaceholder(route: AppRoute) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recap-route")
            .semantics {
                stateDescription = if (route is AppRoute.Recap) {
                    "recap:${route.sessionId}"
                } else {
                    "recap"
                }
            }
    )
}

/** Shared visual shell; destination content is the only keyed subtree. */
@Composable
private fun AppBackgroundLayer(
    destination: AppDestination,
    homeVisible: Boolean,
    animationProfile: mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile,
    homeReentrySignal: Long,
    runtime: AppRuntime
) {
    // Keep this layer mounted across destination changes. The alpha hides it
    // over the map without disposing the icon bitmaps or animation state.
    AprendizajeVialBackground(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (destination == AppDestination.INDIVIDUAL_MAP) 0f else 1f)
            .testTag("app-background-layer"),
        animatePattern = homeVisible,
        showFocusMask = homeVisible && destination == AppDestination.HOME,
        showCorners = homeVisible && destination == AppDestination.HOME,
        animationProfile = animationProfile,
        homeReentrySignal = homeReentrySignal,
        patternDiagnosticRecorder = runtime.patternDiagnosticRecorder,
        diagnosticScreen = destination.name
    )
}

/** Exposes the state-retention boundary for focused Compose instrumentation tests. */
@Composable
fun AppScreenStateProvider(
    key: String,
    content: @Composable () -> Unit
) {
    AppScreenStateProvider(
        stateHolder = rememberSaveableStateHolder(),
        key = key,
        content = content
    )
}

@Composable
private fun AppScreenStateProvider(
    stateHolder: SaveableStateHolder,
    key: String,
    content: @Composable () -> Unit
) {
    stateHolder.SaveableStateProvider(key = key, content = content)
}
