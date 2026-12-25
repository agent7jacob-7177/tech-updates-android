package com.code7.techupdates.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.Routes
import com.code7.techupdates.ui.TopLevelItems
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsScreen
import com.code7.techupdates.ui.common.LocalWindowHeight
import com.code7.techupdates.ui.common.WithWindowSizeClass
import com.code7.techupdates.ui.components.HeroImages
import com.code7.techupdates.ui.components.LocalHeroImages
import com.code7.techupdates.ui.discussion.DiscussionPanel
import com.code7.techupdates.ui.discussion.DiscussionSheetSpec
import com.code7.techupdates.ui.discussion.LocalPickedStory
import com.code7.techupdates.ui.discussion.PanelLayout
import com.code7.techupdates.ui.discussion.PickedStory
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.FeedTab
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.foryou.ForYouActions
import com.code7.techupdates.ui.foryou.ForYouBrowse
import com.code7.techupdates.ui.foryou.ForYouScreen
import com.code7.techupdates.ui.library.LibraryActions
import com.code7.techupdates.ui.library.LibraryScreen
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.library.LibraryUiState
import com.code7.techupdates.ui.reader.ReaderActions
import com.code7.techupdates.ui.reader.ReaderPreviewData
import com.code7.techupdates.ui.reader.ReaderScreen
import com.code7.techupdates.ui.settings.SettingsActions
import com.code7.techupdates.ui.settings.SettingsScreen
import com.code7.techupdates.ui.settings.SettingsUiState
import com.code7.techupdates.ui.sidebar.AppSidebar
import com.code7.techupdates.ui.sidebar.IconStrip
import com.code7.techupdates.ui.sidebar.SidebarActions
import com.code7.techupdates.ui.sidebar.SidebarCounts
import com.code7.techupdates.ui.sidebar.SidebarSelection
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The main screens on tablet-sized windows (iPad, Android tablets): content stays in a centred column, and on a
 * landscape tablet the sidebar is beside it.
 */
abstract class TabletScreenshotBase(
    private val orientation: String,
    /** Wide enough for the sidebar (Expanded): the four main screens are shown with it, as the app shell does. */
    private val withSidebar: Boolean = false,
    /** Tall (upright): the four main screens are shown with the icon strip, as the app shell does. */
    private val withStrip: Boolean = false,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    protected fun capture(
        name: String,
        readyText: String? = null,
        dark: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        compose.setContent { Code7Theme(darkTheme = dark, dynamicColor = false, content = content) }
        if (readyText != null) compose.awaitText(readyText, substring = true)
        compose.waitForIdle()
        val suffix = if (dark) "_dark" else ""
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tablet_${orientation}_$name$suffix.png",
            roborazziOptions = OPTIONS,
        )
    }

    /** One of the four main screens: with the sidebar on a wide window, as the app shell lays it out. */
    protected fun screen(
        name: String,
        selection: SidebarSelection,
        dark: Boolean = false,
        content: @Composable () -> Unit,
    ) = capture(name, dark = dark) {
        if (withSidebar) {
            WithWindowSizeClass(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxSize()) {
                    AppSidebar(TopLevelItems, selection, SidebarCounts(later = 2, read = 14), SidebarActions())
                    Box(Modifier.weight(1f).fillMaxHeight()) { content() }
                }
            }
        } else if (withStrip) {
            WithWindowSizeClass(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxSize()) {
                    IconStrip(TopLevelItems, selection.route, {})
                    Box(Modifier.weight(1f).fillMaxHeight()) { content() }
                }
            }
        } else {
            content()
        }
    }

    /**
     * The Tall layout with the discussion sheet: icon strip, the list with the picked row marked, and the sheet over
     * the full width below them, 45 % of the window's height, with the thread of the picked story.
     */
    protected fun withSheet(
        name: String,
        selection: SidebarSelection,
        dark: Boolean = false,
        content: @Composable () -> Unit,
    ) = capture(name, dark = dark) {
        val picked = PreviewData.cards[0].story
        val thread =
            CommentsPreviewData.ready.copy(
                storyId = picked.id,
                story = picked.copy(numComments = CommentsPreviewData.thread.total),
            )
        WithWindowSizeClass(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    IconStrip(TopLevelItems, selection.route, {})
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        CompositionLocalProvider(LocalPickedStory provides PickedStory(picked.id, docked = true)) {
                            content()
                        }
                    }
                }
                DiscussionPanel(
                    state = thread,
                    actions = CommentsActions(),
                    onClose = {},
                    modifier =
                        Modifier.fillMaxWidth().height(LocalWindowHeight.current * DiscussionSheetSpec.HEIGHT_SHARE),
                    layout = PanelLayout.Sheet,
                )
            }
        }
    }

    protected val feedScreen = @Composable { FeedScreen(UiFixtures.feed, FeedActions()) }
    protected val mySitesScreen = @Composable { FeedScreen(UiFixtures.mySites, FeedActions()) }
    protected val mySitesSelection =
        SidebarSelection(Routes.NEWS, feed = FeedTab.MY_SITES, showMySites = true)
    protected val forYouScreen =
        @Composable {
            ForYouScreen(
                UiFixtures.forYouRanked,
                ForYouBrowse(),
                ForYouActions(),
                FeedActions(),
                UiFixtures.FOR_YOU_NOW,
            )
        }
    protected val libraryScreen =
        @Composable {
            LibraryScreen(
                LibraryUiState(
                    laterCount = 2,
                    isLoading = false,
                    cards = PreviewData.cards,
                    nowEpochSec = PreviewData.NOW,
                ),
                LibraryActions(),
            )
        }
    protected val settingsScreen =
        @Composable {
            SettingsScreen(
                SettingsUiState(isLoading = false, versionLabel = "v0.1.0 (1)", sourceNames = listOf("Hacker News")),
                SettingsActions(),
            )
        }
    protected val newsSelection = SidebarSelection(Routes.NEWS, feed = FeedTab.TOP, topicId = "")
    protected val forYouSelection = SidebarSelection(Routes.FOR_YOU, topicId = "", topicTagPrefix = "foryou")
    protected val librarySelection = SidebarSelection(Routes.LIBRARY, libraryTab = LibraryTab.LATER)
    protected val settingsSelection = SidebarSelection(Routes.SETTINGS)
}

/** The screens on tablet-sized windows, with the tests common to the orientations. */
abstract class TabletScreenshots(
    orientation: String,
    withSidebar: Boolean = false,
    withStrip: Boolean = false,
) : TabletScreenshotBase(orientation, withSidebar, withStrip) {
    @Test fun readerHero() =
        capture("reader_hero", readyText = "announcement") {
            HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
            CompositionLocalProvider(
                LocalHeroImages provides HeroImages(FakeHeroImages(HeroPictures.URL), allowed = true),
            ) {
                ReaderScreen(ReaderPreviewData.article, ReaderActions())
            }
        }

    @Test fun feed() = screen("feed", newsSelection, content = feedScreen)

    @Test fun mySites() = screen("my_sites", mySitesSelection, content = mySitesScreen)

    @Test fun forYou() = screen("for_you", forYouSelection, content = forYouScreen)

    @Test fun library() = screen("library", librarySelection, content = libraryScreen)

    @Test fun reader() =
        capture("reader", readyText = "announcement") { ReaderScreen(ReaderPreviewData.article, ReaderActions()) }

    @Test fun comments() = capture("comments") { CommentsScreen(CommentsPreviewData.ready, CommentsActions()) }

    @Test fun settings() = screen("settings", settingsSelection, content = settingsScreen)
}

/** The same anti-aliasing allowance as [ScreenshotTest]. */
private val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletPortraitScreenshotTest : TabletScreenshots("portrait", withStrip = true) {
    @Test fun feedDark() = screen("feed", newsSelection, dark = true, content = feedScreen)

    @Test fun forYouDark() = screen("for_you", forYouSelection, dark = true, content = forYouScreen)

    @Test fun libraryDark() = screen("library", librarySelection, dark = true, content = libraryScreen)

    @Test fun settingsDark() = screen("settings", settingsSelection, dark = true, content = settingsScreen)

    @Test fun sheetNews() = withSheet("sheet_news", newsSelection, content = feedScreen)

    @Test fun sheetNewsDark() = withSheet("sheet_news", newsSelection, dark = true, content = feedScreen)

    @Test fun sheetLibrary() = withSheet("sheet_library", librarySelection, content = libraryScreen)

    @Test fun sheetLibraryDark() = withSheet("sheet_library", librarySelection, dark = true, content = libraryScreen)
}

/** An iPad mini held upright (744 x 1133): the sheet on the narrowest Tall window. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_MINI_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletMiniPortraitScreenshotTest : TabletScreenshotBase("ipad_mini_portrait", withStrip = true) {
    @Test fun sheetNews() = withSheet("sheet_news", newsSelection, content = feedScreen)

    @Test fun sheetNewsDark() = withSheet("sheet_news", newsSelection, dark = true, content = feedScreen)
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletLandscapeScreenshotTest : TabletScreenshots("landscape", withSidebar = true) {
    @Test fun feedDark() = screen("feed", newsSelection, dark = true, content = feedScreen)

    @Test fun forYouDark() = screen("for_you", forYouSelection, dark = true, content = forYouScreen)

    @Test fun libraryDark() = screen("library", librarySelection, dark = true, content = libraryScreen)

    @Test fun settingsDark() = screen("settings", settingsSelection, dark = true, content = settingsScreen)
}
