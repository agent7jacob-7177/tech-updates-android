package com.code7.techupdates.data

import android.database.sqlite.SQLiteFullException
import com.code7.techupdates.data.local.ArticleDao
import com.code7.techupdates.data.local.ArticleEntity
import com.code7.techupdates.data.local.inMemoryDb
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArticleCacheTest {
    private val db = inMemoryDb()
    private var now = 1_000_000L

    @After fun tearDown() = db.close()

    private fun cache(
        maxEntries: Int = ArticleCachePolicy.MAX_ENTRIES,
        maxBytes: Long = ArticleCachePolicy.MAX_BYTES,
    ) = ArticleCache(db.articleDao(), { now }, maxAgeMillis = 1_000, maxEntries = maxEntries, maxBytes = maxBytes)

    @Test
    fun policy_isSevenDays300ArticlesAnd20Mb() {
        assertEquals(604_800_000L, ArticleCachePolicy.MAX_AGE_MILLIS)
        assertEquals(300, ArticleCachePolicy.MAX_ENTRIES)
        assertEquals(20_971_520L, ArticleCachePolicy.MAX_BYTES)
    }

    @Test
    fun hit_afterPut_andMissForOtherUrl() =
        runTest {
            val cache = cache()
            cache.put("a", "Hello")
            assertEquals("Hello", cache.get("a"))
            assertTrue(cache.contains("a"))
            assertNull(cache.get("b"))
            assertFalse(cache.contains("b"))
        }

    @Test
    fun put_replacesAndStoresUtf8Size() =
        runTest {
            val cache = cache()
            cache.put("a", "old")
            cache.put("a", "é")
            assertEquals("é", cache.get("a"))
            assertEquals(listOf(2), db.articleDao().sizesNewestFirst().map { it.sizeBytes })
        }

    @Test
    fun expiry_staleEntryIsAMiss_andCleanupDeletesIt() =
        runTest {
            val cache = cache()
            cache.put("a", "Hello")
            now += 999
            assertEquals("Hello", cache.get("a"))
            now += 1
            assertNull(cache.get("a"))
            assertFalse(cache.contains("a"))
            assertEquals(1, db.articleDao().count())
            cache.cleanup()
            assertEquals(0, db.articleDao().count())
        }

    @Test
    fun eviction_byCount_dropsOldestFirst() =
        runTest {
            val cache = cache(maxEntries = 2)
            listOf("a", "b", "c").forEach {
                cache.put(it, it)
                now++
            }
            assertNull(cache.get("a"))
            assertEquals("b", cache.get("b"))
            assertEquals("c", cache.get("c"))
        }

    @Test
    fun eviction_bySize_dropsOldestFirst() =
        runTest {
            val cache = cache(maxBytes = 10)
            cache.put("a", "12345")
            now++
            cache.put("b", "12345")
            now++
            assertEquals(2, db.articleDao().count())
            cache.put("c", "123")
            assertNull(cache.get("a"))
            assertEquals(listOf("c", "b"), db.articleDao().sizesNewestFirst().map { it.url })
        }

    @Test
    fun put_runsExpiryCleanup() =
        runTest {
            val cache = cache()
            cache.put("a", "old")
            now += 5_000
            cache.put("b", "new")
            assertEquals(listOf("b"), db.articleDao().sizesNewestFirst().map { it.url })
        }

    @Test
    fun clear_removesEverything() =
        runTest {
            val cache = cache()
            cache.put("a", "x")
            cache.clear()
            assertNull(cache.get("a"))
        }

    @Test
    fun databaseErrors_areMisses() =
        runTest {
            val cache = ArticleCache(FullDiskDao(db.articleDao()), { now })
            cache.put("a", "x")
            cache.cleanup()
            cache.clear()
            assertNull(cache.get("a"))
            assertFalse(cache.contains("a"))
        }
}

/** A DAO whose every call fails like a full disk. */
class FullDiskDao(
    dao: ArticleDao,
) : ArticleDao by dao {
    override suspend fun fresh(
        url: String,
        minFetchedAt: Long,
    ): ArticleEntity = throw SQLiteFullException()

    override suspend fun hasFresh(
        url: String,
        minFetchedAt: Long,
    ): Boolean = throw SQLiteFullException()

    override suspend fun upsert(entity: ArticleEntity) = throw SQLiteFullException()

    override suspend fun deleteFetchedBefore(cutoff: Long) = throw SQLiteFullException()

    override suspend fun clear() = throw SQLiteFullException()
}
