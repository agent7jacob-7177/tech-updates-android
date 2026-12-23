package com.code7.techupdates.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

/** The remembered preview pictures (see `HeroImageRepository`). */
@Dao
interface ArticleImageDao {
    @Query("SELECT * FROM article_images WHERE page_url = :pageUrl")
    suspend fun get(pageUrl: String): ArticleImageEntity?

    @Upsert
    suspend fun upsert(entity: ArticleImageEntity)

    /**
     * Deletes rows without a picture checked at or before [noneCutoff],
     * and rows with one checked at or before [foundCutoff].
     */
    @Query(
        "DELETE FROM article_images WHERE " +
            "checked_at <= CASE WHEN image_url IS NULL THEN :noneCutoff ELSE :foundCutoff END",
    )
    suspend fun deleteExpired(
        noneCutoff: Long,
        foundCutoff: Long,
    )

    /** Keeps the [max] most recently checked rows. */
    @Query(
        "DELETE FROM article_images WHERE page_url IN " +
            "(SELECT page_url FROM article_images ORDER BY checked_at DESC, page_url LIMIT -1 OFFSET :max)",
    )
    suspend fun trimTo(max: Int)

    @Query("SELECT COUNT(*) FROM article_images")
    suspend fun count(): Int

    @Query("DELETE FROM article_images")
    suspend fun clear()
}
