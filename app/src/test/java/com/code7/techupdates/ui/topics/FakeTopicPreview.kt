package com.code7.techupdates.ui.topics

import com.code7.techupdates.data.TopicPreview
import com.code7.techupdates.data.TopicPreviewResult
import com.code7.techupdates.ui.feed.story
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

fun found(
    count: Int,
    more: Boolean = false,
    fromSites: Boolean = false,
) = TopicPreviewResult.Found(
    count,
    more,
    List(minOf(count, 3)) { story("$it", "Story $it about kernels", points = 100 - it) },
    fromSites,
)

/** Answers [result] at once, or the next of [pending] when [held], also after the caller has given up. */
class FakeTopicPreview(
    var result: TopicPreviewResult = found(57),
) : TopicPreview {
    val asked = mutableListOf<List<String>>()
    val pending = mutableListOf<CompletableDeferred<TopicPreviewResult>>()
    var held = false

    override suspend fun check(keywords: List<String>): TopicPreviewResult {
        asked += keywords
        if (!held) return result
        val answer = CompletableDeferred<TopicPreviewResult>().also(pending::add)
        return withContext(NonCancellable) { answer.await() }
    }
}
