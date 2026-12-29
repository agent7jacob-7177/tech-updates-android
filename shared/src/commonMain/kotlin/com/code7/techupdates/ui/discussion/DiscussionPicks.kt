package com.code7.techupdates.ui.discussion

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.ui.reader.ShowLastArticle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The story each of News, For you and Library has picked for the discussion panel, by route. It lives in the News
 * back stack entry's store like the other view models the shell shares, so a pick survives the reader, switching
 * between the tabs and turning between the phone layout and the wide one.
 */
class DiscussionPicksViewModel : ViewModel() {
    private val state = MutableStateFlow<Map<String, String>>(emptyMap())

    val picks: StateFlow<Map<String, String>> = state.asStateFlow()

    fun pick(
        route: String,
        storyId: String,
    ) = state.update { it + (route to storyId) }

    /** Back to the empty panel for [route]. */
    fun close(route: String) = state.update { it - route }

    companion object {
        val Factory = viewModelFactory { initializer { DiscussionPicksViewModel() } }
    }
}

/** The list's side of the panel: which story is picked, and how a tap picks one instead of opening a screen. */
@Immutable
class DiscussionPanelHandle(
    val pickedStoryId: String?,
    val onPick: (storyId: String) -> Unit,
    /** True when the discussion is in the sheet at the bottom, which covers part of the list when it opens. */
    val docked: Boolean = false,
    /** Back to the empty panel: a story opened elsewhere must not leave another one's discussion up. */
    val onClear: () -> Unit = {},
)

/**
 * Set around a list that has the panel beside it: its rows show the picked story as selected. Null where there is no
 * panel (phones, Settings), and the rows then carry no selected state at all.
 */
val LocalPickedStory = compositionLocalOf<PickedStory?> { null }

/** [id] is null while nothing is picked; [docked] is true while the discussion is in the sheet below the list. */
@Immutable
data class PickedStory(
    val id: String?,
    val docked: Boolean = false,
)

/**
 * Keeps the picked row of [listState] in view while the discussion is in the sheet: the sheet opens over the bottom
 * of the window and the list ends at its top edge, so a row that was above the sheet's place would be covered. The
 * list follows its own viewport (the sheet opens with an animation, or the window is turned), scrolling down just
 * far enough for the row's bottom edge to stay in it. Without a docked pick nothing happens, and the user's own
 * scrolling is never touched: only a change of the viewport or of the pick moves it. [isRowOf] says whether a lazy
 * item key is the row of a story (the story id itself, by default).
 *
 * Every list with rows of stories calls this, so it is also where the row of the last article is shown when the reader
 * closes ([ShowLastArticle]).
 */
@Composable
fun KeepPickedRowVisible(
    listState: LazyListState,
    isRowOf: (key: Any, storyId: String) -> Boolean = { key, storyId -> key == storyId },
) {
    ShowLastArticle(listState, isRowOf)
    val picked = LocalPickedStory.current?.takeIf { it.docked }?.id ?: return
    val matches by rememberUpdatedState(isRowOf)
    LaunchedEffect(picked, listState) {
        snapshotFlow { listState.layoutInfo.let { it.viewportEndOffset - it.afterContentPadding } }
            .collect { viewportEnd ->
                val row = listState.layoutInfo.visibleItemsInfo.firstOrNull { matches(it.key, picked) }
                val hidden = row?.let { it.offset + it.size - viewportEnd } ?: 0
                // Never further than the row's top edge: a row taller than what is left is shown from its top.
                if (row != null && hidden > 0) listState.scrollBy(minOf(hidden, row.offset.coerceAtLeast(0)).toFloat())
            }
    }
}

/** True for the row of [storyId] in a list with the panel, false for the others; null when there is no panel. */
@Composable
fun isPicked(storyId: String): Boolean? = LocalPickedStory.current?.let { it.id == storyId }

/**
 * Escape on a keyboard calls [onClose] while [enabled] and consumes the key; a child that handles Escape itself (a
 * text field with a popup) has it first. Needs the keyboard focus to be somewhere inside, as every key handler does.
 */
fun Modifier.closeOnEscape(
    enabled: Boolean,
    onClose: () -> Unit,
): Modifier =
    onKeyEvent { event ->
        val escape = event.key == Key.Escape && event.type == KeyEventType.KeyDown
        (escape && enabled).also { if (it) onClose() }
    }
