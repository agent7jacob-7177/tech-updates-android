package com.code7.techupdates.uitest

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.test.assertTextEquals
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
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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
 * The Tall layout (a tablet held upright) in the real navigation graph: the icon strip instead of the bottom bar, the
 * discussion sheet at the bottom, what it keeps when the tablet is turned, and the bottom edge of the lists.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TallShellTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private var windowSize by mutableStateOf(TALL_WIDTH to TALL_HEIGHT)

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
                Box(Modifier.requiredSize(windowSize.first, windowSize.second)) { AppRoot() }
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

    /** The vertical list of stories (not the topic chips, which scroll sideways). */
    private fun storyList() =
        compose.onNode(
            hasScrollToIndexAction() and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                !hasAnyAncestor(hasTestTag("discussion-sheet")) and
                !hasAnyAncestor(hasTestTag("discussion-panel")),
        )

    private fun boundsOf(tag: String) = tag(tag).getBoundsInRoot()

    private fun awaitSelected(tag: String) = compose.awaitNode(hasTestTag(tag) and isSelected())

    private fun label(tag: String) =
        tag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    @Test
    fun iconStrip_replacesTheBottomBar_withTheFourDestinations() {
        launch()
        val strip = boundsOf("icon-strip")
        assertEquals(56f, strip.width.value, 0.5f)
        assertEquals(0f, strip.left.value, 0.5f)
        listOf("news" to "News", "foryou" to "For you", "library" to "Library", "settings" to "Settings").forEach {
            val node = tag("nav-${it.first}")
            node.assertIsDisplayed()
            assertEquals(it.second, label("nav-${it.first}"))
            assertEquals(Role.Tab, node.fetchSemanticsNode().config[SemanticsProperties.Role])
            val size = node.getBoundsInRoot()
            assertTrue("a 48 dp target: $size", size.width.value >= 48f && size.height.value >= 48f)
            compose.onNode(hasTestTag("nav-${it.first}") and hasAnyAncestor(hasTestTag("icon-strip"))).assertExists()
            // No visible label: the name is the description only.
            compose.onAllNodes(hasText(it.second) and hasAnyAncestor(hasTestTag("icon-strip"))).assertCountEquals(0)
        }
        tag("nav-news").assertIsSelected()
        // Only the strip: no sidebar, and the screen keeps its own controls and wordmark.
        compose.onAllNodesWithTag("sidebar").assertCountEquals(0)
        tag("news-tab-top").assertIsDisplayed()
        tag("news-topic-ai").assertIsDisplayed()
        // The strip is as high as the window above the sheet: all of it.
        assertEquals(TALL_HEIGHT.value, strip.height.value, 0.5f)
    }

    @Test
    fun theStrip_navigates_andSettingsHasNoSheet() {
        launch()
        tap("nav-foryou")
        awaitSelected("nav-foryou")
        tag("foryou-topic-all").assertIsDisplayed()
        tap("nav-library")
        awaitSelected("nav-library")
        tap("nav-settings")
        awaitSelected("nav-settings")
        awaitNoTag("discussion-sheet")
        tag("icon-strip").assertIsDisplayed()
        tap("nav-news")
        awaitSelected("nav-news")
    }

    @Test
    fun withoutAPick_thereIsNoSheetAndNoEmptyState() {
        launch()
        assertTrue(!has("discussion-sheet") && !has("discussion-empty") && !has("discussion-panel"))
    }

    @Test
    fun pickingARow_opensTheSheet_45PercentHigh_overTheWholeWidth_andMarksTheRow() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        compose.awaitCondition { boundsOf("discussion-sheet").height.value > TALL_HEIGHT.value * SHEET - 1f }
        val sheet = boundsOf("discussion-sheet")
        assertEquals(TALL_HEIGHT.value * SHEET, sheet.height.value, 1f)
        assertEquals(0f, sheet.left.value, 0.5f)
        assertEquals(TALL_WIDTH.value, sheet.width.value, 0.5f)
        assertEquals(TALL_HEIGHT.value, sheet.bottom.value, 0.5f)
        tag("news-item-1").assertIsSelected()
        tag("news-item-0").assertIsNotSelected()
        // The list is usable above the sheet and ends at its top edge.
        tag("news-item-0").assertIsDisplayed()
        tag("icon-strip").assertIsDisplayed()
        compose.onAllNodesWithTag("reader-share").assertCountEquals(0)
        // The header is compact: well under a third of the sheet.
        assertTrue(boundsOf("discussion-header").height.value <= sheet.height.value / 3f)
        tag("discussion-open-article").assertIsDisplayed()
        tag("discussion-share").assertIsDisplayed()
        tag("discussion-close").assertIsDisplayed()
        assertTrue(boundsOf("discussion-close").height.value >= 48f && boundsOf("discussion-share").width.value >= 48f)
        // Pick again: the sheet shows the other story only.
        tap("news-item-2")
        awaitDiscussion(2)
        tag("news-item-1").assertIsNotSelected()
    }

    @Test
    fun theCommentsButton_picksToo_recordingNoOpen() {
        launch()
        tap("news-item-2-comments")
        awaitDiscussion(2)
        tag("news-item-2").assertIsSelected()
        assertEquals(0, openSignals(ID + 2))
        compose.onAllNodesWithTag("comments-header").assertCountEquals(0)
    }

    @Test
    fun theSheet_isTheDiscussionOfThePanel_withTheSameTags() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        compose.onNode(hasText(title(1)) and hasAnyAncestor(hasTestTag("discussion-header"))).assertIsDisplayed()
        tag("discussion-open-article").assertTextEquals("Read article")
    }

    @Test
    fun closeButton_closesTheSheet() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        tap("discussion-close")
        awaitNoTag("discussion-sheet")
        tag("news-item-1").assertIsNotSelected()
        assertTrue(!has("discussion-empty"))
    }

    @Test
    fun back_closesTheSheetFirst() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        back()
        awaitNoTag("discussion-sheet")
        tag("nav-news").assertIsSelected()
    }

    @Test
    fun aRowThatWouldBeCoveredBySheet_isScrolledIntoView() {
        launch()
        // A row in the lower third: the sheet will take its place.
        val low =
            (0 until STORIES).first {
                has("news-item-$it") &&
                    boundsOf("news-item-$it").top.value > TALL_HEIGHT.value * 0.6f
            }
        tap("news-item-$low")
        awaitDiscussion(low)
        compose.awaitCondition { boundsOf("discussion-sheet").height.value > TALL_HEIGHT.value * SHEET - 1f }
        compose.awaitCondition {
            has("news-item-$low") &&
                boundsOf("news-item-$low").bottom.value <= boundsOf("discussion-sheet").top.value + 1f
        }
        tag("news-item-$low").assertIsDisplayed()
    }

    @Test
    fun theListEndsAtTheSheet_soItsLastRowCanBeReached() {
        launch()
        tap("news-item-1")
        awaitDiscussion(1)
        compose.awaitCondition { boundsOf("discussion-sheet").height.value > TALL_HEIGHT.value * SHEET - 1f }
        storyList().performScrollToIndex(STORIES - 1)
        awaitTag("news-item-${STORIES - 1}")
        compose.awaitCondition {
            boundsOf("news-item-${STORIES - 1}").bottom.value <=
                boundsOf("discussion-sheet").top.value + 1f
        }
    }

    @Test
    fun turningTheTablet_keepsTheScreen_theLists_andEachPick() {
        launch()
        storyList().performScrollToIndex(SCROLLED_TO)
        awaitTag("news-item-$SCROLLED_TO")
        tap("news-item-$SCROLLED_TO")
        awaitDiscussion(SCROLLED_TO)
        compose.onNode(hasText(replyTwo(SCROLLED_TO), substring = true)).performClick()
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)

        // On its side: the same story in the panel, the same list place, the folded thread.
        windowSize = WIDE to LOW
        awaitTag("discussion-panel")
        awaitNoTag("discussion-sheet")
        awaitNoTag("icon-strip")
        awaitDiscussion(SCROLLED_TO)
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)
        tag("news-item-$SCROLLED_TO").assertIsSelected()
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)
        // A story picked in the panel is in the sheet when it is turned back.
        tap("news-item-${SCROLLED_TO + 1}")
        awaitDiscussion(SCROLLED_TO + 1)

        windowSize = TALL_WIDTH to TALL_HEIGHT
        awaitTag("discussion-sheet")
        awaitNoTag("discussion-panel")
        awaitTag("icon-strip")
        awaitDiscussion(SCROLLED_TO + 1)
        tag("news-item-${SCROLLED_TO + 1}").assertIsSelected()
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)

        // A phone has neither, and keeps the pick for later.
        windowSize = PHONE to TALL_HEIGHT
        awaitNoTag("discussion-sheet")
        awaitNoTag("icon-strip")
        tag("nav-news").assertIsSelected()
        windowSize = TALL_WIDTH to TALL_HEIGHT
        awaitDiscussion(SCROLLED_TO + 1)
    }

    @Test
    fun readArticle_opensTheFullScreenReader_andBackReturnsToTheSameSheetAndPlace() {
        launch()
        storyList().performScrollToIndex(SCROLLED_TO)
        awaitTag("news-item-$SCROLLED_TO")
        tap("news-item-$SCROLLED_TO")
        awaitDiscussion(SCROLLED_TO)
        compose.onNode(hasText(replyTwo(SCROLLED_TO), substring = true)).performClick()
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)
        tap("discussion-open-article")
        awaitTag("reader-share")
        awaitNoTag("discussion-sheet")
        awaitNoTag("icon-strip")
        assertEquals(TALL_WIDTH.value, boundsOf("reader-share").right.value.coerceAtLeast(TALL_WIDTH.value), 0.5f)
        tap("reader-back")
        awaitTag("discussion-sheet")
        awaitDiscussion(SCROLLED_TO)
        compose.awaitText(replyThree(SCROLLED_TO), substring = true)
        tag("news-item-$SCROLLED_TO").assertIsSelected()
        compose.onAllNodesWithTag("news-item-0").assertCountEquals(0)
    }

    @Test
    fun eachTab_keepsItsOwnPick() {
        launch()
        tap("news-item-5-save")
        tap("news-item-1")
        awaitDiscussion(1)
        tap("nav-library")
        awaitSelected("nav-library")
        tap("library-tab-later")
        awaitTag("later-item-0")
        awaitNoTag("discussion-sheet")
        tap("later-item-0")
        awaitDiscussion(5)
        tap("nav-news")
        awaitSelected("nav-news")
        awaitDiscussion(1)
        tap("nav-foryou")
        awaitSelected("nav-foryou")
        awaitNoTag("discussion-sheet")
    }

    @Test
    fun aStoryWithoutALink_saysReadPost_inTheSheetAndThePanel() {
        launch()
        tap("news-item-$NO_LINK")
        awaitDiscussion(NO_LINK)
        tag("discussion-open-article").assertTextEquals("Read post")
        tap("news-item-1")
        awaitDiscussion(1)
        tag("discussion-open-article").assertTextEquals("Read article")
        tap("news-item-$NO_LINK")
        awaitDiscussion(NO_LINK)
        windowSize = WIDE to LOW
        awaitTag("discussion-panel")
        awaitDiscussion(NO_LINK)
        tag("discussion-open-article").assertTextEquals("Read post")
        // Same action: the reader.
        tap("discussion-open-article")
        awaitTag("reader-share")
    }

    @Test
    fun onPhones_nothingChanges() {
        windowSize = PHONE to TALL_HEIGHT
        launch()
        awaitNoTag("icon-strip")
        tag("nav-news").assertIsDisplayed()
        tap("news-item-1")
        awaitTag("reader-share")
        assertTrue(!has("discussion-sheet"))
    }

    @Test
    fun listsDrawToTheWindowsEdge_withTheGestureBarAsContentPadding() {
        launch()
        showSystemBarBottom(GESTURE_BAR)
        // No blank strip: the list reaches the window's edge ...
        val list = storyList()
        compose.awaitCondition { list.getBoundsInRoot().bottom.value >= TALL_HEIGHT.value - 1f }
        // ... and at its end the last row is clear of the gesture bar.
        list.performScrollToIndex(STORIES)
        awaitTag("news-item-${STORIES - 1}")
        compose.awaitCondition {
            boundsOf("news-item-${STORIES - 1}").bottom.value <=
                TALL_HEIGHT.value - GESTURE_BAR + 1f
        }
        // With the sheet open, the sheet has the bar and the list ends above it.
        tap("news-item-${STORIES - 1}")
        awaitDiscussion(STORIES - 1)
        compose.awaitCondition { boundsOf("discussion-sheet").height.value > TALL_HEIGHT.value * SHEET - 1f }
        compose.awaitCondition {
            list.getBoundsInRoot().bottom.value <= boundsOf("discussion-sheet").top.value + 1f
        }
    }

    /** The screen's own scrolling content: the first vertical scroller outside the discussion. */
    private fun screenScroller() =
        compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                !hasAnyAncestor(hasTestTag("discussion-sheet")) and
                !hasAnyAncestor(hasTestTag("discussion-panel")),
        )[0]

    @Test
    fun forYouAndSettings_drawToTheWindowsEdge() {
        launch()
        showSystemBarBottom(GESTURE_BAR)
        listOf("foryou" to TALL_HEIGHT, "settings" to TALL_HEIGHT).forEach { (route, height) ->
            tap("nav-$route")
            awaitSelected("nav-$route")
            compose.awaitCondition { screenScroller().getBoundsInRoot().bottom.value >= height.value - 1f }
        }
    }

    private fun showSystemBarBottom(height: Int) {
        compose.runOnUiThread {
            val density = compose.activity.resources.displayMetrics.density
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (height * density).toInt()))
                    .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
    }

    /** In-memory settings: the app's DataStore is a process-wide singleton that would leak between tests. */
    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private companion object {
        val TALL_WIDTH: Dp = 834.dp
        val TALL_HEIGHT: Dp = 1194.dp
        val WIDE: Dp = 1280.dp
        val LOW: Dp = 800.dp
        val PHONE: Dp = 393.dp
        const val SHEET = 0.45f
        const val NO_LINK = 4
        const val GESTURE_BAR = 48
        const val STORIES = 40
        const val SCROLLED_TO = 12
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
                        """"points":${500 - i},"story_id":$id,"title":"agent story number $i"${urlField(i)}}"""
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
                urlField(i).removePrefix(",").let { if (it.isEmpty()) it else "$it," } +
                """"points":${500 - i},""" +
                """"created_at_i":${1_795_729_665 + i},""" +
                """"children":[$one]}"""
        }

        /** The `url` of story [i]: none for [NO_LINK], an Ask HN post. */
        private fun urlField(i: Int) = if (i == NO_LINK) "" else ",\"url\":\"https://example.com/$i\""

        private fun topComment0(id: Int) = "Top comment on $id"
    }
}
