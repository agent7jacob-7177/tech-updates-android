package com.code7.techupdates.uitest

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.androidAppContainer
import com.code7.techupdates.data.FakeFeedFetcher
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.ui.AppRoot
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.work.PrefetchScheduler
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The real navigation graph in a window the test resizes: at Expanded size the sidebar replaces the bottom bar and
 * moves the feed, topic and library controls out of the screens; below it everything is as on a phone.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SidebarTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private var scenario: ActivityScenario<ComponentActivity>? = null
    private var windowSize by mutableStateOf(WIDE to HIGH)

    @Before
    fun installFakes() {
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val hn = MockEngine { respond(frontPage(), HttpStatusCode.OK, JSON_HEADERS) }
        val reader = MockEngine { respond("") }
        app.container =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(hn) },
                createReaderApi = { ReaderApi(reader) },
                createDatabase = { database },
                createSettingsDataStore = { InMemoryPreferences() },
                createPageSnapshots = { PageSnapshots.None },
                createFeedApi = { FakeFeedFetcher() },
                createPrefetchScheduler = { PrefetchScheduler {} },
            )
    }

    @After
    fun close() {
        // The screens go first: they still read the database.
        scenario?.close()
        database.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario!!.onActivity { activity ->
            activity.setContent {
                Code7Theme(dynamicColor = false) {
                    Box(Modifier.size(windowSize.first, windowSize.second)) { AppRoot() }
                }
            }
        }
        compose.awaitNode(hasTestTag("news-item-0"))
    }

    private fun tag(tag: String) = compose.onNodeWithTag(tag)

    // The sidebar scrolls and the lower topics are out of sight at first, so no touch: the click action.
    private fun tap(tag: String) = tag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }

    private fun awaitSelected(tag: String) = compose.awaitNode(hasTestTag(tag) and isSelected())

    @Test
    fun expanded_hasTheSidebarInsteadOfTheBottomBar() {
        launch()
        tag("sidebar").assertIsDisplayed()
        listOf(
            "news",
            "foryou",
            "library",
            "settings",
        ).forEach { compose.onAllNodesWithTag("nav-$it").assertCountEquals(1) }
        tag("nav-news").assertIsSelected()
        tag("news-tab-top").assertIsSelected()
        tag("news-topic-all").assertIsSelected()
        tag("nav-library").assertIsNotSelected()
    }

    @Test
    fun expanded_movedControlsLeaveTheScreens() {
        launch()
        // One of each, and it is the sidebar's.
        compose.onAllNodesWithTag("news-tab-top").assertCountEquals(1)
        compose.onAllNodesWithTag("news-topic-ai").assertCountEquals(1)
        compose.onAllNodes(hasText("code7", substring = true)).assertCountEquals(1)
        tag("feed-header-count").assertTextContains("stories", substring = true)
        compose.onAllNodes(hasText("Top")).assertCountEquals(2) // the sidebar's row and the header
        tag("news-search").assertIsDisplayed()

        tap("nav-foryou")
        compose.awaitNode(hasTestTag("foryou-search"))
        compose.onAllNodesWithTag("foryou-topic-ai").assertCountEquals(1)

        tap("nav-library")
        compose.awaitNode(hasTestTag("library-tab-read"))
        compose.onAllNodesWithTag("library-tab-read").assertCountEquals(1)
        compose.onAllNodesWithTag("library-tab-later").assertCountEquals(1)
    }

    @Test
    fun ownTopic_isInTheSidebarAndOpensItsList_andEditIsSafeToTap() {
        runBlocking { app.container.topicSettings.add("Agents", listOf("agent")) }
        launch()
        val own =
            runBlocking {
                app.container.topicSettings.topics
                    .first()
            }.last()
        tap("news-topic-${own.id}")
        awaitSelected("news-topic-${own.id}")
        compose.awaitNode(hasTestTag("news-item-0"))

        tap("sidebar-topics-edit")
        compose.waitForIdle()
        tag("sidebar").assertIsDisplayed()
    }

    @Test
    fun noScreenShowsTheWordsSidebarOrInspector() {
        launch()
        listOf("nav-news", "nav-foryou", "nav-library", "nav-settings").forEach { route ->
            tap(route)
            compose.waitForIdle()
            compose.onAllNodes(hasText("Sidebar", substring = true, ignoreCase = true)).assertCountEquals(0)
            compose.onAllNodes(hasText("Inspector", substring = true, ignoreCase = true)).assertCountEquals(0)
        }
    }

    @Test
    fun sidebarStaysOnEveryTopLevelScreen_andHighlightsOnlyWhatApplies() {
        launch()
        tap("nav-library")
        awaitSelected("nav-library")
        tag("sidebar").assertIsDisplayed()
        tag("library-tab-later").assertIsSelected()
        tag("news-tab-top").assertIsNotSelected()
        tag("news-topic-all").assertIsNotSelected()

        tap("nav-settings")
        awaitSelected("nav-settings")
        tag("sidebar").assertIsDisplayed()
        listOf("news-tab-top", "news-tab-latest", "library-tab-later", "library-tab-read", "news-topic-all").forEach {
            tag(it).assertIsNotSelected()
        }

        tap("nav-foryou")
        awaitSelected("nav-foryou")
        tag("foryou-topic-all").assertIsSelected()
        tag("news-tab-top").assertIsNotSelected()
        compose.onAllNodesWithTag("news-topic-all").assertCountEquals(0)
    }

    @Test
    fun feed_chosenOnAnotherScreen_goesToNewsWithThatFeed() {
        launch()
        tap("nav-library")
        awaitSelected("nav-library")
        tap("news-tab-latest")
        awaitSelected("nav-news")
        awaitSelected("news-tab-latest")
        tag("news-tab-top").assertIsNotSelected()
        tag("library-tab-later").assertIsNotSelected()
    }

    @Test
    fun libraryList_chosenInTheSidebar_opensLibraryOnThatTab() {
        launch()
        tap("library-tab-read")
        awaitSelected("nav-library")
        awaitSelected("library-tab-read")
        tag("library-tab-later").assertIsNotSelected()
        tap("nav-settings")
        awaitSelected("nav-settings")
        tap("library-tab-later")
        awaitSelected("library-tab-later")
        tag("nav-library").assertIsSelected()
    }

    @Test
    fun topic_appliesToTheOpenNewsOrForYou_andFromElsewhereGoesToNews() {
        launch()
        tap("news-topic-ai")
        awaitSelected("news-topic-ai")

        tap("nav-foryou")
        awaitSelected("foryou-topic-all")
        tap("foryou-topic-security")
        awaitSelected("foryou-topic-security")
        tap("nav-news")
        // Each screen has its own topic.
        awaitSelected("news-topic-ai")

        tap("nav-settings")
        awaitSelected("nav-settings")
        tap("news-topic-hardware")
        awaitSelected("nav-news")
        awaitSelected("news-topic-hardware")
        tap("nav-foryou")
        awaitSelected("foryou-topic-security")
    }

    @Test
    fun turningBetweenSidebarAndBottomBar_keepsScreenFeedSearchAndScroll() {
        launch()
        tap("news-tab-latest")
        awaitSelected("news-tab-latest")
        tap("news-topic-ai")
        awaitSelected("news-topic-ai")
        compose.awaitNode(hasTestTag("news-item-0"))

        tag("news-search").performClick()
        compose.awaitNode(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextInput("agent")
        compose.awaitNode(hasText("agent") and hasSetTextAction())
        compose.awaitNode(hasTestTag("news-item-0"))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(SCROLLED_TO)
        compose.awaitNode(hasTestTag("news-item-$SCROLLED_TO"))
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)

        // Down to the phone layout: bottom bar, segmented control, chips.
        windowSize = PHONE_WIDE to HIGH
        compose.awaitNode(hasTestTag("news-item-$SCROLLED_TO"))
        compose.onAllNodesWithTag("sidebar").assertCountEquals(0)
        tag("nav-news").assertIsSelected()
        compose.onNode(hasSetTextAction()).assertTextContains("agent")
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)

        // Close the search to see the chips and the feed control of the phone layout.
        tag("news-search-close").performClick()
        compose.awaitNode(hasTestTag("news-tab-latest"))
        tag("news-tab-latest").assertIsSelected()
        tag("news-topic-ai").assertIsSelected()

        // And back up.
        windowSize = WIDE to HIGH
        compose.awaitNode(hasTestTag("sidebar"))
        tag("nav-news").assertIsSelected()
        tag("news-tab-latest").assertIsSelected()
        tag("news-topic-ai").assertIsSelected()
        compose.onAllNodes(hasText("code7", substring = true)).assertCountEquals(1)
    }

    /** In-memory settings: the app's DataStore is a process-wide singleton that would leak between tests. */
    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private companion object {
        val WIDE: Dp = 1280.dp
        val PHONE_WIDE: Dp = 600.dp
        val HIGH: Dp = 800.dp
        const val STORIES = 40
        const val SCROLLED_TO = 12
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")

        fun frontPage(): String {
            val hits =
                (0 until STORIES).joinToString(",") { i ->
                    val id = 60_000 + i
                    """{"author":"a$i","created_at_i":${1_795_729_665 + i},"num_comments":${i + 1},""" +
                        """"objectID":"$id",""" +
                        """"points":${500 - i},"story_id":$id,"title":"agent story number $i",""" +
                        """"url":"https://example.com/$i"}"""
                }
            return """{"hits":[$hits],"nbHits":$STORIES,"nbPages":1,"page":0,"hitsPerPage":$STORIES}"""
        }
    }
}
