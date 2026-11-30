package com.librosleidos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Room database for the app (design: Migration / Rollout). Schema v2 moves
 * the primary key from an auto-generated Long to a client-generated String.
 * No data is migrated (no users, data loss accepted): the database is built
 * with `fallbackToDestructiveMigration` in `AppContainer`. Room is removed
 * entirely in a later slice.
 */
@Database(entities = [BookEntity::class], version = 2, exportSchema = true)
abstract class BooksDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
}
