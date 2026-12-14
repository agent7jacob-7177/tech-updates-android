package com.code7.techupdates.data

import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.BlockedAuthorEntity
import com.code7.techupdates.data.local.HiddenCommentEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What the user chose not to see in comment threads (App Store guideline 1.2): single comments
 * ([hiddenIds], by Hacker News item id) and whole authors ([blockedAuthors]). Stored on the device only.
 */
interface CommentModeration {
    val hiddenIds: Flow<Set<Long>>

    /** Blocked user names, sorted. */
    val blockedAuthors: Flow<List<String>>

    suspend fun hide(commentId: Long)

    suspend fun show(commentId: Long)

    suspend fun block(author: String)

    suspend fun unblock(author: String)
}

/** Room-backed [CommentModeration]. [now] returns epoch millis. */
class RoomCommentModeration(
    db: AppDatabase,
    private val now: () -> Long = ::currentTimeMillis,
) : CommentModeration {
    private val dao = db.moderationDao()

    override val hiddenIds: Flow<Set<Long>> = dao.hiddenIds().map { it.toSet() }

    override val blockedAuthors: Flow<List<String>> = dao.blockedAuthors()

    override suspend fun hide(commentId: Long) = dao.hide(HiddenCommentEntity(commentId, now()))

    override suspend fun show(commentId: Long) = dao.show(commentId)

    override suspend fun block(author: String) {
        if (author.isNotEmpty()) dao.block(BlockedAuthorEntity(author, now()))
    }

    override suspend fun unblock(author: String) = dao.unblock(author)
}
