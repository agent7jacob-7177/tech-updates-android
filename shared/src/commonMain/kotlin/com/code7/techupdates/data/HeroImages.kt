package com.code7.techupdates.data

import androidx.sqlite.SQLiteException
import com.code7.techupdates.data.local.ArticleImageDao
import com.code7.techupdates.data.local.ArticleImageEntity
import com.code7.techupdates.data.remote.PageFetch
import com.code7.techupdates.data.remote.PageImageApi
import com.code7.techupdates.domain.safeUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What is known about an article's preview picture without asking the network. */
sealed interface HeroImageLookup {
    /** Never looked at, or the remembered answer has expired. */
    data object Unknown : HeroImageLookup

    /** The page has no usable picture. */
    data object None : HeroImageLookup

    data class Found(
        val url: String,
    ) : HeroImageLookup
}

/** What the UI needs to show an article's preview picture (a seam for fakes in tests). */
interface HeroImageSource {
    /** The preview picture (an https URL) of the article at [articleUrl], or null. May use the network. */
    suspend fun find(articleUrl: String): String?

    /** What is remembered about [articleUrl]; never uses the network. */
    suspend fun cached(articleUrl: String): HeroImageLookup
}

/** Limits of the hero image lookup, in one place. */
object HeroImagePolicy {
    /** A found picture is remembered for 7 days. */
    const val FOUND_MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000

    /** "This page has no picture" is remembered for 24 hours. */
    const val NONE_MAX_AGE_MILLIS = 24L * 60 * 60 * 1000

    /** After a network error, timeout, 429 or 5xx the URL is not tried again for 10 minutes (memory only). */
    const val RETRY_AFTER_FAILURE_MILLIS = 10L * 60 * 1000

    /** At most this many rows are kept; the oldest go first. */
    const val MAX_ROWS = 1000

    /** At most this many pages are fetched at the same time. */
    const val MAX_CONCURRENT = 4
}

/**
 * Finds and remembers each article's preview picture (task 2106): the page's `og:image` / `twitter:image`
 * (see [HeroImageParser]), read from the start of the page by [PageImageApi]. Answers are kept in Room
 * (`article_images`); failures that say nothing about the page are only held in memory, to not retry.
 *
 * Two callers asking for the same URL share one request, which runs in [scope] so that cancelling one
 * caller does not fail the other (it is cancelled when the last caller leaves). SQLite errors count as a
 * miss, as in [ArticleCache].
 */
class HeroImageRepository(
    private val api: PageImageApi,
    private val dao: ArticleImageDao,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val nowMillis: () -> Long = ::currentTimeMillis,
    private val maxRows: Int = HeroImagePolicy.MAX_ROWS,
) : HeroImageSource {
    private val permits = Semaphore(HeroImagePolicy.MAX_CONCURRENT)
    private val mutex = Mutex()

    /** Guarded by [mutex]. */
    private val inflight = HashMap<String, Call>()

    /** URL to the time of its last failure; guarded by [mutex]. Oldest first. */
    private val failures = LinkedHashMap<String, Long>()

    private class Call(
        val result: Deferred<String?>,
    ) {
        var waiters = 0
    }

    override suspend fun cached(articleUrl: String): HeroImageLookup {
        val key = pageKey(articleUrl) ?: return HeroImageLookup.None
        val row = orNull { dao.get(key) }
        val age = row?.let { nowMillis() - it.checkedAt }
        return when {
            row == null || age == null -> HeroImageLookup.Unknown
            row.imageUrl != null && age < HeroImagePolicy.FOUND_MAX_AGE_MILLIS -> HeroImageLookup.Found(row.imageUrl)
            row.imageUrl == null && age < HeroImagePolicy.NONE_MAX_AGE_MILLIS -> HeroImageLookup.None
            else -> HeroImageLookup.Unknown
        }
    }

    override suspend fun find(articleUrl: String): String? {
        val key = pageKey(articleUrl) ?: return null
        return when (val known = cached(articleUrl)) {
            is HeroImageLookup.Found -> known.url
            HeroImageLookup.None -> null
            HeroImageLookup.Unknown -> if (failedRecently(key)) null else shared(key)
        }
    }

    /** Drops expired rows and the oldest beyond the row cap, and forgets old failures. */
    suspend fun cleanup() {
        val now = nowMillis()
        orNull {
            dao.deleteExpired(now - HeroImagePolicy.NONE_MAX_AGE_MILLIS, now - HeroImagePolicy.FOUND_MAX_AGE_MILLIS)
            dao.trimTo(maxRows)
        }
        mutex.withLock { failures.entries.removeAll { now - it.value >= HeroImagePolicy.RETRY_AFTER_FAILURE_MILLIS } }
    }

    /** How many callers wait for the running request for [articleUrl]; lets tests know that a caller has joined it. */
    internal suspend fun waiters(articleUrl: String): Int =
        mutex.withLock { inflight[pageKey(articleUrl)]?.waiters ?: 0 }

    /** The key of an https article page; http pages and other schemes are never looked at. */
    private fun pageKey(articleUrl: String): String? = safeUrl(articleUrl)?.takeIf { it.startsWith("https://") }

    private suspend fun failedRecently(key: String): Boolean =
        mutex.withLock { failures[key]?.let { nowMillis() - it < HeroImagePolicy.RETRY_AFTER_FAILURE_MILLIS } ?: false }

    private suspend fun shared(key: String): String? {
        val call =
            mutex.withLock {
                inflight
                    .getOrPut(key) { Call(scope.async { load(key) }) }
                    .also { it.waiters++ }
            }
        try {
            return call.result.await()
        } finally {
            withContext(NonCancellable) {
                mutex.withLock {
                    if (--call.waiters == 0) {
                        if (inflight[key] === call) inflight.remove(key)
                        call.result.cancel()
                    }
                }
            }
        }
    }

    private suspend fun load(key: String): String? =
        when (val page = permits.withPermit { api.fetchHead(key) }) {
            is PageFetch.Html -> {
                HeroImageParser.parse(page.head, page.url).also { remember(key, it) }
            }

            PageFetch.NoPage -> {
                null.also { remember(key, null) }
            }

            PageFetch.Failed -> {
                null.also {
                    mutex.withLock {
                        failures.remove(key)
                        failures[key] = nowMillis()
                        while (failures.size > maxRows) failures.remove(failures.keys.first())
                    }
                }
            }
        }

    private suspend fun remember(
        key: String,
        image: String?,
    ) {
        orNull {
            dao.upsert(ArticleImageEntity(key, image, nowMillis()))
            cleanup()
        }
    }

    private suspend fun <T> orNull(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            null
        }
}
