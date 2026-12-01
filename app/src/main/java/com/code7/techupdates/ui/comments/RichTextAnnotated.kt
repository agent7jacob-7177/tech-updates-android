package com.code7.techupdates.ui.comments

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.code7.techupdates.domain.RichSpan
import com.code7.techupdates.domain.RichStyle
import com.code7.techupdates.domain.RichText
import com.code7.techupdates.ui.reader.NBSP

/**
 * [RichText] as an [AnnotatedString]. Links are [LinkAnnotation.Url]s, opened by the
 * `LocalUriHandler` (Custom Tabs on the comments screen). Inline code gets a no-break space on both
 * sides, inside its span: the padding of its chip.
 */
fun RichText.toAnnotatedString(
    linkStyles: TextLinkStyles,
    codeSpan: SpanStyle,
): AnnotatedString {
    val chips = codeChips()

    /** Where the character at [position] ends up after the chips are padded. */
    fun padded(position: Int) = position + chips.count { it.start < position } + chips.count { it.end <= position }

    return buildAnnotatedString {
        var copied = 0
        chips.forEach {
            append(text.substring(copied, it.start))
            append(NBSP)
            append(text.substring(it.start, it.end))
            append(NBSP)
            copied = it.end
        }
        append(text.substring(copied))

        chips.forEach { addStyle(codeSpan, padded(it.start), padded(it.end)) }
        spans.forEach { span ->
            val start = padded(span.start)
            val end = padded(span.end)
            when (span.style) {
                RichStyle.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                RichStyle.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, end)
                RichStyle.LINK -> span.url?.let { addLink(LinkAnnotation.Url(it, linkStyles), start, end) }
                RichStyle.CODE -> Unit
            }
        }
    }
}

/** The code spans in order, without those nested in another one. */
private fun RichText.codeChips(): List<RichSpan> =
    spans
        .filter { it.style == RichStyle.CODE }
        .sortedWith(compareBy({ it.start }, { -it.end }))
        .fold(emptyList()) { chips, span ->
            if (chips.isNotEmpty() && span.start < chips.last().end) chips else chips + span
        }
