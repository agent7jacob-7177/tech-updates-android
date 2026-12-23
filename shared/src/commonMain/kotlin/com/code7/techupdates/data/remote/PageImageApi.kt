package com.code7.techupdates.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.URLParserException
import io.ktor.http.takeFrom
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

/** What fetching the top of an article page came to. */
sealed interface PageFetch {
    /** The page's HTML up to `</head>` (or [PageImageApi.MAX_BYTES]); [url] is the page after redirects. */
    data class Html(
        val url: String,
        val head: String,
    ) : PageFetch

    /** Definitely no page to read: HTTP 4xx, not HTML, or a redirect off https. Worth remembering. */
    data object NoPage : PageFetch

    /** Network error, timeout, HTTP 429 or 5xx. Says nothing about the page; do not remember it. */
    data object Failed : PageFetch
}

/**
 * Fetches only the start of an article page (task 2106), over https only: the body is read as a stream and
 * dropped at `</head>` or after [MAX_BYTES], whichever comes first. Redirects are followed by hand (at most
 * [MAX_REDIRECTS]) and must stay on https. The whole fetch, redirects included, gets [TIMEOUT_MILLIS].
 */
class PageImageApi(
    engine: HttpClientEngine = defaultHttpEngine(),
) {
    private val client =
        HttpClient(engine) {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = TIMEOUT_MILLIS
                socketTimeoutMillis = TIMEOUT_MILLIS
            }
        }

    /** The start of the page at [url] (an https URL; anything else is [PageFetch.NoPage]). */
    suspend fun fetchHead(url: String): PageFetch =
        try {
            withTimeoutOrNull(TIMEOUT_MILLIS) { follow(url) } ?: PageFetch.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            PageFetch.Failed
        } catch (_: URLParserException) {
            PageFetch.NoPage
        }

    private suspend fun follow(start: String): PageFetch {
        var url = start
        var redirects = 0
        while (url.startsWith("https://") && redirects <= MAX_REDIRECTS) {
            when (val step = fetchOnce(url)) {
                is Step.Redirect -> url = step.to
                is Step.Done -> return step.result
            }
            redirects++
        }
        return PageFetch.NoPage
    }

    private sealed interface Step {
        class Done(
            val result: PageFetch,
        ) : Step

        class Redirect(
            val to: String,
        ) : Step
    }

    private suspend fun fetchOnce(url: String): Step =
        client
            .prepareGet(url) { header(HttpHeaders.Accept, "text/html,application/xhtml+xml") }
            .execute { response ->
                val status = response.status.value
                when {
                    status in REDIRECTS -> redirectTarget(url, response)
                    status in SUCCESS -> Step.Done(readHead(url, response))
                    status in RETRY_LATER || status >= HTTP_SERVER_ERROR -> Step.Done(PageFetch.Failed)
                    else -> Step.Done(PageFetch.NoPage)
                }
            }

    private fun redirectTarget(
        from: String,
        response: HttpResponse,
    ): Step {
        val location = response.headers[HttpHeaders.Location]?.trim().orEmpty()
        val target =
            try {
                if (location.isEmpty()) null else URLBuilder(from).takeFrom(location).buildString()
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        return if (target != null &&
            target.startsWith("https://")
        ) {
            Step.Redirect(target)
        } else {
            Step.Done(PageFetch.NoPage)
        }
    }

    private suspend fun readHead(
        url: String,
        response: HttpResponse,
    ): PageFetch {
        val type = response.headers[HttpHeaders.ContentType]?.let { runCatching { ContentType.parse(it) }.getOrNull() }
        val isHtml = type != null && (type.match(ContentType.Text.Html) || type.match(XHTML))
        if (!isHtml) return PageFetch.NoPage
        val channel = response.bodyAsChannel()
        var bytes = ByteArray(CHUNK)
        var size = 0
        var done = false
        val chunk = ByteArray(CHUNK)
        while (!done && size < MAX_BYTES) {
            val n = channel.readAvailable(chunk, 0, minOf(CHUNK, MAX_BYTES - size))
            if (n < 0) {
                done = true
            } else {
                if (size + n > bytes.size) bytes = bytes.copyOf(maxOf(bytes.size * 2, size + n))
                chunk.copyInto(bytes, size, 0, n)
                val end = headEnd(bytes, maxOf(0, size - HEAD_END.length + 1), size + n)
                size = if (end >= 0) end else size + n
                done = end >= 0
            }
        }
        return PageFetch.Html(url, bytes.decodeToString(0, size))
    }

    /** Index just after the first `</head>` (any case) that ends before [until], searching from [from], else -1. */
    private fun headEnd(
        bytes: ByteArray,
        from: Int,
        until: Int,
    ): Int {
        for (i in from..until - HEAD_END.length) {
            if (HEAD_END.indices.all { bytes[i + it].toInt().toChar().lowercaseChar() == HEAD_END[it] }) {
                return i +
                    HEAD_END.length
            }
        }
        return -1
    }

    fun close() = client.close()

    companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** Never read more than this much of a page (512 KB). */
        const val MAX_BYTES = 512 * 1024
        const val MAX_REDIRECTS = 5
        private const val CHUNK = 8 * 1024
        private const val HEAD_END = "</head>"
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)
        private val SUCCESS = 200..299

        /** 408 and 429: the server asks us to come back later. */
        private val RETRY_LATER = setOf(408, 429)
        private const val HTTP_SERVER_ERROR = 500
        private val XHTML = ContentType("application", "xhtml+xml")
    }
}
