package com.code7.techupdates.uitest

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Story
import com.code7.techupdates.domain.ThemeMode
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_saved_later
import com.code7.techupdates.resources.feed_undo
import com.code7.techupdates.resources.ic_bookmark_filled
import com.code7.techupdates.ui.components.swipeActionsState
import com.code7.techupdates.ui.feed.FeedActions
import com.code7.techupdates.ui.feed.FeedContent
import com.code7.techupdates.ui.feed.FeedScreen
import com.code7.techupdates.ui.feed.FeedUiState
import com.code7.techupdates.ui.feed.PreviewData
import com.code7.techupdates.ui.feed.showUndo
import com.code7.techupdates.ui.feed.toCard
import com.code7.techupdates.ui.theme.Code7Theme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The feed with one row part-swiped each way and the Undo snackbar, as on the design board. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwipeScreenshotTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val save = swipeActionsState()
    private val read = swipeActionsState()

    /** What to move: set once the screen is at rest. */
    private var swiping by mutableStateOf(false)

    private fun Story.card(
        topic: Topic,
        saved: Boolean = false,
    ) = toCard(saved).copy(topic = FeedTopic.builtIn(topic, visible = true))

    private fun hoursAgo(hours: Int) = PreviewData.NOW - hours * HOUR

    private val cards =
        listOf(
            Story(
                "1",
                "Nvdriver is a clean-room, open-source Rust Linux kernel driver for Nvidia GPUs",
                "https://github.com/",
                "rreyes1979",
                828,
                415,
                hoursAgo(15),
                null,
            ).card(Topic.HARDWARE),
            Story(
                "2",
                "Cryptanalytic result from Anthropic: paper title leaked",
                "https://twitter.com/",
                "aklein",
                534,
                720,
                hoursAgo(12),
                null,
            ).card(Topic.SECURITY),
            Story(
                "3",
                "I built an LLM where Gemini 4 wrote the initial weights as code",
                "https://weights-as-code.pages.dev/",
                "umjunsik132",
                491,
                164,
                hoursAgo(14),
                null,
            ).card(Topic.AI),
            Story(
                "4",
                "Roc version 0.1.0, eight years in the making",
                "https://rtfeldman.com/",
                "DrDeadCrash",
                449,
                119,
                hoursAgo(15),
                null,
            ).card(Topic.PROGRAMMING),
            Story(
                "5",
                "Uncovering Hidden TCP Throttling in the Linux Kernel",
                "https://cdn77.com/",
                "josefinaspidlen",
                331,
                37,
                hoursAgo(14),
                null,
            ).card(Topic.PROGRAMMING, saved = true),
        )

    private val feed =
        FeedUiState(
            content =
                FeedContent.Stories(
                    cards = cards,
                    hiddenCount = 0,
                    showFeatured = true,
                    canLoadMore = false,
                    isAppending = false,
                    appendFailed = false,
                    offlineSinceEpochSec = null,
                    nowEpochSec = PreviewData.NOW,
                ),
        )

    /** Whether the row, moving frame by frame on the test clock, has uncovered enough of its background. */
    private fun SwipeToDismissBoxState.isPartWay(): Boolean =
        abs(requireOffset()) >= with(compose.density) { REVEAL.toPx() }

    private fun capture(theme: ThemeMode) {
        val snackbars = SnackbarHostState()
        compose.setContent {
            Code7Theme(darkTheme = theme == ThemeMode.DARK, dynamicColor = false) {
                FeedScreen(feed, FeedActions(), snackbars, swipeStates = mapOf("2" to save, "4" to read))
            }
            LaunchedEffect(Unit) {
                snackbars.showUndo(
                    string(Res.string.feed_saved_later),
                    string(Res.string.feed_undo),
                    Res.drawable.ic_bookmark_filled,
                )
            }
            if (swiping) {
                LaunchedEffect(Unit) { save.dismiss(SwipeToDismissBoxValue.StartToEnd) }
                LaunchedEffect(Unit) { read.dismiss(SwipeToDismissBoxValue.EndToStart) }
            }
        }
        compose.awaitText(string(Res.string.feed_undo))
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        swiping = true
        compose.mainClock.advanceTimeUntil { save.isPartWay() && read.isPartWay() }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/feed_swipe_${theme.id}.png",
            roborazziOptions = OPTIONS,
        )
    }

    @Test fun feedSwipe_light() = capture(ThemeMode.LIGHT)

    @Test fun feedSwipe_dark() = capture(ThemeMode.DARK)

    private companion object {
        const val HOUR = 3_600L
        val REVEAL = 120.dp
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00001F))
    }
}
