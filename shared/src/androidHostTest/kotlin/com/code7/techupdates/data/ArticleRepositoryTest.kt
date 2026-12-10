package com.code7.techupdates.data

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
    private val cache = ArticleCache(db.articleDao(), { now })

    // cacheSize = 0 turns off ReaderApi's own in-memory LRU, so every miss reaches the engine.
    private val api =
        ReaderApi(
            MockEngine {
                requests++
                if (offline) throw IOException("offline")
                respond(body, status)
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

    private companion object {
        const val URL = "https://example.com/"
    }
}
