package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoGold
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val PodiumFont = FontFamily.SansSerif

private data class PodiumStanding(
    val label: String,
    val points: Int
)

@Composable
fun PodiumScreen(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val standings = remember(players, teams, rounds) {
        buildStandings(players, teams, rounds)
    }
    var revealedCount by remember { mutableIntStateOf(0) }
    var showCelebration by remember { mutableStateOf(false) }

    LaunchedEffect(players, teams, rounds) {
        revealedCount = 0
        showCelebration = false
        delay(500L)
        standings.indices.forEach { index ->
            revealedCount = index + 1
            delay(360L)
        }
        delay(550L)
        showCelebration = true
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boardWidth = (maxWidth * .70f).coerceIn(620.dp, 1040.dp)
        val contentDrivenHeight = (standings.size * 70 + 154).dp
        val boardHeight = minOf(maxHeight * .59f, contentDrivenHeight)
            .coerceIn(320.dp, 560.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "PODIO",
                color = AdoWhite,
                fontFamily = PodiumFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 30.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$players jugadores  ·  ${if (teams) "Por equipos" else "Sin equipos"}  ·  $rounds rondas",
                color = AdoRed,
                fontFamily = PodiumFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            PodiumBoard(
                standings = standings,
                revealedCount = revealedCount,
                teams = teams,
                modifier = Modifier
                    .width(boardWidth)
                    .height(boardHeight)
            )

            AnimatedVisibility(
                visible = showCelebration,
                enter = fadeIn(animationSpec = tween(700))
            ) {
                CelebrationCharacters(
                    standings = standings,
                    teams = teams,
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .height(92.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showCelebration,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 22.dp),
            enter = fadeIn(animationSpec = tween(700))
        ) {
            HomeActionButton(onClick = onHome)
        }
    }
}

private fun buildStandings(players: Int, teams: Boolean, rounds: Int): List<PodiumStanding> {
    val participantCount = if (teams) 2 else players.coerceIn(2, 4)
    val labels = if (teams) {
        listOf("EQUIPO 1", "EQUIPO 2")
    } else {
        (1..participantCount).map { "JUGADOR $it" }
    }
    val basePoints = rounds.coerceIn(1, 5) * 100
    val pointGap = if (teams) 75 else 55
    return labels.mapIndexed { index, label ->
        PodiumStanding(
            label = label,
            points = basePoints + 120 - index * pointGap
        )
    }
}

@Composable
private fun PodiumBoard(
    standings: List<PodiumStanding>,
    revealedCount: Int,
    teams: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = AdoWhite.copy(alpha = .96f),
        border = BorderStroke(2.dp, AdoWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "RESULTADOS FINALES",
                color = AdoInk,
                fontFamily = PodiumFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (teams) "Clasificación por equipos" else "Clasificación individual",
                color = AdoPurple,
                fontFamily = PodiumFont,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(14.dp))
            standings.forEachIndexed { index, standing ->
                AnimatedVisibility(
                    visible = index < revealedCount,
                    enter = fadeIn(tween(350)) + slideInVertically(
                        animationSpec = tween(450, easing = FastOutSlowInEasing),
                        initialOffsetY = { it / 2 }
                    )
                ) {
                    PodiumStandingRow(
                        standing = standing,
                        position = index + 1,
                        teams = teams,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (index < standings.lastIndex) Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PodiumStandingRow(
    standing: PodiumStanding,
    position: Int,
    teams: Boolean,
    modifier: Modifier = Modifier
) {
    val positionColor = when (position) {
        1 -> AdoRed
        2 -> AdoPurple
        else -> AdoPurpleDeep.copy(alpha = .72f)
    }
    Surface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (position == 1) AdoRed else AdoPurpleDeep,
        border = BorderStroke(
            width = if (position == 1) 2.dp else 1.dp,
            color = if (position == 1) AdoGold else AdoWhite.copy(alpha = .42f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = positionColor,
                border = BorderStroke(1.dp, AdoWhite.copy(alpha = .86f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = position.toString(),
                        color = AdoWhite,
                        fontFamily = PodiumFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            MobilityIconView(
                icon = if (teams) MobilityIcon.Group else MobilityIcon.Person,
                tint = AdoWhite,
                modifier = Modifier.size(if (teams) 34.dp else 29.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = standing.label,
                color = AdoWhite,
                fontFamily = PodiumFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Text(
                text = "${standing.points} PTS",
                color = if (position == 1) AdoWhite else AdoWhite.copy(alpha = .88f),
                fontFamily = PodiumFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        }
    }
}

@Composable
private fun CelebrationCharacters(
    standings: List<PodiumStanding>,
    teams: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "podium-celebration")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "podium-character-bob"
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        standings.take(3).forEachIndexed { index, standing ->
            val characterOffset = when (index) {
                0 -> bob
                1 -> bob * .65f
                else -> bob * .82f
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                MobilityIconView(
                    icon = if (teams) MobilityIcon.Group else MobilityIcon.Person,
                    tint = if (index == 0) AdoGold else AdoWhite,
                    modifier = Modifier
                        .offset(y = characterOffset.dp)
                        .size(if (teams) 42.dp else 36.dp)
                )
                Text(
                    text = standing.label,
                    color = AdoWhite,
                    fontFamily = PodiumFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(72.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = AdoRed,
        border = BorderStroke(2.dp, AdoWhite)
    ) {
        Canvas(Modifier.fillMaxSize().padding(17.dp)) {
            val stroke = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val roof = Path().apply {
                moveTo(size.width * .12f, size.height * .48f)
                lineTo(size.width * .50f, size.height * .12f)
                lineTo(size.width * .88f, size.height * .48f)
            }
            drawPath(roof, AdoWhite, style = stroke)
            drawRoundRect(
                color = AdoWhite,
                topLeft = androidx.compose.ui.geometry.Offset(size.width * .25f, size.height * .43f),
                size = Size(size.width * .50f, size.height * .40f),
                cornerRadius = CornerRadius(3f),
                style = stroke
            )
        }
    }
}
