package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MultiplayerPlayerIndicatorIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun playerIndicatorFinishesUnderSelectedOptionAndNextUsesThatValue() {
        val selectedPlayers = AtomicInteger(2)
        val nextPlayers = AtomicInteger(-1)

        composeTestRule.setContent {
            var players by remember { mutableStateOf(2) }
            AprendizajeVialTheme {
                MultiplayerSetupScreen(
                    players = players,
                    teams = true,
                    rounds = 5,
                    onBack = {},
                    onNext = { selectedPlayers, _, _ -> nextPlayers.set(selectedPlayers) },
                    onPlayersChange = {
                        players = it
                        selectedPlayers.set(it)
                    },
                    onTeamsChange = {},
                    onRoundsChange = {},
                    musicEnabled = false,
                    onMusicToggle = {},
                    animationProfile = AnimationProfile.FULL
                )
            }
        }

        listOf(2, 3, 4).forEach { option ->
            if (option != 2) {
                composeTestRule.onNodeWithText(option.toString(), useUnmergedTree = true).performClick()
            }
            assertEquals("The tapped player option must update the public selection", option, selectedPlayers.get())
            composeTestRule.waitForIdle()
            assertIndicatorCenteredUnder(option)
        }

        composeTestRule.onNodeWithText("SIGUIENTE").performClick()
        assertEquals("SIGUIENTE must receive the selected player count", 4, nextPlayers.get())
    }

    private fun assertIndicatorCenteredUnder(option: Int) {
        val card = composeTestRule.onNodeWithTag("setup-card-players", useUnmergedTree = true)
        val cardBounds = card.fetchSemanticsNode().boundsInRoot
        val optionBounds = composeTestRule
            .onNodeWithText(option.toString(), useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
        val image = card.captureToImage().toPixelMap()
        val row = (optionBounds.center.y - cardBounds.top).roundToInt()
            .coerceIn(0, image.height - 1)
        val redPixels = (0 until image.width).filter { x ->
            val pixel = image[x, row]
            pixel.red > .7f && pixel.green < .2f && pixel.blue < .2f && pixel.alpha > .95f
        }

        assertTrue("The player selector indicator must be visible at row $row", redPixels.isNotEmpty())
        val indicatorCenterInCard = (redPixels.first() + redPixels.last()) / 2f
        val optionCenterInCard = optionBounds.center.x - cardBounds.left
        assertEquals(
            "The visible player indicator must finish centered under option $option",
            optionCenterInCard,
            indicatorCenterInCard,
            4f
        )
    }
}
