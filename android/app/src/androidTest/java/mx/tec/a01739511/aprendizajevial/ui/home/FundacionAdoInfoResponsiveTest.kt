package mx.tec.a01739511.aprendizajevial.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.ui.theme.AprendizajeVialTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FundacionAdoInfoResponsiveTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun routesAndExternalLinkRemainVisibleAtAndAroundTheLocalHeightCutoff() {
        var viewport by mutableStateOf(Viewport(widthDp = 800, heightDp = 759))

        composeTestRule.setContent {
            AprendizajeVialTheme {
                Box(Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp)) {
                    FundacionAdoInfoPopup(
                        onDismiss = {},
                        modifier = Modifier.fillMaxSize(),
                        animationProfile = AnimationProfile.OFF
                    )
                }
            }
        }

        assertRoutesAndLinkVisible()
        composeTestRule.runOnIdle { viewport = Viewport(widthDp = 800, heightDp = 760) }
        assertRoutesAndLinkVisible()
    }

    private fun assertRoutesAndLinkVisible() {
        listOf(
            "DESARROLLO DE MUJERES",
            "CUIDADO DEL MEDIO AMBIENTE",
            "EDUCACIÓN VIAL Y PROTECCIÓN CIVIL",
            "VOLUNTARIADO CORPORATIVO",
            "CONOCE MÁS"
        ).forEach { text ->
            composeTestRule.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    private data class Viewport(val widthDp: Int, val heightDp: Int)
}
