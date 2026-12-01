package com.code7.techupdates.ui.reader

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.code
import com.mikepenz.markdown.compose.extendedspans.drawBehind
import com.mikepenz.markdown.m3.Markdown

/** Part of a self post's HTML: a paragraph or a code block. */
internal sealed interface StoryBlock {
    data class Html(
        val html: String,
    ) : StoryBlock

    /** Plain text with its line breaks and indentation; entities decoded. */
    data class Code(
        val text: String,
    ) : StoryBlock
}

private val PreBlock =
    Regex("<pre[^>]*>(.*?)</pre>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val Tag = Regex("<[^>]*>")
private val InlineCode = Regex("<code[^>]*>(.*?)</code>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val ParagraphTag = Regex("</?p(\\s[^>]*)?>", RegexOption.IGNORE_CASE)

/**
 * Splits [html] into paragraphs, which `AnnotatedString.fromHtml` would set without a gap, and `<pre>`
 * blocks, which it would flatten.
 */
internal fun storyBlocks(html: String): List<StoryBlock> =
    buildList {
        var start = 0
        PreBlock.findAll(html).forEach {
            addHtml(html.substring(start, it.range.first))
            add(StoryBlock.Code(preText(it.groupValues[1])))
            start = it.range.last + 1
        }
        addHtml(html.substring(start))
    }

private fun MutableList<StoryBlock>.addHtml(html: String) {
    html.split(ParagraphTag).filter { it.isNotBlank() }.forEach { add(StoryBlock.Html(it.trim())) }
}

/** Decodes entities while keeping whitespace, which HTML parsing collapses. */
private fun preText(html: String): String {
    val kept =
        html
            .replace(Tag, "")
            .trim('\n')
            .replace("\t", "    ")
            .replace(" ", "&nbsp;")
            .replace("\n", "<br>")
    return AnnotatedString
        .fromHtml(kept)
        .text
        .replace(' ', ' ')
        .trimEnd()
}

/** A self post's own HN HTML in the article's styles; links open via `LocalUriHandler`. */
@Composable
internal fun StoryText(html: String) {
    val blocks = remember(html) { storyBlocks(html) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach {
            when (it) {
                is StoryBlock.Html -> StoryParagraphs(it.html)
                is StoryBlock.Code -> CodeBox(it.text)
            }
        }
    }
}

@Composable
private fun StoryParagraphs(html: String) {
    val colors = MaterialTheme.colorScheme
    val links = linkStyles()
    val chips = rememberCodeChips()
    val codeSpan = codeSpan()
    val text =
        remember(html, links, codeSpan, chips) {
            // The platform's HTML parser knows <tt> but not <code>. The spaces pad the chip, as in Markdown.
            val known = html.replace(InlineCode, "<tt>&nbsp;$1&nbsp;</tt>")
            val parsed = AnnotatedString.fromHtml(known, linkStyles = links)
            chips.extend(
                buildAnnotatedString {
                    append(parsed)
                    parsed.spanStyles
                        .filter { it.item.fontFamily == FontFamily.Monospace }
                        .forEach { addStyle(codeSpan, it.start, it.end) }
                }.trimmed(),
            )
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(lineHeightStyle = WholeLines),
        color = colors.readerBody,
        onTextLayout = { chips.onTextLayout(it) },
        modifier = Modifier.drawBehind(chips),
    )
}

private fun AnnotatedString.trimmed(): AnnotatedString {
    val start = text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
    return subSequence(start, text.trimEnd().length.coerceAtLeast(start))
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StoryTextPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Box(Modifier.padding(16.dp)) {
                StoryText("<p>Set <code>tcp_rmem</code> first:</p><pre><code>sysctl -w  x=1</code></pre><p>Done.</p>")
            }
        }
    }
}
