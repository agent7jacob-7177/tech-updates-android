package com.code7.techupdates.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {
    /** Oldest first. */
    @Query("SELECT * FROM sources ORDER BY added_at ASC, id ASC")
    fun observeAll(): Flow<List<SourceEntity>>

    /** [observeAll] read once. */
    @Query("SELECT * FROM sources ORDER BY added_at ASC, id ASC")
    suspend fun all(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE id = :id")
    suspend fun get(id: String): SourceEntity?

    @Upsert
    suspend fun upsert(source: SourceEntity)

    @Query("DELETE FROM sources WHERE id = :id")
    suspend fun delete(id: String)
}
