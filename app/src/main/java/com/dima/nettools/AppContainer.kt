package com.dima.nettools

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Room
import com.dima.nettools.history.FavoritesRepository
import com.dima.nettools.history.HistoryDb
import com.dima.nettools.history.HistoryRepository
import com.dima.nettools.settings.SettingsStore
import com.dima.nettools.settings.settingsDataStore

/**
 * Tiny manual DI container. Hilt is heavier than this app needs.
 * Initialized once from [NetToolsApp.onCreate]; tests call [install] instead.
 */
object AppContainer {
    lateinit var appContext: Context
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var favoritesRepository: FavoritesRepository
        private set
    lateinit var settings: SettingsStore
        private set

    fun init(context: Context) {
        val app = context.applicationContext
        val db = Room.databaseBuilder(app, HistoryDb::class.java, HistoryDb.NAME)
            .addMigrations(HistoryDb.MIGRATION_2_3)
            .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
            .build()
        install(
            context = app,
            history = HistoryRepository(db.historyDao()),
            favorites = FavoritesRepository(db.favoritesDao()),
            settings = SettingsStore(app.settingsDataStore),
        )
    }

    @VisibleForTesting
    fun install(
        context: Context,
        history: HistoryRepository,
        favorites: FavoritesRepository,
        settings: SettingsStore,
    ) {
        appContext = context
        historyRepository = history
        favoritesRepository = favorites
        this.settings = settings
    }
}
