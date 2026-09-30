package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.cup.CupPodiumData
import mx.tec.a01739511.aprendizajevial.core.multiplayer.MultiplayerMode
import mx.tec.a01739511.aprendizajevial.core.podium.PodiumCatalog
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoGold
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite
import mx.tec.a01739511.aprendizajevial.ui.theme.appResponsiveMetrics

private val PodiumFont = FontFamily.SansSerif

private const val FrameAspectRatio = 1243f / 627f
// The phone uses the compact proportion of the supplied team artwork. Tablet keeps its existing
// proportion so the layout that already works there is not disturbed.
private const val CompactTeamFrameAspectRatio = .78f
private const val TabletTeamFrameAspectRatio = 1.10f
private const val PodiumOverlapRatio = .72f
private const val IndividualPodiumContentScale = .75f
private const val TeamPodiumContentScale = .702f
private const val CompactTeamPodiumContentScale = .68f
// Keep the team slots available for layout, but make the actual frame/base artwork visibly
// smaller on phone; characters stay prominent so the podium does not feel empty.
private const val CompactTeamArtScale = .90f
private const val CharacterHeightRatio = .50f
private const val TeamCharacterHeightRatio = .62f
private const val TeamCharacterPairHeightRatio = .60f
private const val CharacterBaseAdjustment = 11f
// The compact team artwork uses a shorter curtain proportion, so its platform surface
// sits higher relative to the character group than it does on the tablet composition.
private const val CompactTeamCharacterAdjustment = -9f
private const val TabletFirstPlaceTeamCharacterAdjustment = 21f
private const val TabletSecondPlaceTeamCharacterAdjustment = 6f
private const val RiseOvershootRatio = .05f
private const val RiseStartRatio = 1.04f
private const val PodiumRevealDelayMillis = 800L
private const val PodiumRevealDurationMillis = 1000
private const val PodiumToFirstCardDelayMillis = 120L
private const val CurtainRevealDurationMillis = 520
private const val CardToCharacterDelayMillis = 90L
private const val CharacterRiseDurationMillis = 600
private const val CharacterSettleDurationMillis = 180
private const val BetweenPlayersPauseMillis = 60L
private const val ConfettiDelayMillis = 80L
private const val ConfettiDurationMillis = 4800

private data class PodiumParticipant(
    val playerNumber: Int
)

private data class PodiumEntry(
    val members: List<PodiumParticipant>,
    val rank: Int,
    val label: String,
    val isTeam: Boolean
)

private data class PodiumVisual(
    val rank: Int,
    val baseWidthUnits: Float,
    val baseHeightUnits: Float,
    val baseResource: Int,
    val frameAspectRatio: Float,
    val labelTopFraction: Float,
    val labelHeightFraction: Float,
    // Normalized distance from the top of the base drawable to the shared
    // character baseline. This is independent of the frame's height.
    val characterBaseFraction: Float = 0f
)

private enum class PodiumAnimationPhase {
    WAITING,
    RISING_BEHIND_PODIUM,
    SETTLING_IN_FRONT,
    SETTLED
}

private enum class PodiumAdvanceStage {
    PODIUM_REVEAL,
    CURTAIN_REVEAL,
    CHARACTERS,
    COMPLETE
}

private data class ConfettiParticle(
    val startX: Float,
    val startY: Float,
    val driftX: Float,
    val fallDistance: Float,
    val delay: Float,
    val duration: Float,
    val size: Float,
    val rotation: Float,
    val spin: Float,
    val swayPhase: Float,
    val color: Color,
    val kind: Int
)

private class PodiumAnimationController(slotCount: Int) {
    private val completionSignals = List(slotCount) { CompletableDeferred<Unit>() }
    private val curtainReady = CompletableDeferred<Unit>()
    private var podiumRevealAccelerated = false
    private var curtainRevealAccelerated = false
    private var acceleratedAppearanceIndex = -1

    private var advanceStage = PodiumAdvanceStage.PODIUM_REVEAL

    var activeAppearanceIndex by mutableStateOf(0)
        private set

    fun requestAdvance(maxSlots: Int) {
        when (advanceStage) {
            PodiumAdvanceStage.PODIUM_REVEAL -> podiumRevealAccelerated = true
            PodiumAdvanceStage.CURTAIN_REVEAL -> curtainRevealAccelerated = true
            PodiumAdvanceStage.CHARACTERS -> {
                val activeIndex = activeAppearanceIndex
                if (activeIndex in 0 until maxSlots && acceleratedAppearanceIndex != activeIndex) {
                    acceleratedAppearanceIndex = activeIndex
                }
            }
            PodiumAdvanceStage.COMPLETE -> Unit
        }
    }

    fun isPodiumRevealAccelerated(): Boolean = podiumRevealAccelerated

    fun isCurtainRevealAccelerated(): Boolean = curtainRevealAccelerated

    fun isAccelerated(appearanceIndex: Int): Boolean =
        acceleratedAppearanceIndex == appearanceIndex

    fun markStarted(appearanceIndex: Int) {
        activeAppearanceIndex = appearanceIndex
    }

    suspend fun awaitTurn(appearanceIndex: Int) {
        if (appearanceIndex == 0) {
            curtainReady.await()
            delay(CardToCharacterDelayMillis)
        } else {
            completionSignals[appearanceIndex - 1].await()
            delay(BetweenPlayersPauseMillis)
        }
    }

    fun markCurtainReady() {
        advanceStage = PodiumAdvanceStage.CHARACTERS
        curtainReady.complete(Unit)
    }

    fun markPodiumRevealFinished() {
        advanceStage = PodiumAdvanceStage.CURTAIN_REVEAL
    }

    fun markFinished(appearanceIndex: Int) {
        activeAppearanceIndex = appearanceIndex + 1
        if (appearanceIndex == completionSignals.lastIndex) {
            advanceStage = PodiumAdvanceStage.COMPLETE
        }
        completionSignals[appearanceIndex].complete(Unit)
    }

    suspend fun awaitAllFinished() {
        completionSignals.lastOrNull()?.await()
    }
}

private val FourPlayerDisplayOrder = listOf(4, 2, 1, 3)
private val ThreePlayerDisplayOrder = listOf(2, 1, 3)
private val TwoPlayerDisplayOrder = listOf(2, 1)

@Composable
fun PodiumScreen(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
    catalog: PodiumCatalog = PodiumCatalog.default(),
    podiumData: CupPodiumData? = null
) {
    val displayEntries = remember(players, teams, rounds, podiumData) {
        buildPodiumEntries(players, teams, podiumData)
    }
    val animationController = remember(displayEntries) {
        PodiumAnimationController(displayEntries.size)
    }
    val podiumAlpha = remember { Animatable(0f) }
    val curtainProgress = remember { Animatable(0f) }
    var showHomeAction by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(false) }

    LaunchedEffect(players, teams, rounds, podiumData) {
        podiumAlpha.snapTo(0f)
        curtainProgress.snapTo(0f)
        showHomeAction = false
        showConfetti = false
        delayWithSpeed(
            durationMillis = PodiumRevealDelayMillis,
            speedMultiplier = { if (animationController.isPodiumRevealAccelerated()) 3f else 1f }
        )
        animatePodiumProgress(
            progress = podiumAlpha,
            durationMillis = PodiumRevealDurationMillis,
            easing = LinearOutSlowInEasing,
            animationController = animationController,
            speedMultiplier = { if (animationController.isPodiumRevealAccelerated()) 3f else 1f }
        )
        animationController.markPodiumRevealFinished()
        delayWithSpeed(
            durationMillis = PodiumToFirstCardDelayMillis,
            speedMultiplier = { if (animationController.isCurtainRevealAccelerated()) 3f else 1f }
        )
        animatePodiumProgress(
            progress = curtainProgress,
            durationMillis = CurtainRevealDurationMillis,
            easing = FastOutSlowInEasing,
            animationController = animationController,
            speedMultiplier = { if (animationController.isCurtainRevealAccelerated()) 3f else 1f }
        )
        animationController.markCurtainReady()
        animationController.awaitAllFinished()
        delay(ConfettiDelayMillis)
        showConfetti = true
        delay(500L)
        showHomeAction = true
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(animationController, displayEntries.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Release) {
                            animationController.requestAdvance(displayEntries.size)
                        }
                    }
                }
            }
    ) {
        val sidePadding = (maxWidth * .025f).coerceAtLeast(12.dp)
        val availableWidth = (maxWidth - sidePadding * 2).coerceAtLeast(1.dp)
        val gap = (maxWidth * .012f).coerceIn(8.dp, 20.dp)
        val responsive = appResponsiveMetrics(maxWidth, maxHeight)
        val totalBaseWidth = displayEntries.sumOf {
            podiumVisualFor(it.rank, it.isTeam, responsive.isCompact, catalog).baseWidthUnits.toDouble()
        }.dp
        val widthScale = ((availableWidth - gap * displayEntries.lastIndex) / totalBaseWidth)
            .coerceAtMost(1f)
        val maxSlotHeight = displayEntries.maxOf {
            val visual = podiumVisualFor(it.rank, it.isTeam, responsive.isCompact, catalog)
            visual.baseWidthUnits * visual.frameAspectRatio * curtainHeightScaleFor(it.rank) +
                visual.baseHeightUnits * (1f - podiumOverlapRatioFor(it.isTeam))
        }.dp
        val heightScale = ((maxHeight - 92.dp).coerceAtLeast(1.dp) / maxSlotHeight)
            .coerceAtMost(1f)
        val contentScale = when {
            teams && responsive.isCompact -> CompactTeamPodiumContentScale
            teams -> TeamPodiumContentScale
            else -> IndividualPodiumContentScale
        }
        val minimumScale = if (teams && responsive.isCompact) .20f else .26f
        val scale = (minOf(widthScale, heightScale) * contentScale)
            .coerceAtLeast(minimumScale)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 20.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sidePadding),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        displayEntries.forEach { entry ->
                            AnimatedPodiumSlot(
                                entry = entry,
                                appearanceIndex = displayEntries.size - entry.rank,
                                podiumAlpha = podiumAlpha.value,
                                curtainProgress = curtainProgress.value,
                                animationController = animationController,
                                scale = scale,
                                compact = responsive.isCompact,
                                catalog = catalog
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showHomeAction,
                            enter = fadeIn(animationSpec = tween(500))
                        ) {
                            HomeActionButton(onClick = onHome)
                        }
                    }
                }
            }
        }
        CelebrationConfetti(
            visible = showConfetti,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun buildParticipants(players: Int): List<PodiumParticipant> =
    (1..players.coerceIn(2, 4)).map(::PodiumParticipant)

private fun buildPodiumEntries(
    players: Int,
    teams: Boolean,
    podiumData: CupPodiumData?
): List<PodiumEntry> {
    val expectedMode = if (teams) MultiplayerMode.TEAMS else MultiplayerMode.NO_TEAMS
    if (podiumData?.mode == expectedMode) {
        return podiumData.standings.mapIndexed { index, standing ->
            val members = standing.memberIds.mapNotNull { memberId ->
                memberId.removePrefix("P").toIntOrNull()?.let(::PodiumParticipant)
            }
            val label = if (teams) {
                val teamLabel = if (standing.targetId == "left") "A" else "B"
                "#${standing.rank} EQUIPO $teamLabel · ${standing.points} pts"
            } else {
                "#${standing.rank} ${standing.targetId} · ${standing.points} pts"
            }
            PodiumEntry(
                members = members,
                rank = index + 1,
                label = label,
                isTeam = teams
            )
        }
    }

    val participants = buildParticipants(players)
    if (!teams) {
        return displayOrderFor(participants.size).map { rank ->
            PodiumEntry(
                members = listOf(participants[rank - 1]),
                rank = rank,
                label = "J${participants[rank - 1].playerNumber}",
                isTeam = false
            )
        }
    }

    val firstTeamSize = (participants.size + 1) / 2
    val teamMembers = listOf(
        participants.take(firstTeamSize),
        participants.drop(firstTeamSize)
    )
    return displayOrderFor(teamMembers.size).map { rank ->
        PodiumEntry(
        members = teamMembers[rank - 1],
        rank = rank,
        label = "EQUIPO ${('A'.code + rank - 1).toChar()}",
        isTeam = true
        )
    }
}

private fun displayOrderFor(playerCount: Int): List<Int> = when (playerCount) {
    4 -> FourPlayerDisplayOrder
    3 -> ThreePlayerDisplayOrder
    else -> TwoPlayerDisplayOrder
}

private fun podiumVisualFor(
    rank: Int,
    isTeam: Boolean,
    compact: Boolean,
    catalog: PodiumCatalog
): PodiumVisual {
    val descriptor = catalog.baseFor(rank, isTeam)
    if (descriptor != null) {
        return PodiumVisual(
            rank = descriptor.rank,
            baseWidthUnits = descriptor.widthUnits,
            baseHeightUnits = descriptor.heightUnits,
            baseResource = podiumBaseResourceFor(descriptor.assetKey),
            frameAspectRatio = if (isTeam) {
                if (compact) CompactTeamFrameAspectRatio else TabletTeamFrameAspectRatio
            } else {
                FrameAspectRatio
            },
            labelTopFraction = descriptor.labelTopFraction,
            labelHeightFraction = descriptor.labelHeightFraction,
            characterBaseFraction = descriptor.characterBaseFraction
        )
    }

    return legacyPodiumVisualFor(rank, isTeam, compact)
}

private fun podiumBaseResourceFor(assetKey: String): Int = when (assetKey) {
    "podium_base_individual_rank_1" -> R.drawable.podium_base_1
    "podium_base_individual_rank_2" -> R.drawable.podium_base_2
    "podium_base_individual_rank_3" -> R.drawable.podium_base_3
    "podium_base_individual_rank_4" -> R.drawable.podium_base_4
    "podium_base_team_rank_1" -> R.drawable.podium_team_base_1
    "podium_base_team_rank_2" -> R.drawable.podium_team_base_2
    else -> R.drawable.podium_base_4
}

private fun legacyPodiumVisualFor(rank: Int, isTeam: Boolean, compact: Boolean): PodiumVisual {
    if (isTeam) {
        return when (rank) {
            1 -> PodiumVisual(
                rank = 1,
                baseWidthUnits = 1484f,
                baseHeightUnits = 697f,
                baseResource = R.drawable.podium_team_base_1,
                frameAspectRatio = if (compact) CompactTeamFrameAspectRatio else TabletTeamFrameAspectRatio,
                labelTopFraction = .05f,
                labelHeightFraction = .11f,
                characterBaseFraction = .18f
            )
            else -> PodiumVisual(
                rank = 2,
                baseWidthUnits = 1303f,
                baseHeightUnits = 638f,
                baseResource = R.drawable.podium_team_base_2,
                frameAspectRatio = if (compact) CompactTeamFrameAspectRatio else TabletTeamFrameAspectRatio,
                labelTopFraction = .05f,
                labelHeightFraction = .11f,
                characterBaseFraction = .20f
            )
        }
    }

    return when (rank) {
        1 -> PodiumVisual(1, 338f, 278f, R.drawable.podium_base_1, FrameAspectRatio, .04f, .11f)
        2 -> PodiumVisual(2, 294f, 218f, R.drawable.podium_base_2, FrameAspectRatio, .04f, .11f)
        3 -> PodiumVisual(3, 304f, 181f, R.drawable.podium_base_3, FrameAspectRatio, .04f, .11f)
        else -> PodiumVisual(4, 294f, 165f, R.drawable.podium_base_4, FrameAspectRatio, .04f, .11f)
    }
}

private fun curtainHeightScaleFor(rank: Int): Float = when (rank) {
    1 -> 1.04f
    2 -> 1.08f
    3 -> 1.00f
    else -> .90f
}

private fun podiumOverlapRatioFor(isTeam: Boolean): Float =
    if (isTeam) .45f else PodiumOverlapRatio

@Composable
private fun AnimatedPodiumSlot(
    entry: PodiumEntry,
    appearanceIndex: Int,
    podiumAlpha: Float,
    curtainProgress: Float,
    animationController: PodiumAnimationController,
    scale: Float,
    compact: Boolean,
    catalog: PodiumCatalog,
    modifier: Modifier = Modifier
) {
    val rank = entry.rank
    val visual = podiumVisualFor(rank, entry.isTeam, compact, catalog)
    val artScale = if (entry.isTeam && compact) CompactTeamArtScale else 1f
    val slotWidth = (visual.baseWidthUnits * scale * artScale).dp
    val artWidth = slotWidth
    val baseHeight = (visual.baseHeightUnits * scale * artScale).dp
    val frameHeight = artWidth * visual.frameAspectRatio * curtainHeightScaleFor(rank)
    val overlap = baseHeight * podiumOverlapRatioFor(entry.isTeam)
    val slotHeight = frameHeight + baseHeight - overlap
    val characterBaseOffset = baseHeight * visual.characterBaseFraction + when {
        !entry.isTeam -> CharacterBaseAdjustment.dp
        compact -> CompactTeamCharacterAdjustment.dp
        rank == 1 -> TabletFirstPlaceTeamCharacterAdjustment.dp
        else -> TabletSecondPlaceTeamCharacterAdjustment.dp
    }
    val characterHeight = frameHeight * when {
        entry.isTeam && entry.members.size > 1 -> TeamCharacterPairHeightRatio
        entry.isTeam -> TeamCharacterHeightRatio
        entry.members.size > 1 -> .38f
        else -> CharacterHeightRatio
    }
    val characterWidths = entry.members.map { member ->
        val characterAspectRatio = catalog.characterFor(member.playerNumber)?.aspectRatio
            ?: characterAspectRatioFor(member.playerNumber)
        val requestedCharacterWidth = characterHeight * characterAspectRatio
        minOf(
            requestedCharacterWidth,
            artWidth * if (entry.members.size > 1) .43f else .88f
        )
    }
    val phase = remember(entry.label, rank) {
        mutableStateOf(PodiumAnimationPhase.WAITING)
    }
    val riseProgress = remember(entry.label, rank) { Animatable(0f) }
    val settleProgress = remember(entry.label, rank) { Animatable(0f) }

    LaunchedEffect(entry.label, rank, appearanceIndex) {
        phase.value = PodiumAnimationPhase.WAITING
        riseProgress.snapTo(0f)
        settleProgress.snapTo(0f)
        animationController.awaitTurn(appearanceIndex)
        animationController.markStarted(appearanceIndex)
        phase.value = PodiumAnimationPhase.RISING_BEHIND_PODIUM
        animatePodiumProgress(
            progress = riseProgress,
            durationMillis = CharacterRiseDurationMillis,
            easing = FastOutSlowInEasing,
            animationController = animationController,
            appearanceIndex = appearanceIndex
        )
        phase.value = PodiumAnimationPhase.SETTLING_IN_FRONT
        animatePodiumProgress(
            progress = settleProgress,
            durationMillis = CharacterSettleDurationMillis,
            easing = FastOutSlowInEasing,
            animationController = animationController,
            appearanceIndex = appearanceIndex
        )
        phase.value = PodiumAnimationPhase.SETTLED
        animationController.markFinished(appearanceIndex)
    }

    Box(
        modifier = modifier
            .width(slotWidth)
            .height(slotHeight),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .width(artWidth)
                .height(frameHeight)
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = frameHeight * (1f - curtainProgress))
            ) {
                if (entry.isTeam) {
                    TeamCurtain(
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.podium_frame),
                        contentDescription = "Marco de ${entry.label}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )
                }

                val labelHeight = (frameHeight * visual.labelHeightFraction).coerceIn(18.dp, 48.dp)
                val labelFontSize = (
                    labelHeight.value * if (entry.members.size > 1) .42f else .52f
                ).coerceIn(10f, 22f).sp
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = frameHeight * visual.labelTopFraction)
                        .fillMaxWidth(.68f)
                        .height(labelHeight)
                        .zIndex(2f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = entry.label,
                        color = AdoWhite,
                        fontFamily = PodiumFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = labelFontSize,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            lineHeight = labelFontSize,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )
                    )
                }
            }
        }

        val characterTranslation = rememberCharacterTranslation(
            characterHeight = characterHeight,
            phase = phase.value,
            riseProgress = riseProgress.value,
            settleProgress = settleProgress.value
        )
        val characterAlpha = when (phase.value) {
            PodiumAnimationPhase.RISING_BEHIND_PODIUM,
            PodiumAnimationPhase.SETTLING_IN_FRONT,
            PodiumAnimationPhase.SETTLED -> 1f
            else -> 0f
        }
        val characterIsInFront = phase.value == PodiumAnimationPhase.SETTLING_IN_FRONT ||
            phase.value == PodiumAnimationPhase.SETTLED

        if (characterIsInFront) {
            PodiumCharacterGroup(
                members = entry.members,
                characterWidths = characterWidths,
                characterHeight = characterHeight,
                characterTranslation = characterTranslation,
                characterAlpha = characterAlpha,
                catalog = catalog,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -baseHeight + characterBaseOffset)
                    .zIndex(1f)
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(slotWidth)
                    .height((slotHeight - baseHeight).coerceAtLeast(0.dp))
                    .clipToBounds()
            ) {
                PodiumCharacterGroup(
                    members = entry.members,
                    characterWidths = characterWidths,
                    characterHeight = characterHeight,
                    characterTranslation = characterTranslation,
                    characterAlpha = characterAlpha,
                    catalog = catalog,
                    modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = characterBaseOffset)
                )
            }
        }

        val podiumModifier = Modifier
            .align(Alignment.BottomCenter)
            .width(artWidth)
            .height(baseHeight)
            .then(
                if (entry.isTeam) {
                    Modifier
                } else {
                    Modifier.clip(
                        RoundedCornerShape(
                            bottomStart = (artWidth * .11f).coerceAtLeast(6.dp),
                            bottomEnd = (artWidth * .11f).coerceAtLeast(6.dp)
                        )
                    )
                }
            )
            .graphicsLayer { alpha = podiumAlpha }

        Image(
            painter = painterResource(visual.baseResource),
            contentDescription = "Podio del lugar $rank",
            modifier = podiumModifier,
            contentScale = ContentScale.FillBounds
        )

    }
}

@Composable
private fun TeamCurtain(
    modifier: Modifier
) {
    Canvas(modifier = modifier) {
        val outerRadius = size.width * .075f
        val border = 5.dp.toPx()
        val innerBorder = 8.dp.toPx()

        drawRoundRect(
            color = Color(0xFF040805),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(outerRadius, outerRadius)
        )
        drawRoundRect(
            color = Color(0xFF784291),
            topLeft = Offset(border, border),
            size = Size(size.width - border * 2f, size.height - border * 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                outerRadius - border,
                outerRadius - border
            )
        )
        drawRoundRect(
            color = Color(0xFFFBF5EF),
            topLeft = Offset(innerBorder, innerBorder),
            size = Size(size.width - innerBorder * 2f, size.height - innerBorder * 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                outerRadius - innerBorder,
                outerRadius - innerBorder
            )
        )

        val pillWidth = size.width * .62f
        val pillHeight = size.height * .11f
        drawRoundRect(
            color = Color(0xFF342345),
            topLeft = Offset((size.width - pillWidth) / 2f, size.height * .05f),
            size = Size(pillWidth, pillHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                pillHeight / 2f,
                pillHeight / 2f
            )
        )
    }
}

@Composable
private fun PodiumCharacterGroup(
    members: List<PodiumParticipant>,
    characterWidths: List<Dp>,
    characterHeight: Dp,
    characterTranslation: Offset,
    characterAlpha: Float,
    catalog: PodiumCatalog,
    modifier: Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom
    ) {
        members.forEachIndexed { index, participant ->
            PodiumCharacterImage(
                participant = participant,
                characterWidth = characterWidths[index],
                characterHeight = characterHeight,
                characterTranslation = characterTranslation,
                characterAlpha = characterAlpha,
                catalog = catalog,
                modifier = Modifier
            )
        }
    }
}

@Composable
private fun PodiumCharacterImage(
    participant: PodiumParticipant,
    characterWidth: Dp,
    characterHeight: Dp,
    characterTranslation: Offset,
    characterAlpha: Float,
    catalog: PodiumCatalog,
    modifier: Modifier
) {
    Image(
        painter = painterResource(characterResourceFor(participant.playerNumber, catalog)),
        contentDescription = "Personaje del jugador J${participant.playerNumber}",
        modifier = modifier
            .size(width = characterWidth, height = characterHeight)
            .graphicsLayer {
                translationX = characterTranslation.x
                translationY = characterTranslation.y
                alpha = characterAlpha
            },
        contentScale = ContentScale.Fit
    )
}

@Composable
private fun rememberCharacterTranslation(
    characterHeight: Dp,
    phase: PodiumAnimationPhase,
    riseProgress: Float,
    settleProgress: Float
): Offset {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val characterHeightPx = with(density) { characterHeight.toPx() }
    return when (phase) {
        PodiumAnimationPhase.WAITING -> Offset(0f, characterHeightPx * RiseStartRatio)
        PodiumAnimationPhase.RISING_BEHIND_PODIUM -> Offset(
            0f,
            lerp(
                start = characterHeightPx * RiseStartRatio,
                end = -characterHeightPx * RiseOvershootRatio,
                fraction = riseProgress
            )
        )
        PodiumAnimationPhase.SETTLING_IN_FRONT -> Offset(
            0f,
            lerp(
                start = -characterHeightPx * RiseOvershootRatio,
                end = 0f,
                fraction = settleProgress
            )
        )
        PodiumAnimationPhase.SETTLED -> Offset.Zero
    }
}

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)

private suspend fun animatePodiumProgress(
    progress: Animatable<Float, AnimationVector1D>,
    durationMillis: Int,
    easing: Easing,
    animationController: PodiumAnimationController,
    appearanceIndex: Int = -1,
    speedMultiplier: () -> Float = {
        if (animationController.isAccelerated(appearanceIndex)) 3f else 1f
    }
) {
    var elapsedMillis = progress.value * durationMillis
    var previousFrameNanos = 0L

    while (elapsedMillis < durationMillis) {
        val frameNanos = withFrameNanos { it }
        if (previousFrameNanos != 0L) {
            val frameDeltaMillis = ((frameNanos - previousFrameNanos) / 1_000_000L)
                .coerceAtMost(50L)
            elapsedMillis += frameDeltaMillis * speedMultiplier().coerceAtLeast(1f)
            val fraction = (elapsedMillis / durationMillis.toFloat()).coerceIn(0f, 1f)
            progress.snapTo(easing.transform(fraction))
        }
        previousFrameNanos = frameNanos
    }
    progress.snapTo(1f)
}

private suspend fun delayWithSpeed(
    durationMillis: Long,
    speedMultiplier: () -> Float
) {
    var elapsedMillis = 0L
    var previousFrameNanos = 0L

    while (elapsedMillis < durationMillis) {
        val frameNanos = withFrameNanos { it }
        if (previousFrameNanos != 0L) {
            val frameDeltaMillis = ((frameNanos - previousFrameNanos) / 1_000_000L)
                .coerceAtMost(50L)
            elapsedMillis += (frameDeltaMillis * speedMultiplier().coerceAtLeast(1f)).toLong()
        }
        previousFrameNanos = frameNanos
    }
}

private fun characterResourceFor(playerNumber: Int, catalog: PodiumCatalog): Int = when (
    catalog.characterFor(playerNumber)?.assetKey
) {
    "podium_character_player_1" -> R.drawable.podium_character_j1
    "podium_character_player_2" -> R.drawable.podium_character_j2
    "podium_character_player_3" -> R.drawable.podium_character_j3
    "podium_character_player_4" -> R.drawable.podium_character_j4
    else -> when (playerNumber) {
        1 -> R.drawable.podium_character_j1
        2 -> R.drawable.podium_character_j2
        3 -> R.drawable.podium_character_j3
        else -> R.drawable.podium_character_j4
    }
}

private fun characterAspectRatioFor(playerNumber: Int): Float = when (playerNumber) {
    1 -> 763f / 1000f
    2 -> 736f / 973f
    3 -> 734f / 970f
    else -> 795f / 945f
}

@Composable
private fun CelebrationConfetti(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val particles = remember { buildConfettiParticles() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(ConfettiDurationMillis, easing = LinearEasing)
            )
        } else {
            progress.snapTo(0f)
        }
    }

    if (!visible) return

    Canvas(modifier = modifier) {
        val animationProgress = progress.value
        particles.forEach { particle ->
            val elapsed = animationProgress - particle.delay
            if (elapsed > 0f) {
                val particleProgress = (elapsed / particle.duration).coerceIn(0f, 1f)
                val x = size.width * (particle.startX + particle.driftX * particleProgress) +
                    sin((particleProgress * PI.toFloat() * 2f + particle.swayPhase)) *
                    size.width * .018f
                val y = size.height * particle.startY +
                    size.height * particle.fallDistance * particleProgress
                val alpha = (particleProgress * 5f).coerceAtMost(1f) * (1f - particleProgress)
                val particleColor = particle.color.copy(alpha = alpha)

                rotate(
                    degrees = particle.rotation + particle.spin * particleProgress,
                    pivot = Offset(x, y)
                ) {
                    when (particle.kind) {
                        0 -> drawRoundRect(
                            color = particleColor,
                            topLeft = Offset(x - particle.size, y - particle.size * .45f),
                            size = Size(particle.size * 1.8f, particle.size * .9f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                particle.size * .18f,
                                particle.size * .18f
                            )
                        )

                        1 -> drawCircle(
                            color = particleColor,
                            radius = particle.size * .55f,
                            center = Offset(x, y)
                        )

                        else -> drawRoundRect(
                            color = particleColor,
                            topLeft = Offset(x - particle.size * .55f, y - particle.size * .55f),
                            size = Size(particle.size * 1.1f, particle.size * 1.1f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                particle.size * .25f,
                                particle.size * .25f
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun buildConfettiParticles(): List<ConfettiParticle> {
    val random = Random(2026)
    val colors = listOf(
        AdoGold,
        AdoRed,
        AdoWhite,
        Color(0xFF9B75C8),
        Color(0xFF79B9A8)
    )
    return List(156) {
        val source = random.nextInt(5)
        val sourcePosition = when (source) {
            0 -> ConfettiSource(
                startX = .06f + random.nextFloat() * .88f,
                startY = -.04f + random.nextFloat() * .08f,
                driftX = -.12f + random.nextFloat() * .24f,
                fallDistance = 1.08f
            )

            1 -> ConfettiSource(
                startX = -.03f + random.nextFloat() * .05f,
                startY = .18f + random.nextFloat() * .60f,
                driftX = .20f + random.nextFloat() * .28f,
                fallDistance = .32f + random.nextFloat() * .38f
            )

            2 -> ConfettiSource(
                startX = .98f + random.nextFloat() * .05f,
                startY = .18f + random.nextFloat() * .60f,
                driftX = -.48f + random.nextFloat() * .28f,
                fallDistance = .32f + random.nextFloat() * .38f
            )

            3 -> ConfettiSource(
                startX = .18f + random.nextFloat() * .64f,
                startY = .28f + random.nextFloat() * .28f,
                driftX = -.18f + random.nextFloat() * .36f,
                fallDistance = .36f + random.nextFloat() * .34f
            )

            else -> ConfettiSource(
                startX = .08f + random.nextFloat() * .84f,
                startY = .72f + random.nextFloat() * .22f,
                driftX = -.18f + random.nextFloat() * .36f,
                fallDistance = -.26f - random.nextFloat() * .18f
            )
        }
        ConfettiParticle(
            startX = sourcePosition.startX,
            startY = sourcePosition.startY,
            driftX = sourcePosition.driftX,
            fallDistance = sourcePosition.fallDistance,
            delay = random.nextFloat() * .18f,
            duration = .78f + random.nextFloat() * .22f,
            size = 7f + random.nextFloat() * 9f,
            rotation = random.nextFloat() * 360f,
            spin = -360f + random.nextFloat() * 720f,
            swayPhase = random.nextFloat() * PI.toFloat() * 2f,
            color = colors[random.nextInt(colors.size)],
            kind = random.nextInt(3)
        )
    }
}

private data class ConfettiSource(
    val startX: Float,
    val startY: Float,
    val driftX: Float,
    val fallDistance: Float
)

@Composable
private fun HomeActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .requiredSize(64.dp)
            .interactiveClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.home_action_icon),
            contentDescription = "Regresar al inicio",
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp),
            contentScale = ContentScale.Fit
        )
    }
}
