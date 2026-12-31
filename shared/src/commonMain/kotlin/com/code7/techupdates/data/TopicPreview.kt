package com.code7.techupdates.data

import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.KeywordMatch
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.cleanKeywords
import kotlinx.coroutines.CancellationException

/** What the keywords of a topic would bring, for "Add a topic". */
sealed interface TopicPreviewResult {
    data class Found(
        /** Stories of this week that match. */
        val count: Int,
        /** There are hits beyond the page that was asked: [count] is a lower bound ("100+"). */
        val more: Boolean,
        /** Up to three: by points from Hacker News, the newest from the sites. */
        val top: List<Story>,
        /** Counted in the stored headlines of the followed sites, because Hacker News is off. */
        val fromSites: Boolean,
    ) : TopicPreviewResult

    /** "Couldn't check right now". */
    data object Failed : TopicPreviewResult
}

interface TopicPreview {
    suspend fun check(keywords: List<String>): TopicPreviewResult
}

/** One request for a page of this week's hits, or the stored site headlines while Hacker News is off. */
class DefaultTopicPreview(
    private val api: HnApi,
    private val siteHeadlines: suspend () -> List<Story>,
    private val hackerNewsOn: suspend () -> Boolean,
    private val nowEpochSec: () -> Long = { currentTimeMillis() / MILLIS_PER_SECOND },
) : TopicPreview {
    override suspend fun check(keywords: List<String>): TopicPreviewResult =
        try {
            val words = cleanKeywords(keywords)
            when {
                words.isEmpty() -> TopicPreviewResult.Found(0, more = false, top = emptyList(), fromSites = false)
                hackerNewsOn() -> fromHackerNews(words)
                else -> fromSites(words)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
        ) {
            TopicPreviewResult.Failed
        }

    private suspend fun fromHackerNews(keywords: List<String>): TopicPreviewResult {
        val topic = FeedTopic(PREVIEW_ID, builtIn = null, name = null, keywords = keywords, visible = true)
        val request = FeedQuery(FeedType.WEEK, topic.id, ownTopic = topic).buildRequest(nowEpochSec())
        val result = api.search(request.copy(params = request.params + ("hitsPerPage" to PAGE_SIZE.toString())))
        val matching = result.stories.filter { topic.matches(it.title) }
        return TopicPreviewResult.Found(
            count = matching.size,
            more = result.nbPages > 1,
            top = matching.sortedByDescending { it.points }.take(TOP),
            fromSites = false,
        )
    }

    private suspend fun fromSites(keywords: List<String>): TopicPreviewResult {
        val since = nowEpochSec() - FeedQuery.WEEK_SECONDS
        val matching =
            siteHeadlines()
                .filter { it.createdAtEpochSec >= since && KeywordMatch.matchesAny(it.title, keywords) }
                .distinctBy { it.id }
        return TopicPreviewResult.Found(
            count = matching.size,
            more = false,
            top = matching.sortedByDescending { it.createdAtEpochSec }.take(TOP),
            fromSites = true,
        )
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val PREVIEW_ID = "preview"
        const val PAGE_SIZE = 100
        const val TOP = 3
    }
}
