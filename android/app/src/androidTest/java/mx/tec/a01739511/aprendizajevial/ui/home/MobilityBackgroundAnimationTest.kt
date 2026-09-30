package mx.tec.a01739511.aprendizajevial.ui.home

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MobilityBackgroundC6IntegrationTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun persistentAnimatedBackgroundDoesNotPreventStoreFromBecomingQueryable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_navigation", true)
            .putExtra("diagnostic_initial_destination", AppDestination.STORE.name)
        val scenario = ActivityScenario.launch<MainActivity>(intent)

        try {
            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithText("TIENDA", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            scenario.close()
        }
    }

    @Test
    fun activityAudioFrameDriverDoesNotPreventStaticValidationUiFromBecomingQueryable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
            .putExtra("intro_validation", true)
        val scenario = ActivityScenario.launch<MainActivity>(intent)

        try {
            composeTestRule.waitUntil(15_000) {
                composeTestRule.onAllNodesWithText("Reproducir", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            scenario.close()
        }
    }
}
