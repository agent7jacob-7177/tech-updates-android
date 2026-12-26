package com.code7.techupdates.uitest

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val URL = "https://elsewhere.test/article"
private val JsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
private const val PAGE = """{"hits":[],"page":0,"nbPages":1}"""

/**
 * A followed site's story that opens in the reader (task 2616), in the real navigation graph: from News, For you and
 * the Library and by its id alone, on a phone and on both tablet layouts, where no panel or sheet takes it.
 */
abstract class SiteReaderShell {
    @get:Rule(order = 0)
    val deterministic = DeterministicUiRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TechUpdatesApp>()
    private lateinit var database: AppDatabase
    private val site = StarterSources.all.single { it.id == "lobsters" }
    private val storyId = feedStoryId(site.id, URL)

    @Before
    fun installFakes() {
        compose.mainClock.autoAdvance = false
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val now = currentTimeMillis() / 1000
        runBlocking {
            // The maker's blogs and Hacker News are off: the site's story is the only one.
            (StarterSources.makers + Source.HackerNews).forEach {
                database.sourceDao().upsert(
                    SourceEntity(it.id, it.name, it.siteUrl, it.feedUrl, it.kind.name, enabled = false, addedAt = now),
                )
            }
            // Just fetched, so no refresh goes to the network.
            database.sourceDao().upsert(
                SourceEntity(
                    site.id,
                    site.name,
                    site.siteUrl,
                    site.feedUrl,
                    site.kind.name,
                    enabled = true,
                    addedAt = now,
                    lastAttemptAt = now,
                    lastSuccessAt = now,
                ),
            )
            database.feedItemDao().replaceForSource(
                site.id,
                listOf(FeedItemEntity(storyId, site.id, "A story of a website", URL, "Ann", now)),
            )
        }
        app.container =
            androidAppContainer(
                context = app,
                createHnApi = { HnApi(MockEngine { respond(PAGE, HttpStatusCode.OK, JsonHeaders) }) },
                createReaderApi = { ReaderApi(MockEngine { respond("Placeholder article text.") }) },
                createDatabase = { database },
                createSettingsDataStore = { SiteReaderPreferences() },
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

    private fun open(startRoute: String? = null) {
        compose.setContent { Code7Theme(dynamicColor = false) { AppRoot(startRoute = startRoute) } }
    }

    private fun assertInReader() {
        compose.awaitNode(hasTestTag("reader-share"))
        compose.awaitText("Placeholder article text.")
        compose.onAllNodesWithTag("reader-comments").assertCountEquals(0)
        for (tag in listOf("discussion-title", "discussion-empty")) {
            compose.onAllNodesWithTag(tag).assertCountEquals(0)
        }
        compose.waitForIdle()
        val intent: Intent? = shadowOf(app).nextStartedActivity
        assertNull(intent)
    }

    @Test
    fun itOpensInTheReader_fromNews() {
        open()
        compose.awaitText("A story of a website")
        tap("news-item-0")
        assertInReader()
    }

    @Test
    fun itOpensInTheReader_fromForYou() {
        open()
        compose.awaitText("A story of a website")
        tap("nav-${Routes.FOR_YOU}")
        compose.awaitNode(hasTestTag("foryou-item-0"))
        tap("foryou-item-0")
        assertInReader()
    }

    @Test
    fun itOpensInTheReader_fromTheLibrary() {
        open()
        compose.awaitText("A story of a website")
        tap("news-item-0-save")
        tap("nav-library")
        val row = hasText("A story of a website", substring = true) and hasClickAction()
        // News, fading out, has the same headline: waits until only the Library's row is left.
        compose.awaitCondition {
            compose.onAllNodesWithTag("news-item-0").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(row).fetchSemanticsNodes().size == 1
        }
        compose.onNode(row).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        assertInReader()
    }

    @Test
    fun itOpensByItsIdAlone_asAfterProcessDeath() {
        open(Routes.story(storyId))
        assertInReader()
    }
}

private class SiteReaderPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteReaderPhoneTest : SiteReaderShell()

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_PORTRAIT)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteReaderTallTest : SiteReaderShell()

@RunWith(AndroidJUnit4::class)
@Config(sdk = [UiTestDevice.SDK], qualifiers = UiTestDevice.TABLET_LANDSCAPE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteReaderExpandedTest : SiteReaderShell()
