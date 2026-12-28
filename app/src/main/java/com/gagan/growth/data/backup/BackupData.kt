package com.gagan.growth.data.backup

import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.db.entity.MilestoneEntity
import kotlinx.serialization.Serializable

/**
 * Native Growth backup schema.
 */
@Serializable
data class GrowthBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val dimensions: List<DimensionEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val actions: List<ActionEntryEntity> = emptyList(),
    val milestones: List<MilestoneEntity> = emptyList()
)

/**
 * Exact backup schema exported by Growth v1.0.0 (`app.growth.tracker`).
 */
@Serializable
data class LegacyGrowthBackup(
    val app: String,
    val version: Int = 1,
    val exportedAt: String = "",
    val dimensions: List<LegacyDimension> = emptyList(),
    val goals: List<LegacyGoal> = emptyList(),
    val entries: List<LegacyEntry> = emptyList()
)

@Serializable
data class LegacyDimension(
    val id: Long,
    val name: String,
    val emoji: String = "",
    val colorIndex: Int = 0,
    val description: String = "",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long = 0L
)

@Serializable
enum class LegacyGoalStatus {
    ACTIVE,
    COMPLETED,
    ARCHIVED
}

@Serializable
data class LegacyGoal(
    val id: Long,
    val dimensionId: Long,
    val title: String,
    val description: String = "",
    val status: LegacyGoalStatus = LegacyGoalStatus.ACTIVE,
    val targetCount: Int? = null,
    val targetEpochDay: Long? = null,
    val startEpochDay: Long = 0L,
    val completedEpochDay: Long? = null,
    val reflection: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = 0L
)

@Serializable
data class LegacyEntry(
    val id: Long,
    val goalId: Long,
    val epochDay: Long,
    val title: String,
    val note: String = "",
    val minutes: Int = 0,
    val createdAt: Long = 0L
)

enum class BackupFormat {
    NATIVE,
    LEGACY_V1
}

data class BackupPreview(
    val format: BackupFormat,
    val version: Int,
    val dimensionsCount: Int,
    val goalsCount: Int,
    val actionsCount: Int,
    val milestonesCount: Int,
    val rawJson: String
)

enum class ImportMode {
    REPLACE,
    MERGE
}

sealed interface ImportResult {
    data class Success(
        val dimensionsCount: Int,
        val goalsCount: Int,
        val actionsCount: Int,
        val milestonesCount: Int,
        val format: BackupFormat = BackupFormat.NATIVE
    ) : ImportResult

    data class Error(val message: String) : ImportResult
    data object Oversized : ImportResult
    data class InvalidVersion(val version: Int) : ImportResult
}
