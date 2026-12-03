package com.dima.nettools.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity): Long

    @Query("SELECT * FROM favorites ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE id = :id")
    suspend fun get(id: Long): FavoriteEntity?

    @Query("SELECT COUNT(*) FROM favorites WHERE tool = :tool AND paramsJson = :paramsJson")
    suspend fun countMatching(tool: String, paramsJson: String): Int

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun delete(id: Long)
}
