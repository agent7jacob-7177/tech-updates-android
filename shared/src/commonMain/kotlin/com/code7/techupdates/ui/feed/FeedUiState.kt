package com.code7.techupdates.ui.feed

import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.SourceSettings
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.domainOf
import com.code7.techupdates.domain.isFeedStory
import com.code7.techupdates.domain.opensInReader
import com.code7.techupdates.domain.stripHtml
import com.code7.techupdates.domain.tagTopic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Feed screen tabs; [id] is the web app's tab id persisted in settings. */
enum class FeedTab(
    val id: String,
    val type: FeedType,
) {
    TOP("top", FeedType.TOP),
    LATEST("new", FeedType.LATEST),
    WEEK("week", FeedType.WEEK),
    ;

    companion object {
        /**
         * Unknown ids fall back to [TOP]: "For you" and the library tabs, which are their own screens, and "sites",
         * the "My sites" tab that older builds saved.
         */
        fun fromId(id: String?): FeedTab = entries.firstOrNull { it.id == id } ?: TOP
    }
}

/** One row of the "Sites" filter: a source that is on. */
data class SiteUi(
    val id: String,
    val name: String,
    /** For the site's icon. */
    val domain: String,
)

/** One story card, with everything the card shows precomputed (JS `card(h)`). */
data class StoryCardUi(
    val story: Story,
    /** `domainOf(url) || "news.ycombinator.com"`. */
    val domain: String,
    /** First shown topic, in the user's order, that matches the title ([tagTopic]); null when none. */
    val topic: FeedTopic?,
    /** Plain-text excerpt of Ask HN / Show HN text, "" when none. */
    val excerpt: String,
    val isSaved: Boolean,
    /** "For you" only: why the story was picked, shown as "Because you read about …". */
    val why: List<String> = emptyList(),
    /** Feed stories: the name of the source, shown instead of [domain] (which then is the source's site). */
    val sourceName: String? = null,
    /** [com.code7.techupdates.domain.opensInReader]: false for a story that opens on its site. */
    val opensInReader: Boolean = story.opensInReader(null),
) {
    val faviconUrl: String get() = "https://icons.duckduckgo.com/ip3/$domain.ico"

    /** JS: `points >= 300 ? "hot" : ""`. */
    val isHot: Boolean get() = story.points >= HOT_POINTS

    companion object {
        const val HOT_POINTS = 300
        const val FALLBACK_DOMAIN = "news.ycombinator.com"
    }
}

/** Precomputes what `StoryRow` shows for this story (shared by the feed and the library). */
fun Story.toCard(
    saved: Boolean,
    topics: List<FeedTopic> = FeedTopic.Defaults,
) = StoryCardUi(
    story = this,
    domain = domainOf(url).ifEmpty { StoryCardUi.FALLBACK_DOMAIN },
    topic = tagTopic(title, topics),
    excerpt = stripHtml(storyText),
    isSaved = saved,
)

/** [toCard] that names a feed story after its [source] rather than after the article's domain. */
fun Story.toCard(
    saved: Boolean,
    source: Source?,
    topics: List<FeedTopic> = FeedTopic.Defaults,
): StoryCardUi {
    val card = toCard(saved, topics)
    if (!isFeedStory || source == null) return card
    return card.copy(
        opensInReader = opensInReader(source),
        domain =
            domainOf(source.siteUrl).ifEmpty {
                card.domain
            },
        sourceName = source.name,
    )
}

/** Every source, on or off, by id: saved stories keep their source's name while it is off. */
internal fun SourceSettings?.byId(): Flow<Map<String, Source>> =
    this?.sources?.map { all -> all.associateBy { it.id } } ?: flowOf(emptyMap())

sealed interface FeedContent {
    /** First load of a feed: skeleton cards. */
    data object Loading : FeedContent

    /** Nothing could be loaded (no cache either): error with Retry. */
    data object Error : FeedContent

    data class Stories(
        /** Visible cards; already-read stories are hidden (JS `render`). */
        val cards: List<StoryCardUi>,
        /** How many loaded stories were hidden because they were already read. */
        val hiddenCount: Int,
        /** Whether the first card is shown "featured" (bigger title). */
        val showFeatured: Boolean,
        val canLoadMore: Boolean,
        val isAppending: Boolean,
        val appendFailed: Boolean,
        /** When non-null the network failed and these are saved stories fetched at this time. */
        val offlineSinceEpochSec: Long?,
        /** Reference time for `timeAgo` labels. */
        val nowEpochSec: Long,
    ) : FeedContent {
        val isEmpty: Boolean get() = cards.isEmpty()

        /** Highest score in the list: a full heat bar. */
        val maxPoints: Int = cards.maxOfOrNull { it.story.points } ?: 0
    }
}

data class FeedUiState(
    val tab: FeedTab = FeedTab.TOP,
    val topicId: String = "",
    /** The user's topics, also the hidden ones; null while they are being read. */
    val topics: List<FeedTopic>? = FeedTopic.Defaults,
    /** Raw search field text (the applied query is debounced and trimmed). */
    val searchText: String = "",
    /** The applied (debounced, trimmed) search query. */
    val query: String = "",
    val content: FeedContent = FeedContent.Loading,
    /** Pull-to-refresh in progress (content stays visible). */
    val isRefreshing: Boolean = false,
    /** The sources that are on, for the "Sites" filter. */
    val sites: List<SiteUi> = emptyList(),
    /** The site the lists are narrowed to; "" is all of them. */
    val sourceId: String = "",
    /** No source is on, so Top, Latest and This week have nothing to list. */
    val noSource: Boolean = false,
    /** The list is of sites without Hacker News, and no headline of theirs is stored. */
    val noStoriesYet: Boolean = false,
    /** Only Hacker News stories are listed: they have ranks, and can be in points order. */
    val ranked: Boolean = true,
) {
    /** The filter is offered from two sources. */
    val showSiteFilter: Boolean get() = sites.size >= 2
}

/** One-off events for the UI. */
sealed interface FeedEvent {
    /** A bookmark was toggled; show a snackbar with Undo. */
    data class LaterToggled(
        val story: Story,
        val saved: Boolean,
    ) : FeedEvent

    /** A story was marked read; show a snackbar with Undo. */
    data class MarkedRead(
        val receipt: ReadReceipt,
        /** The reader marked it on its way out, and has already answered that. */
        val fromReader: Boolean = false,
    ) : FeedEvent
}
