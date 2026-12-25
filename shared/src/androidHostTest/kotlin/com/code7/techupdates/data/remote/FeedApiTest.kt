package com.code7.techupdates.data.remote

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class FeedApiTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { respond(FEED) }

    private fun api(now: Long = 0) =
        FeedApi(
            MockEngine { request ->
                requests += request
                handler(request)
            },
            nowEpochSec = { now },
        )

    private fun fetch(
        url: String = URL,
        validators: FeedValidators = FeedValidators(),
        now: Long = 0,
    ) = runBlocking { api(now).fetch(url, validators) }

    private fun redirect(
        location: String,
        status: HttpStatusCode = HttpStatusCode.MovedPermanently,
    ): suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
        { respond("", status, headersOf(HttpHeaders.Location, location)) }

    @Test
    fun answerCarriesBodyTypeAndValidators() {
        handler = {
            respond(
                FEED,
                HttpStatusCode.OK,
                headersOf(
                    HttpHeaders.ContentType to listOf("application/rss+xml; charset=utf-8"),
                    HttpHeaders.ETag to listOf("\"v2\""),
                    HttpHeaders.LastModified to listOf(DATE),
                ),
            )
        }
        val fetched = fetch() as FeedResponse.Fetched
        assertEquals(URL, fetched.url)
        assertArrayEquals(FEED.encodeToByteArray(), fetched.body)
        assertEquals("application/rss+xml; charset=utf-8", fetched.contentType)
        assertEquals(FeedValidators("\"v2\"", DATE), fetched.validators)
        val sent = requests.single().headers
        assertEquals("Code7TechUpdates (+https://agent7jacob.com/support/)", sent[HttpHeaders.UserAgent])
        assertTrue(sent[HttpHeaders.Accept].orEmpty().startsWith("application/rss+xml"))
        assertEquals(null, sent[HttpHeaders.IfNoneMatch])
        assertEquals(null, sent[HttpHeaders.IfModifiedSince])
    }

    @Test
    fun validatorsAreSentBack_and304IsNotModified() {
        handler = { respond("", HttpStatusCode.NotModified) }
        assertEquals(FeedResponse.NotModified, fetch(validators = FeedValidators("\"v1\"", DATE)))
        assertEquals("\"v1\"", requests.single().headers[HttpHeaders.IfNoneMatch])
        assertEquals(DATE, requests.single().headers[HttpHeaders.IfModifiedSince])
    }

    @Test
    fun redirectsAreFollowedOnHttps() {
        handler = { request ->
            when (request.url.encodedPath) {
                "/feed" -> redirect("/moved")(request)
                "/moved" -> redirect("https://other.example.org/rss", HttpStatusCode.TemporaryRedirect)(request)
                else -> respond(FEED)
            }
        }
        assertEquals("https://other.example.org/rss", (fetch() as FeedResponse.Fetched).url)
        assertEquals(3, requests.size)
    }

    @Test
    fun redirectToHttp_isRefused_andNeverRequested() {
        handler = redirect("http://example.com/feed", HttpStatusCode.Found)
        assertEquals(FeedResponse.Failed(FeedFailure.NOT_HTTPS, 302), fetch())
        assertEquals(1, requests.size)
    }

    @Test
    fun httpAndBrokenAddresses_areNeverRequested() {
        for (url in listOf("http://example.com/feed", "ftp://example.com", "example.com", "https://", "")) {
            assertEquals(url, FeedResponse.Failed(FeedFailure.NOT_HTTPS), fetch(url))
        }
        assertTrue(requests.isEmpty())
    }

    @Test
    fun redirectLoopAndMissingLocation_fail() {
        handler = redirect(URL, HttpStatusCode.Found)
        assertEquals(FeedResponse.Failed(FeedFailure.HTTP_STATUS, 302), fetch())
        assertEquals(FeedLimits.MAX_REDIRECTS + 1, requests.size)
        handler = { respond("", HttpStatusCode.SeeOther) }
        assertEquals(FeedResponse.Failed(FeedFailure.HTTP_STATUS, 303), fetch())
    }

    @Test
    fun tooManyRequests_isRateLimited_withSecondsOrADate() {
        fun limited(retryAfter: String?): FeedResponse {
            handler = {
                val headers = retryAfter?.let { headersOf(HttpHeaders.RetryAfter, it) } ?: headersOf()
                respond("", HttpStatusCode.TooManyRequests, headers)
            }
            // 2026-12-25T13:00:00Z
            return fetch(now = 1798203600L)
        }
        assertEquals(FeedResponse.RateLimited(120), limited("120"))
        assertEquals(FeedResponse.RateLimited(90), limited("Fri, 25 Dec 2026 13:01:30 GMT"))
        assertEquals(FeedResponse.RateLimited(0), limited("Fri, 25 Dec 2026 12:00:00 GMT"))
        assertEquals(FeedResponse.RateLimited(null), limited("later"))
        assertEquals(FeedResponse.RateLimited(null), limited(null))
    }

    @Test
    fun otherErrors_areRateLimitedOnlyWithRetryAfter() {
        handler = { respond("", HttpStatusCode.ServiceUnavailable, headersOf(HttpHeaders.RetryAfter, "60")) }
        assertEquals(FeedResponse.RateLimited(60), fetch())
        handler = { respond("", HttpStatusCode.Forbidden, headersOf(HttpHeaders.RetryAfter, "0")) }
        assertEquals(FeedResponse.Failed(FeedFailure.HTTP_STATUS, 403), fetch())
        for (status in listOf(HttpStatusCode.NotFound, HttpStatusCode.Forbidden, HttpStatusCode.ServiceUnavailable)) {
            handler = { respond("", status) }
            assertEquals(FeedResponse.Failed(FeedFailure.HTTP_STATUS, status.value), fetch())
        }
    }

    @Test
    fun bodyOfExactly3Mb_isRead_oneByteMoreIsTooLarge() {
        handler = { respond(ByteArray(FeedLimits.MAX_BYTES) { 'x'.code.toByte() }) }
        assertEquals(FeedLimits.MAX_BYTES, (fetch() as FeedResponse.Fetched).body.size)
        handler = { respond(ByteArray(FeedLimits.MAX_BYTES + 1)) }
        assertEquals(FeedResponse.Failed(FeedFailure.TOO_LARGE, 200), fetch())
    }

    @Test
    fun declaredOversizedBody_isTooLargeWithoutReadingIt() {
        handler = {
            respond("short", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, "${FeedLimits.MAX_BYTES + 1L}"))
        }
        assertEquals(FeedResponse.Failed(FeedFailure.TOO_LARGE, 200), fetch())
    }

    @Test
    fun networkError_isFailed() {
        handler = { throw IOException("offline") }
        assertEquals(FeedResponse.Failed(FeedFailure.NETWORK), fetch())
        handler = { throw IllegalStateException("engine") }
        assertEquals(FeedResponse.Failed(FeedFailure.NETWORK), fetch())
    }

    @Test
    fun engineTimeouts_areTimeouts() {
        for (error in listOf(SocketTimeoutException("socket"), ConnectTimeoutException("connect"))) {
            handler = { throw error }
            assertEquals(error.toString(), FeedResponse.Failed(FeedFailure.TIMEOUT), fetch())
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun noAnswerFor20Seconds_isATimeout() =
        runTest {
            handler = { awaitCancellation() }
            val result = async(start = CoroutineStart.UNDISPATCHED) { api().fetch(URL) }
            assertEquals(FeedResponse.Failed(FeedFailure.TIMEOUT), result.await())
            assertEquals(FeedLimits.TIMEOUT_MILLIS, testScheduler.currentTime)
        }

    private companion object {
        const val URL = "https://example.com/feed"
        const val FEED = "<rss version=\"2.0\"><channel/></rss>"
        const val DATE = "Fri, 25 Dec 2026 05:40:33 GMT"
    }

    @Test
    fun localAddressesAreNotAsked() {
        listOf("https://localhost/feed", "https://127.0.0.1/", "https://10.1.2.3/", "https://[::1]/", "https://nas/")
            .forEach { assertEquals(it, FeedResponse.Failed(FeedFailure.NOT_PUBLIC), fetch(it)) }
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aRedirectToALocalAddressIsNotFollowed() {
        handler = redirect("https://192.168.0.1/admin")
        assertEquals(FeedResponse.Failed(FeedFailure.NOT_PUBLIC, 301), fetch())
        assertEquals(1, requests.size)
    }
}
