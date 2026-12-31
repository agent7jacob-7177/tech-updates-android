package com.code7.techupdates.ui.foryou

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.nav_for_you
import com.code7.techupdates.ui.common.BackHandler
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.ReadFromReaderEffect
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.common.isExpandedWindow
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.discussion.DiscussionPanelHandle
import com.code7.techupdates.ui.discussion.openWithoutDiscussion
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedEventsEffect
import com.code7.techupdates.ui.feed.FeedTopBar
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.RequestFeedbackEffect
import com.code7.techupdates.ui.feed.UndoSnackbarHost
import com.code7.techupdates.ui.reader.ReportReadingOrder
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private object Clock {
    const val MILLIS_PER_SECOND = 1000L

    /** How often the age of the list is brought up to date. */
    const val TICK_MILLIS = 30_000L

    fun epochSec() = currentTimeMillis() / MILLIS_PER_SECOND
}

/** [tabEntered] is true when the user just switched to this tab, which ranks the picks afresh. */
@Composable
fun ForYouRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    tabEntered: Boolean = false,
    onTabEnteredHandled: () -> Unit = {},
    readFromReader: ReadReceipt? = null,
    onReadFromReaderShown: () -> Unit = {},
    panel: DiscussionPanelHandle? = null,
    onEditTopics: () -> Unit = {},
    viewModel: ForYouViewModel = viewModel(factory = ForYouViewModel.Factory),
    browseViewModel: ForYouBrowseViewModel = viewModel(factory = ForYouBrowseViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val browse by browseViewModel.uiState.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel) {
            ForYouActions(
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onReset = viewModel::reset,
            )
        }
    val cardActions = rememberCardActions(browseViewModel, onOpenStory, onOpenComments, panel, onEditTopics)
    val snackbarHostState = remember { SnackbarHostState() }
    FeedEventsEffect(
        browseViewModel.uiEvents,
        snackbarHostState,
        browseViewModel::undoToggleLater,
        browseViewModel::undoMarkRead,
    )
    ReadFromReaderEffect(readFromReader, onReadFromReaderShown, browseViewModel::showMarkedRead)
    RequestFeedbackEffect(viewModel.requestFeedback)
    val topicsRead = browse.topics != null
    LaunchedEffect(tabEntered, browse.filter, topicsRead) {
        // Until then an own topic that is selected cannot narrow the picks.
        if (!topicsRead) return@LaunchedEffect
        if (tabEntered) {
            viewModel.onTabEntered()
            onTabEnteredHandled()
        }
        viewModel.show(browse.filter)
    }
    ForYouScreen(state, browse, actions, cardActions, rememberEpochSec(), snackbarHostState)
}

/** What the picks' cards do. */
@Composable
private fun rememberCardActions(
    browseViewModel: ForYouBrowseViewModel,
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    panel: DiscussionPanelHandle?,
    onEditTopics: () -> Unit,
): FeedActions {
    val editTopics by rememberUpdatedState(onEditTopics)
    val openStory by rememberUpdatedState(onOpenStory)
    val openComments by rememberUpdatedState(onOpenComments)
    val currentPanel by rememberUpdatedState(panel)
    val platform = rememberPlatformActions()
    return remember(browseViewModel, platform) {
        FeedActions(
            onSelectTopic = browseViewModel::selectTopic,
            onSearchTextChange = browseViewModel::onSearchTextChange,
            onCardShown = browseViewModel::onCardShown,
            onOpen = { story, inReader ->
                val handled =
                    story.openWithoutDiscussion(
                        inReader,
                        currentPanel,
                        browseViewModel::onOpen,
                        openStory,
                        platform::openInBrowser,
                    )
                if (handled) return@FeedActions
                // With the panel a tap shows the discussion, which records nothing here (as a comments tap).
                currentPanel?.onPick(story.id) ?: run {
                    browseViewModel.onOpen(story, true)
                    openStory(story.id)
                }
            },
            onOpenComments = { currentPanel?.onPick(it.id) ?: openComments(it.id) },
            onToggleLater = browseViewModel::toggleLater,
            onMarkRead = browseViewModel::markRead,
            onHideSite = browseViewModel::hideSite,
            onEditTopics = { editTopics() },
        )
    }
}

/** The "For you" tab: search, topic chips, what the model has learned, and the ranked picks. */
@Composable
fun ForYouScreen(
    state: ForYouUiState,
    browse: ForYouBrowse,
    actions: ForYouActions,
    cardActions: FeedActions,
    nowEpochSec: Long,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    ReportReadingOrder((state.content as? ForYouContent.Picks)?.cards.orEmpty())
    var searching by rememberSaveable { mutableStateOf(browse.searchText.isNotEmpty()) }
    val closeSearch = {
        searching = false
        cardActions.onSearchTextChange("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    // With the sidebar the topics and the wordmark live there: the screen is named instead.
    val expanded = isExpandedWindow
    Scaffold(
        topBar = {
            FeedTopBar(
                searching = searching,
                searchText = browse.searchText,
                onSearchTextChange = cardActions.onSearchTextChange,
                onOpenSearch = { searching = true },
                onCloseSearch = closeSearch,
                testPrefix = "foryou",
                header = if (expanded) stringResource(Res.string.nav_for_you) else null,
            )
        },
        snackbarHost = { UndoSnackbarHost(snackbarHostState) },
    ) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (!expanded) {
                    Box(Modifier.contentWidth()) {
                        TopicChips(
                            browse.filter.topicId,
                            cardActions.onSelectTopic,
                            testPrefix = "foryou",
                            topics = browse.topics,
                            onEdit = cardActions.onEditTopics,
                        )
                    }
                }
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = actions.onRefresh,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    ForYouList(state, actions, cardActions, nowEpochSec, browse.filter)
                }
            }
        }
    }
}

/** The current time, updated while the screen is visible. */
@Composable
private fun rememberEpochSec(): Long {
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(Clock.epochSec()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = Clock.epochSec()
                delay(Clock.TICK_MILLIS)
            }
        }
    }
    return now
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun ForYouScreenPreview() {
    val state =
        ForYouUiState(
            content = ForYouContent.Picks(PreviewData.cards, hiddenCount = 0, updatedAtEpochSec = PreviewData.NOW),
            insights = Insights(isReady = true, positives = 12, interests = listOf("AI", "openai.com", "Space")),
        )
    Code7Theme(dynamicColor = false) {
        ForYouScreen(state, ForYouBrowse(), ForYouActions(), FeedActions(), PreviewData.NOW)
    }
}
