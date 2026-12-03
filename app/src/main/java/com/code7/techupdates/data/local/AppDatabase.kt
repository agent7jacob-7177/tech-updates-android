package com.code7.techupdates.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
abstract class AppDatabase : RoomDatabase() {
    abstract fun laterDao(): LaterDao

    abstract fun readDao(): ReadDao

    abstract fun learnerDao(): LearnerDao

    abstract fun impressionDao(): ImpressionDao

    abstract fun articleDao(): ArticleDao

    companion object {
        const val NAME = "tech-updates.db"

        fun create(context: Context): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()
    }
}
