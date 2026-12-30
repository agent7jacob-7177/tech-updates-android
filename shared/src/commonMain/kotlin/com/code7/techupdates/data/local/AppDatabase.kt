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
        HiddenCommentEntity::class,
        BlockedAuthorEntity::class,
        ArticleImageEntity::class,
        SourceEntity::class,
        FeedItemEntity::class,
        HiddenSiteEntity::class,
    ],
    version = 7,
    exportSchema = true,
    // 1 -> 2: adds the article_cache table (#331).
    // 2 -> 3: adds hidden_comments and blocked_authors (task 1116).
    // 3 -> 4: adds article_images (task 2106).
    // 4 -> 5: adds sources, feed_items, hidden_sites and source_id on the story snapshots (task 2485).
    // 5 -> 6: adds sources.removed and sources.reads_in_app (task 2614).
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
    ],
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun laterDao(): LaterDao

    abstract fun readDao(): ReadDao

    abstract fun learnerDao(): LearnerDao

    abstract fun impressionDao(): ImpressionDao

    abstract fun articleDao(): ArticleDao

    abstract fun moderationDao(): ModerationDao

    abstract fun articleImageDao(): ArticleImageDao

    abstract fun sourceDao(): SourceDao

    abstract fun feedItemDao(): FeedItemDao

    abstract fun hiddenSiteDao(): HiddenSiteDao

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
