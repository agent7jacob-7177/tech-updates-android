package com.code7.techupdates.uitest

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsScreen
import com.code7.techupdates.ui.components.HeroImages
import com.code7.techupdates.ui.components.LocalHeroImages
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedContent
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.FeedUiState
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.SiteList
import com.code7.techupdates.ui.feed.StoryCardUi
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.foryou.ForYouActions
import com.code7.techupdates.ui.foryou.ForYouBrowse
import com.code7.techupdates.ui.foryou.ForYouScreen
import com.code7.techupdates.ui.foryou.ForYouUiState
import com.code7.techupdates.ui.library.LibraryActions
import com.code7.techupdates.ui.library.LibraryScreen
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.library.LibraryUiState
import com.code7.techupdates.ui.reader.EndPullState
import com.code7.techupdates.ui.reader.ReaderActions
import com.code7.techupdates.ui.reader.ReaderPreviewData
import com.code7.techupdates.ui.reader.ReaderScreen
import com.code7.techupdates.ui.settings.SettingsActions
import com.code7.techupdates.ui.settings.SettingsScreen
import com.code7.techupdates.ui.settings.SettingsUiState
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phone-sized screenshots of the main screens in light and dark. `testDebugUnitTest` compares them
 * with the goldens in `src/test/screenshots`; `recordRoborazziDebug` rewrites the goldens.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(
        name: String,
        theme: ThemeMode,
        readyText: String? = null,
        readyTag: String? = null,
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            // Fixed palette: dynamic colour would follow the wallpaper.
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false, content = content)
        }
        if (readyText != null) compose.awaitText(readyText, substring = true)
        if (readyTag != null) {
            compose.awaitCondition {
                compose.onAllNodesWithTag(readyTag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/${name}_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    private fun feed(theme: ThemeMode) = capture("feed_list", theme) { FeedScreen(UiFixtures.feed, FeedActions()) }

    /** Pictures in the list (task 2109): a story with one, one whose page has none, and a post without a link. */
    private fun feedPictures(theme: ThemeMode) =
        capture("feed_pictures", theme, readyTag = "news-item-0-image") {
            val cards = UiFixtures.feed.content as FeedContent.Stories
            val first = cards.cards[0]
            val noPicture =
                first.copy(
                    story =
                        first.story.copy(
                            id = "3",
                            url = "https://example.com/plain",
                            title = "A long story title that needs more than one line, to wrap beside a picture",
                        ),
                    isSaved = false,
                )
            val state = UiFixtures.feed.copy(content = cards.copy(cards = listOf(first, noPicture, cards.cards[1])))
            HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
            val source = FakeHeroImages(HeroPictures.URL, answers = mutableMapOf("https://example.com/plain" to null))
            CompositionLocalProvider(LocalHeroImages provides HeroImages(source, allowed = true)) {
                FeedScreen(state, FeedActions())
            }
        }

    private fun feedSearch(theme: ThemeMode) =
        capture("feed_search", theme) { FeedScreen(UiFixtures.search, FeedActions()) }

    private fun feedLoading(theme: ThemeMode) =
        capture("feed_loading", theme) { FeedScreen(FeedUiState(), FeedActions()) }

    private fun feedError(theme: ThemeMode) =
        capture("feed_error", theme) { FeedScreen(FeedUiState(content = FeedContent.Error), FeedActions()) }

    private fun feedEmpty(theme: ThemeMode) =
        capture("feed_empty_offline", theme) { FeedScreen(UiFixtures.emptyOffline, FeedActions()) }

    private fun sitesTop(theme: ThemeMode) =
        capture("sites_top", theme) { FeedScreen(UiFixtures.topWithSites, FeedActions()) }

    private fun sitesLatest(theme: ThemeMode) =
        capture("sites_latest", theme) { FeedScreen(UiFixtures.latestSitesOnly, FeedActions()) }

    private fun sitesLargeFont(theme: ThemeMode) =
        capture("sites_large_font", theme) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, LARGE_FONT)) {
                FeedScreen(UiFixtures.topWithSites, FeedActions())
            }
        }

    /** What the sheet holds; the sheet itself is a window of its own. */
    private fun sitesSheet(theme: ThemeMode) =
        capture("sites_sheet", theme) { Surface { SiteList(UiFixtures.siteFilter, "lwn", {}) } }

    private fun sitesNoSource(theme: ThemeMode) =
        capture("sites_no_source", theme) { FeedScreen(UiFixtures.noSource, FeedActions()) }

    private fun sitesNoStories(theme: ThemeMode) =
        capture("sites_no_stories", theme) { FeedScreen(UiFixtures.noStoriesYet, FeedActions()) }

    private fun forYou(theme: ThemeMode) = capture("for_you_insights", theme) { ForYou(UiFixtures.forYouRanked) }

    private fun forYouLearning(theme: ThemeMode) = capture("for_you_learning", theme) { ForYou(UiFixtures.forYouCold) }

    @Composable
    private fun ForYou(state: ForYouUiState) =
        ForYouScreen(state, ForYouBrowse(), ForYouActions(), FeedActions(), UiFixtures.FOR_YOU_NOW)

    private fun libraryEmpty(theme: ThemeMode) =
        capture("library_empty", theme) { LibraryScreen(LibraryUiState(isLoading = false), LibraryActions()) }

    private fun card1(now: Long) =
        StoryCardUi(
            story =
                Story(
                    "1",
                    "Uncovering Hidden TCP Throttling in the Linux Kernel",
                    "https://cdn77.com/tcp",
                    "josefinaspidlen",
                    331,
                    37,
                    now - 50_400L,
                    null,
                ),
            domain = "cdn77.com",
            topic = FeedTopic.builtIn(com.code7.techupdates.domain.Topic.PROGRAMMING, visible = true),
            excerpt = "",
            isSaved = true,
        )

    private fun card2(now: Long) =
        StoryCardUi(
            story =
                Story(
                    "2",
                    "Roc version 0.1.0, eight years in the making",
                    "https://rtfeldman.com/roc",
                    "DrDeadCrash",
                    449,
                    119,
                    now - 54_000L,
                    null,
                ),
            domain = "rtfeldman.com",
            topic = FeedTopic.builtIn(com.code7.techupdates.domain.Topic.PROGRAMMING, visible = true),
            excerpt = "",
            isSaved = true,
        )

    private fun card3(now: Long) =
        StoryCardUi(
            story =
                Story(
                    "3",
                    "Nvdriver is a clean-room, open-source Rust Linux kernel driver for Nvidia GPUs",
                    "https://github.com/nvdriver",
                    "rreyes1979",
                    828,
                    415,
                    now - 54_000L,
                    null,
                ),
            domain = "github.com",
            topic = FeedTopic.builtIn(com.code7.techupdates.domain.Topic.HARDWARE, visible = true),
            excerpt = "",
            isSaved = true,
        )

    private fun card4(now: Long) =
        StoryCardUi(
            story =
                Story(
                    "4",
                    "A Visual Guide to Agent Harnesses",
                    "https://newsletter.maartengrootendorst.com/harnesses",
                    "mariuz",
                    201,
                    34,
                    now - 39_600L,
                    null,
                ),
            domain = "newsletter.maartengrootendorst.com",
            topic = FeedTopic.builtIn(com.code7.techupdates.domain.Topic.AI, visible = true),
            excerpt = "",
            isSaved = true,
        )

    private fun fourLibraryCards() =
        with(PreviewData.NOW) { listOf(card1(this), card2(this), card3(this), card4(this)) }

    private fun libraryList(theme: ThemeMode) =
        capture("library_list", theme) {
            LibraryScreen(
                LibraryUiState(
                    tab = LibraryTab.LATER,
                    laterCount = 4,
                    readCount = 14,
                    isLoading = false,
                    cards = fourLibraryCards(),
                    nowEpochSec = PreviewData.NOW,
                ),
                LibraryActions(),
            )
        }

    private fun reader(theme: ThemeMode) =
        // The Markdown is parsed off the main thread: wait for its last paragraph.
        capture("reader_article", theme, readyText = "announcement") {
            ReaderScreen(ReaderPreviewData.article, ReaderActions())
        }

    /** Pulled up past the end, a little over halfway to "Release to mark read" (#333). */
    private fun readerHero(theme: ThemeMode) =
        capture("reader_hero", theme, readyText = "announcement") {
            HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
            CompositionLocalProvider(
                LocalHeroImages provides HeroImages(FakeHeroImages(HeroPictures.URL), allowed = true),
            ) {
                ReaderScreen(ReaderPreviewData.article, ReaderActions())
            }
        }

    private fun readerEndPull(theme: ThemeMode) =
        capture("reader_end_pull", theme, readyText = "announcement") {
            ReaderScreen(ReaderPreviewData.article, ReaderActions(), endPull = remember { EndPullState(0.6f) })
        }

    private fun readerNote(theme: ThemeMode) =
        capture("reader_note", theme) { ReaderScreen(ReaderPreviewData.failed, ReaderActions()) }

    private fun comments(theme: ThemeMode) =
        capture("comments", theme) { CommentsScreen(CommentsPreviewData.ready, CommentsActions()) }

    private fun components(theme: ThemeMode) = capture("components", theme) { ComponentGallery() }

    private fun settings(theme: ThemeMode) =
        capture("settings", theme) {
            SettingsScreen(
                SettingsUiState(
                    isLoading = false,
                    themeMode = theme,
                    versionLabel = "v0.1.0 (1)",
                    sourceNames = emptyList(),
                ),
                SettingsActions(),
            )
        }

    @Test fun feedList_light() = feed(ThemeMode.LIGHT)

    @Test fun feedList_dark() = feed(ThemeMode.DARK)

    @Test fun feedPictures_light() = feedPictures(ThemeMode.LIGHT)

    @Test fun feedPictures_dark() = feedPictures(ThemeMode.DARK)

    @Test fun feedSearch_light() = feedSearch(ThemeMode.LIGHT)

    @Test fun feedSearch_dark() = feedSearch(ThemeMode.DARK)

    @Test fun feedLoading_light() = feedLoading(ThemeMode.LIGHT)

    @Test fun feedLoading_dark() = feedLoading(ThemeMode.DARK)

    @Test fun feedError_light() = feedError(ThemeMode.LIGHT)

    @Test fun feedError_dark() = feedError(ThemeMode.DARK)

    @Test fun feedEmptyOffline_light() = feedEmpty(ThemeMode.LIGHT)

    @Test fun feedEmptyOffline_dark() = feedEmpty(ThemeMode.DARK)

    @Test fun sitesTop_light() = sitesTop(ThemeMode.LIGHT)

    @Test fun sitesTop_dark() = sitesTop(ThemeMode.DARK)

    @Test fun sitesLatest_light() = sitesLatest(ThemeMode.LIGHT)

    @Test fun sitesLatest_dark() = sitesLatest(ThemeMode.DARK)

    @Test fun sitesLargeFont_light() = sitesLargeFont(ThemeMode.LIGHT)

    @Test fun sitesLargeFont_dark() = sitesLargeFont(ThemeMode.DARK)

    @Test fun sitesSheet_light() = sitesSheet(ThemeMode.LIGHT)

    @Test fun sitesSheet_dark() = sitesSheet(ThemeMode.DARK)

    @Test fun sitesNoSource_light() = sitesNoSource(ThemeMode.LIGHT)

    @Test fun sitesNoSource_dark() = sitesNoSource(ThemeMode.DARK)

    @Test fun sitesNoStories_light() = sitesNoStories(ThemeMode.LIGHT)

    @Test fun sitesNoStories_dark() = sitesNoStories(ThemeMode.DARK)

    @Test fun forYouInsights_light() = forYou(ThemeMode.LIGHT)

    @Test fun forYouInsights_dark() = forYou(ThemeMode.DARK)

    @Test fun forYouLearning_light() = forYouLearning(ThemeMode.LIGHT)

    @Test fun forYouLearning_dark() = forYouLearning(ThemeMode.DARK)

    @Test fun libraryEmpty_light() = libraryEmpty(ThemeMode.LIGHT)

    @Test fun libraryEmpty_dark() = libraryEmpty(ThemeMode.DARK)

    @Test fun libraryList_light() = libraryList(ThemeMode.LIGHT)

    @Test fun libraryList_dark() = libraryList(ThemeMode.DARK)

    /** Mockup 3 of sources v2: a followed site's story, with no points and no comment button. */
    private fun readerSite(theme: ThemeMode) =
        capture("reader_site", theme, readyText = "announcement") {
            ReaderScreen(UiFixtures.siteArticle, ReaderActions())
        }

    @Test fun readerSite_light() = readerSite(ThemeMode.LIGHT)

    @Test fun readerSite_dark() = readerSite(ThemeMode.DARK)

    @Test fun readerArticle_light() = reader(ThemeMode.LIGHT)

    @Test fun readerArticle_dark() = reader(ThemeMode.DARK)

    @Test fun readerHero_light() = readerHero(ThemeMode.LIGHT)

    @Test fun readerHero_dark() = readerHero(ThemeMode.DARK)

    @Test fun readerEndPull_light() = readerEndPull(ThemeMode.LIGHT)

    @Test fun readerEndPull_dark() = readerEndPull(ThemeMode.DARK)

    @Test fun readerNote_light() = readerNote(ThemeMode.LIGHT)

    @Test fun readerNote_dark() = readerNote(ThemeMode.DARK)

    @Test fun comments_light() = comments(ThemeMode.LIGHT)

    @Test fun comments_dark() = comments(ThemeMode.DARK)

    @Test fun settings_light() = settings(ThemeMode.LIGHT)

    @Test fun settings_dark() = settings(ThemeMode.DARK)

    @Test fun components_light() = components(ThemeMode.LIGHT)

    @Test fun components_dark() = components(ThemeMode.DARK)

    private companion object {
        const val LARGE_FONT = 1.8f

        /** Up to 0.001% of pixels (about a dozen) may differ, to absorb anti-aliasing differences between CPUs. */
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
