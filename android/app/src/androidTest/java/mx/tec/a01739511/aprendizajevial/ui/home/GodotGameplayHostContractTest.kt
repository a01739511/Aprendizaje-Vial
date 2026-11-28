package mx.tec.a01739511.aprendizajevial.ui.home

import android.widget.FrameLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GodotGameplayHostContractTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun gameplaySurfaceShowsGodotWithoutANativeFinishOverlay() {
        val godotSurface = FrameLayout(composeTestRule.activity)

        composeTestRule.setContent {
            GodotGameplaySurface(
                renderView = godotSurface,
                state = "started"
            )
        }

        composeTestRule
            .onNodeWithTag("gameplay-godot-surface", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onAllNodesWithTag("gameplay-status", useUnmergedTree = true)
            .assertCountEquals(0)
        composeTestRule
            .onAllNodesWithTag("gameplay-placeholder-overlay", useUnmergedTree = true)
            .assertCountEquals(0)
    }
    @Test
    fun preparingAndConnectingNeverShowAStatusScreen() {
        val godotSurface = FrameLayout(composeTestRule.activity)
        val state = androidx.compose.runtime.mutableStateOf("idle")
        composeTestRule.setContent {
            GodotGameplaySurface(renderView = godotSurface, state = state.value)
        }
        for (next in listOf("idle", "preparing", "active-session")) {
            composeTestRule.runOnIdle { state.value = next }
            composeTestRule.onAllNodesWithTag("gameplay-status", useUnmergedTree = true)
                .assertCountEquals(0)
        }
    }

}
