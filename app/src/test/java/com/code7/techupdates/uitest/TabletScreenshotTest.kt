package com.code7.techupdates.uitest

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.comments.CommentsActions
import com.code7.techupdates.ui.comments.CommentsPreviewData
import com.code7.techupdates.ui.comments.CommentsScreen
import com.code7.techupdates.ui.components.HeroImages
import com.code7.techupdates.ui.components.LocalHeroImages
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.foryou.ForYouActions
import com.code7.techupdates.ui.foryou.ForYouBrowse
import com.code7.techupdates.ui.foryou.ForYouScreen
import com.code7.techupdates.ui.library.LibraryActions
import com.code7.techupdates.ui.library.LibraryScreen
import com.code7.techupdates.ui.library.LibraryUiState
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

/** The main screens on tablet-sized windows (iPad, Android tablets): content stays in a centred column. */
abstract class TabletScreenshots(
    private val orientation: String,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun capture(
        name: String,
        readyText: String? = null,
        content: @Composable () -> Unit,
    ) {
        compose.setContent { Code7Theme(darkTheme = false, dynamicColor = false, content = content) }
        if (readyText != null) compose.awaitText(readyText, substring = true)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tablet_${orientation}_$name.png",
            roborazziOptions = OPTIONS,
        )
    }

    @Test fun readerHero() =
        capture("reader_hero", readyText = "announcement") {
            HeroPictures.install(HeroPictures.URL to HeroPictures.picture())
            CompositionLocalProvider(
                LocalHeroImages provides HeroImages(FakeHeroImages(HeroPictures.URL), allowed = true),
            ) {
                ReaderScreen(ReaderPreviewData.article, ReaderActions())
            }
        }

    @Test fun feed() = capture("feed") { FeedScreen(UiFixtures.feed, FeedActions()) }

    @Test fun forYou() =
        capture("for_you") {
            ForYouScreen(
                UiFixtures.forYouRanked,
                ForYouBrowse(),
                ForYouActions(),
                FeedActions(),
                UiFixtures.FOR_YOU_NOW,
            )
        }

    @Test fun library() =
        capture("library") {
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

    @Test fun reader() =
        capture("reader", readyText = "announcement") { ReaderScreen(ReaderPreviewData.article, ReaderActions()) }

    @Test fun comments() = capture("comments") { CommentsScreen(CommentsPreviewData.ready, CommentsActions()) }

    @Test fun settings() =
        capture("settings") {
            SettingsScreen(SettingsUiState(isLoading = false, versionLabel = "v0.1.0 (1)"), SettingsActions())
        }

    private companion object {
        /** The same anti-aliasing allowance as [ScreenshotTest]. */
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletPortraitScreenshotTest : TabletScreenshots("portrait")

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletLandscapeScreenshotTest : TabletScreenshots("landscape")
