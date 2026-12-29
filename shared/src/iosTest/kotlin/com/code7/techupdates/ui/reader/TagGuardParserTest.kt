package com.code7.techupdates.ui.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.MarkdownParser
import kotlin.test.Test

/**
 * Runs the parser as the renderer does (`rememberMarkdownState`): GFM, on [Dispatchers.Default],
 * whose threads have small stacks. A failure here is a crash of the whole test process.
 */
class TagGuardParserTest {
    private val words = "word ".repeat(MANY)
    private val values = "a=\"b c\" ".repeat(MANY)

    private fun parse(markdown: String) =
        runBlocking {
            withContext(Dispatchers.Default) {
                MarkdownParser(GFMFlavourDescriptor(), cancellationToken = CancellationToken.NonCancellable)
                    .buildMarkdownTreeFromString(guardLongTags(markdown) as CharSequence)
            }
        }

    @Test
    fun aTagWithThousandsOfAttributesIsParsed() {
        listOf(
            "<a $words",
            "<a $words>",
            "<a ${words}trailing,",
            "<a $values",
            "<a ${"b=c ".repeat(MANY)}",
            "<a ${"b='c' ".repeat(MANY)}>",
            "<a\t${"b\t".repeat(MANY)}",
            "<a b=c\t1 $words",
            "<abbr $words",
            "<x-y $words",
            "   <a $words",
            "text\n<a $words",
            "text\r\n<a $words\r\n",
            "text\r<a $words",
            "<a ${"b\u00A0".repeat(MANY)}",
            "<a ${"b\u2003".repeat(MANY)}",
            "<a ${"b\u2028".repeat(MANY)}",
            "<a ${"b\u000C".repeat(MANY)}",
        ).forEach { parse(it) }
    }

    @Test
    fun aTagInsideAContainerIsParsed() {
        listOf("> ", "- ", "* ", "+ ", "1. ", "1) ", "> - ", "- [ ] ", "- [x] ", "- x\n\n  ", "- x\n  ")
            .forEach { parse("$it<a $words") }
    }

    @Test
    fun aTagOnALaterLineOfInlineCodeIsParsed() {
        parse("x `y\n<a $words`")
    }

    @Test
    fun threeBackticksThatOpenNoFenceDoNotHideATag() {
        listOf(
            "<!--\n```\n-->\n\n<a $words",
            "<div>\n```\n\n<a $words",
            "``` a`b\n<a $words",
            "~~~ a`b\n<a $words",
            "- ```\n\n<a $words",
            "> ```\n<a $words",
            "```\ncode\n```\n<a $words",
            "```\ncode\n  ````  \n<a $words",
        ).forEach { parse(it) }
    }

    @Test
    fun theOtherShapesOfALongTagAreParsed() {
        val letters = "a".repeat(LONG)
        listOf("<", "</", "<!--", "<?", "<!D ", "<![CDATA[", "< ", "<http://", "<a href=\"").forEach { open ->
            listOf("", ">").forEach { close ->
                listOf("$open$letters$close", "text $open$letters$close", "`$open$letters$close`").forEach { parse(it) }
                parse("```\n$open$letters$close\n```")
                parse("    $open$letters$close")
            }
        }
        listOf(
            "</a $words",
            "< $words",
            "# <a $words",
            "text <a $words",
            "`<a $words`",
            "    <a $words",
            "```\n<a $words\n```",
        ).forEach { parse(it) }
    }

    @Test
    fun longLinesTheGuardLeavesAloneAreParsed() {
        listOf("</", "</a ", "<!--", "<!-- ", "<?", "<!D ", "<![CDATA[", "< ", "<1 ", "<http://a ").forEach { open ->
            parse("$open$words")
            parse("$open$words>")
        }
        listOf("<div $words", "<p $words>", "<pre $words", "<script $words", "<span>$words", "<a href=\"$words\">")
            .forEach { parse(it) }
    }

    private companion object {
        const val MANY = 4_000
        const val LONG = 20_000
    }
}
