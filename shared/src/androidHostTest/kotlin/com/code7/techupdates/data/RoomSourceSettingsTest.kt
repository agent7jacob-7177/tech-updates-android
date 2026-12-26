package com.code7.techupdates.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.FeedItemEntity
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
    private val custom =
        Source("c-1", "Mine", "https://example.com", "https://example.com/feed", SourceKind.CUSTOM, true)

    @After fun tearDown() = database.close()

    private suspend fun followed() = settings.followed.first().map { it.id }

    private suspend fun suggested() = settings.suggested.first().map { it.id }

    private suspend fun source(id: String) = settings.sources.first().single { it.id == id }

    @Test
    fun freshInstall_followsHackerNewsOnAndSuggestsTheStarters() =
        runTest {
            assertEquals(listOf("hn"), followed())
            assertEquals(starters, suggested())
            assertEquals(true, source("hn").enabled)
        }

    @Test
    fun hackerNewsSwitchedOff_staysOffAndFollowed() =
        runTest {
            settings.setEnabled("hn", false)

            assertEquals(false, source("hn").enabled)
            assertEquals(listOf("hn"), followed())
        }

    @Test
    fun starterSwitchedOnAndOff_staysFollowed() =
        runTest {
            settings.setEnabled("lwn", true)
            assertEquals(listOf("hn", "lwn"), followed())

            settings.setEnabled("lwn", false)

            assertEquals(listOf("hn", "lwn"), followed())
            assertEquals(false, source("lwn").enabled)
        }

    @Test
    fun switchingASuggestedStarterOff_doesNotFollowIt() =
        runTest {
            settings.setEnabled("lwn", false)

            assertEquals(listOf("hn"), followed())
        }

    @Test
    fun remove_worksForEverySource_andDropsItsStories() =
        runTest {
            settings.add(custom)
            settings.setEnabled("lwn", true)
            val all = listOf("hn", "lwn", "c-1")
            all.forEach {
                database.feedItemDao().replaceForSource(it, listOf(FeedItemEntity("f:$it:1", it, "T", "u", "", 1)))
            }

            all.forEach { settings.remove(it) }

            assertEquals(emptyList<String>(), followed())
            assertEquals(listOf("hn") + starters, suggested())
            assertEquals(emptyList<Source>(), settings.sources.first().filter { it.enabled })
            assertEquals(emptyList<FeedItemEntity>(), database.feedItemDao().observeAll().first())
            assertNull(database.sourceDao().get("c-1"))
        }

    @Test
    fun removingASuggestedStarter_changesNothingToSee() =
        runTest {
            settings.remove("nasa")

            assertEquals(listOf("hn"), followed())
            assertEquals(starters, suggested())
        }

    @Test
    fun restore_followsABundledSourceAgain_switchedOn() =
        runTest {
            settings.remove("hn")

            settings.restore("hn")
            settings.restore("eff")

            assertEquals(listOf("hn", "eff"), followed())
            assertEquals(listOf(true, true), settings.followed.first().map { it.enabled })
        }

    @Test
    fun restore_leavesAPausedSourceAndUnknownIdsAlone() =
        runTest {
            settings.setEnabled("hn", false)

            settings.restore("hn")
            settings.restore("c-gone")

            assertEquals(false, source("hn").enabled)
            assertEquals(listOf("hn"), followed())
        }

    @Test
    fun setReadsInApp_isStored_andDoesNotFollowASuggestedSource() =
        runTest {
            settings.add(custom)

            settings.setReadsInApp("c-1", false)
            settings.setReadsInApp("nasa", true)

            assertEquals(false, source("c-1").readsInApp)
            assertEquals(true, source("nasa").readsInApp)
            assertEquals(listOf("hn", "c-1"), followed())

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
