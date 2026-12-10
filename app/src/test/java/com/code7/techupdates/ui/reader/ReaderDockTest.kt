package com.code7.techupdates.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_continue_note
import com.code7.techupdates.resources.reader_dock_discussion
import com.code7.techupdates.resources.reader_dock_save
import com.code7.techupdates.resources.reader_dock_saved
import com.code7.techupdates.resources.reader_note_failed
import com.code7.techupdates.resources.reader_open_original
import com.code7.techupdates.resources.reader_progress
import com.code7.techupdates.resources.reader_save
import com.code7.techupdates.resources.reader_unsave
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderDockTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions =
        ReaderActions(
            onToggleLater = { calls += "save" },
            onOpenInBrowser = { calls += "browser" },
            onContinueOnSite = { calls += "site" },
            onOpenComments = { calls += "comments" },
        )
    private val article = ReaderPreviewData.article.copy(isSaved = false)
    private val comments = "Discuss on HN (230 comments)"

    private fun show(state: ReaderUiState) =
        compose.setContent { Code7Theme(dynamicColor = false) { ReaderScreen(state, actions) } }

    private fun tap(description: String) =
        compose
            .onNodeWithContentDescription(description)
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

    @Test
    fun article_hasSaveCommentsAndOpenOnSite() {
        show(article)
        tap(string(Res.string.reader_save))
        tap(comments)
        tap(string(Res.string.reader_open_original))
        assertEquals(listOf("save", "comments", "site"), calls)
    }

    @Test
    fun save_showsItsState() {
        var state by mutableStateOf(article)
        compose.setContent { Code7Theme(dynamicColor = false) { ReaderScreen(state, actions) } }
        compose.onNodeWithContentDescription(string(Res.string.reader_save)).assertIsOff()
        compose.onNodeWithText(string(Res.string.reader_dock_save)).assertExists()

        state = article.copy(isSaved = true)
        compose.onNodeWithContentDescription(string(Res.string.reader_unsave)).assertIsOn()
        compose.onNodeWithText(string(Res.string.reader_dock_saved)).assertExists()
    }

    @Test
    fun selfPost_primaryActionIsTheDiscussion() {
        val story = requireNotNull(article.story).story.copy(url = null)
        show(article.copy(story = ReaderStory(story), body = ReaderBody.Ready(storyHtml = "Text")))
        compose.onNodeWithText(string(Res.string.reader_dock_discussion, "230")).assertExists()
        tap(comments)
        assertEquals(listOf("comments"), calls)
        compose.onNodeWithContentDescription(string(Res.string.reader_open_original)).assertDoesNotExist()
    }

    @Test
    fun loadingStory_canStillOpenHackerNews() {
        show(ReaderUiState(storyId = "1"))
        tap(string(Res.string.reader_open_original))
        assertEquals(listOf("browser"), calls)
        compose.onNodeWithContentDescription(string(Res.string.reader_save)).assertDoesNotExist()
        compose.onNodeWithContentDescription(string(Res.string.reader_progress)).assertDoesNotExist()
    }

    @Test
    fun nothingFetched_hidesTheReaderCopyNote() {
        show(article.copy(body = ReaderBody.Ready(storyHtml = null, note = ReaderNote.FETCH_FAILED)))
        compose.onNodeWithText(string(Res.string.reader_note_failed)).assertExists()
        compose.onNodeWithText(string(Res.string.reader_continue_note)).assertDoesNotExist()
    }

    @Test
    fun lastLines_scrollClearOfTheDock() {
        show(article.copy(body = ReaderBody.Ready(storyHtml = "Word ".repeat(1500))))
        val progress = compose.onNodeWithContentDescription(string(Res.string.reader_progress))
        progress.assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))

        compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
        progress.assertRangeInfoEquals(ProgressBarRangeInfo(1f, 0f..1f))
        val end = compose.onNodeWithText(string(Res.string.reader_continue_note))
        val dockTop =
            compose.onNodeWithContentDescription(string(Res.string.reader_save)).getUnclippedBoundsInRoot().top
        assertTrue(end.getUnclippedBoundsInRoot().bottom <= dockTop)
    }
}
