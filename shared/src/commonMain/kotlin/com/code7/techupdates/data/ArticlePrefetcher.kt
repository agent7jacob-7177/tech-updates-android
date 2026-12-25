package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.isHackerNews
import com.code7.techupdates.domain.safeUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What background prefetch needs from [ArticleRepository] (a seam for fakes in tests). */
interface ArticlePrefetch {
    /** True if the article at [url] is in the persistent cache and still fresh. */
    suspend fun isCached(url: String): Boolean

    /** Fetches the article at [url] into the persistent cache; the failure is returned, not thrown. */
    suspend fun prefetch(url: String): Result<Unit>
}

/** Limits of one background prefetch run, in one place. */
object PrefetchPolicy {
    /** Article text is downloaded for this many stories from the top of the Top feed. */
    const val TOP_STORIES = 30

    /** Pause between two reader requests, to stay well inside the free Jina reader's rate limit. */
    const val PAUSE_MILLIS = 1_500L

    /** A run stops after this many network or server failures in a row (the reader is unreachable). */
    const val MAX_CONSECUTIVE_FAILURES = 3
}

/** How a prefetch run ended. */
sealed interface PrefetchOutcome {
    /** The run finished (or gave up after [PrefetchPolicy.MAX_CONSECUTIVE_FAILURES]). */
    data class Done(
        val fetched: Int,
        val skipped: Int,
        val failed: Int,
    ) : PrefetchOutcome

    /** The reader answered HTTP 429; the run stopped. [retryAfterMillis] is its `Retry-After`, if any. */
    data class RateLimited(
        val fetched: Int,
        val retryAfterMillis: Long?,
    ) : PrefetchOutcome

    /** The Top feed could not be loaded from the network; nothing was fetched. */
    data object FeedUnavailable : PrefetchOutcome
}

/**
 * One background prefetch run (#332): refreshes the three live feeds (which also refreshes their saved
 * offline copies), then downloads the reader copy of the top [limit] Top stories into the persistent
 * article cache, one request at a time with [pauseMillis] between requests. Stories without a web link,
 * already read, or already cached are skipped. Stories on [hiddenSites] are left out before the top [limit]
 * are counted, as in the lists. Stops at the first HTTP 429. Ends with [cleanup].
 *
 * [refreshSources] (task 2491) fetches the feeds of the sources that are on, while the above runs, so that
 * neither waits for the other. Only Hacker News stories have their articles downloaded, never a feed's.
 */
class ArticlePrefetcher(
    private val feeds: FeedSource,
    private val articles: ArticlePrefetch,
    private val readIds: suspend () -> Set<String>,
    private val cleanup: suspend () -> Unit,
    private val limit: Int = PrefetchPolicy.TOP_STORIES,
    private val pauseMillis: Long = PrefetchPolicy.PAUSE_MILLIS,
    private val hiddenSites: suspend () -> List<String> = { emptyList() },
    private val refreshSources: suspend () -> Unit = {},
) {
    suspend fun run(): PrefetchOutcome {
        val outcome =
            coroutineScope {
                launch { refreshSourcesSafely() }
                fetchTopStories()
            }
        cleanup()
        return outcome
    }

    /** A feed that cannot be refreshed is no reason to fail the run. */
    private suspend fun refreshSourcesSafely() {
        runCatching { refreshSources() }.onFailure { if (it is CancellationException) throw it }
    }

    private suspend fun fetchTopStories(): PrefetchOutcome {
        val top =
            feeds.feed(FeedQuery(FeedType.TOP), forceRefresh = true).getOrNull()?.takeUnless { it.offline }
                ?: return PrefetchOutcome.FeedUnavailable
        FeedType.entries.filter { it != FeedType.TOP }.forEach { feeds.feed(FeedQuery(it), forceRefresh = true) }

        val read = readIds()
        val hidden = hiddenSites()
        val candidates =
            top.stories
                .filter { isHackerNews(it.id) && !isOnHiddenSite(it.url, hidden) }
                .take(limit)
                .map { story -> safeUrl(story.url)?.takeUnless { story.id in read } }
        val toFetch = candidates.filterNotNull().filterNot { articles.isCached(it) }
        val tally = Tally(skipped = candidates.size - toFetch.size)
        var rateLimit: ReaderException? = null
        for ((i, url) in toFetch.withIndex()) {
            if (i > 0) delay(pauseMillis)
            val error = articles.prefetch(url).exceptionOrNull()
            rateLimit = (error as? ReaderException)?.takeIf { it.failure == ReaderFailure.RATE_LIMITED }
            if (rateLimit != null || !tally.record(error)) break
        }
        return rateLimit?.let { PrefetchOutcome.RateLimited(tally.fetched, it.retryAfterMillis) }
            ?: PrefetchOutcome.Done(tally.fetched, tally.skipped, tally.failed)
    }

    private class Tally(
        val skipped: Int,
    ) {
        var fetched = 0
        var failed = 0
        private var failuresInARow = 0

        /** Counts one request's result; false when the reader looks unreachable and the run should stop. */
        fun record(error: Throwable?): Boolean {
            if (error == null) {
                fetched++
                failuresInARow = 0
            } else {
                failed++
                failuresInARow = if (error.isSiteSpecific()) 0 else failuresInARow + 1
            }
            return failuresInARow < PrefetchPolicy.MAX_CONSECUTIVE_FAILURES
        }

        /** The site refused a reader copy or had no text: says nothing about the reader service itself. */
        private fun Throwable.isSiteSpecific() =
            this is ReaderException && (failure == ReaderFailure.BLOCKED || failure == ReaderFailure.EMPTY)
    }
}
