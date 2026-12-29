package com.code7.techupdates.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals

class TagGuardTest {
    private val words = "word ".repeat(100)

    private fun assertUnchanged(markdown: String) = assertEquals(markdown, guardLongTags(markdown))

    @Test
    fun ordinaryTextAndCodeStayAsTheyAre() {
        listOf(
            "",
            "a < b and x<y",
            "<b>bold</b> $words",
            "<https://example.com> $words",
            "<!-- a comment $words -->",
            "Inline `i < n` code.",
            "```\nfor (i=0;i<n;i++)\n${"x = 1;\n".repeat(4_000)}```",
            "```html\n<a $words\n```",
            "~~~\n<a $words\n~~~",
            "<span>$words</span>",
            "<div $words",
            "<a href=\"https://example.com/a b\" title='$words'>link</a>",
        ).forEach(::assertUnchanged)
    }

    @Test
    fun onlyAZeroWidthSpaceIsAddedBeforeATagThatWouldCrash() {
        assertEquals("text\n> \u200B<a $words\nmore", guardLongTags("text\n> <a $words\nmore"))
    }

    @Test
    fun theLimitIsThirtyTwoAttributes() {
        assertUnchanged("<a${" b".repeat(31)}>")
        assertEquals("\u200B<a${" b".repeat(32)}>", guardLongTags("<a${" b".repeat(32)}>"))
    }
}
