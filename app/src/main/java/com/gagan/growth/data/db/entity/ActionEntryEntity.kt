package com.gagan.growth.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "action_entries",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["date"]),
        Index(value = ["goalId", "date"]),
        Index(value = ["goalId"])
    ]
)
data class ActionEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val goalId: Long,
    val date: Long, // epoch day
    val title: String,
    val notes: String? = null,
    val durationMinutes: Int? = null,
    val units: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val isBackfilled: Boolean = false
)
