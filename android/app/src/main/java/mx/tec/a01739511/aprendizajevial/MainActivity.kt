package mx.tec.a01739511.aprendizajevial

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.UUID
import mx.tec.a01739511.aprendizajevial.ui.home.AprendizajeVialHome
import mx.tec.a01739511.aprendizajevial.ui.home.AprendizajeVialBackground
import mx.tec.a01739511.aprendizajevial.ui.home.IndividualMapScreen
import mx.tec.a01739511.aprendizajevial.ui.home.LoginPopup
import mx.tec.a01739511.aprendizajevial.ui.home.MiniGameListScreen
import mx.tec.a01739511.aprendizajevial.ui.home.MultiplayerSetupScreen
import mx.tec.a01739511.aprendizajevial.ui.home.PodiumScreen
import mx.tec.a01739511.aprendizajevial.ui.home.StoreScreen
import mx.tec.a01739511.aprendizajevial.ui.home.FundacionAdoInfoPopup
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroCanvas
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoIntroValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryAnimationValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.intro.FundacionAdoEntryMorphValidationScreen
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        setContent {
            AprendizajeVialTheme {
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
                    var homePrepared by remember { mutableStateOf(false) }
                    var homeVisible by rememberSaveable { mutableStateOf(false) }
                    var appScreen by rememberSaveable { mutableStateOf("home") }
                    var multiplayerPlayers by rememberSaveable { mutableStateOf(2) }
                    var multiplayerTeams by rememberSaveable { mutableStateOf(false) }
                    var multiplayerRounds by rememberSaveable { mutableStateOf(3) }
                    var selectedMiniGameIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    var musicEnabled by rememberSaveable { mutableStateOf(true) }
                    var overlay by rememberSaveable { mutableStateOf("none") }
                    val resetMultiplayerSetup = {
                        multiplayerPlayers = 2
                        multiplayerTeams = false
                        multiplayerRounds = 3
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
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = homeAlpha }
                        ) {
                            if (appScreen != "individual_map") {
                                AprendizajeVialBackground(
                                    modifier = Modifier.fillMaxSize(),
                                    animatePattern = homeVisible,
                                    showFocusMask = homeVisible && appScreen == "home",
                                    showCorners = homeVisible && appScreen == "home"
                                )
                            }
                            Box(Modifier.fillMaxSize()) {
                                when (appScreen) {
                                    "multiplayer_setup" -> MultiplayerSetupScreen(
                                        players = multiplayerPlayers,
                                        teams = multiplayerTeams,
                                        rounds = multiplayerRounds,
                                        onBack = {
                                            resetMultiplayerSetup()
                                            appScreen = "home"
                                        },
                                        onNext = { players, teams, rounds ->
                                            multiplayerPlayers = players
                                            multiplayerTeams = teams
                                            multiplayerRounds = rounds
                                            appScreen = "minigames"
                                        },
                                        onPlayersChange = { multiplayerPlayers = it },
                                        onTeamsChange = { multiplayerTeams = it },
                                        onRoundsChange = { multiplayerRounds = it },
                                        musicEnabled = musicEnabled,
                                        onMusicToggle = { musicEnabled = !musicEnabled }
                                    )
                                    "minigames" -> MiniGameListScreen(
                                        players = multiplayerPlayers,
                                        teams = multiplayerTeams,
                                        rounds = multiplayerRounds,
                                        onBack = { appScreen = "multiplayer_setup" },
                                        musicEnabled = musicEnabled,
                                        onMusicToggle = { musicEnabled = !musicEnabled },
                                        selectedMiniGameIds = selectedMiniGameIds,
                                        onSelectedMiniGameIdsChange = { selectedMiniGameIds = it },
                                        onPlay = { appScreen = "podium" }
                                    )
                                    "podium" -> PodiumScreen(
                                        players = multiplayerPlayers,
                                        teams = multiplayerTeams,
                                        rounds = multiplayerRounds,
                                        onHome = {
                                            resetMultiplayerSetup()
                                            appScreen = "home"
                                        }
                                    )
                                    "store" -> StoreScreen(
                                        onBack = { appScreen = "home" },
                                        musicEnabled = musicEnabled,
                                        onMusicToggle = { musicEnabled = !musicEnabled }
                                    )
                                    "individual_map" -> IndividualMapScreen(
                                        onBack = { appScreen = "home" }
                                    )
                                    else -> AprendizajeVialHome(
                                        showBackground = false,
                                        showCorners = false,
                                        showSideUtilities = false,
                                        onIndividualClick = { appScreen = "individual_map" },
                                        onMultiplayerClick = {
                                            resetMultiplayerSetup()
                                            appScreen = "multiplayer_setup"
                                        },
                                        onStoreClick = { appScreen = "store" },
                                        onInfoClick = { overlay = "info" },
                                        onLoginClick = { overlay = "login" },
                                        musicEnabled = musicEnabled,
                                        onMusicToggle = { musicEnabled = !musicEnabled }
                                    )
                                }
                                when (overlay) {
                                    "info" -> FundacionAdoInfoPopup(onDismiss = { overlay = "none" })
                                    "login" -> LoginPopup(onDismiss = { overlay = "none" })
                                }
                            }
                        }
                        // The home tree is fully composed before the intro is
                        // allowed to start. It remains invisible and does not
                        // draw or animate while the intro owns the frame loop.
                        SideEffect { homePrepared = true }
                        if (homePrepared && !homeVisible) {
                            FundacionAdoIntroCanvas(
                                modifier = Modifier.fillMaxSize(),
                                restartKey = introKey,
                                onFinished = { homeVisible = true }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) configureSystemBars()
    }

    private fun configureSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            // Keep the navigation bar available so the emulator can leave and
            // reopen the app. Only the status bar is hidden for a clean UI.
            hide(WindowInsetsCompat.Type.statusBars())
            show(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }
}

@Preview(showBackground = true, widthDp = 1280, heightDp = 720)
@Composable
fun AprendizajeVialPreview() {
    AprendizajeVialTheme {
        AprendizajeVialHome()
    }
}
