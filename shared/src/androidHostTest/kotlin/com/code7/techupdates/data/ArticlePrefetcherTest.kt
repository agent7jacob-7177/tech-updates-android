package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.feedStoryId
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticlePrefetcherTest {
    private val feeds = PrefetchFeeds(Result.success(prefetchPage((1..40).map { prefetchStory("$it") })))
    private var readIds = emptySet<String>()
    private var cleanups = 0

    private fun url(id: Int) = "https://example.com/$id"

    private fun TestScope.prefetcher(articles: FakeArticlePrefetch) =
        ArticlePrefetcher(
            feeds = feeds,
            articles = articles,
            readIds = { readIds },
            cleanup = { cleanups++ },
        )

    private fun TestScope.articles() = FakeArticlePrefetch { currentTime }

    @Test
    fun run_prefetchesTheTopStoriesOneAtATime_withAPauseBetween() =
        runTest {
            val articles = articles()
            val outcome = prefetcher(articles).run()

            assertEquals(PrefetchOutcome.Done(fetched = PrefetchPolicy.TOP_STORIES, skipped = 0, failed = 0), outcome)
            assertEquals((1..PrefetchPolicy.TOP_STORIES).map(::url), articles.fetched)
            assertEquals(
                (0 until PrefetchPolicy.TOP_STORIES).map { it * PrefetchPolicy.PAUSE_MILLIS },
                articles.fetchTimes,
            )
            assertEquals(1, cleanups)
        }

    @Test
    fun run_refreshesTheFeedsFromTheNetwork() =
        runTest {
            prefetcher(articles()).run()
            assertEquals(FeedType.entries.map { FeedQuery(it) to true }, feeds.requests)
        }

    @Test
    fun run_skipsCachedReadAndLinklessStories() =
        runTest {
            feeds.top =
                Result.success(
                    prefetchPage(
                        listOf(
                            prefetchStory("1"),
                            prefetchStory("2"),
                            prefetchStory("3", url = null),
                            prefetchStory("4", url = "ftp://example.com/4"),
                            prefetchStory("5"),
                        ),
                    ),
                )
            readIds = setOf("2")
            val articles = articles().apply { cached += url(1) }

            val outcome = prefetcher(articles).run()

            assertEquals(PrefetchOutcome.Done(fetched = 1, skipped = 4, failed = 0), outcome)
            assertEquals(listOf(url(5)), articles.fetched)
            // No pause before the first real request, even after skipped stories.
            assertEquals(listOf(0L), articles.fetchTimes)
        }

    @Test
    fun run_stopsAtTheFirst429_withItsRetryAfter() =
        runTest {
            val articles =
                articles().apply {
                    failures[url(3)] = ReaderException(ReaderFailure.RATE_LIMITED, 429, retryAfterMillis = 60_000L)
                }

            val outcome = prefetcher(articles).run()

            assertEquals(PrefetchOutcome.RateLimited(fetched = 2, retryAfterMillis = 60_000L), outcome)
            assertEquals((1..3).map(::url), articles.fetched)
            assertEquals(1, cleanups)
        }

    @Test
    fun run_skipsSiteFailures_andGivesUpWhenTheReaderIsUnreachable() =
        runTest {
            val articles =
                articles().apply {
                    failures[url(1)] = ReaderException(ReaderFailure.BLOCKED, 451)
                    failures[url(2)] = ReaderException(ReaderFailure.EMPTY)
                    failures[url(3)] = ReaderException(ReaderFailure.SERVER, 500)
                    for (i in 5..PrefetchPolicy.TOP_STORIES) failures[url(i)] = ReaderException(ReaderFailure.NETWORK)
                }

            val outcome = prefetcher(articles).run()

            // 1-3 fail, 4 succeeds and resets the streak, 5-7 fail in a row: stop.
            assertEquals(PrefetchOutcome.Done(fetched = 1, skipped = 0, failed = 6), outcome)
            assertEquals((1..7).map(::url), articles.fetched)
            assertEquals(1, cleanups)
        }

    @Test
    fun run_withoutTheFeed_fetchesNothing() =
        runTest {
            val articles = articles()
            feeds.top = Result.failure(ReaderException(ReaderFailure.NETWORK))
            assertEquals(PrefetchOutcome.FeedUnavailable, prefetcher(articles).run())

            feeds.top = Result.success(prefetchPage(listOf(prefetchStory("1")), offline = true))
            assertEquals(PrefetchOutcome.FeedUnavailable, prefetcher(articles).run())

            assertTrue(articles.fetched.isEmpty())
            assertEquals(2, cleanups)
        }

    @Test
    fun run_neverDownloadsAFeedStorysArticle() =
        runTest {
            val site = prefetchStory(feedStoryId("verge", "a")).copy(sourceId = "verge")
            feeds.top = Result.success(prefetchPage(listOf(site, prefetchStory("1"))))
            val articles = articles()

            val outcome = prefetcher(articles).run()

            assertEquals(listOf(url(1)), articles.fetched)
            assertEquals(PrefetchOutcome.Done(fetched = 1, skipped = 0, failed = 0), outcome)
        }

    @Test
    fun run_skipsStoriesOnHiddenSites_andStillTakesTheTopThirtyShown() =
        runTest {
            val hidden =
                listOf(
                    prefetchStory("101", url = "https://hidden.test/a"),
                    prefetchStory("102", url = "https://blog.hidden.test/b"),
                )
            feeds.top = Result.success(prefetchPage(hidden + (1..40).map { prefetchStory("$it") }))
            val articles = articles()

            val outcome =
                ArticlePrefetcher(
                    feeds = feeds,
                    articles = articles,
                    readIds = { readIds },
                    cleanup = { cleanups++ },
                    hiddenSites = { listOf("hidden.test") },
                ).run()

            assertEquals((1..PrefetchPolicy.TOP_STORIES).map(::url), articles.fetched)
            assertEquals(PrefetchOutcome.Done(fetched = PrefetchPolicy.TOP_STORIES, skipped = 0, failed = 0), outcome)
        }

    @Test
    fun run_refreshesTheSources_alsoWhenHackerNewsCannotBeReachedOrTheyFail() =
        runTest {
            feeds.top = Result.failure(IllegalStateException("offline"))
            var refreshes = 0
            val outcome =
                ArticlePrefetcher(feeds, articles(), { readIds }, { cleanups++ }) {
                    refreshes++
                    error("broken")
                }.run()

            assertEquals(PrefetchOutcome.FeedUnavailable, outcome)
            assertEquals(1, refreshes)
            assertEquals(1, cleanups)
        }
}
