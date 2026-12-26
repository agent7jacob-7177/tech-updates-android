package com.code7.techupdates.uitest

import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.ui.feed.FeedContent
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.FeedUiState
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.SourceChipUi
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.foryou.ForYouContent
import com.code7.techupdates.ui.foryou.ForYouUiState
import com.code7.techupdates.ui.foryou.Insights
import com.code7.techupdates.ui.reader.ReaderPreviewData
import com.code7.techupdates.ui.reader.ReaderStory

/** Prebuilt UI states with a fixed clock ([PreviewData.NOW]), shared by UI and screenshot tests. */
object UiFixtures {
    private fun siteCard(
        source: String,
        domain: String,
        title: String,
        author: String,
        hoursAgo: Int,
        topic: Topic? = null,
    ) = StoryCardUi(
        story =
            Story(
                "f:${domain.substringBefore('.')}:$hoursAgo",
                title,
                "https://$domain/story",
                author,
                points = 0,
                numComments = 0,
                createdAtEpochSec = PreviewData.NOW - hoursAgo * HOUR,
                storyText = null,
                sourceId = domain.substringBefore('.'),
            ),
        domain = domain,
        topic = topic,
        excerpt = "",
        isSaved = false,
        sourceName = source,
    )

    /** A followed site's story in the reader; the text is a placeholder. */
    val siteArticle =
        ReaderPreviewData.article.copy(
            storyId = "f:eff:1",
            story =
                ReaderStory(
                    Story(
                        "f:eff:1",
                        "A story of a followed website",
                        "https://www.eff.org/story",
                        "Ann Author",
                        points = 0,
                        numComments = 0,
                        createdAtEpochSec = PreviewData.NOW - HOUR,
                        storyText = null,
                        sourceId = "eff",
                    ),
                    StarterSources.all.single { it.id == "eff" },
                ),
            isSaved = false,
            nowEpochSec = PreviewData.NOW,
        )

    /** The rows of mockups 6 and 7 of the sources feature, plus a feed without an author. */
    val mySites =
        FeedUiState(
            tab = FeedTab.MY_SITES,
            showMySites = true,
            sourceChips =
                listOf("hn" to "Hacker News", "theverge" to "The Verge", "lwn" to "LWN", "nasa" to "NASA")
                    .map { (id, name) -> SourceChipUi(id, name) },
            content =
                FeedContent.Stories(
                    cards =
                        listOf(
                            siteCard("LWN", "lwn.net", "Security updates for Friday", "jzb", 1, Topic.SECURITY),
                            siteCard(
                                "The Verge",
                                "theverge.com",
                                "Jensen Huang and the dark side of the founder myth",
                                "Elizabeth Lopatto",
                                2,
                            ),
                            siteCard("NASA", "nasa.gov", "A feed entry without an author", "", 4, Topic.SPACE),
                            PreviewData.cards[0],
                        ),
                    hiddenCount = 0,
                    showFeatured = false,
                    canLoadMore = false,
                    isAppending = false,
                    appendFailed = false,
                    offlineSinceEpochSec = null,
                    nowEpochSec = PreviewData.NOW,
                ),
        )

    val feed =
        FeedUiState(
            content =
                FeedContent.Stories(
                    cards = PreviewData.cards,
                    hiddenCount = 0,
                    showFeatured = true,
                    canLoadMore = false,
                    isAppending = false,
                    appendFailed = false,
                    offlineSinceEpochSec = null,
                    nowEpochSec = PreviewData.NOW,
                ),
        )

    private fun hit(
        card: StoryCardUi,
        title: String,
        domain: String,
        points: Int,
        topic: Topic,
    ) = card.copy(
        story = card.story.copy(title = title, points = points),
        domain = domain,
        topic = topic,
        isSaved = false,
    )

    private val searchHits =
        FeedContent.Stories(
            cards =
                listOf(
                    hit(
                        PreviewData.cards[0],
                        "Nvdriver is a clean-room, open-source Rust Linux kernel driver for Nvidia GPUs",
                        "github.com",
                        828,
                        Topic.HARDWARE,
                    ),
                    hit(
                        PreviewData.cards[1],
                        "Uncovering Hidden TCP Throttling in the Linux Kernel",
                        "cdn77.com",
                        331,
                        Topic.PROGRAMMING,
                    ),
                ),
            hiddenCount = 0,
            showFeatured = false,
            canLoadMore = false,
            isAppending = false,
            appendFailed = false,
            offlineSinceEpochSec = null,
            nowEpochSec = PreviewData.NOW,
        )

    val search = FeedUiState(searchText = "linux", query = "linux", content = searchHits)

    val emptyOffline =
        FeedUiState(
            topicId = Topic.SECURITY.id,
            content = searchHits.copy(cards = emptyList(), offlineSinceEpochSec = PreviewData.NOW - 1_800),
        )

    /** Two minutes after the picks were ranked. */
    const val FOR_YOU_NOW = PreviewData.NOW + 120

    private val picks =
        ForYouContent.Picks(
            cards =
                listOf(
                    PreviewData.cards[0].copy(isSaved = false, why = listOf("AI", "anthropic.com")),
                    PreviewData.cards[1].copy(why = listOf("rust")),
                ),
            hiddenCount = 0,
            updatedAtEpochSec = PreviewData.NOW,
        )

    val forYouRanked =
        ForYouUiState(
            content = picks,
            insights = Insights(isReady = true, positives = 12, interests = listOf("AI", "openai.com", "rust")),
        )

    /** Nothing learned yet. */
    val forYouNew =
        ForYouUiState(
            content = picks.copy(cards = PreviewData.cards),
            insights = Insights(isReady = false, positives = 0, interests = emptyList()),
        )

    /** On its way to the first ranking. */
    val forYouCold =
        ForYouUiState(
            content = picks.copy(cards = PreviewData.cards),
            insights = Insights(isReady = false, positives = 2, interests = emptyList()),
        )

    private const val HOUR = 3_600L
}
