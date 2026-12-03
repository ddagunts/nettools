package com.dima.nettools.history

import com.dima.nettools.core.ParamsCodec
import com.dima.nettools.core.Tool
import com.dima.nettools.core.result.LineEvent
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {

    fun observeList(limit: Int = MAX_ENTRIES): Flow<List<HistoryListItem>> = dao.observeList(limit)

    fun observeRecentTargets(tool: Tool, limit: Int = 6): Flow<List<String>> = dao.observeRecentTargets(tool.key, limit)

    fun observe(id: Long): Flow<HistoryEntity?> = dao.observe(id)

    suspend fun get(id: Long): HistoryEntity? = dao.get(id)

    suspend fun record(
        tool: Tool,
        target: String,
        summary: String,
        params: Map<String, String>,
        lines: List<LineEvent>,
    ) {
        if (lines.isEmpty()) return
        val output = lines.joinToString("\n") { it.text }.let {
            if (it.length > MAX_OUTPUT_CHARS) it.take(MAX_OUTPUT_CHARS) + "\n… (truncated)" else it
        }
        dao.insert(
            HistoryEntity(
                tool = tool.key,
                target = target,
                summary = summary,
                output = output,
                startedAt = System.currentTimeMillis(),
                paramsJson = ParamsCodec.encode(params),
            )
        )
        dao.prune(MAX_ENTRIES)
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Re-inserts a deleted entry (undo). */
    suspend fun restore(entity: HistoryEntity) {
        dao.insert(entity)
    }

    suspend fun clear() = dao.clear()

    companion object {
        const val MAX_ENTRIES = 500
        const val MAX_OUTPUT_CHARS = 200_000
    }
}
