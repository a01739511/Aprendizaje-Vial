package mx.tec.a01739511.aprendizajevial.core.performance

/** Public definition of a diagnostic scenario used by the map baseline harness. */
data class DiagnosticScenarioDefinition(
    val name: String,
    val gestureStates: List<String>,
    /** Trace section names or prefixes emitted while the scenario is running. */
    val traceNames: List<String>
) {
    init {
        require(name.isNotBlank()) { "name must not be blank." }
        require(gestureStates.isNotEmpty()) { "gestureStates must not be empty." }
        require(gestureStates.none { it.isBlank() }) {
            "gestureStates must not contain blank values."
        }
        require(traceNames.isNotEmpty()) { "traceNames must not be empty." }
        require(traceNames.none { it.isBlank() }) {
            "traceNames must not contain blank values."
        }
    }
}

/** Stable scenario names emitted by the performance diagnostics. */
object DiagnosticScenarioCatalog {
    const val HOME_TO_MULTIPLAYER_SETUP = "HOME_TO_MULTIPLAYER_SETUP"
    const val MULTIPLAYER_SETUP_TO_MINIGAMES = "MULTIPLAYER_SETUP_TO_MINIGAMES"
    const val MINIGAMES_TO_GAMEPLAY = "MINIGAMES_TO_GAMEPLAY"
    const val INDIVIDUAL_MAP_GESTURE_SEQUENCE = "INDIVIDUAL_MAP_GESTURE_SEQUENCE"
    const val INDIVIDUAL_MAP_RENDERER_BASELINE_NAME = "INDIVIDUAL_MAP_RENDERER_BASELINE"
    const val PATTERN_SCREEN_CONTINUITY = "PATTERN_SCREEN_CONTINUITY"

    val INDIVIDUAL_MAP_RENDERER_BASELINE = DiagnosticScenarioDefinition(
        name = INDIVIDUAL_MAP_RENDERER_BASELINE_NAME,
        gestureStates = listOf(
            MapDiagnosticGestureState.FIT_BASELINE,
            MapDiagnosticGestureState.PAN_LOW,
            MapDiagnosticGestureState.ZOOM_IN_GRADUAL,
            MapDiagnosticGestureState.PAN_MEDIUM,
            MapDiagnosticGestureState.PAN_HIGH,
            MapDiagnosticGestureState.ZOOM_OUT_GRADUAL,
            MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
        ),
        traceNames = listOf(
            "AprendizajeVial.map.gesture",
            "AprendizajeVial.map.region-assembly",
            "AprendizajeVial.map.render"
        )
    )

    /** All canonical scenario names in the order used by the diagnostic suite. */
    val all: List<String> = listOf(
        HOME_TO_MULTIPLAYER_SETUP,
        MULTIPLAYER_SETUP_TO_MINIGAMES,
        MINIGAMES_TO_GAMEPLAY,
        INDIVIDUAL_MAP_GESTURE_SEQUENCE,
        INDIVIDUAL_MAP_RENDERER_BASELINE_NAME,
        PATTERN_SCREEN_CONTINUITY
    )
}
