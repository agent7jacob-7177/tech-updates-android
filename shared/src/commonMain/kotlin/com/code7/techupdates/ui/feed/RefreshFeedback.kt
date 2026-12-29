package com.code7.techupdates.ui.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * What a refresh or Retry that the user asked for ends with: [FeedbackEvent.FAILED], [FeedbackEvent.REFRESHED]
 * when a pull brought a story the list did not have, or nothing. [before] is null when the list was still loading
 * as the user asked: a first load is silent.
 */
internal fun refreshFeedback(
    before: Set<String>?,
    after: Set<String>,
    failed: Boolean,
    pulled: Boolean,
): FeedbackEvent? =
    when {
        failed -> FeedbackEvent.FAILED
        pulled && before != null && !before.containsAll(after) -> FeedbackEvent.REFRESHED
        else -> null
    }

/**
 * Reports how the last request the user made ended. Nothing is kept for later: with no screen listening the
 * answer is dropped, and a request that was cancelled or replaced by another has none.
 */
internal class RequestReport(
    private val scope: CoroutineScope,
) {
    private val outcomes = MutableSharedFlow<FeedbackEvent>(extraBufferCapacity = 1)
    private var waiting: Job? = null

    val feedback: Flow<FeedbackEvent> = outcomes

    /** Waits for [requests], then reports what [outcome] says. */
    fun watch(
        requests: List<Job>,
        outcome: suspend () -> FeedbackEvent?,
    ) {
        waiting?.cancel()
        waiting =
            scope.launch {
                requests.joinAll()
                if (requests.none { it.isCancelled }) outcome()?.let { outcomes.emit(it) }
            }
    }
}

/** Plays what a view model reports in [events]. */
@Composable
internal fun RequestFeedbackEffect(events: Flow<FeedbackEvent>) {
    val feedback by rememberUpdatedState(LocalTouchFeedback.current)
    LaunchedEffect(events) { events.collect { feedback.play(it) } }
}
