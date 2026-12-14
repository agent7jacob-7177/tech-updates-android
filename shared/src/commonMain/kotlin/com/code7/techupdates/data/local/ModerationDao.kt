package com.code7.techupdates.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Hidden comments and blocked authors (task 1116). */
@Dao
interface ModerationDao {
    @Query("SELECT comment_id FROM hidden_comments")
    fun hiddenIds(): Flow<List<Long>>

    @Query("SELECT author FROM blocked_authors ORDER BY author COLLATE NOCASE")
    fun blockedAuthors(): Flow<List<String>>

    @Upsert
    suspend fun hide(entity: HiddenCommentEntity)

    @Query("DELETE FROM hidden_comments WHERE comment_id = :id")
    suspend fun show(id: Long)

    @Upsert
    suspend fun block(entity: BlockedAuthorEntity)

    @Query("DELETE FROM blocked_authors WHERE author = :author")
    suspend fun unblock(author: String)
}
