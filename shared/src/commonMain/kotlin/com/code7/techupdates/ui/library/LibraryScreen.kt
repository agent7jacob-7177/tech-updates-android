package com.code7.techupdates.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_delete
import com.code7.techupdates.resources.library_clear_all
import com.code7.techupdates.resources.library_hint_later
import com.code7.techupdates.resources.library_hint_read
import com.code7.techupdates.resources.library_history_cleared
import com.code7.techupdates.resources.library_later_empty_subtitle
import com.code7.techupdates.resources.library_later_empty_title
import com.code7.techupdates.resources.library_marked_as_read
import com.code7.techupdates.resources.library_read_empty_subtitle
import com.code7.techupdates.resources.library_read_empty_title
import com.code7.techupdates.resources.library_removed_from_later
import com.code7.techupdates.resources.library_removed_from_read
import com.code7.techupdates.resources.library_saved_later
import com.code7.techupdates.resources.library_tab_later
import com.code7.techupdates.resources.library_tab_read
import com.code7.techupdates.resources.library_undo
import com.code7.techupdates.resources.nav_library
import com.code7.techupdates.ui.common.AdaptiveContainer
import com.code7.techupdates.ui.common.BottomEdgeContent
import com.code7.techupdates.ui.common.LocalBottomEdge
import com.code7.techupdates.ui.common.ReadFromReaderEffect
import com.code7.techupdates.ui.common.contentWidth
import com.code7.techupdates.ui.common.isExpandedWindow
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.components.SegmentedControl
import com.code7.techupdates.ui.discussion.DiscussionPanelHandle
import com.code7.techupdates.ui.discussion.KeepPickedRowVisible
import com.code7.techupdates.ui.discussion.openWithoutDiscussion
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.UndoSnackbarHost
import com.code7.techupdates.ui.feed.showUndo
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.reader.ReportReadingOrder
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun LibraryRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    readFromReader: ReadReceipt? = null,
    onReadFromReaderShown: () -> Unit = {},
    panel: DiscussionPanelHandle? = null,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReportReadingOrder(state.cards)
    val snackbarHostState = remember { SnackbarHostState() }
    LibraryEventsEffect(viewModel, snackbarHostState)
    ReadFromReaderEffect(readFromReader, onReadFromReaderShown, viewModel::showMarkedRead)
    val currentPanel by rememberUpdatedState(panel)
    val platform = rememberPlatformActions()
    val actions =
        remember(viewModel, platform) {
            LibraryActions(
                onSelectTab = viewModel::selectTab,
                onOpen = { story, inReader ->
                    val handled =
                        story.openWithoutDiscussion(
                            inReader,
                            currentPanel,
                            viewModel::onOpen,
                            onOpenStory,
                            platform::openInBrowser,
                        )
                    if (handled) return@LibraryActions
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
                onRemove = viewModel::remove,
                onRequestClear = viewModel::requestClearRead,
                onConfirmClear = viewModel::confirmClearRead,
                onDismissClear = viewModel::dismissClearRead,
            )
        }
    LibraryScreen(state, actions, snackbarHostState)
}

/** Shows the one-off events of the library as snackbars with Undo. */
@Composable
private fun LibraryEventsEffect(
    viewModel: LibraryViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val feedback by rememberUpdatedState(LocalTouchFeedback.current)
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            // Here, so that the sound tells what was really saved or marked.
            event.sound?.let(feedback::play)
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val undone =
                    snackbarHostState.showUndo(
                        message = getString(event.messageRes),
                        undoLabel = getString(Res.string.library_undo),
                        icon = event.icon,
                    )
                if (undone) {
                    event.undoSound?.let(feedback::play)
                    viewModel.undo(event)
                }
            }
        }
    }
}

/** Removing from "Read" and clearing it are answered with nothing, and so is their Undo. */
private val LibraryEvent.sound: FeedbackEvent?
    get() =
        when (this) {
            is LibraryEvent.LaterRemoved -> FeedbackEvent.UNSAVED
            is LibraryEvent.LaterToggled -> if (saved) FeedbackEvent.SAVED else FeedbackEvent.UNSAVED
            is LibraryEvent.MarkedRead -> FeedbackEvent.READ.takeUnless { fromReader }
            is LibraryEvent.ReadRemoved, is LibraryEvent.HistoryCleared -> null
        }

private val LibraryEvent.undoSound: FeedbackEvent?
    get() =
        when (this) {
            is LibraryEvent.LaterRemoved -> FeedbackEvent.SAVED
            is LibraryEvent.LaterToggled -> if (saved) FeedbackEvent.UNSAVED else FeedbackEvent.SAVED
            is LibraryEvent.MarkedRead -> FeedbackEvent.SELECT
            is LibraryEvent.ReadRemoved, is LibraryEvent.HistoryCleared -> null
        }

private val LibraryEvent.messageRes: StringResource
    get() =
        when (this) {
            is LibraryEvent.LaterRemoved -> {
                Res.string.library_removed_from_later
            }

            is LibraryEvent.MarkedRead -> {
                Res.string.library_marked_as_read
            }

            is LibraryEvent.ReadRemoved -> {
                Res.string.library_removed_from_read
            }

            is LibraryEvent.HistoryCleared -> {
                Res.string.library_history_cleared
            }

            is LibraryEvent.LaterToggled -> {
                if (saved) Res.string.library_saved_later else Res.string.library_removed_from_later
            }
        }

private val LibraryEvent.icon: DrawableResource
    get() =
        when (this) {
            is LibraryEvent.MarkedRead -> Res.drawable.ic_check
            is LibraryEvent.LaterRemoved -> Res.drawable.ic_bookmark
            is LibraryEvent.ReadRemoved, is LibraryEvent.HistoryCleared -> Res.drawable.ic_delete
            is LibraryEvent.LaterToggled -> if (saved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark
        }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    actions: LibraryActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = {
            AdaptiveContainer { sideMargin ->
                TopAppBar(
                    windowInsets =
                        TopAppBarDefaults.windowInsets.add(
                            WindowInsets(left = sideMargin, right = sideMargin),
                        ),
                    title = {
                        Text(
                            stringResource(Res.string.nav_library),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    actions = {
                        if (state.canClear) {
                            TextButton(
                                onClick = actions.onRequestClear,
                            ) { Text(stringResource(Res.string.library_clear_all)) }
                        }
                    },
                )
            }
        },
        snackbarHost = { UndoSnackbarHost(snackbarHostState) },
    ) { scaffoldPadding ->
        BottomEdgeContent(scaffoldPadding) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                // With the sidebar, its Library section chooses the list.
                if (!isExpandedWindow) LibraryTabs(state, actions.onSelectTab)
                when {
                    state.isLoading -> Unit
                    state.cards.isEmpty() -> EmptyLibrary(state.tab)
                    else -> LibraryList(state, actions)
                }
            }
        }
    }
    if (state.confirmingClear) {
        ClearHistoryDialog(state.readCount, actions.onConfirmClear, actions.onDismissClear)
    }
}

@Composable
private fun LibraryTabs(
    state: LibraryUiState,
    onSelect: (LibraryTab) -> Unit,
) {
    val tabTitles = listOf(stringResource(Res.string.library_tab_later), stringResource(Res.string.library_tab_read))
    val badgeLabels =
        listOf(
            if (state.laterCount > 0) state.laterCount.toString() else null,
            if (state.readCount > 0) state.readCount.toString() else null,
        )
    val selectedIndex = state.tab.ordinal
    val feedback = LocalTouchFeedback.current
    SegmentedControl(
        items = tabTitles,
        selected = selectedIndex,
        onSelect = {
            if (it != selectedIndex) feedback.play(FeedbackEvent.SELECT)
            onSelect(LibraryTab.entries[it])
        },
        modifier = Modifier.contentWidth().padding(horizontal = 16.dp),
        badges = badgeLabels,
        testIds = LibraryTab.entries.map { "library-tab-${it.name.lowercase()}" },
    )
}

@Composable
private fun EmptyLibrary(tab: LibraryTab) {
    val later = tab == LibraryTab.LATER
    val title = stringResource(if (later) Res.string.library_later_empty_title else Res.string.library_read_empty_title)
    val message =
        stringResource(if (later) Res.string.library_later_empty_subtitle else Res.string.library_read_empty_subtitle)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(80.dp))
        Icon(
            painter = painterResource(if (later) Res.drawable.ic_bookmark else Res.drawable.ic_bookmark_filled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.height(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LibraryList(
    state: LibraryUiState,
    actions: LibraryActions,
) {
    val listState = rememberLazyListState()
    val isLater = state.tab == LibraryTab.LATER
    val hint = stringResource(if (isLater) Res.string.library_hint_later else Res.string.library_hint_read)

    AdaptiveContainer(Modifier.fillMaxSize()) { sideMargin ->
        KeepPickedRowVisible(listState) { key, storyId -> key == "${state.tab}-$storyId" }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = sideMargin, end = sideMargin, bottom = LocalBottomEdge.current),
        ) {
            itemsIndexed(state.cards, key = { _, card -> "${state.tab}-${card.story.id}" }) { index, card ->
                SwipeableCard(
                    card = card,
                    index = index,
                    nowEpochSec = state.nowEpochSec,
                    canMarkRead = isLater,
                    actions = actions,
                    modifier = Modifier.animateItem(),
                )
            }
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun previewState(
    tab: LibraryTab = LibraryTab.LATER,
    empty: Boolean = false,
    confirmingClear: Boolean = false,
) = LibraryUiState(
    tab = tab,
    laterCount = if (tab == LibraryTab.LATER && empty) 0 else 2,
    readCount = 14,
    isLoading = false,
    cards = if (empty) emptyList() else PreviewData.cards,
    confirmingClear = confirmingClear,
    nowEpochSec = PreviewData.NOW,
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun LibraryScreenPreview() {
    Code7Theme(dynamicColor = false) { LibraryScreen(previewState(), LibraryActions()) }
}

@Preview(name = "Empty light", showBackground = true)
@Preview(name = "Empty dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun LibraryScreenEmptyPreview() {
    Code7Theme(dynamicColor = false) { LibraryScreen(previewState(empty = true), LibraryActions()) }
}

@Preview(name = "Clear dialog light", showBackground = true)
@Preview(name = "Clear dialog dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun LibraryScreenClearPreview() {
    Code7Theme(dynamicColor = false) {
        LibraryScreen(previewState(tab = LibraryTab.READ, confirmingClear = true), LibraryActions())
    }
}
