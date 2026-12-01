package com.code7.techupdates.ui.foryou

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.R
import com.code7.techupdates.ui.components.TopicChips
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedEvent
import com.code7.techupdates.ui.feed.FeedTopBar
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.theme.Code7Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Clock {
    const val MILLIS_PER_SECOND = 1000L

    /** How often the age of the list is brought up to date. */
    const val TICK_MILLIS = 30_000L

    fun epochSec() = System.currentTimeMillis() / MILLIS_PER_SECOND
}

/** [tabEntered] is true when the user just switched to this tab, which ranks the picks afresh. */
@Composable
fun ForYouRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    tabEntered: Boolean = false,
    onTabEnteredHandled: () -> Unit = {},
    viewModel: ForYouViewModel = viewModel(factory = ForYouViewModel.Factory),
    browseViewModel: ForYouBrowseViewModel = viewModel(factory = ForYouBrowseViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val browse by browseViewModel.uiState.collectAsStateWithLifecycle()
    val openStory by rememberUpdatedState(onOpenStory)
    val openComments by rememberUpdatedState(onOpenComments)
    val actions =
        remember(viewModel) {
            ForYouActions(
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onReset = viewModel::reset,
            )
        }
    val cardActions =
        remember(browseViewModel) {
            FeedActions(
                onSelectTopic = browseViewModel::selectTopic,
                onSearchTextChange = browseViewModel::onSearchTextChange,
                onCardShown = browseViewModel::onCardShown,
                onOpen = { story ->
                    browseViewModel.onOpen(story)
                    openStory(story.id)
                },
                onOpenComments = { openComments(it.id) },
                onToggleLater = browseViewModel::toggleLater,
            )
        }
    val snackbarHostState = remember { SnackbarHostState() }
    SavedEventsEffect(browseViewModel, snackbarHostState)
    LaunchedEffect(tabEntered, browse.filter) {
        if (tabEntered) {
            viewModel.onTabEntered()
            onTabEnteredHandled()
        }
        viewModel.show(browse.filter)
    }
    ForYouScreen(state, browse, actions, cardActions, rememberEpochSec(), snackbarHostState)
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
    var searching by rememberSaveable { mutableStateOf(browse.searchText.isNotEmpty()) }
    val closeSearch = {
        searching = false
        cardActions.onSearchTextChange("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    Scaffold(
        topBar = {
            FeedTopBar(
                searching = searching,
                searchText = browse.searchText,
                onSearchTextChange = cardActions.onSearchTextChange,
                onOpenSearch = { searching = true },
                onCloseSearch = closeSearch,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopicChips(browse.filter.topicId, cardActions.onSelectTopic)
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

/** "Saved to Read later" with Undo, as in the feed. */
@Composable
private fun SavedEventsEffect(
    viewModel: ForYouBrowseViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is FeedEvent.LaterToggled -> {
                    val message = if (event.saved) R.string.feed_saved_later else R.string.feed_removed_later
                    snackbarHostState.currentSnackbarData?.dismiss()
                    scope.launch {
                        val result =
                            snackbarHostState.showSnackbar(
                                message = resources.getString(message),
                                actionLabel = resources.getString(R.string.feed_undo),
                                duration = SnackbarDuration.Short,
                            )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoToggleLater(event)
                    }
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
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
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
