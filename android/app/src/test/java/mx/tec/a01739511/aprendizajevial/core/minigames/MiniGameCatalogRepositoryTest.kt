package mx.tec.a01739511.aprendizajevial.core.minigames

import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.cache.LruResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.DefaultScreenWarmupCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniGameCatalogRepositoryTest {
    @Test
    fun readingBeforeWarmupReturnsTheCompleteFallbackCatalog() {
        val repository = DefaultMiniGameCatalogRepository(LruResourceCache(capacity = 1))

        val catalog = repository.read()

        assertEquals(12, catalog.games.size)
        assertEquals(
            listOf(
                MiniGameDefinition("memorama", "Memorama", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition("memorama-2", "Memorama 2", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition("memorama-3", "Memorama 3", 0xFF7A45A7L, "minigame_memorama"),
                MiniGameDefinition("cruza-calle", "Cruza la calle", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("cruza-calle-2", "Cruza la calle 2", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("cruza-calle-3", "Cruza la calle 3", 0xFF16A9CFL, "minigame_cruza_calle"),
                MiniGameDefinition("puntos-calma", "Puntos de calma", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("puntos-calma-2", "Puntos de calma 2", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("puntos-calma-3", "Puntos de calma 3", 0xFF4FB5A5L, "minigame_puntos_calma"),
                MiniGameDefinition("frena-tiempo", "Frena a tiempo", 0xFF1B2DBAL, "minigame_frena_tiempo"),
                MiniGameDefinition("frena-tiempo-2", "Frena a tiempo 2", 0xFF1B2DBAL, "minigame_frena_tiempo"),
                MiniGameDefinition("frena-tiempo-3", "Frena a tiempo 3", 0xFF1B2DBAL, "minigame_frena_tiempo")
            ),
            catalog.games
        )
        assertSame(catalog, repository.read())
    }

    @Test
    fun catalogCacheKeyHasStableMinigamesNamespace() {
        assertEquals("minigames:catalog", MiniGameCatalogCacheKey.CATALOG.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogRejectsDuplicateGameIds() {
        MiniGameCatalog.of(
            listOf(
                MiniGameDefinition("same", "Uno", 0xFF000000L, "artwork_one"),
                MiniGameDefinition("same", "Dos", 0xFFFFFFFFL, "artwork_two")
            )
        )
    }

    @Test(expected = UnsupportedOperationException::class)
    fun catalogGamesCannotBeMutatedThroughThePublicList() {
        val repository = DefaultMiniGameCatalogRepository(LruResourceCache(capacity = 1))

        @Suppress("UNCHECKED_CAST")
        val games = repository.read().games as MutableList<MiniGameDefinition>
        games.clear()
    }

    @Test
    fun readingUsesTheCatalogAlreadyPresentInCache() {
        val cache = LruResourceCache<MiniGameCatalog>(capacity = 1)
        val cachedCatalog = MiniGameCatalog.default()
        cache.put(MiniGameCatalogCacheKey.CATALOG, cachedCatalog)
        val repository = DefaultMiniGameCatalogRepository(cache)

        assertSame(cachedCatalog, repository.read())
    }

    @Test
    fun warmupPublishesTheCatalogOnlyAfterSuccessfulCompletionAndDeduplicates() {
        val cache = LruResourceCache<MiniGameCatalog>(capacity = 1)
        val repository = DefaultMiniGameCatalogRepository(cache)
        val scheduler = ControlledTaskScheduler()
        val coordinator = DefaultScreenWarmupCoordinator(scheduler)

        try {
            assertEquals(AppDestination.MINIGAMES, repository.warmupSpec().destination)
            assertEquals("minigames:catalog", repository.warmupSpec().key.value)
            assertTrue(coordinator.submit(repository.warmupSpec()))
            assertFalse(coordinator.submit(repository.warmupSpec()))

            coordinator.enable()

            assertEquals(1, scheduler.tasks.size)
            assertEquals(TaskPriority.PREFETCH, scheduler.tasks.single().priority)
            assertNull(cache.get(MiniGameCatalogCacheKey.CATALOG))

            scheduler.runNext()

            assertEquals(12, repository.read().games.size)
            assertSame(repository.read(), cache.get(MiniGameCatalogCacheKey.CATALOG))
        } finally {
            coordinator.close()
        }
    }
}

private class ControlledTaskScheduler : AppTaskScheduler {
    val tasks = mutableListOf<ControlledTask<*>>()

    override fun createScope(): TaskScope = ControlledTaskScope()

    override fun <T> submit(
        key: TaskKey,
        priority: TaskPriority,
        scope: TaskScope?,
        work: () -> T
    ): TaskHandle<T> = ControlledTask(key, priority, scope, work).also { tasks += it }

    override fun cancel(key: TaskKey): Boolean =
        tasks.firstOrNull { it.key == key }?.cancel() ?: false

    fun runNext() {
        tasks.firstOrNull { !it.isDone }?.run()
    }

    override fun close() = Unit
}

private class ControlledTask<T>(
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
        val taskResult = try {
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

private class ControlledTaskScope : TaskScope {
    override var isCancelled: Boolean = false
        private set

    override fun cancel(): Boolean {
        if (isCancelled) return false
        isCancelled = true
        return true
    }
}
