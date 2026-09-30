package mx.tec.a01739511.aprendizajevial.ui.home.map

import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.DefaultAppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.PriorityTaskDispatcher
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.state.ResourceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapContentPreparationTest {
    @Test
    fun request_publishesLoading_beforeSourceCompletes_andReadyAfterSuccess() {
        val sourceStarted = CountDownLatch(1)
        val sourceRelease = CountDownLatch(1)
        val source = MapContentSource<String, String> { request ->
            sourceStarted.countDown()
            sourceRelease.await(2, TimeUnit.SECONDS)
            "prepared:$request"
        }
        val scheduler = newScheduler()
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-first")
        )

        try {
            assertEquals(ResourceState.Idle, preparation.state)

            preparation.prepare("individual")

            assertEquals(ResourceState.Loading<String>(), preparation.state)
            assertTrue(sourceStarted.await(2, TimeUnit.SECONDS))

            sourceRelease.countDown()
            awaitState(preparation) { it == ResourceState.Ready("prepared:individual") }
        } finally {
            preparation.close()
            scheduler.close()
        }
    }

    @Test
    fun newRequest_keepsPreviousContent_visible_untilReplacementIsReady() {
        val replacementStarted = CountDownLatch(1)
        val replacementRelease = CountDownLatch(1)
        val source = MapContentSource<String, String> { request ->
            if (request == "old") {
                "old-content"
            } else {
                replacementStarted.countDown()
                replacementRelease.await(2, TimeUnit.SECONDS)
                "new-content"
            }
        }
        val scheduler = newScheduler()
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-previous")
        )

        try {
            preparation.prepare("old")
            awaitState(preparation) { it == ResourceState.Ready("old-content") }

            preparation.prepare("new")

            assertEquals(ResourceState.Loading("old-content"), preparation.state)
            assertTrue(replacementStarted.await(2, TimeUnit.SECONDS))
            assertEquals(ResourceState.Loading("old-content"), preparation.state)

            replacementRelease.countDown()
            awaitState(preparation) { it == ResourceState.Ready("new-content") }
        } finally {
            preparation.close()
            scheduler.close()
        }
    }

    @Test
    fun failedReplacement_exposesError_andKeepsPreviousContent() {
        val failure = IllegalStateException("source unavailable")
        val source = MapContentSource<String, String> { request ->
            if (request == "old") "old-content" else throw failure
        }
        val scheduler = newScheduler()
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-failure")
        )

        try {
            preparation.prepare("old")
            awaitState(preparation) { it == ResourceState.Ready("old-content") }

            preparation.prepare("failed")

            awaitState(preparation) {
                it is ResourceState.Failed &&
                    it.error === failure &&
                    it.content == "old-content"
            }
        } finally {
            preparation.close()
            scheduler.close()
        }
    }

    @Test
    fun cancellingReplacement_restoresPreviousReadyContent() {
        val replacementStarted = CountDownLatch(1)
        val replacementRelease = CountDownLatch(1)
        val source = MapContentSource<String, String> { request ->
            if (request == "old") {
                "old-content"
            } else {
                replacementStarted.countDown()
                replacementRelease.await(2, TimeUnit.SECONDS)
                "new-content"
            }
        }
        val scheduler = newScheduler()
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-cancel")
        )

        try {
            preparation.prepare("old")
            awaitState(preparation) { it == ResourceState.Ready("old-content") }

            preparation.prepare("new")
            assertTrue(replacementStarted.await(2, TimeUnit.SECONDS))
            assertTrue(preparation.cancel())

            awaitState(preparation) { it == ResourceState.Ready("old-content") }
            replacementRelease.countDown()
        } finally {
            replacementRelease.countDown()
            preparation.close()
            scheduler.close()
        }
    }

    @Test
    fun olderRequest_cannotReplaceNewerReadyContent() {
        val oldStarted = CountDownLatch(1)
        val releaseOld = CountDownLatch(1)
        val oldFinished = CountDownLatch(1)
        val source = MapContentSource<String, String> { request ->
            if (request == "old") {
                oldStarted.countDown()
                try {
                    while (!releaseOld.await(25, TimeUnit.MILLISECONDS)) {
                        // Keep the source alive long enough to complete out of order.
                    }
                } catch (_: InterruptedException) {
                    while (!releaseOld.await(25, TimeUnit.MILLISECONDS)) {
                        // Cancellation must not make an obsolete result current.
                    }
                } finally {
                    oldFinished.countDown()
                }
                "old-content"
            } else {
                "new-content"
            }
        }
        val scheduler = newScheduler(workerCount = 2)
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-obsolete")
        )

        try {
            preparation.prepare("old")
            assertTrue(oldStarted.await(2, TimeUnit.SECONDS))

            preparation.prepare("new")
            awaitState(preparation) { it == ResourceState.Ready("new-content") }

            releaseOld.countDown()
            assertTrue(oldFinished.await(2, TimeUnit.SECONDS))
            assertEquals(ResourceState.Ready("new-content"), preparation.state)
        } finally {
            releaseOld.countDown()
            preparation.close()
            scheduler.close()
        }
    }

    @Test
    fun observer_receivesResourceStateTransitions() {
        val observed = CopyOnWriteArrayList<ResourceState<String>>()
        val source = MapContentSource<String, String> { "prepared:$it" }
        val scheduler = newScheduler()
        val preparation = ScheduledMapContentPreparer(
            scheduler = scheduler,
            source = source,
            taskKey = TaskKey("map-content-preparation-observer")
        )

        try {
            val subscription = preparation.observe { observed += it }
            preparation.prepare("individual")

            awaitState(preparation) { it == ResourceState.Ready("prepared:individual") }
            assertEquals(ResourceState.Idle, observed.first())
            assertTrue(observed.any { it == ResourceState.Loading<String>() })
            assertEquals(ResourceState.Ready("prepared:individual"), observed.last())

            subscription.close()
        } finally {
            preparation.close()
            scheduler.close()
        }
    }

    private fun newScheduler(workerCount: Int = 1): AppTaskScheduler = DefaultAppTaskScheduler(
        dispatcher = PriorityTaskDispatcher(workerCount = workerCount),
        completionExecutor = Executor { it.run() }
    )

    private fun <T> awaitState(
        preparation: MapContentPreparer<*, T>,
        predicate: (ResourceState<T>) -> Boolean
    ) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (System.nanoTime() < deadline && !predicate(preparation.state)) {
            Thread.sleep(10)
        }
        assertTrue("Timed out waiting for state: ${preparation.state}", predicate(preparation.state))
    }
}
