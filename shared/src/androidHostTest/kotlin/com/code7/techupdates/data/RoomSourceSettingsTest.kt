package com.code7.techupdates.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.FeedItemEntity
import com.code7.techupdates.data.local.SourceEntity
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomSourceSettingsTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val settings = RoomSourceSettings(database) { 100 }
    private val starters = StarterSources.all.map { it.id }
    private val makers = StarterSources.makers.map { it.id }
    private val custom =
        Source("c-1", "Mine", "https://example.com", "https://example.com/feed", SourceKind.CUSTOM, true)

    @After fun tearDown() = database.close()

    private suspend fun followed() = settings.followed.first().map { it.id }

    private suspend fun suggested() = settings.suggested.first().map { it.id }

    private suspend fun source(id: String) = settings.sources.first().single { it.id == id }

    @Test
    fun freshInstall_followsHackerNewsOnAndSuggestsTheStarters() =
        runTest {
            assertEquals(listOf("hn") + makers, followed())
            assertEquals(starters, suggested())
            assertEquals(true, source("hn").enabled)
        }

    @Test
    fun freshInstall_followsTheMakersBlogsSwitchedOn() =
        runTest {
            val followed = settings.followed.first()

            assertEquals(listOf("hn", "jacobbennyjohn", "agent7"), followed.map { it.id })
            assertEquals(listOf(true, true, true), followed.map { it.enabled })
            assertEquals("https://jacobbennyjohn.com/blog/feed.xml", followed[1].feedUrl)
            assertEquals("https://agent7jacob.com/blog/feed.xml", followed[2].feedUrl)
        }

    @Test
    fun removedMakersBlog_staysRemoved_afterARestart_andCanBeRestored() =
        runTest {
            settings.remove("agent7")

            // What an update starts with: the same database, a new object.
            val updated = RoomSourceSettings(database) { 200 }
            assertEquals(listOf("hn", "jacobbennyjohn"), updated.followed.first().map { it.id })
            assertEquals(
                "agent7",
                updated.suggested
                    .first()
                    .first()
                    .id,
            )

            updated.restore("agent7")
            assertEquals(listOf("hn") + makers, followed())
            assertEquals(true, source("agent7").enabled)
        }

    @Test
    fun aBlogTheUserAddedThemselves_isNotListedTwice_andRemovingItRemovesTheBundledOneToo() =
        runTest {
            val mine = custom.copy(feedUrl = "https://www.agent7jacob.com/blog/feed.xml")
            database.sourceDao().upsert(
                SourceEntity("c-1", "Mine", mine.siteUrl, mine.feedUrl, "CUSTOM", enabled = false, addedAt = 1),
            )
            assertEquals(listOf("hn", "jacobbennyjohn", "c-1"), followed())
            assertEquals(false, source("c-1").enabled)

            settings.remove("c-1")

            assertEquals(listOf("hn", "jacobbennyjohn"), followed())
            assertEquals("agent7", suggested().first())
        }

    @Test
    fun hackerNewsSwitchedOff_staysOffAndFollowed() =
        runTest {
            settings.setEnabled("hn", false)

            assertEquals(false, source("hn").enabled)
            assertEquals(listOf("hn") + makers, followed())
        }

    @Test
    fun starterSwitchedOnAndOff_staysFollowed() =
        runTest {
            settings.setEnabled("lwn", true)
            assertEquals(listOf("hn") + makers + "lwn", followed())

            settings.setEnabled("lwn", false)

            assertEquals(listOf("hn") + makers + "lwn", followed())
            assertEquals(false, source("lwn").enabled)
        }

    @Test
    fun switchingASuggestedStarterOff_doesNotFollowIt() =
        runTest {
            settings.setEnabled("lwn", false)

            assertEquals(listOf("hn") + makers, followed())
        }

    @Test
    fun remove_worksForEverySource_andDropsItsStories() =
        runTest {
            settings.add(custom)
            settings.setEnabled("lwn", true)
            val all = listOf("hn", "lwn", "c-1") + makers
            all.forEach {
                database.feedItemDao().replaceForSource(it, listOf(FeedItemEntity("f:$it:1", it, "T", "u", "", 1)))
            }

            all.forEach { settings.remove(it) }

            assertEquals(emptyList<String>(), followed())
            assertEquals(listOf("hn") + makers + starters, suggested())
            assertEquals(emptyList<Source>(), settings.sources.first().filter { it.enabled })
            assertEquals(emptyList<FeedItemEntity>(), database.feedItemDao().observeAll().first())
            assertNull(database.sourceDao().get("c-1"))
        }

    @Test
    fun removingASuggestedStarter_changesNothingToSee() =
        runTest {
            settings.remove("nasa")

            assertEquals(listOf("hn") + makers, followed())
            assertEquals(starters, suggested())
        }

    @Test
    fun restore_followsABundledSourceAgain_switchedOn() =
        runTest {
            settings.remove("hn")

            settings.restore("hn")
            settings.restore("eff")

            assertEquals(listOf("hn", "eff"), followed() - makers.toSet())
            assertEquals(List(4) { true }, settings.followed.first().map { it.enabled })
        }

    @Test
    fun restore_leavesAPausedSourceAndUnknownIdsAlone() =
        runTest {
            settings.setEnabled("hn", false)

            settings.restore("hn")
            settings.restore("c-gone")

            assertEquals(false, source("hn").enabled)
            assertEquals(listOf("hn") + makers, followed())
        }

    @Test
    fun setReadsInApp_isStored_andDoesNotFollowASuggestedSource() =
        runTest {
            settings.add(custom)

            settings.setReadsInApp("c-1", false)
            settings.setReadsInApp("nasa", true)

            assertEquals(false, source("c-1").readsInApp)
            assertEquals(true, source("nasa").readsInApp)
            assertEquals(listOf("hn") + makers + "c-1", followed())

            settings.setReadsInApp("c-1", null)
            assertNull(source("c-1").readsInApp)
        }

    @Test
    fun add_keepsTheCheckResult() =
        runTest {
            settings.add(custom.copy(readsInApp = false))

            assertEquals(false, source("c-1").readsInApp)
        }
}
