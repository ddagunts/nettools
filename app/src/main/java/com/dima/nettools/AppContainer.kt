package com.dima.nettools

import android.content.Context
import androidx.room.Room
import com.dima.nettools.history.FavoriteEntity
import com.dima.nettools.history.FavoritesRepository
import com.dima.nettools.history.HistoryDb
import com.dima.nettools.history.HistoryRepository
import com.dima.nettools.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Tiny manual DI container. Hilt felt heavy for the size of this app.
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

    /** Set by FavoritesScreen before navigating to a tool; consumed by the tool's ViewModel. */
    val pendingFavorite = MutableStateFlow<FavoriteEntity?>(null)

    fun init(context: Context) {
        appContext = context.applicationContext
        val db = Room.databaseBuilder(appContext, HistoryDb::class.java, "nettools.db")
            .fallbackToDestructiveMigration()
            .build()
        historyRepository = HistoryRepository(db.historyDao())
        favoritesRepository = FavoritesRepository(db.favoritesDao())
        settings = SettingsStore(appContext)
    }
}
