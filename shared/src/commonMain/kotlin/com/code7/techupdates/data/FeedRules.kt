package com.code7.techupdates.data

import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.remote.FeedEntry
import com.code7.techupdates.data.remote.FeedLimits
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.feedStoryId

// The pure rules of "My sites" (docs/SOURCES_PLAN.md). Everything here reads text from feeds: keep it linear.

/**
 * What to keep of a fetch of [sourceId]: the [FeedLimits.MAX_STORIES_PER_SITE] newest of [entries] (in feed
 * order), given the [stored] rows of that source and the time [now].
 *
 * A stored entry keeps its time, unless the feed now dates it earlier. A date in the future becomes the time the
 * entry was first seen. An undated entry is timed by when it was first seen; one that is new to us but listed
 * below a known one is not new on the site, and goes right under the entry above it.
 */
internal fun feedItems(
    sourceId: String,
    entries: List<FeedEntry>,
    stored: List<FeedItemEntity>,
    now: Long,
): List<FeedItemEntity> {
    val known = stored.associateBy { it.storyId }
    val seen = HashSet<String>()
    var above: Long? = null
    val dated =
        entries.mapIndexedNotNull { index, entry ->
            val id = feedStoryId(sourceId, entry.guid?.takeIf { it.isNotBlank() } ?: entry.link)
            if (!seen.add(id)) return@mapIndexedNotNull null
            val old = known[id]?.publishedAt
            val date = entry.publishedAtEpochSec
            val previous = above
            val time =
                when {
                    old != null -> minOf(old, date ?: old)
                    date != null -> minOf(date, now)
                    stored.isEmpty() -> now - FeedLimits.UNDATED_AGE_SEC - index
                    previous != null -> previous - 1
                    else -> now - index
                }
            if (old != null || previous != null) above = time
            // Chosen by the feed's own date: a future-dated entry that dropped out would come back as new.
            (date ?: time) to FeedItemEntity(id, sourceId, entry.title, entry.link, entry.author, time)
        }
    return dated.sortedByDescending { it.first }.take(FeedLimits.MAX_STORIES_PER_SITE).map { it.second }
}

/**
 * What makes two links "the same address": scheme and fragment are ignored, the host is compared without `www.`
 * in lower case, a trailing `/` does not count and the query does.
 */
internal fun addressKey(url: String): String {
    val noFragment = url.trim().substringBefore('#')
    val rest = noFragment.substringAfter("://", noFragment)
    val end = rest.indexOfAny(charArrayOf('/', '?')).let { if (it < 0) rest.length else it }
    val host =
        rest
            .substring(0, end)
            .lowercase()
            .removeSuffix(":443")
            .removeSuffix(":80")
            .removePrefix("www.")
    val tail = rest.substring(end)
    val query = tail.indexOf('?').let { if (it < 0) "" else tail.substring(it) }
    return host + tail.substringBefore('?').trimEnd('/') + query
}

/** Whether [url] is on a hidden site or one of its subdomains. Posts without a link never are. */
internal fun isOnHiddenSite(
    url: String?,
    hidden: Collection<String>,
): Boolean {
    val domain = domainOf(url)
    return domain.isNotEmpty() && hidden.any { domain == it || domain.endsWith(".$it") }
}

/**
 * "My sites", newest first: the Hacker News [frontPage] without the [hidden] sites, and the [feeds] stories.
 * One entry per address: Hacker News wins, then whichever comes first in [feeds].
 */
internal fun mergeStories(
    frontPage: List<Story>,
    feeds: List<Story>,
    hidden: Collection<String>,
): List<Story> =
    (frontPage.filterNot { isOnHiddenSite(it.url, hidden) } + feeds)
        .distinctBy { story -> story.url?.let(::addressKey) ?: story.id }
        .sortedWith(compareByDescending<Story> { it.createdAtEpochSec }.thenBy { it.id })
