package mx.tec.a01739511.aprendizajevial.core.multiplayer

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.minigames.MiniGameSelectionState
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.navigation.DefaultAppNavigator
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec
import mx.tec.a01739511.aprendizajevial.core.warmup.WarmupState
import mx.tec.a01739511.aprendizajevial.ui.home.MiniGameArtworkCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class C2MultiplayerNavigationContractTest {
    @Test
    fun multiplayerCatalogWarmupUsesPrefetchAndDeduplicatesSubmissions() {
        val cache = LruResourceCache<MultiplayerSetupCatalog>(capacity = 1)
        val repository = DefaultMultiplayerSetupCatalogRepository(cache)
        val fallback = repository.read()
        val scheduler = C2ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            val spec = repository.warmupSpec()

            assertTrue(coordinator.submit(spec))
            assertFalse(coordinator.submit(repository.warmupSpec()))
            assertNull(cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            assertEquals(WarmupState.RUNNING, coordinator.state(spec.key))

            scheduler.runNext()

            assertEquals(WarmupState.READY, coordinator.state(spec.key))
            assertSame(fallback, cache.get(MultiplayerSetupCatalogCacheKey.CATALOG))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun artworkWarmupUsesStableKeyAndPrefetchDeduplicationContract() {
        val scheduler = C2ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        val executions = mutableListOf<String>()
        val key = TaskKey(MiniGameArtworkCacheKey.WARMUP.value)

        try {
            assertEquals("minigames:artwork:catalog", key.value)
            assertEquals(
                MiniGameArtworkCacheKey.forArtwork("minigame_memorama"),
                MiniGameArtworkCacheKey.forArtwork("minigame_memorama")
            )
            assertNotEquals(
                MiniGameArtworkCacheKey.forArtwork("minigame_memorama"),
                MiniGameArtworkCacheKey.forArtwork("minigame_cruza_calle")
            )

            val spec = ScreenWarmupSpec(
                key = key,
                destination = AppDestination.MINIGAMES,
                work = { executions += "artwork" }
            )
            assertTrue(coordinator.submit(spec))
            assertFalse(coordinator.submit(spec))

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            scheduler.runNext()

            assertEquals(listOf("artwork"), executions)
            assertEquals(WarmupState.READY, coordinator.state(key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun slowMultiplayerPreparationCannotDelayDestinationPublication() {
        val navigator = DefaultAppNavigator()
        val scheduler = C2ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)
        var preparationCompleted = false

        try {
            val spec = ScreenWarmupSpec(
                key = TaskKey("multiplayer:slow-preparation"),
                destination = AppDestination.MULTIPLAYER_SETUP,
                work = { preparationCompleted = true }
            )

            navigator.navigate(AppDestination.MULTIPLAYER_SETUP)
            assertTrue(coordinator.submit(spec))
            coordinator.enable()

            assertEquals(AppDestination.MULTIPLAYER_SETUP, navigator.currentDestination.value)
            assertEquals(WarmupState.RUNNING, coordinator.state(spec.key))
            assertFalse(preparationCompleted)

            scheduler.runNext()

            assertTrue(preparationCompleted)
            assertEquals(WarmupState.READY, coordinator.state(spec.key))
        } finally {
            coordinator.close()
        }
    }

    @Test
    fun repeatedMultiplayerNavigationActionDoesNotCreateDuplicateBackEntries() {
        val navigator = DefaultAppNavigator()

        repeat(5) {
            navigator.navigate(AppDestination.MULTIPLAYER_SETUP)
        }

        assertEquals(AppDestination.MULTIPLAYER_SETUP, navigator.currentDestination.value)
        assertTrue(navigator.back())
        assertEquals(AppDestination.HOME, navigator.currentDestination.value)
        assertFalse(navigator.back())
    }

    @Test
    fun incompleteSelectionDoesNotEnablePlay() {
        val selection = MiniGameSelectionState.from(
            selectedIds = listOf("memorama"),
            availableIds = setOf("memorama", "cruza-calle", "puntos-calma"),
            requiredCount = 3
        )

        assertEquals(listOf("memorama"), selection.selectedIds)
        assertFalse(selection.canPlay)
    }

    @Test
    fun emptyCatalogNeverEnablesPlayWhenThereIsNoValidSelection() {
        val selection = MiniGameSelectionState.from(
            selectedIds = emptyList(),
            availableIds = emptySet(),
            requiredCount = 0
        )

        assertFalse(selection.canPlay)
    }
}

private class C2ControlledTaskScheduler : AppTaskScheduler {
    val tasks = mutableListOf<C2ControlledTask<*>>()

    override fun createScope(): TaskScope = C2ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = C2ControlledTask(key, priority, scope, work).also { tasks += it }

    override fun cancel(key: TaskKey): Boolean =
        tasks.firstOrNull { it.key == key }?.cancel() ?: false

    fun runNext() {
        tasks.firstOrNull { !it.isDone }?.run()
    }

    override fun close() = Unit
}

private class C2ControlledTask<T>(
    override val key: TaskKey,
    override val priority: TaskPriority,
    private val scope: TaskScope?,
    private val work: () -> T
) : TaskHandle<T> {
    private val listeners = mutableListOf<(TaskResult<T>) -> Unit>()
    private var result: TaskResult<T>? = null

    override val isDone: Boolean
        get() = result != null

    override fun cancel(): Boolean {
        if (isDone) return false
        complete(TaskResult.Cancelled)
        return true
    }

    override fun onComplete(listener: (TaskResult<T>) -> Unit) {
        val completed = result
        if (completed == null) listeners += listener else listener(completed)
    }

    fun run() {
        if (isDone || scope?.isCancelled == true) return
        val taskResult: TaskResult<T> = try {
            TaskResult.Success(work())
        } catch (error: Throwable) {
            TaskResult.Failure(error)
        }
        complete(taskResult)
    }

    private fun complete(taskResult: TaskResult<T>) {
        if (isDone) return
        result = taskResult
        listeners.toList().also { listeners.clear() }.forEach { it(taskResult) }
    }
}

private class C2ControlledTaskScope : TaskScope {
    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}
