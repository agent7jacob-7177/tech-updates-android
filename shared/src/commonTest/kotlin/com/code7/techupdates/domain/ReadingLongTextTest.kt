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
        for (md in listOf("![$long", "![a]($address", "[a]($address", "[a](/x \"$long\"")) {
            assertEquals(md, resolveMarkdownUrls(md, base))
        }
    }

    @Test
    fun markdownPlainText_longUnclosedSyntax() {
        for (start in listOf("[", "![", "[a](", "<", "<p ")) {
            markdownPlainText(start + long)
        }
    }

    /**
     * Bare `<` followed by ~20,000 characters without `>` causes the JetBrains markdown parser to
     * SIGSEGV. The parser guard escapes such characters so the parser never sees them.
     */
    @Test
    fun parserGuard_escapesBareAngleBrackets() {
        val md = "text <" + "a".repeat(5_000)
        val sanitized = parserGuard(md)
        // The bare `<` is escaped to `&lt;`; the long run of `a` without `>` is preserved.
        assertEquals("text &lt;" + "a".repeat(5_000), sanitized)
    }

    @Test
    fun parserGuard_preservesValidHtmlTags() {
        val md = "text <b>bold</b> and <i>italic</i>"
        assertEquals(md, parserGuard(md))
    }

    @Test
    fun parserGuard_preservesValidHtmlTagsWithLongContent() {
        val md = "<p>" + "a".repeat(5_000) + "</p>"
        assertEquals(md, parserGuard(md))
    }

    @Test
    fun parserGuard_preservesHtmlEntities() {
        val md = "text &lt;entity&gt;"
        assertEquals(md, parserGuard(md))
    }

    @Test
    fun parserGuard_preservesMarkdownLinkAndImage() {
        val md = "[label](http://example.com)"
        assertEquals(md, parserGuard(md))
    }

    @Test
    fun parserGuard_escapesUnclosedTag() {
        val md = "<unclosed" + "a".repeat(5_000)
        assertEquals("&lt;unclosed" + "a".repeat(5_000), parserGuard(md))
    }

    @Test
    fun parserGuard_escapesAngleBracketInCode() {
        val md = "`<a>` normal"
        assertEquals("`<a>` normal", parserGuard(md))
    }

    @Test
    fun parserGuard_noChangeForNormalArticle() {
        val md = "# Hello\n\nNormal text with <b>tags</b> and [links](http://example.com).\n\n- item\n- `code`"
        assertEquals(md, parserGuard(md))
    }

    @Test
    fun parserGuard_noChangeForFixtureArticles() {
        val article = """Title: Credit card skimming scripts using WebRTC

URL Source: https://www.infohawk.com/news/2026-11-27-black-friday-webrtc-skimmer

Published Time: 2026-11-27T10:00:00Z

Markdown Content:
# Credit card skimming scripts using WebRTC

Researchers found [skimmers](/research/skimmers) on popular shopping sites.

![diagram](images/flow.png)

They exfiltrate data over WebRTC data channels."""
        assertEquals(article, parserGuard(article))
        val empty = """Title: Empty page

URL Source: https://example.com/

Markdown Content:"""
        assertEquals(empty, parserGuard(empty))
    }
}
