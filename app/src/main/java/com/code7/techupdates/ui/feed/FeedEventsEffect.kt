package com.code7.techupdates.ui.feed

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import com.code7.techupdates.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Shows the one-off [events] of the feed and of For you as snackbars with Undo. */
@Composable
internal fun FeedEventsEffect(
    events: Flow<FeedEvent>,
    snackbarHostState: SnackbarHostState,
    onUndoLater: (FeedEvent.LaterToggled) -> Unit,
    onUndoRead: (FeedEvent.MarkedRead) -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val undoLater by rememberUpdatedState(onUndoLater)
    val undoRead by rememberUpdatedState(onUndoRead)
    LaunchedEffect(events) {
        events.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val undone =
                    snackbarHostState.showUndo(
                        message = resources.getString(event.messageRes),
                        undoLabel = resources.getString(R.string.feed_undo),
                        icon = event.icon,
                    )
                if (undone) {
                    when (event) {
                        is FeedEvent.LaterToggled -> undoLater(event)
                        is FeedEvent.MarkedRead -> undoRead(event)
                    }
                }
            }
        }
    }
}

@get:StringRes
private val FeedEvent.messageRes: Int
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) R.string.feed_saved_later else R.string.feed_removed_later
            is FeedEvent.MarkedRead -> R.string.swipe_marked_read
        }

@get:DrawableRes
private val FeedEvent.icon: Int
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
            is FeedEvent.MarkedRead -> R.drawable.ic_check
        }
