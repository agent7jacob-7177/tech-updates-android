package com.code7.techupdates.data

import com.code7.techupdates.data.ReaderPageFakes.answer
import com.code7.techupdates.data.ReaderPageFakes.articleOnly
import com.code7.techupdates.data.ReaderPageFakes.menu
import com.code7.techupdates.data.ReaderPageFakes.wholePage
import com.code7.techupdates.data.local.ArticleEntity
import com.code7.techupdates.data.local.inMemoryDb
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ArticleRepositoryTest {
    private val db = inMemoryDb()
    private var now = 1_000_000L
    private var status = HttpStatusCode.OK
    private var offline = false
    private var body = "Markdown Content:\nHello"
    private var requests = 0
    private var throttleFrom = Int.MAX_VALUE
    private val cache = ArticleCache(db.articleDao(), { now })

    // cacheSize = 0 turns off ReaderApi's own in-memory LRU, so every miss reaches the engine.
    private val api =
        ReaderApi(
            MockEngine {
                requests++
                if (offline) throw IOException("offline")
                respond(body, if (requests >= throttleFrom) HttpStatusCode.TooManyRequests else status)
            },
            cacheSize = 0,
        )
    private var repo = ArticleRepository(api, cache)

    @After fun tearDown() = db.close()

    @Test
    fun article_success() =
        runTest {
            assertEquals("Hello", repo.article(URL).getOrThrow())
        }

    @Test
    fun article_failureCarriesReaderException() =
        runTest {
            status = HttpStatusCode.TooManyRequests
            val e = repo.article(URL).exceptionOrNull() as ReaderException
            assertEquals(ReaderFailure.RATE_LIMITED, e.failure)
            assertNull(repo.cached(URL))
        }

    @Test
    fun article_networkError_isReaderNetworkFailure() =
        runTest {
            offline = true
            val e = repo.article(URL).exceptionOrNull() as ReaderException
            assertEquals(ReaderFailure.NETWORK, e.failure)
        }

    @Test
    fun article_writesCache_thenServesItOffline() =
        runTest {
            repo.article(URL).getOrThrow()
            assertEquals("Hello", repo.cached(URL))
            offline = true
            assertEquals("Hello", repo.article(URL).getOrThrow())
            assertEquals(1, requests)
        }

    @Test
    fun article_expiredCache_fallsBackToNetwork() =
        runTest {
            repo.article(URL).getOrThrow()
            now += ArticleCachePolicy.MAX_AGE_MILLIS
            body = "Markdown Content:\nUpdated"
            assertNull(repo.cached(URL))
            assertEquals("Updated", repo.article(URL).getOrThrow())
            assertEquals(2, requests)
            assertEquals("Updated", repo.cached(URL))
        }

    @Test
    fun article_expiredCacheAndOffline_fails() =
        runTest {
            repo.article(URL).getOrThrow()
            now += ArticleCachePolicy.MAX_AGE_MILLIS
            offline = true
            assertTrue(repo.article(URL).isFailure)
        }

    @Test
    fun article_brokenCache_stillFetches() =
        runTest {
            repo = ArticleRepository(api, ArticleCache(FullDiskDao(db.articleDao()), { now }))
            assertEquals("Hello", repo.article(URL).getOrThrow())
            assertFalse(repo.isCached(URL))
        }

    @Test
    fun prefetch_storesOnce_andIsCachedReportsIt() =
        runTest {
            assertFalse(repo.isCached(URL))
            assertTrue(repo.prefetch(URL).isSuccess)
            assertTrue(repo.isCached(URL))
            assertTrue(repo.prefetch(URL).isSuccess)
            assertEquals(1, requests)
        }

    @Test
    fun prefetch_failure_isReturnedNotThrown() =
        runTest {
            status = HttpStatusCode.InternalServerError
            val e = repo.prefetch(URL).exceptionOrNull() as ReaderException
            assertEquals(ReaderFailure.SERVER, e.failure)
            assertFalse(repo.isCached(URL))
        }

    /** A row as a version before task 3194 saved it. */
    private suspend fun saveOld(markdown: String) = db.articleDao().upsert(ArticleEntity(URL, markdown, now, 1))

    @Test
    fun oldWholePage_isFetchedAnewOnce() =
        runTest {
            saveOld(wholePage)
            assertNull(repo.cached(URL))
            assertTrue(repo.isCached(URL))
            body = answer(articleOnly)
            assertEquals(articleOnly, repo.article(URL).getOrThrow())
            assertEquals(articleOnly, repo.cached(URL))
            assertEquals(1, requests)
        }

    @Test
    fun oldWholePage_offline_isShownAsItIs() =
        runTest {
            saveOld(wholePage)
            offline = true
            assertEquals(wholePage, repo.article(URL).getOrThrow())
        }

    @Test
    fun oldCleanCopy_isServedWithoutRequest() =
        runTest {
            saveOld(articleOnly)
            assertEquals(articleOnly, repo.cached(URL))
            assertEquals(articleOnly, repo.article(URL).getOrThrow())
            assertEquals(0, requests)
        }

    @Test
    fun wholePageThatStays_isNotFetchedAgain() =
        runTest {
            saveOld(wholePage)
            // Both requests get the same short answer, so the whole page of the first one is kept.
            body = answer(menu(12))
            assertEquals(menu(12), repo.article(URL).getOrThrow())
            assertEquals(menu(12), repo.cached(URL))
            assertEquals(menu(12), repo.article(URL).getOrThrow())
            assertEquals(2, requests)
        }

    @Test
    fun prefetch_pausesBeforeTheSecondRequest() =
        runTest {
            body = answer(wholePage)
            assertTrue(repo.prefetch(URL).isSuccess)
            assertEquals(2, requests)
            assertEquals(PrefetchPolicy.PAUSE_MILLIS, testScheduler.currentTime)
        }

    @Test
    fun prefetch_secondRequestThrottled_storesThePageAndReportsIt() =
        runTest {
            body = answer(wholePage)
            throttleFrom = 2
            val e = repo.prefetch(URL).exceptionOrNull() as ReaderException
            assertEquals(ReaderFailure.RATE_LIMITED, e.failure)
            assertTrue(repo.isCached(URL))
            offline = true
            assertEquals(wholePage, repo.article(URL).getOrThrow())
        }

    @Test
    fun wholePageAfterAThrottledSecondRequest_isFetchedAnewWhenOpened() =
        runTest {
            body = answer(wholePage)
            throttleFrom = 2
            repo.prefetch(URL)
            throttleFrom = Int.MAX_VALUE
            body = answer(articleOnly)
            assertNull(repo.cached(URL))
            assertEquals(articleOnly, repo.article(URL).getOrThrow())
            assertEquals(articleOnly, repo.cached(URL))
            assertEquals(3, requests)
        }

    @Test
    fun article_secondRequestThrottled_showsNoError() =
        runTest {
            body = answer(wholePage)
            throttleFrom = 2
            assertEquals(wholePage, repo.article(URL).getOrThrow())
        }

    private companion object {
        const val URL = "https://example.com/"
    }
}
