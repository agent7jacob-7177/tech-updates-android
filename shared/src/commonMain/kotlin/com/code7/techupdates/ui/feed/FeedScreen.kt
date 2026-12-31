package com.code7.techupdates.ui.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.timeAgo
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_all_read_subtitle
import com.code7.techupdates.resources.feed_all_read_title
import com.code7.techupdates.resources.feed_count_more
import com.code7.techupdates.resources.feed_empty_subtitle
import com.code7.techupdates.resources.feed_empty_title
import com.code7.techupdates.resources.feed_error_subtitle
import com.code7.techupdates.resources.feed_error_title
import com.code7.techupdates.resources.feed_header_stories
import com.code7.techupdates.resources.feed_no_source_subtitle
import com.code7.techupdates.resources.feed_no_source_title
import com.code7.techupdates.resources.feed_open_sources
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.feed_sites_error_subtitle
import com.code7.techupdates.resources.feed_sites_error_title
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.BackHandler
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.ReadFromReaderEffect
import com.code7.techupdates.ui.common.StayAtStart
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.common.isExpandedWindow
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.components.StoryRow
import com.code7.techupdates.ui.components.SwipeActions
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.components.laterSwipeAction
import com.code7.techupdates.ui.components.readSwipeAction
import com.code7.techupdates.ui.components.rememberStoryMenu
import com.code7.techupdates.ui.components.rememberSwipeActionsState
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.discussion.DiscussionPanelHandle
import com.code7.techupdates.ui.discussion.KeepPickedRowVisible
import com.code7.techupdates.ui.discussion.openWithoutDiscussion
import com.code7.techupdates.ui.reader.ReportReadingOrder
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun FeedRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    readFromReader: ReadReceipt? = null,
    onReadFromReaderShown: () -> Unit = {},
    panel: DiscussionPanelHandle? = null,
    onOpenSources: () -> Unit = {},
    onEditTopics: () -> Unit = {},
    viewModel: FeedViewModel = viewModel(factory = FeedViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReportReadingOrder((state.content as? FeedContent.Stories)?.cards.orEmpty())
    val snackbarHostState = remember { SnackbarHostState() }
    FeedEventsEffect(viewModel.uiEvents, snackbarHostState, viewModel::undoToggleLater, viewModel::undoMarkRead)
    ReadFromReaderEffect(readFromReader, onReadFromReaderShown, viewModel::showMarkedRead)
    RequestFeedbackEffect(viewModel.requestFeedback)
    val currentPanel by rememberUpdatedState(panel)
    val platform = rememberPlatformActions()
    // Also on the way back to News: what is due is refreshed.
    LaunchedEffect(viewModel) { viewModel.onShown() }
    val currentOpenSources by rememberUpdatedState(onOpenSources)
    val currentEditTopics by rememberUpdatedState(onEditTopics)
    val actions =
        remember(viewModel, platform) {
            FeedActions(
                onSelectTab = viewModel::selectTab,
                onSelectTopic = viewModel::selectTopic,
                onSearchTextChange = viewModel::onSearchTextChange,
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onLoadMore = viewModel::loadMore,
                onCardShown = viewModel::onCardShown,
                onOpen = { story, inReader ->
                    val handled =
                        story.openWithoutDiscussion(
                            inReader,
                            currentPanel,
                            viewModel::onOpen,
                            onOpenStory,
                            platform::openInBrowser,
                        )
                    if (handled) return@FeedActions
                    // With the panel a tap shows the discussion, with what a comments tap records, not an open.
                    currentPanel?.let {
                        viewModel.onOpenComments(story)
                        it.onPick(story.id)
                    } ?: run {
                        viewModel.onOpen(story, true)
                        onOpenStory(story.id)
                    }
                },
                onOpenComments = { story ->
                    viewModel.onOpenComments(story)
                    currentPanel?.onPick(story.id) ?: onOpenComments(story.id)
                },
                onToggleLater = viewModel::toggleLater,
                onMarkRead = viewModel::markRead,
                onSelectSource = viewModel::selectSource,
                onHideSite = viewModel::hideSite,
                onOpenSources = { currentOpenSources() },
                onEditTopics = { currentEditTopics() },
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
    // With the sidebar the feed, topic and wordmark live there: the screen says which feed it shows.
    val expanded = isExpandedWindow
    Scaffold(
        topBar = {
            FeedTopBar(
                searching = searching,
                searchText = state.searchText,
                onSearchTextChange = actions.onSearchTextChange,
                onOpenSearch = onOpenSearch,
                onCloseSearch = onCloseSearch,
                header = if (expanded) stringResource(state.tab.labelRes) else null,
                headerDetail =
                    if (expanded && !state.isFiltered && !state.noSource) storyCountText(state.content) else null,
            )
        },
        snackbarHost = { UndoSnackbarHost(snackbarHostState) },
    ) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Column(Modifier.contentWidth()) {
                    if (!searching && !expanded) FeedTabs(state, actions.onSelectTab)
                    FeedFilters(state, actions, expanded)
                    FeedCountLine(state)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = actions.onRefresh,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    FeedBody(state, actions, swipeStates)
                }
            }
        }
    }
}

/** With a search or topic, [FeedCountLine] has the count. */
private val FeedUiState.isFiltered: Boolean
    get() = query.isNotEmpty() || topicId.isNotEmpty()

/** "30 stories" for the header of the Expanded layout; nothing while loading or when the feed failed. */
@Composable
private fun storyCountText(content: FeedContent): String? {
    if (content !is FeedContent.Stories) return null
    val count = content.cards.size
    val number = if (content.canLoadMore) stringResource(Res.string.feed_count_more, count) else count.toString()
    return pluralStringResource(Res.plurals.feed_header_stories, count, number)
}

@Composable
private fun FeedBody(
    state: FeedUiState,
    actions: FeedActions,
    swipeStates: Map<String, SwipeToDismissBoxState>,
) {
    // Not of Hacker News: the messages speak of "your sites".
    val sitesOnly = !state.ranked && state.sites.none { it.id == Source.HN_ID }
    if (state.noSource) {
        ScrollableMessage(
            title = stringResource(Res.string.feed_no_source_title),
            message = stringResource(Res.string.feed_no_source_subtitle),
            actionLabel = stringResource(Res.string.feed_open_sources),
            onAction = actions.onOpenSources,
        )
        return
    }
    when (val content = state.content) {
        FeedContent.Loading -> {
            SkeletonList()
        }

        FeedContent.Error -> {
            val ofSites = sitesOnly || (state.sourceId.isNotEmpty() && state.sourceId != Source.HN_ID)
            ScrollableMessage(
                title = stringResource(if (ofSites) Res.string.feed_sites_error_title else Res.string.feed_error_title),
                message =
                    stringResource(
                        if (ofSites) Res.string.feed_sites_error_subtitle else Res.string.feed_error_subtitle,
                    ),
                actionLabel = stringResource(Res.string.feed_retry),
                onAction = actions.onRetry,
            )
        }

        is FeedContent.Stories -> {
            // Another site is another list: it starts at its top.
            key(state.sourceId) {
                StoryList(content, state, actions, swipeStates)
            }
        }
    }
}

@Composable
private fun StoryList(
    content: FeedContent.Stories,
    state: FeedUiState,
    actions: FeedActions,
    swipeStates: Map<String, SwipeToDismissBoxState>,
) {
    val colors = MaterialTheme.colorScheme
    val query = state.query
    val openMenu = rememberStoryMenu(content.cards, actions.onToggleLater, actions.onHideSite)
    AdaptiveContainer(Modifier.fillMaxSize()) { sideMargin ->
        val listState = rememberLazyListState()
        KeepPickedRowVisible(listState)
        // A refresh can bring rows that belong above the ones shown first.
        val firstStory = content.cards.firstOrNull()?.story
        StayAtStart(listState, firstStory?.id)
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = sideMargin, end = sideMargin, bottom = LocalBottomEdge.current),
        ) {
            content.offlineSinceEpochSec?.let { since ->
                item(key = "offline") {
                    OfflineBanner(timeAgo(since, content.nowEpochSec))
                }
            }
            // An empty list with pages left only offers "Load more": the next page may have stories.
            val morePagesMayMatch = content.canLoadMore && content.hiddenCount == 0
            if (content.isEmpty &&
                !morePagesMayMatch
            ) {
                item(key = "empty") { FeedEmpty(content, state, actions.onOpenSources) }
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
                        onOpen = { actions.onOpen(card.story, card.opensInReader) },
                        onOpenComments = { actions.onOpenComments(card.story) },
                        onToggleLater = { actions.onToggleLater(card.story) },
                        modifier = Modifier.riseIn(index),
                        // As in the mockups, a list with sites in it has no ranks.
                        rank = (index + 1).takeIf { state.ranked },
                        testId = "news-item-$index",
                        onLongPress = { openMenu(card.story.id) },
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
