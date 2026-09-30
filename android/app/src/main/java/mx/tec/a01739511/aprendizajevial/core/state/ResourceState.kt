package mx.tec.a01739511.aprendizajevial.core.state

sealed interface ResourceState<out T> {
    val content: T?

    data object Idle : ResourceState<Nothing> {
        override val content: Nothing? = null
    }

    data class Loading<T>(override val content: T? = null) : ResourceState<T>

    data class Ready<T>(override val content: T) : ResourceState<T>

    data class Failed<T>(
        val error: Throwable,
        override val content: T? = null
    ) : ResourceState<T>
}
