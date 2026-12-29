package com.code7.techupdates.ui.feed

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_removed_later
import com.code7.techupdates.resources.feed_saved_later
import com.code7.techupdates.resources.feed_undo
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.swipe_marked_read
import com.code7.techupdates.ui.common.rememberPlatformActions
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Shows the one-off [events] of the feed and of For you as snackbars with Undo. */
@Composable
internal fun FeedEventsEffect(
    events: Flow<FeedEvent>,
    snackbarHostState: SnackbarHostState,
    onUndoLater: (FeedEvent.LaterToggled) -> Unit,
    onUndoRead: (FeedEvent.MarkedRead) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val undoLater by rememberUpdatedState(onUndoLater)
    val undoRead by rememberUpdatedState(onUndoRead)
    val feedback by rememberUpdatedState(LocalTouchFeedback.current)
    LaunchedEffect(events) {
        events.collect { event ->
            // Here, so that the sound tells what was really saved or marked.
            event.sound?.let(feedback::play)
            snackbarHostState.currentSnackbarData?.dismiss()
            scope.launch {
                val undone =
                    snackbarHostState.showUndo(
                        message = getString(event.messageRes),
                        undoLabel = getString(Res.string.feed_undo),
                        icon = event.icon,
                    )
                if (undone) {
                    feedback.play(event.undoSound)
                    when (event) {
                        is FeedEvent.LaterToggled -> undoLater(event)
                        is FeedEvent.MarkedRead -> undoRead(event)
                    }
                }
            }
        }
    }
}

private val FeedEvent.sound: FeedbackEvent?
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) FeedbackEvent.SAVED else FeedbackEvent.UNSAVED
            is FeedEvent.MarkedRead -> FeedbackEvent.READ.takeUnless { fromReader }
        }

private val FeedEvent.undoSound: FeedbackEvent
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) FeedbackEvent.UNSAVED else FeedbackEvent.SAVED
            is FeedEvent.MarkedRead -> FeedbackEvent.SELECT
        }

private val FeedEvent.messageRes: StringResource
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) Res.string.feed_saved_later else Res.string.feed_removed_later
            is FeedEvent.MarkedRead -> Res.string.swipe_marked_read
        }

private val FeedEvent.icon: DrawableResource
    get() =
        when (this) {
            is FeedEvent.LaterToggled -> if (saved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark
            is FeedEvent.MarkedRead -> Res.drawable.ic_check
        }
