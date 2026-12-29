package com.code7.techupdates.ui.reader

import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.domain.isHackerNews
import com.code7.techupdates.domain.opensInReader
import com.code7.techupdates.domain.safeUrl
import com.code7.techupdates.domain.sourceIdOfStory
import com.code7.techupdates.domain.urlEncode
import com.code7.techupdates.ui.feed.StoryCardUi

/** A friendly note shown in the reader instead of (or above) the article text. */
enum class ReaderNote {
    /** Under 80 words extracted: paywall, JS-only page or mostly media. */
    SHORT_PREVIEW,

    /** The reader service is throttling (HTTP 429). */
    RATE_LIMITED,

    /** The site refuses reader copies (HTTP 451 or 403), or its stories open on the site. */
    BLOCKED,

    /** Any other failure: 5xx, timeout, offline, empty answer. */
    FETCH_FAILED,
}

/** The article area below the byline (JS `#r-content`). */
sealed interface ReaderBody {
    /** Skeleton lines while the article text is fetched. */
    data object Loading : ReaderBody

    /**
     * [storyHtml] is a self post's own text (HN HTML), [markdown] the tidied article text; either may
     * be null. [note] explains a short or missing article; [readingMinutes] is null for short texts.
     */
    data class Ready(
        val storyHtml: String? = null,
        val markdown: String? = null,
        val note: ReaderNote? = null,
        val readingMinutes: Int? = null,
    ) : ReaderBody
}

/**
 * True once there is an article to finish. A page whose text could not be fetched is so short that any scroll is
 * already past its end, so finishing it (by reaching the end or pulling past it) must not count as reading.
 */
val ReaderBody.canBeFinished: Boolean
    get() = this is ReaderBody.Ready && (note == null || note == ReaderNote.SHORT_PREVIEW)

/**
 * Header data for a resolved story (JS `renderShell`). [source] is the site of a feed story; null for Hacker News and
 * for a saved story of a removed site.
 */
data class ReaderStory(
    val story: Story,
    val source: Source? = null,
) {
    /** The article's domain: where "Continue on" goes. */
    val domain: String = domainOf(story.url).ifEmpty { StoryCardUi.FALLBACK_DOMAIN }

    /** What the top bar calls the story's origin: the followed site by name, else the article's domain. */
    val siteName: String = source?.takeIf { story.isFeedStory }?.name ?: domain
    private val siteDomain: String =
        source
            ?.takeIf { story.isFeedStory }
            ?.let { domainOf(it.siteUrl) }
            .orEmpty()
            .ifEmpty { domain }
    val faviconDomain: String get() = siteDomain
    val faviconUrl: String = "https://icons.duckduckgo.com/ip3/$siteDomain.ico"

    /** False for a story whose site does not allow reader copies: it is never asked for one. */
    val opensInReader: Boolean = story.opensInReader(source)
    val isHot: Boolean = story.points >= StoryCardUi.HOT_POINTS

    /** The article URL if it is http(s), else null (self posts). */
    val originalUrl: String? = safeUrl(story.url)
    val hnUrl: String = hnLink(story.id)

    /** Where "Open original" / "Open in browser" go: the article, or the HN thread for self posts. */
    val browserUrl: String get() = originalUrl ?: hnUrl
}

/** The story's page on Hacker News; "" (nothing to open or share) for a story that is not from Hacker News. */
fun hnLink(id: String): String = if (isHackerNews(id)) "https://news.ycombinator.com/item?id=" + urlEncode(id) else ""

data class ReaderUiState(
    val storyId: String,
    /** Null while the story is resolved by id, or if that failed ([storyFailed]). */
    val story: ReaderStory? = null,
    val storyFailed: Boolean = false,
    val body: ReaderBody = ReaderBody.Loading,
    val isSaved: Boolean = false,
    val isRead: Boolean = false,
    val nowEpochSec: Long = 0,
) {
    val isLoadingStory: Boolean get() = story == null && !storyFailed

    /** The story, or its article's text, could not be loaded: offline, refused or busy. */
    val hasNoText: Boolean
        get() = storyFailed || (body as? ReaderBody.Ready)?.note.let { it != null && it != ReaderNote.SHORT_PREVIEW }

    /** True for a story of a followed site, which has no Hacker News page to fall back to. */
    val isSiteStory: Boolean get() = sourceIdOfStory(storyId).let { it != null && it != Source.HN_ID }

    /** "Open in browser" target; "" only for a site's story that is not (yet) known. */
    val browserUrl: String get() = story?.browserUrl ?: hnLink(storyId)
}

/** One-off reader events, shown as snackbars. */
sealed interface ReaderEvent {
    data class LaterToggled(
        val saved: Boolean,
    ) : ReaderEvent

    /** [auto] = finished by scrolling to the end ("Finished. Moved to Read"). */
    data class MarkedRead(
        val receipt: ReadReceipt,
        val auto: Boolean,
    ) : ReaderEvent
}

/** The reader closes itself; [receipt] is set when closing also marked the story read. */
data class ReaderClose(
    val receipt: ReadReceipt?,
)
