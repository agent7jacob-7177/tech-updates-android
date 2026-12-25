package com.code7.techupdates.data.remote

import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.domain.domainOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.takeFrom
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Downloads a feed (or the page that names it) over https only, under [FeedLimits]. Redirects are followed by
 * hand and must stay on https; the whole fetch, redirects included, gets one timeout.
 */
class FeedApi(
    engine: HttpClientEngine = uncachedHttpEngine(),
    /** Turns a `Retry-After` date into seconds from now. */
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
    private val userAgent: String = feedUserAgent(""),
) : FeedFetcher {
    private val client =
        HttpClient(engine) {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = FeedLimits.TIMEOUT_MILLIS
                socketTimeoutMillis = FeedLimits.TIMEOUT_MILLIS
            }
        }

    override suspend fun fetch(
        url: String,
        validators: FeedValidators,
    ): FeedResponse =
        // The contract is "never throws": engines differ in what they throw for a bad address or connection.
        runCatching {
            withTimeoutOrNull(FeedLimits.TIMEOUT_MILLIS) { follow(url, validators) }
                ?: FeedResponse.Failed(FeedFailure.TIMEOUT)
        }.getOrElse { error ->
            when (error) {
                is CancellationException -> {
                    throw error
                }

                is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> {
                    FeedResponse.Failed(FeedFailure.TIMEOUT)
                }

                else -> {
                    FeedResponse.Failed(FeedFailure.NETWORK)
                }
            }
        }

    fun close() = client.close()

    private sealed interface Step {
        class Done(
            val response: FeedResponse,
        ) : Step

        class Redirect(
            val to: String,
            /** Of the answer that redirected; null for the address asked for. */
            val status: Int?,
        ) : Step
    }

    private suspend fun follow(
        start: String,
        validators: FeedValidators,
    ): FeedResponse {
        var step: Step = Step.Redirect(start, null)
        var requests = 0
        while (step is Step.Redirect && requests <= FeedLimits.MAX_REDIRECTS) {
            val refused = refusalOf(step.to)
            step =
                if (refused == null) {
                    requests++
                    fetchOnce(step.to, validators)
                } else {
                    Step.Done(FeedResponse.Failed(refused, step.status))
                }
        }
        return when (step) {
            is Step.Done -> step.response
            is Step.Redirect -> FeedResponse.Failed(FeedFailure.HTTP_STATUS, step.status)
        }
    }

    /** Why [url] is not asked, or null when it may be. */
    private fun refusalOf(url: String): FeedFailure? =
        when {
            !url.startsWith("https://", ignoreCase = true) || domainOf(url).isEmpty() -> FeedFailure.NOT_HTTPS
            !isPublicHost(hostOf(url)) -> FeedFailure.NOT_PUBLIC
            else -> null
        }

    private suspend fun fetchOnce(
        url: String,
        validators: FeedValidators,
    ): Step =
        client
            .prepareGet(url) {
                header(HttpHeaders.Accept, ACCEPT)
                header(HttpHeaders.UserAgent, userAgent)
                validators.etag?.let { header(HttpHeaders.IfNoneMatch, it) }
                validators.lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
            }.execute { response ->
                val status = response.status.value
                when {
                    status in REDIRECTS -> redirect(url, response)
                    status == HttpStatusCode.NotModified.value -> Step.Done(FeedResponse.NotModified)
                    status in SUCCESS -> Step.Done(read(url, response))
                    else -> Step.Done(error(response))
                }
            }

    private fun redirect(
        from: String,
        response: HttpResponse,
    ): Step {
        val status = response.status.value
        val location = response.headers[HttpHeaders.Location]?.trim().orEmpty()
        val target =
            if (location.isEmpty()) {
                null
            } else {
                runCatching { URLBuilder(from).takeFrom(location).buildString() }.getOrNull()
            }
        return if (target == null) {
            Step.Done(FeedResponse.Failed(FeedFailure.HTTP_STATUS, status))
        } else {
            Step.Redirect(target, status)
        }
    }

    private fun error(response: HttpResponse): FeedResponse {
        val status = response.status.value
        val wait = response.headers[HttpHeaders.RetryAfter]?.trim()?.let { retryAfterSeconds(it, nowEpochSec()) }
        // Some sites refuse with a 403 and "Retry-After: 0": that is a refusal, not a request to wait.
        val asksToWait = status >= FIRST_ERROR && wait != null && wait > 0
        return if (status == HttpStatusCode.TooManyRequests.value || asksToWait) {
            FeedResponse.RateLimited(wait)
        } else {
            FeedResponse.Failed(FeedFailure.HTTP_STATUS, status)
        }
    }

    private suspend fun read(
        url: String,
        response: HttpResponse,
    ): FeedResponse {
        val declared = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        val body = if (declared != null && declared > FeedLimits.MAX_BYTES) null else readBody(response)
        return if (body == null) {
            FeedResponse.Failed(FeedFailure.TOO_LARGE, response.status.value)
        } else {
            FeedResponse.Fetched(
                url = url,
                body = body,
                contentType = response.headers[HttpHeaders.ContentType],
                validators =
                    FeedValidators(
                        etag = response.headers[HttpHeaders.ETag],
                        lastModified = response.headers[HttpHeaders.LastModified],
                    ),
            )
        }
    }

    /** The body, or null as soon as it passes [FeedLimits.MAX_BYTES]. */
    private suspend fun readBody(response: HttpResponse): ByteArray? {
        val channel = response.bodyAsChannel()
        var bytes = ByteArray(CHUNK)
        var size = 0
        val chunk = ByteArray(CHUNK)
        var read = channel.readAvailable(chunk, 0, CHUNK)
        while (read >= 0 && size <= FeedLimits.MAX_BYTES) {
            if (size + read > bytes.size) bytes = bytes.copyOf(maxOf(bytes.size * 2, size + read))
            chunk.copyInto(bytes, size, 0, read)
            size += read
            read = channel.readAvailable(chunk, 0, CHUNK)
        }
        return if (size > FeedLimits.MAX_BYTES) null else bytes.copyOf(size)
    }

    private companion object {
        const val ACCEPT =
            "application/rss+xml, application/atom+xml, application/rdf+xml, application/xml;q=0.9, " +
                "text/xml;q=0.9, text/html;q=0.8, */*;q=0.5"
        const val MILLIS_PER_SECOND = 1000
        const val CHUNK = 8 * 1024
        const val FIRST_ERROR = 400
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
        val SUCCESS = 200..299
    }
}
