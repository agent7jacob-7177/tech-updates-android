package com.code7.techupdates.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.code7.techupdates.data.ArticlePrefetcher
import com.code7.techupdates.data.FakeArticlePrefetch
import com.code7.techupdates.data.PrefetchFeeds
import com.code7.techupdates.data.PrefetchPolicy
import com.code7.techupdates.data.prefetchPage
import com.code7.techupdates.data.prefetchStory
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PrefetchWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val feeds = PrefetchFeeds(Result.success(prefetchPage((1..40).map { prefetchStory("$it") })))
    private val articles = FakeArticlePrefetch()
    private var readIds = emptySet<String>()
    private var cleanups = 0

    private fun url(id: Int) = "https://example.com/$id"

    private fun worker(runAttemptCount: Int = 0) =
        TestListenableWorkerBuilder<PrefetchWorker>(context)
            .setRunAttemptCount(runAttemptCount)
            .setWorkerFactory(
                PrefetchWorkerFactory {
                    ArticlePrefetcher(feeds, articles, { readIds }, { cleanups++ }, pauseMillis = 0L)
                },
            ).build()

    @Test
    fun doWork_prefetchesTheTopStoriesAndCleansUp() =
        runTest {
            assertEquals(ListenableWorker.Result.success(), worker().doWork())
            assertEquals((1..PrefetchPolicy.TOP_STORIES).map(::url), articles.fetched)
            assertEquals(1, cleanups)
        }

    @Test
    fun doWork_skipsCachedAndReadStories() =
        runTest {
            articles.cached += url(1)
            readIds = setOf("2", "3")
            assertEquals(ListenableWorker.Result.success(), worker().doWork())
            assertEquals((4..PrefetchPolicy.TOP_STORIES).map(::url), articles.fetched)
        }

    @Test
    fun doWork_on429_stopsAndRetries() =
        runTest {
            articles.failures[url(2)] = ReaderException(ReaderFailure.RATE_LIMITED, 429)
            assertEquals(ListenableWorker.Result.retry(), worker().doWork())
            assertEquals(listOf(url(1), url(2)), articles.fetched)
            assertEquals(1, cleanups)
        }

    @Test
    fun doWork_on429_honoursRetryAfter() =
        runTest {
            val shortWait = BackgroundFetch.backoffMillis(0)
            articles.failures[url(1)] = ReaderException(ReaderFailure.RATE_LIMITED, 429, retryAfterMillis = shortWait)
            assertEquals(ListenableWorker.Result.retry(), worker().doWork())

            // The server wants a longer pause than the next backoff: wait for the next regular run.
            articles.failures[url(1)] =
                ReaderException(ReaderFailure.RATE_LIMITED, 429, retryAfterMillis = TimeUnit.HOURS.toMillis(2))
            assertEquals(ListenableWorker.Result.success(), worker().doWork())
        }

    @Test
    fun doWork_on429_givesUpAfterMaxRetries() =
        runTest {
            articles.failures[url(1)] = ReaderException(ReaderFailure.RATE_LIMITED, 429)
            assertEquals(
                ListenableWorker.Result.success(),
                worker(runAttemptCount = BackgroundFetch.MAX_RETRIES).doWork(),
            )
        }

    @Test
    fun doWork_otherFailures_neverRetry() =
        runTest {
            feeds.top = Result.failure(ReaderException(ReaderFailure.NETWORK))
            assertEquals(ListenableWorker.Result.success(), worker().doWork())
            assertTrue(articles.fetched.isEmpty())

            feeds.top = Result.success(prefetchPage((1..5).map { prefetchStory("$it") }))
            (1..5).forEach { articles.failures[url(it)] = ReaderException(ReaderFailure.TIMEOUT) }
            assertEquals(ListenableWorker.Result.success(), worker().doWork())
            assertEquals(PrefetchPolicy.MAX_CONSECUTIVE_FAILURES, articles.fetched.size)
        }

    @Test
    fun shouldRetry_followsTheBackoffAndTheRetryCap() {
        assertTrue(BackgroundFetch.shouldRetry(null, 0))
        assertTrue(BackgroundFetch.shouldRetry(TimeUnit.MINUTES.toMillis(15), 0))
        assertFalse(BackgroundFetch.shouldRetry(TimeUnit.MINUTES.toMillis(16), 0))
        assertTrue(BackgroundFetch.shouldRetry(TimeUnit.MINUTES.toMillis(30), 1))
        assertTrue(BackgroundFetch.shouldRetry(TimeUnit.MINUTES.toMillis(60), 2))
        assertFalse(BackgroundFetch.shouldRetry(null, BackgroundFetch.MAX_RETRIES))
    }
}
