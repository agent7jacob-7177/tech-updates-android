package com.code7.techupdates.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

/** URL and size of a cached article, newest first, for the size cap. */
data class ArticleSize(
    val url: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Int,
)

/** The persistent article cache (see `ArticleCache`). */
@Dao
interface ArticleDao {
    /** The article at [url] if it was fetched after [minFetchedAt]. */
    @Query("SELECT * FROM article_cache WHERE url = :url AND fetched_at > :minFetchedAt")
    suspend fun fresh(
        url: String,
        minFetchedAt: Long,
    ): ArticleEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM article_cache WHERE url = :url AND fetched_at > :minFetchedAt)")
    suspend fun hasFresh(
        url: String,
        minFetchedAt: Long,
    ): Boolean

    @Upsert
    suspend fun upsert(entity: ArticleEntity)

    @Query("DELETE FROM article_cache WHERE fetched_at <= :cutoff")
    suspend fun deleteFetchedBefore(cutoff: Long)

    @Query("SELECT url, size_bytes FROM article_cache ORDER BY fetched_at DESC")
    suspend fun sizesNewestFirst(): List<ArticleSize>

    @Query("DELETE FROM article_cache WHERE url IN (:urls)")
    suspend fun delete(urls: List<String>)

    @Query("SELECT COUNT(*) FROM article_cache")
    suspend fun count(): Int

    @Query("DELETE FROM article_cache")
    suspend fun clear()
}
