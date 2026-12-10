package com.code7.techupdates.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun migrate1To2_keepsLibraryAndAddsArticleCache() =
        runTest {
            createFromSchema(version = 1).use { db ->
                db.execSQL(
                    "INSERT INTO read_later (story_id, saved_at, title, url, author, points, num_comments, " +
                        "created_at, story_text) " +
                        "VALUES ('1', 10, 'Story 1', 'https://example.com/1', 'pg', 42, 7, 0, NULL)",
                )
            }

            val app =
                Room
                    .databaseBuilder(context, AppDatabase::class.java, DB)
                    .allowMainThreadQueries()
                    .build()
            try {
                val saved = app.laterDao().later("1")
                assertEquals("Story 1", saved?.story?.title)
                app.articleDao().upsert(ArticleEntity("https://example.com/1", "Hello", 5, 5))
                assertEquals("Hello", app.articleDao().fresh("https://example.com/1", 0)?.markdown)
                assertEquals(2, app.openHelper.readableDatabase.version)
            } finally {
                app.close()
            }
        }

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
