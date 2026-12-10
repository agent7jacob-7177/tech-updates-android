package com.code7.techupdates.ui.comments

import com.code7.techupdates.domain.RichText
import com.code7.techupdates.domain.parseHnHtml

/** Part of a comment, each drawn differently. */
internal sealed interface CommentBlock {
    data class Paragraph(
        val text: RichText,
    ) : CommentBlock

    /** Consecutive lines that start with ">". */
    data class Quote(
        val text: RichText,
    ) : CommentBlock

    /** A `<pre>` block with its line breaks and indentation. */
    data class Code(
        val text: String,
    ) : CommentBlock
}

private object Html {
    const val QUOTE_MARK = ">"
    const val LINE_BREAK = "<br>"
    const val TAB_SPACES = "    "
}

private val PreBlock =
    Regex("<pre(?:\\s[^>]*)?>.*?</pre>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val ParagraphTag = Regex("</?(?:p|div)(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE)
private val LineBreak = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

/** Splits the HTML of an HN comment into paragraphs, quotes and code blocks. */
internal fun commentBlocks(html: String): List<CommentBlock> =
    buildList {
        var start = 0
        PreBlock.findAll(html).forEach {
            addParagraphs(html.substring(start, it.range.first))
            addCode(it.value)
            start = it.range.last + 1
        }
        addParagraphs(html.substring(start))
    }

private fun MutableList<CommentBlock>.addCode(html: String) {
    val text = parseHnHtml(html).text.trim('\n')
    if (text.isNotBlank()) add(CommentBlock.Code(text.replace("\t", Html.TAB_SPACES)))
}

private fun MutableList<CommentBlock>.addParagraphs(html: String) {
    html.split(ParagraphTag).forEach { paragraph ->
        // A line break stays at the end of its line; a plain newline is a space, unless a quote starts or ends there.
        val lines = paragraph.replace(LineBreak, "${Html.LINE_BREAK}\n").split('\n').filter { it.isNotBlank() }
        val run = mutableListOf<String>()
        var quoted = false
        lines.forEach { line ->
            val isQuote = isQuoteLine(line)
            if (isQuote != quoted) {
                addRun(run, quoted)
                run.clear()
                quoted = isQuote
            }
            run += line
        }
        addRun(run, quoted)
    }
}

private fun MutableList<CommentBlock>.addRun(
    lines: List<String>,
    quoted: Boolean,
) {
    val html =
        if (quoted) {
            lines.joinToString(Html.LINE_BREAK) { it.removeSuffix(Html.LINE_BREAK) }
        } else {
            lines.joinToString("\n")
        }
    val text = parseHnHtml(html)
    if (text.text.isNotEmpty()) add(if (quoted) CommentBlock.Quote(text) else CommentBlock.Paragraph(text))
}

/** Whether a [line] of comment HTML quotes someone: its text starts with ">". */
internal fun isQuoteLine(line: String): Boolean = parseHnHtml(line).text.startsWith(Html.QUOTE_MARK)
