package com.code7.techupdates.data.remote

import com.code7.techupdates.data.ReaderPageFakes.menu
import com.code7.techupdates.data.ReaderPageFakes.text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageCopyTest {
    private val paragraph = text(sentences = 2)

    @Test
    fun startsWithMenus_fromTenLinksBeforeTheFirstParagraph() {
        assertFalse(PageCopy.startsWithMenus("${menu(9)}\n\n$paragraph"))
        assertTrue(PageCopy.startsWithMenus("${menu(10)}\n\n$paragraph"))
    }

    @Test
    fun startsWithMenus_ignoresLinksAfterAndInTheFirstParagraph() {
        assertFalse(PageCopy.startsWithMenus("$paragraph\n\n${menu(30)}"))
        assertFalse(PageCopy.startsWithMenus("$paragraph ${menu(30).replace('\n', ' ')}"))
    }

    @Test
    fun startsWithMenus_doesNotCountPictures() {
        val pictures = (1..20).joinToString("\n") { "![Image $it](https://example.com/$it.png)" }
        assertFalse(PageCopy.startsWithMenus("$pictures\n\n$paragraph"))
    }

    @Test
    fun startsWithMenus_countsLinkedPicturesAndAddressesWithParentheses() {
        val logos = (1..10).joinToString(" ") { "[![Logo](https://example.com/l.png)](https://example.com/a_(b)_$it)" }
        assertTrue(PageCopy.startsWithMenus(logos))
    }

    @Test
    fun startsWithMenus_aLineOfLongLinkTextsIsNoParagraph() {
        val teasers = (1..10).joinToString(" ") { "[A long headline of another story number $it](https://e.com/$it)" }
        assertTrue(PageCopy.startsWithMenus(teasers))
    }

    @Test
    fun wordCount_countsLinkTextsButNoAddressesPicturesOrBullets() {
        val markdown = "*   [Two words](https://example.com/a b) | ![Not these](x.png) and [1] more"
        assertEquals(5, PageCopy.wordCount(markdown))
    }
}
