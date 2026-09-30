package mx.tec.a01739511.aprendizajevial.core.performance

import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticExecutionModeTest {
    @Test
    fun publicContractExposesTheTwoSupportedExecutionModes() {
        assertEquals(
            listOf(
                DiagnosticExecutionMode.CAUSAL,
                DiagnosticExecutionMode.ACCEPTANCE
            ),
            DiagnosticExecutionMode.entries.toList()
        )
    }

    @Test
    fun legacyMetadataConstructionDefaultsToCausalMode() {
        val metadata = referenceMetadata()
        val manifest = DiagnosticExecutionManifest(
            executionId = "execution-1",
            expectedScenarios = listOf(
                DiagnosticScenarioExpectation(scenario = "HOME_TO_MULTIPLAYER")
            ),
            referenceMetadata = metadata
        )

        assertEquals(DiagnosticExecutionMode.CAUSAL, metadata.executionMode)
        assertEquals(DiagnosticExecutionMode.CAUSAL, manifest.executionMode)
    }

    @Test
    fun manifestAndMetadataPreserveAnExplicitAcceptanceMode() {
        val metadata = referenceMetadata().copy(
            executionMode = DiagnosticExecutionMode.ACCEPTANCE
        )
        val manifest = DiagnosticExecutionManifest(
            executionId = "execution-1",
            expectedScenarios = listOf(
                DiagnosticScenarioExpectation(scenario = "HOME_TO_MULTIPLAYER")
            ),
            referenceMetadata = metadata,
            executionMode = DiagnosticExecutionMode.ACCEPTANCE
        )

        assertEquals(DiagnosticExecutionMode.ACCEPTANCE, metadata.executionMode)
        assertEquals(DiagnosticExecutionMode.ACCEPTANCE, manifest.executionMode)
    }

    private fun referenceMetadata() = DiagnosticRunMetadata(
        runId = "reference",
        scenario = "REFERENCE",
        apkVersion = "debug",
        deviceModel = "test-device",
        apiLevel = 36,
        orientation = "portrait",
        refreshRateHz = 60f,
        warmupIterations = 0,
        measuredIterations = 1,
        cacheState = DiagnosticCacheState.COLD
    )
}
