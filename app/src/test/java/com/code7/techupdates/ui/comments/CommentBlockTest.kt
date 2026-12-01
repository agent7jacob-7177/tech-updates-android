package com.code7.techupdates.ui.comments

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import com.code7.techupdates.domain.parseHnHtml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentBlockTest {
    /** Each block as its kind and text. */
    private fun blocks(html: String) =
        commentBlocks(html).map {
            when (it) {
                is CommentBlock.Paragraph -> "text" to it.text.text
                is CommentBlock.Quote -> "quote" to it.text.text
                is CommentBlock.Code -> "code" to it.text
            }
        }

    @Test
    fun quoteLine_startsWithTheMark() {
        listOf("&gt; quoted", "&gt;quoted", "> quoted", "  &gt;&gt; nested", "<i>&gt; italic</i>").forEach {
            assertTrue(it, isQuoteLine(it))
        }
        listOf("a &gt; b", "-&gt; arrow", "<i>plain</i>", "&lt; less", "").forEach {
            assertFalse(it, isQuoteLine(it))
        }
    }

    @Test
    fun quotes_areSplitFromTheAnswer() {
        assertEquals(
            listOf("quote" to "> Is it?", "text" to "It is."),
            blocks("&gt; Is it?<p>It is."),
        )
        assertEquals(
            listOf("text" to "First", "quote" to "> one\n> two", "text" to "Last line"),
            blocks("First\n&gt; one\n&gt; two\nLast\nline"),
        )
        assertEquals(
            listOf("quote" to "> one", "text" to "Last\nline"),
            blocks("&gt; one<br>Last<br/>line"),
        )
    }

    @Test
    fun paragraphs_areSplit_andEmptyOnesDropped() {
        assertEquals(listOf("text" to "One two", "text" to "Three"), blocks("One\ntwo<p></p><p> </p><p>Three</p>"))
        assertEquals(emptyList<Pair<String, String>>(), blocks(" <p></p>"))
    }

    @Test
    fun code_keepsItsWhitespace_andItsMarksAreNotQuotes() {
        assertEquals(
            listOf("text" to "Run:", "code" to "  if a < b:\n\n    go()\n> out", "text" to "Done"),
            blocks("Run:<p><pre><code>  if a &lt; b:\n\n\tgo()\n&gt; out\n</code></pre>\n<p>Done"),
        )
    }

    @Test
    fun richText_stylesLinksAndPadsInlineCode() {
        val links = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
        val code = SpanStyle(fontFamily = FontFamily.Monospace)
        val html =
            "<i>a</i> <code>b</code><code>c</code> " +
                "<a href=\"https://example.com/x\">d <code>e</code></a> <i>f</i>"
        val text = parseHnHtml(html).toAnnotatedString(links, code)

        fun String.marked() = replace('\u00A0', '_')
        assertEquals("a _b__c_ d _e_ f", text.text.marked())
        assertEquals(
            listOf("_b_", "_c_", "_e_"),
            text.spanStyles.filter { it.item == code }.map { text.text.substring(it.start, it.end).marked() },
        )
        assertEquals(
            listOf("a", "f"),
            text.spanStyles
                .filter { it.item.fontStyle == FontStyle.Italic }
                .map { text.text.substring(it.start, it.end) },
        )
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals("d _e_", text.text.substring(link.start, link.end).marked())
        assertEquals(LinkAnnotation.Url("https://example.com/x", links), link.item)
    }
}
