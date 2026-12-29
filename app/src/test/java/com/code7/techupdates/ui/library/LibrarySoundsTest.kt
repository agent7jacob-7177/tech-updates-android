package com.code7.techupdates.ui.library

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.domain.Source
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.library_marked_as_read
import com.code7.techupdates.resources.library_undo
import com.code7.techupdates.ui.feed.FakeFeedSource
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.FeedbackEvent.READ
import com.code7.techupdates.ui.feedback.FeedbackEvent.SAVED
import com.code7.techupdates.ui.feedback.FeedbackEvent.SELECT
import com.code7.techupdates.ui.feedback.FeedbackEvent.TICK
import com.code7.techupdates.ui.feedback.FeedbackEvent.UNSAVED
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibrarySoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val library = FakeLibrarySource()
    private val feedback = RecordingTouchFeedback()
    private var receipt by mutableStateOf<ReadReceipt?>(null)

    private fun launch() {
        val viewModel = LibraryViewModel(library, FakeFeedSource(), FakeLearner(), nowEpochSec = { 5_000L })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                CompositionLocalProvider(LocalTouchFeedback provides feedback) {
                    LibraryRoute(
                        onOpenStory = {},
                        onOpenComments = {},
                        readFromReader = receipt,
                        onReadFromReaderShown = { receipt = null },
                        viewModel = viewModel,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertHeard(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    private fun undo() {
        compose.awaitText(string(Res.string.library_undo))
        compose.onNodeWithText(string(Res.string.library_undo)).performClick()
    }

    private fun tab(tag: String) = compose.onNodeWithTag("library-tab-$tag").performClick()

    @Test
    fun readLater_removeAndMarkRead_withTheirUndo() {
        library.save(story("1", "Saved one"))
        launch()
        compose.onNodeWithText("Saved one").performTouchInput { swipeLeft() }
        undo()
        assertHeard(TICK, UNSAVED, SAVED)

        feedback.events.clear()
        compose.awaitText("Saved one")
        compose.onNodeWithText("Saved one").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.library_marked_as_read))
        undo()
        assertHeard(TICK, READ, SELECT)
    }

    @Test
    fun readTab_tabsSelect_removingIsSilent_andTheBookmarkSaves() {
        library.addRead(story("3", "Finished one"), story("4", "Finished two"))
        launch()
        tab("later")
        assertHeard()
        tab("read")
        assertHeard(SELECT)

        compose.onNodeWithText("Finished one").performTouchInput { swipeLeft() }
        undo()
        // Only the swipe's own tick.
        assertHeard(SELECT, TICK)

        feedback.events.clear()
        compose.awaitText("Finished one")
        compose.onNodeWithText("Finished two").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        feedback.events.clear()
        compose.onNodeWithContentDescription(string(Res.string.card_read_later)).performClick()
        undo()
        assertHeard(SAVED, UNSAVED)
    }

    @Test
    fun aStoryThatOpensOnItsSite_isRead() {
        library.save(
            story(
                "v",
                "Outside",
                url = "https://www.theverge.com/a",
            ).copy(sourceId = Source.VERGE_ID, id = "f:verge:a"),
        )
        launch()
        compose.onNodeWithText("Outside").performClick()
        compose.awaitText(string(Res.string.library_marked_as_read))
        assertHeard(READ)
    }

    @Test
    fun aReceiptFromTheReader_isSilent_butItsUndoSelects() {
        launch()
        receipt = ReadReceipt(story("9"), wasLater = false)
        compose.awaitText(string(Res.string.library_marked_as_read))
        assertHeard()
        undo()
        assertHeard(SELECT)
    }
}
