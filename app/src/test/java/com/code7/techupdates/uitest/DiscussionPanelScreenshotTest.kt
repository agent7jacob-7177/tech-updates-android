package com.code7.techupdates.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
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
import com.code7.techupdates.ui.comments.CommentsUiState
import com.code7.techupdates.ui.common.LocalWindowWidth
import com.code7.techupdates.ui.common.WithWindowSizeClass
import com.code7.techupdates.ui.discussion.DiscussionPanel
import com.code7.techupdates.ui.discussion.LocalPickedStory
import com.code7.techupdates.ui.discussion.PickedStory
import com.code7.techupdates.ui.discussion.discussionPanelWidth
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
import com.code7.techupdates.ui.sidebar.AppSidebar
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
 * The Expanded layout with the discussion panel: sidebar, list with the picked row marked, panel. Light and dark, the
 * panel empty and with a thread, on News, For you and Library.
 */
abstract class DiscussionPanelScreenshots(
    private val prefix: String,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val picked = PreviewData.cards[0].story

    /** The thread of the picked story, in the state the panel is in once it has loaded. */
    private val thread: CommentsUiState =
        CommentsPreviewData.ready.copy(
            storyId = picked.id,
            story = picked.copy(numComments = CommentsPreviewData.thread.total),
        )

    private fun capture(
        name: String,
        selection: SidebarSelection,
        dark: Boolean,
        withThread: Boolean,
        list: @Composable () -> Unit,
    ) {
        compose.setContent {
            Code7Theme(darkTheme = dark, dynamicColor = false) {
                WithWindowSizeClass(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxSize()) {
                        AppSidebar(TopLevelItems, selection, SidebarCounts(later = 2, read = 14), SidebarActions())
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            CompositionLocalProvider(
                                LocalPickedStory provides PickedStory(picked.id.takeIf { withThread }),
                            ) { list() }
                        }
                        DiscussionPanel(
                            state = thread.takeIf { withThread },
                            actions = CommentsActions(),
                            onClose = {},
                            modifier = Modifier.width(discussionPanelWidth(LocalWindowWidth.current)),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tablet_${prefix}_$name${if (dark) "_dark" else ""}.png",
            roborazziOptions = OPTIONS,
        )
    }

    private val news = SidebarSelection(Routes.NEWS, feed = FeedTab.TOP, topicId = "")
    private val forYou = SidebarSelection(Routes.FOR_YOU, topicId = "", topicTagPrefix = "foryou")
    private val library = SidebarSelection(Routes.LIBRARY, libraryTab = LibraryTab.LATER)

    private val feedList = @Composable { FeedScreen(UiFixtures.feed, FeedActions()) }
    private val forYouList =
        @Composable {
            ForYouScreen(
                UiFixtures.forYouRanked,
                ForYouBrowse(),
                ForYouActions(),
                FeedActions(),
                UiFixtures.FOR_YOU_NOW,
            )
        }
    private val libraryList =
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

    @Test fun panelEmpty() = capture("panel_empty", news, dark = false, withThread = false, list = feedList)

    @Test fun panelEmptyDark() = capture("panel_empty", news, dark = true, withThread = false, list = feedList)

    @Test fun panelThread() = capture("panel_thread", news, dark = false, withThread = true, list = feedList)

    @Test fun panelThreadDark() = capture("panel_thread", news, dark = true, withThread = true, list = feedList)

    @Test fun forYouThread() = capture("panel_for_you", forYou, dark = false, withThread = true, list = forYouList)

    @Test fun forYouThreadDark() = capture("panel_for_you", forYou, dark = true, withThread = true, list = forYouList)

    @Test fun libraryThread() = capture("panel_library", library, dark = false, withThread = true, list = libraryList)

    @Test fun libraryThreadDark() =
        capture(
            "panel_library",
            library,
            dark = true,
            withThread = true,
            list = libraryList,
        )

    private companion object {
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}

/** 1280x800 dp: the 420 dp panel. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiscussionPanelLandscapeScreenshotTest : DiscussionPanelScreenshots("landscape")

/** 1133x744 dp, an iPad mini on its side: the 360 dp panel. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_MINI_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiscussionPanelIpadMiniScreenshotTest : DiscussionPanelScreenshots("ipad_mini")
