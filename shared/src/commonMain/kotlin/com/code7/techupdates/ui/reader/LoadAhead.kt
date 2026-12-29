package com.code7.techupdates.ui.reader

import com.code7.techupdates.data.NetworkStatus
import com.code7.techupdates.data.local.BackgroundFetchPrefs
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * When the text of the next article is fetched before anybody asks for it: [DELAY_MILLIS] after a page settled with
 * its text shown, in the direction of the last swipe (at first: forward), one request at a time, only while [allowed],
 * and never again in this reader once the reader service answered HTTP 429.
 *
 * [order] is what the reader swipes between, [fetch] puts the text of a story in the article cache.
 */
internal class LoadAhead(
    private val order: List<String>,
    opened: String,
    private val allowed: Flow<Boolean>,
    private val fetch: suspend (storyId: String) -> Result<Unit>,
) {
    private var page = order.indexOf(opened)
    private var step = 1
    private var stopped = false
    private val oneAtATime = Mutex()

    /** The page of [storyId] has come to rest. */
    fun onSettled(storyId: String) {
        val now = order.indexOf(storyId)
        if (now != page) step = if (now > page) 1 else -1
        page = now
    }

    /** HTTP 429, for this class's own request or a page's. */
    fun onRateLimited() {
        stopped = true
    }

    /**
     * To be called when the settled page shows its text, and cancelled when another page settles. The id of the story
     * whose text is now cached; null when none was fetched.
     */
    suspend fun run(): String? {
        val next = order.getOrNull(page + step)
        if (next == null || stopped || !allowedAfterDelay()) return null
        return oneAtATime.withLock {
            val result = if (stopped) null else fetch(next)
            val error = result?.exceptionOrNull() as? ReaderException
            if (error?.failure == ReaderFailure.RATE_LIMITED) onRateLimited()
            next.takeIf { result?.isSuccess == true }
        }
    }

    /** Watches [allowed] during the delay: a network's first answer can be a "no" until the platform has reported. */
    private suspend fun allowedAfterDelay(): Boolean =
        coroutineScope {
            val latest = MutableStateFlow(false)
            val watching = launch { allowed.collect { latest.value = it } }
            delay(DELAY_MILLIS)
            watching.cancel()
            latest.value
        }

    companion object {
        const val DELAY_MILLIS = 2_000L
    }
}

/** On any network with "Also on mobile data", else while the network is not metered. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun loadAheadAllowed(
    background: Flow<BackgroundFetchPrefs>,
    network: NetworkStatus,
): Flow<Boolean> =
    background
        .flatMapLatest { if (it.onMobileData) flowOf(true) else network.unmetered }
        .distinctUntilChanged()
