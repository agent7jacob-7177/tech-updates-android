package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommentReportTest {
    private val draft = ReportDraft("100", 42L, "pg", "Hello & welcome")

    @Test
    fun hnUrl_isTheCommentItem() {
        assertEquals("https://news.ycombinator.com/item?id=42", draft.hnUrl)
    }

    @Test
    fun mailto_hasSubjectAndBodyWithIdsAuthorLinkAndExcerpt() {
        val subject = "subject=Report%20comment%2042"
        val body =
            "body=Story%20id%3A%20100%0AComment%20id%3A%2042%0AAuthor%3A%20pg%0A" +
                "https%3A%2F%2Fnews.ycombinator.com%2Fitem%3Fid%3D42%0A%0AHello%20%26%20welcome"
        assertEquals("mailto:support@agent7jacob.com?$subject&$body", draft.mailto)
    }

    @Test
    fun mailto_neverUsesPlusForSpaces_andEncodesAPlusSign() {
        val mail = draft.copy(excerpt = "1+1 is 2").mailto
        assertTrue("+" !in mail.substringAfter("?"))
        assertTrue("1%2B1%20is%202" in mail)
    }

    @Test
    fun mailto_withoutAuthor_saysUnknown() {
        assertTrue("Author%3A%20%28unknown%29" in draft.copy(author = null).mailto)
    }

    @Test
    fun excerpt_isPlainTextOfTheFirst200Characters() {
        assertEquals("Hello world\n\nSecond", CommentReport.excerptOf("Hello <i>world</i><p>Second"))
        val long = "a".repeat(500)
        assertEquals(200, CommentReport.excerptOf(long).length)
        assertEquals("", CommentReport.excerptOf(null))
    }

    @Test
    fun excerpt_doesNotSplitASurrogatePair() {
        val html = "a".repeat(199) + "😀" + "tail"
        assertEquals("a".repeat(199), CommentReport.excerptOf(html))
    }

    @Test
    fun safeMailto_acceptsOnlyTheSupportAddress() {
        assertNotNull(safeMailto(draft.mailto))
        // The exact link of Settings > Contact us (task 2349).
        assertEquals("mailto:support@agent7jacob.com", safeMailto("mailto:support@agent7jacob.com"))
        assertNull(safeMailto("mailto:someone@else.com?subject=x"))
        assertNull(safeMailto("mailto:support@agent7jacob.com.evil.com?x"))
        assertNull(safeMailto("https://example.com"))
        assertNull(safeMailto(null))
    }
}
