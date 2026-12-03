package com.dima.nettools.history

import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {

    fun observeAll(): Flow<List<HistoryEntity>> = dao.observeAll()

    suspend fun record(tool: String, target: String, summary: String, lines: List<LineEvent>) {
        dao.insert(
            HistoryEntity(
                tool = tool,
                target = target,
                summary = summary,
                output = lines.joinToString("\n") { it.text },
                startedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun clear() = dao.clear()
}
