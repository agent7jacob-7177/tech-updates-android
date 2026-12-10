package com.code7.techupdates.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.code7.techupdates.domain.RichStyle
import com.code7.techupdates.domain.parseHnHtml

/** Same spans as Android's `fromHtml` for HN's subset: italic, bold, monospace code, links. */
internal actual fun htmlToAnnotatedString(
    html: String,
    linkStyles: TextLinkStyles?,
): AnnotatedString {
    val rich = parseHnHtml(html)
    return buildAnnotatedString {
        append(rich.text)
        rich.spans.forEach { span ->
            when (span.style) {
                RichStyle.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), span.start, span.end)
                RichStyle.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), span.start, span.end)
                RichStyle.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace), span.start, span.end)
                RichStyle.LINK -> span.url?.let { addLink(LinkAnnotation.Url(it, linkStyles), span.start, span.end) }
            }
        }
    }
}
