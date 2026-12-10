package com.code7.techupdates.ui.library

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.library_clear_all
import com.code7.techupdates.resources.library_clear_confirm
import com.code7.techupdates.resources.library_clear_title
import com.code7.techupdates.resources.library_hint_later
import com.code7.techupdates.resources.library_hint_read
import com.code7.techupdates.resources.library_history_cleared
import com.code7.techupdates.resources.library_later_empty_title
import com.code7.techupdates.resources.library_mark_read
import com.code7.techupdates.resources.library_marked_as_read
import com.code7.techupdates.resources.library_read_empty_title
import com.code7.techupdates.resources.library_remove
import com.code7.techupdates.resources.library_removed_from_later
import com.code7.techupdates.resources.library_removed_from_read
import com.code7.techupdates.resources.library_tab_later
import com.code7.techupdates.resources.library_tab_read
import com.code7.techupdates.resources.library_undo
import com.code7.techupdates.ui.feed.FakeFeedSource
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val library = FakeLibrarySource()

    private fun launch() {
        val viewModel = LibraryViewModel(library, FakeFeedSource(), FakeLearner(), nowEpochSec = { 5_000L })
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                LibraryRoute(onOpenStory = {}, onOpenComments = {}, viewModel = viewModel)
            }
        }
        compose.waitForIdle()
    }

    private fun seed() {
        library.save(story("1", "Saved one"), story("2", "Saved two"))
        library.addRead(story("3", "Finished one"), story("4", "Finished two"), story("5", "Finished three"))
    }

    private fun tab(label: StringResource) =
        compose.onNode(
            hasText(string(label)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab) and
                hasClickAction(),
        )

    private fun card(title: String) =
        compose.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasClickAction() and
                hasContentDescription(title, substring = true),
        )

    private fun laterIds() = library.later.value.map { it.story.id }

    @Test
    fun tabs_showCountsAndTheirOwnStories() {
        seed()
        launch()
        tab(Res.string.library_tab_later).assertIsSelected().assert(hasText("2"))
        tab(Res.string.library_tab_read).assert(hasText("3"))
        compose.onNodeWithText("Saved one").assertIsDisplayed()
        compose.onNodeWithText("Finished one").assertDoesNotExist()

        tab(Res.string.library_tab_read).performClick()
        compose.waitForIdle()
        tab(Res.string.library_tab_read).assertIsSelected()
        compose.onNodeWithText("Finished one").assertIsDisplayed()
        compose.onNodeWithText("Saved one").assertDoesNotExist()
    }

    @Test
    fun swipeLeft_removes_andUndoRestores() {
        seed()
        launch()
        compose.onNodeWithText("Saved one").performTouchInput { swipeLeft() }
        compose.awaitText(string(Res.string.library_removed_from_later))
        assertEquals(listOf("2"), laterIds())

        compose.onNodeWithText(string(Res.string.library_undo)).performClick()
        compose.awaitText("Saved one")
        assertEquals(setOf("1", "2"), laterIds().toSet())
    }

    @Test
    fun swipeRight_marksRead_andUndoRestores() {
        seed()
        launch()
        compose.onNodeWithText("Saved two").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.library_marked_as_read))
        assertEquals(listOf("1"), laterIds())

        compose.onNodeWithText(string(Res.string.library_undo)).performClick()
        compose.awaitText("Saved two")
        assertEquals(setOf("1", "2"), laterIds().toSet())
        assertEquals(3, library.read.value.size)
    }

    @Test
    fun swipeRight_inReadTab_doesNothing() {
        seed()
        launch()
        tab(Res.string.library_tab_read).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Finished two").performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithText("Finished two").assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.library_undo)).assertDoesNotExist()
        assertEquals(3, library.read.value.size)
    }

    @Test
    fun removeAccessibilityAction_inReadTab_showsUndo() {
        seed()
        launch()
        tab(Res.string.library_tab_read).performClick()
        compose.waitForIdle()
        compose.performCustomAction(card("Finished two"), string(Res.string.library_remove))
        compose.awaitText(string(Res.string.library_removed_from_read))
        compose.onNodeWithText("Finished two").assertDoesNotExist()

        compose.onNodeWithText(string(Res.string.library_undo)).performClick()
        compose.awaitText("Finished two")
        assertEquals(3, library.read.value.size)
    }

    @Test
    fun markReadAccessibilityAction_movesToRead_andUndo() {
        seed()
        launch()
        compose.performCustomAction(card("Saved two"), string(Res.string.library_mark_read))
        compose.awaitText(string(Res.string.library_marked_as_read))
        tab(Res.string.library_tab_read).assert(hasText("4"))

        compose.onNodeWithText(string(Res.string.library_undo)).performClick()
        compose.awaitCondition { library.read.value.size == 3 }
        compose.awaitText("Saved two")
    }

    @Test
    fun emptyTabs_showTheirOwnMessages() {
        launch()
        compose.onNodeWithText(string(Res.string.library_later_empty_title)).assertIsDisplayed()
        tab(Res.string.library_tab_read).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(Res.string.library_read_empty_title)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.library_clear_all)).assertDoesNotExist()
    }

    @Test
    fun clearAll_confirmsThenEmptiesHistory() {
        seed()
        launch()
        tab(Res.string.library_tab_read).performClick()
        compose.onNodeWithText(string(Res.string.library_clear_all)).performClick()
        compose.onNodeWithText(string(Res.string.library_clear_title)).assertIsDisplayed()
        compose
            .onNode(hasText(string(Res.string.library_clear_confirm)) and hasAnyAncestor(isDialog()))
            .performClick()
        compose.awaitText(string(Res.string.library_history_cleared))
        compose.onNodeWithText(string(Res.string.library_read_empty_title)).assertIsDisplayed()
        assertEquals(0, library.read.value.size)
    }

    @Test
    fun hintLine_showsSwipeInstructions() {
        seed()
        launch()
        // Read later tab: hint says "Swipe right to mark read · left to remove"
        compose.onNodeWithText(string(Res.string.library_hint_later)).assertIsDisplayed()

        // Switch to Read tab
        tab(Res.string.library_tab_read).performClick()
        compose.waitForIdle()

        // Read tab: hint says "Swipe left to remove"
        compose.onNodeWithText(string(Res.string.library_hint_read)).assertIsDisplayed()
    }
}
