package com.code7.techupdates.ui.comments

import com.code7.techupdates.data.CommentModeration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [CommentModeration] for view-model and screen tests. */
class FakeModeration : CommentModeration {
    val hidden = MutableStateFlow<Set<Long>>(emptySet())
    val blocked = MutableStateFlow<Set<String>>(emptySet())

    override val hiddenIds: Flow<Set<Long>> = hidden
    override val blockedAuthors: Flow<List<String>> = blocked.map { it.sorted() }

    override suspend fun hide(commentId: Long) {
        hidden.value += commentId
    }

    override suspend fun show(commentId: Long) {
        hidden.value -= commentId
    }

    override suspend fun block(author: String) {
        blocked.value += author
    }

    override suspend fun unblock(author: String) {
        blocked.value -= author
    }
}
