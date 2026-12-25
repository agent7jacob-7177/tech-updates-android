package com.code7.techupdates.data.local

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SourceDaosTest {
    private val db = inMemoryDb()
    private val sources = db.sourceDao()
    private val items = db.feedItemDao()
    private val hidden = db.hiddenSiteDao()

    @After fun tearDown() = db.close()

    private fun source(
        id: String,
        addedAt: Long,
    ) = SourceEntity(id, id, "https://example.com", "https://example.com/feed", "CUSTOM", true, addedAt)

    private fun item(
        sourceId: String,
        key: String,
        publishedAt: Long,
    ) = FeedItemEntity("f:$sourceId:$key", sourceId, key, "https://example.com/$key", "", publishedAt)

    @Test
    fun sourcesAreListedOldestFirstAndUpdatedInPlace() =
        runTest {
            sources.upsert(source("b", 2))
            sources.upsert(source("a", 1))
            val fetched =
                source("b", 2).copy(
                    enabled = false,
                    etag = "\"1\"",
                    lastModified = "Fri, 25 Dec 2026 00:00:00 GMT",
                    lastAttemptAt = 5,
                    lastSuccessAt = 4,
                    retryAfterUntil = 9,
                )
            sources.upsert(fetched)

            assertEquals(listOf(source("a", 1), fetched), sources.observeAll().first())
            sources.delete("b")
            assertNull(sources.get("b"))
            assertEquals(source("a", 1), sources.get("a"))
        }

    @Test
    fun replaceForSourceLeavesOtherSourcesAlone() =
        runTest {
            items.replaceForSource("a", listOf(item("a", "old", 1)))
            items.replaceForSource("b", listOf(item("b", "kept", 2)))
            items.replaceForSource("a", listOf(item("a", "new", 3)))

            assertEquals(listOf(item("a", "new", 3), item("b", "kept", 2)), items.observeAll().first())
            assertNull(items.get("f:a:old"))
            items.deleteForSource("a")
            assertEquals(listOf(item("b", "kept", 2)), items.observeAll().first())
        }

    @Test
    fun replaceForSourceRefusesAnotherSourcesItemsAndKeepsTheStored() =
        runTest {
            items.replaceForSource("a", listOf(item("a", "kept", 1)))

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { items.replaceForSource("a", listOf(item("b", "x", 2))) }
            }
            assertEquals(listOf(item("a", "kept", 1)), items.observeAll().first())
        }

    @Test
    fun hiddenSitesAreListedNewestFirst() =
        runTest {
            hidden.upsert(HiddenSiteEntity("old.example", 1))
            hidden.upsert(HiddenSiteEntity("new.example", 2))

            assertEquals(listOf("new.example", "old.example"), hidden.observeAll().first().map { it.domain })
            hidden.delete("new.example")
            assertEquals(listOf(HiddenSiteEntity("old.example", 1)), hidden.observeAll().first())
        }
}
