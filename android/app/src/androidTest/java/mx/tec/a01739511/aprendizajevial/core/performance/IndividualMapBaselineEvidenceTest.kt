package mx.tec.a01739511.aprendizajevial.core.performance

import mx.tec.a01739511.aprendizajevial.ui.home.productionMapFrameTag

import android.graphics.Bitmap
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.MainActivity
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererFeatureFlags
import mx.tec.a01739511.aprendizajevial.ui.home.map.MapRendererMode
import mx.tec.a01739511.aprendizajevial.core.performance.BaselineAcceptanceStatus
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IndividualMapBaselineEvidenceTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun capturesFullMapAndMaxZoomAndRejectsIncompleteBaselineEvidence() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val rendererMode = MapRendererFeatureFlags.from(context).rendererMode
        val runId = "tiles-lod-punto-0-${System.nanoTime()}"
        val outputDirectory = File(context.cacheDir, runId)
        val visualStates = mutableListOf<BaselineVisualState>()
        val gestureMarkers = mutableListOf<GestureMarker>()
        val entryStartedAt = System.nanoTime()
        var usefulMapAt: Long
        val fullMapCapture: File
        val maxZoomCapture: File

        val intent = Intent(context, MainActivity::class.java)
            .putExtra("diagnostic_map_baseline", true)
            .putExtra("diagnostic_run_id", runId)
            .putExtra("diagnostic_output_directory", outputDirectory.absolutePath)
            .putExtra("diagnostic_initial_destination", AppDestination.INDIVIDUAL_MAP.name)

        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            composeTestRule.waitForTag(productionMapFrameTag(), 30_000)
            composeTestRule.waitForTag("individual-map-viewport", 15_000)
            composeTestRule.waitForTag("individual-map-content-ready", 30_000)
            usefulMapAt = System.nanoTime()
            visualStates += BaselineVisualState.BITMAP_VISIBLE
            val bitmapBytes = if (rendererMode == MapRendererMode.ILLUSTRATED) {
                null
            } else {
                composeTestRule.telemetryDescription().longValue("bitmapBytes")
            }

            fullMapCapture = captureScreenshot(
                instrumentation = instrumentation,
                outputDirectory = outputDirectory,
                fileName = "full-map.png"
            )

            composeTestRule.runBaselineGestures(gestureMarkers)
            composeTestRule.waitForIdle()
            Thread.sleep(300L)

            composeTestRule.resetMapToFit()
            composeTestRule.pinchGesture(20f, 180f)
            composeTestRule.waitForIdle()
            Thread.sleep(400L)
            composeTestRule.pinchGesture(20f, 180f)
            composeTestRule.waitForIdle()
            Thread.sleep(400L)
            maxZoomCapture = captureScreenshot(
                instrumentation = instrumentation,
                outputDirectory = outputDirectory,
                fileName = "max-zoom.png"
            )

            scenario.close()

            val diagnosticReport = outputDirectory.listFiles().orEmpty()
                .singleOrNull { it.name.startsWith("baseline-map-") && it.extension == "json" }
            assertTrue(
                "Exactly one diagnostic report is required in ${outputDirectory.absolutePath}",
                diagnosticReport != null
            )
            val reportText = requireNotNull(diagnosticReport).readText()
            val rawSamples = reportText.rawSamples()
            val rawGestureStates = BaselineGestureState.entries
                .filter { state -> rawSamples.any { sample -> sample.phase == state.name } }
                .toSet()
            val markerGestureStates = gestureMarkers
                .filter { marker -> rawSamples.any { sample -> sample.overlaps(marker) } }
                .map { marker -> BaselineGestureState.valueOf(marker.state) }
                .toSet()
            val gestureStates = rawGestureStates + markerGestureStates
            writeGestureFrameAttribution(
                outputDirectory = outputDirectory,
                runId = runId,
                markers = gestureMarkers,
                samples = rawSamples
            )
           val evidence = BaselineEvidence(
                deviceProfile = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
                entryToUsefulMapNanos = usefulMapAt - entryStartedAt,
                visualStates = visualStates.toList(),
                gestureStates = gestureStates,
                frameDurationNanos = reportText.longValues("frameDurationCpuNanos"),
                frameOverrunNanos = reportText.longValues("frameOverrunNanos"),
                bitmapBytes = bitmapBytes,
                captures = setOf(
                    BaselineCaptureKind.FULL_MAP,
                    BaselineCaptureKind.MAX_ZOOM
                )
            )
            val acceptance = BaselineAcceptanceContract.evaluate(evidence)
            JsonBaselineEvidenceSink(outputDirectory).write(
                runId = runId,
                evidence = evidence,
                acceptance = acceptance,
                captureFiles = mapOf(
                    BaselineCaptureKind.FULL_MAP to fullMapCapture.name,
                    BaselineCaptureKind.MAX_ZOOM to maxZoomCapture.name
                )
            )

            val expectedIllustratedLimitation = rendererMode == MapRendererMode.ILLUSTRATED &&
                acceptance.status == BaselineAcceptanceStatus.INCONCLUSIVE &&
                acceptance.inconclusiveReasons == listOf("bitmap memory evidence is missing.")
            assertTrue(
                "Baseline evidence is ${acceptance.status}: " +
                    (acceptance.errors + acceptance.inconclusiveReasons).joinToString(),
                acceptance.isAccepted || expectedIllustratedLimitation
            )
        } finally {
            scenario.close()
        }
    }

    private fun ComposeTestRule.waitForTag(tag: String, timeoutMillis: Long) {
        waitUntil(timeoutMillis) {
            onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeTestRule.telemetryDescription(): String =
        onNodeWithTag("individual-map-baseline-telemetry")
            .fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]

    private fun ComposeTestRule.runBaselineGestures(markers: MutableList<GestureMarker>) {
        // Keep this sequence identical to C4MapInteractionIntegrationTest.
        recordGesture(markers, BaselineGestureState.PAN_LOW) { pan(Offset(72f, 0f)) }
        recordGesture(markers, BaselineGestureState.PAN_LOW) { pan(Offset(-96f, 36f)) }
        recordGesture(markers, BaselineGestureState.ZOOM_IN_GRADUAL) {
            pinchGesture(40f, 120f, 180L)
        }
        recordGesture(markers, BaselineGestureState.PAN_MEDIUM) {
            pan(Offset(108f, -44f))
        }
        recordGesture(markers, BaselineGestureState.PAN_MEDIUM) {
            pan(Offset(-120f, 52f))
        }
        recordGesture(markers, BaselineGestureState.ZOOM_IN_GRADUAL) {
            pinchGesture(28f, 180f, 180L)
        }
        recordGesture(markers, BaselineGestureState.PAN_HIGH) {
            pan(Offset(132f, -76f))
        }
        recordGesture(markers, BaselineGestureState.PAN_HIGH) {
            pan(Offset(-144f, 68f))
        }
        recordGesture(markers, BaselineGestureState.ZOOM_OUT_GRADUAL) {
            pinchGesture(160f, 52f, 180L)
        }
        recordGesture(markers, BaselineGestureState.ZOOM_PAN_ALTERNATING) {
            pinchWithPanGesture()
        }
    }

    private fun ComposeTestRule.recordGesture(
        markers: MutableList<GestureMarker>,
        state: BaselineGestureState,
        action: () -> Unit
    ) {
        val startedAtNanos = System.nanoTime()
        action()
        waitForIdle()
        Thread.sleep(220L)
        val endedAtNanos = System.nanoTime()
        markers += GestureMarker(
            state = state.name,
            startedAtNanos = startedAtNanos,
            endedAtNanos = endedAtNanos
        )
    }

   private fun ComposeTestRule.resetMapToFit() {
        repeat(3) {
            pinchGesture(260f, 20f, 500L)
            waitForIdle()
            Thread.sleep(250L)
        }
        pan(Offset(120f, -80f))
        waitForIdle()
        Thread.sleep(250L)
    }

    private fun ComposeTestRule.pan(delta: Offset) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val start = Offset(width * .50f, height * .68f)
            swipe(start = start, end = start + delta, durationMillis = 180)
        }
    }

    private fun ComposeTestRule.pinchGesture(
        startHalfDistance: Float,
        endHalfDistance: Float,
        durationMillis: Long = 1_000L
    ) {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val center = Offset(width * .50f, height * .68f)
            pinch(
                start0 = center - Offset(startHalfDistance, 0f),
                end0 = center - Offset(endHalfDistance, 0f),
                start1 = center + Offset(startHalfDistance, 0f),
                end1 = center + Offset(endHalfDistance, 0f),
                durationMillis = durationMillis
            )
        }
    }

    private fun ComposeTestRule.pinchWithPanGesture() {
        onNodeWithTag("individual-map-viewport").performTouchInput {
            val startCenter = Offset(width * .46f, height * .62f)
            val endCenter = startCenter + Offset(96f, -42f)
            pinch(
                start0 = startCenter - Offset(42f, 0f),
                end0 = endCenter - Offset(104f, 0f),
                start1 = startCenter + Offset(42f, 0f),
                end1 = endCenter + Offset(104f, 0f),
                durationMillis = 180L
            )
        }
    }

    private fun captureScreenshot(
        instrumentation: android.app.Instrumentation,
        outputDirectory: File,
        fileName: String
    ): File {
        require(outputDirectory.mkdirs() || outputDirectory.isDirectory)
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        val output = File(outputDirectory, fileName)
        output.outputStream().use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                "Could not write screenshot ${output.absolutePath}"
            }
        }
        bitmap.recycle()
        return output
    }

    private fun String.longValue(name: String): Long =
        Regex("$name=(-?\\d+)").find(this)?.groupValues?.get(1)?.toLong()
            ?: error("Missing $name from telemetry: $this")

    private fun String.longValues(name: String): List<Long> =
        Regex("\"$name\":\\s*(-?\\d+)")
            .findAll(this)
            .map { match -> match.groupValues[1].toLong() }
            .toList()
    private fun String.rawSamples(): List<RawFrameSample> =
        Regex("""\{"iteration":\s*(\d+),\s*"phase":\s*"([^"]+)",\s*"startedAtNanos":\s*(-?\d+),\s*"endedAtNanos":\s*(-?\d+)""")
            .findAll(this)
            .map { match ->
                RawFrameSample(
                    iteration = match.groupValues[1].toInt(),
                    phase = match.groupValues[2],
                    startedAtNanos = match.groupValues[3].toLong(),
                    endedAtNanos = match.groupValues[4].toLong()
                )
            }
            .toList()

    private fun RawFrameSample.overlaps(marker: GestureMarker): Boolean =
        startedAtNanos < marker.endedAtNanos && endedAtNanos > marker.startedAtNanos

    private fun writeGestureFrameAttribution(
        outputDirectory: File,
        runId: String,
        markers: List<GestureMarker>,
        samples: List<RawFrameSample>
    ) {
        val markerArray = JSONArray()
        markers.forEach { marker ->
            markerArray.put(
                JSONObject()
                    .put("state", marker.state)
                    .put("startedAtNanos", marker.startedAtNanos)
                    .put("endedAtNanos", marker.endedAtNanos)
            )
        }
        val frameArray = JSONArray()
        samples.forEach { sample ->
            val attributedStates = JSONArray()
            markers
                .filter { marker -> sample.overlaps(marker) }
                .map { marker -> marker.state }
                .distinct()
                .forEach(attributedStates::put)
            frameArray.put(
                JSONObject()
                    .put("iteration", sample.iteration)
                    .put("phase", sample.phase)
                    .put("startedAtNanos", sample.startedAtNanos)
                    .put("endedAtNanos", sample.endedAtNanos)
                    .put("attributedStates", attributedStates)
            )
        }
        val attributedStates = JSONArray()
        markers
            .filter { marker -> samples.any { sample -> sample.overlaps(marker) } }
            .map { marker -> marker.state }
            .distinct()
            .sorted()
            .forEach(attributedStates::put)
        val report = JSONObject()
            .put("schemaVersion", 1)
            .put("runId", runId)
            .put("markers", markerArray)
            .put("frames", frameArray)
            .put("attributedStates", attributedStates)
        File(outputDirectory, "gesture-frame-attribution-$runId.json")
            .writeText(report.toString(2), Charsets.UTF_8)
    }

    private data class GestureMarker(
        val state: String,
        val startedAtNanos: Long,
        val endedAtNanos: Long
    )

    private data class RawFrameSample(
        val iteration: Int,
        val phase: String,
        val startedAtNanos: Long,
        val endedAtNanos: Long
    )
}
