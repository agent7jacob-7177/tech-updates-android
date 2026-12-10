package com.code7.techupdates.ui.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.ic_check
import com.code7.techupdates.resources.ic_close
import com.code7.techupdates.resources.reader_end_pull_close
import com.code7.techupdates.resources.reader_end_pull_read
import com.code7.techupdates.resources.reader_end_release_close
import com.code7.techupdates.resources.reader_end_release_read
import com.code7.techupdates.resources.reader_mark_read_close
import com.code7.techupdates.ui.components.rememberReduceMotion
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.PreviewUiMode
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min

internal object EndPull {
    /** How far the finger travels past the end, after [RESISTANCE], before letting go closes the reader. */
    val Threshold = 96.dp

    /** The pull moves at this fraction of the finger, so it feels like stretching past the end. */
    const val RESISTANCE = 0.5f

    /** The pull stops growing here (as a fraction of [Threshold]). */
    const val MAX_PROGRESS = 1.25f

    /** How much of the pull the article follows, to make room for the affordance. */
    const val CONTENT_SHIFT = 0.5f

    /** The affordance grows from this scale to full size as the pull reaches the threshold. */
    const val MIN_SCALE = 0.6f
}

/**
 * How far the reader has been pulled up past its end: 0 at rest, 1 at the threshold (letting go
 * then marks the story read and closes the reader), up to [EndPull.MAX_PROGRESS].
 */
@Stable
class EndPullState(
    initialProgress: Float = 0f,
) {
    var progress by mutableFloatStateOf(initialProgress)
        internal set

    val armed: Boolean get() = progress >= 1f

    /** Set at each finger down: only a drag that starts with the article already at its end pulls. */
    internal var startedAtEnd = false
}

/**
 * The end-of-article gesture (#333) for a [scrollState]-driven column inside this modifier. Only a
 * drag that starts at the end pulls; flings never do (their deltas are not user input). Letting go
 * past the threshold calls [onRelease]. While [enabled] is false nothing is pulled.
 */
@Composable
internal fun Modifier.endPull(
    state: EndPullState,
    scrollState: ScrollState,
    enabled: Boolean,
    onRelease: () -> Unit,
): Modifier {
    val thresholdPx = with(LocalDensity.current) { EndPull.Threshold.toPx() }
    val reduceMotion = rememberReduceMotion()
    val currentEnabled by rememberUpdatedState(enabled)
    val release by rememberUpdatedState(onRelease)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state, haptics) {
        snapshotFlow { state.armed }.collect { armed ->
            if (armed) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }
    val connection =
        remember(state, scrollState, thresholdPx, reduceMotion) {
            EndPullConnection(
                state = state,
                thresholdPx = thresholdPx,
                enabled = { currentEnabled },
                onRelease = { release() },
                settle = {
                    if (reduceMotion) {
                        state.progress = 0f
                    } else {
                        Animatable(state.progress).animateTo(0f, spring()) { state.progress = value }
                    }
                },
            )
        }
    return this
        .pointerInput(state, scrollState) {
            awaitEachGesture {
                // Initial pass: look at the down without taking it from the scrolling column.
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                state.startedAtEnd = !scrollState.canScrollForward
            }
        }.nestedScroll(connection)
}

private class EndPullConnection(
    private val state: EndPullState,
    private val thresholdPx: Float,
    private val enabled: () -> Boolean,
    private val onRelease: () -> Unit,
    private val settle: suspend () -> Unit,
) : NestedScrollConnection {
    private val pullPerPx = EndPull.RESISTANCE / thresholdPx

    /** Dragging back down undoes the pull before the article scrolls. */
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || state.progress <= 0f || available.y <= 0f) return Offset.Zero
        val used = min(available.y, state.progress / pullPerPx)
        state.progress = (state.progress - used * pullPerPx).coerceAtLeast(0f)
        return Offset(0f, used)
    }

    /** What the article could not scroll (it is at its end) becomes pull. */
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val pulling = source == NestedScrollSource.UserInput && available.y < 0f && state.startedAtEnd
        if (!pulling || !enabled()) return Offset.Zero
        state.progress = (state.progress - available.y * pullPerPx).coerceAtMost(EndPull.MAX_PROGRESS)
        return Offset(0f, available.y)
    }

    /** The finger was lifted (every drag ends with a fling, even at zero velocity). */
    override suspend fun onPreFling(available: Velocity): Velocity {
        state.startedAtEnd = false
        if (state.progress <= 0f) return Velocity.Zero
        val fire = state.armed && enabled()
        if (fire) onRelease()
        settle()
        // The pull took this gesture: no fling of the article afterwards.
        return available
    }
}

/**
 * "Mark read and close", the accessibility twin of the pull. None for a story that is already read:
 * Back closes it just the same.
 */
@Composable
internal fun markReadAndCloseActions(
    isRead: Boolean,
    onMarkReadAndClose: () -> Unit,
): List<CustomAccessibilityAction> {
    if (isRead) return emptyList()
    val label = stringResource(Res.string.reader_mark_read_close)
    return listOf(
        CustomAccessibilityAction(label) {
            onMarkReadAndClose()
            true
        },
    )
}

/** How far the article moves up while pulled, in px. */
internal fun EndPullState.contentShift(thresholdPx: Float): Float =
    min(progress, 1f) * thresholdPx * EndPull.CONTENT_SHIFT

/**
 * "Release to mark read": grows with the pull and fills in once letting go will act. For a story that
 * is already read it says "Release to close". Under reduce-motion it is shown at full size at once.
 */
@Composable
internal fun EndPullIndicator(
    state: EndPullState,
    isRead: Boolean,
    modifier: Modifier = Modifier,
) {
    if (state.progress <= 0f) return
    val reduceMotion = rememberReduceMotion()
    val colors = MaterialTheme.colorScheme
    val armed = state.armed
    val label =
        stringResource(
            when {
                isRead && armed -> Res.string.reader_end_release_close
                isRead -> Res.string.reader_end_pull_close
                armed -> Res.string.reader_end_release_read
                else -> Res.string.reader_end_pull_read
            },
        )
    Surface(
        modifier =
            modifier
                .graphicsLayer {
                    if (!reduceMotion) {
                        val grown = min(state.progress, 1f)
                        val scale = EndPull.MIN_SCALE + (1f - EndPull.MIN_SCALE) * grown
                        scaleX = scale
                        scaleY = scale
                        alpha = grown
                    }
                }.semantics { liveRegion = LiveRegionMode.Polite },
        shape = CircleShape,
        color = if (armed) colors.primary else colors.surfaceContainer,
        contentColor = if (armed) colors.onPrimary else colors.onSurface,
        border = if (armed) null else BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (isRead) Res.drawable.ic_close else Res.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private object PreviewPull {
    const val MID = 0.6f
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = PreviewUiMode.NIGHT)
@Composable
private fun EndPullIndicatorPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box { EndPullIndicator(remember { EndPullState(PreviewPull.MID) }, isRead = false) }
                Box { EndPullIndicator(remember { EndPullState(1f) }, isRead = false) }
            }
        }
    }
}
