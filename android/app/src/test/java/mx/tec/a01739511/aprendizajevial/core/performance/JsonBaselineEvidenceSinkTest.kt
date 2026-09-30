package mx.tec.a01739511.aprendizajevial.core.performance

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonBaselineEvidenceSinkTest {
    @Test
    fun writesVersionedEvidenceAndPreservesIncompleteAcceptanceStatus() {
        val directory = Files.createTempDirectory("baseline-evidence-test").toFile()
        val evidence = BaselineEvidence(
            deviceProfile = "test-device",
            entryToUsefulMapNanos = 10L,
            visualStates = listOf(BaselineVisualState.BITMAP_VISIBLE),
            gestureStates = setOf(BaselineGestureState.FIT_BASELINE),
            frameDurationNanos = listOf(10L),
            frameOverrunNanos = listOf(0L),
            bitmapBytes = 20L,
            captures = setOf(BaselineCaptureKind.FULL_MAP)
        )
        val result = BaselineAcceptanceContract.evaluate(evidence)

        try {
            val output = JsonBaselineEvidenceSink(directory).write(
                runId = "run with spaces",
                evidence = evidence,
                acceptance = result,
                captureFiles = mapOf(BaselineCaptureKind.FULL_MAP to "full-map.png")
            )

            assertTrue(output.isFile)
            val text = output.readText()
            assertTrue(text.contains("\"schemaVersion\": 1"))
            assertTrue(text.contains("\"runId\": \"run with spaces\""))
            assertTrue(text.contains("\"status\": \"INCONCLUSIVE\""))
            assertTrue(text.contains("\"isAccepted\": false"))
            assertTrue(text.contains("\"full-map.png\""))
            assertTrue(text.contains("gesture evidence is missing"))
        } finally {
            directory.deleteRecursively()
        }
    }
}
