package mx.tec.a01739511.aprendizajevial.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigatorTest {
    @Test
    fun newNavigatorStartsAtHome() {
        val navigator: AppNavigator = DefaultAppNavigator()

        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
    }

    @Test
    fun navigatorCanStartAtAProvidedTypedDestination() {
        val navigator: AppNavigator = DefaultAppNavigator(AppDestination.STORE)

        assertEquals(AppDestination.STORE, navigator.currentDestination.value)
    }

    @Test
    fun navigatePublishesIndividualImmediately() {
        val navigator: AppNavigator = DefaultAppNavigator()

        navigator.navigate(AppDestination.INDIVIDUAL_MAP)

        assertEquals(AppDestination.INDIVIDUAL_MAP, navigator.currentDestination.value)
    }

    @Test
    fun backReturnsToPreviousDestination() {
        val navigator: AppNavigator = DefaultAppNavigator(AppDestination.HOME)

        navigator.navigate(AppDestination.INDIVIDUAL_MAP)
        navigator.navigate(AppDestination.MINIGAMES)

        assertEquals(true, navigator.back())
        assertEquals(AppDestination.INDIVIDUAL_MAP, navigator.currentDestination.value)
    }

    @Test
    fun backTraversesToRootAndLeavesRootUnchanged() {
        val navigator: AppNavigator = DefaultAppNavigator(AppDestination.HOME)

        navigator.navigate(AppDestination.INDIVIDUAL_MAP)
        navigator.navigate(AppDestination.MINIGAMES)

        assertEquals(true, navigator.back())
        assertEquals(AppDestination.INDIVIDUAL_MAP, navigator.currentDestination.value)
        assertEquals(true, navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertEquals(false, navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
    }

    @Test
    fun consecutiveDuplicateNavigationDoesNotCreateBackEntry() {
        val navigator: AppNavigator = DefaultAppNavigator(AppDestination.HOME)

        navigator.navigate(AppDestination.INDIVIDUAL_MAP)
        navigator.navigate(AppDestination.INDIVIDUAL_MAP)

        assertEquals(true, navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertEquals(false, navigator.back())
    }

    @Test
    fun popToRootClearsNestedHistory() {
        val navigator: AppNavigator = DefaultAppNavigator(AppDestination.HOME)

        navigator.navigate(AppDestination.MULTIPLAYER_SETUP)
        navigator.navigate(AppDestination.MINIGAMES)
        navigator.navigate(AppDestination.PODIUM)

        assertEquals(true, navigator.popToRoot())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertEquals(false, navigator.back())
    }

    @Test
    fun snapshotRestoresDestinationAndBackStackForBackNavigation() {
        val original = DefaultAppNavigator()
        original.navigate(AppDestination.MULTIPLAYER_SETUP)
        original.navigate(AppDestination.MINIGAMES)

        val restored = DefaultAppNavigator(snapshot = original.snapshot())

        assertEquals(AppDestination.MINIGAMES, restored.currentDestination.value)
        assertTrue(restored.back())
        assertEquals(AppDestination.MULTIPLAYER_SETUP, restored.currentDestination.value)
        assertTrue(restored.back())
        assertEquals(AppDestination.HOME, restored.currentDestination.value)
    }

    @Test
    fun legacyNonRootSnapshotRecoversWithHomeAsItsParent() {
        val restored = DefaultAppNavigator(
            snapshot = AppNavigationSnapshot(
                destination = AppDestination.STORE,
                backStack = emptyList()
            )
        )

        assertTrue(restored.back())
        assertEquals(AppDestination.HOME, restored.currentDestination.value)
    }
}
