package com.code7.techupdates.ui.reader

import android.app.Application
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadReceipt
import com.code7.techupdates.data.remote.ReaderException
import com.code7.techupdates.data.remote.ReaderFailure
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.icon_back
import com.code7.techupdates.resources.reader_continue_note
import com.code7.techupdates.resources.reader_end_pull_read
import com.code7.techupdates.resources.reader_mark_read_close
import com.code7.techupdates.resources.reader_note_rate_limited
import com.code7.techupdates.resources.reader_open_in_browser
import com.code7.techupdates.resources.reader_open_on_hn
import com.code7.techupdates.resources.reader_retry
import com.code7.techupdates.resources.reader_save
import com.code7.techupdates.resources.reader_saved_later
import com.code7.techupdates.resources.reader_story_error_title
import com.code7.techupdates.resources.reader_unsave
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitDescription
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val lookup = FakeStoryLookup()
    private val library = FakeLibrarySource()
    private val articles = FakeArticles()
    private val article = "The quick brown fox explains the new compiler. ".repeat(30).trim()

    /** What the reader passed to `onClose`, in order. */
    private val closes = mutableListOf<ReadReceipt?>()

    private fun launch() {
        val viewModel = ReaderViewModel("1", lookup, library, articles, FakeLearner(), nowMillis = { 5_000_000L })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                ReaderRoute(ReaderNavigation(onBack = {}, onOpenComments = {}, onClose = { closes += it }), viewModel)
            }
        }
        compose.waitForIdle()
    }

    private fun cacheStory() = lookup.remember(story("1", "A new compiler"))

    private fun openedUrl(): String? {
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent?.action)
        return intent?.dataString
    }

    @Test
    fun article_rendersHeadlineAndText() {
        cacheStory()
        articles.result = Result.success("## What changed\n\n$article")
        launch()
        compose.onNodeWithText("A new compiler").assertIsDisplayed()
        compose.awaitText("What changed")
        compose.awaitText("The quick brown fox", substring = true)
        compose.onNodeWithText(string(Res.string.reader_open_in_browser)).assertDoesNotExist()
    }

    @Test
    fun articleFailure_offersOpenInBrowser() {
        cacheStory()
        articles.result = Result.failure(ReaderException(ReaderFailure.RATE_LIMITED, status = 429))
        launch()
        compose.awaitText(string(Res.string.reader_note_rate_limited))
        compose.onNodeWithText(string(Res.string.reader_open_in_browser)).performScrollTo().performClick()
        assertEquals("https://www.example.com/1", openedUrl())
    }

    @Test
    fun storyFailure_offersRetryAndHackerNews() {
        launch()
        compose.awaitText(string(Res.string.reader_story_error_title))
        compose.onNodeWithText(string(Res.string.reader_open_on_hn)).performClick()
        assertEquals(hnLink("1"), openedUrl())

        lookup.fetchResult = Result.success(story("1", "Recovered story"))
        compose.onNodeWithText(string(Res.string.reader_retry)).performClick()
        compose.awaitText("Recovered story")
    }

    @Test
    fun saveToggle_savesAndRemoves() {
        cacheStory()
        articles.result = Result.success(article)
        launch()
        compose.onNodeWithContentDescription(string(Res.string.reader_save)).performClick()
        compose.awaitDescription(string(Res.string.reader_unsave))
        compose.awaitText(string(Res.string.reader_saved_later))
        assertEquals(listOf("1"), library.later.value.map { it.story.id })

        compose.onNodeWithContentDescription(string(Res.string.reader_unsave)).performClick()
        compose.awaitDescription(string(Res.string.reader_save))
        compose.awaitCondition { library.later.value.isEmpty() }
    }

    // ---- pull up past the end (#333)

    /** A slow drag from the middle of the screen towards the top: a deliberate pull, no fling. */
    private fun dragUp(fraction: Float = 0.45f) {
        compose.onRoot().performTouchInput {
            swipe(center, Offset(centerX, centerY - height * fraction), durationMillis = 1_500)
        }
        compose.waitForIdle()
    }

    private fun flingUp() {
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top, durationMillis = 80) }
        compose.waitForIdle()
    }

    private val shortArticle = "A short note about the compiler."

    @Test
    fun pullPastEnd_marksReadAndCloses() {
        cacheStory()
        library.save(story("1", "A new compiler"))
        articles.result = Result.success(shortArticle)
        launch()
        compose.awaitText(shortArticle)
        dragUp()
        compose.awaitCondition { closes.isNotEmpty() }
        val receipt = closes.single()
        assertEquals("1", receipt?.story?.id)
        assertEquals(true, receipt?.wasLater)
        assertEquals(listOf("1" to ReadHow.AUTO), library.readHows)
    }

    @Test
    fun articleFailure_scrollingDoesNotMarkReadOrClose() {
        cacheStory()
        articles.result = Result.failure(ReaderException(ReaderFailure.RATE_LIMITED, status = 429))
        launch()
        compose.awaitText(string(Res.string.reader_note_rate_limited))
        // The first drag may still scroll the short page to its end; the second one starts there.
        dragUp()
        dragUp()
        assertEquals(emptyList<ReadReceipt?>(), closes)
        assertTrue(library.readHows.isEmpty())
        compose.onNodeWithText(string(Res.string.reader_open_in_browser)).assertExists()
    }

    @Test
    fun shortPull_showsAffordanceButDoesNotClose() {
        cacheStory()
        articles.result = Result.success(shortArticle)
        launch()
        compose.awaitText(shortArticle)
        compose.mainClock.autoAdvance = false
        // Held below the threshold: the affordance shows how to finish the gesture.
        compose.onRoot().performTouchInput {
            down(center)
            moveBy(Offset(0f, -viewConfiguration.touchSlop - 1f))
            moveBy(Offset(0f, -40.dp.toPx()))
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(string(Res.string.reader_end_pull_read)).assertExists()
        compose.onRoot().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText(string(Res.string.reader_end_pull_read)).assertDoesNotExist()
        assertTrue(closes.isEmpty())
        assertTrue(library.readHows.isEmpty())
    }

    @Test
    fun flingReachingEnd_doesNotClose_untilASecondDrag() {
        cacheStory()
        val sentence = "The quick brown fox explains the new compiler. ".repeat(6).trim()
        val paragraphs = List(12) { "Paragraph $it. $sentence" }.joinToString("\n\n")
        articles.result = Result.success(paragraphs)
        launch()
        compose.awaitText("Paragraph 11.", substring = true)
        compose.onNodeWithText("Paragraph 6.", substring = true).performScrollTo()
        // One fling, started mid-article, that runs into the end.
        flingUp()
        compose.onNodeWithText(string(Res.string.reader_continue_note)).assertIsDisplayed()
        assertTrue(closes.isEmpty())
        assertTrue(library.readHows.isEmpty())

        dragUp()
        compose.awaitCondition { closes.isNotEmpty() }
        assertEquals("1", closes.single()?.story?.id)
    }

    @Test
    fun dragThatRunsIntoTheEnd_doesNotClose() {
        cacheStory()
        val sentence = "The quick brown fox explains the new compiler. ".repeat(6).trim()
        val paragraphs = List(12) { "Paragraph $it. $sentence" }.joinToString("\n\n")
        articles.result = Result.success(paragraphs)
        launch()
        compose.awaitText("Paragraph 11.", substring = true)
        // A little before the end, so one long drag scrolls the rest and keeps going.
        compose.onNodeWithText("Paragraph 10.", substring = true).performScrollTo()
        dragUp(fraction = 0.7f)
        compose.onNodeWithText(string(Res.string.reader_continue_note)).assertIsDisplayed()
        assertTrue(closes.isEmpty())
        assertTrue(library.readHows.isEmpty())
    }

    @Test
    fun alreadyRead_pullJustCloses() {
        cacheStory()
        library.addRead(story("1", "A new compiler"))
        articles.result = Result.success(shortArticle)
        launch()
        compose.awaitText(shortArticle)
        dragUp()
        compose.awaitCondition { closes.isNotEmpty() }
        assertNull(closes.single())
        assertTrue(library.readHows.isEmpty())
    }

    @Test
    fun accessibilityAction_marksReadAndCloses() {
        cacheStory()
        articles.result = Result.success(shortArticle)
        launch()
        compose.awaitText(shortArticle)
        val label = string(Res.string.reader_mark_read_close)
        // The end of the article offers it, and so does Back.
        compose
            .onNode(hasText(string(Res.string.reader_continue_note)) and hasCustomAction(label))
            .assertExists()
        compose.performCustomAction(compose.onNodeWithContentDescription(string(Res.string.icon_back)), label)
        compose.awaitCondition { closes.isNotEmpty() }
        assertEquals("1", closes.single()?.story?.id)
        // Once read, there is nothing left to mark: the action goes away.
        compose.awaitCondition { compose.onAllNodes(hasCustomAction(label)).fetchSemanticsNodes().isEmpty() }
    }

    private fun hasCustomAction(label: String) =
        SemanticsMatcher("has custom action $label") { node ->
            node.config
                .getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
                .any { it.label == label }
        }
}
