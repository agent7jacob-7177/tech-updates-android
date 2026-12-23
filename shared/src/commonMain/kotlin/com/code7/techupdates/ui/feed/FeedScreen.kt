package com.code7.techupdates.ui.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_all_read_subtitle
import com.code7.techupdates.resources.feed_all_read_title
import com.code7.techupdates.resources.feed_empty_subtitle
import com.code7.techupdates.resources.feed_empty_title
import com.code7.techupdates.resources.feed_error_subtitle
import com.code7.techupdates.resources.feed_error_title
import com.code7.techupdates.resources.feed_inspector_placeholder
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.feed_sidebar_placeholder
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.BackHandler
import com.code7.techupdates.ui.common.ReadFromReaderEffect
import com.code7.techupdates.ui.common.ThreeZonePlaceholder
import com.code7.techupdates.ui.common.ThreeZoneScaffold
import com.code7.techupdates.ui.common.WindowWidthClass
import com.code7.techupdates.ui.common.WithWindowWidthClass
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.components.SegmentedControl
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.SwipeActions
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.components.laterSwipeAction
import com.code7.techupdates.ui.components.readSwipeAction
import com.code7.techupdates.ui.components.rememberSwipeActionsState
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
fun FeedRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    readFromReader: ReadReceipt? = null,
    onReadFromReaderShown: () -> Unit = {},
    viewModel: FeedViewModel = viewModel(factory = FeedViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    FeedEventsEffect(viewModel.uiEvents, snackbarHostState, viewModel::undoToggleLater, viewModel::undoMarkRead)
    ReadFromReaderEffect(readFromReader, onReadFromReaderShown, viewModel::showMarkedRead)
    val actions =
        remember(viewModel) {
            FeedActions(
                onSelectTab = viewModel::selectTab,
                onSelectTopic = viewModel::selectTopic,
                onSearchTextChange = viewModel::onSearchTextChange,
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onLoadMore = viewModel::loadMore,
                onCardShown = viewModel::onCardShown,
                onOpen = { story ->
                    viewModel.onOpen(story)
                    onOpenStory(story.id)
                },
                onOpenComments = { story ->
                    viewModel.onOpenComments(story)
                    onOpenComments(story.id)
                },
                onToggleLater = viewModel::toggleLater,
                onMarkRead = viewModel::markRead,
            )
        }
    FeedScreen(state, actions, snackbarHostState)
}

/** [swipeStates] holds the swipe positions of rows, by story id, that the caller wants to control. */
@Composable
fun FeedScreen(
    state: FeedUiState,
    actions: FeedActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    swipeStates: Map<String, SwipeToDismissBoxState> = emptyMap(),
) {
    var searching by rememberSaveable { mutableStateOf(state.searchText.isNotEmpty()) }
    val closeSearch = {
        searching = false
        actions.onSearchTextChange("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    WithWindowWidthClass { widthClass ->
        val feedContent = @Composable {
            FeedScaffold(
                state = state,
                actions = actions,
                searching = searching,
                onOpenSearch = { searching = true },
                onCloseSearch = closeSearch,
                snackbarHostState = snackbarHostState,
                swipeStates = swipeStates,
            )
        }
        when (widthClass) {
            WindowWidthClass.Compact,
            WindowWidthClass.Medium,
            -> {
                feedContent()
            }

            WindowWidthClass.Expanded -> {
                ThreeZoneScaffold(
                    sidebar = {
                        ThreeZonePlaceholder(
                            label = stringResource(Res.string.feed_sidebar_placeholder),
                            insetsSides = WindowInsetsSides.Start,
                        )
                    },
                    content = feedContent,
                    inspector = {
                        ThreeZonePlaceholder(
                            label = stringResource(Res.string.feed_inspector_placeholder),
                            insetsSides = WindowInsetsSides.End,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun FeedScaffold(
    state: FeedUiState,
    actions: FeedActions,
    searching: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    snackbarHostState: SnackbarHostState,
    swipeStates: Map<String, SwipeToDismissBoxState>,
) {
    Scaffold(
        topBar = {
            FeedTopBar(
                searching = searching,
                searchText = state.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onOpenSearch = onOpenSearch,
                onCloseSearch = onCloseSearch,
            )
        },
        snackbarHost = { UndoSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.contentWidth()) {
                if (!searching) {
                    SegmentedControl(
                        items = FeedTab.entries.map { stringResource(it.labelRes) },
                        selected = state.tab.ordinal,
                        onSelect = { actions.onSelectTab(FeedTab.entries[it]) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                        testIds = FeedTab.entries.map { "news-tab-${it.name.lowercase().replace('_', '-')}" },
                    )
                }
                TopicChips(state.topicId, actions.onSelectTopic)
                FeedCountLine(state)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = actions.onRefresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                FeedBody(state.content, state.query, actions, swipeStates)
            }
        }
    }
}

@Composable
private fun FeedBody(
    content: FeedContent,
    query: String,
    actions: FeedActions,
    swipeStates: Map<String, SwipeToDismissBoxState>,
) {
    when (content) {
        FeedContent.Loading -> {
            SkeletonList()
        }

        FeedContent.Error -> {
            ScrollableMessage(
                title = stringResource(Res.string.feed_error_title),
                message = stringResource(Res.string.feed_error_subtitle),
                actionLabel = stringResource(Res.string.feed_retry),
                onAction = actions.onRetry,
            )
        }

        is FeedContent.Stories -> {
            StoryList(content, query, actions, swipeStates)
        }
    }
}

@Composable
private fun StoryList(
    content: FeedContent.Stories,
    query: String,
    actions: FeedActions,
    swipeStates: Map<String, SwipeToDismissBoxState>,
) {
    val colors = MaterialTheme.colorScheme
    AdaptiveContainer(Modifier.fillMaxSize()) { sideMargin ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = sideMargin)) {
            content.offlineSinceEpochSec?.let { since ->
                item(key = "offline") {
                    OfflineBanner(timeAgo(since, content.nowEpochSec))
                }
            }
            if (content.isEmpty) {
                item(key = "empty") {
                    val allRead = content.hiddenCount > 0
                    FeedMessage(
                        title =
                            stringResource(
                                if (allRead) Res.string.feed_all_read_title else Res.string.feed_empty_title,
                            ),
                        message =
                            stringResource(
                                if (allRead) Res.string.feed_all_read_subtitle else Res.string.feed_empty_subtitle,
                            ),
                    )
                }
            }
            itemsIndexed(content.cards, key = { _, card -> card.story.id }) { index, card ->
                LaunchedEffect(card.story.id) {
                    delay(FeedViewModel.IMPRESSION_DELAY_MS)
                    actions.onCardShown(card.story)
                }
                SwipeActions(
                    onSwipeStart = { actions.onToggleLater(card.story) },
                    onSwipeEnd = { actions.onMarkRead(card.story) },
                    startAction = laterSwipeAction(card.isSaved),
                    endAction = readSwipeAction(),
                    state = swipeStates[card.story.id] ?: rememberSwipeActionsState(),
                ) {
                    StoryRow(
                        card = card,
                        nowEpochSec = content.nowEpochSec,
                        onOpen = { actions.onOpen(card.story) },
                        onOpenComments = { actions.onOpenComments(card.story) },
                        onToggleLater = { actions.onToggleLater(card.story) },
                        modifier = Modifier.riseIn(index),
                        rank = index + 1,
                        testId = "news-item-$index",
                        maxPoints = content.maxPoints,
                        title =
                            remember(card.story.title, query, colors) {
                                highlightMatches(card.story.title, query, colors)
                            },
                    )
                }
            }
            item(key = "footer") { ListFooter(content, actions.onLoadMore) }
        }
    }
}

private fun previewStories(offline: Boolean) =
    FeedContent.Stories(
        cards = PreviewData.cards,
        hiddenCount = 0,
        showFeatured = true,
        canLoadMore = false,
        isAppending = false,
        appendFailed = false,
        offlineSinceEpochSec = if (offline) PreviewData.NOW - 1_800 else null,
        nowEpochSec = PreviewData.NOW,
    )

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun FeedScreenPreview() {
    Code7Theme(dynamicColor = false) {
        FeedScreen(FeedUiState(topicId = "AI", content = previewStories(offline = true)), FeedActions())
    }
}

@Preview(name = "Expanded light", showBackground = true, widthDp = 1280, heightDp = 800)
@Preview(name = "Expanded dark", showBackground = true, widthDp = 1280, heightDp = 800, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun FeedScreenExpandedPreview() {
    Code7Theme(dynamicColor = false) {
        FeedScreen(FeedUiState(topicId = "AI", content = previewStories(offline = false)), FeedActions())
    }
}

@Preview(name = "Loading light", showBackground = true)
@Preview(name = "Loading dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun FeedScreenLoadingPreview() {
    Code7Theme(dynamicColor = false) { FeedScreen(FeedUiState(content = FeedContent.Loading), FeedActions()) }
}

@Preview(name = "Error light", showBackground = true)
@Preview(name = "Error dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun FeedScreenErrorPreview() {
    Code7Theme(dynamicColor = false) { FeedScreen(FeedUiState(content = FeedContent.Error), FeedActions()) }
}
