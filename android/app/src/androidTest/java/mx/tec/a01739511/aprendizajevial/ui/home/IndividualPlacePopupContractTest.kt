package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.navigation.AppRoute
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceManifest
import mx.tec.a01739511.aprendizajevial.core.places.IndividualPlaceProgression
import mx.tec.a01739511.aprendizajevial.core.progress.IndividualProgress
import mx.tec.a01739511.aprendizajevial.core.progress.InMemoryIndividualProgressStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualPlacePopupContractTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun compactAndRegularLandscapeProfilesKeepAllFiveLevelTargetsDisplayed() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )

        val viewportHeight = mutableStateOf(499.dp)
        composeTestRule.setContent {
            Box(Modifier.size(800.dp, viewportHeight.value)) {
                IndividualPlacePopup(
                    placeId = "G2",
                    progression = progression,
                    onLevelSelected = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        (1..5).forEach { level ->
            composeTestRule
                .onNodeWithTag("individual-place-level-G2-$level", useUnmergedTree = true)
                .assertIsDisplayed()
        }

        composeTestRule.runOnIdle { viewportHeight.value = 500.dp }
        composeTestRule.waitForIdle()

        (1..5).forEach { level ->
            composeTestRule
                .onNodeWithTag("individual-place-level-G2-$level", useUnmergedTree = true)
                .assertIsDisplayed()
        }
    }

    @Test
    fun customSurfaceShowsTwoColumnsFiveLevelsAndPreservesPlaceIdentity() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        var selectedRoute: AppRoute.Gameplay? = null

        composeTestRule.setContent {
            IndividualPlacePopup(
                placeId = "G2",
                progression = progression,
                onLevelSelected = { selectedRoute = it },
                onDismiss = {}
            )
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithTag("individual-place-popup-surface-G2", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("individual-place-popup-levels-column-G2", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("individual-place-popup-front-G2", useUnmergedTree = true)
            .assertIsDisplayed()

        (1..5).forEach { level ->
            composeTestRule
                .onNodeWithTag("individual-place-level-G2-$level", useUnmergedTree = true)
                .assertIsDisplayed()
        }
        composeTestRule
            .onNodeWithTag("individual-place-level-G2-1", useUnmergedTree = true)
            .assertIsEnabled()
        (2..5).forEach { level ->
            composeTestRule
                .onNodeWithTag("individual-place-level-G2-$level", useUnmergedTree = true)
                .assertIsNotEnabled()
        }

        composeTestRule
            .onNodeWithTag("individual-place-level-G2-1", useUnmergedTree = true)
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        assertEquals("G2", selectedRoute?.context?.placeId)
    }

    @Test
    fun closeButtonAndBackDismissThroughThePopupLifecycle() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        var dismissals = 0

        composeTestRule.setContent {
            IndividualPlacePopup(
                placeId = "G2",
                progression = progression,
                onLevelSelected = {},
                onDismiss = { dismissals++ }
            )
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule
            .onNodeWithTag("individual-place-popup-close-G2", useUnmergedTree = true)
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        assertEquals(1, dismissals)
    }

    @Test
    fun backDismissesThroughThePopupLifecycle() {
        val progression = IndividualPlaceProgression(
            manifest = IndividualPlaceManifest.default(),
            progress = IndividualProgress(InMemoryIndividualProgressStore())
        )
        var dismissed = false

        composeTestRule.setContent {
            IndividualPlacePopup(
                placeId = "G2",
                progression = progression,
                onLevelSelected = {},
                onDismiss = { dismissed = true }
            )
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }
}
