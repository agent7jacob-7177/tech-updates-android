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
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.TechUpdatesApp
import com.code7.techupdates.androidAppContainer
import com.code7.techupdates.data.FakeFeedFetcher
import com.code7.techupdates.data.PageSnapshots
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.swipe_mark_read
import com.code7.techupdates.ui.AppRoot
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.work.PrefetchScheduler
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The discussion panel at the right of Expanded windows, in the real navigation graph: what shows it, what a tap on a
 * row does, what the panel keeps, and how it closes.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiscussionPanelTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private var windowSize by mutableStateOf(WIDE to HIGH)

    @Before
    fun installFakes() {
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val hn =
            MockEngine { request ->
                val path = request.url.encodedPath
                if (path.contains("/items/")) {
                    respond(item(path.substringAfterLast('/').toInt()), HttpStatusCode.OK, JSON_HEADERS)
                } else {
                    respond(frontPage(), HttpStatusCode.OK, JSON_HEADERS)
                }
            }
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
        compose.activityRule.scenario.close()
        database.close()
    }

    private fun launch() {
        compose.setContent {
            Code7Theme(dynamicColor = false) {
                Box(Modifier.size(windowSize.first, windowSize.second)) { AppRoot() }
            }
        }
        compose.awaitNode(hasTestTag("news-item-0"))
    }

    private fun tag(tag: String) = compose.onNodeWithTag(tag)

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun tap(tag: String) = tag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }

    private fun awaitTag(tag: String) = compose.awaitNode(hasTestTag(tag))

    private fun awaitNoTag(tag: String) = compose.awaitCondition { !has(tag) }

    /** The panel shows story [i]: its title in the header and its thread, nothing of another story. */
    private fun awaitDiscussion(i: Int) {
        compose.awaitNode(hasTestTag("discussion-title") and hasText(title(i)))
        compose.awaitText(topComment(i))
    }

    private fun title(i: Int) = "agent story number $i"

    private fun topComment(i: Int) = "Top comment on ${ID + i}"

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun openSignals(storyId: Int) =
        runBlocking {
            app.container.learnerStore
                .events()
                .first()
        }.count { it.kind == SignalKind.OPEN && it.story.id == storyId.toString() }

    private fun widthOf(tag: String) = tag(tag).getBoundsInRoot().width

    @Test
    fun newsForYouAndLibrary_showAnEmptyPanel_settingsDoesNot() {
        launch()
        awaitTag("discussion-empty")
        compose.onNode(hasText("No story selected")).assertIsDisplayed()
        compose.onNode(hasText("Pick a story to read its discussion here.")).assertIsDisplayed()

        tap("nav-foryou")
        awaitSelected("nav-foryou")
        tag("discussion-empty").assertIsDisplayed()

        tap("nav-library")
        awaitSelected("nav-library")
        tag("discussion-empty").assertIsDisplayed()

        tap("nav-settings")
        awaitSelected("nav-settings")
        compose.onAllNodesWithTag("discussion-panel").assertCountEquals(0)
    }

    private fun awaitSelected(tag: String) = compose.awaitNode(hasTestTag(tag) and isSelected())

    @Test
    fun tappingARow_showsTheDiscussionInThePanel_andMarksTheRow() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        tag("news-item-1").assertIsSelected()
        tag("news-item-0").assertIsNotSelected()
        // No navigation: the list and the sidebar are still there, and no reader opened.
        tag("news-item-0").assertIsDisplayed()
        tag("sidebar").assertIsDisplayed()
        compose.onAllNodesWithTag("reader-share").assertCountEquals(0)
        tag("discussion-open-article").assertIsDisplayed()
        tag("discussion-share").assertIsDisplayed()
        tag("discussion-close").assertIsDisplayed()
    }

    @Test
    fun theCommentsButton_showsTheDiscussionToo_withoutAnArticleOpen() {
        launch()
        tap("news-item-2-comments")
        awaitDiscussion(2)
        tag("news-item-2").assertIsSelected()
        compose.onAllNodesWithTag("comments-header").assertCountEquals(0)
        compose.onAllNodesWithTag("reader-share").assertCountEquals(0)
        // A row tap records what a comments tap does: no OPEN signal, so For you has learnt nothing from it.
        assertEquals(0, openSignals(ID + 2))
    }

    @Test
    fun anotherStory_replacesTheDiscussion_neverShowingTheOldCommentsUnderTheNewTitle() {
        launch()
        tap("news-item-0")
        awaitDiscussion(0)
        tap("news-item-3")
        // Frame by frame: the old thread never shows under the new title, and the new one never under the old.
        compose.awaitCondition {
            val oldThread = compose.onAllNodes(hasText(topComment(0))).fetchSemanticsNodes().isNotEmpty()
            val newTitle =
                compose
                    .onAllNodes(
                        hasTestTag("discussion-title") and hasText(title(3)),
                    ).fetchSemanticsNodes()
            assertTrue("old comments under the new title", !(oldThread && newTitle.isNotEmpty()))
            compose.onAllNodes(hasText(topComment(3))).fetchSemanticsNodes().isNotEmpty()
        }
        awaitDiscussion(3)
        compose.onAllNodes(hasText(topComment(0))).assertCountEquals(0)
        compose.onAllNodes(hasText(title(0)) and hasAnyAncestor(hasTestTag("discussion-panel"))).assertCountEquals(0)
        tag("news-item-3").assertIsSelected()
        tag("news-item-0").assertIsNotSelected()
    }

    @Test
    fun articleButton_opensTheReader_andBackKeepsPanelListPositionAndFolds() {
        launch()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(SCROLLED_TO)
        awaitTag("news-item-$SCROLLED_TO")
        tap("news-item-$SCROLLED_TO")
        awaitDiscussion(SCROLLED_TO)
        // Replies start folded; open the one with a reply of its own.
        compose.onNode(hasText(replyTwo(SCROLLED_TO), substring = true)).assertIsDisplayed()
        compose.onAllNodes(hasText(replyThree(SCROLLED_TO), substring = true)).assertCountEquals(0)
        compose.onNode(hasText(replyTwo(SCROLLED_TO), substring = true)).performClick()
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)

        tap("discussion-open-article")
        awaitTag("reader-share")
        // The article is opened as from a list: the reader records the OPEN.
        compose.awaitCondition { openSignals(ID + SCROLLED_TO) == 1 }
        // The reader is full screen: no sidebar, no panel.
        awaitNoTag("discussion-panel")
        awaitNoTag("sidebar")
        tap("reader-back")

        awaitTag("discussion-panel")
        awaitDiscussion(SCROLLED_TO)
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)
        tag("news-item-$SCROLLED_TO").assertIsSelected()
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)
    }

    @Test
    fun closeButton_returnsToTheEmptyPanel() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        tap("discussion-close")
        awaitTag("discussion-empty")
        tag("news-item-1").assertIsNotSelected()
    }

    @Test
    fun eachTab_remembersItsOwnStory() {
        launch()
        // A saved story gives Library a row.
        tap("news-item-5-save")
        tap("news-item-1")
        awaitDiscussion(1)

        tap("nav-library")
        awaitSelected("nav-library")
        tap("library-tab-later")
        awaitTag("later-item-0")
        tag("discussion-empty").assertIsDisplayed()
        tap("later-item-0")
        awaitDiscussion(5)
        tag("later-item-0").assertIsSelected()

        tap("nav-news")
        awaitSelected("nav-news")
        awaitDiscussion(1)
        tag("news-item-1").assertIsSelected()

        tap("nav-foryou")
        awaitSelected("nav-foryou")
        tag("discussion-empty").assertIsDisplayed()

        tap("nav-library")
        awaitSelected("nav-library")
        awaitDiscussion(5)
    }

    @Test
    fun aStoryThatLeavesTheList_staysInThePanel() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        compose.performCustomAction(tag("news-item-1"), string(Res.string.swipe_mark_read))
        // Gone from the list (its title is only in the panel now), still in the panel.
        compose.awaitCondition {
            compose
                .onAllNodes(
                    hasText(title(1)) and !hasAnyAncestor(hasTestTag("discussion-panel")),
                ).fetchSemanticsNodes()
                .isEmpty()
        }
        awaitDiscussion(1)
        tap("discussion-close")
        awaitTag("discussion-empty")
    }

    @Test
    fun back_closesThePanelFirst_thenLeavesAsBefore() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        back()
        awaitTag("discussion-empty")
        tag("nav-news").assertIsSelected()
    }

    @Test
    fun back_afterAnotherTab_closesThePanelBeforePoppingTheTab() {
        launch()
        tap("nav-library")
        awaitSelected("nav-library")
        tap("nav-news")
        awaitSelected("nav-news")
        tap("news-item-1")
        awaitDiscussion(1)
        back()
        awaitTag("discussion-empty")
        tag("nav-news").assertIsSelected()
    }

    @Test
    fun focusOrder_isSidebarThenListThenPanel() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        // The order of the semantics tree, which TalkBack reads and keyboard focus follows.
        val order = mutableListOf<String>()

        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.TestTag)?.let { order += it }
            node.children.forEach(::walk)
        }
        walk(compose.onRoot().fetchSemanticsNode())
        val sidebar = order.indexOf("sidebar")
        val list = order.indexOf("news-item-1")
        val panel = order.indexOf("discussion-panel")
        assertTrue("sidebar, list, panel in that order: $sidebar $list $panel", sidebar in 0 until list && list < panel)
        assertTrue(order.indexOf("discussion-title") > panel && order.indexOf("discussion-close") > panel)
    }

    @Test
    fun phoneLayout_keepsTheList_andTurningBackShowsTheSameStory() {
        launch()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(SCROLLED_TO)
        awaitTag("news-item-$SCROLLED_TO")
        tap("news-item-$SCROLLED_TO")
        awaitDiscussion(SCROLLED_TO)

        windowSize = PHONE_WIDE to HIGH
        awaitNoTag("discussion-panel")
        awaitNoTag("sidebar")
        tag("news-item-$SCROLLED_TO").assertIsDisplayed()
        // No selected state on a phone.
        assertTrue(SemanticsProperties.Selected !in tag("news-item-$SCROLLED_TO").fetchSemanticsNode().config)

        windowSize = WIDE to HIGH
        awaitTag("discussion-panel")
        awaitDiscussion(SCROLLED_TO)
        tag("news-item-$SCROLLED_TO").assertIsSelected()
    }

    @Test
    fun onPhones_aRowOpensTheReader_andTheCommentsButtonTheDiscussionScreen() {
        windowSize = PHONE to HIGH
        launch()
        compose.onAllNodesWithTag("discussion-panel").assertCountEquals(0)
        tap("news-item-1-comments")
        awaitTag("comments-header")
        tap("comments-back")
        awaitTag("news-item-1")
        tap("news-item-1")
        awaitTag("reader-share")
    }

    @Test
    fun panelWidth_is420_andOnNarrowExpandedWindows360_leavingTheListRoom() {
        launch()
        assertEquals(420f, widthOf("discussion-panel").value, 0.5f)
        windowSize = IPAD_MINI to IPAD_MINI_HIGH
        compose.awaitCondition { widthOf("discussion-panel").value < NARROW_LIMIT }
        assertEquals(360f, widthOf("discussion-panel").value, 0.5f)
        val list = tag("news-item-0").getBoundsInRoot()
        assertTrue("the list is at least 360 dp wide: ${list.width}", list.width.value >= 360f)
    }

    @Test
    fun withoutABottomBar_theListsDrawToTheWindowsEdge_withTheGestureBarAsContentPadding() {
        launch()
        compose.runOnUiThread {
            val bar = (GESTURE_BAR * compose.activity.resources.displayMetrics.density).toInt()
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bar))
                    .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
        val list =
            compose.onNode(
                hasScrollToIndexAction() and
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                    !hasAnyAncestor(hasTestTag("discussion-panel")),
            )
        compose.awaitCondition { list.getBoundsInRoot().bottom.value >= HIGH.value - 1f }
        list.performScrollToIndex(STORIES)
        awaitTag("news-item-${STORIES - 1}")
        compose.awaitCondition {
            tag("news-item-${STORIES - 1}").getBoundsInRoot().bottom.value <= HIGH.value - GESTURE_BAR + 1f
        }
    }

    /** In-memory settings: the app's DataStore is a process-wide singleton that would leak between tests. */
    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private companion object {
        val WIDE: Dp = 1280.dp
        val PHONE: Dp = 393.dp
        val PHONE_WIDE: Dp = 600.dp
        val IPAD_MINI: Dp = 1133.dp
        val IPAD_MINI_HIGH: Dp = 744.dp
        val HIGH: Dp = 800.dp
        const val STORIES = 40
        const val GESTURE_BAR = 48
        const val SCROLLED_TO = 12
        const val FRAME = 100L
        const val NARROW_LIMIT = 400f
        const val ID = 60_000
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")

        fun replyTwo(i: Int) = "Reply two on ${ID + i}"

        fun replyThree(i: Int) = "Deep reply three on ${ID + i}"

        fun frontPage(): String {
            val hits =
                (0 until STORIES).joinToString(",") { i ->
                    val id = ID + i
                    """{"author":"a$i","created_at_i":${1_795_729_665 + i},"num_comments":3,""" +
                        """"objectID":"$id",""" +
                        """"points":${500 - i},"story_id":$id,"title":"agent story number $i",""" +
                        """"url":"https://example.com/$i"}"""
                }
            return """{"hits":[$hits],"nbHits":$STORIES,"nbPages":1,"page":0,"hitsPerPage":$STORIES}"""
        }

        /** The thread of story [id]: a top comment, its reply (folded at first) and a reply to that. */
        fun item(id: Int): String {
            val i = id - ID
            val three = """{"id":${id * 10 + 3},"author":"c","text":"${replyThree(
                i,
            )}","created_at_i":1795729900,"children":[]}"""
            val two =
                """{"id":${id * 10 + 2},"author":"b","text":"${replyTwo(
                    i,
                )}","created_at_i":1795729800,"children":[$three]}"""
            val one =
                """{"id":${id * 10 + 1},"author":"a","text":"${topComment0(
                    id,
                )}","created_at_i":1795729700,"children":[$two]}"""
            return """{"id":$id,"type":"story","author":"a$i","title":"agent story number $i",""" +
                """"url":"https://example.com/$i","points":${500 - i},"created_at_i":${1_795_729_665 + i},""" +
                """"children":[$one]}"""
        }

        private fun topComment0(id: Int) = "Top comment on $id"
    }
}
