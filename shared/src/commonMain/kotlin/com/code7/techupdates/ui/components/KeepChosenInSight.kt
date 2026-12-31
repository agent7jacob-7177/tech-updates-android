package com.code7.techupdates.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.first

/**
 * Moves a row of chips so that the chosen one, at [index], is wholly in sight, [margin] clear of the row's end. Only
 * when [choice] (what is chosen, and its place) is another one than before: a row the user moves stays where they
 * leave it, also over a visit to another screen. A null [choice] is not known yet.
 */
@Composable
internal fun KeepChosenInSight(
    state: LazyListState,
    choice: String?,
    index: Int,
    margin: Dp,
) {
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    val currentIndex by rememberUpdatedState(index)
    val reduceMotion = rememberReduceMotion()
    val clear = with(LocalDensity.current) { margin.roundToPx() }
    LaunchedEffect(state, choice) {
        if (choice == null || choice == shown) return@LaunchedEffect
        snapshotFlow { state.layoutInfo.totalItemsCount }.first { it > currentIndex }
        if (state.chosen(currentIndex) == null) state.scrollToItem(currentIndex)
        val chip = state.chosen(currentIndex) ?: return@LaunchedEffect
        val past = chip.offset + chip.size - (state.layoutInfo.viewportEndOffset - clear)
        val distance = if (chip.offset < 0) chip.offset else past.coerceIn(0, chip.offset)
        when {
            distance == 0 -> Unit
            shown == null || reduceMotion -> state.scrollBy(distance.toFloat())
            else -> state.animateScrollBy(distance.toFloat())
        }
        shown = choice
    }
}

private fun LazyListState.chosen(index: Int) = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
