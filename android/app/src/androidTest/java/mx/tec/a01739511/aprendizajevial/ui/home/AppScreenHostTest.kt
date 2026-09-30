package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppScreenHostTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun saveableScreenStateIsRestoredAfterSwitchingDestinationKey() {
        composeTestRule.setContent {
            var destination by rememberSaveable { mutableStateOf("HOME") }

            Column {
                AppScreenStateProvider(destination) {
                    var count by rememberSaveable { mutableIntStateOf(0) }
                    var selectedTab by rememberSaveable { mutableStateOf("GENERAL") }

                    Text("Destino: $destination")
                    Text("Contador: $count")
                    Text("Pestaña: $selectedTab")
                    Button(
                        modifier = Modifier.testTag("increment"),
                        onClick = { count++ }
                    ) {
                        Text("Incrementar")
                    }
                    Button(
                        modifier = Modifier.testTag("vehicles"),
                        onClick = { selectedTab = "VEHÍCULOS" }
                    ) {
                        Text("Vehículos")
                    }
                }

                Button(
                    modifier = Modifier.testTag("switch-destination"),
                    onClick = {
                        destination = if (destination == "HOME") "MAP" else "HOME"
                    }
                ) {
                    Text("Cambiar destino")
                }
            }
        }

        composeTestRule.onNodeWithTag("increment").performClick()
        composeTestRule.onNodeWithTag("vehicles").performClick()
        composeTestRule.onNodeWithText("Contador: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pestaña: VEHÍCULOS").assertIsDisplayed()

        composeTestRule.onNodeWithTag("switch-destination").performClick()
        composeTestRule.onNodeWithText("Destino: MAP").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contador: 0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pestaña: GENERAL").assertIsDisplayed()

        composeTestRule.onNodeWithTag("switch-destination").performClick()
        composeTestRule.onNodeWithText("Destino: HOME").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contador: 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pestaña: VEHÍCULOS").assertIsDisplayed()
    }

    @Test
    fun hostRegistersAllVisibleDestinationWarmupsBeforeHomeEnablesThem() {
        val runtime = AppRuntime()

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = AppDestination.HOME,
                    runtime = runtime,
                    screenScope = runtime.taskScheduler.createScope(),
                    homeVisible = false,
                    multiplayerPlayers = 2,
                    multiplayerTeams = false,
                    multiplayerRounds = 1,
                    selectedMiniGameIds = emptyList(),
                    musicEnabled = false,
                    overlay = AppOverlay.NONE,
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

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                listOf(
                    "multiplayer:setup:catalog",
                    "minigames:catalog",
                    "minigames:artwork:catalog",
                    "podium:catalog"
                ).all { key ->
                    runtime.warmupCoordinator.state(TaskKey(key)) != WarmupState.NOT_SUBMITTED
                }
            }

            assertNotEquals(
                WarmupState.NOT_SUBMITTED,
                runtime.warmupCoordinator.state(TaskKey("multiplayer:setup:catalog"))
            )
            assertNotEquals(
                WarmupState.NOT_SUBMITTED,
                runtime.warmupCoordinator.state(TaskKey("minigames:catalog"))
            )
            assertNotEquals(
                WarmupState.NOT_SUBMITTED,
                runtime.warmupCoordinator.state(TaskKey("podium:catalog"))
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun backgroundLayerRemainsMountedWhenDestinationChanges() {
        val runtime = AppRuntime()
        var destination by mutableStateOf(AppDestination.HOME)

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = destination,
                    runtime = runtime,
                    screenScope = runtime.taskScheduler.createScope(),
                    homeVisible = true,
                    multiplayerPlayers = 2,
                    multiplayerTeams = false,
                    multiplayerRounds = 1,
                    selectedMiniGameIds = emptyList(),
                    musicEnabled = false,
                    overlay = AppOverlay.NONE,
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

            val before = composeTestRule.onNodeWithTag("app-background-layer")
                .fetchSemanticsNode().id
            composeTestRule.runOnIdle {
                destination = AppDestination.MULTIPLAYER_SETUP
            }
            composeTestRule.onNodeWithText("CONFIGURA TU PARTIDA").assertIsDisplayed()
            val after = composeTestRule.onNodeWithTag("app-background-layer")
                .fetchSemanticsNode().id

            assertEquals("The background layer must remain mounted across navigation", before, after)
        } finally {
            runtime.close()
        }
    }
}
