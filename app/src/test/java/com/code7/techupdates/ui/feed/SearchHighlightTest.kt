package com.code7.techupdates.ui.feed

import androidx.compose.ui.text.AnnotatedString
import com.code7.techupdates.ui.theme.Contrast
import com.code7.techupdates.ui.theme.DarkColors
import com.code7.techupdates.ui.theme.LightColors
import com.code7.techupdates.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHighlightTest {
    private fun matches(
        title: String,
        query: String,
    ) = matchRanges(title, query).map(title::substring)

    @Test
    fun everyQueryWord_isMatched_ignoringCase() {
        assertEquals(listOf("Rust", "Linux"), matches("A Rust driver for Linux", "linux RUST"))
        assertEquals(listOf("Linux", "linux"), matches("Linux on linux", "linux"))
    }

    @Test
    fun words_matchOnlyFromAWordStart() {
        assertEquals(listOf("Kernel"), matches("Kernels, not microkernels", "kernel"))
        assertEquals(emptyList<String>(), matches("The train", "rain"))
    }

    @Test
    fun shortWords_matchOnlyWholeWords() {
        assertEquals(listOf("AI"), matches("AI in aircraft", "ai"))
        assertEquals(listOf("C"), matches("Claude writes C", "c"))
    }

    @Test
    fun algoliaSyntax_isNotHighlighted() {
        assertEquals(listOf("Linux", "kernel"), matches("Linux kernel and BSD", "\"linux kernel\" -bsd"))
    }

    @Test
    fun overlappingWords_becomeOneRange() {
        assertEquals(listOf("Linuxes"), matches("Linuxes", "lin linuxes linux"))
    }

    @Test
    fun noQuery_orNoMatch_leavesTheTitlePlain() {
        assertEquals(AnnotatedString("Linux"), highlightMatches("Linux", "  ", DarkColors))
        assertEquals(AnnotatedString("Linux"), highlightMatches("Linux", "rust", DarkColors))
    }

    @Test
    fun matches_getThePrimaryTintedBackground() {
        listOf(LightColors, DarkColors).forEach { colors ->
            val span = highlightMatches("The Linux Kernel", "linux", colors).spanStyles.single()
            assertEquals(4 to 9, span.start to span.end)
            assertEquals(colors.searchMatch, span.item.background)
        }
    }

    @Test
    fun highlightedTitles_areReadable() {
        listOf(LightColors, DarkColors).forEach {
            val ratio = contrast(it.onSurface, it.searchMatch)
            assertTrue("$ratio:1", ratio >= Contrast.MIN_TEXT)
        }
    }
}
