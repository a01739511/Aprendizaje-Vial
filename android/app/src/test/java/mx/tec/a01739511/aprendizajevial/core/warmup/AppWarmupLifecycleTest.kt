package mx.tec.a01739511.aprendizajevial.core.warmup

import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class AppWarmupLifecycleTest {
    @Test
    fun homeVisibleFrameEnablesWarmupOnlyOnce() {
        val enableCount = AtomicInteger()
        val coordinator = RecordingWarmupCoordinator(enableCount)
        val lifecycle = AppWarmupLifecycle(coordinator)

        lifecycle.onHomeVisibleFrame()
        lifecycle.onHomeVisibleFrame()

        assertEquals(1, enableCount.get())
    }
}

private class RecordingWarmupCoordinator(
    private val enableCount: AtomicInteger
) : ScreenWarmupCoordinator {
    override fun submit(spec: ScreenWarmupSpec): Boolean = error("Not used by this behavior test")

    override fun enable() {
        enableCount.incrementAndGet()
    }

    override fun state(key: mx.tec.a01739511.aprendizajevial.core.async.TaskKey): WarmupState =
        WarmupState.NOT_SUBMITTED

    override fun cancel(key: mx.tec.a01739511.aprendizajevial.core.async.TaskKey): Boolean = false

    override fun cancel(destination: mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination): Int = 0

    override fun close() = Unit
}
