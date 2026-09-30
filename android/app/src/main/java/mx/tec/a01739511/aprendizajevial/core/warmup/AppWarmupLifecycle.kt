package mx.tec.a01739511.aprendizajevial.core.warmup

import java.util.concurrent.atomic.AtomicBoolean

/** Coordinates the one-time transition from the visible Home frame to warmup. */
class AppWarmupLifecycle(
    private val coordinator: ScreenWarmupCoordinator
) {
    private val enabled = AtomicBoolean(false)

    /** Enables warmup once Home has committed and one subsequent frame has elapsed. */
    fun onHomeVisibleFrame() {
        if (enabled.compareAndSet(false, true)) {
            coordinator.enable()
        }
    }
}
