package com.code7.techupdates.data

import com.code7.techupdates.data.local.BlockedAuthorEntity
import com.code7.techupdates.data.local.HiddenCommentEntity
import com.code7.techupdates.data.local.inMemoryDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Task 1116: hiding comments and blocking authors persist in Room. */
@RunWith(RobolectricTestRunner::class)
class ModerationTest {
    private val db = inMemoryDb()
    private val dao = db.moderationDao()
    private val moderation = RoomCommentModeration(db, now = { 1_000L })

    @After fun tearDown() = db.close()

    @Test
    fun dao_hideAndShow() =
        runTest {
            dao.hide(HiddenCommentEntity(7, 1))
            dao.hide(HiddenCommentEntity(7, 2)) // hiding twice keeps one row
            dao.hide(HiddenCommentEntity(9, 3))
            assertEquals(setOf(7L, 9L), dao.hiddenIds().first().toSet())
            assertEquals(2, dao.hiddenIds().first().size)
            dao.show(7)
            assertEquals(listOf(9L), dao.hiddenIds().first())
        }

    @Test
    fun dao_blockedAuthors_areSortedIgnoringCase_andUnblock() =
        runTest {
            dao.block(BlockedAuthorEntity("zed", 1))
            dao.block(BlockedAuthorEntity("Alice", 2))
            dao.block(BlockedAuthorEntity("bob", 3))
            assertEquals(listOf("Alice", "bob", "zed"), dao.blockedAuthors().first())
            dao.unblock("bob")
            assertEquals(listOf("Alice", "zed"), dao.blockedAuthors().first())
        }

    @Test
    fun repository_exposesSetsAndRoundTrips() =
        runTest {
            moderation.hide(1)
            moderation.hide(2)
            moderation.block("pg")
            moderation.block("") // nothing to block
            assertEquals(setOf(1L, 2L), moderation.hiddenIds.first())
            assertEquals(listOf("pg"), moderation.blockedAuthors.first())
            moderation.show(1)
            moderation.unblock("pg")
            assertEquals(setOf(2L), moderation.hiddenIds.first())
            assertEquals(emptyList<String>(), moderation.blockedAuthors.first())
        }

    @Test
    fun authorsAreCaseSensitive_likeHackerNewsUserNames() =
        runTest {
            moderation.block("Pg")
            moderation.block("pg")
            assertEquals(listOf("Pg", "pg"), moderation.blockedAuthors.first())
        }
}
