package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InteractiveButtonSoundContractTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun eachEnabledInteractionPlaysOneSoundAndRunsOneAction() {
        composeTestRule.setContent {
            var actions by remember { mutableIntStateOf(0) }
            var sounds by remember { mutableIntStateOf(0) }
            CompositionLocalProvider(LocalInteractiveButtonSound provides { sounds += 1 }) {
                Column {
                    Box(
                        Modifier
                            .size(80.dp)
                            .interactiveClickable { actions += 1 }
                            .testTag("surface-action")
                    )
                    Button(
                        onClick = interactiveButtonAction { actions += 1 },
                        modifier = Modifier.testTag("wrapped-button-action")
                    ) {
                        Text("Ejecutar")
                    }
                    Box(
                        Modifier
                            .size(80.dp)
                            .interactiveClickable(enabled = false) { actions += 1 }
                            .testTag("disabled-action")
                    )
                    Text("actions:$actions sounds:$sounds")
                }
            }
        }

        composeTestRule.onNodeWithTag("surface-action").performClick()
        composeTestRule.onNodeWithTag("wrapped-button-action").performClick()
        composeTestRule.onNodeWithTag("disabled-action").assertIsNotEnabled()
        composeTestRule.onNodeWithText("actions:2 sounds:2").assertIsDisplayed()
    }

    @Test
    fun playerNameCustomizationOpenCancelAndSaveEachPlayOneSound() {
        val sounds = AtomicInteger()

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalInteractiveButtonSound provides { sounds.incrementAndGet() }
            ) {
                MultiplayerSetupScreen(
                    players = 2,
                    teams = false,
                    rounds = 2,
                    onBack = {},
                    onNext = { _, _, _ -> },
                    onPlayersChange = {},
                    onTeamsChange = {},
                    onRoundsChange = {},
                    musicEnabled = false,
                    onMusicToggle = {},
                    animationProfile = AnimationProfile.OFF
                )
            }
        }

        composeTestRule.onNodeWithTag("setup-edit-player-names").performClick()
        composeTestRule.onNodeWithTag("setup-player-names-dialog").assertIsDisplayed()
        assertEquals(1, sounds.get())

        composeTestRule.onNodeWithText("CANCELAR", useUnmergedTree = true).performClick()
        assertEquals(2, sounds.get())

        composeTestRule.onNodeWithTag("setup-edit-player-names").performClick()
        composeTestRule.onNodeWithTag("setup-player-names-save").performClick()
        assertEquals(4, sounds.get())
    }
}
