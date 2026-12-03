package com.dima.nettools.history

import com.dima.nettools.core.ParamsCodec
import com.dima.nettools.core.Tool
import kotlinx.coroutines.flow.Flow

class FavoritesRepository(private val dao: FavoritesDao) {

    fun observeAll(): Flow<List<FavoriteEntity>> = dao.observeAll()

    suspend fun get(id: Long): FavoriteEntity? = dao.get(id)

    /** Saves a favorite unless an identical one (same tool + inputs) exists. Returns true if added. */
    suspend fun saveIfNew(tool: Tool, label: String, params: Map<String, String>): Boolean {
        val json = ParamsCodec.encode(params.toSortedMap())
        if (dao.countMatching(tool.key, json) > 0) return false
        dao.insert(
            FavoriteEntity(
                tool = tool.key,
                label = label,
                paramsJson = json,
                createdAt = System.currentTimeMillis(),
            )
        )
        return true
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Re-inserts a deleted favorite (undo). */
    suspend fun restore(entity: FavoriteEntity) {
        dao.insert(entity)
    }
}
