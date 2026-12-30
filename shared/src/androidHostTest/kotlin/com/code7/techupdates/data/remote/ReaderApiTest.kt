package com.code7.techupdates.data.remote

import com.code7.techupdates.data.ReaderPageFakes.answer
import com.code7.techupdates.data.ReaderPageFakes.articleOnly
import com.code7.techupdates.data.ReaderPageFakes.wholePage
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class ReaderApiTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = {
        respond(fixture("article.txt"))
    }

    private fun api(cacheSize: Int = ReaderApi.CACHE_SIZE) =
        ReaderApi(
            MockEngine { request ->
                requests += request
                handler(request)
            },
            cacheSize = cacheSize,
        )

    private fun fixture(name: String) =
        requireNotNull(javaClass.classLoader?.getResource("reader/$name")) { "missing fixture $name" }.readText()

    private suspend fun ReaderApi.failure(url: String = ARTICLE): ReaderException =
        try {
            article(url)
            fail("expected a ReaderException")
            error("unreachable")
        } catch (e: ReaderException) {
            e
        }

    private fun respondWith(status: HttpStatusCode) {
        handler = { respond("busy", status) }
    }

    @Test
    fun article_requestsJinaWithTheRawArticleUrl() =
        runTest {
            api().article("https://example.com/a/b?x=1")
            assertEquals("https://r.jina.ai/https://example.com/a/b?x=1", requests.single().url.toString())
        }

    @Test
    fun article_returnsTextAfterTheMarker() =
        runTest {
            val md = api().article(ARTICLE)
            assertTrue(md.startsWith("# Credit card skimming scripts using WebRTC"))
            assertTrue(md.endsWith("They exfiltrate data over WebRTC data channels."))
            assertTrue("Title:" !in md && "URL Source:" !in md)
        }

    @Test
    fun article_withoutMarker_returnsWholeBodyTrimmed() =
        runTest {
            handler = { respond("\n  Just some text.\n\n") }
            assertEquals("Just some text.", api().article(ARTICLE))
        }

    @Test
    fun article_emptyAfterMarker_isEmptyFailure() =
        runTest {
            handler = { respond(fixture("empty.txt")) }
            assertEquals(ReaderFailure.EMPTY, api().failure().failure)
        }

    @Test
    fun article_emptyBody_isEmptyFailure() =
        runTest {
            handler = { respond("") }
            assertEquals(ReaderFailure.EMPTY, api().failure().failure)
        }

    @Test
    fun article_429_isRateLimited() =
        runTest {
            respondWith(HttpStatusCode.TooManyRequests)
            val e = api().failure()
            assertEquals(ReaderFailure.RATE_LIMITED, e.failure)
            assertEquals(429, e.status)
            assertNull(e.retryAfterMillis)
        }

    @Test
    fun article_429_carriesRetryAfter() =
        runTest {
            handler = {
                respond("slow down", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "42"))
            }
            assertEquals(42_000L, api().failure().retryAfterMillis)
        }

    @Test
    fun parseRetryAfter_secondsAndHttpDate() {
        val now = 1_796_200_000_000L
        assertEquals(0L, ReaderApi.parseRetryAfter("0", now))
        assertEquals(120_000L, ReaderApi.parseRetryAfter(" 120 ", now))
        assertNull(ReaderApi.parseRetryAfter("-5", now))
        assertNull(ReaderApi.parseRetryAfter("soon", now))
        val date = "Wed, 02 Dec 2026 10:00:00 GMT"
        val at = java.time.ZonedDateTime.parse(date, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
        val atMillis = at.toInstant().toEpochMilli()
        assertEquals(30_000L, ReaderApi.parseRetryAfter(date, atMillis - 30_000L))
        assertEquals(0L, ReaderApi.parseRetryAfter(date, atMillis + 1))
    }

    @Test
    fun article_451_isBlocked() =
        runTest {
            respondWith(HttpStatusCode.fromValue(451))
            assertEquals(ReaderFailure.BLOCKED, api().failure().failure)
        }

    @Test
    fun article_403DomainBlocked_isBlocked() =
        runTest {
            respondWith(HttpStatusCode.Forbidden)
            val e = api().failure()
            assertEquals(ReaderFailure.BLOCKED, e.failure)
            assertEquals(403, e.status)
        }

    @Test
    fun article_5xxAndOtherErrors_areServerFailures() =
        runTest {
            for (status in listOf(500, 502, 503, 404)) {
                respondWith(HttpStatusCode.fromValue(status))
                val e = api().failure()
                assertEquals(ReaderFailure.SERVER, e.failure)
                assertEquals(status, e.status)
            }
        }

    @Test
    fun article_timeout_isTimeoutFailure() =
        runTest {
            handler = { throw HttpRequestTimeoutException(it.url.toString(), ReaderApi.TIMEOUT_MILLIS) }
            assertEquals(ReaderFailure.TIMEOUT, api().failure().failure)
        }

    @Test
    fun article_connectionError_isNetworkFailure() =
        runTest {
            handler = { throw IOException("offline") }
            assertEquals(ReaderFailure.NETWORK, api().failure().failure)
        }

    @Test
    fun article_isCachedPerUrl() =
        runTest {
            val api = api()
            val first = api.article(ARTICLE)
            assertEquals(first, api.article(ARTICLE))
            assertEquals(1, requests.size)
        }

    @Test
    fun article_failuresAreNotCached() =
        runTest {
            val api = api()
            respondWith(HttpStatusCode.TooManyRequests)
            api.failure()
            handler = { respond(fixture("article.txt")) }
            api.article(ARTICLE)
            assertEquals(2, requests.size)
        }

    @Test
    fun article_cacheEvictsLeastRecentlyUsed() =
        runTest {
            val api = api(cacheSize = 2)
            api.article("https://a.example/")
            api.article("https://b.example/")
            api.article("https://a.example/") // a is now most recent
            api.article("https://c.example/") // evicts b
            assertEquals(3, requests.size)
            api.article("https://a.example/")
            assertEquals(3, requests.size)
            api.article("https://b.example/")
            assertEquals(4, requests.size)
        }

    private fun HttpRequestData.selector() = headers[ReaderApi.SELECTOR_HEADER]

    /** The whole page for a plain request, [second] for the article-only one. */
    private fun menuPage(second: MockRequestHandleScope.() -> HttpResponseData) {
        handler = { if (it.selector() == null) respond(answer(wholePage)) else second() }
    }

    @Test
    fun article_thatStartsWithMenus_isAskedForAgainAsTheArticleAlone() =
        runTest {
            menuPage { respond(answer(articleOnly)) }
            val api = api()
            assertEquals(ReaderCopy(articleOnly), api.copy(ARTICLE))
            assertEquals(listOf(null, "article"), requests.map { it.selector() })
            assertEquals(articleOnly, api.article(ARTICLE))
            assertEquals(2, requests.size)
        }

    @Test
    fun article_thatStartsWithText_makesOneRequest() =
        runTest {
            handler = { respond(answer(articleOnly)) }
            assertEquals(articleOnly, api().article(ARTICLE))
            assertNull(requests.single().selector())
        }

    private suspend fun assertKeepsWholePage(second: MockRequestHandleScope.() -> HttpResponseData): ReaderCopy {
        menuPage(second)
        val copy = api().copy(ARTICLE)
        assertEquals(wholePage, copy.markdown)
        assertEquals(2, requests.size)
        return copy
    }

    @Test
    fun article_withoutArticleElement_keepsTheWholePage() =
        runTest {
            assertEquals(
                ReaderCopy(wholePage),
                assertKeepsWholePage { respond("none", HttpStatusCode.UnprocessableEntity) },
            )
        }

    @Test
    fun article_secondRequestThrottled_keepsTheWholePageAndSaysSo() =
        runTest {
            val copy =
                assertKeepsWholePage {
                    respond("busy", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "120"))
                }
            assertEquals(ReaderFailure.RATE_LIMITED, copy.rateLimit?.failure)
            assertEquals(120_000L, copy.rateLimit?.retryAfterMillis)
        }

    @Test
    fun article_secondRequestTimedOut_keepsTheWholePage() =
        runTest {
            val copy = assertKeepsWholePage { throw HttpRequestTimeoutException("x", 1) }
            assertEquals(ReaderCopy(wholePage, menusChecked = false), copy)
        }

    @Test
    fun article_secondAnswerTooShort_keepsTheWholePage() =
        runTest {
            assertKeepsWholePage { respond(answer("word ".repeat(PageCopy.MIN_ARTICLE_WORDS - 1))) }
        }

    @Test
    fun article_secondRequestThrottled_isNotKeptInMemory() =
        runTest {
            menuPage { respond("busy", HttpStatusCode.TooManyRequests) }
            val api = api()
            assertEquals(wholePage, api.article(ARTICLE))
            menuPage { respond(answer(articleOnly)) }
            assertEquals(articleOnly, api.article(ARTICLE))
        }

    @Test
    fun page_neverSendsTheSelector() =
        runTest {
            menuPage { respond(answer(articleOnly)) }
            api().page(ARTICLE)
            assertNull(requests.single().selector())
        }

    @Test
    fun extractMarkdown_handlesMarkerAndBlankText() {
        assertEquals("Body", ReaderApi.extractMarkdown("Title: x\nMarkdown Content:\nBody\n"))
        assertEquals("plain", ReaderApi.extractMarkdown(" plain "))
        assertNull(ReaderApi.extractMarkdown("Markdown Content:   "))
        assertNull(ReaderApi.extractMarkdown(""))
    }

    private companion object {
        const val ARTICLE = "https://www.infohawk.com/news/2026-11-27-black-friday-webrtc-skimmer"
    }
}
