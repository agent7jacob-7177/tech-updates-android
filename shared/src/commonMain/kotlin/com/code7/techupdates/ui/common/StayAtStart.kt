package com.code7.techupdates.ui.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

/**
 * A lazy list keeps its first visible item in place when items appear before it, so what arrives after the first
 * frame would sit out of sight. This keeps a list that is at its start there when [firstKey] changes.
 */
@Composable
internal fun StayAtStart(
    state: LazyListState,
    firstKey: Any?,
) {
    val last = remember(state) { arrayOf(firstKey) }
    if (last[0] == firstKey) return
    last[0] = firstKey
    // Read without observing: a scroll must not recompose the caller.
    Snapshot.withoutReadObservation {
        if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) state.requestScrollToItem(0)
    }
}
