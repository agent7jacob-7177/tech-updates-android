package com.code7.techupdates.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedItemDao {
    /** Newest first. */
    @Query("SELECT * FROM feed_items ORDER BY published_at DESC, story_id ASC")
    fun observeAll(): Flow<List<FeedItemEntity>>

    @Query("SELECT * FROM feed_items WHERE story_id = :storyId")
    suspend fun get(storyId: String): FeedItemEntity?

    @Query("SELECT * FROM feed_items WHERE source_id = :sourceId")
    suspend fun forSource(sourceId: String): List<FeedItemEntity>

    /** The stored stories of [sourceId] become [items], which must all be of that source. */
    @Transaction
    suspend fun replaceForSource(
        sourceId: String,
        items: List<FeedItemEntity>,
    ) {
        require(items.all { it.sourceId == sourceId }) { "Items of another source than $sourceId" }
        deleteForSource(sourceId)
        upsertAll(items)
    }

    @Upsert
    suspend fun upsertAll(items: List<FeedItemEntity>)

    @Query("DELETE FROM feed_items WHERE source_id = :sourceId")
    suspend fun deleteForSource(sourceId: String)
}
