package com.mrm.server

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase F: the first on-device UI tests in this project.
 *
 * They cover the one regression class the 210 unit tests cannot see: what a
 * control actually measures and does once the window density or the system font
 * scale changes. Phase E moved every button from a fixed height to
 * `heightIn(min = 48.dp)`, so both halves of that promise are pinned here — the
 * 48dp touch target stays, and the button grows instead of clipping at 2x.
 *
 * Run on a device or emulator:
 *   ./gradlew :app:connectedDebugAndroidTest
 * CI only compiles these (`assembleDebugAndroidTest`); this project has no
 * emulator job, and an unexecuted test is never reported as passed.
 */
@RunWith(AndroidJUnit4::class)
class SharedControlTest {

    @get:Rule
    val compose = createComposeRule()

    private fun heightDp(text: String): Float =
        compose.onNodeWithText(text).fetchSemanticsNode().size.height / compose.density.density

    @Test
    fun outlinedButtonKeepsItsTouchTargetAndClick() {
        var clicks = 0
        compose.setContent {
            OutlinedButton(onClick = { clicks++ }) { Text("ذخیره") }
        }
        compose.onNodeWithText("ذخیره").assertIsDisplayed().assertHasClickAction()
        assertTrue("48dp touch target, was ${heightDp("ذخیره")}dp", heightDp("ذخیره") >= 47.5f)
        compose.onNodeWithText("ذخیره").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun buttonGrowsInsteadOfClippingAtLargeFontScale() {
        val fontScale = mutableFloatStateOf(1f)
        compose.setContent {
            // A phone in portrait, then the same phone with the system font at 2x.
            CompositionLocalProvider(LocalDensity provides Density(density = 2.75f, fontScale = fontScale.value)) {
                OutlinedButton(onClick = {}) { Text("پشتیبان‌گیری کامل") }
            }
        }
        val atDefaultScale = heightDp("پشتیبان‌گیری کامل")
        fontScale.value = 2f
        compose.waitForIdle()
        val atDoubleScale = heightDp("پشتیبان‌گیری کامل")
        assertTrue(
            "a fixed height would clip the label: ${atDefaultScale}dp -> ${atDoubleScale}dp",
            atDoubleScale > atDefaultScale
        )
    }

    @Test
    fun fieldShowsItsLabelAndValue() {
        compose.setContent {
            Column(Modifier) {
                Field(label = "میزبان", value = "example.com", ltr = true, onChange = {})
            }
        }
        compose.onNodeWithText("میزبان").assertIsDisplayed()
        compose.onNodeWithText("example.com").assertIsDisplayed()
    }

    @Test
    fun fingerSizedDockItemsKeepTheirMinimum() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 3f, fontScale = 1f)) {
                OutlinedButton(onClick = {}, modifier = Modifier) { Text("حذف") }
            }
        }
        val measured = compose.onNodeWithText("حذف").fetchSemanticsNode().size.height / 3f
        assertTrue("48dp minimum survives density scaling, was ${measured}dp", measured >= 47.5f)
    }
}
