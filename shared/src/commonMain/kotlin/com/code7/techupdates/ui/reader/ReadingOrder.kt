package com.code7.techupdates.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.code7.techupdates.ui.feed.StoryCardUi
import kotlinx.coroutines.flow.first

internal object ReadingOrderSpec {
    /** The reader's copy of a list reaches this many stories before and after the opened one. */
    const val EACH_WAY = 50

    /** Where the row of the last article is put when it was out of sight: this part of the list is above it. */
    const val ROWS_ABOVE = 3
}

/** A row of a list, as far as the reading order needs it. */
data class ListedStory(
    val id: String,
    /** False for a story that opens on its site: the reader skips it. */
    val opensInReader: Boolean = true,
)

/**
 * The order in which the reader swipes when [storyId] is opened from the list [stories]: the stories that open in the
 * reader, at most [ReadingOrderSpec.EACH_WAY] before and after it. Empty when the list does not have it; alone, when
 * there is nothing to swipe to (the reader still knows it was opened from a list).
 */
internal fun readingOrder(
    stories: List<ListedStory>,
    storyId: String,
): List<String> {
    val ids = stories.filter { it.opensInReader }.map { it.id }.distinct()
    val opened = ids.indexOf(storyId)
    if (opened < 0) return emptyList()
    return ids.subList(
        (opened - ReadingOrderSpec.EACH_WAY).coerceAtLeast(0),
        (opened + ReadingOrderSpec.EACH_WAY + 1).coerceAtMost(ids.size),
    )
}

/**
 * What each list (by its route) shows, in order: the shell's one holder. A reader that is opened gets a copy
 * ([around]), so what a list reports later does not touch it.
 */
@Stable
class ReadingOrders {
    private val lists = mutableMapOf<String, List<ListedStory>>()

    /** The article the reader was swiped to, until the list below has shown its row. */
    var lastArticle by mutableStateOf<String?>(null)

    fun report(
        route: String,
        stories: List<ListedStory>,
    ) {
        lists[route] = stories
    }

    fun stories(route: String): List<ListedStory> = lists[route].orEmpty()

    /** The [readingOrder] for [storyId] opened from the list of [route]; empty without such a list. */
    fun around(
        route: String?,
        storyId: String,
    ): List<String> = readingOrder(lists[route].orEmpty(), storyId)
}

/** The place in [orders] of the list of [route]. */
@Stable
internal class ListOrder(
    val orders: ReadingOrders,
    val route: String,
)

/** Set by the shell around each list; null where nobody asks for the order (tests, previews). */
internal val LocalListOrder = compositionLocalOf<ListOrder?> { null }

/** Reports the rows of the list around it. Does work only when [cards] change, never while scrolling. */
@Composable
internal fun ReportReadingOrder(cards: List<StoryCardUi>) {
    val list = LocalListOrder.current ?: return
    val stories = remember(cards) { cards.map { ListedStory(it.story.id, it.opensInReader) } }
    DisposableEffect(list.orders, list.route, stories) {
        list.orders.report(list.route, stories)
        onDispose { }
    }
}

/**
 * Back from a reader that was swiped to another article: brings that article's row into view, once, if the list still
 * has it. [isRowOf] says whether a lazy item key is the row of a story.
 */
@Composable
internal fun ShowLastArticle(
    listState: LazyListState,
    isRowOf: (key: Any, storyId: String) -> Boolean,
) {
    val list = LocalListOrder.current ?: return
    val storyId = list.orders.lastArticle ?: return
    val matches by rememberUpdatedState(isRowOf)
    LaunchedEffect(storyId, listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        listState.showRow(list.orders.stories(list.route), storyId) { key, id -> matches(key, id) }
        list.orders.lastArticle = null
    }
}

private suspend fun LazyListState.showRow(
    stories: List<ListedStory>,
    storyId: String,
    isRowOf: (key: Any, storyId: String) -> Boolean,
) {
    val row = stories.indexOfFirst { it.id == storyId }
    if (row < 0) return
    var before = itemsBeforeRows(stories, isRowOf)
    // Only a banner or a panel is in sight: go on until the first row is.
    while (before == null && canScrollForward) {
        scrollToItem(layoutInfo.visibleItemsInfo.last().index + 1)
        before = itemsBeforeRows(stories, isRowOf)
    }
    val index = row + (before ?: return)
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    val bottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    val inView = item != null && item.offset >= 0 && item.offset + item.size <= bottom
    if (!inView) scrollToItem(index, -bottom / ReadingOrderSpec.ROWS_ABOVE)
}

/** How many items (banners, panels) the lazy list has above the first of [stories]; null while no row is in sight. */
private fun LazyListState.itemsBeforeRows(
    stories: List<ListedStory>,
    isRowOf: (key: Any, storyId: String) -> Boolean,
): Int? =
    layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { item ->
        val row = stories.indexOfFirst { isRowOf(item.key, it.id) }
        if (row < 0) null else item.index - row
    }
