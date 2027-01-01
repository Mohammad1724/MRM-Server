package com.mrm.server

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mrm.server.ui.designsystem.MrmListRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase H: the RTL rules the app already documents, measured on a device.
 *
 * The app is Persian-only and mirrors its whole layout, but a broken mirror is easy
 * to miss because it still *looks* Persian. Two rules are pinned here:
 *  - the field label must sit at the start of the field, which is the right in RTL, and
 *  - a list row's trailing slot must land at the trailing edge, which is the left in RTL.
 *
 * Every check comes with an LTR twin. The twin is the point: without it, "the label is
 * on the right" proves nothing, because a test that cannot fail is worse than no test.
 */
@RunWith(AndroidJUnit4::class)
class RtlLayoutTest {

    @get:Rule
    val compose = createComposeRule()

    private fun centerX(matcher: SemanticsNodeInteraction): Float =
        matcher.fetchSemanticsNode().boundsInRoot.center.x

    private fun labelCenterX(label: String): Float =
        centerX(compose.onNodeWithText(label, useUnmergedTree = true))

    private fun fieldCenterX(): Float = centerX(compose.onNode(hasSetTextAction()))

    private fun rowCenterX(): Float =
        centerX(compose.onNodeWithContentDescription("عنوان، زیرنویس"))

    private fun trailingCenterX(): Float =
        centerX(compose.onNodeWithText("پایان", useUnmergedTree = true))

    private fun renderRow(direction: LayoutDirection) {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MrmListRow(
                    icon = Icons.Filled.Home,
                    title = "عنوان",
                    subtitle = "زیرنویس",
                    onClick = {},
                    trailing = { Text("پایان") }
                )
            }
        }
    }

    @Test
    fun labelSitsOnTheRightInAnRtlForm() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Field(label = "نام سرور", value = "", onChange = {})
            }
        }
        assertTrue(
            "an RTL label must be right of the field centre, label=${labelCenterX("نام سرور")} "
                + "field=${fieldCenterX()}",
            labelCenterX("نام سرور") > fieldCenterX()
        )
    }

    @Test
    fun labelSitsOnTheLeftInAnLtrForm() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Field(label = "نام سرور", value = "", onChange = {})
            }
        }
        assertTrue(
            "the same field in LTR must put the label on the left, label=${labelCenterX("نام سرور")} "
                + "field=${fieldCenterX()}",
            labelCenterX("نام سرور") < fieldCenterX()
        )
    }

    @Test
    fun listRowTrailingSlotLandsAtTheLeftEdgeInRtl() {
        renderRow(LayoutDirection.Rtl)
        assertTrue(
            "in RTL the trailing slot must sit left of the row centre, "
                + "trailing=${trailingCenterX()} row=${rowCenterX()}",
            trailingCenterX() < rowCenterX()
        )
    }

    @Test
    fun listRowTrailingSlotLandsAtTheRightEdgeInLtr() {
        renderRow(LayoutDirection.Ltr)
        assertTrue(
            "in LTR the trailing slot must sit right of the row centre, "
                + "trailing=${trailingCenterX()} row=${rowCenterX()}",
            trailingCenterX() > rowCenterX()
        )
    }
}
