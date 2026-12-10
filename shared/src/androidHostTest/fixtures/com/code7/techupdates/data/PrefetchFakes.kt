package com.code7.techupdates.data

import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.Story

fun prefetchStory(
    id: String,
    url: String? = "https://example.com/$id",
) = Story(id, "Story $id", url, "pg", 10, 3, 1_000L, null)

fun prefetchPage(
    stories: List<Story>,
    offline: Boolean = false,
) = Page(stories, 0, 1, fetchedAtEpochSec = 500L, fromCache = offline, offline = offline)

/** Feeds for background prefetch: [top] for the Top feed, an empty page for the others. */
class PrefetchFeeds(
    var top: Result<Page>,
) : FeedSource {
    val requests = mutableListOf<Pair<FeedQuery, Boolean>>()

    override suspend fun feed(
        query: FeedQuery,
        forceRefresh: Boolean,
    ): Result<Page> {
        requests += query to forceRefresh
        return if (query.feed == FeedType.TOP) top else Result.success(prefetchPage(emptyList()))
    }

    override fun remember(story: Story) = Unit

    override fun story(id: String): Story? = null
}

/** Records prefetches with the virtual time they happened at; [failures] answer by URL. */
class FakeArticlePrefetch(
    private val clock: () -> Long = { 0L },
) : ArticlePrefetch {
    val cached = mutableSetOf<String>()
    val fetched = mutableListOf<String>()
    val fetchTimes = mutableListOf<Long>()
    val failures = mutableMapOf<String, Throwable>()

    override suspend fun isCached(url: String) = url in cached

    override suspend fun prefetch(url: String): Result<Unit> {
        fetched += url
        fetchTimes += clock()
        failures[url]?.let { return Result.failure(it) }
        cached += url
        return Result.success(Unit)
    }
}
