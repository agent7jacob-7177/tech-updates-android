package com.code7.techupdates.ui.feed

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

private object Highlight {
    /** Shorter query words only match whole words, so "c" does not light up every word starting with it. */
    const val MIN_PREFIX_LENGTH = 3

    /** `main.html`: `color-mix(in srgb, var(--br) 48%, transparent)`. */
    const val TINT_ALPHA = 0.48f
}

/** Background of a search match in a title; titles on it keep the `onSurface` colour. */
internal val ColorScheme.searchMatch
    get() = primary.copy(alpha = Highlight.TINT_ALPHA).compositeOver(surface)

/** [title] with every match of the words of [query] on a [ColorScheme.searchMatch] background. */
internal fun highlightMatches(
    title: String,
    query: String,
    colors: ColorScheme,
): AnnotatedString =
    buildAnnotatedString {
        append(title)
        matchRanges(
            title,
            query,
        ).forEach { addStyle(SpanStyle(background = colors.searchMatch), it.first, it.last + 1) }
    }

/** Where the words of [query] start a word of [title] (ignoring case), in order and without overlaps. */
internal fun matchRanges(
    title: String,
    query: String,
): List<IntRange> {
    // Algolia syntax: quotes group words and a leading minus excludes one.
    val words =
        query
            .split(Regex("\\s+"))
            .filterNot { it.startsWith("-") }
            .map { it.trim('"') }
            .filter { it.isNotEmpty() }
    return words
        .flatMap { word -> title.occurrences(word) }
        .sortedBy { it.first }
        .fold(emptyList()) { merged, range ->
            val last = merged.lastOrNull()
            if (last != null && range.first <= last.last) {
                merged.dropLast(1) + listOf(last.first..maxOf(last.last, range.last))
            } else {
                merged + listOf(range)
            }
        }
}

private fun String.occurrences(word: String): List<IntRange> =
    generateSequence(indexOf(word, ignoreCase = true)) { indexOf(word, it + 1, ignoreCase = true) }
        .takeWhile { it >= 0 }
        .map { it until it + word.length }
        .filter { isWordStart(it.first) && (word.length >= Highlight.MIN_PREFIX_LENGTH || isWordEnd(it.last)) }
        .toList()

private fun String.isWordStart(index: Int) =
    index == 0 || !(this[index].isLetterOrDigit() && this[index - 1].isLetterOrDigit())

private fun String.isWordEnd(index: Int) =
    index == lastIndex || !(this[index].isLetterOrDigit() && this[index + 1].isLetterOrDigit())
