package com.code7.techupdates.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.code7.techupdates.data.Impression
import com.code7.techupdates.data.LearnerEvent
import com.code7.techupdates.data.LibraryRepository
import com.code7.techupdates.data.ReadHow
import com.code7.techupdates.data.ReadStory
import com.code7.techupdates.data.RoomLearnerStore
import com.code7.techupdates.data.RoomSourceSettings
import com.code7.techupdates.data.SavedStory
import com.code7.techupdates.data.SignalKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.feedStoryId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Migrations between the exported schemas in `shared/schemas`. Room's `MigrationTestHelper` reads the
 * schemas from APK assets, which Robolectric does not see, so the old version is created here from its
 * exported JSON. Opening it with the current [AppDatabase] runs the migration, and Room then checks
 * the migrated tables against the entities (it throws on any difference).
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After fun tearDown() {
        context.deleteDatabase(DB)
    }

    @Test
    fun migrateFrom1_keepsLibraryAndAddsArticleCache() =
        runTest {
            createFromSchema(version = 1).use { db ->
                db.execSQL(
                    "INSERT INTO read_later (story_id, saved_at, title, url, author, points, num_comments, " +
                        "created_at, story_text) " +
                        "VALUES ('1', 10, 'Story 1', 'https://example.com/1', 'pg', 42, 7, 0, NULL)",
                )
            }

            val app = openCurrent()
            try {
                val saved = app.laterDao().later("1")
                assertEquals("Story 1", saved?.story?.title)
                app.articleDao().upsert(ArticleEntity("https://example.com/1", "Hello", 5, 5))
                assertEquals("Hello", app.articleDao().fresh("https://example.com/1", 0)?.markdown)
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate2To3_keepsDataAndAddsHiddenCommentsAndBlockedAuthors() =
        runTest {
            createFromSchema(version = 2).use { db ->
                db.execSQL(
                    "INSERT INTO read_later (story_id, saved_at, title, url, author, points, num_comments, " +
                        "created_at, story_text) " +
                        "VALUES ('1', 10, 'Story 1', 'https://example.com/1', 'pg', 42, 7, 0, NULL)",
                )
                db.execSQL("INSERT INTO article_cache (url, markdown, fetched_at, size_bytes) VALUES ('u', 'md', 1, 2)")
            }

            val app = openCurrent()
            try {
                assertEquals(
                    "Story 1",
                    app
                        .laterDao()
                        .later("1")
                        ?.story
                        ?.title,
                )
                assertEquals("md", app.articleDao().fresh("u", 0)?.markdown)
                assertEquals(emptyList<Long>(), app.moderationDao().hiddenIds().first())
                assertEquals(emptyList<String>(), app.moderationDao().blockedAuthors().first())
                app.moderationDao().hide(HiddenCommentEntity(42, 1))
                app.moderationDao().block(BlockedAuthorEntity("pg", 2))
                assertEquals(listOf(42L), app.moderationDao().hiddenIds().first())
                assertEquals(listOf("pg"), app.moderationDao().blockedAuthors().first())
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate1To7_runsAllMigrations() =
        runTest {
            createFromSchema(version = 1).close()
            val app = openCurrent()
            try {
                app.moderationDao().block(BlockedAuthorEntity("pg", 2))
                assertEquals(listOf("pg"), app.moderationDao().blockedAuthors().first())
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate6To7_keepsArticlesAsNotYetChecked() =
        runTest {
            createFromSchema(version = 6).use { db ->
                db.execSQL("INSERT INTO article_cache (url, markdown, fetched_at, size_bytes) VALUES ('u', 'md', 1, 2)")
            }

            val app = openCurrent()
            try {
                val row = app.articleDao().fresh("u", 0)
                assertEquals("md", row?.markdown)
                assertEquals(false, row?.menusChecked)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate3To4_keepsDataAndAddsArticleImages() =
        runTest {
            createFromSchema(version = 3).use { db ->
                db.execSQL("INSERT INTO article_cache (url, markdown, fetched_at, size_bytes) VALUES ('u', 'md', 1, 2)")
                db.execSQL("INSERT INTO blocked_authors (author, blocked_at) VALUES ('pg', 2)")
            }

            val app = openCurrent()
            try {
                assertEquals("md", app.articleDao().fresh("u", 0)?.markdown)
                assertEquals(listOf("pg"), app.moderationDao().blockedAuthors().first())
                assertNull(app.articleImageDao().get("https://example.com/a"))
                app.articleImageDao().upsert(
                    ArticleImageEntity("https://example.com/a", "https://cdn.example.com/a.png", 5),
                )
                app.articleImageDao().upsert(ArticleImageEntity("https://example.com/b", null, 6))
                assertEquals(
                    "https://cdn.example.com/a.png",
                    app.articleImageDao().get("https://example.com/a")?.imageUrl,
                )
                assertNull(app.articleImageDao().get("https://example.com/b")?.imageUrl)
                assertEquals(2, app.articleImageDao().count())
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate4To7_keepsReadLaterHistoryAndLearning() =
        runTest {
            createFromSchema(version = 4).use { db -> db.fillVersion4() }

            val app = openCurrent()
            try {
                val learner = RoomLearnerStore(app)
                val library = LibraryRepository(app, learner)

                // Read through the repositories the app uses; every old row is a Hacker News story.
                assertEquals(listOf(SavedStory(story("1", storyText = "Text 1"), 10)), library.later().first())
                assertEquals(listOf(ReadStory(story("2"), 20, ReadHow.AUTO)), library.read().first())
                assertEquals(
                    listOf(
                        LearnerEvent(SignalKind.SAVE, story("1", storyText = "Text 1"), 10),
                        LearnerEvent(SignalKind.READ, story("2"), 20),
                    ),
                    learner.events().first(),
                )
                assertEquals(listOf(Impression(story("3"), 4, 30)), learner.impressions().first())

                assertEquals("md", app.articleDao().fresh("u", 0)?.markdown)
                assertEquals("https://cdn.example.com/a.png", app.articleImageDao().get("p")?.imageUrl)
                assertEquals(listOf(42L), app.moderationDao().hiddenIds().first())
                assertEquals(listOf("pg"), app.moderationDao().blockedAuthors().first())

                assertEquals(emptyList<SourceEntity>(), app.sourceDao().observeAll().first())
                assertEquals(emptyList<FeedItemEntity>(), app.feedItemDao().observeAll().first())
                assertEquals(emptyList<HiddenSiteEntity>(), app.hiddenSiteDao().observeAll().first())
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate4To7_storesFeedStoriesWithTheirSource() =
        runTest {
            createFromSchema(version = 4).use { db -> db.fillVersion4() }

            val app = openCurrent()
            try {
                val feedStory = story(feedStoryId("lwn", "guid-1")).copy(sourceId = "lwn")
                LibraryRepository(app, RoomLearnerStore(app), FakeClock()).toggleLater(feedStory)

                val saved = app.laterDao().later(feedStory.id)
                assertEquals(feedStory, saved?.story?.toStory(feedStory.id))
                assertEquals(
                    "hn",
                    app
                        .laterDao()
                        .later("1")
                        ?.story
                        ?.sourceId,
                )
            } finally {
                app.close()
            }
        }

    @Test
    fun migrate5To7_keepsSourcesAndTheUsersChoices() =
        runTest {
            createFromSchema(version = 5).use { db ->
                val columns = "id, name, site_url, feed_url, kind, enabled, added_at, etag"
                db.execSQL(
                    "INSERT INTO sources ($columns) VALUES " +
                        "('hn', 'Hacker News', 'https://news.ycombinator.com', '', 'HN', 0, 1, NULL), " +
                        "('lwn', 'LWN', 'https://lwn.net', 'https://lwn.net/headlines/rss', 'STARTER', 1, 2, 'v1'), " +
                        "('nasa', 'NASA', 'https://www.nasa.gov', 'https://www.nasa.gov/feed/', " +
                        "'STARTER', 0, 3, NULL), " +
                        "('c-1', 'Mine', 'https://example.com', 'https://example.com/feed', 'CUSTOM', 1, 4, NULL)",
                )
                db.execSQL(
                    "INSERT INTO feed_items (story_id, source_id, title, url, author, published_at) " +
                        "VALUES ('f:lwn:1', 'lwn', 'Story', 'https://lwn.net/1', '', 5)",
                )
                db.execSQL("INSERT INTO hidden_sites (domain, hidden_at) VALUES ('example.org', 6)")
            }

            val app = openCurrent()
            try {
                val rows = app.sourceDao().all()
                assertEquals(listOf("hn", "lwn", "nasa", "c-1"), rows.map { it.id })
                assertEquals(listOf(false, false, false, false), rows.map { it.removed })
                assertEquals(listOf(null, null, null, null), rows.map { it.readsInApp })
                assertEquals("v1", rows[1].etag)
                assertEquals("Story", app.feedItemDao().get("f:lwn:1")?.title)
                assertEquals(
                    listOf("example.org"),
                    app
                        .hiddenSiteDao()
                        .observeAll()
                        .first()
                        .map { it.domain },
                )

                // What the app makes of them: the stored choices hold, the other starters are only suggested.
                val settings = RoomSourceSettings(app) { 100 }
                val followed = settings.followed.first()
                // The maker's blogs arrive once, switched on.
                assertEquals(
                    listOf("hn") + StarterSources.makers.map { it.id } + listOf("lwn", "nasa", "c-1"),
                    followed.map { it.id },
                )
                assertEquals(listOf(false, true, true, true, false, true), followed.map { it.enabled })
                assertEquals(
                    listOf("verge", "lobsters", "eff", "conversation"),
                    settings.suggested.first().map { it.id },
                )
                assertEquals(7, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

    /** One or more rows in every version 4 table. Story 1 is saved, 2 is read, 3 was only seen. */
    private fun SQLiteDatabase.fillVersion4() {
        val columns = "title, url, author, points, num_comments, created_at, story_text"

        fun values(
            id: String,
            text: String = "NULL",
        ) = "'Story $id', 'https://example.com/$id', 'pg', 42, 7, 1795000000, $text"

        execSQL("INSERT INTO read_later (story_id, saved_at, $columns) VALUES ('1', 10, ${values("1", "'Text 1'")})")
        execSQL("INSERT INTO read_history (story_id, read_at, how, $columns) VALUES ('2', 20, 'auto', ${values("2")})")
        execSQL(
            "INSERT INTO learner_events (kind, story_id, at, $columns) " +
                "VALUES ('save', '1', 10, ${values("1", "'Text 1'")}), ('read', '2', 20, ${values("2")})",
        )
        execSQL("INSERT INTO impressions (story_id, count, at, $columns) VALUES ('3', 4, 30, ${values("3")})")
        execSQL("INSERT INTO article_cache (url, markdown, fetched_at, size_bytes) VALUES ('u', 'md', 1, 2)")
        execSQL(
            "INSERT INTO article_images (page_url, image_url, checked_at) " +
                "VALUES ('p', 'https://cdn.example.com/a.png', 5)",
        )
        execSQL("INSERT INTO hidden_comments (comment_id, hidden_at) VALUES (42, 1)")
        execSQL("INSERT INTO blocked_authors (author, blocked_at) VALUES ('pg', 2)")
    }

    private fun openCurrent(): AppDatabase =
        Room
            .databaseBuilder(context, AppDatabase::class.java, DB)
            .allowMainThreadQueries()
            .build()

    /** A database file exactly as Room created it at [version], from `shared/schemas/.../<version>.json`. */
    private fun createFromSchema(version: Int): SQLiteDatabase {
        val schema = Json.parseToJsonElement(File(SCHEMAS, "$version.json").readText()).jsonObject
        val database = schema.getValue("database").jsonObject
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DB).apply { parentFile?.mkdirs() }, null)
        database.getValue("entities").jsonArray.forEach { element ->
            val entity = element.jsonObject
            val table = entity.string("tableName")
            db.execSQL(entity.string("createSql").replace(TABLE_NAME, table))
            val indices = entity["indices"]?.jsonArray.orEmpty()
            indices.forEach { db.execSQL(it.jsonObject.string("createSql").replace(TABLE_NAME, table)) }
        }
        database.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.version = version
        return db
    }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content

    private companion object {
        const val DB = "migration-test.db"
        const val TABLE_NAME = "\${TABLE_NAME}"

        /** Gradle runs unit tests in the module directory. */
        val SCHEMAS = File("schemas/com.code7.techupdates.data.local.AppDatabase")
    }
}
