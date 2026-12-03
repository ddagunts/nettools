package com.dima.nettools.history

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Existing installs have a v2 database (created with exportSchema = false); it must upgrade without data loss. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    @Test fun `v2 database upgrades to v3 keeping history and favorites`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration-test.db").apply { parentFile?.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tool` TEXT NOT NULL, `target` TEXT NOT NULL, `summary` TEXT NOT NULL, `output` TEXT NOT NULL, `startedAt` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `favorites` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tool` TEXT NOT NULL, `label` TEXT NOT NULL, `paramsJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            db.execSQL("INSERT INTO history (tool, target, summary, output, startedAt) VALUES ('Ping', '8.8.8.8', 'ping 8.8.8.8', 'out', 1)")
            db.execSQL("INSERT INTO favorites (tool, label, paramsJson, createdAt) VALUES ('DNS', 'MX example', '{}', 2)")
            db.version = 2
        }

        val room = Room.databaseBuilder(context, HistoryDb::class.java, file.absolutePath)
            .addMigrations(HistoryDb.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val history = room.historyDao().observeList(10).first()
            assertEquals(1, history.size)
            assertEquals("", room.historyDao().get(history[0].id)!!.paramsJson)
            assertEquals("MX example", room.favoritesDao().observeAll().first().single().label)
        } finally {
            room.close()
        }
    }
}
