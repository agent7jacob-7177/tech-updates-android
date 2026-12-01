package com.code7.techupdates.ui.feed

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.code7.techupdates.R
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.ui.components.CountLine

/** Says what the active search or topic shows; nothing without one, while loading, or on "For you". */
@Composable
internal fun FeedCountLine(state: FeedUiState) {
    val query = state.tab.type?.let { FeedQuery(it, state.topicId, state.query) }
    val content = state.content as? FeedContent.Stories
    if (query == null || content == null || query.combinedQuery.isEmpty()) return

    val count = content.cards.size
    val number = if (content.canLoadMore) stringResource(R.string.feed_count_more, count) else count.toString()
    val plural = if (content.hiddenCount > 0) R.plurals.feed_count_unread_results else R.plurals.feed_count_results
    val results = pluralStringResource(plural, count, number)
    val parts = listOf(results) + countLineDetails(query, content).map { stringResource(it) }
    val text = parts.joinToString(stringResource(R.string.feed_count_separator))
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    CountLine(
        buildAnnotatedString {
            append(text)
            val start = text.indexOf(number)
            addStyle(strong, start, start + number.length)
        },
    )
}

/** What is true of the listed stories besides their number: their time window and their order. */
internal fun countLineDetails(
    query: FeedQuery,
    content: FeedContent.Stories,
): List<Int> =
    buildList {
        // Saved stories shown offline may be older than the window they were fetched for.
        val isLive = content.offlineSinceEpochSec == null
        if (query.feed != FeedType.LATEST && isLive) add(R.string.feed_count_last_7_days)
        when {
            query.feed == FeedType.LATEST -> {
                add(R.string.feed_count_newest_first)
            }

            // Each page is sorted on its own, so a second page usually breaks the order.
            query.sortsByPoints && content.isInPointsOrder -> {
                add(R.string.feed_count_sorted_by_points)
            }
        }
    }

private val FeedContent.Stories.isInPointsOrder: Boolean
    get() = cards.zipWithNext().all { (a, b) -> a.story.points >= b.story.points }
