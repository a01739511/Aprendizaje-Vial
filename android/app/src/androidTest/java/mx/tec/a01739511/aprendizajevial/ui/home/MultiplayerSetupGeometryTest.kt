package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MultiplayerSetupGeometryTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun setupCardsAndNextButtonRemainInsideTheSafeLayoutOnPhoneAndTablet() {
        composeTestRule.setContent {
            AprendizajeVialTheme {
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
                    onMusicToggle = {}
                )
            }
        }

        val root = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
        val header = bounds("setup-header")
        val playersCard = bounds("setup-card-players")
        val teamsCard = bounds("setup-card-teams")
        val roundsCard = bounds("setup-card-rounds")
        val nextButton = bounds("setup-next")

        composeTestRule.onNodeWithTag("setup-card-players", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup-next", useUnmergedTree = true).assertIsDisplayed()

        assertEquals(playersCard.height, teamsCard.height, .5f)
        assertEquals(playersCard.height, roundsCard.height, .5f)
        assertTrue("Cards must be below the header", playersCard.top >= header.bottom)
        assertTrue("Cards must not overlap the action button", playersCard.bottom <= nextButton.top)
        assertTrue("Action button must be horizontally centered", abs(nextButton.center.x - root.center.x) <= 2f)
        assertTrue("Action button must remain inside the root", nextButton.left >= root.left && nextButton.right <= root.right)
        assertTrue("Cards must remain inside the root", playersCard.top >= root.top && roundsCard.bottom <= root.bottom)

        val density = composeTestRule.activity.resources.displayMetrics.density
        val rootWidthDp = root.width / density
        val rootHeightDp = root.height / density
        val compact = rootHeightDp < 460f || rootWidthDp < 760f
        val bottomSafetyDp = if (compact) 8f else 22f
        assertTrue(
            "Controls must respect the bottom safe gutter",
            nextButton.bottom <= root.bottom - bottomSafetyDp * density + 2f
        )
        if (!compact) {
            assertTrue("Tablet cards must use the available vertical space", playersCard.height / density > 400f)
            val topClearance = playersCard.top - header.bottom
            val lowerClearance = nextButton.top - playersCard.bottom
            assertTrue(
                "Tablet clearances must not be dominated by the top margin",
                abs(topClearance - lowerClearance) / density <= 32f
            )
        } else {
            val expectedCardHeight = (rootHeightDp * .95f).coerceIn(240f, 256f)
            val availableCardHeight = (rootHeightDp - 58f - 60f).coerceAtLeast(0f)
            assertEquals(
                minOf(expectedCardHeight, availableCardHeight),
                playersCard.height / density,
                2f
            )
        }
    }

    private fun bounds(tag: String): Rect = composeTestRule
        .onNodeWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNode()
        .boundsInRoot
}
