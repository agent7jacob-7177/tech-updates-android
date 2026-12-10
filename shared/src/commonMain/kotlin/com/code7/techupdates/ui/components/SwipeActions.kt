package com.code7.techupdates.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_bookmark
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.swipe_mark_read
import com.code7.techupdates.resources.swipe_read_later
import com.code7.techupdates.resources.swipe_remove_later
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import com.code7.techupdates.ui.theme.onSwipeAction
import com.code7.techupdates.ui.theme.readAction
import com.code7.techupdates.ui.theme.saveAction
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** What a swipe does: the background it reveals, and the name TalkBack offers it under. */
data class SwipeAction(
    val label: String,
    val icon: DrawableResource,
    val container: Color,
    val content: Color,
)

internal object Swipe {
    /**
     * Share of the row's width that a slow drag has to cover. Exactly half, because a finger that rests
     * before letting go always settles on the nearer side, whatever the threshold: with any other value
     * the haptic tick would announce an action that then does not happen.
     */
    const val THRESHOLD = 0.5f
}

/**
 * Deliberately not `rememberSwipeToDismissBoxState()`: a lazy list would save the "dismissed" value and
 * restore it when Undo brings the row back, dismissing it again straight away.
 */
@Composable
fun rememberSwipeActionsState(): SwipeToDismissBoxState = remember { swipeActionsState() }

internal fun swipeActionsState() =
    SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * Swipe.THRESHOLD })

/**
 * A list row with an action on a swipe from its start ([startAction]) and from its end ([endAction]);
 * null turns that direction off. The row returns to its place after the action. Both are also custom
 * accessibility actions, handed to the row through [LocalRowActions]: TalkBack only offers the actions
 * of the node it focuses, which is the row and not this wrapper.
 */
@Composable
fun SwipeActions(
    onSwipeStart: () -> Unit,
    onSwipeEnd: () -> Unit,
    startAction: SwipeAction?,
    endAction: SwipeAction?,
    modifier: Modifier = Modifier,
    state: SwipeToDismissBoxState = rememberSwipeActionsState(),
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val swipeStart by rememberUpdatedState(onSwipeStart)
    val swipeEnd by rememberUpdatedState(onSwipeEnd)
    var width by remember { mutableIntStateOf(0) }
    ThresholdTick(state, width = { width })
    val accessibilityActions =
        listOfNotNull(
            startAction?.let { accessibilityAction(it.label) { swipeStart() } },
            endAction?.let { accessibilityAction(it.label) { swipeEnd() } },
        )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.onSizeChanged { width = it.width },
        enableDismissFromStartToEnd = startAction != null,
        enableDismissFromEndToStart = endAction != null,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> swipeStart()
                SwipeToDismissBoxValue.EndToStart -> swipeEnd()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch {
                if (reduceMotion) state.snapTo(SwipeToDismissBoxValue.Settled) else state.reset()
            }
        },
        backgroundContent = {
            val direction = state.dismissDirection
            // Kept for the whole swipe: the action may change its own label ("Read later" becomes
            // "Remove from Read later") while the row is still on its way back.
            val action =
                remember(direction) {
                    when (direction) {
                        SwipeToDismissBoxValue.StartToEnd -> startAction
                        SwipeToDismissBoxValue.EndToStart -> endAction
                        SwipeToDismissBoxValue.Settled -> null
                    }
                }
            if (action != null) SwipeBackground(action, atStart = direction == SwipeToDismissBoxValue.StartToEnd)
        },
        content = { CompositionLocalProvider(LocalRowActions provides accessibilityActions) { content() } },
    )
}

/** The swipe actions of the row being composed, for the row to put on its own (focusable) node. */
val LocalRowActions = compositionLocalOf<List<CustomAccessibilityAction>> { emptyList() }

private fun accessibilityAction(
    label: String,
    onAction: () -> Unit,
) = CustomAccessibilityAction(label) {
    onAction()
    true
}

/** A haptic tick each time the row passes the point from which letting go performs the action. */
@Composable
private fun ThresholdTick(
    state: SwipeToDismissBoxState,
    width: () -> Int,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state, haptics) {
        snapshotFlow {
            // Settled also covers "not laid out yet", when there is no offset to ask for.
            state.dismissDirection != SwipeToDismissBoxValue.Settled &&
                abs(state.requireOffset()) >= width() * Swipe.THRESHOLD
        }.collect { passed ->
            if (passed) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }
}

/** Says nothing to TalkBack: the row's custom actions already have these labels. */
@Composable
private fun SwipeBackground(
    action: SwipeAction,
    atStart: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .background(action.container)
                .padding(horizontal = 20.dp)
                .clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (atStart) Alignment.Start else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (atStart) SwipeIcon(action)
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = action.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!atStart) SwipeIcon(action)
    }
}

@Composable
private fun SwipeIcon(action: SwipeAction) =
    Icon(
        painterResource(action.icon),
        contentDescription = null,
        tint = action.content,
        modifier = Modifier.size(20.dp),
    )

/** Indigo "Read later", or "Remove from Read later" for a story that [isSaved]. */
@Composable
internal fun laterSwipeAction(isSaved: Boolean) =
    SwipeAction(
        label = stringResource(if (isSaved) Res.string.swipe_remove_later else Res.string.swipe_read_later),
        icon = if (isSaved) Res.drawable.ic_bookmark_filled else Res.drawable.ic_bookmark,
        container = MaterialTheme.colorScheme.saveAction,
        content = MaterialTheme.colorScheme.onSwipeAction,
    )

/** Teal "Mark read". */
@Composable
internal fun readSwipeAction() =
    SwipeAction(
        label = stringResource(Res.string.swipe_mark_read),
        icon = Res.drawable.ic_check,
        container = MaterialTheme.colorScheme.readAction,
        content = MaterialTheme.colorScheme.onSwipeAction,
    )

@Preview(name = "Swipe background light", showBackground = true)
@Preview(name = "Swipe background dark", showBackground = true, uiMode = PreviewUiMode.NIGHT)
@Composable
private fun SwipeBackgroundPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.height(72.dp)) { SwipeBackground(laterSwipeAction(isSaved = false), atStart = true) }
                Box(Modifier.height(72.dp)) { SwipeBackground(laterSwipeAction(isSaved = true), atStart = true) }
                Box(Modifier.height(72.dp)) { SwipeBackground(readSwipeAction(), atStart = false) }
            }
        }
    }
}
