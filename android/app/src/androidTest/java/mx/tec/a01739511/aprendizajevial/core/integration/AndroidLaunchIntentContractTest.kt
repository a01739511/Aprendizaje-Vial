package mx.tec.a01739511.aprendizajevial.core.integration

import android.content.Intent
import android.net.Uri
import mx.tec.a01739511.aprendizajevial.core.runtime.ActivityLaunchIntentPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidLaunchIntentContractTest {
    @Test
    fun variantWithoutDiagnosticExtrasDropsAppExtrasAndPreservesPlatformIntentFields() {
        val action = "mx.tec.a01739511.aprendizajevial.ACTION_OPEN"
        val data = Uri.parse("aprendizajevial://home")
        val intent = Intent(action)
            .setData(data)
            .putExtra("diagnostic_map", true)
            .putExtra("intro_validation", true)

        ActivityLaunchIntentPolicy.sanitizeForBuild(intent, allowAppExtras = false)

        assertFalse(intent.hasExtra("diagnostic_map"))
        assertFalse(intent.hasExtra("intro_validation"))
        assertEquals(action, intent.action)
        assertEquals(data, intent.data)
    }

    @Test
    fun developmentVariantRetainsAppExtrasForAndroidDiagnostics() {
        val intent = Intent("mx.tec.a01739511.aprendizajevial.ACTION_DEBUG")
            .putExtra("diagnostic_map", true)
            .putExtra("diagnostic_output_directory", "/tmp/android-diagnostics")

        ActivityLaunchIntentPolicy.sanitizeForBuild(intent, allowAppExtras = true)

        assertTrue(intent.getBooleanExtra("diagnostic_map", false))
        assertEquals(
            "/tmp/android-diagnostics",
            intent.getStringExtra("diagnostic_output_directory")
        )
    }

    @Test
    fun benchmarkVariantCanRetainDiagnosticsEvenWhenNotDebuggable() {
        val intent = Intent("mx.tec.a01739511.aprendizajevial.ACTION_BENCHMARK")
            .putExtra("diagnostic_map", true)

        ActivityLaunchIntentPolicy.sanitizeForBuild(
            intent = intent,
            allowAppExtras = true
        )

        assertTrue(intent.getBooleanExtra("diagnostic_map", false))
    }
}
