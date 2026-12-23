package com.code7.techupdates.data

import android.database.sqlite.SQLiteFullException
import com.code7.techupdates.data.local.ArticleImageDao
import com.code7.techupdates.data.local.ArticleImageEntity
import com.code7.techupdates.data.local.inMemoryDb
import com.code7.techupdates.data.remote.PageImageApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class HeroImageRepositoryTest {
    private val db = inMemoryDb()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var now = 10_000_000_000L
    private val requests = CopyOnWriteArrayList<String>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { page(og(IMAGE)) }

    @After fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun og(image: String) = """<html><head><meta property="og:image" content="$image"></head><body>"""

    private fun MockRequestHandleScope.page(html: String) =
        respond(html, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))

    private fun repo(
        dao: ArticleImageDao = db.articleImageDao(),
        maxRows: Int = HeroImagePolicy.MAX_ROWS,
    ) = HeroImageRepository(
        PageImageApi(
            MockEngine { request ->
                requests += request.url.toString()
                handler(request)
            },
        ),
        dao,
        scope,
        { now },
        maxRows,
    )

    private fun <T> blocking(block: suspend CoroutineScope.() -> T): T =
        runBlocking {
            withTimeout(TEST_TIMEOUT) { block() }
        }

    @Test
    fun policy_matchesTheSpec() {
        assertEquals(604_800_000L, HeroImagePolicy.FOUND_MAX_AGE_MILLIS)
        assertEquals(86_400_000L, HeroImagePolicy.NONE_MAX_AGE_MILLIS)
        assertEquals(600_000L, HeroImagePolicy.RETRY_AFTER_FAILURE_MILLIS)
        assertEquals(1000, HeroImagePolicy.MAX_ROWS)
        assertEquals(4, HeroImagePolicy.MAX_CONCURRENT)
    }

    @Test
    fun found_isStored_andServedWithoutTheNetwork() =
        blocking {
            val repo = repo()
            assertEquals(HeroImageLookup.Unknown, repo.cached(PAGE))
            assertEquals(IMAGE, repo.find(PAGE))
            assertEquals(HeroImageLookup.Found(IMAGE), repo.cached(PAGE))
            assertEquals(IMAGE, repo.find(PAGE))
            assertEquals(1, requests.size)
            assertEquals(IMAGE, db.articleImageDao().get(PAGE)?.imageUrl)
        }

    @Test
    fun pageWithoutPicture_isStoredAsNone() =
        blocking {
            handler = { page("<html><head><title>x</title></head>") }
            val repo = repo()
            assertNull(repo.find(PAGE))
            assertEquals(HeroImageLookup.None, repo.cached(PAGE))
            assertNull(repo.find(PAGE))
            assertEquals(1, requests.size)
        }

    @Test
    fun forbidden_isDefinitelyNone() =
        blocking {
            handler = { respond("", HttpStatusCode.Forbidden) }
            val repo = repo()
            assertNull(repo.find(PAGE))
            assertEquals(HeroImageLookup.None, repo.cached(PAGE))
            assertEquals(1, db.articleImageDao().count())
        }

    @Test
    fun nonHtml_isNone() =
        blocking {
            handler = { respond("%PDF", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/pdf")) }
            val repo = repo()
            assertNull(repo.find(PAGE))
            assertEquals(HeroImageLookup.None, repo.cached(PAGE))
        }

    @Test
    fun redirect_resolvesRelativeImageAgainstFinalPage() =
        blocking {
            handler = { request ->
                if (request.url.host == "example.com") {
                    respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://blog.example.org/a/b"))
                } else {
                    page(og("/img/p.png"))
                }
            }
            assertEquals("https://blog.example.org/img/p.png", repo().find(PAGE))
        }

    @Test
    fun httpArticle_isNone_withoutAnyRequest() =
        blocking {
            val repo = repo()
            assertNull(repo.find("http://example.com/post"))
            assertEquals(HeroImageLookup.None, repo.cached("http://example.com/post"))
            assertEquals(HeroImageLookup.None, repo.cached("javascript:alert(1)"))
            assertTrue(requests.isEmpty())
            assertEquals(0, db.articleImageDao().count())
        }

    @Test
    fun found_expiresAfterSevenDays() =
        blocking {
            val repo = repo()
            repo.find(PAGE)
            now += HeroImagePolicy.FOUND_MAX_AGE_MILLIS - 1
            assertEquals(HeroImageLookup.Found(IMAGE), repo.cached(PAGE))
            now += 1
            assertEquals(HeroImageLookup.Unknown, repo.cached(PAGE))
            assertEquals(IMAGE, repo.find(PAGE))
            assertEquals(2, requests.size)
        }

    @Test
    fun none_expiresAfter24Hours() =
        blocking {
            handler = { respond("", HttpStatusCode.NotFound) }
            val repo = repo()
            repo.find(PAGE)
            now += HeroImagePolicy.NONE_MAX_AGE_MILLIS - 1
            assertEquals(HeroImageLookup.None, repo.cached(PAGE))
            now += 1
            assertEquals(HeroImageLookup.Unknown, repo.cached(PAGE))
            handler = { page(og(IMAGE)) }
            assertEquals(IMAGE, repo.find(PAGE))
            assertEquals(2, requests.size)
        }

    @Test
    fun failures_areNotStored_andNotRetriedFor10Minutes() =
        blocking {
            val failing =
                listOf<suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData>(
                    { respond("", HttpStatusCode.TooManyRequests) },
                    { respond("", HttpStatusCode.BadGateway) },
                    { throw IOException("offline") },
                )
            for (failure in failing) {
                requests.clear()
                handler = failure
                val repo = repo()
                assertNull(repo.find(PAGE))
                assertEquals(HeroImageLookup.Unknown, repo.cached(PAGE))
                assertEquals(0, db.articleImageDao().count())

                now += HeroImagePolicy.RETRY_AFTER_FAILURE_MILLIS - 1
                assertNull(repo.find(PAGE))
                assertEquals(1, requests.size)

                now += 1
                handler = { page(og(IMAGE)) }
                assertEquals(IMAGE, repo.find(PAGE))
                assertEquals(2, requests.size)
                db.articleImageDao().clear()
                now += 1
            }
        }

    @Test
    fun twoCallersForTheSameUrl_shareOneRequest() =
        blocking {
            val gate = CompletableDeferred<Unit>()
            handler = {
                gate.await()
                page(og(IMAGE))
            }
            val repo = repo()
            val a = async { repo.find(PAGE) }
            val b = async { repo.find(PAGE) }
            waitUntil { requests.size == 1 && repo.waiters(PAGE) == 2 }
            gate.complete(Unit)
            assertEquals(listOf(IMAGE, IMAGE), listOf(a.await(), b.await()))
            assertEquals(1, requests.size)
        }

    @Test
    fun cancellingOneCaller_doesNotFailTheOther() =
        blocking {
            val gate = CompletableDeferred<Unit>()
            handler = {
                gate.await()
                page(og(IMAGE))
            }
            val repo = repo()
            val a = async { repo.find(PAGE) }
            val b = async { repo.find(PAGE) }
            waitUntil { requests.size == 1 && repo.waiters(PAGE) == 2 }
            a.cancelAndJoin()
            gate.complete(Unit)
            assertEquals(IMAGE, b.await())
            assertEquals(1, requests.size)
        }

    @Test
    fun cancellingTheLastCaller_cancelsTheRequest_andALaterCallRetries() =
        blocking {
            val started = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            handler = {
                started.complete(Unit)
                try {
                    CompletableDeferred<Unit>().await()
                } finally {
                    cancelled.complete(Unit)
                }
                page("")
            }
            val repo = repo()
            val a = async { repo.find(PAGE) }
            started.await()
            a.cancelAndJoin()
            cancelled.await()
            handler = { page(og(IMAGE)) }
            assertEquals(IMAGE, repo.find(PAGE))
            assertEquals(1, db.articleImageDao().count())
        }

    @Test
    fun atMostFourPagesAreFetchedAtOnce() =
        blocking {
            val running = AtomicInteger()
            val peak = AtomicInteger()
            val gate = CompletableDeferred<Unit>()
            handler = {
                peak.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                gate.await()
                running.decrementAndGet()
                page(og(IMAGE))
            }
            val repo = repo()
            val calls = (1..10).map { async { repo.find("https://example.com/$it") } }
            waitUntil { running.get() == 4 }
            delay(50)
            assertEquals(4, running.get())
            gate.complete(Unit)
            assertEquals(List(10) { IMAGE }, calls.awaitAll())
            assertEquals(4, peak.get())
        }

    @Test
    fun oldestRowsGoFirst_beyondTheRowCap() =
        blocking {
            val repo = repo(maxRows = 3)
            for (i in 1..5) {
                repo.find("https://example.com/$i")
                now += 1000
            }
            val kept = (1..5).filter { repo.cached("https://example.com/$it") is HeroImageLookup.Found }
            assertEquals(listOf(3, 4, 5), kept)
            assertEquals(3, db.articleImageDao().count())
        }

    @Test
    fun cleanup_dropsExpiredRowsOfBothKinds() =
        blocking {
            val dao = db.articleImageDao()
            dao.upsert(ArticleImageEntity("https://a.example/", IMAGE, now - HeroImagePolicy.FOUND_MAX_AGE_MILLIS))
            dao.upsert(ArticleImageEntity("https://b.example/", IMAGE, now - HeroImagePolicy.NONE_MAX_AGE_MILLIS - 5))
            dao.upsert(ArticleImageEntity("https://c.example/", null, now - HeroImagePolicy.NONE_MAX_AGE_MILLIS))
            dao.upsert(ArticleImageEntity("https://d.example/", null, now - HeroImagePolicy.NONE_MAX_AGE_MILLIS + 1))
            repo().cleanup()
            assertNull(dao.get("https://a.example/"))
            assertNull(dao.get("https://c.example/"))
            assertEquals(2, dao.count())
        }

    @Test
    fun sqliteErrors_areMisses() =
        blocking {
            val repo = repo(dao = FullDiskImageDao())
            assertEquals(HeroImageLookup.Unknown, repo.cached(PAGE))
            assertEquals(IMAGE, repo.find(PAGE))
            repo.cleanup()
            assertEquals(0, db.articleImageDao().count())
        }

    private suspend fun waitUntil(condition: suspend () -> Boolean) {
        while (!condition()) delay(1)
    }

    private companion object {
        const val PAGE = "https://example.com/post"
        const val IMAGE = "https://cdn.example.com/p.png"
        const val TEST_TIMEOUT = 20_000L
    }
}

/** A DAO whose every call fails like a full disk. */
private class FullDiskImageDao : ArticleImageDao {
    override suspend fun get(pageUrl: String): ArticleImageEntity = throw SQLiteFullException()

    override suspend fun upsert(entity: ArticleImageEntity) = throw SQLiteFullException()

    override suspend fun deleteExpired(
        noneCutoff: Long,
        foundCutoff: Long,
    ) = throw SQLiteFullException()

    override suspend fun trimTo(max: Int) = throw SQLiteFullException()

    override suspend fun count(): Int = throw SQLiteFullException()

    override suspend fun clear() = throw SQLiteFullException()
}
