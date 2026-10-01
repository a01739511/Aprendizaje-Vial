package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResponsiveSharedScreensTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun homePreservesModeChoicesWhenWindowChangesBetweenCompactAndRegular() {
        var viewport by mutableStateOf(Viewport(widthDp = 807, heightDp = 393))

        composeTestRule.setContent {
            AprendizajeVialTheme {
                Box(Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp)) {
                    AprendizajeVialHome(
                        modifier = Modifier.fillMaxSize(),
                        animateHome = false,
                        showBackground = false,
                        showCorners = false,
                        showSideUtilities = false
                    )
                }
            }
        }

        assertHomeModesVisible()
        composeTestRule.runOnIdle { viewport = Viewport(widthDp = 800, heightDp = 500) }
        assertHomeModesVisible()
    }

    @Test
    fun multiplayerSetupKeepsAllCardsAndNextActionInsideBothProfiles() {
        var viewport by mutableStateOf(Viewport(widthDp = 807, heightDp = 393))

        composeTestRule.setContent {
            AprendizajeVialTheme {
                Box(Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp)) {
                    MultiplayerSetupScreen(
                        players = 2,
                        teams = false,
                        rounds = 3,
                        onBack = {},
                        onNext = { _, _, _ -> },
                        onPlayersChange = {},
                        onTeamsChange = {},
                        onRoundsChange = {},
                        musicEnabled = false,
                        onMusicToggle = {},
                        modifier = Modifier.fillMaxSize(),
                        animationProfile = AnimationProfile.OFF
                    )
                }
            }
        }

        assertSetupControlsVisible()
        composeTestRule.runOnIdle { viewport = Viewport(widthDp = 800, heightDp = 500) }
        assertSetupControlsVisible()
    }

    private fun assertHomeModesVisible() {
        composeTestRule.onNodeWithTag("home-individual", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("MULTIJUGADOR", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun assertSetupControlsVisible() {
        composeTestRule.onNodeWithTag("multiplayer-setup-root", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup-card-players", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup-card-teams", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup-card-rounds", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup-next", useUnmergedTree = true).assertIsDisplayed()
    }

    private data class Viewport(val widthDp: Int, val heightDp: Int)
}
