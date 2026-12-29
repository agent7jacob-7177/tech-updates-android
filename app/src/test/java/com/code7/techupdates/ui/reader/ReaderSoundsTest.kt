package com.code7.techupdates.ui.reader

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.local.SwipeHintSettings
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_mark_read_close
import com.code7.techupdates.resources.reader_open_original
import com.code7.techupdates.resources.reader_retry
import com.code7.techupdates.resources.reader_undo
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.FeedbackEvent.FAILED
import com.code7.techupdates.ui.feedback.FeedbackEvent.PAGE
import com.code7.techupdates.ui.feedback.FeedbackEvent.READ
import com.code7.techupdates.ui.feedback.FeedbackEvent.SAVED
import com.code7.techupdates.ui.feedback.FeedbackEvent.SELECT
import com.code7.techupdates.ui.feedback.FeedbackEvent.TICK
import com.code7.techupdates.ui.feedback.FeedbackEvent.UNSAVED
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.RecordingTouchFeedback
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The reader's sounds and ticks (docs/SOUNDS_AND_SWIPE.md, section 1): the exact events, silent cases included. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderSoundsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val lookup = FakeStoryLookup()
    private val library = FakeLibrarySource()
    private val articles = FakeArticles()
    private val feedback = RecordingTouchFeedback()
    private var now = 5_000_000L
    private var closes = 0

    private val hints =
        object : SwipeHintSettings {
            override val swipeHintSeen = MutableStateFlow(true)

            override suspend fun setSwipeHintSeen() = Unit
        }

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private var owner by mutableStateOf(Owner())

    private val models =
        ReaderModels(
            page = { id ->
                viewModelFactory {
                    initializer { ReaderViewModel(id, lookup, library, articles, FakeLearner(), nowMillis = { now }) }
                }
            },
            pages = { order, opened ->
                viewModelFactory {
                    initializer {
                        val ahead = LoadAhead(order, opened, MutableStateFlow(false)) { Result.success(Unit) }
                        ReaderPagesViewModel(order, opened, ahead, hints)
                    }
                }
            },
        )

    private fun url(id: String) = "https://www.example.com/$id"

    private fun title(id: String) = "Title $id"

    private fun launch(
        opened: String = "1",
        order: List<String> = listOf("1", "2", "3"),
        cached: Set<String> = setOf("1", "2", "3"),
        known: Boolean = true,
        text: String = "A word of the article. ".repeat(30),
    ): StateRestorationTester {
        if (known) listOf("1", "2", "3").forEach { lookup.remember(story(it, title(it))) }
        cached.forEach { articles.cache[url(it)] = text }
        val navigation = ReaderNavigation(onBack = { closes++ }, onOpenComments = {}, onClose = { closes++ })
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalTouchFeedback provides feedback,
            ) {
                Code7Theme(dynamicColor = false) { ReaderRoute(opened, order, navigation, models) }
            }
        }
        compose.waitForIdle()
        return restoration
    }

    private fun assertEvents(vararg events: FeedbackEvent) {
        compose.waitForIdle()
        assertEquals(events.toList(), feedback.events)
    }

    private fun swipeBy(
        x: Float = 0f,
        y: Float = 0f,
        millis: Long = 300,
    ) {
        compose.onNodeWithTag("reader-content").performTouchInput {
            swipe(center, Offset(centerX + width * x, centerY + height * y), durationMillis = millis)
        }
        compose.waitForIdle()
    }

    private fun next() = swipeBy(x = -0.45f)

    private fun previous() = swipeBy(x = 0.45f)

    private fun undo() {
        compose.awaitText(string(Res.string.reader_undo))
        compose.onNodeWithText(string(Res.string.reader_undo)).performClick()
        compose.waitForIdle()
    }

    private fun retry() {
        compose.onNodeWithText(string(Res.string.reader_retry)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun offline() {
        articles.result = Result.failure(ReaderException(ReaderFailure.NETWORK))
    }

    // ---- PAGE

    @Test
    fun openingFromAList_andSettlingOnAnotherArticle_playPage() {
        launch()
        assertEvents(PAGE)
        next()
        assertEvents(PAGE, PAGE)
        previous()
        assertEvents(PAGE, PAGE, PAGE)
        // The first article springs back.
        previous()
        assertEvents(PAGE, PAGE, PAGE)
    }

    @Test
    fun aListWithOneStory_playsPage() {
        launch(order = listOf("1"))
        assertEvents(PAGE)
    }

    @Test
    fun aWebLink_isSilent() {
        launch(order = emptyList())
        assertEvents()
    }

    @Test
    fun rotationAndProcessRestore_repeatNothing() {
        val restoration = launch()
        next()
        restoration.emulateSavedInstanceStateRestore()
        assertEvents(PAGE, PAGE)
        owner = Owner()
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText(title("2"))
        assertEvents(PAGE, PAGE)
    }

    @Test
    fun aListWithOneStory_isSilentAfterRestore() {
        val restoration = launch(order = listOf("1"))
        owner = Owner()
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText(title("1"))
        assertEvents(PAGE)
    }

    // ---- saved, read, Undo

    @Test
    fun savingAndRemoving_andTheirUndo_playWhatWasReallySaved() {
        launch(order = emptyList())
        compose.onNodeWithTag("reader-save").performClick()
        assertEvents(SAVED)
        undo()
        assertEvents(SAVED, UNSAVED)

        compose.onNodeWithTag("reader-save").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("reader-save").performClick()
        assertEvents(SAVED, UNSAVED, SAVED, UNSAVED)
        undo()
        assertEvents(SAVED, UNSAVED, SAVED, UNSAVED, SAVED)
    }

    @Test
    fun theEndOfTheArticle_playsRead_andUndoSelect() {
        now = 0
        launch(order = emptyList(), text = "Short line.\n\n" + "A word of the article. ".repeat(300))
        now = LONG_ENOUGH
        assertEvents()
        repeat(6) { swipeBy(y = -0.4f, millis = 100) }
        compose.awaitCondition { library.read.value.isNotEmpty() }
        compose.waitForIdle()
        // The last swipes may also have pulled past the end; only the reading is of interest here.
        assertEquals(READ, feedback.events.first { it != TICK })
        feedback.events.clear()
        undo()
        assertEvents(SELECT)
    }

    @Test
    fun goingOnToTheSite_playsRead() {
        launch(order = emptyList())
        compose.onNodeWithContentDescription(string(Res.string.reader_open_original)).performClick()
        compose.awaitCondition { library.read.value.isNotEmpty() }
        assertEvents(READ)
        undo()
        assertEvents(READ, SELECT)
    }

    @Test
    fun pullingPastTheEnd_playsTickThenRead() {
        launch(order = emptyList())
        swipeBy(y = -0.45f, millis = 1_500)
        compose.awaitCondition { closes == 1 }
        assertEvents(TICK, READ)
    }

    @Test
    fun pullingPastTheEndOfAReadStory_playsOnlyTick() {
        runBlocking { library.markRead(story("1", title("1")), ReadHow.AUTO) }
        launch(order = emptyList())
        swipeBy(y = -0.45f, millis = 1_500)
        compose.awaitCondition { closes == 1 }
        assertEvents(TICK)
    }

    @Test
    fun markReadAndCloseAction_playsRead() {
        launch(order = emptyList())
        compose.performCustomAction(compose.onNodeWithTag("reader-back"), string(Res.string.reader_mark_read_close))
        compose.awaitCondition { closes == 1 }
        assertEvents(READ)
    }

    @Test
    fun pullingDownAtTheTop_playsOnlyTick_andAShortPullNothing() {
        launch(order = emptyList())
        swipeBy(y = 0.05f, millis = 1_500)
        swipeBy(y = -0.05f, millis = 1_500)
        assertEvents()
        swipeBy(y = 0.45f, millis = 1_500)
        assertEvents(TICK)
        assertEquals(1, closes)
    }

    // ---- FAILED

    @Test
    fun aPageWithoutText_playsFailedOnce_afterPage() {
        offline()
        val restoration = launch(opened = "2", cached = setOf("1", "3"))
        assertEvents(PAGE, FAILED)
        previous()
        next()
        assertEvents(PAGE, FAILED, PAGE, PAGE)
        restoration.emulateSavedInstanceStateRestore()
        owner = Owner()
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText(title("2"))
        assertEvents(PAGE, FAILED, PAGE, PAGE)
    }

    @Test
    fun aFailedRetry_playsFailedEachTime_andASuccessfulOneNothing() {
        offline()
        launch(order = emptyList(), cached = emptySet())
        assertEvents(FAILED)
        retry()
        assertEvents(FAILED, FAILED)
        retry()
        assertEvents(FAILED, FAILED, FAILED)
        articles.result = Result.success("Fetched at last.")
        retry()
        compose.awaitText("Fetched at last.")
        assertEvents(FAILED, FAILED, FAILED)
    }

    @Test
    fun aRetryThatFailsAfterASwipe_isSilent() {
        offline()
        launch(cached = setOf("2", "3"))
        assertEvents(PAGE, FAILED)
        val gate = CompletableDeferred<Unit>()
        articles.gate = gate
        retry()
        next()
        compose.runOnUiThread { gate.complete(Unit) }
        assertEvents(PAGE, FAILED, PAGE)
        previous()
        assertEvents(PAGE, FAILED, PAGE, PAGE)
    }

    @Test
    fun aStoryThatCannotBeLoaded_playsFailed_alsoAfterRetry() {
        launch(order = emptyList(), cached = emptySet(), known = false)
        assertEvents(FAILED)
        retry()
        assertEvents(FAILED, FAILED)
    }

    @Test
    fun aShortPreview_isSilent() {
        launch(order = emptyList(), text = "Only a few words.")
        compose.awaitText("Only a few words.")
        assertEvents()
    }

    private companion object {
        const val LONG_ENOUGH = 600_000L
    }
}
