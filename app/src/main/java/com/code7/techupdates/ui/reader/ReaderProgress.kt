package com.code7.techupdates.ui.reader

/**
 * How far the article is scrolled, 0 at the top and 1 at the end. 0 when there is nothing to scroll or
 * the content is not measured yet ([maxScroll] is `Int.MAX_VALUE` until then).
 */
internal fun readingProgress(
    scroll: Int,
    maxScroll: Int,
): Float = if (maxScroll in 1 until Int.MAX_VALUE) (scroll.toFloat() / maxScroll).coerceIn(0f, 1f) else 0f
