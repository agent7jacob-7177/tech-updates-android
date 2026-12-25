package com.code7.techupdates.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HiddenSiteDao {
    /** Newest first. */
    @Query("SELECT * FROM hidden_sites ORDER BY hidden_at DESC, domain ASC")
    fun observeAll(): Flow<List<HiddenSiteEntity>>

    @Upsert
    suspend fun upsert(site: HiddenSiteEntity)

    @Query("DELETE FROM hidden_sites WHERE domain = :domain")
    suspend fun delete(domain: String)
}
