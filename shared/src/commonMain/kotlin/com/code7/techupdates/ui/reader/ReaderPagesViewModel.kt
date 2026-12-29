package com.code7.techupdates.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.local.SwipeHintSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * What the pages of one reader have in common: which one is settled, loading ahead, and the hint. It outlives a
 * rotation, so none of these starts again then. The pages themselves are [ReaderViewModel]s.
 */
internal class ReaderPagesViewModel(
    order: List<String>,
    opened: String,
    private val loadAhead: LoadAhead,
    private val hintSettings: SwipeHintSettings,
) : ViewModel() {
    private var settledPage: ReaderViewModel? = null
    private var loadJob: Job? = null
    private val hint = MutableStateFlow(false)
    private val cached = MutableStateFlow<String?>(null)

    /** "Swipe left for the next article" is up. */
    val showHint: StateFlow<Boolean> = hint.asStateFlow()

    /** The story whose text was loaded ahead last: its page, if there is one already, looks for it again. */
    val loadedAhead: StateFlow<String?> = cached.asStateFlow()

    init {
        if (order.last() != opened) viewModelScope.launch { hintOnceEver() }
    }

    /** The page of [storyId] has come to rest on screen. Again for the same page (a rotation) it does nothing. */
    fun onSettled(
        storyId: String,
        page: ReaderViewModel,
    ) {
        if (settledPage !== page) {
            if (settledPage != null) onSwipe()
            settledPage?.onLeft()
            settledPage = page
            loadJob?.cancel()
            loadJob = null
            loadAhead.onSettled(storyId)
        }
        page.onSettled()
    }

    /** What the settled page shows. */
    fun onBody(body: ReaderBody) {
        if (body is ReaderBody.Ready && body.note == ReaderNote.RATE_LIMITED) loadAhead.onRateLimited()
        if (body.canBeFinished && loadJob == null) {
            loadJob = viewModelScope.launch { loadAhead.run()?.let { cached.value = it } }
        }
    }

    /** The reader is being swiped: nobody needs the hint any more. */
    fun onSwipe() {
        hint.value = false
    }

    private suspend fun hintOnceEver() {
        if (hintSettings.swipeHintSeen.first()) return
        hint.value = true
        hintSettings.setSwipeHintSeen()
        delay(HINT_MILLIS)
        hint.value = false
    }

    companion object {
        const val HINT_MILLIS = 5_000L

        /** For a reader opened on [opened] that swipes between the stories of [order]. */
        fun factoryFor(
            order: List<String>,
            opened: String,
        ) = viewModelFactory {
            initializer {
                val container = AppGraph.container
                val stories =
                    LocalStories(
                        container.storyRepository,
                        container.libraryRepository,
                        container.feedStories,
                        container.sourceSettings,
                    )
                val loadAhead =
                    LoadAhead(
                        order = order,
                        opened = opened,
                        allowed = loadAheadAllowed(container.settings.backgroundFetch, container.networkStatus),
                    ) { id ->
                        // Nothing to fetch for a self post, or for a story that is no longer on the device.
                        val url = stories.find(id)?.takeIf { it.opensInReader }?.originalUrl
                        if (url == null) Result.success(Unit) else container.articleRepository.prefetch(url)
                    }
                ReaderPagesViewModel(order, opened, loadAhead, container.settings)
            }
        }
    }
}
