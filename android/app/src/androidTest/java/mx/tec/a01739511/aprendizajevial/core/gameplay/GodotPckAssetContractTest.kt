package mx.tec.a01739511.aprendizajevial.core.gameplay

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GodotPckAssetContractTest {
    @Test
    fun androidPackageContainsThePackAtThePathUsedByTheGodotBridge() {
        val assetPath = GodotAndroidEngineBridge.MAIN_PACK_PATH.removePrefix("res://")
        assertEquals("godot/la-ciudad-paciente.pck", assetPath)

        val bytes = InstrumentationRegistry.getInstrumentation()
            .targetContext.assets
            .open(assetPath)
            .use { it.readBytes() }

        assertTrue(bytes.isNotEmpty())
        assertArrayEquals(
            byteArrayOf('G'.code.toByte(), 'D'.code.toByte(), 'P'.code.toByte(), 'C'.code.toByte()),
            bytes.copyOfRange(0, 4)
        )
    }
}
