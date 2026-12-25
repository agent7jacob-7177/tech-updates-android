package com.code7.techupdates.data.remote

// Contract for downloading and parsing feeds (task 2484); see "Sources" in docs/ARCHITECTURE.md.

/** Limits of feed requests (docs/SOURCES_PLAN.md). */
object FeedLimits {
    const val MAX_BYTES = 3 * 1024 * 1024
    const val TIMEOUT_MILLIS = 20_000L
    const val MAX_REDIRECTS = 5
    const val MAX_STORIES_PER_SITE = 50

    /** A server is not left alone for longer than this, whatever its `Retry-After` says. */
    const val MAX_RETRY_AFTER_SEC = 24 * 60 * 60L

    /** An entry without a date, on the first look at its site, counts as this old: the site does not take the top. */
    const val UNDATED_AGE_SEC = 24 * 60 * 60L

    /** Longer than any HTTP date; a longer `Retry-After` is not read as one. */
    const val MAX_DATE_CHARS = 64
}

/** The `ETag` and `Last-Modified` of an earlier answer, sent back so an unchanged feed is not sent again. */
data class FeedValidators(
    val etag: String? = null,
    val lastModified: String? = null,
)

enum class FeedFailure { NOT_HTTPS, NOT_PUBLIC, HTTP_STATUS, TOO_LARGE, TIMEOUT, NETWORK }

sealed interface FeedResponse {
    /** A 2xx answer. [url] is the address after redirects; [body] may be a feed or an HTML page. */
    class Fetched(
        val url: String,
        val body: ByteArray,
        val contentType: String?,
        val validators: FeedValidators,
    ) : FeedResponse

    /** HTTP 304. */
    data object NotModified : FeedResponse

    /** HTTP 429, or any error answer with `Retry-After`. */
    data class RateLimited(
        val retryAfterSec: Long?,
    ) : FeedResponse

    data class Failed(
        val reason: FeedFailure,
        val status: Int? = null,
    ) : FeedResponse
}

interface FeedFetcher {
    /** One GET over https. Never throws, except for cancellation. */
    suspend fun fetch(
        url: String,
        validators: FeedValidators = FeedValidators(),
    ): FeedResponse
}

/** One item of a feed. Texts are plain text; [link] is an absolute https address. */
data class FeedEntry(
    /** RSS `guid`, Atom `id` or RSS 1.0 `rdf:about`; null when the feed has none. */
    val guid: String?,
    val title: String,
    val link: String,
    /** "" when the feed names none. */
    val author: String,
    /** Null when the feed gives no readable date. */
    val publishedAtEpochSec: Long?,
)

data class ParsedFeed(
    /** Plain text, "" when the feed has none. */
    val title: String,
    val siteUrl: String?,
    /** In feed order. */
    val entries: List<FeedEntry>,
)

interface FeedParser {
    /**
     * RSS 2.0, RSS 1.0 or Atom; null when [body] is none of them. [contentType] helps find the
     * encoding; relative links are resolved against [baseUrl]. Never throws.
     */
    fun parse(
        body: ByteArray,
        contentType: String?,
        baseUrl: String,
    ): ParsedFeed?
}
