package com.code7.techupdates.data

import com.code7.techupdates.data.local.ArticleEntity
import com.code7.techupdates.data.remote.PageCopy
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.data.remote.ReaderCopy
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import kotlinx.coroutines.CancellationException

/** What the reader screen needs to fetch article text (a seam for fakes in tests). */
fun interface ArticleSource {
    /** Markdown of the article at [url]; failures carry a [ReaderException]. */
    suspend fun article(url: String): Result<String>

    /** The article at [url] if it can be shown without the network, else null. */
    suspend fun cached(url: String): String? = null
}

/**
 * Article text: the persistent [cache] first, then the Jina reader ([ReaderApi], which keeps a small
 * in-memory LRU of its own). Successful fetches are written to the cache. A saved copy that starts with menus and
 * was never checked for them (task 3194) is fetched anew, and is served only when that fails.
 */
class ArticleRepository(
    private val api: ReaderApi,
    private val cache: ArticleCache,
    /** Pause before a second reader request of a fetch ahead. */
    private val prefetchPauseMillis: Long = PrefetchPolicy.PAUSE_MILLIS,
) : ArticleSource,
    ArticlePrefetch {
    override suspend fun article(url: String): Result<String> {
        val saved = cache.entry(url)
        if (saved != null && !saved.isOutdated()) return Result.success(saved.markdown)
        val fetched = fetch(url).map { it.markdown }
        return if (saved != null && fetched.isFailure) Result.success(saved.markdown) else fetched
    }

    /** Null for an outdated copy too, so that the reader asks [article], which falls back to it offline. */
    override suspend fun cached(url: String): String? = cache.entry(url)?.takeUnless { it.isOutdated() }?.markdown

    override suspend fun isCached(url: String): Boolean = cache.contains(url)

    /**
     * Makes sure the article at [url] is in the cache (for background prefetch, #332). Does nothing
     * when it already is; otherwise fetches and stores it. The failure is returned, not thrown. A 429 on the
     * second request is returned as a failure although the whole page was stored.
     */
    override suspend fun prefetch(url: String): Result<Unit> {
        if (isCached(url)) return Result.success(Unit)
        return fetch(url, prefetchPauseMillis).fold(
            onSuccess = { copy -> copy.rateLimit?.let { Result.failure(it) } ?: Result.success(Unit) },
            onFailure = { Result.failure(it) },
        )
    }

    private fun ArticleEntity.isOutdated() = !menusChecked && PageCopy.startsWithMenus(markdown)

    private suspend fun fetch(
        url: String,
        pauseMillis: Long = 0,
    ): Result<ReaderCopy> =
        try {
            Result.success(api.copy(url, pauseMillis).also { cache.put(url, it.markdown, it.menusChecked) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: ReaderException) {
            Result.failure(e)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            Result.failure(ReaderException(ReaderFailure.NETWORK, cause = e))
        }
}
