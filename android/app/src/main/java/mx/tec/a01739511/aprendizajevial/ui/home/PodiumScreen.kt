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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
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
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoGold
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val PodiumFont = FontFamily.SansSerif

private const val FrameAspectRatio = 1243f / 627f
private const val PodiumOverlapRatio = .72f
private const val PodiumContentScale = .58f
private const val CharacterHeightRatio = .50f
private const val CharacterBaseAdjustment = 11f
private const val RiseOvershootRatio = .10f
private const val RiseStartRatio = 1.04f
private const val PodiumRevealDurationMillis = 480
private const val PodiumToFirstCardDelayMillis = 120L
private const val CardRevealDurationMillis = 360
private const val CardToCharacterDelayMillis = 90L
private const val CharacterRiseDurationMillis = 600
private const val CharacterSettleDurationMillis = 120
private const val BetweenPlayersPauseMillis = 60L
private const val ConfettiDelayMillis = 80L
private const val ConfettiDurationMillis = 2400

private data class PodiumParticipant(
    val playerNumber: Int
)

private data class PodiumVisual(
    val rank: Int,
    val baseWidthUnits: Float,
    val baseHeightUnits: Float,
    val baseResource: Int
)

private enum class PodiumAnimationPhase {
    WAITING,
    SHOWING_CARD,
    RISING_BEHIND_PODIUM,
    SETTLING_IN_FRONT,
    SETTLED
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
    private var acceleratedAppearanceIndex = -1

    var activeAppearanceIndex by mutableStateOf(0)
        private set

    fun requestAdvance(maxSlots: Int) {
        val activeIndex = activeAppearanceIndex
        if (activeIndex in 0 until maxSlots && acceleratedAppearanceIndex != activeIndex) {
            acceleratedAppearanceIndex = activeIndex
        }
    }

    fun isAccelerated(appearanceIndex: Int): Boolean =
        acceleratedAppearanceIndex == appearanceIndex

    fun markStarted(appearanceIndex: Int) {
        activeAppearanceIndex = appearanceIndex
    }

    suspend fun awaitTurn(appearanceIndex: Int) {
        if (appearanceIndex == 0) {
            delay(PodiumRevealDurationMillis.toLong() + PodiumToFirstCardDelayMillis)
        } else {
            completionSignals[appearanceIndex - 1].await()
            delay(BetweenPlayersPauseMillis)
        }
    }

    fun markFinished(appearanceIndex: Int) {
        activeAppearanceIndex = appearanceIndex + 1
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
    modifier: Modifier = Modifier
) {
    val participants = remember(players, teams, rounds) {
        buildParticipants(players)
    }
    val displayParticipants = remember(participants) {
        displayOrderFor(participants.size).map { rank -> participants[rank - 1] to rank }
    }
    val animationController = remember(players, teams, rounds) {
        PodiumAnimationController(displayParticipants.size)
    }
    val podiumAlpha = remember { Animatable(0f) }
    var showHomeAction by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(false) }

    LaunchedEffect(players, teams, rounds) {
        podiumAlpha.snapTo(0f)
        showHomeAction = false
        showConfetti = false
        podiumAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = PodiumRevealDurationMillis,
                easing = LinearOutSlowInEasing
            )
        )
        animationController.awaitAllFinished()
        delay(ConfettiDelayMillis)
        showConfetti = true
        delay(500L)
        showHomeAction = true
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(animationController, displayParticipants.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Release) {
                            animationController.requestAdvance(displayParticipants.size)
                        }
                    }
                }
            }
    ) {
        val sidePadding = (maxWidth * .025f).coerceAtLeast(12.dp)
        val availableWidth = (maxWidth - sidePadding * 2).coerceAtLeast(1.dp)
        val gap = (maxWidth * .012f).coerceIn(8.dp, 20.dp)
        val totalBaseWidth = displayParticipants.sumOf {
            podiumVisualFor(it.second).baseWidthUnits.toDouble()
        }.dp
        val widthScale = ((availableWidth - gap * displayParticipants.lastIndex) / totalBaseWidth)
            .coerceAtMost(1f)
        val maxSlotHeight = displayParticipants.maxOf {
            val visual = podiumVisualFor(it.second)
            visual.baseWidthUnits * FrameAspectRatio +
                visual.baseHeightUnits * (1f - PodiumOverlapRatio)
        }.dp
        val heightScale = ((maxHeight - 92.dp).coerceAtLeast(1.dp) / maxSlotHeight)
            .coerceAtMost(1f)
        val scale = (minOf(widthScale, heightScale) * PodiumContentScale)
            .coerceAtLeast(.26f)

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
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sidePadding),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        displayParticipants.forEach { (participant, rank) ->
                            AnimatedPodiumSlot(
                                participant = participant,
                                rank = rank,
                                appearanceIndex = displayParticipants.size - rank,
                                podiumAlpha = podiumAlpha.value,
                                animationController = animationController,
                                scale = scale
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(60.dp)
                            .offset(y = 100.dp),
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

private fun displayOrderFor(playerCount: Int): List<Int> = when (playerCount) {
    4 -> FourPlayerDisplayOrder
    3 -> ThreePlayerDisplayOrder
    else -> TwoPlayerDisplayOrder
}

private fun podiumVisualFor(rank: Int): PodiumVisual = when (rank) {
    1 -> PodiumVisual(1, 338f, 278f, R.drawable.podium_base_1)
    2 -> PodiumVisual(2, 294f, 218f, R.drawable.podium_base_2)
    3 -> PodiumVisual(3, 304f, 181f, R.drawable.podium_base_3)
    else -> PodiumVisual(4, 294f, 165f, R.drawable.podium_base_4)
}

@Composable
private fun AnimatedPodiumSlot(
    participant: PodiumParticipant,
    rank: Int,
    appearanceIndex: Int,
    podiumAlpha: Float,
    animationController: PodiumAnimationController,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val visual = podiumVisualFor(rank)
    val baseWidth = (visual.baseWidthUnits * scale).dp
    val baseHeight = (visual.baseHeightUnits * scale).dp
    val frameHeight = baseWidth * FrameAspectRatio
    val overlap = baseHeight * PodiumOverlapRatio
    val slotHeight = frameHeight + baseHeight - overlap
    val characterAspectRatio = characterAspectRatioFor(participant.playerNumber)
    val requestedCharacterHeight = frameHeight * CharacterHeightRatio
    val requestedCharacterWidth = requestedCharacterHeight * characterAspectRatio
    val characterWidth = minOf(requestedCharacterWidth, baseWidth * .88f)
    val characterHeight = characterWidth / characterAspectRatio
    val phase = remember(participant.playerNumber, rank) {
        mutableStateOf(PodiumAnimationPhase.WAITING)
    }
    val cardAlpha = remember(participant.playerNumber, rank) { Animatable(0f) }
    val riseProgress = remember(participant.playerNumber, rank) { Animatable(0f) }
    val settleProgress = remember(participant.playerNumber, rank) { Animatable(0f) }

    LaunchedEffect(participant.playerNumber, rank, appearanceIndex) {
        phase.value = PodiumAnimationPhase.WAITING
        cardAlpha.snapTo(0f)
        riseProgress.snapTo(0f)
        settleProgress.snapTo(0f)
        animationController.awaitTurn(appearanceIndex)
        animationController.markStarted(appearanceIndex)
        phase.value = PodiumAnimationPhase.SHOWING_CARD
        animatePodiumProgress(
            progress = cardAlpha,
            durationMillis = CardRevealDurationMillis,
            easing = LinearOutSlowInEasing,
            animationController = animationController,
            appearanceIndex = appearanceIndex
        )
        delayWithAcceleration(
            durationMillis = CardToCharacterDelayMillis,
            animationController = animationController,
            appearanceIndex = appearanceIndex
        )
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
            easing = LinearOutSlowInEasing,
            animationController = animationController,
            appearanceIndex = appearanceIndex
        )
        phase.value = PodiumAnimationPhase.SETTLED
        animationController.markFinished(appearanceIndex)
    }

    Box(
        modifier = modifier
            .width(baseWidth)
            .height(slotHeight),
        contentAlignment = Alignment.TopCenter
    ) {
        Image(
            painter = painterResource(R.drawable.podium_frame),
            contentDescription = "Marco del jugador J${participant.playerNumber}",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .width(baseWidth)
                .height(frameHeight)
                .graphicsLayer { alpha = cardAlpha.value },
            contentScale = ContentScale.FillBounds
        )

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
            PodiumCharacterImage(
                participant = participant,
                characterWidth = characterWidth,
                characterHeight = characterHeight,
                characterTranslation = characterTranslation,
                characterAlpha = characterAlpha,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -baseHeight + CharacterBaseAdjustment.dp)
                    .zIndex(1f)
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(baseWidth)
                    .height((slotHeight - baseHeight).coerceAtLeast(0.dp))
                    .clipToBounds()
            ) {
                PodiumCharacterImage(
                    participant = participant,
                    characterWidth = characterWidth,
                    characterHeight = characterHeight,
                    characterTranslation = characterTranslation,
                    characterAlpha = characterAlpha,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = CharacterBaseAdjustment.dp)
                )
            }
        }

        Image(
            painter = painterResource(visual.baseResource),
            contentDescription = "Podio del lugar $rank",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(baseWidth)
                .height(baseHeight)
                .graphicsLayer { alpha = podiumAlpha },
            contentScale = ContentScale.FillBounds
        )

        Text(
            text = "J${participant.playerNumber}",
            color = AdoWhite,
            fontFamily = PodiumFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (22f * scale).coerceAtLeast(14f).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = frameHeight * .067f)
                .graphicsLayer { alpha = cardAlpha.value }
        )
    }
}

@Composable
private fun PodiumCharacterImage(
    participant: PodiumParticipant,
    characterWidth: Dp,
    characterHeight: Dp,
    characterTranslation: Offset,
    characterAlpha: Float,
    modifier: Modifier
) {
    Image(
        painter = painterResource(characterResourceFor(participant.playerNumber)),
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
        PodiumAnimationPhase.WAITING,
        PodiumAnimationPhase.SHOWING_CARD -> Offset(0f, characterHeightPx * RiseStartRatio)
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
    appearanceIndex: Int
) {
    var elapsedMillis = progress.value * durationMillis
    var previousFrameNanos = 0L

    while (elapsedMillis < durationMillis) {
        val frameNanos = withFrameNanos { it }
        if (previousFrameNanos != 0L) {
            val frameDeltaMillis = ((frameNanos - previousFrameNanos) / 1_000_000L)
                .coerceAtMost(50L)
            val speedMultiplier = if (animationController.isAccelerated(appearanceIndex)) {
                3f
            } else {
                1f
            }
            elapsedMillis += frameDeltaMillis * speedMultiplier
            val fraction = (elapsedMillis / durationMillis.toFloat()).coerceIn(0f, 1f)
            progress.snapTo(easing.transform(fraction))
        }
        previousFrameNanos = frameNanos
    }
    progress.snapTo(1f)
}

private suspend fun delayWithAcceleration(
    durationMillis: Long,
    animationController: PodiumAnimationController,
    appearanceIndex: Int
) {
    val adjustedDuration = if (animationController.isAccelerated(appearanceIndex)) {
        (durationMillis / 3L).coerceAtLeast(1L)
    } else {
        durationMillis
    }
    delay(adjustedDuration)
}

private fun characterResourceFor(playerNumber: Int): Int = when (playerNumber) {
    1 -> R.drawable.podium_character_j1
    2 -> R.drawable.podium_character_j2
    3 -> R.drawable.podium_character_j3
    else -> R.drawable.podium_character_j4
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
    return List(78) {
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
    Surface(
        modifier = modifier
            .size(60.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = AdoRed
    ) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val roof = Path().apply {
                moveTo(size.width * .12f, size.height * .48f)
                lineTo(size.width * .50f, size.height * .12f)
                lineTo(size.width * .88f, size.height * .48f)
            }
            drawPath(roof, AdoWhite, style = stroke)
            drawRoundRect(
                color = AdoWhite,
                topLeft = Offset(size.width * .25f, size.height * .43f),
                size = androidx.compose.ui.geometry.Size(size.width * .50f, size.height * .40f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f),
                style = stroke
            )
        }
    }
}
