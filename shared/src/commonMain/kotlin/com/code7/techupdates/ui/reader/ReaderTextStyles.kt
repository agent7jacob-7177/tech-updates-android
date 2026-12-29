package com.code7.techupdates.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.code7.techupdates.ui.theme.InterFamily
import com.code7.techupdates.ui.theme.code
import com.mikepenz.markdown.compose.extendedspans.ExtendedSpans
import com.mikepenz.markdown.compose.extendedspans.RoundedCornerSpanPainter

/** No-break space, the padding inside a code chip. */
internal const val NBSP = '\u00A0'

/** Article headings stay well below the 24sp story title, whatever level the site used. */
internal object ArticleHeadings {
    /** h1 and h2. */
    val large: TextStyle
        @Composable get() = heading(17.sp)

    /** h3 to h6. */
    val small: TextStyle
        @Composable get() = heading(15.5.sp)

    @Composable
    private fun heading(size: TextUnit) =
        TextStyle(
            fontFamily = InterFamily,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.3.em,
            letterSpacing = (-0.2).sp,
        )
}

/** Keeps the first and last line as tall as the others, so every code chip gets the same room. */
internal val WholeLines = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Article text: slightly softer than the title. */
internal val ColorScheme.readerBody: Color get() = lerp(background, onSurface, 0.9f)

/** Colour of inline code; readable on its chip ([ColorScheme.surfaceContainer]). */
internal val ColorScheme.inlineCode: Color get() = tertiary

@Composable
internal fun codeSpan(): SpanStyle =
    MaterialTheme.typography.code
        .toSpanStyle()
        .copy(color = MaterialTheme.colorScheme.inlineCode, background = MaterialTheme.colorScheme.surfaceContainer)

/** Keeps what a sideways scroller inside could not use, so that a reader around it does not turn the page. */
private object SidewaysEndsHere : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = Offset(available.x, 0f)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = Velocity(available.x, 0f)
}

/** Around anything in an article that scrolls sideways: a drag from there scrolls only that, also past its end. */
internal fun Modifier.keepsSidewaysDrags(): Modifier = nestedScroll(SidewaysEndsHere)

/** A code block; long lines scroll sideways. */
@Composable
internal fun CodeBox(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Text(
            text = text.trimEnd('\n'),
            style = MaterialTheme.typography.code,
            softWrap = false,
            modifier =
                Modifier
                    .keepsSidewaysDrags()
                    // The whole box, not just the text: short lines leave no strip that behaves differently.
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
        )
    }
}

@Composable
internal fun linkStyles() =
    TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline),
    )

/** Draws every span with a background (inline code) as a bordered chip. */
@Composable
internal fun rememberCodeChips(): ExtendedSpans {
    val border = MaterialTheme.colorScheme.outlineVariant
    return remember(border) {
        ExtendedSpans(
            RoundedCornerSpanPainter(
                cornerRadius = 5.sp,
                stroke = RoundedCornerSpanPainter.Stroke(color = border, width = 1.sp),
                padding = RoundedCornerSpanPainter.TextPaddingValues(horizontal = 0.sp, vertical = 0.sp),
                topMargin = 2.5.sp,
                bottomMargin = 2.5.sp,
            ),
        )
    }
}
