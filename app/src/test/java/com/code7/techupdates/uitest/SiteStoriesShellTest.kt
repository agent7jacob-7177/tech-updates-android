package com.code7.techupdates.uitest

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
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
import com.code7.techupdates.data.currentTimeMillis
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.local.SourceEntity
import com.code7.techupdates.data.remote.HnApi
import com.code7.techupdates.data.remote.ReaderApi
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.feedStoryId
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val URL = "https://www.theverge.com/story"
private val JsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
private const val PAGE =
    """{"hits":[{"objectID":"1","title":"A front page story","url":"https://example.com/1","author":"pg",""" +
        """"points":10,"num_comments":2,"created_at_i":1000}],"page":0,"nbPages":1}"""

/**
 * A website's stories in the real navigation graph: mixed into Top, narrowed to by the "Sites" filter, and a tap
 * opening the site in the in-app browser from News and from Library, on a phone and on both tablet layouts.
 */
abstract class SiteStoriesShell(
    /** Whether a tap on a Hacker News story picks it for the discussion instead of opening it. */
    private val hasDiscussion: Boolean,
) {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private val verge = StarterSources.all.first()
    private val storyId = feedStoryId(verge.id, URL)

    @Before
    fun installFakes() {
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val now = currentTimeMillis() / 1000
        runBlocking {
            // Hacker News starts off: this user has switched it on.
            val hn = Source.HackerNews
            database.sourceDao().upsert(
                SourceEntity(hn.id, hn.name, hn.siteUrl, hn.feedUrl, hn.kind.name, enabled = true, addedAt = now),
            )
            // The maker's blogs start on; this user has switched them off.
            StarterSources.makers.forEach {
                database.sourceDao().upsert(
                    SourceEntity(it.id, it.name, it.siteUrl, it.feedUrl, it.kind.name, enabled = false, addedAt = now),
                )
            }
            // Just fetched, so no refresh goes to the network.
            database.sourceDao().upsert(
                SourceEntity(
                    verge.id,
                    verge.name,
                    verge.siteUrl,
                    verge.feedUrl,
                    verge.kind.name,
                    enabled = true,
                    addedAt = now,
                    lastAttemptAt = now,
                    lastSuccessAt = now,
                ),
            )
            database.feedItemDao().replaceForSource(
                verge.id,
                listOf(FeedItemEntity(storyId, verge.id, "A story of a website", URL, "Ann", now)),
            )
        }
        app.container =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(MockEngine { respond(PAGE, HttpStatusCode.OK, JsonHeaders) }) },
                createReaderApi = { ReaderApi(MockEngine { respond("") }) },
                createDatabase = { database },
                createSettingsDataStore = { InMemoryPreferences() },
                createPageSnapshots = { PageSnapshots.None },
                createFeedApi = { FakeFeedFetcher() },
                createPrefetchScheduler = { PrefetchScheduler {} },
            )
    }

    @After
    fun close() {
        compose.activityRule.scenario.close()
        database.close()
    }

    private fun tap(tag: String) =
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }

    /** Top: the front page story, then the website's. */
    private fun openNews() {
        compose.setContent { Code7Theme(dynamicColor = false) { AppRoot() } }
        compose.awaitText("A story of a website")
        compose.awaitText("A front page story")
    }

    private fun startedUrl(): String? {
        compose.waitForIdle()
        val intent: Intent? = shadowOf(app).nextStartedActivity
        return intent?.dataString
    }

    private fun assertOnSiteOnly() {
        assertEquals(URL, startedUrl())
        for (tag in listOf("discussion-title", "reader-share")) compose.onAllNodesWithTag(tag).assertCountEquals(0)
    }

    private val siteRow = hasText("A story of a website", substring = true) and hasClickAction()

    /** News, fading out, has the same headline: waits until only the new screen's row is left. */
    private fun tapSiteRow() {
        compose.awaitCondition {
            compose.onAllNodesWithTag("news-sites").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(siteRow).fetchSemanticsNodes().size == 1
        }
        compose.onNode(siteRow).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
    }

    @Test
    fun aWebsitesStory_opensOnItsSite_fromTop_andThenFromRead() {
        openNews()
        compose.onNodeWithTag("news-tab-top").assertIsSelected()
        compose.onAllNodesWithTag("news-tab-my-sites").assertCountEquals(0)
        compose.onNodeWithTag("news-sites").assertIsDisplayed()
        // The front page story keeps its comments button; the website's has none.
        compose.onAllNodesWithTag("news-item-0-comments", useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithTag("news-item-1-comments", useUnmergedTree = true).assertCountEquals(0)
        assertNull(startedUrl())

        tap("news-item-1")
        assertOnSiteOnly()
        // Opened, so read: it leaves the list.
        compose.awaitCondition { compose.onAllNodes(siteRow).fetchSemanticsNodes().isEmpty() }

        tap("nav-library")
        compose.awaitNode(hasTestTag("library-tab-read"))
        tap("library-tab-read")
        tapSiteRow()
        assertOnSiteOnly()
    }

    @Test
    fun aWebsitesStory_opensOnItsSite_fromReadLater() {
        openNews()
        tap("news-item-1-save")
        tap("nav-library")
        tapSiteRow()
        assertOnSiteOnly()
    }

    @Test
    fun aWebsitesStory_inForYou_carriesTheSourcesName_andOpensOnItsSite() {
        openNews()
        tap("nav-${Routes.FOR_YOU}")
        compose.awaitNode(hasTestTag("foryou-item-0"))
        // Its neutral popularity puts it above the front page story's 10 points.
        compose.awaitNode(hasTestTag("foryou-item-0") and hasContentDescription(verge.name, substring = true))
        tap("foryou-item-0")
        assertOnSiteOnly()
    }

    @Test
    fun openingAWebsitesStory_leavesNoOtherDiscussionInThePanel() {
        if (!hasDiscussion) return
        openNews()
        tap("news-item-0")
        compose.awaitNode(hasTestTag("discussion-title"))

        tap("news-item-1")
        assertEquals(URL, startedUrl())
        compose.awaitCondition { compose.onAllNodesWithTag("discussion-title").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aHackerNewsStory_behavesAsWithoutSites() {
        openNews()
        tap("news-item-0")
        compose.awaitNode(hasTestTag(if (hasDiscussion) "discussion-title" else "reader-share"))
        assertNull(startedUrl())
    }

    @Test
    fun theSitesFilter_listsTheSources_andNarrowsToOne() {
        openNews()
        tap("news-sites")
        compose.awaitNode(hasTestTag("news-source-${verge.id}"))
        // The sheet slides in; the clock only runs when the test says so.
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("news-source-all").assertIsSelected()
        compose.onNodeWithTag("news-source-hn").assertIsDisplayed()
        tap("news-source-${verge.id}")
        compose.awaitCondition {
            compose.onAllNodes(hasText("A front page story", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        compose.awaitText("A story of a website")
    }

    @Test
    fun withNoSourceLeft_theListOffersSources() {
        runBlocking {
            for (id in listOf(Source.HN_ID, verge.id)) {
                val row = checkNotNull(database.sourceDao().get(id))
                database.sourceDao().upsert(row.copy(enabled = false))
            }
        }
        compose.setContent { Code7Theme(dynamicColor = false) { AppRoot() } }
        compose.awaitText("No sites to show")
        compose.onNode(hasText("Sources") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) {
            assertTrue(it())
        }
        compose.awaitNode(hasTestTag("source-${verge.id}"))
    }
}

private class InMemoryPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteStoriesPhoneTest : SiteStoriesShell(hasDiscussion = false)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteStoriesTallTest : SiteStoriesShell(hasDiscussion = true)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteStoriesExpandedTest : SiteStoriesShell(hasDiscussion = true)
