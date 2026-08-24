package mx.tec.a01739511.aprendizajevial.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoInk
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurple
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleDeep
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoPurpleLight
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoRed
import mx.tec.a01739511.aprendizajevial.ui.theme.AdoWhite

private val UtilityFont = FontFamily.SansSerif

@Composable
fun FundacionAdoInfoPopup(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val programs = listOf(
        Triple("Mujeres", "Impulsamos la autonomía económica y el liderazgo de las mujeres.", MobilityIcon.Woman),
        Triple("Medio ambiente", "Promovemos la conservación de los ecosistemas y la acción climática.", MobilityIcon.Leaf),
        Triple("Educación vial", "Fomentamos hábitos y decisiones responsables en la vía.", MobilityIcon.TrafficCone),
        Triple("Voluntariado", "Conectamos a personas que transforman su entorno con compromiso.", MobilityIcon.Volunteer)
    )

    AdoPopupShell(
        modifier = modifier,
        onDismiss = onDismiss,
        modalModifier = Modifier.fillMaxWidth(.76f).fillMaxHeight(.84f)
    ) {
                AdoModalHeader(
                    title = "FUNDACIÓN ADO",
                    subtitle = "La parte más humana de MOBILITY ADO",
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 38.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "En Fundación ADO trabajamos junto a las comunidades para impulsar su bienestar y desarrollo a través de programas que promueven la movilidad responsable, la inclusión y el cuidado del entorno. Creemos en comunidades sostenibles donde todas las personas puedan prosperar y llegar más lejos.",
                        color = AdoInk,
                        fontFamily = UtilityFont,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Sus cuatro programas principales",
                        color = AdoPurple,
                        fontFamily = UtilityFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    programs.forEachIndexed { index, (title, description, icon) ->
                        InfoProgramRow(title, description, icon)
                        if (index != programs.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(AdoPurpleLight.copy(alpha = .25f)))
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Conoce su trabajo y sus proyectos en su sitio oficial.",
                        color = AdoPurpleDeep,
                        fontFamily = UtilityFont,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(9.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(.48f).height(48.dp).clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://fundacionado.org/"))
                            if (intent.resolveActivity(context.packageManager) != null) {
                                context.startActivity(intent)
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = AdoRed,
                        border = BorderStroke(1.dp, AdoWhite)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "CONOCE MÁS",
                                color = AdoWhite,
                                fontFamily = UtilityFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
    }
}

@Composable
fun AdoPopupShell(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    modalModifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = .58f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = modalModifier.clickable { },
            shape = RoundedCornerShape(8.dp),
            color = AdoWhite,
            border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .70f))
        ) {
            Column(Modifier.fillMaxSize(), content = content)
        }
    }
}

@Composable
private fun AdoModalHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    showRouteMotif: Boolean = true
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(94.dp).background(AdoPurple),
        contentAlignment = Alignment.Center
    ) {
        if (showRouteMotif) Canvas(Modifier.fillMaxSize()) {
            val routeStroke = Stroke(
                width = 3.5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
            drawLine(
                color = AdoWhite.copy(alpha = .92f),
                start = androidx.compose.ui.geometry.Offset(size.width * .04f, size.height * .55f),
                end = androidx.compose.ui.geometry.Offset(size.width * .11f, size.height * .55f),
                strokeWidth = routeStroke.width,
                cap = StrokeCap.Round,
                pathEffect = routeStroke.pathEffect
            )
            val chevron = Path().apply {
                moveTo(size.width * .13f, size.height * .26f)
                lineTo(size.width * .18f, size.height * .50f)
                lineTo(size.width * .13f, size.height * .74f)
                moveTo(size.width * .20f, size.height * .26f)
                lineTo(size.width * .25f, size.height * .50f)
                lineTo(size.width * .20f, size.height * .74f)
            }
            drawPath(chevron, AdoWhite, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(
                color = AdoRed,
                start = androidx.compose.ui.geometry.Offset(size.width * .27f, size.height * .26f),
                end = androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .50f),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = AdoRed,
                start = androidx.compose.ui.geometry.Offset(size.width * .32f, size.height * .50f),
                end = androidx.compose.ui.geometry.Offset(size.width * .27f, size.height * .74f),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            )
            Text(
                text = subtitle,
                color = AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(14.dp).size(38.dp).clickable(onClick = onDismiss),
            shape = CircleShape,
            color = AdoPurpleDeep
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("×", color = AdoWhite, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun InfoProgramRow(title: String, description: String, icon: MobilityIcon) {
    Row(
        modifier = Modifier.fillMaxWidth().height(68.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(52.dp).background(AdoPurple.copy(alpha = .10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            MobilityIconView(icon, AdoPurple, Modifier.size(34.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            modifier = Modifier.width(145.dp),
            color = AdoPurple,
            fontFamily = UtilityFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = description,
            modifier = Modifier.weight(1f),
            color = AdoInk,
            fontFamily = UtilityFont,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2
        )
        Text("›", color = AdoRed, fontSize = 34.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LoginPopup(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }

    AdoPopupShell(
        modifier = modifier,
        onDismiss = onDismiss,
        modalModifier = Modifier.fillMaxWidth(.48f).fillMaxHeight(.72f)
    ) {
                AdoModalHeader(
                    title = "GUARDA TU PROGRESO",
                    subtitle = "INICIA SESIÓN PARA CONTINUAR",
                    onDismiss = onDismiss,
                    showRouteMotif = false
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Conserva tus avances y continúa en cualquier momento.",
                        color = AdoInk,
                        fontFamily = UtilityFont,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Correo electrónico") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(48.dp).clickable {
                            message = "La conexión de cuenta estará disponible próximamente."
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = AdoRed
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("INICIAR SESIÓN", color = AdoWhite, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "CREAR CUENTA",
                        modifier = Modifier.clickable { message = "La creación de cuenta estará disponible próximamente." },
                        color = AdoPurple,
                        fontFamily = UtilityFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    if (message.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(message, color = AdoPurpleDeep, fontFamily = UtilityFont, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
    }
}

private data class StoreItem(
    val name: String,
    val description: String,
    val category: String,
    val icon: MobilityIcon,
    val cost: Int,
    val accent: Color
)

@Composable
fun StoreScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        StoreItem("Patrulla vial", "Promueve la seguridad en cada camino.", "PERSONAJES", MobilityIcon.Person, 350, AdoPurple),
        StoreItem("Autobús escolar", "Transporte seguro para todos.", "VEHÍCULOS", MobilityIcon.Bus, 800, AdoPurple),
        StoreItem("Casco seguro", "Protección que salva vidas.", "ACCESORIOS", MobilityIcon.Shield, 250, AdoPurple),
        StoreItem("Chaleco reflectante", "Visible de día, seguro de noche.", "ACCESORIOS", MobilityIcon.Visibility, 200, AdoPurple)
    )
    var selectedTab by rememberSaveable { mutableStateOf("TODOS") }
    var coins by rememberSaveable { mutableStateOf(1250) }
    var ownedItems by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val visibleItems = if (selectedTab == "TODOS") items else items.filter { it.category == selectedTab }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val horizontalPadding = (maxWidth * .07f).coerceIn(24.dp, 96.dp)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = horizontalPadding, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().height(64.dp)) {
                StoreBackButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart))
                Text(
                    text = "TIENDA",
                    modifier = Modifier.align(Alignment.Center),
                    color = AdoWhite,
                    fontFamily = UtilityFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp
                )
                CoinBalance(coins, Modifier.align(Alignment.CenterEnd))
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("TODOS", "PERSONAJES", "VEHÍCULOS", "ACCESORIOS").forEach { tab ->
                    StoreTab(tab, selectedTab == tab, Modifier.weight(1f)) { selectedTab = tab }
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(visibleItems) { item ->
                    StoreItemCard(
                        item = item,
                        owned = item.name in ownedItems,
                        onBuy = {
                            if (item.name !in ownedItems && coins >= item.cost) {
                                coins -= item.cost
                                ownedItems = ownedItems + item.name
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(58.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = AdoPurpleDeep.copy(alpha = .78f),
        border = BorderStroke(1.dp, AdoWhite.copy(alpha = .82f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            FinalSpriteIcon(R.drawable.ado_icon_back, Modifier.size(34.dp), "Regresar")
        }
    }
}

@Composable
private fun CoinBalance(coins: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(width = 190.dp, height = 48.dp),
        shape = RoundedCornerShape(24.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .7f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            FinalSpriteIcon(R.drawable.ado_icon_coin, Modifier.size(30.dp), "Monedas")
            Spacer(Modifier.width(8.dp))
            Text(coins.toString(), color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun StoreTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).background(
                if (selected) AdoWhite else Color.Transparent,
                RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) AdoRed else AdoWhite,
                fontFamily = UtilityFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (selected) AdoRed else AdoWhite.copy(alpha = .30f)))
    }
}

@Composable
private fun StoreItemCard(item: StoreItem, owned: Boolean, onBuy: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(218.dp),
        shape = RoundedCornerShape(10.dp),
        color = AdoWhite,
        border = BorderStroke(1.dp, AdoPurpleLight.copy(alpha = .65f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(width = 138.dp, height = 174.dp).background(item.accent.copy(alpha = .13f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                MobilityIconView(item.icon, item.accent, Modifier.size(88.dp))
            }
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(item.name, color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 1)
                Spacer(Modifier.height(5.dp))
                Text(item.description, color = AdoInk.copy(alpha = .72f), fontFamily = UtilityFont, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FinalSpriteIcon(R.drawable.ado_icon_coin, Modifier.size(24.dp), "Moneda")
                    Spacer(Modifier.width(5.dp))
                    Text(item.cost.toString(), color = AdoInk, fontFamily = UtilityFont, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth().height(38.dp).clickable(onClick = onBuy),
                    shape = RoundedCornerShape(19.dp),
                    color = if (owned) AdoPurpleLight.copy(alpha = .40f) else AdoRed,
                    border = BorderStroke(1.dp, AdoWhite)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (owned) "ADQUIRIDO" else "ADQUIRIR", color = if (owned) AdoInk else AdoWhite, fontFamily = UtilityFont, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
