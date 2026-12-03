package com.dima.nettools.history

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class FavoritesRepository(private val dao: FavoritesDao) {

    fun observeAll(): Flow<List<FavoriteEntity>> = dao.observeAll()

    suspend fun get(id: Long): FavoriteEntity? = dao.get(id)

    suspend fun save(tool: String, label: String, params: Map<String, String>): Long {
        val json = JSONObject().apply {
            params.forEach { (k, v) -> put(k, v) }
        }.toString()
        return dao.insert(
            FavoriteEntity(
                tool = tool,
                label = label,
                paramsJson = json,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    companion object {
        fun parseParams(json: String): Map<String, String> {
            if (json.isBlank()) return emptyMap()
            val obj = JSONObject(json)
            val out = mutableMapOf<String, String>()
            obj.keys().forEach { key -> out[key] = obj.optString(key, "") }
            return out
        }
    }
}
