package com.code7.techupdates.data.local

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor

@Database(
    entities = [
        LaterEntity::class,
        ReadEntity::class,
        LearnerEventEntity::class,
        ImpressionEntity::class,
        ArticleEntity::class,
    ],
    version = 2,
    exportSchema = true,
    // 1 -> 2: adds the article_cache table (#331).
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun laterDao(): LaterDao

    abstract fun readDao(): ReadDao

    abstract fun learnerDao(): LearnerDao

    abstract fun impressionDao(): ImpressionDao

    abstract fun articleDao(): ArticleDao

    companion object {
        /** File name of the database on every platform (Android: the app's `databases/` directory). */
        const val NAME = "tech-updates.db"
    }
}

/** Room generates the actual implementations (needed by non-Android targets). */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Runs [block] in one database transaction (room-ktx `withTransaction` on Android). */
expect suspend fun <R> AppDatabase.inTransaction(block: suspend () -> R): R
