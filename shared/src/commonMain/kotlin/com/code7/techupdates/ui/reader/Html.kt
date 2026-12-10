package com.code7.techupdates.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLinkStyles

/**
 * One paragraph of HN HTML as styled text: `<i>`, `<b>`, `<a href>` (a [androidx.compose.ui.text.LinkAnnotation]
 * styled with [linkStyles]), `<tt>`/`<code>` in [androidx.compose.ui.text.font.FontFamily.Monospace], `<br>` and
 * entities. Android uses the platform parser (`AnnotatedString.fromHtml`); iOS has none, so it converts
 * `parseHnHtml`'s result.
 */
internal expect fun htmlToAnnotatedString(
    html: String,
    linkStyles: TextLinkStyles? = null,
): AnnotatedString
