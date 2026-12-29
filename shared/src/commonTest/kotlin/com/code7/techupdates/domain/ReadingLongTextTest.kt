package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals

/** Long articles must not exhaust the stack: Kotlin/Native's regex recurses on a repeated group. */
class ReadingLongTextTest {
    private val long = "word ".repeat(20_000)

    @Test
    fun resolveMarkdownUrls_longTextAfterAnOpeningBracket() {
        val md = "[$long"
        assertEquals(md, resolveMarkdownUrls(md, "https://example.com/"))
    }

    @Test
    fun resolveMarkdownUrls_longLabelWithAClosingLink() {
        assertEquals(
            "[$long](https://example.com/a)",
            resolveMarkdownUrls("[$long](/a)", "https://example.com/"),
        )
    }

    @Test
    fun resolveMarkdownUrls_longImageAndLinkParts() {
        val base = "https://example.com/"
        val address = "a".repeat(100_000)
        assertEquals(
            "![$long](https://example.com/i.png)",
            resolveMarkdownUrls("![$long](/i.png \"$long\")", base),
        )
        assertEquals("[a](https://example.com/$address)", resolveMarkdownUrls("[a](<$address> \"$long\")", base))
        for (md in listOf("![$long", "![a]($address", "[a]($address", "[a](/x \"$long")) {
            assertEquals(md, resolveMarkdownUrls(md, base))
        }
    }

    @Test
    fun markdownPlainText_longUnclosedSyntax() {
        for (start in listOf("[", "![", "[a](", "<", "<p ")) {
            markdownPlainText(start + long)
        }
    }
}
