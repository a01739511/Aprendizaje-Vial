package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.delay
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRedDark
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRedLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics

private val SetupFont = FontFamily.SansSerif
private val SetupGreenDark = Color(0xFF1F6E2B)
private val SetupCardShape = RoundedCornerShape(20.dp)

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
    musicEnabled: Boolean,
    onMusicToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val availableRoundOptions = roundOptionsFor(MiniGameOptions.size)
    val safeRounds = availableRoundOptions.minByOrNull { abs(it - rounds) } ?: 1
    LaunchedEffect(rounds, safeRounds) {
        if (rounds != safeRounds) onRoundsChange(safeRounds)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        SetupHeader(
            title = "CONFIGURA TU PARTIDA",
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(
                    horizontal = responsive.horizontalGutter,
                    vertical = responsive.topGutter
                ),
            compact = responsive.isCompact
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (responsive.isCompact) 58.dp else 92.dp,
                    bottom = if (responsive.isCompact) 60.dp else 16.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            val cardGap = if (responsive.isCompact) responsive.cardGap else 36.dp
            val cardWidth = if (responsive.isCompact) {
                ((maxWidth * .92f) - cardGap * 2) / 3
            } else {
                minOf(maxWidth * .27f, 500.dp)
            }
            val cardHeight = if (responsive.isCompact) {
                (maxHeight * .95f).coerceIn(260.dp, 300.dp)
            } else {
                (maxHeight * .50f).coerceIn(390.dp, 540.dp)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth(if (responsive.isCompact) .92f else .89f)
                    .offset(y = if (responsive.isCompact) 0.dp else (-10).dp),
                horizontalArrangement = Arrangement.spacedBy(cardGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupChoiceCard(
                    title = "JUGADORES",
                    subtitle = "¿Cuántos van a jugar?",
                    iconRes = R.drawable.setup_icon_players,
                    patternRes = R.drawable.setup_pattern_players,
                    headerColor = AdoRed,
                    patternTint = AdoRedDark,
                    width = cardWidth,
                    height = cardHeight,
                    compact = responsive.isCompact
                ) {
                    PlayerSelector(
                        value = players,
                        onValueChange = onPlayersChange,
                        compact = responsive.isCompact
                    )
                }
                SetupChoiceCard(
                    title = "EQUIPOS",
                    subtitle = "¿Se juega por equipos?",
                    iconRes = R.drawable.setup_icon_teams,
                    patternRes = R.drawable.setup_pattern_teams,
                    headerColor = AdoPurpleDeep,
                    patternTint = AdoPurple,
                    width = cardWidth,
                    height = cardHeight,
                    compact = responsive.isCompact
                ) {
                    TeamSelector(
                        value = teams,
                        onValueChange = onTeamsChange,
                        compact = responsive.isCompact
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
                    width = cardWidth,
                    height = cardHeight,
                    compact = responsive.isCompact
                ) {
                    RoundsSelector(
                        value = safeRounds,
                        availableValues = availableRoundOptions,
                        onValueChange = onRoundsChange,
                        compact = responsive.isCompact
                    )
                }
            }
        }

        ActionButton(
            label = "SIGUIENTE",
            background = AdoRed,
            onClick = { onNext(players, teams, safeRounds) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = responsive.bottomGutter)
                .fillMaxWidth(if (responsive.isCompact) .24f else .28f)
                .height(responsive.controlHeight),
            compact = responsive.isCompact
        )

        MusicToggleButton(
            musicEnabled = musicEnabled,
            onMusicToggle = onMusicToggle,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = responsive.horizontalGutter / 2, bottom = responsive.bottomGutter)
                .size(responsive.utilityButtonSize),
            iconSize = if (responsive.isCompact) 30.dp else 42.dp
        )
    }
}

private data class MiniGameOption(
    val id: String,
    val title: String,
    val color: Color,
    val artworkRes: Int
)

private val MiniGameOptions = listOf(
    // Temporary stress-test data: three entries for each current minigame.
    MiniGameOption("memorama", "Memorama", Color(0xFF7A45A7), R.drawable.minigame_memorama),
    MiniGameOption("memorama-2", "Memorama 2", Color(0xFF7A45A7), R.drawable.minigame_memorama),
    MiniGameOption("memorama-3", "Memorama 3", Color(0xFF7A45A7), R.drawable.minigame_memorama),
    MiniGameOption("cruza-calle", "Cruza la calle", Color(0xFF16A9CF), R.drawable.minigame_cruza_calle),
    MiniGameOption("cruza-calle-2", "Cruza la calle 2", Color(0xFF16A9CF), R.drawable.minigame_cruza_calle),
    MiniGameOption("cruza-calle-3", "Cruza la calle 3", Color(0xFF16A9CF), R.drawable.minigame_cruza_calle),
    MiniGameOption("puntos-calma", "Puntos de calma", Color(0xFF4FB5A5), R.drawable.minigame_puntos_calma),
    MiniGameOption("puntos-calma-2", "Puntos de calma 2", Color(0xFF4FB5A5), R.drawable.minigame_puntos_calma),
    MiniGameOption("puntos-calma-3", "Puntos de calma 3", Color(0xFF4FB5A5), R.drawable.minigame_puntos_calma),
    MiniGameOption("frena-tiempo", "Frena a tiempo", Color(0xFF1B2DBA), R.drawable.minigame_frena_tiempo),
    MiniGameOption("frena-tiempo-2", "Frena a tiempo 2", Color(0xFF1B2DBA), R.drawable.minigame_frena_tiempo),
    MiniGameOption("frena-tiempo-3", "Frena a tiempo 3", Color(0xFF1B2DBA), R.drawable.minigame_frena_tiempo)
)

private val SupportedRoundOptions = listOf(1, 3, 5)

private fun roundOptionsFor(miniGameCount: Int): List<Int> =
    SupportedRoundOptions.filter { it <= miniGameCount }.ifEmpty { listOf(1) }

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
    modifier: Modifier = Modifier
) {
    val availableMiniGames = MiniGameOptions
    val validRoundOptions = roundOptionsFor(availableMiniGames.size)
    val selectionLimit = if (availableMiniGames.isEmpty()) {
        0
    } else {
        validRoundOptions.minByOrNull { abs(it - rounds) } ?: validRoundOptions.first()
    }
    var showRandomScreen by rememberSaveable { mutableStateOf(false) }
    val availableMiniGameIds = availableMiniGames.map { it.id }.toSet()
    val selectedGameIds = selectedMiniGameIds
        .asSequence()
        .filter { it in availableMiniGameIds }
        .distinct()
        .take(selectionLimit)
        .toList()
    val selectedOrderByGame = selectedGameIds.withIndex().associate { (order, gameId) ->
        gameId to order + 1
    }
    val selectMiniGame: (String) -> Unit = { gameId ->
        val nextSelection = when {
            gameId in selectedGameIds -> selectedGameIds - gameId
            selectedGameIds.size < selectionLimit -> selectedGameIds + gameId
            else -> selectedGameIds.drop(1) + gameId
        }
        onSelectedMiniGameIdsChange(nextSelection)
    }

    if (showRandomScreen) {
        MiniGameRandomScreen(
            miniGames = availableMiniGames,
            rounds = selectionLimit,
            onSelectionConfirmed = { randomSelection ->
                onSelectedMiniGameIdsChange(randomSelection)
                showRandomScreen = false
                onPlay()
            },
            modifier = modifier
        )
        return
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        SetupHeader(
            title = "SELECTOR DE MINIJUEGOS",
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(
                    horizontal = responsive.horizontalGutter,
                    vertical = responsive.topGutter
                ),
            compact = responsive.isCompact
        )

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

            Column(
                modifier = Modifier
                    .fillMaxWidth(if (responsive.isCompact) .94f else .82f)
                    .fillMaxHeight(if (responsive.isCompact) .96f else .88f)
                    .offset(y = if (responsive.isCompact) 0.dp else (-34).dp),
                verticalArrangement = Arrangement.spacedBy(if (responsive.isCompact) 8.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MiniGameGridPanel(
                    miniGames = availableMiniGames,
                    selectedOrderByGame = selectedOrderByGame,
                    onMiniGameClick = selectMiniGame,
                    compact = responsive.isCompact,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(.84f),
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
                        onClick = { showRandomScreen = true },
                        compact = responsive.isCompact,
                        modifier = Modifier
                            .size(settingsBarHeight)
                    )
                    MiniGamePlayButton(
                        enabled = selectedGameIds.size == selectionLimit,
                        onClick = onPlay,
                        modifier = Modifier
                            .width(playButtonWidth)
                        .height(settingsBarHeight),
                        compact = responsive.isCompact
                    )
                }
            }
        }

        MusicToggleButton(
            musicEnabled = musicEnabled,
            onMusicToggle = onMusicToggle,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = responsive.horizontalGutter / 2, bottom = responsive.bottomGutter)
                .size(responsive.utilityButtonSize),
            iconSize = if (responsive.isCompact) 30.dp else 42.dp
        )
    }
}

@Composable
private fun MiniGameGridPanel(
    miniGames: List<MiniGameOption>,
    selectedOrderByGame: Map<String, Int>,
    onMiniGameClick: (String) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = AdoPurpleDeep.copy(alpha = .76f),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .72f))
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val horizontalInset = if (compact) 14.dp else (maxWidth * .09f).coerceIn(24.dp, 92.dp)
            val verticalInset = if (compact) 12.dp else (maxHeight * .085f).coerceIn(24.dp, 46.dp)
            val gridHorizontalSpacing = if (compact) 12.dp else 22.dp
            val gridVerticalSpacing = if (compact) 10.dp else 20.dp
            val contentWidth = (maxWidth - horizontalInset * 2).coerceAtLeast(1.dp)
            val contentHeight = (maxHeight - verticalInset * 2).coerceAtLeast(1.dp)
            val compactMinimumCardWidth = 96.dp
            val visibleCardsAtMinimumWidth = (
                (contentWidth.value + gridHorizontalSpacing.value) /
                    (compactMinimumCardWidth.value + gridHorizontalSpacing.value)
                ).toInt()
            // A compact screen gets one centered row only when six cards can
            // fit at a readable width. Otherwise the catalog remains two rows.
            val usesSingleRow = compact && miniGames.size > 5 && visibleCardsAtMinimumWidth > 5
            val verticalTargetCardWidth = (contentHeight - 42.dp).coerceAtLeast(120.dp)
            val visibleCardsAtVerticalTarget = (
                (contentWidth.value + gridHorizontalSpacing.value) /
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
            val needsHorizontalScroll = miniGames.size > visibleColumns
            val cardWidth = (
                contentWidth -
                    gridHorizontalSpacing * (visibleColumns - 1)
                ) / visibleColumns
            val compactTwoRowCardWidth = (
                ((contentHeight - gridVerticalSpacing) / 2) - 42.dp
            ).coerceIn(88.dp, 132.dp)
            val singleRowCardWidth = cardWidth.coerceAtLeast(96.dp)
            val rowCardWidth = if (usesSingleRow) singleRowCardWidth
            else if (compact) compactTwoRowCardWidth else cardWidth
            val rowCardHeight = if (usesSingleRow) {
                minOf(contentHeight, rowCardWidth + 42.dp)
            } else {
                ((contentHeight - gridVerticalSpacing) / 2)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalInset, vertical = verticalInset),
                contentAlignment = Alignment.Center
            ) {
                if (usesSingleRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(
                                rememberScrollState(),
                                enabled = needsHorizontalScroll
                            ),
                        horizontalArrangement = Arrangement.spacedBy(
                            gridHorizontalSpacing,
                            if (needsHorizontalScroll) Alignment.Start else Alignment.CenterHorizontally
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        miniGames.forEach { game ->
                            MiniGameCard(
                                game = game,
                                selectedOrder = selectedOrderByGame[game.id],
                                onClick = { onMiniGameClick(game.id) },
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
                        .horizontalScroll(
                            rememberScrollState(),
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
        }
    }
}

@Composable
private fun MiniGameCard(
    game: MiniGameOption,
    selectedOrder: Int?,
    onClick: () -> Unit,
    fitToHeight: Boolean = true,
    modifier: Modifier = Modifier
) {
    val selected = selectedOrder != null
    BoxWithConstraints(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        val squareSize = if (fitToHeight) {
            minOf(maxWidth, (maxHeight - 42.dp).coerceAtLeast(1.dp))
        } else {
            maxWidth
        }
        Column(
            modifier = if (fitToHeight) Modifier.fillMaxSize() else Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (fitToHeight) Arrangement.Center else Arrangement.Top
        ) {
        Surface(
            modifier = Modifier
                .size(squareSize),
            shape = RoundedCornerShape(14.dp),
            color = game.color,
            border = BorderStroke(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) AdoRedLight else AdoWhite.copy(alpha = .92f)
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                Image(
                    painter = painterResource(game.artworkRes),
                    contentDescription = game.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                if (selectedOrder != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(32.dp),
                        shape = CircleShape,
                        color = AdoRed,
                        border = BorderStroke(2.dp, AdoWhite)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = selectedOrder.toString(),
                                color = AdoWhite,
                                fontFamily = SetupFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = game.title,
            modifier = Modifier.width(squareSize),
            color = AdoWhite,
            fontFamily = SetupFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            style = TextStyle(
                lineHeight = 16.sp,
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
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = AdoPurpleDeep.copy(alpha = .78f),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .76f))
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
    enabled: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (enabled) AdoRed else AdoPurpleDeep.copy(alpha = .42f),
        border = BorderStroke(
            1.dp,
            if (enabled) AdoWhite.copy(alpha = .78f) else AdoWhite.copy(alpha = .34f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "JUGAR",
                color = if (enabled) AdoWhite else AdoWhite.copy(alpha = .42f),
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 12.sp else 15.sp,
                letterSpacing = .4.sp
            )
        }
    }
}

@Composable
private fun MiniGameRandomButton(
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = CircleShape,
        color = AdoPurpleDeep.copy(alpha = .82f),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .78f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            FinalSpriteIcon(
                resource = R.drawable.minigame_icon_random,
                modifier = Modifier.size(if (compact) 29.dp else 43.dp),
                contentDescription = "Al azar"
            )
        }
    }
}

@Composable
private fun MiniGameRandomScreen(
    miniGames: List<MiniGameOption>,
    rounds: Int,
    onSelectionConfirmed: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val gameSignature = miniGames.joinToString(separator = "|") { it.id }
    val reelCount = rounds.coerceAtLeast(1)
    var reelIndexes by rememberSaveable(gameSignature, reelCount) {
        mutableStateOf(List(reelCount) { index ->
            if (miniGames.isEmpty()) 0 else index % miniGames.size
        })
    }
    var isSpinning by rememberSaveable(gameSignature, reelCount) { mutableStateOf(false) }

    LaunchedEffect(gameSignature, reelCount) {
        if (miniGames.isEmpty()) {
            onSelectionConfirmed(emptyList())
            return@LaunchedEffect
        }

        isSpinning = true
        val remainingIndexes = miniGames.indices.toMutableList()
        val targetIndexes = mutableListOf<Int>()
        val initialSpinFrames = 14
        val initialSpinDelay = 150L
        val initialSpinDelayStep = 8L

        repeat(initialSpinFrames) { frame ->
            reelIndexes = reelIndexes.map { currentIndex ->
                (currentIndex + 1) % miniGames.size
            }
            delay(initialSpinDelay + frame * initialSpinDelayStep)
        }

        val stoppedReels = mutableSetOf<Int>()
        repeat(reelCount) { reelIndex ->
            val currentIndex = reelIndexes[reelIndex]
            val decelerationFrames = 4
            val soonVisibleIndexes = (1..decelerationFrames)
                .map { step -> (currentIndex + step) % miniGames.size }
                .toSet()
            val safeRemainingIndexes = remainingIndexes.filter {
                it != currentIndex && it !in soonVisibleIndexes
            }
            val fallbackRemainingIndexes = remainingIndexes.filter { it != currentIndex }
            val candidates = when {
                safeRemainingIndexes.isNotEmpty() -> safeRemainingIndexes
                fallbackRemainingIndexes.isNotEmpty() -> fallbackRemainingIndexes
                else -> listOf(currentIndex)
            }
            val targetIndex = candidates.random()
            remainingIndexes.remove(targetIndex)
            targetIndexes += targetIndex

            repeat(decelerationFrames) { frame ->
                reelIndexes = reelIndexes.mapIndexed { index, currentIndex ->
                    when {
                        index in stoppedReels -> currentIndex
                        else -> (currentIndex + 1) % miniGames.size
                    }
                }
                delay(58L + frame * 14L)
            }
            reelIndexes = reelIndexes.mapIndexed { index, currentIndex ->
                if (index == reelIndex) targetIndex else currentIndex
            }
            stoppedReels += reelIndex
            delay(86L)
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
                            modifier = Modifier.size(squareSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniGameSlotSquare(
    game: MiniGameOption?,
    isSpinning: Boolean,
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
                Image(
                    painter = painterResource(game.artworkRes),
                    contentDescription = game.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Crop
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
        color = AdoWhite,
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
            .background(AdoWhite.copy(alpha = .74f))
    )
}

@Composable
private fun SetupHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Box(modifier.height(if (compact) 44.dp else 56.dp)) {
        AdoBackButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
            buttonSize = if (compact) 44.dp else 56.dp,
            iconSize = if (compact) 26.dp else 32.dp,
            containerAlpha = .72f,
            borderAlpha = .70f
        )
        Text(
            text = title,
            modifier = Modifier.align(Alignment.Center),
            color = AdoWhite,
            fontFamily = SetupFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 20.sp else 28.sp,
            textAlign = TextAlign.Center
        )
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
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.size(width = width, height = height),
        shape = SetupCardShape,
        color = AdoWhite,
        border = BorderStroke(2.dp, AdoWhite)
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
                        width = if (compact) 92.dp else 132.dp,
                        height = if (compact) 104.dp else 154.dp
                    )
                    R.drawable.setup_icon_teams -> Modifier.size(
                        width = if (compact) 108.dp else 166.dp,
                        height = if (compact) 74.dp else 112.dp
                    )
                    else -> Modifier.size(
                        width = if (compact) 108.dp else 166.dp,
                        height = if (compact) 78.dp else 120.dp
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
                horizontalAlignment = Alignment.CenterHorizontally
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
                Text(
                    text = subtitle,
                    color = AdoInk,
                    fontFamily = SetupFont,
                    fontSize = if (compact) 12.sp else 17.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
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
    compact: Boolean = false
) {
    val options = listOf(2, 3, 4)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 52.dp else 70.dp)
            .clip(SetupCardShape)
            .background(AdoWhite)
            .border(2.dp, AdoInk, SetupCardShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, option ->
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onValueChange(option) },
                    shape = SetupCardShape,
                    color = if (value == option) AdoRed else AdoWhite,
                    border = if (value == option) BorderStroke(2.dp, AdoWhite) else null
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = option.toString(),
                            color = if (value == option) AdoWhite else AdoInk,
                            fontFamily = SetupFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (compact) 20.sp else 25.sp
                        )
                    }
                }
                if (index < options.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(44.dp)
                            .background(AdoInk)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamSelector(
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    compact: Boolean = false
) {
    Box(modifier = Modifier.fillMaxWidth().height(if (compact) 64.dp else 86.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 52.dp else 70.dp)
                .clip(SetupCardShape)
                .background(AdoWhite)
                .border(2.dp, AdoInk, SetupCardShape),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
    ) {
                ToggleSegment(
                    label = "NO",
                    selected = !value,
                    selectedColor = AdoPurpleDeep,
                    onClick = { onValueChange(false) },
                    modifier = Modifier.weight(1f),
                    compact = compact
                )
                Box(Modifier.width(2.dp).height(44.dp).background(AdoInk))
                ToggleSegment(
                    label = "SÍ",
                    selected = value,
                    selectedColor = AdoPurpleDeep,
                    onClick = { onValueChange(true) },
                    modifier = Modifier.weight(1f),
                    compact = compact
                )
            }
        }

        val pointerAlignment = if (value) Alignment.TopEnd else Alignment.TopStart
        if (compact) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(.5f)
                    .height(64.dp)
                    .align(pointerAlignment)
            ) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                        // The selected segment ends at 48.dp after its
                        // internal padding and border. Start the pointer
                        // there so it touches the filled purple surface.
                        .offset(y = 48.dp)
                        .size(width = 22.dp, height = 13.dp)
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
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(.5f)
                    .height(86.dp)
                    .align(pointerAlignment)
            ) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-3).dp)
                        .size(width = 30.dp, height = 18.dp)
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
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        shape = SetupCardShape,
        color = if (selected) selectedColor else AdoWhite,
        border = if (selected) BorderStroke(2.dp, AdoWhite) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (selected) AdoWhite else AdoInk,
                fontFamily = SetupFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 20.sp else 25.sp,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoundsSelector(
    value: Int,
    availableValues: List<Int>,
    onValueChange: (Int) -> Unit,
    compact: Boolean = false
) {
    val currentValue = availableValues.minByOrNull { abs(it - value) } ?: availableValues.first()
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.Transparent,
        activeTrackColor = SetupGreenDark,
        inactiveTrackColor = Color(0xFFB7B7B7),
        activeTickColor = SetupGreenDark,
        inactiveTickColor = Color.Transparent
    )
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
            Slider(
                value = currentValue.toFloat(),
                onValueChange = { rawValue ->
                    val snapped = availableValues.minByOrNull { abs(it - rawValue) } ?: currentValue
                    onValueChange(snapped)
                },
                valueRange = availableValues.first().toFloat()..availableValues.last().toFloat(),
                steps = (availableValues.size - 2).coerceAtLeast(0),
                modifier = Modifier.fillMaxWidth().height(if (compact) 44.dp else 58.dp),
                colors = sliderColors,
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        colors = sliderColors,
                        thumbTrackGapSize = 0.dp,
                        trackInsideCornerSize = 0.dp
                    )
                },
                thumb = { RoundsThumb(currentValue, compact) }
            )
        }
    }
}

@Composable
private fun RoundsThumb(value: Int, compact: Boolean = false) {
    Surface(
        modifier = Modifier.size(if (compact) 40.dp else 52.dp),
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
    compact: Boolean = false
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = shape,
        color = background,
        border = BorderStroke(2.dp, AdoWhite)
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
