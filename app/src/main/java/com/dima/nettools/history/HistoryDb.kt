package com.dima.nettools.history

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HistoryEntity::class, FavoriteEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class HistoryDb : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun favoritesDao(): FavoritesDao

    companion object {
        const val NAME = "nettools.db"

        /** v3: history rows remember their inputs so they can be run again. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE history ADD COLUMN paramsJson TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
