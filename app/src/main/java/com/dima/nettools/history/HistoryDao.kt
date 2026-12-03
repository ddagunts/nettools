package com.dima.nettools.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryEntity): Long

    @Query("SELECT id, tool, target, summary, startedAt FROM history ORDER BY startedAt DESC LIMIT :limit")
    fun observeList(limit: Int): Flow<List<HistoryListItem>>

    /** Distinct targets of one tool, most recently used first. */
    @Query("SELECT target FROM history WHERE tool = :tool AND target != '' GROUP BY target ORDER BY MAX(startedAt) DESC LIMIT :limit")
    fun observeRecentTargets(tool: String, limit: Int): Flow<List<String>>

    @Query("SELECT * FROM history WHERE id = :id")
    suspend fun get(id: Long): HistoryEntity?

    @Query("SELECT * FROM history WHERE id = :id")
    fun observe(id: Long): Flow<HistoryEntity?>

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY startedAt DESC LIMIT :keep)")
    suspend fun prune(keep: Int)
}
