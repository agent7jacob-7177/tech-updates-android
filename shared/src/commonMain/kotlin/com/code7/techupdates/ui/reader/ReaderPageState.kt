package com.code7.techupdates.ui.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.CustomAccessibilityAction
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How a page stands among the others. A reader of one story has one page, and it is [settled]. */
internal data class PagePlace(
    /** The page that rests on screen: it alone can be finished and carries the test tags. */
    val settled: Boolean = true,
    /** The article rises in the first time; pages that are swiped in are simply there. */
    val risesIn: Boolean = true,
    /** "Next article" and "Previous article". */
    val pageActions: List<CustomAccessibilityAction> = emptyList(),
)

/** What a page of the reader has for itself: its scroll position, its two pulls and where its end is. */
@Stable
internal class ReaderPageState(
    private val keptScroll: KeptScroll,
    val endPull: EndPullState,
    val topPull: TopPullState,
) {
    val scroll: ScrollState get() = keptScroll.scroll

    /** The top of the end block, in root coordinates. */
    var endTop by mutableFloatStateOf(Float.MAX_VALUE)

    val progress: Float get() = readingProgress(scroll.value, scroll.maxValue)
}

@Composable
internal fun rememberReaderPageState(
    endPull: EndPullState = remember { EndPullState() },
    topPull: TopPullState = remember { TopPullState() },
): ReaderPageState {
    val scroll = rememberSaveable(saver = KeptScroll.Saver) { KeptScroll(0) }
    LaunchedEffect(scroll) { scroll.restore() }
    return remember(scroll, endPull, topPull) { ReaderPageState(scroll, endPull, topPull) }
}

/**
 * A scroll position that survives leaving the screen. The article's text and pictures come back a little after its
 * page does, and a plain [ScrollState] forgets how far down it was as soon as the page is too short for it. This one
 * goes back there as the page grows, until it has arrived or the reader scrolls.
 */
@Stable
internal class KeptScroll(
    private val target: Int,
) {
    val scroll = ScrollState(target)
    private var restoring = target > 0

    suspend fun restore() {
        if (!restoring) return
        coroutineScope {
            val growing =
                launch {
                    snapshotFlow { scroll.maxValue }.filter { it != Int.MAX_VALUE }.first { max ->
                        scroll.scrollTo(minOf(target, max))
                        max >= target
                    }
                }
            val touched =
                launch {
                    scroll.interactionSource.interactions.first { it is DragInteraction.Start }
                    growing.cancel()
                }
            growing.join()
            touched.cancel()
        }
        restoring = false
    }

    companion object {
        val Saver =
            Saver<KeptScroll, Int>(
                save = { if (it.restoring) it.target else it.scroll.value },
                restore = { KeptScroll(it) },
            )
    }
}
