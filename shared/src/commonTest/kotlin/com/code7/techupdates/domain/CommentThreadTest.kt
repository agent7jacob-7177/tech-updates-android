package com.code7.techupdates.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommentThreadTest {
    private fun c(
        id: Long,
        text: String? = "c$id",
        vararg kids: Comment,
    ) = Comment(id, author = "u$id", text = text, createdAtEpochSec = 100 + id, children = kids.toList())

    // 1 (2 replies: 2 -> 3), 4 (no replies), 5 deleted w/o replies (dropped), 6 deleted with a reply 7
    private val tree =
        listOf(
            c(4),
            c(1, "one", c(2, "two", c(3))),
            c(5, null),
            c(6, null, c(7)),
        )

    private fun ids(nodes: List<ThreadNode>) = nodes.map { it.id }

    @Test
    fun flatten_preOrderMostActiveFirst_dropsEmptyLeaves() {
        val thread = CommentThread.of(tree)
        assertEquals(listOf(1L, 2L, 3L, 6L, 7L, 4L), ids(thread.nodes))
        assertEquals(listOf(0, 1, 2, 0, 1, 0), thread.nodes.map { it.depth })
    }

    @Test
    fun total_countsCommentsWithText() {
        assertEquals(5, CommentThread.of(tree).total) // 1,2,3,4,7
        assertTrue(CommentThread.of(listOf(c(1, null))).isEmpty)
        assertTrue(CommentThread.EMPTY.isEmpty)
    }

    @Test
    fun deletedWithReplies_isKeptWithoutText() {
        val node = CommentThread.of(tree).nodes.first { it.id == 6L }
        assertEquals(null, node.html)
        assertEquals(1, node.replyCount)
    }

    @Test
    fun replyCount_countsDirectRepliesAndTheirComments() {
        val nodes = CommentThread.of(tree).nodes.associateBy { it.id }
        assertEquals(2, nodes.getValue(1).replyCount)
        assertEquals(1, nodes.getValue(2).replyCount)
        assertEquals(0, nodes.getValue(3).replyCount)
        assertFalse(nodes.getValue(4).hasReplies)
    }

    @Test
    fun replyCount_countsDeletedRepliesThatHaveChildren() {
        // JS: rest.reduce((s, k) => s + 1 + countDesc(k)) counts the deleted reply itself
        val thread = CommentThread.of(listOf(c(1, "a", c(2, null, c(3)))))
        assertEquals(2, thread.nodes.first().replyCount)
        assertEquals(2, thread.total)
    }

    @Test
    fun visible_hidesCollapsedSubtrees() {
        val thread = CommentThread.of(tree)
        assertEquals(ids(thread.nodes), ids(thread.visible(emptySet())))
        assertEquals(listOf(1L, 6L, 7L, 4L), ids(thread.visible(setOf(1L))))
        assertEquals(listOf(1L, 2L, 6L, 4L), ids(thread.visible(setOf(2L, 6L))))
        // a collapsed node inside a collapsed subtree doesn't matter
        assertEquals(listOf(1L, 6L, 7L, 4L), ids(thread.visible(setOf(1L, 2L))))
    }

    @Test
    fun defaultCollapsed_hidesRepliesBelowFirstLevel() {
        val thread = CommentThread.of(tree)
        assertEquals(setOf(2L), thread.defaultCollapsed())
        assertEquals(listOf(1L, 2L, 6L, 7L, 4L), ids(thread.visible(thread.defaultCollapsed())))
    }

    @Test
    fun collapsibleIds_areNodesWithReplies() {
        assertEquals(setOf(1L, 2L, 6L), CommentThread.of(tree).collapsibleIds)
    }

    @Test
    fun countDescendants_matchesJs() {
        assertEquals(2, CommentThread.countDescendants(tree[1]))
        assertEquals(1, CommentThread.countDescendants(tree[3]))
    }

    @Test
    fun deepThread_flattensWithoutQuadraticBlowUp() {
        var node = c(2_000)
        for (id in 1_999L downTo 1L) node = c(id, "c$id", node)
        val thread = CommentThread.of(listOf(node))
        assertEquals(2_000, thread.nodes.size)
        assertEquals(1_999, thread.nodes.last().depth)
        assertEquals(listOf(1L), ids(thread.visible(setOf(1L))))
    }

    // 1 (2 -> 3, 5), 4: author "u2" is blocked, comment 5 is hidden
    private val moderated = listOf(c(1, "one", c(2, "two", c(3)), c(5)), c(4))

    @Test
    fun masks_keepRowsInPlace_andMarkHiddenAndBlocked() {
        val plain = CommentThread.of(moderated)
        val thread = CommentThread.of(moderated, hidden = setOf(5L), blocked = setOf("u2"))
        assertEquals(ids(plain.nodes), ids(thread.nodes)) // the order does not jump when something is masked
        val masks = thread.nodes.associate { it.id to it.mask }
        assertEquals(CommentMask.NONE, masks.getValue(1))
        assertEquals(CommentMask.BLOCKED, masks.getValue(2))
        assertEquals(CommentMask.NONE, masks.getValue(3))
        assertEquals(CommentMask.HIDDEN, masks.getValue(5))
    }

    @Test
    fun masks_blockedWinsOverHidden_andDeletedCommentsAreNeverMasked() {
        val thread = CommentThread.of(tree, hidden = setOf(1L, 5L, 6L), blocked = setOf("u1"))
        val masks = thread.nodes.associate { it.id to it.mask }
        assertEquals(CommentMask.BLOCKED, masks.getValue(1))
        assertEquals(CommentMask.NONE, masks.getValue(6)) // deleted: nothing to hide
    }

    @Test
    fun counts_leaveOutHiddenAndBlockedComments() {
        val thread = CommentThread.of(moderated, hidden = setOf(5L), blocked = setOf("u2"))
        assertEquals(5, CommentThread.of(moderated).total)
        assertEquals(3, thread.total) // 1, 3 and 4 can be read; 2 is blocked and 5 hidden
        val nodes = thread.nodes.associateBy { it.id }
        // Under 1: rows 2 and 5 are masked (not counted); 3, below 2, is readable and counts.
        assertEquals(1, nodes.getValue(1).replyCount)
        assertEquals(1, nodes.getValue(2).replyCount)
    }

    @Test
    fun counts_matchWhatACollapsedNodeHides() {
        val thread = CommentThread.of(moderated, hidden = setOf(5L))
        val node = thread.nodes.first { it.id == 1L }
        // Collapsing 1 hides rows 2, 3 and 5; 5 is hidden by the user so "2 replies" are readable.
        assertEquals(2, node.replyCount)
        assertEquals(listOf(1L, 4L), ids(thread.visible(setOf(1L))))
        assertEquals(4, thread.total)
    }

    @Test
    fun allMasked_isNotEmpty() {
        val thread = CommentThread.of(listOf(c(1)), hidden = setOf(1L))
        assertFalse(thread.isEmpty)
        assertEquals(0, thread.total)
    }
}
