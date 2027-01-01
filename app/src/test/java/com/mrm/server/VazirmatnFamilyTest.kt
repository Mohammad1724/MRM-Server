package com.mrm.server

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The font family is assembled from ttf files that CI generates and git ignores, so
 * two documented promises were never checked: which weight comes from which file, and
 * what happens on a checkout where some of those files are missing. Both are now
 * cheap to check, because the rule accepts the resource lookup as a function.
 */
class VazirmatnFamilyTest {

    private fun everyFilePresent(): (String) -> Int {
        var next = 1
        return { next++ }
    }

    @Test
    fun allFourWeightsResolveIntoOneFamily() {
        val family = vazirmatnFamily(everyFilePresent())
        assertTrue("a complete font set must build a real family", family is FontListFontFamily)
        val fonts = (family as FontListFontFamily).fonts
        assertEquals("one face per weight", 4, fonts.size)
        assertEquals(
            "weights must climb in the order the type scale expects",
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold),
            fonts.map { it.weight }
        )
    }

    @Test
    fun eachWeightComesFromItsOwnGeneratedFile() {
        val requested = mutableListOf<String>()
        vazirmatnFamily { name ->
            requested += name
            requested.size
        }
        assertEquals(
            "renaming a generated ttf without updating this list would mix the faces",
            listOf("vazirmatn_regular", "vazirmatn_medium", "vazirmatn_semibold", "vazirmatn_bold"),
            requested
        )
    }

    @Test
    fun oneMissingWeightFallsBackToTheSystemFamilyAsAWhole() {
        val resolve = { name: String -> if (name == "vazirmatn_semibold") 0 else 7 }
        assertSame(
            "a partial family must not mix two faces, so it falls back entirely",
            FontFamily.SansSerif, vazirmatnFamily(resolve)
        )
    }

    @Test
    fun aCheckoutWithoutGeneratedFontsStillRenders() {
        assertSame(
            "a fresh checkout has no font resources at all and must not crash",
            FontFamily.SansSerif, vazirmatnFamily { 0 }
        )
    }
}
