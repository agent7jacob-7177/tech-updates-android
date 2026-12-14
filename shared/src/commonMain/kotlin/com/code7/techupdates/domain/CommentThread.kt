package com.code7.techupdates.domain

/**
 * One comment of a flattened thread. [depth] is 0 for top-level comments. [replyCount] is what a
 * collapsed node reports as "N replies": its shown direct replies plus their comments (JS
 * `rest.reduce((s, k) => s + 1 + countDesc(k), 0)`). Comments the user hid or blocked do not count: the
 * numbers are the comments one can read.
 */
data class ThreadNode(
    val id: Long,
    val author: String?,
    /** HN HTML, or null for a deleted comment that is kept because it has replies. */
    val html: String?,
    val createdAtEpochSec: Long,
    val depth: Int,
    val replyCount: Int,
    /** Hidden or by a blocked author: shown as a placeholder row, its replies stay in the list. */
    val mask: CommentMask = CommentMask.NONE,
) {
    val hasReplies: Boolean get() = replyCount > 0
}

/**
 * A comment tree flattened in display order (port of JS `renderComments` / `commentNode`), ready
 * for a lazy list. Comments with no text and no replies are dropped; siblings are ordered most
 * active first (by `countDesc`). Collapsing a node hides its whole subtree; [visible] skips hidden
 * subtrees in O(visible rows) using each node's precomputed subtree end.
 */
class CommentThread internal constructor(
    val nodes: List<ThreadNode>,
    private val subtreeEnd: IntArray,
    /** Comments with text in the whole thread (JS `countDesc(item)`). */
    val total: Int,
) {
    val isEmpty: Boolean get() = nodes.isEmpty()

    /** The rows to show when the nodes in [collapsed] have their replies hidden. */
    fun visible(collapsed: Set<Long>): List<ThreadNode> {
        val out = ArrayList<ThreadNode>(nodes.size)
        var i = 0
        while (i < nodes.size) {
            val node = nodes[i]
            out += node
            i = if (node.id in collapsed) subtreeEnd[i] else i + 1
        }
        return out
    }

    /**
     * Initially collapsed nodes: replies below the first level, like the web app which shows the
     * direct replies of a top-level comment and hides deeper threads behind "Show N replies".
     */
    fun defaultCollapsed(): Set<Long> = nodes.filter { it.depth >= 1 && it.hasReplies }.mapTo(HashSet()) { it.id }

    /** The ids of nodes that can be collapsed. */
    val collapsibleIds: Set<Long> by lazy { nodes.filter { it.hasReplies }.mapTo(HashSet()) { it.id } }

    companion object {
        val EMPTY = of(emptyList())

        /** Flattens the top-level [comments] of a story (with their nested replies). */
        fun of(
            comments: List<Comment>,
            hidden: Set<Long> = emptySet(),
            blocked: Set<String> = emptySet(),
        ): CommentThread = Flattener(hidden, blocked).run(comments)

        /** Descendants that have text (JS `countDesc`). */
        fun countDescendants(c: Comment): Int =
            c.children.sumOf { (if (it.text.isNullOrEmpty()) 0 else 1) + countDescendants(it) }
    }
}

/** Builds a [CommentThread]; descendant counts are memoised so big threads stay linear. */
private class Flattener(
    private val hidden: Set<Long>,
    private val blocked: Set<String>,
) {
    private val nodes = ArrayList<ThreadNode>()
    private val ends = ArrayList<Int>()

    /** Readable descendants (hidden and blocked ones excluded). */
    private val counts = identityCache<Comment, Int>()

    /** All descendants with text: the sort order must not change when a comment is hidden. */
    private val allCounts = identityCache<Comment, Int>()

    fun run(comments: List<Comment>): CommentThread {
        shown(comments).forEach { visit(it, 0) }
        val total = comments.sumOf { selfCount(it) + count(it) }
        return CommentThread(nodes, ends.toIntArray(), total)
    }

    private fun visit(
        c: Comment,
        depth: Int,
    ) {
        val kids = shown(c.children)
        val index = nodes.size
        nodes +=
            ThreadNode(
                id = c.id,
                author = c.author?.takeIf { it.isNotEmpty() },
                html = c.text?.takeIf { it.isNotEmpty() },
                createdAtEpochSec = c.createdAtEpochSec,
                depth = depth,
                replyCount = kids.sumOf { (if (maskOf(it) == CommentMask.NONE) 1 else 0) + count(it) },
                mask = maskOf(c),
            )
        ends += 0
        kids.forEach { visit(it, depth + 1) }
        ends[index] = nodes.size
    }

    /** Deleted comments (no text) are never masked: there is nothing to hide. */
    private fun maskOf(c: Comment): CommentMask =
        when {
            c.text.isNullOrEmpty() -> CommentMask.NONE
            c.author != null && c.author in blocked -> CommentMask.BLOCKED
            c.id in hidden -> CommentMask.HIDDEN
            else -> CommentMask.NONE
        }

    private fun selfCount(c: Comment) = if (c.text.isNullOrEmpty() || maskOf(c) != CommentMask.NONE) 0 else 1

    private fun count(c: Comment): Int = counts.getOrPut(c) { c.children.sumOf { selfCount(it) + count(it) } }

    private fun countAll(c: Comment): Int =
        allCounts.getOrPut(c) { c.children.sumOf { (if (it.text.isNullOrEmpty()) 0 else 1) + countAll(it) } }

    private fun shown(comments: List<Comment>): List<Comment> =
        comments
            .filter { !it.text.isNullOrEmpty() || it.children.isNotEmpty() }
            .sortedByDescending { countAll(it) }
}
