package com.code7.techupdates.data.remote

import com.code7.techupdates.data.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.format.DateTimeComponents.Formats.RFC_1123
import kotlinx.io.IOException

/** Why the reader service couldn't give us article text. */
enum class ReaderFailure {
    /** HTTP 429: the free reader service is throttling us. */
    RATE_LIMITED,

    /** HTTP 451 or 403 ("domain blocked"): the site doesn't allow reader copies. */
    BLOCKED,

    /** HTTP 5xx or another non-2xx status. */
    SERVER,

    /** No answer within [ReaderApi.TIMEOUT_MILLIS]. */
    TIMEOUT,

    /** Connection problem (offline, DNS …). */
    NETWORK,

    /** A 2xx answer without any article text. */
    EMPTY,
}

/** [retryAfterMillis]: how long the service asked us to wait (HTTP `Retry-After` on a 429), if it said. */
class ReaderException(
    val failure: ReaderFailure,
    val status: Int? = null,
    cause: Throwable? = null,
    val retryAfterMillis: Long? = null,
) : IOException("Reader failed: $failure${status?.let { " (HTTP $it)" }.orEmpty()}", cause)

/**
 * A reader copy of an article. [rateLimit] is set when the second, article-only request was answered with HTTP 429:
 * [markdown] is then the whole page, and a caller that fetches ahead must stop. [menusChecked] is false when that
 * request got no real answer (throttled, timeout, connection): asking again later may still give the article alone.
 */
data class ReaderCopy(
    val markdown: String,
    val rateLimit: ReaderException? = null,
    val menusChecked: Boolean = true,
)

/**
 * Client for the public Jina reader (`GET https://r.jina.ai/<url>`), port of JS `getArticle`.
 * A copy that starts with menus is asked for once more, for the page's `<article>` only ([PageCopy]).
 * Successful results are kept in a small in-memory LRU cache ([cacheSize] articles).
 */
class ReaderApi(
    engine: HttpClientEngine = defaultHttpEngine(),
    private val baseUrl: String = BASE_URL,
    private val cacheSize: Int = CACHE_SIZE,
    private val nowMillis: () -> Long = ::currentTimeMillis,
) {
    private val client =
        HttpClient(engine) {
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = TIMEOUT_MILLIS
                connectTimeoutMillis = TIMEOUT_MILLIS
                socketTimeoutMillis = TIMEOUT_MILLIS
            }
        }

    private val mutex = Mutex()

    /** Least recently used first (insertion order, refreshed on every hit); guarded by [mutex]. */
    private val cache = LinkedHashMap<String, String>()

    /** The article at [url] as Markdown. Throws [ReaderException] on any failure. */
    suspend fun article(url: String): String = copy(url).markdown

    /**
     * As [article], and says whether the service throttled the second request. [pauseMillis] is waited before that
     * request, for callers that pace themselves. Throws [ReaderException] only when the first request fails.
     */
    suspend fun copy(
        url: String,
        pauseMillis: Long = 0,
    ): ReaderCopy {
        mutex.withLock { cache.remove(url)?.also { cache[url] = it } }?.let { return ReaderCopy(it) }
        val md = extractMarkdown(fetch(url)) ?: throw ReaderException(ReaderFailure.EMPTY)
        val copy = if (PageCopy.startsWithMenus(md)) articleOnly(url, md, pauseMillis) else ReaderCopy(md)
        if (copy.menusChecked) remember(url, copy.markdown)
        return copy
    }

    private suspend fun remember(
        url: String,
        markdown: String,
    ) = mutex.withLock {
        cache.remove(url)
        cache[url] = markdown
        while (cache.size > cacheSize) cache.remove(cache.keys.first())
    }

    /** The copy of the `<article>` alone; [wholePage] when there is none that can be used, whatever the reason. */
    private suspend fun articleOnly(
        url: String,
        wholePage: String,
        pauseMillis: Long,
    ): ReaderCopy {
        delay(pauseMillis)
        return try {
            val md = extractMarkdown(fetch(url, ARTICLE_SELECTOR))
            ReaderCopy(md?.takeIf { PageCopy.wordCount(it) >= PageCopy.MIN_ARTICLE_WORDS } ?: wholePage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ReaderException) {
            ReaderCopy(
                wholePage,
                rateLimit = e.takeIf { it.failure == ReaderFailure.RATE_LIMITED },
                menusChecked = e.failure !in PASSING_FAILURES,
            )
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
        ) {
            ReaderCopy(wholePage)
        }
    }

    /**
     * The service's whole answer for [url], header lines included, always asked anew: for the site check, which
     * reads the warnings above [MARKER]. Throws [ReaderException] on any failure.
     */
    suspend fun page(url: String): String = fetch(url)

    private suspend fun fetch(
        url: String,
        selector: String? = null,
    ): String {
        val result =
            try {
                Result.success(get(url, selector))
            } catch (e: HttpRequestTimeoutException) {
                Result.failure(ReaderException(ReaderFailure.TIMEOUT, cause = e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(e.toReaderException())
            }
        return result.getOrThrow()
    }

    private suspend fun get(
        url: String,
        selector: String?,
    ): String {
        val response = client.get(baseUrl + url) { selector?.let { header(SELECTOR_HEADER, it) } }
        val status = response.status.value
        if (status !in HTTP_OK_RANGE) {
            val retryAfter = response.headers[HttpHeaders.RetryAfter]?.let { parseRetryAfter(it, nowMillis()) }
            throw ReaderException(failureFor(status), status, retryAfterMillis = retryAfter)
        }
        return response.bodyAsText()
    }

    private fun IOException.toReaderException() =
        when (this) {
            is ReaderException -> {
                this
            }

            is ConnectTimeoutException, is SocketTimeoutException -> {
                ReaderException(
                    ReaderFailure.TIMEOUT,
                    cause = this,
                )
            }

            else -> {
                ReaderException(ReaderFailure.NETWORK, cause = this)
            }
        }

    fun close() = client.close()

    companion object {
        const val BASE_URL = "https://r.jina.ai/"

        /** JS aborts the reader fetch after 30 s. */
        const val TIMEOUT_MILLIS = 30_000L
        const val CACHE_SIZE = 20
        const val MARKER = "Markdown Content:"

        /** Tells the reader service which part of the page to copy. */
        const val SELECTOR_HEADER = "X-Target-Selector"
        private const val ARTICLE_SELECTOR = "article"

        /** Failures that say nothing about the page itself. */
        private val PASSING_FAILURES =
            setOf(ReaderFailure.RATE_LIMITED, ReaderFailure.TIMEOUT, ReaderFailure.NETWORK)
        private const val MILLIS_PER_SECOND = 1000L
        private val HTTP_OK_RANGE = 200..299
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_UNAVAILABLE_FOR_LEGAL_REASONS = 451

        /** The text after [MARKER] (or the whole body without one), trimmed; null when empty. */
        fun extractMarkdown(body: String): String? {
            val i = body.indexOf(MARKER)
            val md = (if (i >= 0) body.substring(i + MARKER.length) else body).trim()
            return md.ifEmpty { null }
        }

        /**
         * An HTTP `Retry-After` value in milliseconds from now: delta-seconds ("120") or an HTTP date
         * ("Wed, 02 Dec 2026 10:00:00 GMT"). Null when it can't be parsed; never negative.
         */
        fun parseRetryAfter(
            value: String,
            nowMillis: Long,
        ): Long? {
            val text = value.trim()
            text.toLongOrNull()?.let { return if (it >= 0) it * MILLIS_PER_SECOND else null }
            return try {
                val at = RFC_1123.parse(text).toInstantUsingOffset().toEpochMilliseconds()
                (at - nowMillis).coerceAtLeast(0)
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        fun failureFor(status: Int): ReaderFailure =
            when (status) {
                HTTP_TOO_MANY_REQUESTS -> ReaderFailure.RATE_LIMITED
                HTTP_FORBIDDEN, HTTP_UNAVAILABLE_FOR_LEGAL_REASONS -> ReaderFailure.BLOCKED
                else -> ReaderFailure.SERVER
            }
    }
}
