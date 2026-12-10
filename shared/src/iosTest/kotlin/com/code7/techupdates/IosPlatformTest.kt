package com.code7.techupdates

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.code7.techupdates.data.FilePageSnapshots
import com.code7.techupdates.data.Page
import com.code7.techupdates.data.local.FeedSettings
import com.code7.techupdates.data.local.LaterEntity
import com.code7.techupdates.data.local.SettingsStore
import com.code7.techupdates.data.local.createAppDatabase
import com.code7.techupdates.data.local.inTransaction
import com.code7.techupdates.data.local.toSnapshot
import com.code7.techupdates.domain.FeedQuery
import com.code7.techupdates.domain.FeedType
import com.code7.techupdates.domain.Story
import com.code7.techupdates.ui.reader.htmlToAnnotatedString
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The iOS actuals behind the shared data layer and UI, on the simulator. */
class IosPlatformTest {
    private val dir = NSTemporaryDirectory() + NSUUID().UUIDString
    private val story = Story("1", "Title", "https://example.com/a", "pg", 42, 7, 1_795_000_000L, null)

    @Test
    fun database_onTheBundledDriver_storesAndReadsInATransaction() =
        runBlocking {
            val db = createAppDatabase("$dir-tech-updates.db")
            db.inTransaction { db.laterDao().upsertLater(LaterEntity("1", story.toSnapshot(), savedAt = 5)) }
            assertEquals(listOf("1"), db.laterDao().laterIds().first())
            assertTrue(db.laterDao().isLater("1"))
            db.close()
        }

    @Test
    fun settings_dataStore_persistsTheFeed() =
        runBlocking {
            val settings: FeedSettings =
                SettingsStore(
                    PreferenceDataStoreFactory.createWithPath(
                        produceFile = { "$dir-settings.preferences_pb".toPath() },
                    ),
                )
            settings.setSelectedFeed("new")
            assertEquals("new", settings.selectedFeed.first())
        }

    @Test
    fun pageSnapshots_roundTripOnTheFileSystem() =
        runBlocking {
            val snapshots = FilePageSnapshots(Path("$dir-feed_pages"))
            val page = Page(listOf(story), page = 0, nbPages = 2, fetchedAtEpochSec = 1_795_000_100L)
            snapshots.save(FeedQuery(FeedType.TOP), page)
            assertEquals(page, snapshots.load(FeedQuery(FeedType.TOP)))
        }

    @Test
    fun html_becomesStyledText() {
        val text = htmlToAnnotatedString("a <i>b</i> <a href=\"https://x.org/\">c</a> <tt>d</tt> &amp;")
        assertEquals("a b c d &", text.text)
        assertEquals(
            FontStyle.Italic,
            text.spanStyles
                .single { it.item.fontStyle != null }
                .item.fontStyle,
        )
        assertEquals(
            FontFamily.Monospace,
            text.spanStyles
                .single { it.item.fontFamily != null }
                .item.fontFamily,
        )
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals("https://x.org/", (link.item as LinkAnnotation.Url).url)
        assertEquals("c", text.text.substring(link.start, link.end))
    }
}
