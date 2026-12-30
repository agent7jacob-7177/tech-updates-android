package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.FeedMix
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.MixInput
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isHackerNews
import com.code7.techupdates.domain.opensInReader
import com.code7.techupdates.domain.safeUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What background prefetch needs from [ArticleRepository] (a seam for fakes in tests). */
interface ArticlePrefetch {
    /** True if the article at [url] is in the persistent cache and still fresh. */
    suspend fun isCached(url: String): Boolean

    /**
     * Fetches the article at [url] into the persistent cache; the failure is returned, not thrown. A rate limit
     * failure can come with a copy stored ([ArticleRepository.prefetch]).
     */
    suspend fun prefetch(url: String): Result<Unit>
}

/** The stories of each site that is on which open in the reader, in the order of [sources]. */
fun readableBySite(
    sources: List<Source>,
    stories: List<Story>,
): List<List<Story>> {
    val bySource = stories.groupBy { it.sourceId }
    return sources
        .filter { it.enabled }
        .map { source -> bySource[source.id].orEmpty().filter { it.opensInReader(source) } }
}

/** Limits of one background prefetch run, in one place. */
object PrefetchPolicy {
    /** Article text is downloaded for this many stories from the top of the Top list. */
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
 * are counted. Stops at the first HTTP 429. Ends with [cleanup].
 *
 * [refreshSources] (task 2491) fetches the feeds of the sources that are on, while the feeds above load. Then
 * [siteStories] gives, per site, the stories that open in the reader, and the [limit] is shared as Top shares its
 * places: one story per source in turn, Hacker News first (task 2616).
 */
class ArticlePrefetcher(
    private val feeds: FeedSource,
    private val articles: ArticlePrefetch,
    private val readIds: suspend () -> Set<String>,
    private val cleanup: suspend () -> Unit,
    private val limit: Int = PrefetchPolicy.TOP_STORIES,
    private val pauseMillis: Long = PrefetchPolicy.PAUSE_MILLIS,
    private val hiddenSites: suspend () -> List<String> = { emptyList() },
    /** One list per site that is on, in source order, only stories that open in the reader. */
    private val siteStories: suspend () -> List<List<Story>> = { emptyList() },
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    private val refreshSources: suspend () -> Unit = {},
) {
    suspend fun run(): PrefetchOutcome {
        val outcome =
            coroutineScope {
                val refreshed = launch { refreshSourcesSafely() }
                fetchTopStories(refreshed)
            }
        cleanup()
        return outcome
    }

    /** A feed that cannot be refreshed is no reason to fail the run. */
    private suspend fun refreshSourcesSafely() {
        runCatching { refreshSources() }.onFailure { if (it is CancellationException) throw it }
    }

    private suspend fun fetchTopStories(refreshed: Job): PrefetchOutcome {
        val top = feeds.feed(FeedQuery(FeedType.TOP), forceRefresh = true).getOrNull()?.takeUnless { it.offline }
        if (top != null) {
            FeedType.entries.filter { it != FeedType.TOP }.forEach { feeds.feed(FeedQuery(it), forceRefresh = true) }
        }

        refreshed.join()
        val hidden = hiddenSites()
        val sites = siteStories().map { site -> site.filterNot { isOnHiddenSite(it.url, hidden) } }
        if (top == null && sites.all { it.isEmpty() }) return PrefetchOutcome.FeedUnavailable
        val hackerNews =
            top?.stories.orEmpty().filter { isHackerNews(it.id) && !isOnHiddenSite(it.url, hidden) }

        val read = readIds()
        val candidates =
            FeedMix
                .mix(MixInput(FeedType.TOP, listOf(hackerNews), hasMore = false, sites, nowEpochSec()), ::addressKey)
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

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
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
