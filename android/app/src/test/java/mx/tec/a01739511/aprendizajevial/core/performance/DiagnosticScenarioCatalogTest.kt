package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticScenarioCatalogTest {
    @Test
    fun individualMapRendererBaselineDefinesItsPublicGestureAndTraceContract() {
        val scenario = DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE

        assertEquals(
            DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE_NAME,
            scenario.name
        )
        assertEquals(
            listOf(
                MapDiagnosticGestureState.FIT_BASELINE,
                MapDiagnosticGestureState.PAN_LOW,
                MapDiagnosticGestureState.ZOOM_IN_GRADUAL,
                MapDiagnosticGestureState.PAN_MEDIUM,
                MapDiagnosticGestureState.PAN_HIGH,
                MapDiagnosticGestureState.ZOOM_OUT_GRADUAL,
                MapDiagnosticGestureState.ZOOM_PAN_ALTERNATING
            ),
            scenario.gestureStates
        )
        assertEquals(
            listOf(
                "AprendizajeVial.map.gesture",
                "AprendizajeVial.map.region-assembly",
                "AprendizajeVial.map.render"
            ),
            scenario.traceNames
        )
    }

    @Test
    fun canonicalNamesKeepTheValuesAlreadyEmitted() {
        assertEquals("HOME_TO_MULTIPLAYER_SETUP", DiagnosticScenarioCatalog.HOME_TO_MULTIPLAYER_SETUP)
        assertEquals(
            "MULTIPLAYER_SETUP_TO_MINIGAMES",
            DiagnosticScenarioCatalog.MULTIPLAYER_SETUP_TO_MINIGAMES
        )
        assertEquals("MINIGAMES_TO_GAMEPLAY", DiagnosticScenarioCatalog.MINIGAMES_TO_GAMEPLAY)
        assertEquals(
            "INDIVIDUAL_MAP_GESTURE_SEQUENCE",
            DiagnosticScenarioCatalog.INDIVIDUAL_MAP_GESTURE_SEQUENCE
        )
        assertEquals("PATTERN_SCREEN_CONTINUITY", DiagnosticScenarioCatalog.PATTERN_SCREEN_CONTINUITY)
    }

    @Test
    fun allContainsEachCanonicalScenarioExactlyOnceInDiagnosticOrder() {
        assertEquals(
            listOf(
                DiagnosticScenarioCatalog.HOME_TO_MULTIPLAYER_SETUP,
                DiagnosticScenarioCatalog.MULTIPLAYER_SETUP_TO_MINIGAMES,
                DiagnosticScenarioCatalog.MINIGAMES_TO_GAMEPLAY,
                DiagnosticScenarioCatalog.INDIVIDUAL_MAP_GESTURE_SEQUENCE,
                DiagnosticScenarioCatalog.INDIVIDUAL_MAP_RENDERER_BASELINE_NAME,
                DiagnosticScenarioCatalog.PATTERN_SCREEN_CONTINUITY
            ),
            DiagnosticScenarioCatalog.all
        )
        assertEquals(DiagnosticScenarioCatalog.all.size, DiagnosticScenarioCatalog.all.toSet().size)
        assertTrue(DiagnosticScenarioCatalog.all.all(String::isNotBlank))
    }
}
