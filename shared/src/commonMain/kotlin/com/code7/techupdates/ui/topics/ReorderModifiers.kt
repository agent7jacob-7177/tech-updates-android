package com.code7.techupdates.ui.topics

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.min
import kotlin.math.sign

/** The width of the handle at the start of each row: a touch target. */
internal val HandleWidth = 48.dp

private val ScrollEdge = 72.dp
private val FastestPerSecond = 720.dp

private const val NANOS = 1_000_000_000f

/** A frame that took longer (a hitch) scrolls no further than this: 1/20 s. */
private const val HITCH = 50_000_000L

/** The edges are at most this part of a low screen: 1/4. */
private const val EDGES = 4f

/**
 * For the list whose rows [state] drags by their handles. The gesture is the list's, not a row's, so nothing that
 * happens to a row can end it. It must be a direct child of the scrolling content.
 */
@Composable
internal fun Modifier.dragHandles(
    state: ReorderState,
    onDrop: (Drop) -> Unit,
): Modifier {
    val drop by rememberUpdatedState(onDrop)
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    return onPlaced { state.listTop = it.positionInParent().y.toInt() }
        .pointerInput(state, rightToLeft) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val fromStart = if (rightToLeft) size.width - down.position.x else down.position.x
                if (fromStart > HandleWidth.toPx()) return@awaitEachGesture
                // Before the row and the scrolling see it.
                down.consume()
                state.start(down.position.y)
                try {
                    do {
                        val change =
                            awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        // A cancelled gesture arrives consumed; it is not a drop.
                        val held = change != null && !change.isConsumed
                        val up = change?.changedToUpIgnoreConsumed() == true
                        if (held) {
                            state.drag(change.position.y)
                            change.consume()
                            if (up) state.drop()?.let(drop)
                        }
                    } while (held && !up)
                } finally {
                    state.cancel()
                }
            }
        }
}

/** How far to scroll in a frame of [elapsedNanos] at [perSecond]: a 120 Hz screen is no faster than a 60 Hz one. */
internal fun scrollStep(
    perSecond: Float,
    elapsedNanos: Long,
): Float = perSecond * elapsedNanos.coerceIn(0L, HITCH) / NANOS

/** Scrolls while a dragged row is held at an end of the visible part. */
@Composable
internal fun AutoScroll(
    state: ReorderState,
    scroll: ScrollState,
) {
    val density = LocalDensity.current
    LaunchedEffect(state, scroll, density) {
        val fastest = with(density) { FastestPerSecond.toPx() }
        val speed = {
            val edge = with(density) { ScrollEdge.toPx() }
            state.scrollSpeed(min(edge, scroll.viewportSize / EDGES), fastest)
        }
        // Frames are only asked for while there is something to scroll.
        snapshotFlow { speed() }
            .map { it.sign }
            .distinctUntilChanged()
            .collectLatest { direction ->
                if (direction == 0f) return@collectLatest
                var last = withFrameNanos { it }
                do {
                    val now = withFrameNanos { it }
                    val moved = scroll.scrollBy(scrollStep(speed(), now - last))
                    last = now
                    state.pass()
                } while (moved != 0f)
            }
    }
}
