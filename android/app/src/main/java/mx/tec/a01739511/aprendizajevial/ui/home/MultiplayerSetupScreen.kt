package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfileProvider
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationToken
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionDirection
import mx.tec.a01739511.aprendizajevial.core.animation.PopupTransitionSpec
import mx.tec.a01739511.aprendizajevial.core.cup.CupRoundSelector
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameDefinition
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameSelectionState
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupConfiguration
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerSetupCatalog
import mx.tec.a01739511.aprendizajevial.core.multiplayer.configureMultiplayerGame
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRedDark
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics
import mx.tec.a01739511.aprendizajevial.ui.theme.chromeEdgeInset

private val SetupFont = FontFamily.SansSerif
private val SetupGreenDark = Color(0xFF1F6E2B)
private val TabletSetupCardRadius = 24.dp
private val TabletSetupBorderWidth = 2.dp
private val TabletSetupReferenceWidth = 1280.dp

private fun setupCardShape(compact: Boolean, viewportWidth: Dp): RoundedCornerShape {
    val radius = if (compact) {
        TabletSetupCardRadius.value *
            (viewportWidth.value / TabletSetupReferenceWidth.value).coerceIn(.5f, 1f)
    } else {
        TabletSetupCardRadius.value
    }
    return RoundedCornerShape(radius.dp)
}

private fun setupBorderWidth(compact: Boolean, viewportWidth: Dp): Dp =
    if (compact) {
        (TabletSetupBorderWidth.value *
            (viewportWidth.value / TabletSetupReferenceWidth.value).coerceIn(.5f, 1f)).dp
    } else {
        TabletSetupBorderWidth
    }

data class MultiplayerSetupShellSpec(
    val title: String,
    val backDestination: AppDestination,
    val shellId: String = "multiplayer-setup-shell",
    val musicButtonId: String = "multiplayer-music-toggle",
    val titleSlotId: String = "multiplayer-setup-title-slot",
    val titleFadeToken: AnimationToken = AnimationTokens.ContentFadeIn
)

fun multiplayerSetupShellSpec(destination: AppDestination): MultiplayerSetupShellSpec = when (destination) {
    AppDestination.MULTIPLAYER_SETUP -> MultiplayerSetupShellSpec(
        title = "CONFIGURACIÓN DE PARTIDA",
        backDestination = AppDestination.HOME
    )

    AppDestination.MINIGAMES -> MultiplayerSetupShellSpec(
        title = "SELECTOR DE MINIJUEGOS",
        backDestination = AppDestination.MULTIPLAYER_SETUP
    )

    else -> error("Shared multiplayer shell is not available for $destination")
}

@Composable
fun MultiplayerSetupShell(
    spec: MultiplayerSetupShellSpec,
    onBack: () -> Unit,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    animationProfile: AnimationProfile? = null,
    showChrome: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(spec.shellId)
    ) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        val chromeInset = responsive.chromeEdgeInset()
        val musicInset = if (responsive.isCompact) {
            chromeInset
        } else {
            maxOf(responsive.horizontalGutter / 2, responsive.bottomGutter)
        }
        val resolvedAnimationProfile = animationProfile
            ?: AnimationProfileProvider.rememberCurrent(LocalContext.current)

        content()

        if (showChrome) {
            SetupHeader(
                title = spec.title,
                titleSlotId = spec.titleSlotId,
                onBack = onBack,
                animationProfile = resolvedAnimationProfile,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(
                        start = chromeInset,
                        top = chromeInset,
                        end = chromeInset
                    )
                    .testTag("setup-header"),
                compact = responsive.isCompact
            )

            MusicToggleButton(
                musicEnabled = musicEnabled,
                onMusicToggle = onMusicToggle,
                animationProfile = resolvedAnimationProfile,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = musicInset, bottom = musicInset)
                    .size(responsive.utilityButtonSize)
                    .testTag(spec.musicButtonId),
                iconSize = if (responsive.isCompact) 30.dp else 42.dp
            )
        }
    }
}

@Composable
fun MultiplayerSetupScreen(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onBack: () -> Unit,
    onNext: (players: Int, teams: Boolean, rounds: Int) -> Unit,
    onPlayersChange: (Int) -> Unit,
    onTeamsChange: (Boolean) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onConfigurationReady: (MultiplayerSetupConfiguration) -> Unit = {},
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    modifier: Modifier = Modifier,
    setupCatalog: MultiplayerSetupCatalog = MultiplayerSetupCatalog.default(),
    miniGameCatalog: MiniGameCatalog = MiniGameCatalog.default(),
    animationProfile: AnimationProfile? = null,
    playerNames: List<String> = listOf("Jugador 1", "Jugador 2", "Jugador 3", "Jugador 4"),
    onPlayerNamesChange: (List<String>) -> Unit = {}
) {
    val resolvedAnimationProfile = animationProfile
        ?: AnimationProfileProvider.rememberCurrent(LocalContext.current)

    MultiplayerSetupShell(
        spec = multiplayerSetupShellSpec(AppDestination.MULTIPLAYER_SETUP),
        onBack = onBack,
        musicEnabled = musicEnabled,
        onMusicToggle = onMusicToggle,
        animationProfile = resolvedAnimationProfile,
        modifier = modifier
    ) {
        MultiplayerSetupDestinationContent(
            players = players,
            teams = teams,
            rounds = rounds,
            onNext = onNext,
            onPlayersChange = onPlayersChange,
            onTeamsChange = onTeamsChange,
            onRoundsChange = onRoundsChange,
            onConfigurationReady = onConfigurationReady,
            setupCatalog = setupCatalog,
            miniGameCatalog = miniGameCatalog,
            animationProfile = resolvedAnimationProfile,
            playerNames = playerNames,
            onPlayerNamesChange = onPlayerNamesChange
        )
    }
}

@Composable
internal fun MultiplayerSetupDestinationContent(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onNext: (Int, Boolean, Int) -> Unit,
    onPlayersChange: (Int) -> Unit,
    onTeamsChange: (Boolean) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onConfigurationReady: (MultiplayerSetupConfiguration) -> Unit = {},
    setupCatalog: MultiplayerSetupCatalog,
    miniGameCatalog: MiniGameCatalog,
    animationProfile: AnimationProfile? = null,
    playerNames: List<String> = listOf("Jugador 1", "Jugador 2", "Jugador 3", "Jugador 4"),
    onPlayerNamesChange: (List<String>) -> Unit = {}
) {
    val resolvedAnimationProfile = animationProfile
        ?: AnimationProfileProvider.rememberCurrent(LocalContext.current)
    val teamPlayerCounts = setupCatalog.playerCounts.filter { playerCount ->
        miniGameCatalog.games.any { game -> game.supports(playerCount, teams = true) }
    }
    val allowTeams = MultiplayerMode.TEAMS in setupCatalog.modes && teamPlayerCounts.isNotEmpty()
    val safeTeams = teams && allowTeams
    val availablePlayerCounts = setupCatalog.playerCounts.filter { playerCount ->
        miniGameCatalog.games.any { game -> game.supports(playerCount, teams = safeTeams) }
    }
    val safePlayers = availablePlayerCounts.minByOrNull { abs(it - players) } ?: players
    LaunchedEffect(teams, allowTeams, players, safePlayers) {
        if (teams && !allowTeams) onTeamsChange(false)
        if (players != safePlayers) onPlayersChange(safePlayers)
    }
    val availableRoundOptions = roundOptionsFor(
        miniGameCount = miniGameCatalog.games.count { game ->
            game.supports(safePlayers, safeTeams)
        },
        setupCatalog = setupCatalog
    )
    val safeRounds = availableRoundOptions.minByOrNull { abs(it - rounds) } ?: 1
    LaunchedEffect(rounds, safeRounds) {
        if (rounds != safeRounds) onRoundsChange(safeRounds)
    }

    MultiplayerSetupContent(
        players = safePlayers,
        teams = safeTeams,
        availablePlayerCounts = availablePlayerCounts,
        allowTeams = allowTeams,
        safeRounds = safeRounds,
        availableRoundOptions = availableRoundOptions,
        onNext = onNext,
        onPlayersChange = onPlayersChange,
        onTeamsChange = onTeamsChange,
        onRoundsChange = onRoundsChange,
        onConfigurationReady = onConfigurationReady,
        setupCatalog = setupCatalog,
        animationProfile = resolvedAnimationProfile,
        playerNames = playerNames,
        onPlayerNamesChange = onPlayerNamesChange
    )
}

@Composable
private fun MultiplayerSetupContent(
    players: Int,
    teams: Boolean,
    availablePlayerCounts: List<Int>,
    allowTeams: Boolean,
    safeRounds: Int,
    availableRoundOptions: List<Int>,
    onNext: (Int, Boolean, Int) -> Unit,
    onPlayersChange: (Int) -> Unit,
    onTeamsChange: (Boolean) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onConfigurationReady: (MultiplayerSetupConfiguration) -> Unit,
    setupCatalog: MultiplayerSetupCatalog,
    animationProfile: AnimationProfile,
    playerNames: List<String>,
    onPlayerNamesChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPlayerNamesDialog by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxSize().testTag("multiplayer-setup-root")) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        val setupLayout = multiplayerSetupLayout(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            compact = responsive.isCompact
        )
        val cardShape = setupCardShape(responsive.isCompact, maxWidth)
        val borderWidth = setupBorderWidth(responsive.isCompact, maxWidth)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (responsive.isCompact) {
                        Modifier.padding(top = 58.dp, bottom = 60.dp)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = if (responsive.isCompact) Alignment.Center else Alignment.TopCenter
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (responsive.isCompact) .92f else .89f)
                    .offset(y = if (responsive.isCompact) 0.dp else setupLayout.rowTop)
                    .testTag("setup-card-row"),
                horizontalArrangement = Arrangement.spacedBy(
                    setupLayout.cardGap,
                    Alignment.CenterHorizontally
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupChoiceCard(
                    title = "JUGADORES",
                    subtitle = "¿Cuántos van a jugar?",
                    subtitleAction = { showPlayerNamesDialog = true },
                    iconRes = R.drawable.setup_icon_players,
                    patternRes = R.drawable.setup_pattern_players,
                    headerColor = AdoRed,
                    patternTint = AdoRedDark,
                    width = setupLayout.cardWidth,
                    height = setupLayout.cardHeight,
                    compact = responsive.isCompact,
                    cardShape = cardShape,
                    borderWidth = borderWidth,
                    modifier = Modifier.testTag("setup-card-players")
                ) {
                    PlayerSelector(
                        value = players,
                        onValueChange = onPlayersChange,
                        options = availablePlayerCounts,
                        animationProfile = animationProfile,
                        compact = responsive.isCompact,
                        cardShape = cardShape,
                        borderWidth = borderWidth
                    )
                }
                SetupChoiceCard(
                    title = "EQUIPOS",
                    subtitle = "¿Se juega por equipos?",
                    iconRes = R.drawable.setup_icon_teams,
                    patternRes = R.drawable.setup_pattern_teams,
                    headerColor = AdoPurpleDeep,
                    patternTint = AdoPurple,
                    width = setupLayout.cardWidth,
                    height = setupLayout.cardHeight,
                    compact = responsive.isCompact,
                    cardShape = cardShape,
                    borderWidth = borderWidth,
                    modifier = Modifier.testTag("setup-card-teams")
                ) {
                    TeamSelector(
                        value = teams,
                        onValueChange = onTeamsChange,
                        allowTeams = allowTeams,
                        animationProfile = animationProfile,
                        compact = responsive.isCompact,
                        cardShape = cardShape,
                        borderWidth = borderWidth
                    )
                }
                SetupChoiceCard(
                    title = "RONDAS",
                    subtitle = "¿Cuántas rondas?",
                    iconRes = R.drawable.setup_icon_rounds,
                    patternRes = R.drawable.setup_pattern_rounds,
                    headerColor = SetupGreenDark,
                    patternTint = AdoWhite,
                    patternAlpha = .14f,
                    width = setupLayout.cardWidth,
                    height = setupLayout.cardHeight,
                    compact = responsive.isCompact,
                    cardShape = cardShape,
                    borderWidth = borderWidth,
                    modifier = Modifier.testTag("setup-card-rounds")
                ) {
                    RoundsSelector(
                        value = safeRounds,
                        availableValues = availableRoundOptions,
                        onValueChange = onRoundsChange,
                        animationProfile = animationProfile,
                        compact = responsive.isCompact
                    )
                }
            }
        }

        ActionButton(
            label = "SIGUIENTE",
            background = AdoRed,
            onClick = {
                val mode = if (teams) MultiplayerMode.TEAMS else MultiplayerMode.NO_TEAMS
                val configuration = configureMultiplayerGame(
                    playerCount = players,
                    mode = mode,
                    totalRounds = safeRounds,
                    playerNames = playerNames.take(players),
                    onConfigured = onConfigurationReady
                )
                onNext(
                    configuration.playerCount,
                    configuration.mode == MultiplayerMode.TEAMS,
                    configuration.totalRounds
                )
            },
            modifier = if (responsive.isCompact) {
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = setupLayout.buttonTop)
                    .fillMaxWidth(.24f)
                    .height(responsive.controlHeight)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = setupLayout.buttonTop)
                    .fillMaxWidth(.28f)
                    .height(setupLayout.buttonHeight)
            }.testTag("setup-next"),
            compact = responsive.isCompact,
            borderWidth = borderWidth
        )
        if (showPlayerNamesDialog) {
            MultiplayerPlayerNamesDialog(
                playerCount = players,
                playerNames = playerNames,
                referenceCardWidth = setupLayout.cardWidth,
                viewportWidth = maxWidth,
                compact = responsive.isCompact,
                animationProfile = animationProfile,
                onDismiss = { showPlayerNamesDialog = false },
                onSave = { names ->
                    onPlayerNamesChange(names)
                    showPlayerNamesDialog = false
                }
            )
        }
    }
}

@Composable
private fun MultiplayerPlayerNamesDialog(
    playerCount: Int,
    playerNames: List<String>,
    referenceCardWidth: Dp,
    viewportWidth: Dp,
    compact: Boolean,
    animationProfile: AnimationProfile,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var draftNames by remember(playerNames, playerCount) {
        mutableStateOf(
            (0 until 4).map { index ->
                playerNames.getOrNull(index)
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?: "Jugador ${index + 1}"
            }
        )
    }
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp.dp - 32.dp)
        .coerceAtLeast(220.dp)
        .coerceAtMost(520.dp)
    val dialogWidth = if (compact) {
        minOf(
            maxOf(referenceCardWidth * 2.15f, viewportWidth * .74f),
            viewportWidth * .88f,
            760.dp
        )
    } else {
        minOf(
            maxOf(referenceCardWidth * 2.1f, viewportWidth * .60f),
            viewportWidth * .82f,
            860.dp
        )
    }
    val openingPlan = remember(animationProfile) {
        PopupTransitionSpec.plan(
            profile = animationProfile,
            direction = PopupTransitionDirection.OPEN
        )
    }
    val transitionProgress = remember(animationProfile) {
        Animatable(if (openingPlan.isImmediate) 1f else 0f)
    }
    LaunchedEffect(animationProfile, openingPlan) {
        if (openingPlan.isImmediate) {
            transitionProgress.snapTo(1f)
        } else {
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = openingPlan.animationSpec()
            )
        }
    }
    val dialogContentPadding = if (compact) 16.dp else 24.dp
    val dialogContentSpacing = if (compact) 10.dp else 14.dp
    val actionHorizontalPadding = if (compact) 10.dp else 14.dp
    val actionVerticalPadding = if (compact) 8.dp else 12.dp
    val visiblePlayerCount = playerCount.coerceIn(2, 4)
    val dialogShape = setupCardShape(compact, viewportWidth)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .width(dialogWidth)
                .heightIn(max = maxDialogHeight)
                .testTag("setup-player-names-dialog")
                .shadow(if (compact) 12.dp else 20.dp, dialogShape)
                .popupScaleFade(
                    progress = { transitionProgress.value },
                    initialScale = openingPlan.start.scale
                ),
            shape = dialogShape,
            color = AdoWhite,
            border = BorderStroke(setupBorderWidth(compact, viewportWidth), AdoWhite)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 58.dp else 72.dp)
                        .background(AdoRed),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.setup_pattern_players),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().alpha(.28f),
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.tint(AdoRedDark)
                    )
                    Text(
                        text = "NOMBRES DE JUGADORES",
                        color = AdoWhite,
                        fontFamily = SetupFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 18.sp else 22.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = dialogContentPadding)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dialogContentPadding),
                    verticalArrangement = Arrangement.spacedBy(dialogContentSpacing)
                ) {
                    Text(
                        text = "Así aparecerán durante la partida.",
                        color = AdoInk.copy(alpha = .75f),
                        fontFamily = SetupFont,
                        fontSize = if (compact) 12.sp else 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val rowCount = (visiblePlayerCount + 1) / 2
                    for (rowIndex in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (columnIndex in 0..1) {
                                val index = rowIndex * 2 + columnIndex
                                if (index < visiblePlayerCount) {
                                    OutlinedTextField(
                                        value = draftNames[index],
                                        onValueChange = { value ->
                                            draftNames = draftNames.toMutableList().also { updated ->
                                                updated[index] = value.take(18)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("setup-player-name-$index"),
                                        textStyle = LocalTextStyle.current.copy(color = Color.Black),
                                        label = {
                                            Text("Jugador ${index + 1}")
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Words,
                                            imeAction = if (index == visiblePlayerCount - 1) {
                                                ImeAction.Done
                                            } else {
                                                ImeAction.Next
                                            }
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.Black,
                                            unfocusedTextColor = Color.Black,
                                            focusedBorderColor = AdoRed,
                                            unfocusedBorderColor = AdoRed.copy(alpha = .58f),
                                            focusedLabelColor = AdoRed,
                                            unfocusedLabelColor = AdoInk.copy(alpha = .72f),
                                            cursorColor = AdoRed,
                                            focusedContainerColor = AdoWhite,
                                            unfocusedContainerColor = AdoWhite
                                        )
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CANCELAR",
                            color = AdoInk,
                            fontFamily = SetupFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 13.sp else 16.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .interactiveClickable(onClick = onDismiss)
                                .padding(
                                    horizontal = actionHorizontalPadding,
                                    vertical = actionVerticalPadding
                                )
                        )
                        Text(
                            text = "GUARDAR",
                            color = AdoWhite,
                            fontFamily = SetupFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 13.sp else 16.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(AdoRed)
                                .interactiveClickable {
                                    onSave(
                                        draftNames.mapIndexed { index, name ->
                                            name.trim().ifEmpty { "Jugador ${index + 1}" }
                                        }
                                    )
                                }
                                .padding(
                                    horizontal = if (compact) 12.dp else 16.dp,
                                    vertical = actionVerticalPadding
                                )
                                .testTag("setup-player-names-save")
                        )
                    }
                }
            }
        }
    }
}

private data class MiniGameOption(
    val id: String,
    val title: String,
    val color: Color,
    val artworkRes: Int?,
    val artworkKey: String
)

/** Converts the platform-neutral ARGB integer to Compose's Android color form. */
internal fun miniGameAccentColor(accentArgb: Long): Color = Color(accentArgb.toInt())

private fun miniGameArtworkResource(artworkKey: String): Int? = when (artworkKey) {
    "minigame_memorama" -> R.drawable.minigame_memorama
    "minigame_carrera_reacciones" -> R.drawable.minigame_frena_tiempo
    else -> null
}

private fun toMiniGameOption(
    definition: MiniGameDefinition,
    artworkProvider: MiniGameArtworkProvider?
): MiniGameOption? {
    val artworkRes = miniGameArtworkResource(definition.artworkKey)
    if (artworkRes == null && artworkProvider?.supportsArtwork(definition.artworkKey) != true) {
        return null
    }
    return MiniGameOption(
        id = definition.id,
        title = definition.title,
        color = miniGameAccentColor(definition.accentArgb),
        artworkRes = artworkRes,
        artworkKey = definition.artworkKey
    )
}

private fun roundOptionsFor(
    miniGameCount: Int,
    setupCatalog: MultiplayerSetupCatalog
): List<Int> = setupCatalog.availableRoundCounts(miniGameCount)

@Composable
fun MiniGameListScreen(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onBack: () -> Unit,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    selectedMiniGameIds: List<String>,
    onSelectedMiniGameIdsChange: (List<String>) -> Unit,
    onPlay: () -> Unit = {},
    gameplayPending: Boolean = false,
    modifier: Modifier = Modifier,
    setupCatalog: MultiplayerSetupCatalog = MultiplayerSetupCatalog.default(),
    catalog: MiniGameCatalog = MiniGameCatalog.default(),
    artworkProvider: MiniGameArtworkProvider? = null,
    animationProfile: AnimationProfile? = null
) {
    MiniGameListScreenImpl(
        players = players,
        teams = teams,
        rounds = rounds,
        onBack = onBack,
        musicEnabled = musicEnabled,
        onMusicToggle = onMusicToggle,
        selectedMiniGameIds = selectedMiniGameIds,
        onSelectedMiniGameIdsChange = onSelectedMiniGameIdsChange,
        onPlay = onPlay,
        gameplayPending = gameplayPending,
        modifier = modifier,
        setupCatalog = setupCatalog,
        catalog = catalog,
        artworkProvider = artworkProvider,
        renderSharedShell = true,
        onRandomScreenVisibilityChanged = {},
        animationProfile = animationProfile
    )
}

@Composable
internal fun MiniGameListDestinationContent(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onBack: () -> Unit,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    selectedMiniGameIds: List<String>,
    onSelectedMiniGameIdsChange: (List<String>) -> Unit,
    onPlay: () -> Unit = {},
    gameplayPending: Boolean = false,
    modifier: Modifier = Modifier,
    setupCatalog: MultiplayerSetupCatalog = MultiplayerSetupCatalog.default(),
    catalog: MiniGameCatalog = MiniGameCatalog.default(),
    artworkProvider: MiniGameArtworkProvider? = null,
    renderSharedShell: Boolean = false,
    onRandomScreenVisibilityChanged: (Boolean) -> Unit = {},
    animationProfile: AnimationProfile? = null
) {
    MiniGameListScreenImpl(
        players = players,
        teams = teams,
        rounds = rounds,
        onBack = onBack,
        musicEnabled = musicEnabled,
        onMusicToggle = onMusicToggle,
        selectedMiniGameIds = selectedMiniGameIds,
        onSelectedMiniGameIdsChange = onSelectedMiniGameIdsChange,
        onPlay = onPlay,
        gameplayPending = gameplayPending,
        modifier = modifier,
        setupCatalog = setupCatalog,
        catalog = catalog,
        artworkProvider = artworkProvider,
        renderSharedShell = renderSharedShell,
        onRandomScreenVisibilityChanged = onRandomScreenVisibilityChanged,
        animationProfile = animationProfile
    )
}

@Composable
private fun MiniGameListScreenImpl(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onBack: () -> Unit,
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    selectedMiniGameIds: List<String>,
    onSelectedMiniGameIdsChange: (List<String>) -> Unit,
    onPlay: () -> Unit,
    gameplayPending: Boolean,
    modifier: Modifier,
    setupCatalog: MultiplayerSetupCatalog,
    catalog: MiniGameCatalog,
    artworkProvider: MiniGameArtworkProvider?,
    renderSharedShell: Boolean,
    onRandomScreenVisibilityChanged: (Boolean) -> Unit,
    animationProfile: AnimationProfile?
) {
    val availableMiniGames = catalog.games
        .filter { game -> game.supports(players, teams) }
        .mapNotNull { game ->
            toMiniGameOption(game, artworkProvider)
        }
    val validRoundOptions = roundOptionsFor(
        miniGameCount = availableMiniGames.size,
        setupCatalog = setupCatalog
    )
    val selectionLimit = rounds.takeIf { it in validRoundOptions } ?: 0
    // Keep this transient: the selector's SaveableStateHolder retains its
    // saveable values while Godot is active, but the random reel must not be
    // restored when the player returns from gameplay.
    var showRandomScreen by remember { mutableStateOf(false) }
    val availableMiniGameIds = availableMiniGames.map { it.id }.toSet()
    val gameSignature = availableMiniGames.joinToString(separator = "|") { it.id }
    var randomSeed by rememberSaveable(gameSignature, rounds) {
        mutableStateOf(gameSignature.hashCode().toLong() xor rounds.toLong())
    }
    val selectionState = MiniGameSelectionState.from(
        selectedIds = selectedMiniGameIds,
        availableIds = availableMiniGameIds,
        requiredCount = selectionLimit
    )
    LaunchedEffect(selectionLimit, availableMiniGameIds, selectedMiniGameIds) {
        if (selectionState.selectedIds != selectedMiniGameIds) {
            onSelectedMiniGameIdsChange(selectionState.selectedIds)
        }
    }
    val selectedGameIds = selectionState.selectedIds
    val showPlayGuidance = remember { mutableStateOf(false) }
    val playButtonBounds = remember { mutableStateOf<Rect?>(null) }
    val guidanceBounds = remember { mutableStateOf<Rect?>(null) }
    val contentBoundsInRoot = remember { mutableStateOf<Rect?>(null) }
    val resolvedAnimationProfile = animationProfile
        ?: AnimationProfileProvider.rememberCurrent(LocalContext.current)

    LaunchedEffect(showPlayGuidance.value) {
        if (showPlayGuidance.value) {
            delay(AnimationTokens.MiniGamePlayGuidanceTimeout.fullDurationMillis.toLong())
            showPlayGuidance.value = false
            guidanceBounds.value = null
        }
    }
    LaunchedEffect(selectedGameIds) {
        showPlayGuidance.value = false
        guidanceBounds.value = null
    }

    val selectedOrderByGame = selectedGameIds.withIndex().associate { (order, gameId) ->
        gameId to order + 1
    }
    val selectMiniGame: (String) -> Unit = { gameId ->
        if (!gameplayPending) {
            onSelectedMiniGameIdsChange(
                selectionState.toggle(gameId, availableMiniGameIds).selectedIds
            )
        }
    }

    if (showRandomScreen) {
        key(gameSignature, selectionLimit, randomSeed) {
            MiniGameRandomScreen(
                miniGames = availableMiniGames,
                rounds = selectionLimit,
                seed = randomSeed,
                onSelectionConfirmed = { randomSelection ->
                    val randomSelectionState = MiniGameSelectionState.from(
                        selectedIds = randomSelection,
                        availableIds = availableMiniGameIds,
                        requiredCount = selectionLimit
                    )
                    onSelectedMiniGameIdsChange(randomSelectionState.selectedIds)
                    if (randomSelectionState.canPlay) {
                        // Keep the reel and hidden shared chrome in place until
                        // the platform transition has covered it and navigates
                        // to Godot. This avoids a full selector remount on the
                        // frame where random mode hands off to gameplay.
                        onPlay()
                    } else {
                        onRandomScreenVisibilityChanged(false)
                        showRandomScreen = false
                    }
                },
                artworkProvider = artworkProvider,
                modifier = modifier
            )
        }
        return
    }

    val content: @Composable () -> Unit = {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { contentBoundsInRoot.value = it.boundsInRoot() }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.pressed && !it.previousPressed }
                                ?: continue
                            val rootOrigin = contentBoundsInRoot.value?.topLeft ?: Offset.Zero
                            val pointInRoot = down.position + rootOrigin
                            if (
                                showPlayGuidance.value &&
                                guidanceBounds.value?.contains(pointInRoot) != true &&
                                playButtonBounds.value?.contains(pointInRoot) != true
                            ) {
                                showPlayGuidance.value = false
                                guidanceBounds.value = null
                            }
                        }
                    }
                }
        ) {
            val responsive = appResponsiveMetrics(maxWidth, maxHeight)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = if (responsive.isCompact) 58.dp else 92.dp,
                        bottom = if (responsive.isCompact) 10.dp else 16.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                val settingsBarHeight = if (responsive.isCompact) 52.dp
                else (maxHeight * .11f).coerceIn(62.dp, 78.dp)
                val playButtonWidth = if (responsive.isCompact) 124.dp
                else (maxWidth * .105f).coerceIn(148.dp, 196.dp)
                val panelWidthFraction = if (responsive.isCompact) .98f else .90f
                val settingsRowWidthFraction = if (responsive.isCompact) {
                    .84f * (.94f / .98f)
                } else {
                    .84f * (.82f / .90f)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth(panelWidthFraction)
                        .fillMaxHeight(if (responsive.isCompact) .96f else .88f)
                        .offset(y = if (responsive.isCompact) 0.dp else (-34).dp),
                    verticalArrangement = Arrangement.spacedBy(if (responsive.isCompact) 8.dp else 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MiniGameGridPanel(
                        miniGames = availableMiniGames,
                        selectedOrderByGame = selectedOrderByGame,
                        onMiniGameClick = selectMiniGame,
                        artworkProvider = artworkProvider,
                        animationProfile = resolvedAnimationProfile,
                        compact = responsive.isCompact,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(settingsRowWidthFraction),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniGameSettingsBar(
                            players = players,
                            teams = teams,
                            rounds = rounds,
                            compact = responsive.isCompact,
                            modifier = Modifier
                                .weight(1f)
                            .height(settingsBarHeight)
                        )
                        MiniGameRandomButton(
                            enabled = selectionLimit > 0 && !gameplayPending,
                            onClick = {
                                // Advance before mounting the reel, never while
                                // it is visible during the gameplay handoff.
                                randomSeed += 1L
                                onRandomScreenVisibilityChanged(true)
                                showRandomScreen = true
                            },
                            compact = responsive.isCompact,
                            modifier = Modifier
                                .size(settingsBarHeight)
                        )
                        Box(
                            modifier = Modifier
                                .width(playButtonWidth)
                                .height(settingsBarHeight)
                                .onGloballyPositioned {
                                    playButtonBounds.value = it.boundsInRoot()
                                }
                        ) {
                            MiniGamePlayButton(
                                label = if (gameplayPending) "PREPARANDO" else "JUGAR",
                                enabled = selectionState.canPlay && !gameplayPending,
                                onClick = onPlay,
                                onDisabledClick = {
                                    if (!gameplayPending && !selectionState.canPlay) {
                                        showPlayGuidance.value = true
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                                compact = responsive.isCompact
                            )
                        }
                    }
                }
            }

            AnchoredNonModalGuidance(
                visible = showPlayGuidance.value,
                message = "Selecciona los minijuegos para poder jugar.",
                characterPainter = painterResource(R.drawable.player_character_j1),
                characterContentDescription = "Personaje del podio",
                anchorBoundsInRoot = playButtonBounds.value ?: Rect.Zero,
                animationProfile = resolvedAnimationProfile,
                onGuideBoundsInRoot = { guidanceBounds.value = it },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (renderSharedShell) {
        MultiplayerSetupShell(
            spec = multiplayerSetupShellSpec(AppDestination.MINIGAMES),
            onBack = {
                showPlayGuidance.value = false
                guidanceBounds.value = null
                onBack()
            },
            musicEnabled = musicEnabled,
            onMusicToggle = {
                showPlayGuidance.value = false
                guidanceBounds.value = null
                onMusicToggle()
            },
            animationProfile = resolvedAnimationProfile,
            modifier = modifier,
            content = content
        )
    } else {
        content()
    }
}

@Composable
private fun MiniGameGridPanel(
    miniGames: List<MiniGameOption>,
    selectedOrderByGame: Map<String, Int>,
    onMiniGameClick: (String) -> Unit,
    artworkProvider: MiniGameArtworkProvider?,
    animationProfile: AnimationProfile,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(
            elevation = 0.dp,
            shape = RoundedCornerShape(20.dp),
            ambientColor = Color.Transparent,
            spotColor = Color.Transparent
        ),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = null
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val verticalInset = if (compact) 12.dp else (maxHeight * .085f).coerceIn(24.dp, 46.dp)
            val horizontalInset = verticalInset
            // The viewport grows, while card sizing stays on its previous width basis.
            val cardLayoutWidth = maxWidth * if (compact) .94f / .98f else .82f / .90f
            val cardSizingInset = if (compact) {
                14.dp
            } else {
                (cardLayoutWidth * .09f).coerceIn(24.dp, 92.dp)
            }
            val edgeFadeWidth = if (compact) 48.dp
            else (maxWidth * .16f).coerceIn(128.dp, 192.dp)
            val gridHorizontalSpacing = if (compact) 12.dp else 22.dp
            val gridVerticalSpacing = if (compact) 10.dp else 20.dp
            val contentWidth = (maxWidth - horizontalInset * 2).coerceAtLeast(1.dp)
            val contentHeight = (maxHeight - verticalInset * 2).coerceAtLeast(1.dp)
            val cardSizingWidth = (cardLayoutWidth - cardSizingInset * 2).coerceAtLeast(1.dp)
            val compactMinimumCardWidth = 96.dp
            val centersCompactTwoGameRow = compact && miniGames.size == 2
            val visibleCardsAtMinimumWidth = (
                (cardSizingWidth.value + gridHorizontalSpacing.value) /
                    (compactMinimumCardWidth.value + gridHorizontalSpacing.value)
                ).toInt()
            val usesLeftAlignedTopRow = miniGames.size <= 2
            // Larger compact catalogs use one row only when six cards fit clearly.
            val usesSingleRow = usesLeftAlignedTopRow ||
                (compact && miniGames.size > 5 && visibleCardsAtMinimumWidth > 5)
            val verticalTargetCardWidth = (contentHeight - 42.dp).coerceAtLeast(120.dp)
            val visibleCardsAtVerticalTarget = (
                (cardSizingWidth.value + gridHorizontalSpacing.value) /
                    (verticalTargetCardWidth.value + gridHorizontalSpacing.value)
                ).toInt()
            val visibleColumns = minOf(
                miniGames.size.coerceAtLeast(1),
                if (usesSingleRow) {
                    // Let vertical space reduce the visible count to five when
                    // that produces materially larger, better-filled cards.
                    // Never exceed the width-based readable-card capacity.
                    minOf(
                        visibleCardsAtMinimumWidth,
                        visibleCardsAtVerticalTarget.coerceAtLeast(5)
                    )
                } else {
                    4
                }
            )
            val horizontalScrollState = rememberScrollState()
            val fadeLeft by remember(horizontalScrollState) {
                derivedStateOf { horizontalScrollState.value > 0 }
            }
            val fadeRight by remember(horizontalScrollState) {
                derivedStateOf {
                    horizontalScrollState.maxValue > 0 &&
                        horizontalScrollState.value < horizontalScrollState.maxValue
                }
            }
            val cardWidth = (
                cardSizingWidth -
                    gridHorizontalSpacing * (visibleColumns - 1)
                ) / visibleColumns
            val compactTwoRowCardWidth = (
                ((contentHeight - gridVerticalSpacing) / 2) - 42.dp
            ).coerceIn(88.dp, 132.dp)
            val singleRowCardWidth = if (usesLeftAlignedTopRow) {
                val maximumCardWidth = if (compact && !centersCompactTwoGameRow) {
                    compactTwoRowCardWidth
                } else {
                    verticalTargetCardWidth
                }
                minOf(cardWidth.coerceAtLeast(96.dp), maximumCardWidth)
            } else {
                cardWidth.coerceAtLeast(96.dp)
            }
            val rowCardWidth = if (usesSingleRow) singleRowCardWidth
            else if (compact) compactTwoRowCardWidth else cardWidth
            val rowColumnCount = if (usesSingleRow) {
                miniGames.size
            } else {
                (miniGames.size + 1) / 2
            }
            val rowContentWidth = rowCardWidth * rowColumnCount +
                gridHorizontalSpacing * (rowColumnCount - 1).coerceAtLeast(0)
            val needsHorizontalScroll = rowContentWidth > contentWidth
            val rowCardHeight = if (usesSingleRow) {
                minOf(contentHeight, rowCardWidth + 42.dp)
            } else {
                ((contentHeight - gridVerticalSpacing) / 2)
            }

            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalInset, vertical = verticalInset),
                    contentAlignment = if (centersCompactTwoGameRow) {
                        Alignment.Center
                    } else if (usesLeftAlignedTopRow) {
                        Alignment.TopStart
                    } else {
                        Alignment.Center
                    }
                ) {
                    if (usesSingleRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .horizontalScrollEdgeFade(
                                    fadeLeft = fadeLeft,
                                    fadeRight = fadeRight,
                                    fadeWidth = edgeFadeWidth
                                )
                                .horizontalScroll(
                                    horizontalScrollState,
                                    enabled = needsHorizontalScroll
                                ),
                            horizontalArrangement = Arrangement.spacedBy(
                                gridHorizontalSpacing,
                                if (needsHorizontalScroll || usesLeftAlignedTopRow) {
                                    Alignment.Start
                                } else {
                                    Alignment.CenterHorizontally
                                }
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            miniGames.forEach { game ->
                                MiniGameCard(
                                    game = game,
                                    selectedOrder = selectedOrderByGame[game.id],
                                    onClick = { onMiniGameClick(game.id) },
                                    artworkProvider = artworkProvider,
                                    animationProfile = animationProfile,
                                    fitToHeight = false,
                                    modifier = Modifier
                                        .width(rowCardWidth)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .horizontalScrollEdgeFade(
                                    fadeLeft = fadeLeft,
                                    fadeRight = fadeRight,
                                    fadeWidth = edgeFadeWidth
                                )
                                .horizontalScroll(
                                    horizontalScrollState,
                                    enabled = needsHorizontalScroll
                                ),
                            horizontalArrangement = Arrangement.spacedBy(
                                gridHorizontalSpacing,
                                if (needsHorizontalScroll) Alignment.Start else Alignment.CenterHorizontally
                            ),
                            verticalAlignment = Alignment.Top
                        ) {
                            miniGames.chunked(2).forEach { gamesInColumn ->
                                Column(
                                    modifier = Modifier.width(rowCardWidth),
                                    verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing)
                                ) {
                                    gamesInColumn.forEach { game ->
                                        MiniGameCard(
                                            game = game,
                                            selectedOrder = selectedOrderByGame[game.id],
                                            onClick = { onMiniGameClick(game.id) },
                                            artworkProvider = artworkProvider,
                                            animationProfile = animationProfile,
                                            modifier = Modifier
                                                .width(rowCardWidth)
                                                .height(rowCardHeight)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (needsHorizontalScroll) {
                    MiniGameScrollIndicator(
                        scrollState = horizontalScrollState,
                        viewportWidth = contentWidth,
                        compact = compact,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = horizontalInset)
                            .height(verticalInset)
                    )
                }
            }
        }
    }
}

private fun Modifier.horizontalScrollEdgeFade(
    fadeLeft: Boolean,
    fadeRight: Boolean,
    fadeWidth: Dp
): Modifier {
    if (!fadeLeft && !fadeRight) return this

    return graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithContent {
        drawContent()
        val width = size.width
        if (width <= 0f) return@drawWithContent

        val edgeFadeWidth = fadeWidth.toPx().coerceAtMost(width * .45f)
        val edgeFraction = edgeFadeWidth / width
        val colorStops = when {
            fadeLeft && fadeRight -> arrayOf(
                0f to Color.Transparent,
                edgeFraction to Color.Black,
                (1f - edgeFraction) to Color.Black,
                1f to Color.Transparent
            )
            fadeLeft -> arrayOf(
                0f to Color.Transparent,
                edgeFraction to Color.Black,
                1f to Color.Black
            )
            else -> arrayOf(
                0f to Color.Black,
                (1f - edgeFraction) to Color.Black,
                1f to Color.Transparent
            )
        }
        drawRect(
            brush = Brush.horizontalGradient(*colorStops),
            blendMode = BlendMode.DstIn
        )
    }
}

@Composable
private fun MiniGameScrollIndicator(
    scrollState: ScrollState,
    viewportWidth: Dp,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val viewportWidthPx = with(density) { viewportWidth.toPx() }
    val scrollRange = scrollState.maxValue.toFloat()
    val safeScrollRange = scrollRange.coerceAtLeast(1f)
    val viewportFraction = (viewportWidthPx / (viewportWidthPx + scrollRange))
        .coerceIn(0f, 1f)
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!compact) {
            Row(
                modifier = Modifier.height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniGameScrollHintArrow(pointsLeft = true)
                Text(
                    text = "DESLIZA PARA VER MÁS",
                    modifier = Modifier.offset(y = 2.dp),
                    color = AdoWhite,
                    fontFamily = SetupFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    style = TextStyle(
                        lineHeight = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
                MiniGameScrollHintArrow(pointsLeft = false)
            }
            Spacer(Modifier.height(2.dp))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .offset(y = if (compact) 0.dp else (-3).dp)
        ) {
            val trackInsetPx = with(density) { 8.dp.toPx() }
            val trackWidthPx = (with(density) { maxWidth.toPx() } - trackInsetPx * 2)
                .coerceAtLeast(1f)
            val minimumThumbWidthPx = with(density) { 36.dp.toPx() }
            val thumbWidthPx = (trackWidthPx * viewportFraction)
                .coerceAtLeast(minimumThumbWidthPx.coerceAtMost(trackWidthPx))
                .coerceAtMost(trackWidthPx)
            val thumbTravelPx = (trackWidthPx - thumbWidthPx).coerceAtLeast(0f)
            val dragMetrics by rememberUpdatedState(safeScrollRange to thumbTravelPx)
            val dragState = rememberDraggableState { delta ->
                val (range, travel) = dragMetrics
                if (range > 0f && travel > 0f) {
                    scrollState.dispatchRawDelta(delta * range / travel)
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = "Barra de desplazamiento horizontal de minijuegos"
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = scrollState.value.toFloat().coerceIn(0f, safeScrollRange),
                            range = 0f..safeScrollRange,
                            steps = 0
                        )
                        setProgress { requestedValue ->
                            scope.launch {
                                scrollState.scrollTo(
                                    requestedValue.roundToInt().coerceIn(0, scrollState.maxValue)
                                )
                            }
                            true
                        }
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Horizontal
                    )
            ) {
                val centerY = size.height / 2f
                val trackStroke = with(density) { 3.dp.toPx() }
                val thumbHeight = with(density) { 8.dp.toPx() }.coerceAtMost(size.height)
                val scrollFraction = if (scrollRange > 0f) {
                    (scrollState.value / scrollRange).coerceIn(0f, 1f)
                } else {
                    0f
                }

                drawLine(
                    color = AdoInk.copy(alpha = .24f),
                    start = Offset(trackInsetPx, centerY),
                    end = Offset(trackInsetPx + trackWidthPx, centerY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
                val thumbLeft = trackInsetPx + thumbTravelPx * scrollFraction
                drawRoundRect(
                    color = AdoRed,
                    topLeft = Offset(thumbLeft, centerY - thumbHeight / 2f),
                    size = Size(thumbWidthPx, thumbHeight),
                    cornerRadius = CornerRadius(thumbHeight / 2f)
                )
            }
        }
    }
}

@Composable
private fun MiniGameScrollHintArrow(pointsLeft: Boolean) {
    val density = LocalDensity.current
    val strokeWidth = with(density) { 1.2.dp.toPx() }

    Canvas(modifier = Modifier.size(width = 6.dp, height = 8.dp)) {
        val middle = Offset(
            x = if (pointsLeft) size.width * .2f else size.width * .8f,
            y = size.height / 2f
        )
        val top = Offset(
            x = if (pointsLeft) size.width * .8f else size.width * .2f,
            y = size.height * .12f
        )
        val bottom = Offset(top.x, size.height * .88f)

        drawLine(AdoWhite.copy(alpha = .82f), top, middle, strokeWidth, cap = StrokeCap.Round)
        drawLine(AdoWhite.copy(alpha = .82f), middle, bottom, strokeWidth, cap = StrokeCap.Round)
    }
}

private val miniGameCardReferenceSize = 132.dp

@Composable
private fun MiniGameCard(
    game: MiniGameOption,
    selectedOrder: Int?,
    onClick: () -> Unit,
    artworkProvider: MiniGameArtworkProvider?,
    animationProfile: AnimationProfile,
    fitToHeight: Boolean = true,
    modifier: Modifier = Modifier
) {
    val targetSelectionFraction = if (selectedOrder != null) 1f else 0f
    val selectionFraction = rememberSelectionVisualFraction(
        targetFraction = targetSelectionFraction,
        animationProfile = animationProfile
    )
    var lastSelectedOrder by remember(game.id) {
        mutableIntStateOf(selectedOrder ?: 0)
    }
    val currentSelectedOrder = selectedOrder
    SideEffect {
        if (currentSelectedOrder != null) lastSelectedOrder = currentSelectedOrder
    }

    BoxWithConstraints(
        modifier = modifier,
    ) {
        val squareSize = if (fitToHeight) {
            minOf(maxWidth, (maxHeight - 42.dp).coerceAtLeast(1.dp))
        } else {
            maxWidth
        }
        val cardScale = (squareSize / miniGameCardReferenceSize).coerceIn(.75f, 1.5f)
        Column(
            modifier = if (fitToHeight) Modifier.fillMaxSize() else Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (fitToHeight) Arrangement.Center else Arrangement.Top
        ) {
            Box(
                modifier = Modifier
                    .size(squareSize)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = AdoPurpleDeep.copy(alpha = .26f),
                        spotColor = AdoPurpleDeep.copy(alpha = .34f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .interactiveClickable(onClick = onClick)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(14.dp),
                    color = game.color,
                    border = BorderStroke(
                        width = 1.dp + 2.dp * selectionFraction,
                        color = lerp(AdoInk.copy(alpha = .28f), AdoRed, selectionFraction)
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MiniGameArtworkImage(
                            game = game,
                            artworkProvider = artworkProvider,
                            contentDescription = game.title,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp * cardScale)
                                .size(32.dp * cardScale)
                                .alpha(selectionFraction),
                            shape = CircleShape,
                            color = AdoRed,
                            border = BorderStroke(2.dp * cardScale, AdoWhite)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = (selectedOrder ?: lastSelectedOrder).toString(),
                                    color = AdoWhite,
                                    fontFamily = SetupFont,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp * cardScale
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp * cardScale))
            Text(
                text = game.title,
                modifier = Modifier
                    .width(squareSize)
                    .interactiveClickable(onClick = onClick),
                color = AdoWhite,
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp * cardScale,
                style = TextStyle(
                    lineHeight = 16.sp * cardScale,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniGameSettingsBar(
    players: Int,
    teams: Boolean,
    rounds: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(
            elevation = 4.dp,
            shape = RoundedCornerShape(22.dp),
            ambientColor = AdoPurpleDeep.copy(alpha = .16f),
            spotColor = AdoPurpleDeep.copy(alpha = .2f)
        ),
        shape = RoundedCornerShape(22.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoInk.copy(alpha = .24f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 8.dp else 18.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniGameSettingItem(
                iconRes = R.drawable.minigame_icon_players,
                label = "$players JUGADORES",
                modifier = Modifier.weight(1f),
                compact = compact,
                iconWidth = if (compact) 25.dp else 34.dp,
                iconHeight = if (compact) 21.dp else 29.dp
            )
            MiniGameSettingDivider()
            MiniGameSettingItem(
                iconRes = R.drawable.minigame_icon_rounds,
                label = "$rounds RONDAS",
                modifier = Modifier.weight(1f),
                compact = compact,
                iconWidth = if (compact) 22.dp else 30.dp,
                iconHeight = if (compact) 23.dp else 31.dp
            )
            MiniGameSettingDivider()
            MiniGameSettingItem(
                iconRes = R.drawable.minigame_icon_vs,
                label = if (teams) "POR EQUIPOS" else "SIN EQUIPOS",
                modifier = Modifier.weight(1f),
                compact = compact,
                iconWidth = if (compact) 30.dp else 42.dp,
                iconHeight = if (compact) 19.dp else 26.dp
            )
        }
    }
}

@Composable
private fun MiniGameSettingItem(
    iconRes: Int,
    label: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    iconWidth: Dp,
    iconHeight: Dp
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FinalSpriteIcon(
            resource = iconRes,
            modifier = Modifier.size(width = iconWidth, height = iconHeight),
            contentDescription = label
        )
        MiniGameSettingLabel(label, Modifier.weight(1f), compact)
    }
}

@Composable
private fun MiniGamePlayButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onDisabledClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val touchModifier = if (enabled) {
        modifier
    } else {
        modifier.pointerInput(onDisabledClick) {
            awaitEachGesture {
                awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                    onDisabledClick()
                }
            }
        }
    }
    RoundedPressable(
        modifier = touchModifier
            .alpha(if (enabled) 1f else .4f)
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = AdoPurpleDeep.copy(alpha = .16f),
                spotColor = AdoPurpleDeep.copy(alpha = .2f)
            ),
        action = RoundedPressableAction.PLAY,
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        color = if (enabled) AdoRed else Color.Transparent,
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .82f))
    ) {
        Text(
            text = label,
            color = AdoWhite,
            fontFamily = SetupFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 15.sp else 18.sp,
            letterSpacing = .4.sp
        )
    }
}

@Composable
private fun MiniGameRandomButton(
    enabled: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    RoundedPressable(
        modifier = modifier.shadow(
            elevation = 4.dp,
            shape = CircleShape,
            ambientColor = AdoPurpleDeep.copy(alpha = .16f),
            spotColor = AdoPurpleDeep.copy(alpha = .2f)
        ),
        action = RoundedPressableAction.RANDOM,
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) AdoRed else AdoRedDark,
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = if (enabled) .86f else .52f))
    ) {
        Image(
            painter = painterResource(R.drawable.minigame_icon_random),
            contentDescription = "Al azar",
            modifier = Modifier
                .size(if (compact) 29.dp else 43.dp)
                .alpha(if (enabled) 1f else .48f),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(AdoWhite)
        )
    }
}

@Composable
private fun MiniGameRandomScreen(
    miniGames: List<MiniGameOption>,
    rounds: Int,
    seed: Long,
    onSelectionConfirmed: (List<String>) -> Unit,
    artworkProvider: MiniGameArtworkProvider?,
    modifier: Modifier = Modifier
) {
    val gameSignature = miniGames.joinToString(separator = "|") { it.id }
    val reelCount = rounds.coerceAtLeast(1)
    var reelIndexes by remember(gameSignature, reelCount, seed) {
        mutableStateOf(List(reelCount) { index ->
            if (miniGames.isEmpty()) 0 else index % miniGames.size
        })
    }
    var isSpinning by remember(gameSignature, reelCount, seed) { mutableStateOf(false) }

    LaunchedEffect(gameSignature, reelCount, seed) {
        if (rounds <= 0 || miniGames.size < rounds) {
            onSelectionConfirmed(emptyList())
            return@LaunchedEffect
        }

        isSpinning = true
        val targetIndexes = CupRoundSelector.selectGameIds(
            availableGameIds = miniGames.map { it.id },
            totalRounds = rounds,
            seed = seed
        ).map { targetId -> miniGames.indexOfFirst { it.id == targetId } }
        val animationRandom = kotlin.random.Random(seed xor 0x5EEDL)
        val stoppedReels = mutableSetOf<Int>()
        val framesBeforeFirstStop = 18
        val stopIntervalFrames = 4
        val totalFrames = framesBeforeFirstStop + (reelCount - 1) * stopIntervalFrames

        repeat(totalFrames) { frame ->
            reelIndexes = reelIndexes.mapIndexed { index, currentIndex ->
                if (index in stoppedReels || miniGames.size < 2) {
                    currentIndex
                } else {
                    val randomOffset = animationRandom.nextInt(miniGames.size - 1) + 1
                    (currentIndex + randomOffset) % miniGames.size
                }
            }

            val completedFrames = frame + 1
            var reelStoppedThisFrame = false
            if (
                completedFrames >= framesBeforeFirstStop &&
                (completedFrames - framesBeforeFirstStop) % stopIntervalFrames == 0
            ) {
                val reelIndex = (completedFrames - framesBeforeFirstStop) / stopIntervalFrames
                if (reelIndex in targetIndexes.indices) {
                    reelIndexes = reelIndexes.mapIndexed { index, currentIndex ->
                        if (index == reelIndex) targetIndexes[reelIndex] else currentIndex
                    }
                    stoppedReels += reelIndex
                    reelStoppedThisFrame = true
                }
            }

            val frameDelay = 120L + frame * 2L
            delay(frameDelay + if (reelStoppedThisFrame) 86L else 0L)
        }

        isSpinning = false
        delay(2000L)
        onSelectionConfirmed(targetIndexes.map { miniGames[it].id })
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val horizontalSpacing = 16.dp
        val verticalSpacing = 16.dp
        val reelRows = when {
            reelCount <= 3 -> listOf(reelIndexes)
            reelCount == 4 -> listOf(reelIndexes.take(2), reelIndexes.drop(2))
            else -> reelIndexes.chunked(3)
        }
        val columnCount = reelRows.maxOfOrNull { it.size } ?: 1
        val rowWidth = maxWidth * .86f
        val squareWidth = ((rowWidth - horizontalSpacing * (columnCount - 1)) / columnCount)
            .coerceAtLeast(1.dp)
        val squareHeight = ((maxHeight * .78f - verticalSpacing * (reelRows.size - 1)) / reelRows.size)
            .coerceAtLeast(1.dp)
        val squareSize = minOf(squareWidth, squareHeight, 320.dp) * .8f

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(
                verticalSpacing,
                Alignment.CenterVertically
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            reelRows.forEach { row ->
                Row(
                    modifier = Modifier.width(rowWidth),
                    horizontalArrangement = Arrangement.spacedBy(
                        horizontalSpacing,
                        Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { gameIndex ->
                        MiniGameSlotSquare(
                            game = miniGames.getOrNull(gameIndex),
                            isSpinning = isSpinning,
                            artworkProvider = artworkProvider,
                            modifier = Modifier.size(squareSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniGameArtworkImage(
    game: MiniGameOption,
    artworkProvider: MiniGameArtworkProvider?,
    contentDescription: String,
    modifier: Modifier
) {
    val preparedArtwork = artworkProvider?.imageFor(game.artworkKey)
    if (preparedArtwork != null) {
        Image(
            bitmap = preparedArtwork,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else if (game.artworkRes != null) {
        Image(
            painter = painterResource(game.artworkRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(game.color),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = game.title.take(2).uppercase(),
                color = AdoWhite,
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp
            )
        }
    }
}

@Composable
private fun MiniGameSlotSquare(
    game: MiniGameOption?,
    isSpinning: Boolean,
    artworkProvider: MiniGameArtworkProvider?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = game?.color ?: AdoPurpleDeep.copy(alpha = .75f),
        border = BorderStroke(
            width = if (isSpinning) 2.dp else 3.dp,
            color = if (isSpinning) AdoWhite.copy(alpha = .72f) else AdoWhite
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (game != null) {
                MiniGameArtworkImage(
                    game = game,
                    artworkProvider = artworkProvider,
                    contentDescription = game.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(AdoPurpleDeep.copy(alpha = .78f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = game.title,
                        color = AdoWhite,
                        fontFamily = SetupFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniGameSettingLabel(
    label: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Text(
        text = label,
        modifier = modifier,
        color = AdoInk,
        fontFamily = SetupFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = if (compact) 11.sp else 15.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun MiniGameSettingDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(AdoInk.copy(alpha = .22f))
    )
}

@Composable
private fun SetupHeader(
    title: String,
    titleSlotId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    animationProfile: AnimationProfile
) {
    val titleSlotHeight = if (compact) 44.dp else 56.dp
    val transition = multiplayerSetupHeaderTransitionSpec(animationProfile)

    Box(modifier.height(titleSlotHeight)) {
        AdoBackButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
            buttonSize = if (compact) 44.dp else 56.dp,
            iconSize = if (compact) 26.dp else 32.dp,
            containerAlpha = .72f,
            borderAlpha = .70f
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(titleSlotHeight)
                .testTag(titleSlotId)
        ) {
            Crossfade(
                targetState = title,
                animationSpec = tween(transition.animation.durationMillis),
                modifier = Modifier.fillMaxSize(),
                label = "setup-header-title"
            ) { animatedTitle ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = animatedTitle,
                        color = AdoWhite,
                        fontFamily = SetupFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 20.sp else 28.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupChoiceCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    patternRes: Int,
    headerColor: Color,
    patternTint: Color,
    patternAlpha: Float = .34f,
    width: Dp,
    height: Dp,
    compact: Boolean = false,
    cardShape: RoundedCornerShape,
    borderWidth: Dp,
    modifier: Modifier = Modifier,
    subtitleAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.size(width = width, height = height),
        shape = cardShape,
        color = AdoWhite,
        border = BorderStroke(borderWidth, AdoWhite)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (compact) .43f else .46f)
                    .background(headerColor),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(patternRes),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().alpha(patternAlpha),
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.tint(patternTint)
                )
                val iconModifier = when (iconRes) {
                    R.drawable.setup_icon_rounds -> Modifier.size(
                        width = if (compact) 78.dp else 132.dp,
                        height = if (compact) 88.dp else 154.dp
                    )
                    R.drawable.setup_icon_teams -> Modifier.size(
                        width = if (compact) 92.dp else 166.dp,
                        height = if (compact) 63.dp else 112.dp
                    )
                    else -> Modifier.size(
                        width = if (compact) 92.dp else 166.dp,
                        height = if (compact) 66.dp else 120.dp
                    )
                }
                FinalSpriteIcon(iconRes, iconModifier, title)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (compact) .57f else .54f)
                    .padding(
                        horizontal = if (compact) 10.dp else 24.dp,
                        vertical = if (compact) 10.dp else 24.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (compact) {
                    Arrangement.Top
                } else {
                    Arrangement.Center
                }
            ) {
                Text(
                    text = title,
                    color = AdoInk,
                    fontFamily = SetupFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (compact) 18.sp else 24.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                if (subtitleAction == null) {
                    Text(
                        text = subtitle,
                        color = AdoInk,
                        fontFamily = SetupFont,
                        fontSize = if (compact) 12.sp else 17.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = subtitle,
                            color = AdoInk,
                            fontFamily = SetupFont,
                            fontSize = if (compact) 10.sp else 15.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            modifier = Modifier
                                .height(if (compact) 24.dp else 28.dp)
                                .interactiveClickable(onClick = subtitleAction)
                                .semantics {
                                    contentDescription = "Nombres de jugadores"
                                }
                                .testTag("setup-edit-player-names"),
                            shape = RoundedCornerShape(50),
                            color = AdoRed
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Nombres",
                                    color = AdoWhite,
                                    fontFamily = SetupFont,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (compact) 9.sp else 11.sp,
                                    modifier = Modifier.padding(
                                        horizontal = if (compact) 8.dp else 10.dp
                                    )
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(if (compact) 7.dp else 20.dp))
                content()
            }
        }
    }
}

@Composable
private fun PlayerSelector(
    value: Int,
    onValueChange: (Int) -> Unit,
    options: List<Int>,
    animationProfile: AnimationProfile,
    compact: Boolean = false,
    cardShape: RoundedCornerShape,
    borderWidth: Dp
) {
    val displayOptions = options.ifEmpty { listOf(value) }
    val selectedIndex = displayOptions.indexOf(value).takeIf { it >= 0 } ?: 0
    val targetFraction = MultiplayerSetupSelectionPolicy.slotFraction(
        index = selectedIndex,
        slotCount = displayOptions.size
    )
    val visualFraction = rememberSelectionVisualFraction(targetFraction, animationProfile)

    SelectionTrack(
        segmentCount = displayOptions.size,
        visualFraction = visualFraction,
        selectedColor = AdoRed,
        cardShape = cardShape,
        borderWidth = borderWidth,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 52.dp else 70.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(borderWidth),
            verticalAlignment = Alignment.CenterVertically
        ) {
            displayOptions.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .interactiveClickable { onValueChange(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.toString(),
                        color = selectionOptionTextColor(
                            index = index,
                            optionCount = displayOptions.size,
                            visualFraction = visualFraction
                        ),
                        fontFamily = SetupFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 20.sp else 25.sp
                    )
                }
                if (index < displayOptions.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(borderWidth)
                            .height(44.dp)
                            .background(AdoInk)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionTrack(
    segmentCount: Int,
    visualFraction: Float,
    selectedColor: Color,
    cardShape: RoundedCornerShape,
    borderWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(cardShape)
            .background(AdoWhite)
            .border(borderWidth, AdoInk, cardShape)
    ) {
        val innerWidth = (maxWidth - borderWidth * 2).coerceAtLeast(0.dp)
        val dividerWidth = if (segmentCount > 1) borderWidth else 0.dp
        val segmentWidth = (
            (innerWidth - dividerWidth * (segmentCount - 1)) / segmentCount
        ).coerceAtLeast(0.dp)
        val indicatorOffset =
            (segmentWidth + dividerWidth) * (segmentCount - 1).toFloat() * visualFraction

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(borderWidth)
        ) {
            Surface(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight(),
                shape = cardShape,
                color = selectedColor,
                border = BorderStroke(borderWidth, AdoWhite)
            ) {}
            content()
        }
    }
}

@Composable
private fun rememberSelectionVisualFraction(
    targetFraction: Float,
    animationProfile: AnimationProfile
): Float {
    val visualFraction = remember { Animatable(targetFraction) }
    LaunchedEffect(targetFraction, animationProfile) {
        val transition = MultiplayerSetupSelectionPolicy.transition(
            currentVisualFraction = visualFraction.value,
            targetFraction = targetFraction,
            profile = animationProfile
        )
        if (transition.animation.isImmediate) {
            visualFraction.snapTo(transition.targetFraction)
        } else {
            visualFraction.animateTo(
                targetValue = transition.targetFraction,
                animationSpec = tween(transition.animation.durationMillis)
            )
        }
    }
    return visualFraction.value
}

@Composable
private fun TeamSelector(
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    allowTeams: Boolean,
    animationProfile: AnimationProfile,
    compact: Boolean = false,
    cardShape: RoundedCornerShape,
    borderWidth: Dp
) {
    val teamsSelected = allowTeams && value
    val targetFraction = if (teamsSelected) {
        MultiplayerSetupSelectionPolicy.slotFraction(1, 2)
    } else {
        MultiplayerSetupSelectionPolicy.slotFraction(0, 2)
    }
    val visualFraction = rememberSelectionVisualFraction(targetFraction, animationProfile)
    val selectorHeight = if (compact) 52.dp else 70.dp
    val pointerWidth = if (compact) 22.dp else 30.dp
    val pointerHeight = if (compact) 13.dp else 18.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 86.dp)
    ) {
        SelectionTrack(
            segmentCount = 2,
            visualFraction = visualFraction,
            selectedColor = AdoPurpleDeep,
            cardShape = cardShape,
            borderWidth = borderWidth,
            modifier = Modifier
                .fillMaxWidth()
                .height(selectorHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(borderWidth),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleSegment(
                    label = "NO",
                    selectedFraction = selectionOptionFraction(
                        index = 0,
                        optionCount = 2,
                        visualFraction = visualFraction
                    ),
                    onClick = { onValueChange(false) },
                    modifier = Modifier.weight(1f),
                    compact = compact
                )
                Box(Modifier.width(borderWidth).height(44.dp).background(AdoInk))
                ToggleSegment(
                    label = "SÍ",
                    selectedFraction = selectionOptionFraction(
                        index = 1,
                        optionCount = 2,
                        visualFraction = visualFraction
                    ),
                    onClick = { if (allowTeams) onValueChange(true) },
                    modifier = Modifier.weight(1f),
                    compact = compact
                )
            }
        }

        val pointerOffset = maxWidth * (.25f + .5f * visualFraction) - pointerWidth / 2
        Canvas(
            modifier = Modifier
                .offset(x = pointerOffset, y = if (compact) 48.dp else 65.dp)
                .size(width = pointerWidth, height = pointerHeight)
        ) {
            val pointer = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(pointer, AdoPurpleDeep)
        }
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    selectedFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .interactiveClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = lerp(AdoInk, AdoWhite, selectedFraction),
            fontFamily = SetupFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 20.sp else 25.sp,
            maxLines = 1
        )
    }
}

private fun selectionOptionTextColor(
    index: Int,
    optionCount: Int,
    visualFraction: Float
): Color = lerp(
    start = AdoInk,
    stop = AdoWhite,
    fraction = selectionOptionFraction(index, optionCount, visualFraction)
)

private fun selectionOptionFraction(
    index: Int,
    optionCount: Int,
    visualFraction: Float
): Float {
    if (optionCount <= 1) return 1f
    val visualSlot = visualFraction.coerceIn(0f, 1f) * (optionCount - 1)
    return (1f - abs(visualSlot - index)).coerceIn(0f, 1f)
}

@Composable
private fun RoundsSelector(
    value: Int,
    availableValues: List<Int>,
    onValueChange: (Int) -> Unit,
    animationProfile: AnimationProfile,
    compact: Boolean = false
) {
    val currentValue = availableValues.minByOrNull { abs(it - value) } ?: availableValues.first()
    var requestedRounds by remember(availableValues) { mutableIntStateOf(currentValue) }
    var settleRequest by remember(availableValues) { mutableIntStateOf(0) }
    val targetFraction = MultiplayerSetupSelectionPolicy.roundTrackFraction(
        value = requestedRounds,
        options = availableValues
    )
    val visualFraction = remember(availableValues) { Animatable(targetFraction) }
    val animationScope = rememberCoroutineScope()
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val latestPlayInteractionSound = rememberUpdatedState(LocalInteractiveButtonSound.current)
    val thumbSize = if (compact) 40.dp else 52.dp
    val sliderHeight = if (compact) 44.dp else 58.dp
    val density = LocalDensity.current

    LaunchedEffect(currentValue, availableValues) {
        requestedRounds = currentValue
    }

    LaunchedEffect(targetFraction, animationProfile, settleRequest) {
        val transition = MultiplayerSetupSelectionPolicy.transition(
            currentVisualFraction = visualFraction.value,
            targetFraction = targetFraction,
            profile = animationProfile
        )
        if (transition.animation.isImmediate) {
            visualFraction.snapTo(transition.targetFraction)
        } else {
            visualFraction.animateTo(
                targetValue = transition.targetFraction,
                animationSpec = tween(transition.animation.durationMillis)
            )
        }
    }

    fun selectRound(rounds: Int) {
        if (rounds != requestedRounds) latestPlayInteractionSound.value?.invoke()
        requestedRounds = rounds
        settleRequest += 1
        latestOnValueChange.value(rounds)
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        if (availableValues.size == 1) {
            Box(
                modifier = Modifier.fillMaxWidth().height(if (compact) 44.dp else 58.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(.78f)
                        .height(8.dp)
                        .background(SetupGreenDark, RoundedCornerShape(8.dp))
                )
                RoundsThumb(currentValue, compact)
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sliderHeight)
            ) {
                val containerWidth = maxWidth
                val containerHeight = maxHeight
                val thumbRadiusPx = with(density) { thumbSize.toPx() / 2f }
                val trackTravelPx = with(density) {
                    (containerWidth - thumbSize).toPx().coerceAtLeast(1f)
                }

                fun fractionAt(positionX: Float): Float =
                    ((positionX - thumbRadiusPx) / trackTravelPx).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Número de rondas"
                            progressBarRangeInfo = ProgressBarRangeInfo(
                                current = visualFraction.value,
                                range = 0f..1f,
                                steps = (availableValues.size - 2).coerceAtLeast(0)
                            )
                            setProgress { requestedFraction ->
                                selectRound(
                                    MultiplayerSetupSelectionPolicy.roundAtTrackFraction(
                                        fraction = requestedFraction,
                                        options = availableValues
                                    )
                                )
                                true
                            }
                        }
                        .pointerInput(availableValues, thumbRadiusPx, trackTravelPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val downX = down.position.x
                                var dragging = false
                                var draggedFraction = visualFraction.value

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    val deltaX = change.position.x - downX

                                    if (!dragging && abs(deltaX) > viewConfiguration.touchSlop) {
                                        dragging = true
                                    }
                                    if (dragging) {
                                        val nextFraction = fractionAt(change.position.x)
                                        draggedFraction = nextFraction
                                        if (change.pressed) {
                                            animationScope.launch {
                                                visualFraction.snapTo(nextFraction)
                                            }
                                        }
                                        change.consume()
                                    }

                                    if (!change.pressed) {
                                        if (dragging) {
                                            val releaseFraction = draggedFraction
                                            val releaseRounds =
                                                MultiplayerSetupSelectionPolicy.roundAtTrackFraction(
                                                    fraction = releaseFraction,
                                                    options = availableValues
                                                )
                                            animationScope.launch {
                                                visualFraction.snapTo(releaseFraction)
                                                selectRound(releaseRounds)
                                            }
                                        } else {
                                            selectRound(
                                                MultiplayerSetupSelectionPolicy.roundAtTrackFraction(
                                                    fraction = fractionAt(downX),
                                                    options = availableValues
                                                )
                                            )
                                        }
                                        change.consume()
                                        break
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val startX = thumbRadiusPx
                        val endX = size.width - thumbRadiusPx
                        val centerY = size.height / 2f
                        val activeX = startX + (endX - startX) * visualFraction.value
                        val trackStroke = 4.dp.toPx()

                        drawLine(
                            color = Color(0xFFB7B7B7),
                            start = Offset(startX, centerY),
                            end = Offset(endX, centerY),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = SetupGreenDark,
                            start = Offset(startX, centerY),
                            end = Offset(activeX, centerY),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )
                    }

                    val thumbOffsetX = (containerWidth - thumbSize) * visualFraction.value
                    val thumbOffsetY = (containerHeight - thumbSize) / 2
                    val thumbValue = MultiplayerSetupSelectionPolicy.roundAtTrackFraction(
                        fraction = visualFraction.value,
                        options = availableValues
                    )
                    RoundsThumb(
                        value = thumbValue,
                        compact = compact,
                        modifier = Modifier.offset(x = thumbOffsetX, y = thumbOffsetY)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundsThumb(
    value: Int,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(if (compact) 40.dp else 52.dp),
        shape = CircleShape,
        color = SetupGreenDark
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = value.toString(),
                color = AdoWhite,
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 18.sp else 22.sp
            )
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    borderWidth: Dp = TabletSetupBorderWidth
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.interactiveClickable(onClick = onClick),
        shape = shape,
        color = background,
        border = BorderStroke(borderWidth, AdoWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (compact) 10.dp else 22.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = AdoWhite,
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 16.sp else 24.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(if (compact) 8.dp else 18.dp))
            FinalSpriteIcon(
                R.drawable.setup_icon_next,
                Modifier.size(
                    width = if (compact) 30.dp else 44.dp,
                    height = if (compact) 26.dp else 38.dp
                ),
                "Siguiente"
            )
        }
    }
}
