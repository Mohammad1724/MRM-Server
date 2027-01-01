package com.mrm.server

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase H: the RTL rules the app already documents, now measured on a device.
 *
 * The app is Persian-only and mirrors the whole form, but two rules are easy to
 * break without noticing, because a broken one still *looks* Persian:
 *  - the field label must sit on the right in an RTL form, and
 *  - Latin values (host, port, secret) must keep an LTR paragraph even inside it.
 *
 * The LTR control in the first test matters: without it, "the label is on the
 * right" would prove nothing, because the label is on the left by default and a
 * test that cannot fail is worse than no test.
 */
@RunWith(AndroidJUnit4::class)
class RtlLayoutTest {

    @get:Rule
    val compose = createComposeRule()

    private fun labelCenterX(label: String): Float =
        compose.onNodeWithText(label, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center.x

    private fun fieldCenterX(): Float =
        compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.center.x

    private fun textLayoutDirection(): LayoutDirection {
        var result: TextLayoutResult? = null
        compose.onNode(hasSetTextAction())
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                val results = mutableListOf<TextLayoutResult>()
                action(results)
                result = results.firstOrNull()
            }
        return requireNotNull(result) { "the field reported no text layout" }
            .layoutInput.layoutDirection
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
    fun latinValuesKeepTheirParagraphDirectionInsideAnRtlForm() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Field(label = "میزبان", value = "example.com", ltr = true, onChange = {})
            }
        }
        assertEquals(
            "a Latin value must keep an LTR paragraph even in the RTL form",
            LayoutDirection.Ltr, textLayoutDirection()
        )
    }

    @Test
    fun persianFieldsDoNotForceLtrInsideTheRtlForm() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Field(label = "میزبان", value = "سرور من", ltr = false, onChange = {})
            }
        }
        assertEquals(
            "only Latin fields may set an LTR paragraph; a Persian one keeps the form direction",
            LayoutDirection.Rtl, textLayoutDirection()
        )
    }
}
