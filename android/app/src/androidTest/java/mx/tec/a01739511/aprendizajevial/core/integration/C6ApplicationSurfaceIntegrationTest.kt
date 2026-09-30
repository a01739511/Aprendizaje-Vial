package mx.tec.a01739511.aprendizajevial.core.integration

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.ui.home.AppScreenHost
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class C6ApplicationSurfaceIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun C6_allDestinationsAndOverlaysRemainReachableInOneHost() {
        val runtime = AppRuntime()
        val screenScope = runtime.taskScheduler.createScope()
        var destination by mutableStateOf(AppDestination.HOME)
        var overlay by mutableStateOf(AppOverlay.NONE)

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = destination,
                    runtime = runtime,
                    screenScope = screenScope,
                    homeVisible = true,
                    multiplayerPlayers = 2,
                    multiplayerTeams = false,
                    multiplayerRounds = 3,
                    selectedMiniGameIds = emptyList(),
                    musicEnabled = false,
                    overlay = overlay,
                    onMultiplayerBack = {},
                    onMultiplayerNext = { _, _, _ -> },
                    onPlayersChange = {},
                    onTeamsChange = {},
                    onRoundsChange = {},
                    onMiniGameBack = {},
                    onSelectedMiniGameIdsChange = {},
                    onMiniGamePlay = {},
                    onPodiumHome = {},
                    onStoreBack = {},
                    onIndividualBack = {},
                    onHomeIndividual = {},
                    onHomeMultiplayer = {},
                    onHomeStore = {},
                    onInfo = {},
                    onLogin = {},
                    onOverlayDismiss = {},
                    onMusicToggle = {}
                )
            }

            AppDestination.entries.forEach { expectedDestination ->
                composeTestRule.runOnIdle { destination = expectedDestination }
                composeTestRule.onNodeWithTag("destination-content").fetchSemanticsNode()
                composeTestRule.onNodeWithTag("app-background-layer").fetchSemanticsNode()
            }

            composeTestRule.runOnIdle {
                destination = AppDestination.HOME
                overlay = AppOverlay.INFO
            }
            composeTestRule.onNodeWithText("NUESTRAS RUTAS").assertIsDisplayed()

            composeTestRule.runOnIdle { overlay = AppOverlay.LOGIN }
            composeTestRule.onNodeWithText("Usuario").assertIsDisplayed()
            composeTestRule.onNodeWithText("Contraseña").assertIsDisplayed()

            composeTestRule.runOnIdle { overlay = AppOverlay.NONE }
            composeTestRule.onNodeWithText("MULTIJUGADOR").assertIsDisplayed()
        } finally {
            runtime.close()
        }
    }

}
