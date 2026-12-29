package com.code7.techupdates.uitest

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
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
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.local.SourceEntity
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.feedStoryId
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.reader_next_article
import com.code7.techupdates.resources.reader_previous_article
import com.code7.techupdates.ui.AppRoot
import com.code7.techupdates.ui.Routes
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Swiping between articles in the real navigation graph: which list's order the reader gets, when it gets none, and
 * where Back leads. The website's story in the list opens on its site, so the reader passes over it.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwipeArticlesShellTest {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private val verge = StarterSources.all.first()

    @Before
    fun installFakes() {
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        runBlocking { addSources() }
        val hn =
            MockEngine { request ->
                val path = request.url.encodedPath
                val body = if ("/items/" in path) item(path.substringAfterLast('/').toInt()) else frontPage()
                respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        app.container =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(hn) },
                createReaderApi = { ReaderApi(MockEngine { respond("") }) },
                createDatabase = { database },
                createSettingsDataStore = { InMemoryPreferences() },
                createPageSnapshots = { PageSnapshots.None },
                createFeedApi = { FakeFeedFetcher() },
                createPrefetchScheduler = { PrefetchScheduler {} },
            )
    }

    /** Hacker News and one website, just fetched; the maker's blogs are off. */
    private suspend fun addSources() {
        val now = currentTimeMillis() / 1000

        fun row(
            source: Source,
            enabled: Boolean,
        ) = SourceEntity(
            source.id,
            source.name,
            source.siteUrl,
            source.feedUrl,
            source.kind.name,
            enabled = enabled,
            addedAt = now,
            lastAttemptAt = now,
            lastSuccessAt = now,
        )
        StarterSources.makers.forEach { database.sourceDao().upsert(row(it, enabled = false)) }
        for (source in listOf(Source.HackerNews, verge)) database.sourceDao().upsert(row(source, enabled = true))
        val url = "https://www.theverge.com/story"
        database.feedItemDao().replaceForSource(
            verge.id,
            listOf(FeedItemEntity(feedStoryId(verge.id, url), verge.id, SITE_STORY, url, "Ann", now)),
        )
    }

    @After
    fun close() {
        compose.activityRule.scenario.close()
        database.close()
    }

    private fun launch(
        window: DpSize = PHONE,
        startRoute: String? = null,
    ) {
        compose.setContent {
            Code7Theme(dynamicColor = false) { Box(Modifier.size(window)) { AppRoot(startRoute = startRoute) } }
        }
        if (startRoute == null) {
            compose.awaitText(SITE_STORY)
            awaitRow(0)
        }
    }

    private fun title(i: Int) = "Story number $i."

    private fun row(i: Int) = hasText(title(i), substring = true) and hasClickAction()

    private fun awaitRow(i: Int) = compose.awaitNode(row(i))

    private fun tapRow(i: Int) =
        compose.onNode(row(i)).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }

    private fun tap(tag: String) {
        compose.awaitNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
    }

    /** The reader rests on story [i]: no other article is composed, and its OPEN is recorded. */
    private fun awaitArticle(i: Int) {
        val inReader = hasAnyAncestor(hasTestTag("reader-content"))
        compose.awaitCondition {
            val shown = compose.onAllNodes(hasText("Story number ", substring = true) and inReader)
            val texts = shown.fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].joinToString() }
            texts == listOf(title(i)) && i in opens()
        }
        compose.onNode(hasText(title(i)) and inReader).assertIsDisplayed()
    }

    private fun page(forward: Boolean = true) {
        val label = if (forward) Res.string.reader_next_article else Res.string.reader_previous_article
        compose.performCustomAction(compose.onNodeWithTag("reader-back"), string(label))
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.awaitCondition { compose.onAllNodesWithTag("reader-share").fetchSemanticsNodes().isEmpty() }
    }

    /** The stories with an OPEN signal, oldest first. */
    private fun opens(): List<Int> =
        runBlocking {
            app.container.learnerStore
                .events()
                .first()
        }.filter { it.kind == SignalKind.OPEN }.map { it.story.id.toInt() - ID }

    private fun assertNoPager() = compose.onAllNodesWithTag("reader-pager").assertCountEquals(0)

    @Test
    fun fromNews_theReaderFollowsTheList_withoutTheSitesStory() {
        launch()
        tapRow(0)
        awaitArticle(0)
        compose.onNodeWithTag("reader-pager").assertExists()
        page()
        awaitArticle(1)
        page()
        awaitArticle(2)
        assertEquals(listOf(0, 1, 2), opens())
        compose.onAllNodes(hasText(SITE_STORY)).assertCountEquals(0)
    }

    @Test
    fun markingReadInTheList_changesNothingForTheOpenReader_andBackShowsTheLastArticlesRow() {
        launch()
        tapRow(0)
        awaitArticle(0)
        val next = checkNotNull(app.container.storyRepository.story("${ID + 1}"))
        runBlocking { app.container.libraryRepository.markRead(next, ReadHow.MANUAL) }
        for (i in 1..FAR) {
            page()
            awaitArticle(i)
        }
        assertEquals((0..FAR).toList(), opens())
        back()
        awaitRow(FAR)
        compose.onNode(row(FAR)).assertIsDisplayed()
        // The list did change meanwhile, and it scrolled: neither the read story nor the first one is in sight.
        compose.onAllNodes(row(1)).assertCountEquals(0)
        compose.onAllNodes(row(0)).assertCountEquals(0)
    }

    @Test
    fun withoutASwipe_theListStaysWhereItWas() {
        launch()
        tapRow(0)
        awaitArticle(0)
        back()
        awaitRow(0)
        compose.onNode(row(0)).assertIsDisplayed()
    }

    @Test
    fun thePanelsArticle_followsTheListBesideIt() {
        launch(window = WIDE)
        tapRow(1)
        tap("discussion-open-article")
        awaitArticle(1)
        page(forward = false)
        awaitArticle(0)
        page()
        awaitArticle(1)
        page()
        awaitArticle(2)
        assertEquals(listOf(1, 0, 2), opens())
        back()
        compose.awaitNode(hasTestTag("discussion-title") and hasText(title(1)))
        awaitRow(2)
    }

    @Test
    fun aLink_opensAReaderWithoutPages() {
        launch(startRoute = Routes.story("$ID"))
        compose.awaitText(title(0))
        assertNoPager()
    }

    @Test
    fun fromTheFullScreenDiscussion_theReaderHasNoPages() {
        launch()
        tap("news-item-0-comments")
        tap("comments-header")
        awaitArticle(0)
        assertNoPager()
    }

    @Test
    fun theDiscussionOfAnArticleSwipedTo_leadsBackToTheSameReader() {
        launch()
        tapRow(0)
        awaitArticle(0)
        page()
        awaitArticle(1)
        tap("reader-comments")
        compose.awaitNode(hasTestTag("comments-header") and hasText(title(1), substring = true))
        tap("comments-header")
        compose.awaitCondition { compose.onAllNodesWithTag("comments-header").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("reader-pager").assertExists()
        compose.awaitText(title(1))
        // One reader, not a second one on top.
        back()
        awaitRow(1)
        assertEquals(listOf(0, 1), opens())
    }

    /** In-memory settings: the app's DataStore is a process-wide singleton that would leak between tests. */
    private class InMemoryPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private companion object {
        val PHONE = DpSize(393.dp, 800.dp)
        val WIDE = DpSize(1280.dp, 800.dp)
        const val SITE_STORY = "A story of a website"
        const val STORIES = 30
        const val ID = 60_000

        /** Far enough down that its row is not on the first screen. */
        const val FAR = 14

        fun frontPage() =
            (0 until STORIES).joinToString(",", """{"hits":[""", """],"nbPages":1,"page":0}""") { i ->
                """{"author":"a","created_at_i":${1_795_729_665 - i},"num_comments":3,"objectID":"${ID + i}",""" +
                    """"points":${500 - i},"title":"Story number $i.","url":"https://example.com/$i"}"""
            }

        fun item(id: Int) =
            """{"id":$id,"type":"story","author":"a","title":"Story number ${id - ID}.",""" +
                """"url":"https://example.com/${id - ID}","points":10,"created_at_i":1795729665,"children":[]}"""
    }
}
