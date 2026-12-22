package com.gagan.growth.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = DimensionEntity::class,
            parentColumns = ["id"],
            childColumns = ["dimensionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["dimensionId", "status"]),
        Index(value = ["dimensionId"])
    ]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dimensionId: Long,
    val title: String,
    val description: String? = null,
    val type: GoalType = GoalType.OPEN,
    val targetCount: Int? = null,
    val deadlineDate: Long? = null,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val achievedAt: Long? = null,
    val achievementNote: String? = null
)
