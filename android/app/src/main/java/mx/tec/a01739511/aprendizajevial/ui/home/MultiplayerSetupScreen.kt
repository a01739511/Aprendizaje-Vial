package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val SetupFont = FontFamily.SansSerif

@Composable
fun MultiplayerSetupScreen(
    onBack: () -> Unit,
    onNext: (players: Int, teams: Boolean, rounds: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var players by rememberSaveable { mutableStateOf(2) }
    var teams by rememberSaveable { mutableStateOf(false) }
    var rounds by rememberSaveable { mutableStateOf(5) }

    Box(modifier.fillMaxSize()) {
        SetupHeader(
            title = "CONFIGURA TU PARTIDA",
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 42.dp, vertical = 18.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            val cardWidth = minOf(maxWidth * .27f, 520.dp)
            val cardHeight = (maxHeight * .22f).coerceIn(112.dp, 146.dp)

            Row(
                modifier = Modifier.fillMaxWidth(.88f),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupChoiceCard("JUGADORES", "¿Cuántos van a jugar?", MobilityIcon.Group, cardWidth, cardHeight) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(2, 3, 4).forEach { count ->
                            ChoicePill(count.toString(), players == count, { players = count }, Modifier.weight(1f))
                        }
                    }
                }
                SetupChoiceCard("EQUIPOS", "¿Se juega por equipos?", MobilityIcon.Group, cardWidth, cardHeight) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChoicePill("NO", !teams, { teams = false }, Modifier.weight(1f))
                        ChoicePill("SÍ", teams, { teams = true }, Modifier.weight(1f))
                    }
                }
                SetupChoiceCard("RONDAS", "¿Cuántas rondas?", MobilityIcon.Coin, cardWidth, cardHeight) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(3, 5, 10).forEach { count ->
                            ChoicePill(count.toString(), rounds == count, { rounds = count }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        ActionButton(
            label = "SIGUIENTE",
            background = AdoRed,
            onClick = { onNext(players, teams, rounds) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        )
    }
}

@Composable
fun MiniGameListScreen(
    players: Int,
    teams: Boolean,
    rounds: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize()) {
        SetupHeader(
            title = "MINIJUEGOS",
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 42.dp, vertical = 18.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(.72f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$players jugadores  ·  ${if (teams) "Por equipos" else "Sin equipos"}  ·  $rounds rondas",
                    color = AdoRed,
                    fontFamily = SetupFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Surface(
                    modifier = Modifier.padding(top = 18.dp).fillMaxWidth().height(150.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = AdoPurpleDeep.copy(alpha = .74f),
                    border = BorderStroke(1.dp, AdoWhite.copy(alpha = .72f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Aquí aparecerá la lista de minijuegos.",
                            color = AdoWhite,
                            fontFamily = SetupFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.height(56.dp)) {
        SetupBackButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart))
        Text(
            text = title,
            modifier = Modifier.align(Alignment.Center),
            color = AdoWhite,
            fontFamily = SetupFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 28.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SetupBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(56.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = AdoPurpleDeep.copy(alpha = .72f),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .70f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            FinalSpriteIcon(R.drawable.ado_icon_back, Modifier.size(32.dp), "Regresar")
        }
    }
}

@Composable
private fun SetupChoiceCard(
    title: String,
    subtitle: String,
    icon: MobilityIcon,
    width: Dp,
    height: Dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.size(width = width, height = height),
        shape = RoundedCornerShape(14.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoWhite)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon == MobilityIcon.Coin) {
                    FinalSpriteIcon(R.drawable.ado_icon_coin, Modifier.size(21.dp), "Monedas")
                } else {
                    MobilityIconView(icon, AdoPurple, Modifier.size(21.dp))
                }
                Spacer(Modifier.size(11.dp))
                Text(title, color = AdoInk, fontFamily = SetupFont, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
            }
            Text(subtitle, color = AdoPurple, fontFamily = SetupFont, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 15.sp
) {
    Surface(
        modifier = modifier.height(34.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = if (selected) AdoPurple else AdoWhite,
        border = BorderStroke(2.dp, if (selected) AdoPurple else AdoPurpleLight)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) AdoWhite else AdoPurple, fontFamily = SetupFont, fontWeight = FontWeight.ExtraBold, fontSize = fontSize, maxLines = 1)
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(.52f).height(48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = background,
        border = BorderStroke(2.dp, AdoWhite.copy(alpha = .90f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = AdoWhite, fontFamily = SetupFont, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}
