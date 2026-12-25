package com.code7.techupdates.data

import com.code7.techupdates.data.remote.FeedEntry
import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.FeedLimits
import com.code7.techupdates.data.remote.FeedParser
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.ParsedFeed
import com.code7.techupdates.data.remote.XmlFeedParser
import com.code7.techupdates.data.remote.decodeFeedBytes
import com.code7.techupdates.data.remote.hostOf
import com.code7.techupdates.data.remote.isPublicHost
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.customSourceId
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.feedStoryId
import io.ktor.util.collections.ConcurrentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [SourceDiscovery] as docs/SOURCES_PLAN.md orders it: the address itself if it is a feed, else the feeds the
 * page names, else the usual feed addresses. Pages are never scraped for stories.
 */
class SourceDiscoveryService(
    private val fetcher: FeedFetcher,
    private val parser: FeedParser = XmlFeedParser(),
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    /** Where pages and feeds are parsed: never the main thread. */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : SourceDiscovery {
    /** Hosts that asked to be left alone, and until when. */
    private val waiting = ConcurrentMap<String, Long>()

    override suspend fun discover(input: String): Discovery {
        val address = websiteAddress(input) ?: return Discovery.InvalidAddress
        return runCatching {
            withContext(dispatcher) {
                withTimeoutOrNull(TOTAL_TIMEOUT_MILLIS) { search(address) }
                    ?: Discovery.Failed(FeedFailure.TIMEOUT)
            }
        }.getOrElse { if (it is CancellationException) throw it else Discovery.Failed(FeedFailure.NETWORK) }
    }

    private sealed interface Attempt {
        /** A feed with stories, or an answer that ends the search. */
        class Done(
            val result: Discovery,
        ) : Attempt

        /** A feed, but with nothing the app can list. */
        data object EmptyFeed : Attempt

        /** An answer that is not a feed. */
        class Page(
            val response: FeedResponse.Fetched,
        ) : Attempt

        class Failed(
            val reason: FeedFailure,
        ) : Attempt
    }

    private suspend fun search(address: String): Discovery {
        val host = domainOf(address)
        return when (val first = attempt(address, page = null)) {
            is Attempt.Done -> {
                first.result
            }

            Attempt.EmptyFeed -> {
                Discovery.NoFeed(host, unusableFeed = true)
            }

            is Attempt.Page -> {
                val page = first.response
                val html = decodeFeedBytes(page.body, page.contentType)
                tryFeeds(host, address, page.url, advertisedFeeds(html, page.url), failure = null)
            }

            is Attempt.Failed -> {
                // An error page or a huge one says nothing about the usual addresses; no answer at all does.
                if (first.reason == FeedFailure.HTTP_STATUS || first.reason == FeedFailure.TOO_LARGE) {
                    tryFeeds(host, address, address, emptyList(), first.reason)
                } else {
                    Discovery.Failed(first.reason)
                }
            }
        }
    }

    /** The [advertised] feeds, then the usual addresses; [failure] is how the address itself failed. */
    private suspend fun tryFeeds(
        host: String,
        address: String,
        pageUrl: String,
        advertised: List<String>,
        failure: FeedFailure?,
    ): Discovery {
        var emptyFeed = false
        var result: Discovery? = null
        val candidates = ((advertised + commonFeedAddresses(pageUrl)).distinct() - address).iterator()
        while (result == null && candidates.hasNext()) {
            val next = attempt(candidates.next(), pageUrl)
            if (next is Attempt.Done) result = next.result
            if (next == Attempt.EmptyFeed) emptyFeed = true
        }
        return result ?: when {
            emptyFeed -> Discovery.NoFeed(host, unusableFeed = true)
            failure != null -> Discovery.Failed(failure)
            else -> Discovery.NoFeed(host)
        }
    }

    /** [page] is the page that led to [url], null for the address asked for. */
    private suspend fun attempt(
        url: String,
        page: String?,
    ): Attempt {
        val host = hostOf(url)
        val now = nowEpochSec()
        val until = waiting[host]
        if (until != null && until > now) return Attempt.Done(Discovery.RateLimited(until - now))
        return when (val response = fetcher.fetch(url)) {
            is FeedResponse.Fetched -> {
                val feed = parser.parse(response.body, response.contentType, response.url)
                when {
                    feed == null -> Attempt.Page(response)
                    feed.entries.isEmpty() -> Attempt.EmptyFeed
                    else -> Attempt.Done(found(response.url, feed, page))
                }
            }

            is FeedResponse.RateLimited -> {
                response.retryAfterSec?.let {
                    waiting[host] = now + it.coerceIn(0, FeedLimits.MAX_RETRY_AFTER_SEC)
                }
                Attempt.Done(Discovery.RateLimited(response.retryAfterSec))
            }

            is FeedResponse.Failed -> {
                Attempt.Failed(response.reason)
            }

            // Nothing was sent to compare with.
            FeedResponse.NotModified -> {
                Attempt.Failed(FeedFailure.HTTP_STATUS)
            }
        }
    }

    private fun found(
        feedUrl: String,
        feed: ParsedFeed,
        page: String?,
    ): Discovery.Found {
        val id = customSourceId(feedUrl)
        // The feed's own site link may name any site: it counts only when it is on the host we were led to.
        val home = originOf(page ?: feedUrl)
        val named = feed.siteUrl?.takeIf { isPublicHost(hostOf(it)) }
        val siteUrl = named?.takeIf { page == null || domainOf(it) == domainOf(home) } ?: home
        val source =
            Source(id, sourceName(feed.title, domainOf(siteUrl)), siteUrl, feedUrl, SourceKind.CUSTOM, enabled = true)
        val entries = feed.entries.distinctBy { it.key() }
        return Discovery.Found(
            source,
            storyCount = minOf(entries.size, FeedLimits.MAX_STORIES_PER_SITE),
            latest =
                entries
                    .sortedByDescending { it.publishedAtEpochSec ?: 0 }
                    .take(PREVIEW_STORIES)
                    .map { it.toStory(id) },
        )
    }

    private fun FeedEntry.key() = guid?.takeIf { it.isNotBlank() } ?: link

    /** For the preview only; an entry without a date has the time 0. */
    private fun FeedEntry.toStory(sourceId: String) =
        Story(
            id = feedStoryId(sourceId, key()),
            title = title,
            url = link,
            author = author,
            points = 0,
            numComments = 0,
            createdAtEpochSec = publishedAtEpochSec ?: 0,
            storyText = null,
            sourceId = sourceId,
        )

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val PREVIEW_STORIES = 3

        /** For the whole search; one request has its own limit. */
        const val TOTAL_TIMEOUT_MILLIS = 60_000L
    }
}
