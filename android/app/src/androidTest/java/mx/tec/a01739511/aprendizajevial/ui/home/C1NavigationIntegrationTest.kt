package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.AppOverlay
import mx.tec.a01739511.aprendizajevial.core.navigation.DestinationContentState
import mx.tec.a01739511.aprendizajevial.core.runtime.AppRuntime
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import mx.tec.a01739511.aprendizajevial.ui.home.map.IndividualMapPresentationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class C1NavigationIntegrationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun individualClickPresentsMapShellBeforeHeavyContentIsReady() {
        val runtime = AppRuntime(taskScheduler = C1NoRunTaskScheduler())
        val screenScope = runtime.taskScheduler.createScope()
        var destination by mutableStateOf(AppDestination.HOME)
        val presentationStates = mutableListOf<IndividualMapPresentationState>()

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = destination,
                    runtime = runtime,
                    screenScope = screenScope,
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
                    onHomeIndividual = { destination = AppDestination.INDIVIDUAL_MAP },
                    onHomeMultiplayer = {},
                    onHomeStore = {},
                    onInfo = {},
                    onLogin = {},
                    onOverlayDismiss = {},
                    onMusicToggle = {},
                    onIndividualMapPresentationStateChanged = { presentationStates += it }
                )
            }

            composeTestRule.onNodeWithTag("home-individual").performClick()

            composeTestRule.onNodeWithTag("individual-map-shell").assertIsDisplayed()
            assertEquals(IndividualMapPresentationState.SHELL, presentationStates.first())
            assertTrue(IndividualMapPresentationState.CONTENT_LOADING in presentationStates)
            assertTrue(
                "The heavy map content must remain pending after the shell is presented",
                composeTestRule.onAllNodesWithTag("individual-map-content-ready")
                    .fetchSemanticsNodes()
                    .isEmpty()
            )
        } finally {
            runtime.close()
        }
    }

    @Test
    fun destinationPublishesLoadingBeforeSlowWarmupCompletesThenReady() {
        val warmup = ControlledWarmupCoordinator()
        val runtime = AppRuntime(warmupCoordinator = warmup)
        var destination by mutableStateOf(AppDestination.HOME)
        val publishedStates = mutableListOf<DestinationContentState>()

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
                    onMusicToggle = {},
                    onDestinationContentStateChanged = { publishedStates += it }
                )
            }

            composeTestRule.runOnIdle { destination = AppDestination.MULTIPLAYER_SETUP }
            composeTestRule.onNodeWithText("CONFIGURA TU PARTIDA").assertIsDisplayed()
            composeTestRule.waitUntil(5_000) {
                publishedStates.lastOrNull() == DestinationContentState.LOADING
            }
            assertFalse(warmup.completedKeys.contains(TaskKey("multiplayer:setup:catalog")))

            warmup.complete(TaskKey("multiplayer:setup:catalog"))
            composeTestRule.waitUntil(5_000) {
                publishedStates.lastOrNull() == DestinationContentState.READY
            }
            assertEquals(DestinationContentState.READY, publishedStates.last())
        } finally {
            runtime.close()
        }
    }

    @Test
    fun staleWarmupCompletionDoesNotReplaceTheCurrentDestinationState() {
        val warmup = ControlledWarmupCoordinator()
        val runtime = AppRuntime(warmupCoordinator = warmup)
        var destination by mutableStateOf(AppDestination.HOME)
        val publishedStates = mutableListOf<DestinationContentState>()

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
                    onMusicToggle = {},
                    onDestinationContentStateChanged = { publishedStates += it }
                )
            }

            composeTestRule.runOnIdle { destination = AppDestination.MULTIPLAYER_SETUP }
            composeTestRule.onNodeWithText("CONFIGURA TU PARTIDA").assertIsDisplayed()
            composeTestRule.runOnIdle { destination = AppDestination.MINIGAMES }
            composeTestRule.onNodeWithText("SELECTOR DE MINIJUEGOS").assertIsDisplayed()

            warmup.complete(TaskKey("multiplayer:setup:catalog"))
            composeTestRule.waitForIdle()

            assertEquals(AppDestination.MINIGAMES, destination)
            assertEquals(DestinationContentState.LOADING, publishedStates.last())
        } finally {
            runtime.close()
        }
    }

    @Test
    fun randomMiniGameSelectionHidesChromeWhenHostedByAppScreenHost() {
        val runtime = AppRuntime(taskScheduler = C1NoRunTaskScheduler())

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = AppDestination.MINIGAMES,
                    runtime = runtime,
                    screenScope = runtime.taskScheduler.createScope(),
                    homeVisible = true,
                    multiplayerPlayers = 2,
                    multiplayerTeams = false,
                    multiplayerRounds = 3,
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

            composeTestRule.onAllNodesWithTag("setup-header", useUnmergedTree = true)
                .assertCountEquals(1)
            composeTestRule.onAllNodesWithTag("multiplayer-music-toggle", useUnmergedTree = true)
                .assertCountEquals(1)
            composeTestRule.onNodeWithContentDescription("Al azar").performClick()

            composeTestRule.onAllNodesWithTag("setup-header", useUnmergedTree = true)
                .assertCountEquals(0)
            composeTestRule.onAllNodesWithTag("multiplayer-music-toggle", useUnmergedTree = true)
                .assertCountEquals(0)
        } finally {
            runtime.close()
        }
    }

    @Test
    fun failedWarmupPublishesFailedWithoutChangingHiddenScreenVisibility() {
        val warmup = ControlledWarmupCoordinator(failedKey = TaskKey("multiplayer:setup:catalog"))
        val runtime = AppRuntime(warmupCoordinator = warmup)
        val publishedStates = mutableListOf<DestinationContentState>()

        try {
            composeTestRule.setContent {
                AppScreenHost(
                    destination = AppDestination.MULTIPLAYER_SETUP,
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
                    onMusicToggle = {},
                    onDestinationContentStateChanged = { publishedStates += it }
                )
            }

            composeTestRule.waitUntil(5_000) {
                publishedStates.lastOrNull() == DestinationContentState.FAILED
            }
            composeTestRule.onNodeWithText("CONFIGURA TU PARTIDA").assertIsDisplayed()
            assertTrue(warmup.submittedKeys.contains(TaskKey("multiplayer:setup:catalog")))
        } finally {
            runtime.close()
        }
    }

    private class ControlledWarmupCoordinator(
        private val failedKey: TaskKey? = null
    ) : ScreenWarmupCoordinator {
        val submittedKeys = mutableSetOf<TaskKey>()
        val completedKeys = mutableSetOf<TaskKey>()
        private val states = mutableMapOf<TaskKey, WarmupState>()

        override fun submit(spec: ScreenWarmupSpec): Boolean {
            if (!submittedKeys.add(spec.key)) return false
            states[spec.key] = if (spec.key == failedKey) {
                WarmupState.FAILED
            } else {
                WarmupState.QUEUED
            }
            return true
        }

        override fun enable() = Unit

        override fun state(key: TaskKey): WarmupState = states[key] ?: WarmupState.NOT_SUBMITTED

        fun complete(key: TaskKey) {
            completedKeys += key
            states[key] = WarmupState.READY
        }

        override fun cancel(key: TaskKey): Boolean {
            if (states[key] == null) return false
            states[key] = WarmupState.CANCELLED
            return true
        }

        override fun cancel(destination: AppDestination): Int = 0

        override fun close() = Unit
    }
}

private class C1NoRunTaskScheduler : AppTaskScheduler {
    override fun createScope(): TaskScope = C1NoRunTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = C1NoRunTask(key, priority)

    override fun cancel(key: TaskKey): Boolean = false

    override fun close() = Unit
}

private class C1NoRunTaskScope : TaskScope {
    override val isCancelled: Boolean = false

    override fun cancel(): Boolean = false
}

private class C1NoRunTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority
) : TaskHandle<T> {
    override val isDone: Boolean = true

    override fun cancel(): Boolean = false

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        listener(TaskResult.Cancelled)
    }
}
