package com.code7.techupdates.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction

/** The app's database, on Android's own SQLite (as before the move to `:shared`). */
fun createAppDatabase(context: Context): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

actual suspend fun <R> AppDatabase.inTransaction(block: suspend () -> R): R = withTransaction { block() }
