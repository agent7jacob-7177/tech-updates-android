package com.code7.techupdates.ui.common

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Wide windows (iPad, Android tablets, landscape) keep one centred column. On anything no wider than
 * the cap, both helpers lay out exactly like a plain full-width element.
 */

/** The widest a list, bar or form gets. */
val ContentMaxWidth = 840.dp

/** The widest the article gets: a shorter line is easier to read. */
val ReadingMaxWidth = 720.dp

/** Full width up to [max], then centred. In a scrolling container, put it after the scroll modifier. */
fun Modifier.contentWidth(max: Dp = ContentMaxWidth): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/**
 * For what has to stay full width itself (a lazy list that scrolls from the margins too, a bar with a
 * background): [content] gets the margin on each side that leaves a column of at most [max].
 */
@Composable
fun AdaptiveContainer(
    modifier: Modifier = Modifier,
    max: Dp = ContentMaxWidth,
    content: @Composable BoxScope.(sideMargin: Dp) -> Unit,
) {
    BoxWithConstraints(modifier) {
        content(((maxWidth - max) / 2).coerceAtLeast(0.dp))
    }
}
