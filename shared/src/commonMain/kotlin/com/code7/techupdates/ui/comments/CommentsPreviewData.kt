package com.code7.techupdates.ui.comments

import com.code7.techupdates.domain.Comment
import com.code7.techupdates.domain.CommentThread
import com.code7.techupdates.domain.Story

/** Sample data for previews. */
internal object CommentsPreviewData {
    const val NOW = 1_795_822_000L

    internal val comments =
        listOf(
            Comment(
                id = 1,
                author = "barbaudue710",
                text = "WebRTC is <i>wild</i>. See <a href=\"https://example.com/rfc\">the RFC</a>.",
                createdAtEpochSec = NOW - 5_400,
                children =
                    listOf(
                        Comment(
                            id = 2,
                            author = null,
                            text = null,
                            createdAtEpochSec = 0,
                            children =
                                listOf(
                                    Comment(
                                        id = 3,
                                        author = "mlhpdx",
                                        text = "&gt; See the RFC.<p>Or DNS lookups, with <code>dig</code>.",
                                        createdAtEpochSec = NOW - 900,
                                        children =
                                            listOf(Comment(4, "pg", "Exactly.", NOW - 60, emptyList())),
                                    ),
                                ),
                        ),
                        Comment(
                            id = 6,
                            author = "scanr",
                            text =
                                "Author here. This is the check:" +
                                    "<p><pre><code>pc = new RTCPeerConnection()\n" +
                                    "pc.onicecandidate = (e) =&gt; console.log(e.candidate?.address)\n</code></pre>",
                            createdAtEpochSec = NOW - 600,
                            children = emptyList(),
                        ),
                    ),
            ),
            Comment(5, "javcasas", "Time to disable it by default.", NOW - 3_600, emptyList()),
        )

    val thread = CommentThread.of(comments)

    val story =
        Story(
            id = "1",
            title = "WebRTC leaks are a privacy problem again, now via browser extensions",
            url = "https://www.example.com/webrtc",
            author = "scanr",
            points = 412,
            numComments = thread.total,
            createdAtEpochSec = NOW - 7_200,
            storyText = null,
        )

    val folded = setOf(3L)

    val rows = thread.visible(folded)

    val ready =
        CommentsUiState(
            storyId = story.id,
            story = story,
            content = CommentsContent.Ready(rows, folded, thread.total),
            nowEpochSec = NOW,
        )
}
