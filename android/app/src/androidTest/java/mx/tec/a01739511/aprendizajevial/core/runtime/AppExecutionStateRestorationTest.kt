package mx.tec.a01739511.aprendizajevial.core.runtime

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppExecutionStateRestorationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newExecutionNamespaceStartsWithFreshSaveableState() {
        val restorationTester = StateRestorationTester(composeTestRule)
        var executionNamespace = "execution-1"

        restorationTester.setContent {
            AppExecutionStateBoundary(executionNamespace) {
                val holder = rememberSaveableStateHolder()
                holder.SaveableStateProvider("HOME") {
                    SaveableProbe()
                }
            }
        }

        composeTestRule.onNodeWithTag("set-saveable-value").performClick()
        composeTestRule.onNodeWithText("saved").assertIsDisplayed()

        executionNamespace = "execution-2"
        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("fresh").assertIsDisplayed()
    }

    @Test
    fun sameExecutionNamespaceRestoresSaveableStateAfterRecreation() {
        val restorationTester = StateRestorationTester(composeTestRule)
        val executionNamespace = "execution-1"

        restorationTester.setContent {
            AppExecutionStateBoundary(executionNamespace) {
                val holder = rememberSaveableStateHolder()
                holder.SaveableStateProvider("HOME") {
                    SaveableProbe()
                }
            }
        }

        composeTestRule.onNodeWithTag("set-saveable-value").performClick()
        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("saved").assertIsDisplayed()
    }

    @androidx.compose.runtime.Composable
    private fun SaveableProbe() {
        var value by rememberSaveable { mutableStateOf("fresh") }
        Column {
            Text(value)
            Button(
                modifier = Modifier.testTag("set-saveable-value"),
                onClick = { value = "saved" }
            ) {
                Text("set")
            }
        }
    }
}
