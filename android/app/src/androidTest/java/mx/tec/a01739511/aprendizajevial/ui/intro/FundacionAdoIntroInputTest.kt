package mx.tec.a01739511.aprendizajevial.ui.intro

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.testTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FundacionAdoIntroInputTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun introCanvasPreventsTouchFromActivatingContentDrawnUnderneath() {
        composeTestRule.setContent {
            var activations by remember { mutableIntStateOf(0) }
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable { activations += 1 }
                        .testTag("covered-control")
                )
                FundacionAdoIntroCanvas(
                    modifier = Modifier.fillMaxSize(),
                    autoplay = false
                )
                Text("activations:$activations")
            }
        }

        val coveredControlBounds = composeTestRule
            .onNodeWithTag("covered-control")
            .fetchSemanticsNode()
            .boundsInRoot
        composeTestRule.onNodeWithText("activations:0").assertIsDisplayed()
        composeTestRule.onRoot().performTouchInput { click(coveredControlBounds.center) }

        composeTestRule.onNodeWithText("activations:0").assertIsDisplayed()
    }

    @Test
    fun autoplayFinishesExactlyOnce() {
        val completionCount = AtomicInteger()
        composeTestRule.setContent {
            FundacionAdoIntroCanvas(onFinished = { completionCount.incrementAndGet() })
        }

        composeTestRule.waitForIdle()
        assertEquals(1, completionCount.get())

        composeTestRule.mainClock.advanceTimeBy(3_000L)
        composeTestRule.waitForIdle()
        assertEquals(1, completionCount.get())
    }
}
