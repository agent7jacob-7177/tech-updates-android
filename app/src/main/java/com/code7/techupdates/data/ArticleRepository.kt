package com.code7.techupdates.data

import com.code7.techupdates.data.remote.ReaderApi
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
 * in-memory LRU of its own). Successful fetches are written to the cache.
 */
class ArticleRepository(
    private val api: ReaderApi,
    private val cache: ArticleCache,
) : ArticleSource {
    override suspend fun article(url: String): Result<String> = cache.get(url)?.let { Result.success(it) } ?: fetch(url)

    override suspend fun cached(url: String): String? = cache.get(url)

    /** True if the article at [url] is in the persistent cache and still fresh. */
    suspend fun isCached(url: String): Boolean = cache.contains(url)

    /**
     * Makes sure the article at [url] is in the cache (for background prefetch, #332). Does nothing
     * when it already is; otherwise fetches and stores it. The failure is returned, not thrown.
     */
    suspend fun prefetch(url: String): Result<Unit> = if (isCached(url)) Result.success(Unit) else fetch(url).map { }

    private suspend fun fetch(url: String): Result<String> =
        try {
            Result.success(api.article(url).also { cache.put(url, it) })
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
