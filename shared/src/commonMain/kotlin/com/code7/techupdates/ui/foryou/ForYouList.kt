package com.code7.techupdates.ui.foryou

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_all_read_subtitle
import com.code7.techupdates.resources.feed_all_read_title
import com.code7.techupdates.resources.feed_empty_subtitle
import com.code7.techupdates.resources.feed_empty_title
import com.code7.techupdates.resources.feed_error_subtitle
import com.code7.techupdates.resources.feed_error_title
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.for_you_count
import com.code7.techupdates.resources.for_you_loading
import com.code7.techupdates.resources.for_you_status_cold
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.MessageState
import com.code7.techupdates.ui.components.CountLine
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.SwipeActions
import com.code7.techupdates.ui.components.laterSwipeAction
import com.code7.techupdates.ui.components.readSwipeAction
import com.code7.techupdates.ui.components.rememberStoryMenu
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.discussion.KeepPickedRowVisible
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.feed.SkeletonList
import com.code7.techupdates.ui.feed.StoryCardUi
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Insights panel, status line and ranked picks; a change of [filter] starts at the top again. */
@Composable
fun ForYouList(
    state: ForYouUiState,
    actions: ForYouActions,
    cardActions: FeedActions,
    nowEpochSec: Long,
    filter: ForYouFilter = ForYouFilter(),
) {
    // Outside the list, so that the place in it outlives a reload.
    val listState =
        rememberSaveable(filter.query, filter.topicId, saver = LazyListState.Saver) { LazyListState() }
    var confirmingReset by rememberSaveable { mutableStateOf(false) }
    if (confirmingReset) {
        ResetLearningDialog(
            onConfirm = {
                confirmingReset = false
                actions.onReset()
            },
            onDismiss = { confirmingReset = false },
        )
    }
    val content = state.content
    val cards = (content as? ForYouContent.Picks)?.cards.orEmpty()
    val openMenu = rememberStoryMenu(cards, cardActions.onToggleLater, cardActions.onHideSite)
    if (content == ForYouContent.Loading) {
        SkeletonList(stringResource(Res.string.for_you_loading))
        return
    }
    AdaptiveContainer(Modifier.fillMaxSize()) { sideMargin ->
        KeepPickedRowVisible(listState)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = sideMargin, end = sideMargin, bottom = LocalBottomEdge.current),
        ) {
            state.insights?.let { insights ->
                item(key = "insights") {
                    InsightsPanel(
                        insights = insights,
                        onReset = { confirmingReset = true },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp).riseIn(0),
                    )
                }
            }
            when (content) {
                is ForYouContent.Picks -> {
                    item(key = "status") { StatusLine(content, state.insights?.isReady == true, nowEpochSec) }
                    if (content.cards.isEmpty()) item(key = "empty") { EmptyPicks(allRead = content.hiddenCount > 0) }
                    itemsIndexed(content.cards, key = { _, card -> card.story.id }) { index, card ->
                        PickRow(card, index, content, cardActions) { openMenu(card.story.id) }
                    }
                }

                else -> {
                    item(key = "error") {
                        MessageState(
                            title = stringResource(Res.string.feed_error_title),
                            message = stringResource(Res.string.feed_error_subtitle),
                            actionLabel = stringResource(Res.string.feed_retry),
                            onAction = actions.onRetry,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickRow(
    card: StoryCardUi,
    index: Int,
    picks: ForYouContent.Picks,
    actions: FeedActions,
    onLongPress: () -> Unit,
) {
    LaunchedEffect(card.story.id) {
        delay(FeedViewModel.IMPRESSION_DELAY_MS)
        actions.onCardShown(card.story)
    }
    SwipeActions(
        onSwipeStart = { actions.onToggleLater(card.story) },
        onSwipeEnd = { actions.onMarkRead(card.story) },
        startAction = laterSwipeAction(card.isSaved),
        endAction = readSwipeAction(),
    ) {
        StoryRow(
            card = card,
            nowEpochSec = picks.updatedAtEpochSec,
            onOpen = { actions.onOpen(card.story, card.opensInReader) },
            onOpenComments = { actions.onOpenComments(card.story) },
            onToggleLater = { actions.onToggleLater(card.story) },
            modifier = Modifier.riseIn(index),
            rank = index + 1,
            testId = "foryou-item-$index",
            onLongPress = onLongPress,
            maxPoints = picks.maxPoints,
        )
    }
}

@Composable
private fun StatusLine(
    picks: ForYouContent.Picks,
    ready: Boolean,
    nowEpochSec: Long,
) {
    val text =
        if (ready) {
            val count = picks.cards.size
            val age = timeAgo(picks.updatedAtEpochSec, nowEpochSec)
            boldNumber(pluralStringResource(Res.plurals.for_you_count, count, count.toString(), age), count.toString())
        } else {
            AnnotatedString(stringResource(Res.string.for_you_status_cold))
        }
    Column {
        CountLine(text)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** [text] with its first [number] emphasised. */
@Composable
internal fun boldNumber(
    text: String,
    number: String,
    style: SpanStyle = SpanStyle(fontWeight = FontWeight.Bold),
): AnnotatedString {
    val strong = style.copy(color = MaterialTheme.colorScheme.onSurface)
    return buildAnnotatedString {
        append(text)
        val start = text.indexOf(number)
        addStyle(strong, start, start + number.length)
    }
}

@Composable
private fun EmptyPicks(allRead: Boolean) {
    MessageState(
        title = stringResource(if (allRead) Res.string.feed_all_read_title else Res.string.feed_empty_title),
        message = stringResource(if (allRead) Res.string.feed_all_read_subtitle else Res.string.feed_empty_subtitle),
    )
}
