package com.code7.techupdates.uitest

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.local.SwipeHintSettings
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.reader.FakeArticles
import com.code7.techupdates.ui.reader.FakeStoryLookup
import com.code7.techupdates.ui.reader.LoadAhead
import com.code7.techupdates.ui.reader.ReaderBody
import com.code7.techupdates.ui.reader.ReaderModels
import com.code7.techupdates.ui.reader.ReaderNavigation
import com.code7.techupdates.ui.reader.ReaderPagesViewModel
import com.code7.techupdates.ui.reader.ReaderPreviewData
import com.code7.techupdates.ui.reader.ReaderRoute
import com.code7.techupdates.ui.reader.ReaderViewModel
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The first reader with a next article: "Swipe left for the next article" above the dock. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwipeHintScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val neverSeen =
        object : SwipeHintSettings {
            override val swipeHintSeen = MutableStateFlow(false)

            override suspend fun setSwipeHintSeen() = Unit
        }

    private fun models(): ReaderModels {
        val preview = ReaderPreviewData.article
        val story = checkNotNull(preview.story).story
        val lookup = FakeStoryLookup()
        val articles = FakeArticles()
        for (id in ORDER) lookup.remember(story.copy(id = id))
        articles.cache[checkNotNull(story.url)] = checkNotNull((preview.body as ReaderBody.Ready).markdown)
        return ReaderModels(
            page = { id ->
                viewModelFactory {
                    initializer {
                        ReaderViewModel(id, lookup, FakeLibrarySource(), articles, FakeLearner(), nowMillis = {
                            preview.nowEpochSec * 1_000
                        })
                    }
                }
            },
            pages = { order, opened ->
                viewModelFactory {
                    initializer {
                        val ahead = LoadAhead(order, opened, MutableStateFlow(false)) { Result.success(Unit) }
                        ReaderPagesViewModel(order, opened, ahead, neverSeen)
                    }
                }
            },
        )
    }

    private fun capture(theme: ThemeMode) {
        val models = models()
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                ReaderRoute(ORDER.first(), ORDER, ReaderNavigation({}, {}), models)
            }
        }
        compose.awaitText("announcement", substring = true)
        compose.waitForIdle()
        compose.onNodeWithTag("reader-swipe-hint").assertIsDisplayed()
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/reader_swipe_hint_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    @Test fun swipeHint_light() = capture(ThemeMode.LIGHT)

    @Test fun swipeHint_dark() = capture(ThemeMode.DARK)

    private companion object {
        val ORDER = listOf("1", "2")
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
