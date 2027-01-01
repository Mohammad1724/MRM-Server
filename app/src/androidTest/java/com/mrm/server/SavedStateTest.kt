package com.mrm.server

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mrm.server.operation.ProcessStateRegistry
import com.mrm.server.operation.rememberProcessState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase H: what happens to screen state when the Activity is rebuilt.
 *
 * The app has three different memory lifetimes and, until now, none of them was
 * executed on a device:
 *  - `remember`        — dies with the composition (a rotation must not lose work);
 *  - `rememberSaveable`— survives via the saved instance state (wizard step, «!» note);
 *  - `rememberProcessState` — process scope, shared with an operation that is still
 *    running on the server (Phase 2/2.2).
 *
 * `StateRestorationTester.emulateSavedInstanceStateRestore()` disposes and recreates
 * the composition exactly like a configuration change, so these tests assert the
 * durable lifetimes *and* prove, with a plain `remember` control, that the recreation
 * really happened — a test that only shows «the value is still there» proves nothing.
 *
 * Run on a device or emulator:
 *   ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class SavedStateTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun clearProcessState() {
        // Process scope outlives a single test, so start every test empty.
        ProcessStateRegistry.clearAll()
    }

    /**
     * 1.4.47 / Phase 2: the operation host and the per-server screen state live in
     * the process, not in the composition, so a rebuilt Activity keeps them.
     */
    @Test
    fun processStateOutlivesActivityRecreationButRememberDoesNot() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            val durable = rememberProcessState("saved-state-test:durable") { 0 }
            val ephemeral = remember { mutableStateOf(0) }
            Column(Modifier) {
                Text("durable=${durable.value}", Modifier.testTag("durable"))
                Text("ephemeral=${ephemeral.value}", Modifier.testTag("ephemeral"))
                Button(
                    onClick = {
                        durable.value += 1
                        ephemeral.value += 1
                    },
                    modifier = Modifier.testTag("bump")
                ) { Text("bump") }
            }
        }
        compose.onNodeWithTag("bump").performClick()
        compose.onNodeWithTag("bump").performClick()
        compose.onNodeWithTag("durable").assertTextEquals("durable=2")
        compose.onNodeWithTag("ephemeral").assertTextEquals("ephemeral=2")

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("durable").assertTextEquals("durable=2")
        // Control: a plain `remember` is gone, so the composition really was rebuilt.
        compose.onNodeWithTag("ephemeral").assertTextEquals("ephemeral=0")
    }

    /**
     * The wizard's documented rule: polling does not resume after process death, so a
     * restored step lands on CONFIRM instead of a dead INSTALLING spinner.
     */
    @Test
    fun wizardStepRestoresIntoConfirmNotInstalling() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            val step = rememberWizardStep("saved-state-test:wizard")
            Column(Modifier) {
                Text(step.value.name, Modifier.testTag("step"))
                Button(
                    onClick = { step.value = WizardStep.INSTALLING },
                    modifier = Modifier.testTag("install")
                ) { Text("install") }
            }
        }
        compose.onNodeWithTag("step").assertTextEquals("PRECHECK")
        compose.onNodeWithTag("install").performClick()
        compose.onNodeWithTag("step").assertTextEquals("INSTALLING")

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("step").assertTextEquals("CONFIRM")
    }

    /** The «!» help note is `rememberSaveable`; it must stay open across a rebuild. */
    @Test
    fun infoNoteStaysOpenAcrossRecreation() {
        val tester = StateRestorationTester(compose)
        val title = "عنوان تست"
        val note = "توضیح بلند تست"
        tester.setContent {
            UpdateUnifiedRow(
                title = title,
                subtitle = "زیرنویس تست",
                icon = Icons.Default.Info,
                info = note
            ) {}
        }
        val label = InstrumentationRegistry.getInstrumentation().targetContext
            .getString(R.string.common_info_badge_label, title)
        // The «!» badge carries its label as the click action's label, not as a
        // content description; that is how it is exposed today, so the test reads it
        // the same way instead of pretending otherwise.
        val badge = compose.onNode(
            SemanticsMatcher("badge with click label \"$label\"") { node ->
                node.config.getOrNull(SemanticsActions.OnClick)?.label == label
            }
        )
        compose.onNodeWithText(note).assertDoesNotExist()
        badge.performClick()
        compose.onNodeWithText(note).assertIsDisplayed()

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(note).assertIsDisplayed()
    }
}
