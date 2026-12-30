package com.code7.techupdates.data

import androidx.sqlite.SQLiteException
import com.code7.techupdates.data.local.ArticleDao
import com.code7.techupdates.data.local.ArticleEntity

/** Limits of the persistent article cache, in one place. */
object ArticleCachePolicy {
    /** A cached article is served for this long after it was fetched (7 days). */
    const val MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000

    /** At most this many articles are kept; the oldest go first. */
    const val MAX_ENTRIES = 300

    /** At most this many bytes of Markdown are kept (~20 MB); the oldest go first. */
    const val MAX_BYTES = 20L * 1024 * 1024
}

/**
 * Persistent cache of reader copies (Room `article_cache`), so a story opens without a network round trip.
 * Entries are fresh for [maxAgeMillis]; every [put] drops expired entries and trims the cache to
 * [maxEntries] articles and [maxBytes] bytes, oldest first. Database errors are treated as a miss:
 * the cache only ever makes the reader faster, never breaks it.
 */
class ArticleCache(
    private val dao: ArticleDao,
    private val nowMillis: () -> Long = ::currentTimeMillis,
    private val maxAgeMillis: Long = ArticleCachePolicy.MAX_AGE_MILLIS,
    private val maxEntries: Int = ArticleCachePolicy.MAX_ENTRIES,
    private val maxBytes: Long = ArticleCachePolicy.MAX_BYTES,
) {
    /** The cached Markdown for [url] if it is still fresh, else null. */
    suspend fun get(url: String): String? = entry(url)?.markdown

    /** The cached row for [url] if it is still fresh, else null. */
    suspend fun entry(url: String): ArticleEntity? = orNull { dao.fresh(url, freshAfter()) }

    suspend fun contains(url: String): Boolean = orNull { dao.hasFresh(url, freshAfter()) } ?: false

    /** Stores [markdown] for [url] (fetched now; [menusChecked]: see [ArticleEntity]), then applies the caps. */
    suspend fun put(
        url: String,
        markdown: String,
        menusChecked: Boolean = true,
    ) {
        orNull {
            val size = markdown.encodeToByteArray().size
            dao.upsert(ArticleEntity(url, markdown, nowMillis(), size, menusChecked))
            cleanup()
        }
    }

    /** Drops expired articles, then the oldest ones beyond [maxEntries] or [maxBytes]. */
    suspend fun cleanup() {
        orNull {
            dao.deleteFetchedBefore(freshAfter())
            var bytes = 0L
            val evicted =
                dao.sizesNewestFirst().filterIndexed { i, row ->
                    bytes += row.sizeBytes
                    i >= maxEntries || bytes > maxBytes
                }
            evicted.map { it.url }.chunked(SQL_BATCH).forEach { dao.delete(it) }
        }
    }

    suspend fun clear() {
        orNull { dao.clear() }
    }

    private fun freshAfter() = nowMillis() - maxAgeMillis

    private suspend fun <T> orNull(block: suspend () -> T): T? =
        try {
            block()
        } catch (_: SQLiteException) {
            null
        }

    private companion object {
        /** Stays below SQLite's default limit of 999 bound parameters. */
        const val SQL_BATCH = 500
    }
}
