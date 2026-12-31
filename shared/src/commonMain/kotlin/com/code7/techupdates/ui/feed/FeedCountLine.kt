package com.code7.techupdates.ui.feed

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_count_last_7_days
import com.code7.techupdates.resources.feed_count_more
import com.code7.techupdates.resources.feed_count_newest_first
import com.code7.techupdates.resources.feed_count_results
import com.code7.techupdates.resources.feed_count_separator
import com.code7.techupdates.resources.feed_count_sorted_by_points
import com.code7.techupdates.resources.feed_count_unread_results
import com.code7.techupdates.ui.components.CountLine
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Says what the active search or topic shows; nothing without one or while loading. */
@Composable
internal fun FeedCountLine(state: FeedUiState) {
    val query = FeedQuery(state.tab.type, state.topicId, state.query)
    val content = state.content as? FeedContent.Stories
    // With no source there is nothing to count.
    // An own topic adds no search terms to [FeedQuery.combinedQuery] and counts all the same.
    val unfiltered = query.combinedQuery.isEmpty() && query.topicId.isEmpty()
    if (content == null || state.noSource || unfiltered) return

    val count = content.cards.size
    // "0+" says nothing: "Load more" is there instead.
    if (count == 0 && content.canLoadMore) return
    val number = if (content.canLoadMore) stringResource(Res.string.feed_count_more, count) else count.toString()
    val plural = if (content.hiddenCount > 0) Res.plurals.feed_count_unread_results else Res.plurals.feed_count_results
    val results = pluralStringResource(plural, count, number)
    val parts = listOf(results) + countLineDetails(query, content, state.ranked).map { stringResource(it) }
    val text = parts.joinToString(stringResource(Res.string.feed_count_separator))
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
    /** Only Hacker News is listed. A site's stories have no points, and its old ones are in Top. */
    ranked: Boolean = true,
): List<StringResource> =
    buildList {
        // Saved stories shown offline may be older than the window they were fetched for.
        val isLive = content.offlineSinceEpochSec == null
        val lastWeekOnly = query.feed == FeedType.WEEK || (query.feed == FeedType.TOP && ranked)
        if (lastWeekOnly && isLive) add(Res.string.feed_count_last_7_days)
        when {
            query.feed == FeedType.LATEST -> {
                add(Res.string.feed_count_newest_first)
            }

            // Each page is sorted on its own, so a second page usually breaks the order.
            ranked && query.sortsByPoints && content.isInPointsOrder -> {
                add(Res.string.feed_count_sorted_by_points)
            }
        }
    }

private val FeedContent.Stories.isInPointsOrder: Boolean
    get() = cards.zipWithNext().all { (a, b) -> a.story.points >= b.story.points }
