package mx.tec.a01739511.aprendizajevial.core.warmup

import java.util.ArrayDeque
import mx.tec.a01739511.aprendizajevial.core.async.AppTaskScheduler
import mx.tec.a01739511.aprendizajevial.core.async.TaskHandle
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.async.TaskPriority
import mx.tec.a01739511.aprendizajevial.core.async.TaskResult
import mx.tec.a01739511.aprendizajevial.core.async.TaskScope
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination

/**
 * Serializes low-priority preparation so it cannot compete with visible work
 * for more than one scheduler slot owned by this coordinator.
 */
class DefaultScreenWarmupCoordinator(
    private val scheduler: AppTaskScheduler
) : ScreenWarmupCoordinator {
    private val lock = Any()
    private val specs = LinkedHashMap<TaskKey, ScreenWarmupSpec>()
    private val states = LinkedHashMap<TaskKey, WarmupState>()
    private val pending = ArrayDeque<TaskKey>()
    private val scope: TaskScope = scheduler.createScope()
    private var active: ActiveTask? = null
    private var enabled = false
    private var closed = false

    override fun submit(spec: ScreenWarmupSpec): Boolean {
        synchronized(lock) {
            if (closed || specs.containsKey(spec.key)) return false

            specs[spec.key] = spec
            states[spec.key] = WarmupState.QUEUED
            pending.addLast(spec.key)
            startNextLocked()
            return true
        }
    }

    override fun enable() {
        synchronized(lock) {
            if (closed || enabled) return
            enabled = true
            startNextLocked()
        }
    }

    override fun state(key: TaskKey): WarmupState =
        synchronized(lock) { states[key] ?: WarmupState.NOT_SUBMITTED }

    override fun cancel(key: TaskKey): Boolean {
        synchronized(lock) {
            if (closed) return false
            val currentState = states[key] ?: return false
            if (currentState == WarmupState.READY || currentState == WarmupState.CANCELLED) {
                return false
            }

            pending.remove(key)
            states[key] = WarmupState.CANCELLED
            val activeTask = active
            if (activeTask?.key == key) {
                activeTask.handle?.cancel()
            } else {
                startNextLocked()
            }
            return true
        }
    }

    override fun cancel(destination: AppDestination): Int {
        synchronized(lock) {
            if (closed) return 0

            val keys = specs.values
                .filter { it.destination == destination }
                .map { it.key }
            val cancellableKeys = keys.filter { key ->
                when (states[key]) {
                    WarmupState.READY,
                    WarmupState.CANCELLED -> false
                    else -> true
                }
            }
            if (cancellableKeys.isEmpty()) return 0

            cancellableKeys.forEach { key ->
                pending.remove(key)
                states[key] = WarmupState.CANCELLED
            }

            val activeTask = active
            if (activeTask?.let { it.key in cancellableKeys } == true) {
                activeTask?.handle?.cancel()
            } else {
                startNextLocked()
            }
            return cancellableKeys.size
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            pending.clear()
            states.keys.toList().forEach { key ->
                when (states[key]) {
                    WarmupState.QUEUED,
                    WarmupState.RUNNING -> states[key] = WarmupState.CANCELLED
                    else -> Unit
                }
            }
            active?.handle?.cancel()
            scope.cancel()
            active = null
        }
    }

    private fun startNextLocked() {
        if (!enabled || closed || active != null) return

        while (pending.isNotEmpty()) {
            val key = pending.removeFirst()
            if (states[key] != WarmupState.QUEUED) continue

            val spec = specs.getValue(key)
            val task = ActiveTask(key)
            active = task
            states[key] = WarmupState.RUNNING

            val handle = try {
                scheduler.submit(
                    key = key,
                    priority = TaskPriority.PREFETCH,
                    scope = scope,
                    work = spec.work
                )
            } catch (_: Throwable) {
                active = null
                states[key] = WarmupState.FAILED
                continue
            }

            task.handle = handle
            handle.onComplete { result -> complete(key, task, result) }
            return
        }
    }

    private fun complete(key: TaskKey, task: ActiveTask, result: TaskResult<Unit>) {
        synchronized(lock) {
            if (closed || active !== task) return

            if (states[key] != WarmupState.RUNNING) {
                active = null
                startNextLocked()
                return
            }

            states[key] = when (result) {
                is TaskResult.Success -> {
                    try {
                        specs.getValue(key).publishPreparedValue()
                        WarmupState.READY
                    } catch (_: Throwable) {
                        WarmupState.FAILED
                    }
                }
                is TaskResult.Failure -> WarmupState.FAILED
                TaskResult.Cancelled -> WarmupState.CANCELLED
            }
            active = null
            startNextLocked()
        }
    }

    private class ActiveTask(val key: TaskKey) {
        var handle: TaskHandle<Unit>? = null
    }
}
