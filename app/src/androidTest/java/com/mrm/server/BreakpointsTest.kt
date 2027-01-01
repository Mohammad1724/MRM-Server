package com.mrm.server

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mrm.server.ui.designsystem.MrmBreakpoints
import com.mrm.server.ui.designsystem.mrmContentWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase H: the reading-width cap, measured instead of assumed.
 *
 * Phase E decided that the content column stops growing at
 * [MrmBreakpoints.MaxContentWidth], so a tablet does not stretch rows of Persian text
 * and 48dp controls across the whole screen. That decision lives in one modifier that
 * the app shell applies; this test measures that same modifier inside a tablet-wide
 * and a phone-wide parent, so the rule is verified on any device instead of depending
 * on a tablet AVD existing in CI.
 *
 * Widths are read in dp (pixels divided by density) because the rule is expressed in
 * dp and must hold at any density.
 */
@RunWith(AndroidJUnit4::class)
class BreakpointsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun widthDp(tag: String): Float =
        compose.onNodeWithTag(tag).fetchSemanticsNode().size.width / compose.density.density

    @Test
    fun contentWidthStopsAtTheCapOnATabletWideWindow() {
        compose.setContent {
            Box(Modifier.requiredWidth(1000.dp)) {
                Box(
                    Modifier.mrmContentWidth().height(24.dp)
                        .background(Color.DarkGray).testTag("content")
                ) { Text("ردیف محتوا") }
            }
        }
        val measured = widthDp("content")
        assertTrue(
            "a 1000dp window must not stretch the column past the cap, was ${measured}dp",
            measured <= MrmBreakpoints.MaxContentWidth.value + 0.5f
        )
    }

    @Test
    fun contentWidthFillsAPhoneWindow() {
        compose.setContent {
            Box(Modifier.requiredWidth(360.dp)) {
                Box(Modifier.mrmContentWidth().height(24.dp).testTag("content")) {
                    Text("ردیف محتوا")
                }
            }
        }
        val measured = widthDp("content")
        assertTrue("a phone window must be filled, was ${measured}dp", measured >= 359f)
        assertTrue("and must not exceed it, was ${measured}dp", measured <= 361f)
    }

    /** The thresholds are a product decision; pin them so a silent edit fails here. */
    @Test
    fun breakpointThresholdsAreUnchanged() {
        assertEquals(599, MrmBreakpoints.CompactMaxDp)
        assertEquals(839, MrmBreakpoints.MediumMaxDp)
        assertEquals(720f, MrmBreakpoints.MaxContentWidth.value)
    }
}
