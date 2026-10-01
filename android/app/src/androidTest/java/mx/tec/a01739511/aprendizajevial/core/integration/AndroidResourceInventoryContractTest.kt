package mx.tec.a01739511.aprendizajevial.core.integration

import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidResourceInventoryContractTest {
    @Test
    fun confirmedUnusedLintResourcesAreAbsentFromTheInstalledResourceTable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val unusedResources = listOf(
            "drawable/ado_icon_music_off",
            "drawable/ado_logo",
            "drawable/bg_team",
            "drawable/fundacion_ado_logo",
            "drawable/fundacion_ado_logo_header",
            "drawable/fundacion_ado_symbol_header",
            "drawable/fundacion_ado_wordmark_header",
            "drawable/ic_launcher_foreground_empty",
            "drawable/ic_launcher_full",
            "drawable/icon_settings",
            "drawable/podium_frame",
            "drawable/podium_character_j1",
            "drawable/podium_character_j2",
            "drawable/podium_character_j3",
            "drawable/podium_character_j4",
            "drawable/podium_base_1",
            "drawable/podium_base_2",
            "drawable/podium_base_3",
            "drawable/podium_base_4",
            "drawable/podium_team_base_1",
            "drawable/podium_team_base_2",
            "drawable/podium_frame_team",
            "color/purple_200",
            "color/purple_500",
            "color/purple_700",
            "color/teal_200",
            "color/teal_700",
            "color/black",
            "color/white",
            "color/launcher_background",
            "mipmap/ic_launcher",
            "mipmap/ic_launcher_round"
        )

        val packagedResources = unusedResources.filter { resource ->
            val (type, name) = resource.split('/')
            context.resources.getIdentifier(name, type, context.packageName) != 0
        }

        assertTrue(
            "Confirmed unused Android resources remain packaged: $packagedResources",
            packagedResources.isEmpty()
        )
    }

    @Test
    fun installedLauncherStillUsesTheConfiguredCircleSafeIcon() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val applicationInfo = context.applicationInfo

        assertEquals(R.mipmap.ic_launcher_circle_safe, applicationInfo.icon)
        assertNotNull(context.packageManager.getApplicationIcon(applicationInfo))
    }
}
