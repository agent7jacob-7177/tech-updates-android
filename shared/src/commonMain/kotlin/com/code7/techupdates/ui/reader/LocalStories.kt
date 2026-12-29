package com.code7.techupdates.ui.reader

import com.code7.techupdates.data.FeedStories
import com.code7.techupdates.data.ReaderLibrary
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.data.StoryLookup
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.domain.sourceIdOfStory
import kotlinx.coroutines.flow.first

/**
 * Stories by id from what is on the device: the feed cache, then the library or, for a followed site's story, the
 * site's stored stories first.
 */
internal class LocalStories(
    private val stories: StoryLookup,
    private val library: ReaderLibrary,
    private val feedStories: FeedStories? = null,
    private val sourceSettings: SourceSettings? = null,
) {
    suspend fun find(id: String): ReaderStory? = lookUp(id)?.let { resolved(it) }

    /** [story] with the site it is from. */
    suspend fun resolved(story: Story): ReaderStory = ReaderStory(story, sourceOf(story))

    private suspend fun lookUp(id: String): Story? {
        val ofSite = sourceIdOfStory(id).let { it != null && it != Source.HN_ID }
        return stories.story(id) ?: (if (ofSite) feedStories?.story(id) else null) ?: library.savedStory(id)
    }

    private suspend fun sourceOf(story: Story): Source? =
        if (story.isFeedStory) {
            sourceSettings?.sources?.first()?.firstOrNull { it.id == story.sourceId }
        } else {
            null
        }
}
