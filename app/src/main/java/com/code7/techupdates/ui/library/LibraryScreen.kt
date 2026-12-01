package com.code7.techupdates.ui.library

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.code7.techupdates.R
import com.code7.techupdates.ui.components.SegmentedControl
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.theme.Code7Theme
import kotlinx.coroutines.launch

@Composable
fun LibraryRoute(
    onOpenStory: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val result =
                    snackbarHostState.showSnackbar(
                        message = resources.getString(event.messageRes),
                        actionLabel = resources.getString(R.string.library_undo),
                        duration = SnackbarDuration.Short,
                    )
                if (result == SnackbarResult.ActionPerformed) viewModel.undo(event)
            }
        }
    }
    val actions =
        remember(viewModel) {
            LibraryActions(
                onSelectTab = viewModel::selectTab,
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
                onRemove = viewModel::remove,
                onRequestClear = viewModel::requestClearRead,
                onConfirmClear = viewModel::confirmClearRead,
                onDismissClear = viewModel::dismissClearRead,
            )
        }
    LibraryScreen(state, actions, snackbarHostState)
}

private val LibraryEvent.messageRes: Int
    get() =
        when (this) {
            is LibraryEvent.LaterRemoved -> {
                R.string.library_removed_from_later
            }

            is LibraryEvent.MarkedRead -> {
                R.string.library_marked_as_read
            }

            is LibraryEvent.ReadRemoved -> {
                R.string.library_removed_from_read
            }

            is LibraryEvent.HistoryCleared -> {
                R.string.library_history_cleared
            }

            is LibraryEvent.LaterToggled -> {
                if (saved) R.string.library_saved_later else R.string.library_removed_from_later
            }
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
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.nav_library),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    if (state.canClear) {
                        TextButton(
                            onClick = actions.onRequestClear,
                        ) { Text(stringResource(R.string.library_clear_all)) }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LibraryTabs(state, actions.onSelectTab)
            when {
                state.isLoading -> Unit
                state.cards.isEmpty() -> EmptyLibrary(state.tab)
                else -> LibraryList(state, actions)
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
    val tabTitles = listOf(stringResource(R.string.library_tab_later), stringResource(R.string.library_tab_read))
    val badgeLabels =
        listOf(
            if (state.laterCount > 0) state.laterCount.toString() else null,
            if (state.readCount > 0) state.readCount.toString() else null,
        )
    val selectedIndex = state.tab.ordinal
    SegmentedControl(
        items = tabTitles,
        selected = selectedIndex,
        onSelect = { onSelect(LibraryTab.entries[it]) },
        badges = badgeLabels,
    )
}

@Composable
private fun EmptyLibrary(tab: LibraryTab) {
    val later = tab == LibraryTab.LATER
    val title = stringResource(if (later) R.string.library_later_empty_title else R.string.library_read_empty_title)
    val message =
        stringResource(if (later) R.string.library_later_empty_subtitle else R.string.library_read_empty_subtitle)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(80.dp))
        Icon(
            painter = painterResource(if (later) R.drawable.ic_bookmark else R.drawable.ic_bookmark_filled),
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
    val markReadLabel = stringResource(R.string.library_mark_read)
    val removeLabel = stringResource(R.string.library_remove)
    val listState = rememberLazyListState()
    val isLater = state.tab == LibraryTab.LATER
    val hint = stringResource(if (isLater) R.string.library_hint_later else R.string.library_hint_read)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
    ) {
        itemsIndexed(state.cards, key = { _, card -> "${state.tab}-${card.story.id}" }) { index, card ->
            val canMarkRead = isLater
            val a11yActions =
                buildList {
                    if (canMarkRead) {
                        add(
                            CustomAccessibilityAction(markReadLabel) {
                                actions.onMarkRead(card.story)
                                true
                            },
                        )
                    }
                    add(
                        CustomAccessibilityAction(removeLabel) {
                            actions.onRemove(card.story)
                            true
                        },
                    )
                }
            SwipeableCard(
                card = card,
                index = index,
                nowEpochSec = state.nowEpochSec,
                canMarkRead = canMarkRead,
                actions = actions,
                modifier = Modifier.animateItem().semantics { customActions = a11yActions },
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
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LibraryScreenPreview() {
    Code7Theme(dynamicColor = false) { LibraryScreen(previewState(), LibraryActions()) }
}

@Preview(name = "Empty light", showBackground = true)
@Preview(name = "Empty dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LibraryScreenEmptyPreview() {
    Code7Theme(dynamicColor = false) { LibraryScreen(previewState(empty = true), LibraryActions()) }
}

@Preview(name = "Clear dialog light", showBackground = true)
@Preview(name = "Clear dialog dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LibraryScreenClearPreview() {
    Code7Theme(dynamicColor = false) {
        LibraryScreen(previewState(tab = LibraryTab.READ, confirmingClear = true), LibraryActions())
    }
}
