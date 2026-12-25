package com.code7.techupdates.ui.feed

import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.FakeHiddenSites
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.card_read_later
import com.code7.techupdates.resources.card_remove_later
import com.code7.techupdates.resources.feed_empty_subtitle
import com.code7.techupdates.resources.feed_empty_title
import com.code7.techupdates.resources.feed_error_title
import com.code7.techupdates.resources.feed_more_options
import com.code7.techupdates.resources.feed_offline_banner
import com.code7.techupdates.resources.feed_removed_later
import com.code7.techupdates.resources.feed_retry
import com.code7.techupdates.resources.feed_saved_later
import com.code7.techupdates.resources.feed_search_clear
import com.code7.techupdates.resources.feed_search_close
import com.code7.techupdates.resources.feed_search_hint
import com.code7.techupdates.resources.feed_search_open
import com.code7.techupdates.resources.feed_tab_latest
import com.code7.techupdates.resources.feed_tab_this_week
import com.code7.techupdates.resources.feed_tab_top
import com.code7.techupdates.resources.feed_undo
import com.code7.techupdates.resources.nav_for_you
import com.code7.techupdates.resources.story_menu_hide_detail
import com.code7.techupdates.resources.story_menu_open
import com.code7.techupdates.resources.swipe_mark_read
import com.code7.techupdates.resources.swipe_marked_read
import com.code7.techupdates.resources.swipe_read_later
import com.code7.techupdates.resources.swipe_remove_later
import com.code7.techupdates.resources.topic_all
import com.code7.techupdates.resources.topic_security
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiFixtures
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitNoText
import com.code7.techupdates.uitest.awaitText
import com.code7.techupdates.uitest.performCustomAction
import com.code7.techupdates.uitest.string
import org.jetbrains.compose.resources.StringResource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedScreenTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val source = FakeFeedSource()
    private val library = FakeLibrary()
    private val settings = FakeSettings()
    private val opened = mutableListOf<String>()

    private val hidden = FakeHiddenSites()

    private fun launch() {
        val feed =
            FeedViewModel(source, library, FakeLearner(), settings, nowEpochSec = { NOW }, hiddenSites = hidden)
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                FeedRoute(
                    onOpenStory = { opened += it },
                    onOpenComments = {},
                    viewModel = feed,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tab(label: StringResource) = compose.onNode(hasText(string(label)) and hasClickAction())

    @Test
    fun list_rendersTitles_andCardTapOpensStory() {
        launch()
        compose.onNodeWithText("Story 1").assertIsDisplayed()
        compose.onNodeWithText("Story 2").assertIsDisplayed().performClick()
        assertEquals(listOf("2"), opened)
    }

    @Test
    fun tabs_switchFeeds() {
        launch()
        tab(Res.string.feed_tab_top).assertIsSelected()

        tab(Res.string.feed_tab_latest).performClick()
        compose.waitForIdle()
        tab(Res.string.feed_tab_latest).assertIsSelected()
        assertEquals(FeedType.LATEST, source.lastQuery.feed)

        tab(Res.string.feed_tab_this_week).performClick()
        compose.waitForIdle()
        assertEquals(FeedType.WEEK, source.lastQuery.feed)
        assertEquals("week", settings.selectedFeed.value)
        compose.onNodeWithText(string(Res.string.nav_for_you)).assertDoesNotExist()
    }

    @Test
    fun topicChip_selectsTopicAndReloads() {
        launch()
        tab(Res.string.topic_all).assertIsSelected()
        tab(Res.string.topic_security).performScrollTo().performClick()
        compose.waitForIdle()
        tab(Res.string.topic_security).assertIsSelected()
        assertEquals("Security", source.lastQuery.topicId)
        assertEquals("Security", settings.selectedTopic.value)
    }

    @Test
    fun bookmark_toggles_andUndoReverts() {
        launch()
        compose.onAllNodesWithContentDescription(string(Res.string.card_read_later)).onFirst().performClick()
        compose.awaitText(string(Res.string.feed_saved_later))
        compose.onNodeWithContentDescription(string(Res.string.card_remove_later)).assertIsDisplayed()
        assertEquals(setOf("1"), library.later.value)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitCondition { library.later.value.isEmpty() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(string(Res.string.card_remove_later)).assertDoesNotExist()
    }

    @Test
    fun swipeRight_saves_andUndoReverts() {
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.feed_saved_later))
        assertEquals(setOf("1"), library.later.value)
        // The row is back in its place.
        compose.onNodeWithText("Story 1").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(0.dp)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitCondition { library.later.value.isEmpty() }
    }

    @Test
    fun swipeRight_onASavedStory_removesIt_andUndoReverts() {
        library.later.value = setOf("1")
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeRight() }
        compose.awaitText(string(Res.string.feed_removed_later))
        assertEquals(emptySet<String>(), library.later.value)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitCondition { library.later.value == setOf("1") }
    }

    @Test
    fun swipeLeft_marksRead_andUndoBringsTheRowBackInPlace() {
        launch()
        compose.onNodeWithText("Story 1").performTouchInput { swipeLeft() }
        compose.awaitText(string(Res.string.swipe_marked_read))
        compose.awaitNoText("Story 1")
        assertEquals(setOf("1"), library.read.value)

        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitText("Story 1")
        compose.onNodeWithText("Story 1").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(0.dp)
        assertEquals(emptySet<String>(), library.read.value)
    }

    private fun row(title: String) =
        compose.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasClickAction() and
                hasContentDescription(title, substring = true),
        )

    @Test
    fun swipes_areAccessibilityActions_withUndo() {
        launch()
        compose.performCustomAction(row("Story 2"), string(Res.string.swipe_read_later))
        compose.awaitText(string(Res.string.feed_saved_later))
        assertEquals(setOf("2"), library.later.value)
        compose.performCustomAction(row("Story 2"), string(Res.string.swipe_remove_later))
        compose.awaitText(string(Res.string.feed_removed_later))
        assertEquals(emptySet<String>(), library.later.value)

        compose.performCustomAction(row("Story 2"), string(Res.string.swipe_mark_read))
        compose.awaitText(string(Res.string.swipe_marked_read))
        compose.awaitNoText("Story 2")
        compose.onNodeWithText(string(Res.string.feed_undo)).performClick()
        compose.awaitText("Story 2")
    }

    @Test
    fun pressAndHold_hidesTheSite() {
        launch()
        compose.awaitText("Story 2")
        compose.onNodeWithText("Story 2").performTouchInput { longClick() }
        compose.awaitText(string(Res.string.story_menu_hide_detail))
        compose.onNodeWithText(string(Res.string.story_menu_hide_detail)).performClick()

        compose.awaitNoText("Story 2")
        assertEquals(listOf("example.com"), hidden.hidden.value)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun theStoryMenu_isAlsoAnAccessibilityAction() {
        launch()
        compose.awaitText("Story 2")
        compose.performCustomAction(row("Story 2"), string(Res.string.story_menu_open))
        compose.awaitText(string(Res.string.story_menu_hide_detail))
    }

    @Test
    fun error_retryReloads() {
        source.responses[0] = Result.failure(IOException("offline"))
        launch()
        compose.onNodeWithText(string(Res.string.feed_error_title)).assertIsDisplayed()

        source.responses[0] = Result.success(page("7"))
        compose.onNodeWithText(string(Res.string.feed_retry)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Story 7").assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.feed_error_title)).assertDoesNotExist()
        assertEquals(true, source.requests.last().second)
    }

    @Test
    fun emptyFeed_showsEmptyState() {
        source.responses[0] = Result.success(page())
        launch()
        compose.onNodeWithText(string(Res.string.feed_empty_title)).assertIsDisplayed()
        compose.onNodeWithText(string(Res.string.feed_empty_subtitle)).assertIsDisplayed()
    }

    @Test
    fun offlinePage_showsBannerAboveSavedStories() {
        // The saved page was fetched at 500s, two hours before NOW.
        source.responses[0] = Result.success(page("1", offline = true))
        launch()
        compose.onNodeWithText(string(Res.string.feed_offline_banner, "2h ago")).assertIsDisplayed()
        compose.onNodeWithText("Story 1").assertIsDisplayed()
    }

    private fun openSearch() {
        compose.onNodeWithContentDescription(string(Res.string.feed_search_open)).performClick()
        compose.waitForIdle()
    }

    /** Lets the search debounce pass, which runs on the main looper's clock. */
    private fun awaitQuery(query: String) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FeedViewModel.SEARCH_DEBOUNCE_MS))
        compose.awaitCondition { source.lastQuery.query == query }
    }

    private fun hasTyped(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))

    @Test
    fun topBar_showsWordmark_withoutAnOverflowMenu() {
        launch()
        compose.onNodeWithText("code7/updates").assertIsDisplayed()
        compose.onNodeWithContentDescription(string(Res.string.feed_more_options)).assertDoesNotExist()
    }

    @Test
    fun search_replacesTheTopBar_andBackArrowClosesAndClears() {
        launch()
        openSearch()
        compose.onNodeWithText("code7/updates").assertDoesNotExist()
        tab(Res.string.feed_tab_top).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertIsFocused().performTextInput(" linux ")
        awaitQuery("linux")
        compose.awaitText("2 results · last 7 days · sorted by points")

        compose.onNodeWithContentDescription(string(Res.string.feed_search_close)).performClick()
        awaitQuery("")
        compose.onNodeWithText("code7/updates").assertIsDisplayed()
        tab(Res.string.feed_tab_top).assertIsSelected()
        compose.onNode(hasText("2 results", substring = true)).assertDoesNotExist()
    }

    @Test
    fun search_clearButton_emptiesTheField_andKeepsItOpen() {
        launch()
        openSearch()
        val clear = compose.onNodeWithContentDescription(string(Res.string.feed_search_clear))
        clear.assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("linux")
        clear.assertHasClickAction().assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
        clear.performClick()
        compose.onNode(hasSetTextAction()).assert(hasTyped("")).assertIsFocused()
        clear.assertDoesNotExist()
        compose.onNodeWithText(string(Res.string.feed_search_hint)).assertIsDisplayed()
    }

    @Test
    fun search_keyboardAction_isSearch_andKeepsTheQuery() {
        launch()
        openSearch()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("linux")
        field.assert(hasImeAction(ImeAction.Search)).performImeAction()
        awaitQuery("linux")
        field.assert(hasTyped("linux"))
    }

    @Test
    fun search_stateIsRestored() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            Code7Theme(dynamicColor = false) { FeedScreen(FeedUiState(), FeedActions()) }
        }
        openSearch()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun search_highlightsMatchesInTitles() {
        compose.setContent {
            Code7Theme(dynamicColor = false) { FeedScreen(UiFixtures.search, FeedActions()) }
        }
        val titles =
            compose
                .onAllNodes(hasText("Linux", substring = true), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .flatMap { it.config.getOrElse(SemanticsProperties.Text) { emptyList() } }
        val highlighted =
            titles.flatMap { title ->
                title.spanStyles
                    .filter { it.item.background != Color.Unspecified }
                    .map { title.text.substring(it.start, it.end) }
            }
        assertTrue("no highlighted match in $titles", highlighted.isNotEmpty())
        assertTrue(highlighted.all { it.equals("linux", ignoreCase = true) })
    }

    private companion object {
        const val NOW = 7_700L
    }
}
