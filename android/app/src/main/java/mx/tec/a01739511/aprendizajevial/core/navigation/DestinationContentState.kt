package mx.tec.a01739511.aprendizajevial.core.navigation

/** Explicit readiness state exposed by the destination host without changing its visuals. */
enum class DestinationContentState {
    SHELL_VISIBLE,
    LOADING,
    READY,
    FAILED
}
