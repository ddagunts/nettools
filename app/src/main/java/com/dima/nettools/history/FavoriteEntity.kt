package com.dima.nettools.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tool: String,
    val label: String,
    val paramsJson: String,
    val createdAt: Long,
)
