package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameCatalog
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameDefinition
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertTrue

@RunWith(AndroidJUnit4::class)
class MultiplayerFlowTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun nextFromMultiplayerSetupDisplaysTheMiniGameList() {
        composeTestRule.setContent {
            var showMiniGameList by remember { mutableStateOf(false) }

            if (showMiniGameList) {
                MiniGameListScreen(
                    players = 2,
                    teams = false,
                    rounds = 2,
                    onBack = {},
                    musicEnabled = false,
                    onMusicToggle = {},
                    selectedMiniGameIds = emptyList(),
                    onSelectedMiniGameIdsChange = {}
                )
            } else {
                MultiplayerSetupScreen(
                    players = 2,
                    teams = false,
                    rounds = 2,
                    onBack = {},
                    onNext = { _, _, _ -> showMiniGameList = true },
                    onPlayersChange = {},
                    onTeamsChange = {},
                    onRoundsChange = {},
                    musicEnabled = false,
                    onMusicToggle = {}
                )
            }
        }

        composeTestRule.onNodeWithText("SIGUIENTE").performClick()
        composeTestRule.onNodeWithText("SELECTOR DE MINIJUEGOS").assertIsDisplayed()
    }

    @Test
    fun incompleteMiniGameSelectionKeepsPlayDisabled() {
        composeTestRule.setContent {
            MiniGameListScreen(
                players = 2,
                teams = false,
                rounds = 2,
                onBack = {},
                musicEnabled = false,
                onMusicToggle = {},
                selectedMiniGameIds = listOf("memorama"),
                onSelectedMiniGameIdsChange = {}
            )
        }

        composeTestRule.onNodeWithText("JUGAR").assertIsNotEnabled()
    }

    @Test
    fun disabledPlayTapShowsGuidanceWithoutPlayingAndMusicRemainsOperable() {
        composeTestRule.mainClock.autoAdvance = false
        val playCalls = AtomicInteger()
        val musicCalls = AtomicInteger()

        composeTestRule.setContent {
            MiniGameListScreen(
                players = 2,
                teams = false,
                rounds = 1,
                onBack = {},
                musicEnabled = false,
                onMusicToggle = { musicCalls.incrementAndGet() },
                selectedMiniGameIds = emptyList(),
                onSelectedMiniGameIdsChange = {},
                onPlay = { playCalls.incrementAndGet() },
                catalog = MiniGameCatalog.of(
                    listOf(MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"))
                ),
                animationProfile = AnimationProfile.OFF
            )
        }

        composeTestRule.onNodeWithText("JUGAR").assertIsNotEnabled()
            .performTouchInput { click() }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithText("Selecciona los minijuegos para poder jugar.")
            .assertIsDisplayed()
        assert(playCalls.get() == 0)

        composeTestRule.onNodeWithTag("multiplayer-music-toggle").performClick()
        assert(musicCalls.get() == 1)
        assert(playCalls.get() == 0)
    }

    @Test
    fun guidanceDismissesOnOutsideTap() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MiniGameListScreen(
                players = 2,
                teams = false,
                rounds = 1,
                onBack = {},
                musicEnabled = false,
                onMusicToggle = {},
                selectedMiniGameIds = emptyList(),
                onSelectedMiniGameIdsChange = {},
                catalog = MiniGameCatalog.of(
                    listOf(MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"))
                ),
                animationProfile = AnimationProfile.OFF
            )
        }

        composeTestRule.onNodeWithText("JUGAR").performTouchInput { click() }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithText("Selecciona los minijuegos para poder jugar.")
            .assertIsDisplayed()

        composeTestRule.onRoot().performTouchInput {
            click(Offset(1f, 1f))
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onAllNodesWithText("Selecciona los minijuegos para poder jugar.")
            .assertCountEquals(0)
    }

    @Test
    fun guidanceDismissesWhenMiniGameSelectionChanges() {
        composeTestRule.mainClock.autoAdvance = false
        val selectedIds = mutableStateOf(emptyList<String>())
        composeTestRule.setContent {
            MiniGameListScreen(
                players = 2,
                teams = false,
                rounds = 1,
                onBack = {},
                musicEnabled = false,
                onMusicToggle = {},
                selectedMiniGameIds = selectedIds.value,
                onSelectedMiniGameIdsChange = { selectedIds.value = it },
                catalog = MiniGameCatalog.of(
                    listOf(MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"))
                ),
                animationProfile = AnimationProfile.OFF
            )
        }

        composeTestRule.onNodeWithText("JUGAR").performTouchInput { click() }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithText("Selecciona los minijuegos para poder jugar.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Memorama").performTouchInput { click() }
        composeTestRule.mainClock.advanceTimeByFrame()

        assert(selectedIds.value == listOf("memorama"))
        composeTestRule.onAllNodesWithText("Selecciona los minijuegos para poder jugar.")
            .assertCountEquals(0)
    }

    @Test
    fun guidanceExpiresUsingComposeClock() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MiniGameListScreen(
                players = 2,
                teams = false,
                rounds = 1,
                onBack = {},
                musicEnabled = false,
                onMusicToggle = {},
                selectedMiniGameIds = emptyList(),
                onSelectedMiniGameIdsChange = {},
                catalog = MiniGameCatalog.of(
                    listOf(MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"))
                ),
                animationProfile = AnimationProfile.OFF
            )
        }

        composeTestRule.onNodeWithText("JUGAR").performTouchInput { click() }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithText("Selecciona los minijuegos para poder jugar.")
            .assertIsDisplayed()

        composeTestRule.mainClock.advanceTimeBy(2499)
        composeTestRule.onNodeWithText("Selecciona los minijuegos para poder jugar.")
            .assertIsDisplayed()
        composeTestRule.mainClock.advanceTimeBy(221)
        composeTestRule.onAllNodesWithText("Selecciona los minijuegos para poder jugar.")
            .assertCountEquals(0)
    }

    @Test
    fun reusableGuidanceAcceptsReplacementMessageAndCharacterAndAnchorsInsideViewport() {
        composeTestRule.mainClock.autoAdvance = false
        val message = mutableStateOf("Mensaje de origen")
        val characterColor = mutableStateOf(Color.Red)
        val anchorBounds = mutableStateOf(Rect.Zero)

        composeTestRule.setContent {
            Box(Modifier.fillMaxSize().testTag("guidance-contract-viewport")) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .size(72.dp)
                        .onGloballyPositioned { anchorBounds.value = it.boundsInRoot() }
                        .testTag("guidance-contract-anchor")
                )
                AnchoredNonModalGuidance(
                    visible = true,
                    message = message.value,
                    characterPainter = ColorPainter(characterColor.value),
                    characterContentDescription = "Personaje de contrato",
                    anchorBoundsInRoot = anchorBounds.value,
                    animationProfile = AnimationProfile.OFF,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithText("Mensaje de origen").assertIsDisplayed()
        val initialCharacterPixel = characterPixel()

        composeTestRule.runOnIdle {
            message.value = "Mensaje sustituido"
            characterColor.value = Color.Blue
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onAllNodesWithText("Mensaje de origen").assertCountEquals(0)
        composeTestRule.onNodeWithText("Mensaje sustituido").assertIsDisplayed()
        assertTrue("The supplied character painter must be replaceable", initialCharacterPixel != characterPixel())

        val viewport = bounds("guidance-contract-viewport")
        val anchor = bounds("guidance-contract-anchor")
        val bubble = bounds("anchored-guidance-bubble")
        val pointer = bounds("anchored-guidance-pointer")
        assertTrue("Guidance bubble must stay inside the viewport", bubble.left >= viewport.left && bubble.right <= viewport.right)
        assertTrue("Guidance bubble must stay inside the viewport", bubble.top >= viewport.top && bubble.bottom <= viewport.bottom)
        assertTrue("Pointer tip must align horizontally with its anchor", abs(pointer.center.x - anchor.center.x) <= 2f)
        assertTrue("Pointer tip must meet the anchor", abs(pointer.bottom - anchor.top) <= 2f)
    }

    private fun characterPixel(): Int {
        val bitmap = composeTestRule.onNodeWithTag("anchored-guidance-character")
            .captureToImage()
            .asAndroidBitmap()
        return bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    }

    private fun bounds(tag: String) = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNode()
        .boundsInRoot

    @Test
    fun randomMiniGameSelectionHidesTheSharedChrome() {
        composeTestRule.setContent {
            MultiplayerSetupShell(
                spec = multiplayerSetupShellSpec(AppDestination.MINIGAMES),
                onBack = {},
                musicEnabled = false,
                onMusicToggle = {},
                showChrome = false
            ) { }
        }

        composeTestRule.onAllNodesWithTag("setup-header", useUnmergedTree = true)
            .assertCountEquals(0)
        composeTestRule.onAllNodesWithTag("multiplayer-music-toggle", useUnmergedTree = true)
            .assertCountEquals(0)
    }
}
