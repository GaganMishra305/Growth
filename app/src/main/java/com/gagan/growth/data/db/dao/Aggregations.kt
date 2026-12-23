package com.gagan.growth.data.db.dao

data class DaySummary(
    val date: Long,
    val actionCount: Int,
    val totalMinutes: Int
)

data class DimensionActivitySummary(
    val dimensionId: Long,
    val actionCount: Int,
    val totalMinutes: Int
)

data class GoalActivitySummary(
    val goalId: Long,
    val actionCount: Int,
    val totalMinutes: Int,
    val totalUnits: Int
)
