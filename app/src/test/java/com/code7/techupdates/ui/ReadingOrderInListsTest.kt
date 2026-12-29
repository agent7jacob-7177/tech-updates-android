package com.code7.techupdates.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.ui.feed.FakeFeedSource
import com.code7.techupdates.ui.feed.FakeLearner
import com.code7.techupdates.ui.feed.FakeLibrary
import com.code7.techupdates.ui.feed.FakeSettings
import com.code7.techupdates.ui.feed.FeedRoute
import com.code7.techupdates.ui.feed.FeedViewModel
import com.code7.techupdates.ui.feed.page
import com.code7.techupdates.ui.feed.story
import com.code7.techupdates.ui.feed.toCard
import com.code7.techupdates.ui.foryou.FakeCandidates
import com.code7.techupdates.ui.foryou.FakeLearnerData
import com.code7.techupdates.ui.foryou.ForYouBrowseViewModel
import com.code7.techupdates.ui.foryou.ForYouRoute
import com.code7.techupdates.ui.foryou.ForYouViewModel
import com.code7.techupdates.ui.library.FakeLibrarySource
import com.code7.techupdates.ui.library.LibraryRoute
import com.code7.techupdates.ui.library.LibraryTab
import com.code7.techupdates.ui.library.LibraryViewModel
import com.code7.techupdates.ui.reader.ListOrder
import com.code7.techupdates.ui.reader.ListedStory
import com.code7.techupdates.ui.reader.LocalListOrder
import com.code7.techupdates.ui.reader.ReadingOrders
import com.code7.techupdates.ui.reader.ReportReadingOrder
import com.code7.techupdates.ui.reader.ShowLastArticle
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.uitest.DeterministicUiRule
import com.code7.techupdates.uitest.UiTestDevice
import com.code7.techupdates.uitest.awaitCondition
import com.code7.techupdates.uitest.awaitText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What News, For you and Library report to the shell, the reader's own copy of it, and the way back to the row. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReadingOrderInListsTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val orders = ReadingOrders()
    private lateinit var nav: NavHostController

    @Composable
    private fun Listed(
        route: String,
        content: @Composable () -> Unit,
    ) = Code7Theme(dynamicColor = false) {
        CompositionLocalProvider(LocalListOrder provides ListOrder(orders, route), content = content)
    }

    private fun ids(route: String) = orders.stories(route).map { it.id }

    // ---- what the lists report

    @Test
    fun news_reportsWhatItShows() {
        val source = FakeFeedSource().apply { responses = mutableMapOf(0 to Result.success(page("1", "2", "3"))) }
        val library = FakeLibrary()
        val model = FeedViewModel(source, library, FakeLearner(), FakeSettings(), nowEpochSec = { 5_000L })
        compose.setContent {
            Listed(Routes.NEWS) { FeedRoute(onOpenStory = {}, onOpenComments = {}, viewModel = model) }
        }
        compose.awaitText("Story 1")
        assertEquals(listOf("1", "2", "3"), ids(Routes.NEWS))

        library.read.update { it + "2" }
        compose.awaitCondition { ids(Routes.NEWS) == listOf("1", "3") }
    }

    @Test
    fun forYou_reportsItsPicks() {
        val library = FakeLibrary()
        val learner = FakeLearnerData()
        val picks =
            ForYouViewModel(
                source = FakeCandidates(listOf(story("1", "Rust news"), story("2", "Browser news"))),
                library = library,
                learner = learner,
                computeDispatcher = Dispatchers.Main,
            )
        val browse = ForYouBrowseViewModel(library, learner)
        compose.setContent {
            Listed(Routes.FOR_YOU) {
                ForYouRoute(onOpenStory = {}, onOpenComments = {}, viewModel = picks, browseViewModel = browse)
            }
        }
        compose.awaitText("Rust news")
        assertEquals(setOf("1", "2"), ids(Routes.FOR_YOU).toSet())
    }

    @Test
    fun library_reportsTheOpenTab() {
        val library = FakeLibrarySource()
        library.save(story("1"), story("2"))
        library.addRead(story("3"))
        val model = LibraryViewModel(library, FakeFeedSource(), FakeLearner(), nowEpochSec = { 5_000L })
        compose.setContent {
            Listed(Routes.LIBRARY) { LibraryRoute(onOpenStory = {}, onOpenComments = {}, viewModel = model) }
        }
        compose.awaitText("Story 2")
        assertEquals(listOf("2", "1"), ids(Routes.LIBRARY))
        model.selectTab(LibraryTab.READ)
        compose.awaitCondition { ids(Routes.LIBRARY) == listOf("3") }
    }

    @Test
    fun aStoryThatOpensOnItsSite_isReportedAsSuch() {
        val cards = listOf(story("1").toCard(false), story("2").toCard(false).copy(opensInReader = false))
        compose.setContent { Listed(Routes.NEWS) { ReportReadingOrder(cards) } }
        compose.waitForIdle()
        assertEquals(listOf(ListedStory("1", true), ListedStory("2", false)), orders.stories(Routes.NEWS))
    }

    // ---- the reader's copy

    @Test
    fun theReadersCopy_isUntouchedByTheList_andOutlivesTheProcess() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = Routes.NEWS) {
                composable(Routes.NEWS) {
                    TextButton(onClick = { nav.openReader("2", orders.around(Routes.NEWS, "2")) }) { Text("open") }
                }
                composable(Routes.STORY, listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType })) {
                    Text("order " + it.readingOrder.joinToString())
                }
            }
        }
        orders.report(Routes.NEWS, listOf("1", "2", "3").map { ListedStory(it) })
        compose.onNodeWithText("open").performClick()
        compose.awaitText("order 1, 2, 3")

        // Marked read, refreshed, more loaded: the list is another one now.
        orders.report(Routes.NEWS, listOf("9", "3", "4").map { ListedStory(it) })
        restoration.emulateSavedInstanceStateRestore()
        compose.awaitText("order 1, 2, 3")
        val saved = compose.runOnUiThread<List<String>?> { nav.currentBackStackEntry?.readingOrder }
        assertEquals(listOf("1", "2", "3"), saved)
    }

    @Test
    fun aReaderWithoutAnOrder_hasNone() {
        compose.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = Routes.NEWS) {
                composable(Routes.NEWS) { Text("news") }
                composable(Routes.STORY, listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType })) {}
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { nav.navigate(Routes.story("2")) }
        compose.waitForIdle()
        val saved = compose.runOnUiThread<List<String>?> { nav.currentBackStackEntry?.readingOrder }
        assertEquals(emptyList<String>(), saved)
    }

    // ---- back in the list

    /** A list of 40 rows of 100 dp under a banner. */
    private fun launchRows(): LazyListState {
        val state = LazyListState()
        val stories = List(40) { ListedStory("$it") }
        orders.report(Routes.NEWS, stories)
        compose.setContent {
            Listed(Routes.NEWS) {
                ShowLastArticle(state) { key, id -> key == id }
                LazyColumn(state = state) {
                    item(key = "banner") { Text("banner", Modifier.height(100.dp)) }
                    items(stories, key = { it.id }) { Text("row ${it.id}", Modifier.fillMaxWidth().height(100.dp)) }
                }
            }
        }
        compose.waitForIdle()
        return state
    }

    @Test
    fun theRowOfTheLastArticle_isBroughtIntoView_once() {
        val state = launchRows()
        orders.lastArticle = "30"
        compose.waitForIdle()
        compose.onNodeWithText("row 30").assertIsDisplayed()
        assertNull(orders.lastArticle)

        // Shown once: the reader's own scrolling afterwards is left alone.
        runBlocking(Dispatchers.Main.immediate) { state.scrollToItem(0) }
        compose.waitForIdle()
        assertEquals(0, state.firstVisibleItemIndex)
    }

    @Test
    fun aRowInView_andAStoryThatLeftTheList_moveNothing() {
        val state = launchRows()
        for (id in listOf("3", "gone")) {
            orders.lastArticle = id
            compose.waitForIdle()
            assertEquals(0 to 0, state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset)
            assertNull(orders.lastArticle)
        }
    }
}
