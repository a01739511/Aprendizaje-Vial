package mx.tec.a01739511.aprendizajevial.ui.home

import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.minigames.GameFlow
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.GameplayReturnPolicy
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GodotGameplayHostContractTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun gameplayPlaceholderKeepsGodotBehindWhiteOverlayAndReturnsEachFlowToItsContractDestination() {
        val destinations = mutableListOf<AppDestination>()
        var flow by mutableStateOf(GameFlow.INDIVIDUAL)
        val godotSurface = FrameLayout(composeTestRule.activity)

        composeTestRule.setContent {
            GameplayPlaceholder(
                renderView = godotSurface,
                onFinish = {
                    destinations += GameplayReturnPolicy.temporaryExitDestinationFor(flow)
                }
            )
        }

        composeTestRule
            .onNodeWithTag("gameplay-godot-surface", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("gameplay-placeholder-overlay", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "white overlay over Godot surface"
                )
            )
        composeTestRule
            .onNodeWithTag("gameplay-placeholder-text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Gameplay")

        composeTestRule
            .onNodeWithTag("gameplay-placeholder-finish", useUnmergedTree = true)
            .performClick()
        composeTestRule.runOnIdle { flow = GameFlow.MULTIPLAYER }
        composeTestRule
            .onNodeWithTag("gameplay-placeholder-finish", useUnmergedTree = true)
            .performClick()

        assertEquals(
            listOf(AppDestination.INDIVIDUAL_MAP, AppDestination.MULTIPLAYER_SETUP),
            destinations
        )
    }
}
