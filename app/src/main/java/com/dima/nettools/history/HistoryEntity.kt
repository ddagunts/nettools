package com.dima.nettools.history

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tool: String,
    val target: String,
    val summary: String,
    val output: String,
    val startedAt: Long,
    /** Input snapshot for "Run again" (added in schema v3). */
    @ColumnInfo(defaultValue = "") val paramsJson: String = "",
)

/** Lightweight row for the history list: never loads the (possibly large) output. */
data class HistoryListItem(
    val id: Long,
    val tool: String,
    val target: String,
    val summary: String,
    val startedAt: Long,
)
