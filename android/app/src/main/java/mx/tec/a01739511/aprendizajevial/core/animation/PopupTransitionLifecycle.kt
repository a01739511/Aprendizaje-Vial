package mx.tec.a01739511.aprendizajevial.core.animation

enum class PopupTransitionLifecycleState {
    ENTERING,
    VISIBLE,
    EXITING,
    DISMISSED
}

/** Public lifecycle gate that prevents duplicate dismissals during popup exit. */
class PopupTransitionLifecycle(isImmediate: Boolean) {
    var state: PopupTransitionLifecycleState =
        if (isImmediate) PopupTransitionLifecycleState.VISIBLE
        else PopupTransitionLifecycleState.ENTERING
        private set

    fun markEnterComplete() {
        if (state == PopupTransitionLifecycleState.ENTERING) {
            state = PopupTransitionLifecycleState.VISIBLE
        }
    }

    fun requestDismiss(): Boolean = when (state) {
        PopupTransitionLifecycleState.ENTERING,
        PopupTransitionLifecycleState.VISIBLE -> {
            state = PopupTransitionLifecycleState.EXITING
            true
        }

        PopupTransitionLifecycleState.EXITING,
        PopupTransitionLifecycleState.DISMISSED -> false
    }

    fun completeExit(onDismiss: () -> Unit): Boolean {
        if (state != PopupTransitionLifecycleState.EXITING) return false

        state = PopupTransitionLifecycleState.DISMISSED
        onDismiss()
        return true
    }
}
