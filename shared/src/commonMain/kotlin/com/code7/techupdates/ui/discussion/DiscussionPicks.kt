package com.code7.techupdates.ui.discussion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
)

/**
 * Set around a list that has the panel beside it: its rows show the picked story as selected. Null where there is no
 * panel (phones, Settings), and the rows then carry no selected state at all.
 */
val LocalPickedStory = compositionLocalOf<PickedStory?> { null }

/** [id] is null while nothing is picked. */
@Immutable
data class PickedStory(
    val id: String?,
)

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
