package com.code7.techupdates.data.remote

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

class PageImageApiTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(
        HttpRequestData,
    ) -> HttpResponseData = { html("<head></head>") }

    private fun MockRequestHandleScope.html(
        body: String,
        type: String = "text/html; charset=utf-8",
    ) = respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, type))

    private fun api() =
        PageImageApi(
            MockEngine { request ->
                requests += request
                handler(request)
            },
        )

    @Test
    fun readsUpToHeadEnd_andStops() =
        runBlocking {
            handler = { html("<html><head><title>x</title></HEAD><body>never</body>") }
            val page = api().fetchHead(URL) as PageFetch.Html
            assertEquals(URL, page.url)
            assertEquals("<html><head><title>x</title></HEAD>", page.head)
            assertEquals("text/html,application/xhtml+xml", requests.single().headers[HttpHeaders.Accept])
        }

    @Test
    fun headEndSplitAcrossChunks_isFound() =
        runBlocking {
            val pad = "a".repeat(8 * 1024 - 3)
            handler = { html("<head>$pad</head><body>never</body>") }
            assertEquals("<head>$pad</head>", (api().fetchHead(URL) as PageFetch.Html).head)
        }

    @Test
    fun withoutHeadEnd_stopsAt512Kb() =
        runBlocking {
            val big = "x".repeat(PageImageApi.MAX_BYTES + 5_000)
            handler = { html(big) }
            val page = api().fetchHead(URL) as PageFetch.Html
            assertEquals(PageImageApi.MAX_BYTES, page.head.length)
        }

    @Test
    fun largePage_isNotDownloadedWhole() =
        runBlocking {
            val written = AtomicLong()
            val total = 200L * 1024 * 1024
            handler = {
                val channel = ByteChannel()
                val chunk = ByteArray(64 * 1024) { 'x'.code.toByte() }
                launch {
                    try {
                        while (written.get() < total) {
                            channel.writeFully(chunk)
                            written.addAndGet(chunk.size.toLong())
                        }
                    } catch (_: IOException) {
                        // The reader closed the channel: that is the point.
                    } finally {
                        channel.close()
                    }
                }
                respond(channel, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))
            }
            val page = api().fetchHead(URL) as PageFetch.Html
            assertEquals(PageImageApi.MAX_BYTES, page.head.length)
            assertTrue("wrote ${written.get()}", written.get() < 8L * PageImageApi.MAX_BYTES)
        }

    @Test
    fun xhtml_isAccepted_otherTypesAreNot() =
        runBlocking {
            handler = { html("<head></head>", "application/xhtml+xml") }
            assertTrue(api().fetchHead(URL) is PageFetch.Html)
            for (type in listOf("application/pdf", "image/png", "application/json", "text/plain")) {
                handler = { html("<head></head>", type) }
                assertEquals(type, PageFetch.NoPage, api().fetchHead(URL))
            }
            handler = { respond("<head></head>", HttpStatusCode.OK) }
            assertEquals(PageFetch.NoPage, api().fetchHead(URL))
        }

    @Test
    fun redirects_followedOnHttps_andReportFinalUrl() =
        runBlocking {
            handler = { request ->
                when (request.url.encodedPath) {
                    "/post" -> {
                        respond("", HttpStatusCode.MovedPermanently, headersOf(HttpHeaders.Location, "/final/"))
                    }

                    "/final/" -> {
                        respond(
                            "",
                            HttpStatusCode.Found,
                            headersOf(HttpHeaders.Location, "https://other.example.org/p"),
                        )
                    }

                    else -> {
                        html("<head>ok</head>")
                    }
                }
            }
            val page = api().fetchHead(URL) as PageFetch.Html
            assertEquals("https://other.example.org/p", page.url)
            assertEquals(3, requests.size)
        }

    @Test
    fun redirectToHttp_isNoPage() =
        runBlocking {
            handler = { respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "http://example.com/x")) }
            assertEquals(PageFetch.NoPage, api().fetchHead(URL))
            assertEquals(1, requests.size)
        }

    @Test
    fun redirectLoopsAndMissingLocation_areNoPage() =
        runBlocking {
            handler = { respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, URL)) }
            assertEquals(PageFetch.NoPage, api().fetchHead(URL))
            assertEquals(PageImageApi.MAX_REDIRECTS + 1, requests.size)
            handler = { respond("", HttpStatusCode.Found) }
            assertEquals(PageFetch.NoPage, api().fetchHead(URL))
        }

    @Test
    fun httpUrl_isNeverRequested() =
        runBlocking {
            assertEquals(PageFetch.NoPage, api().fetchHead("http://example.com/post"))
            assertTrue(requests.isEmpty())
        }

    @Test
    fun clientErrors_areNoPage() =
        runBlocking {
            for (status in listOf(
                HttpStatusCode.Forbidden,
                HttpStatusCode.NotFound,
                HttpStatusCode.Gone,
                HttpStatusCode.NotModified,
            )) {
                handler = { respond("", status) }
                assertEquals(status.toString(), PageFetch.NoPage, api().fetchHead(URL))
            }
        }

    @Test
    fun rateLimitServerErrorsAndTimeouts_areFailed() =
        runBlocking {
            for (status in listOf(
                HttpStatusCode.TooManyRequests,
                HttpStatusCode.RequestTimeout,
                HttpStatusCode.InternalServerError,
                HttpStatusCode.ServiceUnavailable,
            )) {
                handler = { respond("", status) }
                assertEquals(status.toString(), PageFetch.Failed, api().fetchHead(URL))
            }
        }

    @Test
    fun networkError_isFailed() =
        runBlocking {
            handler = { throw IOException("offline") }
            assertEquals(PageFetch.Failed, api().fetchHead(URL))
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun noAnswerFor10Seconds_isFailed() =
        runTest {
            handler = { awaitCancellation() }
            val result = async(start = CoroutineStart.UNDISPATCHED) { api().fetchHead(URL) }
            assertEquals(PageFetch.Failed, result.await())
            assertEquals(PageImageApi.TIMEOUT_MILLIS, testScheduler.currentTime)
        }

    private companion object {
        const val URL = "https://example.com/post"
    }
}
